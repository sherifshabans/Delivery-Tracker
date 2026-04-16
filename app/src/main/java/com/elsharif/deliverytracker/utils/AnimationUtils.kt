package com.elsharif.deliverytracker.utils

import androidx.compose.animation.core.*

/**
 * AnimationUtils  —  Premium Edition
 *
 * Centralised timing constants for the entire app.
 * Adjusted for smoother, more cinematic feel.
 */
object AnimationUtils {

    // ── Walk cycle ────────────────────────────────────────────────────────────
    const val LIMB_SWING_HALF_MS    = 380   // faster, snappier stride
    const val LIMB_SWING_DEGREES    = 26f
    const val BODY_BOB_DP           = 3f
    const val HEAD_NOB_FACTOR       = 0.4f
    const val BREATHING_HALF_MS     = 2_200  // slow, relaxed breathing
    const val BREATHING_SCALE       = 0.012f

    // ── Bearing ───────────────────────────────────────────────────────────────
    const val BEARING_TWEEN_MS      = 550   // slightly faster rotation response

    val bearingSpring: SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness    = Spring.StiffnessMedium
    )

    // ── Camera ────────────────────────────────────────────────────────────────
    const val CAMERA_FOLLOW_MS      = 700L   // smooth but responsive
    const val CAMERA_PITCH_3D       = 62.0   // slightly steeper for dramatic 3D
    const val CAMERA_ZOOM_WALK      = 17.5

    // ── Pulse ────────────────────────────────────────────────────────────────
    const val GPS_PULSE_MS          = 1_100

    // ── Shared easing ────────────────────────────────────────────────────────
    val easeInOut: Easing  = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)
    val limbEasing: Easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
}
