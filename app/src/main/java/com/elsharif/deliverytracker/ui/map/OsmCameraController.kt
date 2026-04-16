package com.elsharif.deliverytracker.ui.map

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.elsharif.deliverytracker.domain.model.TrackingState
import com.elsharif.deliverytracker.utils.AnimationUtils
import kotlinx.coroutines.delay
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

/**
 * OsmCameraController — OSMDroid replacement for Mapbox CameraController.
 *
 * Mirrors exact behaviour of the Mapbox version:
 *  • On first composition: snaps to device's last-known GPS location instantly.
 *  • On subsequent GPS/simulation updates: smooth animated follow (700 ms).
 *  • Adaptive zoom based on speed.
 *  • Only follows when [TrackingState.isFollowingLocation] is true.
 */
@SuppressLint("MissingPermission")
@Composable
fun OsmCameraController(
    state: TrackingState,
    mapView: MapView
) {
    val context = LocalContext.current

    val target      = state.walkerPosition ?: state.currentLocation?.latLng
    val speedKmh    = state.currentLocation?.speedKmh ?: 0.0
    val targetZoom  = when {
        speedKmh > 80 -> 15.5
        speedKmh > 40 -> 16.5
        speedKmh > 15 -> 17.0
        else          -> AnimationUtils.CAMERA_ZOOM_WALK
    }

    var hasSnapped by remember { mutableStateOf(false) }

    // ── On first composition: jump to last-known device location ──────────────
    LaunchedEffect(Unit) {
        if (!hasSnapped) {
            val lastKnown = getLastKnownLocation(context)
            if (lastKnown != null) {
                mapView.controller.setZoom(15.0)
                mapView.controller.setCenter(GeoPoint(lastKnown.first, lastKnown.second))
                hasSnapped = true
            }
        }
    }

    // ── Follow live GPS / simulation position ─────────────────────────────────
    LaunchedEffect(target, targetZoom, state.isFollowingLocation) {
        if (!state.isFollowingLocation) return@LaunchedEffect
        val position = target ?: return@LaunchedEffect

        val geoPoint = GeoPoint(position.latitude, position.longitude)

        if (!hasSnapped) {
            // First fix: instant snap
            mapView.controller.setZoom(targetZoom)
            mapView.controller.setCenter(geoPoint)
            hasSnapped = true
        } else {
            // Subsequent: smooth animated follow
            mapView.controller.setZoom(targetZoom)
            mapView.controller.animateTo(geoPoint)
        }
    }
}

// ── Last-known location helper ────────────────────────────────────────────────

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
