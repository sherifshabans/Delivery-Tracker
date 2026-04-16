package com.elsharif.deliverytracker.domain.model

import java.util.Calendar

// ──────────────────────────────────────────────────────────────────────────────
//  Lightweight coordinate value object
// ──────────────────────────────────────────────────────────────────────────────

data class LatLng(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double = 0.0
)

// ──────────────────────────────────────────────────────────────────────────────
//  Transport mode — user-selectable (manual override, not just speed-inferred)
// ──────────────────────────────────────────────────────────────────────────────

enum class TransportMode(
    val label: String,
    val icon: String,
    val minSpeedKmh: Double,
    val maxSpeedKmh: Double
) {
    WALKING(
        label       = "Walking",
        icon        = "🚶",
        minSpeedKmh = 0.0,
        maxSpeedKmh = 6.0
    ),
    MOTORCYCLE(
        label       = "Motorcycle",
        icon        = "🏍",
        minSpeedKmh = 7.0,
        maxSpeedKmh = 40.0
    ),
    CAR(
        label       = "Car",
        icon        = "🚗",
        minSpeedKmh = 41.0,
        maxSpeedKmh = Double.MAX_VALUE
    );

    companion object {
        fun fromSpeedKmh(speedKmh: Double): TransportMode = when {
            speedKmh <= 6.0  -> WALKING
            speedKmh <= 40.0 -> MOTORCYCLE
            else             -> CAR
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
//  Map style cycle (Dark → Light → Satellite)
// ──────────────────────────────────────────────────────────────────────────────

enum class MapStyleMode(val label: String, val icon: String) {
    DARK("Dark", "🌙"),
    LIGHT("Light", "☀️"),
    SATELLITE("Satellite", "🛰️");

    fun next(): MapStyleMode = entries[(ordinal + 1) % entries.size]
}

// ──────────────────────────────────────────────────────────────────────────────
//  GPS quality indicator
// ──────────────────────────────────────────────────────────────────────────────

enum class GpsQuality(val label: String, val bars: Int) {
    EXCELLENT("Excellent", 4),
    GOOD("Good", 3),
    FAIR("Fair", 2),
    POOR("Poor", 1),
    NO_SIGNAL("No Signal", 0);

    companion object {
        fun fromAccuracy(accuracyM: Float): GpsQuality = when {
            accuracyM <= 0f    -> NO_SIGNAL
            accuracyM <= 5f    -> EXCELLENT
            accuracyM <= 15f   -> GOOD
            accuracyM <= 30f   -> FAIR
            else               -> POOR
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
//  A single Kalman-smoothed GPS point stored in the path trail
// ──────────────────────────────────────────────────────────────────────────────

data class LocationPoint(
    val latLng: LatLng,
    val speedKmh: Double,
    val bearingDeg: Float,
    val accuracyM: Float,
    val timestampMs: Long = System.currentTimeMillis()
)

// ──────────────────────────────────────────────────────────────────────────────
//  Route geometry returned from Mapbox Directions API
// ──────────────────────────────────────────────────────────────────────────────

data class RouteInfo(
    val waypoints: List<LatLng>,
    val distanceMeters: Double,
    val durationSeconds: Double
)

// ──────────────────────────────────────────────────────────────────────────────
//  Simulation / navigation state
// ──────────────────────────────────────────────────────────────────────────────

enum class SimulationStatus { IDLE, LOADING_ROUTE, ON_THE_WAY, NEARBY, ARRIVED }

// ──────────────────────────────────────────────────────────────────────────────
//  Full UI state consumed by MapViewModel → Compose screens
// ──────────────────────────────────────────────────────────────────────────────

data class TrackingState(
    // ── Live GPS tracking ─────────────────────────────────────────────────────
    val isTracking: Boolean             = false,
    val isFollowingLocation: Boolean    = true,
    val currentLocation: LocationPoint? = null,
    val pathPoints: List<LocationPoint> = emptyList(),
    val transportMode: TransportMode    = TransportMode.WALKING,
    val speedKmh: Double                = 0.0,
    val maxSpeedKmh: Double             = 0.0,
    val totalDistanceMeters: Double     = 0.0,
    val elapsedSeconds: Long            = 0L,
    val errorMessage: String?           = null,

    // ── Enhanced tracking stats ───────────────────────────────────────────────
    /** Current street name from reverse geocoding. Empty while loading. */
    val currentStreetName: String       = "",
    val gpsQuality: GpsQuality          = GpsQuality.NO_SIGNAL,
    val isStationary: Boolean           = false,
    val isPaused: Boolean               = false,

    // ── Map style ─────────────────────────────────────────────────────────────
    /** Cycled by user FAB; auto-set on startup from device time. */
    val mapStyleMode: MapStyleMode      = autoMapStyle(),
    /** User-controlled 3D/2D toggle. */
    val is3DMode: Boolean               = true,

    // ── Route / simulation ────────────────────────────────────────────────────
    val pickupLatLng: LatLng?           = null,
    val destinationLatLng: LatLng?      = null,
    val pickupLabel: String             = "",
    val destinationLabel: String        = "",
    val route: RouteInfo?               = null,
    val simulationStatus: SimulationStatus = SimulationStatus.IDLE,
    val simWaypointIndex: Int           = 0,
    val walkerPosition: LatLng?         = null,
    val walkerBearing: Float            = 0f,
    val simSpeedMultiplier: Int         = 1,
    val remainingDistanceMeters: Double = 0.0,
    val remainingSeconds: Double        = 0.0,

    // ── Search ────────────────────────────────────────────────────────────────
    val pickupQuery: String             = "",
    val destinationQuery: String        = "",
    val pickupSuggestions: List<SearchSuggestion> = emptyList(),
    val destinationSuggestions: List<SearchSuggestion> = emptyList(),
    val isSearchingPickup: Boolean      = false,
    val isSearchingDestination: Boolean = false,

    // ── UI ───────────────────────────────────────────────────────────────────
    /** True = night mode kept for legacy references; derived from mapStyleMode */
    val isNightMode: Boolean            = true,
    val isBottomSheetExpanded: Boolean  = false,
) {
    val speedLabel: String get() = "%.1f km/h".format(speedKmh)

    val distanceLabel: String get() = when {
        totalDistanceMeters < 1_000 -> "%.0f m".format(totalDistanceMeters)
        else                        -> "%.2f km".format(totalDistanceMeters / 1_000)
    }

    val elapsedLabel: String get() {
        val h = elapsedSeconds / 3_600
        val m = (elapsedSeconds % 3_600) / 60
        val s = elapsedSeconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s)
        else              "%02d:%02d".format(m, s)
    }

    val etaLabel: String get() {
        val secs = remainingSeconds.toLong()
        val m    = secs / 60
        val s    = secs % 60
        return if (m > 0) "${m}m ${s}s" else "${s}s"
    }

    val remainingDistanceLabel: String get() = when {
        remainingDistanceMeters < 1_000 -> "%.0f m".format(remainingDistanceMeters)
        else                            -> "%.2f km".format(remainingDistanceMeters / 1_000)
    }

    val progressFraction: Float get() {
        val total = route?.distanceMeters ?: return 0f
        if (total <= 0) return 0f
        return ((total - remainingDistanceMeters) / total).toFloat().coerceIn(0f, 1f)
    }

    val statusLabel: String get() = when (simulationStatus) {
        SimulationStatus.IDLE          -> "Ready"
        SimulationStatus.LOADING_ROUTE -> "Finding route…"
        SimulationStatus.ON_THE_WAY    -> "On the way"
        SimulationStatus.NEARBY        -> "Nearby"
        SimulationStatus.ARRIVED       -> "Arrived 🎉"
    }

    /** Average speed over the session (avoids zeros while stationary). */
    val avgSpeedKmh: Double get() {
        if (elapsedSeconds <= 0) return 0.0
        val distKm = totalDistanceMeters / 1000.0
        val hrs    = elapsedSeconds / 3600.0
        return if (hrs > 0) distKm / hrs else 0.0
    }

    /** Calories burned — walking estimate only (rough MET-based). */
    val caloriesBurned: Int get() {
        if (transportMode != TransportMode.WALKING) return 0
        val hrs = elapsedSeconds / 3600.0
        // MET ~3.5 for walking, assume 70 kg body weight
        return (3.5 * 70 * hrs).toInt()
    }
}

data class SearchSuggestion(
    val id: String,
    val name: String,
    val address: String,
    val latLng: LatLng
)

// ── Helpers ───────────────────────────────────────────────────────────────────

/** Returns DARK during night hours (20:00–06:59), LIGHT otherwise. */
private fun autoMapStyle(): MapStyleMode {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return if (hour >= 20 || hour < 7) MapStyleMode.DARK else MapStyleMode.LIGHT
}
