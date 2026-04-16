package com.elsharif.deliverytracker.data

/**
 * KalmanGpsFilter
 *
 * A lightweight position-only Kalman filter applied independently to latitude
 * and longitude. Smooths raw GPS jitter while preserving responsiveness to
 * genuine movement.
 *
 * Mathematical model
 * ──────────────────
 *  State          : x = [lat, lng]  (axes treated independently)
 *  Process model  : x(k) = x(k-1) + noise
 *  Measurement    : z(k) = x(k) + v(k)   where v ~ N(0, R)
 *
 *  Predict : P(k|k-1) = P(k-1|k-1) + Q·dt
 *  Update  : K = P / (P + R)
 *            x = x + K·(z - x)
 *            P = (1 - K)·P
 *
 * @param processNoiseMetersPerSecond Movement uncertainty (m/s).
 *   Higher → follows raw GPS more closely. Lower → smoother but laggier.
 *   Recommended: 1–5 m/s. Default 3 m/s suits walking + driving.
 */
class KalmanGpsFilter(
    private val processNoiseMetersPerSecond: Double = 3.0
) {

    private var smoothLat: Double = 0.0
    private var smoothLng: Double = 0.0

    /** Combined variance (m²). Negative sentinel = not yet seeded. */
    private var variance: Double = UNINITIALIZED

    private var lastTimestampMs: Long = 0L

    val isInitialized: Boolean get() = variance >= 0

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Feed a raw GPS measurement; returns Kalman-smoothed (lat, lng).
     *
     * @param lat         Raw latitude.
     * @param lng         Raw longitude.
     * @param accuracyM   Horizontal accuracy radius in metres (1-sigma).
     *                    Use 50f as safe fallback when hasAccuracy() == false.
     * @param timestampMs Epoch milliseconds of the GPS fix.
     */
    fun process(
        lat: Double,
        lng: Double,
        accuracyM: Float,
        timestampMs: Long
    ): Pair<Double, Double> {

        val safeAccuracy       = accuracyM.coerceAtLeast(1f)
        val measurementVariance = (safeAccuracy * safeAccuracy).toDouble()

        if (!isInitialized) {
            smoothLat       = lat
            smoothLng       = lng
            variance        = measurementVariance
            lastTimestampMs = timestampMs
            return Pair(smoothLat, smoothLng)
        }

        // ── Predict ───────────────────────────────────────────────────────────
        val dtSeconds = ((timestampMs - lastTimestampMs) / 1_000.0).coerceIn(0.001, 60.0)
        lastTimestampMs = timestampMs

        val q = processNoiseMetersPerSecond * processNoiseMetersPerSecond
        variance += dtSeconds * q

        // ── Update ────────────────────────────────────────────────────────────
        val k  = variance / (variance + measurementVariance)   // Kalman gain ∈ [0,1]
        smoothLat += k * (lat - smoothLat)
        smoothLng += k * (lng - smoothLng)
        variance  *= (1.0 - k)

        return Pair(smoothLat, smoothLng)
    }

    /** Reset to uninitialized state — call before starting a new tracking session. */
    fun reset() {
        variance        = UNINITIALIZED
        lastTimestampMs = 0L
        smoothLat       = 0.0
        smoothLng       = 0.0
    }

    private companion object {
        const val UNINITIALIZED = -1.0
    }
}
