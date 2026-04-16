package com.elsharif.deliverytracker.utils

import com.elsharif.deliverytracker.domain.model.LatLng
import kotlin.math.*

/**
 * GeoUtils
 *
 * Pure-function geographic helpers used by the ViewModel simulation loop
 * and the CameraController.  No Android dependencies — fully unit-testable.
 */
object GeoUtils {

    private const val EARTH_RADIUS_M = 6_371_000.0

    // ── Haversine distance ────────────────────────────────────────────────────

    /**
     * Returns the great-circle distance in **metres** between two LatLng points.
     */
    fun haversineMeters(a: LatLng, b: LatLng): Double {
        val dLat = Math.toRadians(b.latitude  - a.latitude)
        val dLng = Math.toRadians(b.longitude - a.longitude)
        val sinLat = sin(dLat / 2)
        val sinLng = sin(dLng / 2)
        val h = sinLat * sinLat +
                cos(Math.toRadians(a.latitude)) *
                cos(Math.toRadians(b.latitude)) *
                sinLng * sinLng
        return 2 * EARTH_RADIUS_M * asin(sqrt(h))
    }

    // ── Forward azimuth (bearing) ─────────────────────────────────────────────

    /**
     * Returns the initial bearing **in degrees [0, 360)** to travel from [from] to [to].
     */
    fun bearingBetween(from: LatLng, to: LatLng): Float {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLng = Math.toRadians(to.longitude - from.longitude)

        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return ((Math.toDegrees(atan2(y, x)) + 360) % 360).toFloat()
    }

    // ── Linear interpolation between two points ───────────────────────────────

    /**
     * Linearly interpolates between [from] and [to] at fraction [t] ∈ [0, 1].
     * Accurate enough for short segments (< 1 km); use spherical interpolation
     * for longer arcs if needed.
     */
    fun interpolate(from: LatLng, to: LatLng, t: Double): LatLng {
        val tClamped = t.coerceIn(0.0, 1.0)
        return LatLng(
            latitude  = from.latitude  + (to.latitude  - from.latitude)  * tClamped,
            longitude = from.longitude + (to.longitude - from.longitude) * tClamped
        )
    }

    // ── Shortest bearing delta (handles 0/360 wrap-around) ───────────────────

    /**
     * Returns the signed angular delta (in degrees) needed to rotate from
     * [currentDeg] to [targetDeg] by the shortest path.
     *
     * Result is in (−180, 180].
     */
    fun shortestBearingDelta(currentDeg: Float, targetDeg: Float): Float {
        var delta = (targetDeg - currentDeg) % 360f
        if (delta > 180f)  delta -= 360f
        if (delta < -180f) delta += 360f
        return delta
    }

    // ── Walking speed constants ───────────────────────────────────────────────

    /** Realistic pedestrian walking speed in m/s (~5 km/h). */
    const val WALK_SPEED_MS = 1.39

    /**
     * Segment duration in milliseconds given a distance [distMeters] and a
     * [speedMultiplier] factor (1×, 2×, 5×, 10×).
     */
    fun segmentDurationMs(distMeters: Double, speedMultiplier: Int): Long {
        val ms = (distMeters / (WALK_SPEED_MS * speedMultiplier)) * 1000
        return ms.toLong().coerceAtLeast(16L)
    }
}
