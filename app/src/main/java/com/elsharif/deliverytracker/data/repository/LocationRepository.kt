package com.elsharif.deliverytracker.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.os.Looper
import com.elsharif.deliverytracker.data.KalmanGpsFilter
import com.elsharif.deliverytracker.domain.model.LatLng
import com.elsharif.deliverytracker.domain.model.LocationPoint
import com.elsharif.deliverytracker.domain.model.TransportMode
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlin.math.abs

/**
 * LocationRepository
 *
 * Wraps [FusedLocationProviderClient] in a cold [Flow<LocationPoint>].
 *
 * GPS pipeline per emission:
 *   Raw GPS fix → Kalman smoothing → speed window avg → bearing interpolation → LocationPoint
 */
class LocationRepository(private val context: Context) {

    companion object {
        private const val UPDATE_INTERVAL_MS         = 1_500L
        private const val FASTEST_UPDATE_INTERVAL_MS = 750L
        private const val MIN_DISPLACEMENT_METERS    = 1f
        private const val MODE_CONFIRMATION_COUNT    = 3
        // Below this speed, use the last known bearing from GPS motion (avoid compass jitter)
        private const val MIN_SPEED_FOR_BEARING_KMH  = 1.0
        // Speed window for moving average (reduces GPS speed jitter)
        private const val SPEED_WINDOW_SIZE          = 5
        // Bearing smoothing weight [0..1]; lower = more smoothing
        private const val BEARING_ALPHA              = 0.25f
    }

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private val kalmanFilter = KalmanGpsFilter(processNoiseMetersPerSecond = 3.0)

    // ── Mode-hysteresis state ─────────────────────────────────────────────────
    private var currentMode       = TransportMode.WALKING
    private var candidateMode     = TransportMode.WALKING
    private var confirmationCount = 0

    // ── Bearing smoothing ─────────────────────────────────────────────────────
    private var smoothedBearing   = 0f
    private var lastKnownBearing  = 0f

    // ── Speed moving average ──────────────────────────────────────────────────
    private val speedWindow       = ArrayDeque<Double>(SPEED_WINDOW_SIZE)

    // ── Public Flow ───────────────────────────────────────────────────────────

    /**
     * Returns a cold flow of Kalman-smoothed [LocationPoint] values.
     * Caller must hold ACCESS_FINE_LOCATION permission.
     */
    @SuppressLint("MissingPermission")
    fun locationFlow(): Flow<LocationPoint> = callbackFlow {

        kalmanFilter.reset()
        resetHysteresis()
        speedWindow.clear()
        smoothedBearing = 0f
        lastKnownBearing = 0f

        val request  = buildLocationRequest()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return

                // ── Kalman smoothing ──────────────────────────────────────────
                val (smoothLat, smoothLng) = kalmanFilter.process(
                    lat         = loc.latitude,
                    lng         = loc.longitude,
                    accuracyM   = if (loc.hasAccuracy()) loc.accuracy else 50f,
                    timestampMs = loc.time
                )

                // ── Speed moving average ──────────────────────────────────────
                val rawSpeedKmh = (if (loc.hasSpeed()) loc.speed.toDouble() else 0.0) * 3.6
                speedWindow.addLast(rawSpeedKmh)
                if (speedWindow.size > SPEED_WINDOW_SIZE) speedWindow.removeFirst()
                val avgSpeedKmh = speedWindow.average()

                // ── Bearing smoothing — shortest-angular-path lerp ────────────
                val bearing = if (loc.hasBearing() && avgSpeedKmh >= MIN_SPEED_FOR_BEARING_KMH) {
                    val rawBearing = loc.bearing
                    lastKnownBearing = rawBearing
                    // Compute shortest angular delta to avoid 359→1° wrap jumps
                    var delta = rawBearing - smoothedBearing
                    if (delta > 180f)  delta -= 360f
                    if (delta < -180f) delta += 360f
                    smoothedBearing = (smoothedBearing + BEARING_ALPHA * delta + 360f) % 360f
                    smoothedBearing
                } else {
                    lastKnownBearing
                }

                val point = LocationPoint(
                    latLng      = LatLng(smoothLat, smoothLng, loc.altitude),
                    speedKmh    = avgSpeedKmh,
                    bearingDeg  = bearing,
                    accuracyM   = if (loc.hasAccuracy()) loc.accuracy else 0f,
                    timestampMs = loc.time
                )

                trySend(point)
            }
        }

        fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose { fusedClient.removeLocationUpdates(callback) }
    }
        .conflate()
        .flowOn(Dispatchers.IO)

    /**
     * Applies hysteresis to [rawMode] and returns the committed [TransportMode].
     */
    fun resolveTransportMode(rawMode: TransportMode): TransportMode {
        if (rawMode == currentMode) {
            candidateMode     = currentMode
            confirmationCount = 0
            return currentMode
        }

        if (rawMode == candidateMode) {
            if (++confirmationCount >= MODE_CONFIRMATION_COUNT) {
                currentMode       = rawMode
                candidateMode     = rawMode
                confirmationCount = 0
            }
        } else {
            candidateMode     = rawMode
            confirmationCount = 1
        }
        return currentMode
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private fun buildLocationRequest(): LocationRequest =
        LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MS)
            .setMinUpdateIntervalMillis(FASTEST_UPDATE_INTERVAL_MS)
            .setMinUpdateDistanceMeters(MIN_DISPLACEMENT_METERS)
            .setWaitForAccurateLocation(false)
            .build()

    private fun resetHysteresis() {
        currentMode       = TransportMode.WALKING
        candidateMode     = TransportMode.WALKING
        confirmationCount = 0
    }
}
