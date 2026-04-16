package com.elsharif.deliverytracker.ui.map

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.elsharif.deliverytracker.domain.model.MapStyleMode
import com.elsharif.deliverytracker.domain.model.TrackingState
import com.elsharif.deliverytracker.utils.AnimationUtils
import com.mapbox.geojson.Point
import com.mapbox.maps.CameraOptions
import com.mapbox.maps.MapboxExperimental
import com.mapbox.maps.extension.compose.animation.viewport.MapViewportState
import com.mapbox.maps.plugin.animation.MapAnimationOptions

/**
 * CameraController  —  Premium Edition
 *
 * On first compose: immediately flies to the device's last-known GPS location
 * so the map always opens on the user's area, even before tracking is started.
 *
 * On subsequent GPS updates: smooth cinematic follow (700 ms).
 * Adaptive zoom based on speed, predictive heading support.
 */
@SuppressLint("MissingPermission")
@OptIn(MapboxExperimental::class)
@Composable
fun CameraController(
    state: TrackingState,
    viewportState: MapViewportState
) {
    val context = LocalContext.current

    val target        = state.walkerPosition ?: state.currentLocation?.latLng
    val targetPitch   = if (state.is3DMode) AnimationUtils.CAMERA_PITCH_3D else 0.0
    val targetBearing = state.walkerBearing.toDouble()

    // Adaptive zoom based on speed
    val speedKmh   = state.currentLocation?.speedKmh ?: 0.0
    val targetZoom = when {
        speedKmh > 80 -> 15.5
        speedKmh > 40 -> 16.5
        speedKmh > 15 -> 17.0
        else          -> AnimationUtils.CAMERA_ZOOM_WALK
    }

    var hasSnapped by remember { mutableStateOf(false) }

    // ── On first composition: jump to last-known device location ──────────────
    // This runs ONCE when the map first opens, so it always shows the user's area
    // even before they start tracking or the GPS sends a new fix.
    LaunchedEffect(Unit) {
        if (!hasSnapped) {
            val lastKnown = getLastKnownLocation(context)
            if (lastKnown != null) {
                viewportState.flyTo(
                    cameraOptions = CameraOptions.Builder()
                        .center(Point.fromLngLat(lastKnown.second, lastKnown.first))
                        .zoom(15.0)
                        .pitch(0.0)
                        .build(),
                    animationOptions = MapAnimationOptions.mapAnimationOptions { duration(0L) }
                )
                hasSnapped = true
            }
        }
    }

    // ── Follow live GPS / simulation position ─────────────────────────────────
    LaunchedEffect(target, targetBearing, targetPitch, state.isFollowingLocation) {
        if (!state.isFollowingLocation) return@LaunchedEffect
        val position = target ?: return@LaunchedEffect

        if (!hasSnapped) {
            // First live fix: instant snap
            viewportState.flyTo(
                cameraOptions = CameraOptions.Builder()
                    .center(Point.fromLngLat(position.longitude, position.latitude))
                    .zoom(targetZoom)
                    .pitch(targetPitch)
                    .bearing(targetBearing)
                    .build(),
                animationOptions = MapAnimationOptions.mapAnimationOptions { duration(0L) }
            )
            hasSnapped = true
        } else {
            // Subsequent updates: smooth cinematic follow
            viewportState.flyTo(
                cameraOptions = CameraOptions.Builder()
                    .center(Point.fromLngLat(position.longitude, position.latitude))
                    .zoom(targetZoom)
                    .pitch(targetPitch)
                    .bearing(targetBearing)
                    .build(),
                animationOptions = MapAnimationOptions.mapAnimationOptions {
                    duration(AnimationUtils.CAMERA_FOLLOW_MS)
                }
            )
        }
    }
}

/**
 * Returns (latitude, longitude) from the best available last-known location.
 * Tries GPS first, then network provider — both are fast (no blocking call).
 */
@SuppressLint("MissingPermission")
private fun getLastKnownLocation(context: Context): Pair<Double, Double>? {
    return try {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.FUSED_PROVIDER
        )
        for (provider in providers) {
            if (!lm.isProviderEnabled(provider)) continue
            val loc = lm.getLastKnownLocation(provider) ?: continue
            if (loc.latitude != 0.0 || loc.longitude != 0.0) {
                return Pair(loc.latitude, loc.longitude)
            }
        }
        null
    } catch (e: Exception) {
        null
    }
}
