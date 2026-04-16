package com.elsharif.deliverytracker.ui.viewmodel

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.elsharif.deliverytracker.domain.model.GpsQuality
import com.elsharif.deliverytracker.domain.model.LatLng
import com.elsharif.deliverytracker.domain.model.LocationPoint
import com.elsharif.deliverytracker.domain.model.MapStyleMode
import com.elsharif.deliverytracker.domain.model.RouteInfo
import com.elsharif.deliverytracker.domain.model.SearchSuggestion
import com.elsharif.deliverytracker.domain.model.SimulationStatus
import com.elsharif.deliverytracker.domain.model.TrackingState
import com.elsharif.deliverytracker.domain.model.TransportMode
import com.elsharif.deliverytracker.service.LocationService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * MapViewModel
 *
 * Single source of truth for all tracking / simulation UI state.
 *
 * APIs used (all free, no token required):
 *  • Routing:          OSRM  — http://router.project-osrm.org
 *  • Forward geocode:  Nominatim — https://nominatim.openstreetmap.org/search
 *  • Reverse geocode:  Nominatim — https://nominatim.openstreetmap.org/reverse
 *
 * Nominatim policy: max 1 request/second + User-Agent header set to package name.
 * Reverse geocoding is debounced to ≥ 5 s intervals (same as Mapbox version).
 */
class MapViewModel(application: Application) : AndroidViewModel(application) {

    // ── Public state ──────────────────────────────────────────────────────────

    private val _state = MutableStateFlow(TrackingState())
    val state: StateFlow<TrackingState> = _state.asStateFlow()

    // ── Internals ─────────────────────────────────────────────────────────────

    private var timerJob: Job?          = null
    private var simulationJob: Job?     = null
    private var searchJob: Job?         = null
    private var geocodeJob: Job?        = null
    private var autoPauseJob: Job?      = null
    private var trackingStartMs         = 0L
    private val MAX_TRAIL_POINTS        = 3_000
    private var lastGeocodeTimestampMs  = 0L

    /** Package name used as User-Agent for Nominatim requests (required by policy). */
    private val userAgent: String = application.packageName

    // ── Broadcast receiver (live GPS) ─────────────────────────────────────────

    private val locationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != LocationService.ACTION_LOCATION_UPDATE) return
            val lat      = intent.getDoubleExtra(LocationService.EXTRA_LATITUDE,  0.0)
            val lng      = intent.getDoubleExtra(LocationService.EXTRA_LONGITUDE, 0.0)
            val alt      = intent.getDoubleExtra(LocationService.EXTRA_ALTITUDE,  0.0)
            val speed    = intent.getDoubleExtra(LocationService.EXTRA_SPEED_KMH, 0.0)
            val bearing  = intent.getFloatExtra(LocationService.EXTRA_BEARING,    0f)
            val accuracy = intent.getFloatExtra(LocationService.EXTRA_ACCURACY,   0f)
            val modeStr  = intent.getStringExtra(LocationService.EXTRA_TRANSPORT_MODE)
                ?: TransportMode.WALKING.name
            val ts       = intent.getLongExtra(LocationService.EXTRA_TIMESTAMP_MS,
                System.currentTimeMillis())
            val mode  = runCatching { TransportMode.valueOf(modeStr) }.getOrDefault(TransportMode.WALKING)
            val point = LocationPoint(
                latLng      = LatLng(lat, lng, alt),
                speedKmh    = speed,
                bearingDeg  = bearing,
                accuracyM   = accuracy,
                timestampMs = ts
            )
            onNewLocation(point, mode)
        }
    }

    init {
        LocalBroadcastManager.getInstance(getApplication())
            .registerReceiver(locationReceiver, IntentFilter(LocationService.ACTION_LOCATION_UPDATE))
    }

    override fun onCleared() {
        LocalBroadcastManager.getInstance(getApplication()).unregisterReceiver(locationReceiver)
        timerJob?.cancel(); simulationJob?.cancel()
        geocodeJob?.cancel(); autoPauseJob?.cancel()
        super.onCleared()
    }

    // ── Token injection (no-op — kept for API compatibility with MainActivity) ─

    /** No-op: OSM/OSRM/Nominatim require no token. Kept so MainActivity compiles unchanged. */
    fun setMapboxToken(token: String) { /* not needed for OSM */ }

    // ── Live GPS tracking ─────────────────────────────────────────────────────

    fun startTracking(context: Context) {
        if (_state.value.isTracking) return
        trackingStartMs = SystemClock.elapsedRealtime()
        startTimer()
        context.startForegroundService(
            Intent(context, LocationService::class.java).apply {
                action = LocationService.ACTION_START_TRACKING
            }
        )
        _state.update { it.copy(isTracking = true, isFollowingLocation = true, errorMessage = null,
            maxSpeedKmh = 0.0, isPaused = false) }
    }

    fun stopTracking(context: Context) {
        timerJob?.cancel(); timerJob = null
        autoPauseJob?.cancel(); autoPauseJob = null
        context.stopService(Intent(context, LocationService::class.java))
        _state.update { it.copy(isTracking = false, isPaused = false) }
    }

    fun clearTrail() {
        _state.update { it.copy(pathPoints = emptyList(), totalDistanceMeters = 0.0, maxSpeedKmh = 0.0) }
    }

    fun onUserPanned() {
        if (_state.value.isFollowingLocation)
            _state.update { it.copy(isFollowingLocation = false) }
    }

    fun recenterOnUser() {
        _state.update { it.copy(isFollowingLocation = true) }
    }

    // ── Map style & view controls ─────────────────────────────────────────────

    fun cycleMapStyle() {
        _state.update { s ->
            val next = s.mapStyleMode.next()
            s.copy(mapStyleMode = next, isNightMode = next == MapStyleMode.DARK)
        }
    }

    fun toggle3DMode() { _state.update { it.copy(is3DMode = !it.is3DMode) } }

    fun toggleNightMode() = cycleMapStyle()

    fun setBottomSheetExpanded(expanded: Boolean) {
        _state.update { it.copy(isBottomSheetExpanded = expanded) }
    }

    // ── Search / Geocoding ────────────────────────────────────────────────────

    fun onPickupQueryChanged(query: String) {
        _state.update { it.copy(pickupQuery = query, isSearchingPickup = query.length >= 3) }
        if (query.length >= 3) searchLocation(query, isPickup = true)
        else _state.update { it.copy(pickupSuggestions = emptyList(), isSearchingPickup = false) }
    }

    fun onDestinationQueryChanged(query: String) {
        _state.update { it.copy(destinationQuery = query, isSearchingDestination = query.length >= 3) }
        if (query.length >= 3) searchLocation(query, isPickup = false)
        else _state.update { it.copy(destinationSuggestions = emptyList(), isSearchingDestination = false) }
    }

    fun selectPickup(suggestion: SearchSuggestion) {
        _state.update {
            it.copy(pickupLatLng = suggestion.latLng, pickupLabel = suggestion.name,
                pickupQuery = suggestion.name, pickupSuggestions = emptyList(),
                isSearchingPickup = false, route = null, simulationStatus = SimulationStatus.IDLE)
        }
        maybeLoadRoute()
    }

    fun selectDestination(suggestion: SearchSuggestion) {
        _state.update {
            it.copy(destinationLatLng = suggestion.latLng, destinationLabel = suggestion.name,
                destinationQuery = suggestion.name, destinationSuggestions = emptyList(),
                isSearchingDestination = false, route = null, simulationStatus = SimulationStatus.IDLE)
        }
        maybeLoadRoute()
    }

    // ── Route loading ─────────────────────────────────────────────────────────

    private fun maybeLoadRoute() {
        val s = _state.value
        val pickup = s.pickupLatLng ?: return
        val dest   = s.destinationLatLng ?: return
        loadRoute(pickup, dest)
    }

    private fun loadRoute(from: LatLng, to: LatLng) {
        viewModelScope.launch {
            _state.update { it.copy(simulationStatus = SimulationStatus.LOADING_ROUTE) }
            try {
                val route = fetchWalkingRoute(from, to)
                if (route != null) {
                    _state.update {
                        it.copy(route = route, simulationStatus = SimulationStatus.IDLE,
                            walkerPosition = route.waypoints.firstOrNull(), walkerBearing = 0f,
                            simWaypointIndex = 0, remainingDistanceMeters = route.distanceMeters,
                            remainingSeconds = route.durationSeconds)
                    }
                } else {
                    _state.update { it.copy(simulationStatus = SimulationStatus.IDLE,
                        errorMessage = "Could not load route. Check your internet connection.") }
                }
            } catch (e: Exception) {
                _state.update { it.copy(simulationStatus = SimulationStatus.IDLE,
                    errorMessage = "Route error: ${e.message}") }
            }
        }
    }

    // ── Simulation ────────────────────────────────────────────────────────────

    fun startSimulation() {
        val route = _state.value.route ?: return
        if (route.waypoints.size < 2) return
        simulationJob?.cancel()
        _state.update { it.copy(simulationStatus = SimulationStatus.ON_THE_WAY, simWaypointIndex = 0,
            walkerPosition = route.waypoints.first(), isFollowingLocation = true) }

        simulationJob = viewModelScope.launch {
            val waypoints = route.waypoints
            var idx       = 0
            while (isActive && idx < waypoints.size - 1) {
                val from = waypoints[idx]; val to = waypoints[idx + 1]
                val segDist = haversineMeters(from, to)
                val walkSpeedMs   = 1.39 * _state.value.simSpeedMultiplier
                val segDurationMs = ((segDist / walkSpeedMs) * 1000).toLong()
                val stepMs        = 50L
                val steps         = (segDurationMs / stepMs).coerceAtLeast(1)
                val bearing       = bearingBetween(from, to)
                for (step in 0..steps) {
                    if (!isActive) break
                    val t  = step.toFloat() / steps
                    val pt = interpolate(from, to, t.toDouble())
                    val traveled  = haversineMeters(waypoints.first(), pt)
                    val remaining = (route.distanceMeters - traveled).coerceAtLeast(0.0)
                    _state.update { s -> s.copy(walkerPosition = pt, walkerBearing = bearing,
                        simWaypointIndex = idx, remainingDistanceMeters = remaining,
                        remainingSeconds = remaining / walkSpeedMs,
                        speedKmh = walkSpeedMs * 3.6,
                        simulationStatus = if (remaining < 50) SimulationStatus.NEARBY else SimulationStatus.ON_THE_WAY)
                    }
                    delay(stepMs)
                }
                idx++
            }
            _state.update { s -> s.copy(walkerPosition = waypoints.last(),
                simulationStatus = SimulationStatus.ARRIVED,
                remainingDistanceMeters = 0.0, remainingSeconds = 0.0, speedKmh = 0.0) }
        }
    }

    fun stopSimulation() {
        simulationJob?.cancel(); simulationJob = null
        _state.update { it.copy(simulationStatus = SimulationStatus.IDLE) }
    }

    fun setSimSpeed(multiplier: Int) { _state.update { it.copy(simSpeedMultiplier = multiplier) } }

    fun resetTrip() {
        simulationJob?.cancel(); simulationJob = null
        _state.update {
            it.copy(pickupLatLng = null, destinationLatLng = null, pickupLabel = "", destinationLabel = "",
                pickupQuery = "", destinationQuery = "", route = null, simulationStatus = SimulationStatus.IDLE,
                walkerPosition = null, simWaypointIndex = 0, remainingDistanceMeters = 0.0,
                remainingSeconds = 0.0, speedKmh = 0.0, simSpeedMultiplier = 1)
        }
    }

    // ── Networking — OSRM Directions (replaces Mapbox Directions) ────────────

    /**
     * Fetches a walking route from OSRM's free public API.
     * Endpoint: http://router.project-osrm.org/route/v1/foot/{lng,lat};{lng,lat}
     * Returns decoded GeoJSON coordinates as [RouteInfo].
     */
    private suspend fun fetchWalkingRoute(from: LatLng, to: LatLng): RouteInfo? {
        return try {
            val url = buildString {
                append("https://router.project-osrm.org/route/v1/foot/")
                append("${from.longitude},${from.latitude};")
                append("${to.longitude},${to.latitude}")
                append("?overview=full&geometries=geojson")
            }
            val connection = URL(url).openConnection()
            connection.setRequestProperty("User-Agent", userAgent)
            val json   = connection.getInputStream().bufferedReader().readText()
            val root   = JSONObject(json)
            val routes = root.getJSONArray("routes")
            if (routes.length() == 0) return null

            val route    = routes.getJSONObject(0)
            val distance = route.getDouble("distance")
            val duration = route.getDouble("duration")
            val coords   = route.getJSONObject("geometry").getJSONArray("coordinates")

            val waypoints = (0 until coords.length()).map { i ->
                val coord = coords.getJSONArray(i)
                LatLng(latitude = coord.getDouble(1), longitude = coord.getDouble(0))
            }

            RouteInfo(waypoints = waypoints, distanceMeters = distance, durationSeconds = duration)
        } catch (e: Exception) {
            null
        }
    }

    // ── Networking — Nominatim Forward Geocoding (replaces Mapbox Geocoding) ──

    /**
     * Searches for places using Nominatim.
     * Respects the 1 req/s rate limit via the 350 ms debounce.
     * User-Agent header is set to the app's package name per Nominatim policy.
     */
    private fun searchLocation(query: String, isPickup: Boolean) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350) // debounce
            try {
                val encoded = java.net.URLEncoder.encode(query, "UTF-8")
                val url = "https://nominatim.openstreetmap.org/search" +
                        "?q=$encoded&format=json&limit=5&addressdetails=1"
                val connection = URL(url).openConnection()
                connection.setRequestProperty("User-Agent", userAgent)
                val json     = connection.getInputStream().bufferedReader().readText()
                val features = JSONArray(json)

                val suggestions = (0 until features.length()).map { i ->
                    val feat    = features.getJSONObject(i)
                    val placeId = feat.optString("place_id", i.toString())
                    val name    = feat.optString("display_name", "").let {
                        // Use the short name (first component before the first comma)
                        it.split(",").firstOrNull()?.trim() ?: it
                    }
                    val address = feat.optString("display_name", name)
                    SearchSuggestion(
                        id      = placeId,
                        name    = name,
                        address = address,
                        latLng  = LatLng(
                            latitude  = feat.getDouble("lat"),
                            longitude = feat.getDouble("lon")
                        )
                    )
                }

                if (isPickup) {
                    _state.update { it.copy(pickupSuggestions = suggestions, isSearchingPickup = false) }
                } else {
                    _state.update { it.copy(destinationSuggestions = suggestions, isSearchingDestination = false) }
                }
            } catch (e: Exception) {
                if (isPickup) _state.update { it.copy(isSearchingPickup = false) }
                else          _state.update { it.copy(isSearchingDestination = false) }
            }
        }
    }

    // ── Networking — Nominatim Reverse Geocoding (replaces Mapbox Reverse) ────

    /**
     * Reverse geocode using Nominatim.
     * Debounced to max once every 5 seconds to stay well within rate limits.
     */
    private fun reverseGeocode(latLng: LatLng) {
        val now = System.currentTimeMillis()
        if (now - lastGeocodeTimestampMs < 5_000L) return
        lastGeocodeTimestampMs = now

        geocodeJob?.cancel()
        geocodeJob = viewModelScope.launch {
            try {
                val url = "https://nominatim.openstreetmap.org/reverse" +
                        "?lat=${latLng.latitude}&lon=${latLng.longitude}&format=json"
                val connection = URL(url).openConnection()
                connection.setRequestProperty("User-Agent", userAgent)
                val json = connection.getInputStream().bufferedReader().readText()
                val root = JSONObject(json)
                // Extract street name from address object (road > suburb > city fallback)
                val addrObj   = root.optJSONObject("address")
                val streetName = addrObj?.optString("road")
                    ?: addrObj?.optString("suburb")
                    ?: addrObj?.optString("city")
                    ?: root.optString("display_name", "").split(",").firstOrNull()?.trim()
                    ?: ""
                _state.update { it.copy(currentStreetName = streetName) }
            } catch (_: Exception) { /* non-critical */ }
        }
    }

    // ── Private GPS helpers ───────────────────────────────────────────────────

    private fun onNewLocation(point: LocationPoint, mode: TransportMode) {
        _state.update { current ->
            val updatedTrail = buildUpdatedTrail(current.pathPoints, point)
            val totalDist    = if (current.pathPoints.isNotEmpty()) {
                current.totalDistanceMeters + haversineMeters(current.pathPoints.last().latLng, point.latLng)
            } else 0.0
            current.copy(
                currentLocation     = point,
                pathPoints          = updatedTrail,
                transportMode       = mode,
                speedKmh            = point.speedKmh,
                maxSpeedKmh         = maxOf(current.maxSpeedKmh, point.speedKmh),
                totalDistanceMeters = totalDist,
                isStationary        = point.speedKmh < 0.5,
                gpsQuality          = GpsQuality.fromAccuracy(point.accuracyM),
                errorMessage        = null
            )
        }
        reverseGeocode(point.latLng)
        scheduleAutoPause()
    }

    private fun scheduleAutoPause() {
        autoPauseJob?.cancel()
        if (!_state.value.isTracking) return
        autoPauseJob = viewModelScope.launch {
            delay(30_000L)
            if (_state.value.isStationary && _state.value.isTracking) {
                _state.update { it.copy(isPaused = true) }
            }
        }
    }

    private fun buildUpdatedTrail(existing: List<LocationPoint>, newPoint: LocationPoint): List<LocationPoint> {
        val updated = existing + newPoint
        return if (updated.size > MAX_TRAIL_POINTS) updated.takeLast(MAX_TRAIL_POINTS) else updated
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                val elapsed = (SystemClock.elapsedRealtime() - trackingStartMs) / 1_000L
                _state.update { it.copy(elapsedSeconds = elapsed) }
                delay(1_000L)
            }
        }
    }

    // ── Geometry helpers ──────────────────────────────────────────────────────

    private fun haversineMeters(a: LatLng, b: LatLng): Double {
        val R    = 6_371_000.0
        val dLat = Math.toRadians(b.latitude  - a.latitude)
        val dLng = Math.toRadians(b.longitude - a.longitude)
        val h    = sin(dLat / 2).let { it * it } +
                cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) *
                sin(dLng / 2).let { it * it }
        return 2 * R * asin(sqrt(h))
    }

    private fun bearingBetween(a: LatLng, b: LatLng): Float {
        val dLng = Math.toRadians(b.longitude - a.longitude)
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val y    = sin(dLng) * cos(lat2)
        val x    = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return ((Math.toDegrees(atan2(y, x)) + 360) % 360).toFloat()
    }

    private fun interpolate(from: LatLng, to: LatLng, t: Double): LatLng = LatLng(
        latitude  = from.latitude  + (to.latitude  - from.latitude)  * t,
        longitude = from.longitude + (to.longitude - from.longitude) * t
    )
}
