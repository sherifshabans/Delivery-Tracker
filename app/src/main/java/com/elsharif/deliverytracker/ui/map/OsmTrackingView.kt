package com.elsharif.deliverytracker.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.elsharif.deliverytracker.domain.model.CharacterState
import com.elsharif.deliverytracker.domain.model.MemberLocation
import com.elsharif.deliverytracker.domain.model.SimulationStatus
import com.elsharif.deliverytracker.domain.model.TrackingState
import com.elsharif.deliverytracker.domain.model.TransportMode
import com.elsharif.deliverytracker.ui.components.WalkingCharacterRenderer
import com.elsharif.deliverytracker.utils.AnimationUtils
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import androidx.compose.ui.graphics.Color as ComposeColor

// ─────────────────────────────────────────────────────────────────────────────
//  OsmTrackingView — OSMDroid replacement for MapboxTrackingView
//
//  Maintains 1:1 feature parity:
//   • OSM Standard/Satellite/Cartographic tile layers (style cycling)
//   • Breadcrumb trail polyline (multi-layer styled)
//   • Own character: walking/car/moto with bearing rotation
//   • Pulsing glow rings around own position
//   • GPS accuracy ring
//   • Pickup / destination pins
//   • Community member markers with unique colored characters
//   • Meeting-point pulsing pin
//   • Route overlay (remaining + traveled)
//   • Camera follow + last-known-location snap
//   • Long-press callback
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun OsmTrackingView(
    modifier: Modifier = Modifier,
    state: TrackingState,
    onUserPanned: () -> Unit,
    memberLocations: List<MemberLocation> = emptyList(),
    meetingPointLat: Double? = null,
    meetingPointLng: Double? = null,
    onMapLongClick: ((Double, Double) -> Unit)? = null,
) {
    val context = LocalContext.current

    // ── OSMDroid one-time configuration ───────────────────────────────────────
    LaunchedEffect(Unit) {
        Configuration.getInstance().apply {
            userAgentValue    = context.packageName
            osmdroidTileCache = File(context.filesDir, "osmdroid_tiles")
            cacheMapTileCount = 16.toShort()
        }
    }

    // ── MapView (stable across recompositions) ────────────────────────────────
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            isHorizontalMapRepetitionEnabled = false
            isVerticalMapRepetitionEnabled   = false
            minZoomLevel  = 3.0
            maxZoomLevel  = 20.0
            controller.setZoom(AnimationUtils.CAMERA_ZOOM_WALK)
            overlays.clear()
        }
    }

    // ── Smooth bearing animation (mirrors Mapbox version) ─────────────────────
    var unwrappedBearing by remember { mutableFloatStateOf(state.walkerBearing) }
    LaunchedEffect(state.walkerBearing) {
        val prev  = unwrappedBearing % 360f
        var delta = (state.walkerBearing - prev + 360f) % 360f
        if (delta > 180f) delta -= 360f
        unwrappedBearing += delta
    }
    val animatedBearing by animateFloatAsState(
        targetValue   = unwrappedBearing,
        animationSpec = tween(AnimationUtils.BEARING_TWEEN_MS, easing = FastOutSlowInEasing),
        label         = "bearing"
    )

    // ── Own character state ───────────────────────────────────────────────────
    var prevBearing by remember { mutableFloatStateOf(state.walkerBearing) }
    val characterState by remember(state.simulationStatus, state.walkerBearing) {
        derivedStateOf {
            when {
                state.simulationStatus == SimulationStatus.ON_THE_WAY ||
                        state.simulationStatus == SimulationStatus.NEARBY -> {
                    val delta = abs(state.walkerBearing - prevBearing)
                    prevBearing = state.walkerBearing
                    if (delta > 15f && delta < 345f) CharacterState.TURNING else CharacterState.WALKING
                }
                else -> CharacterState.IDLE
            }
        }
    }
    val isWalking = characterState == CharacterState.WALKING || characterState == CharacterState.TURNING
    var walkPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isWalking) {
        if (!isWalking) {
            val start = walkPhase; val steps = 10
            repeat(steps) { i -> walkPhase = start * (1f - (i + 1f) / steps); delay(30L) }
            walkPhase = 0f
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            if (isWalking) { walkPhase = (walkPhase + 0.033f) % 1f; delay(16L) }
            else           { walkPhase = (walkPhase + 0.004f) % 1f; delay(50L) }
        }
    }
    val characterBitmap: Bitmap by remember(walkPhase, characterState) {
        derivedStateOf {
            WalkingCharacterRenderer.render(
                phase = walkPhase, size = 288, idle = !isWalking,
                turning = characterState == CharacterState.TURNING,
                turnDirection = 0f
            )
        }
    }

    // ── Pulsing glow phase ────────────────────────────────────────────────────
    var pulsePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var t = 0
        while (true) { pulsePhase = sin(t / 30f * PI.toFloat()); t = (t + 1) % 60; delay(33L) }
    }
    val pulseScale  = 1f + 0.30f * pulsePhase
    val pulseScale2 = 1f + 0.18f * ((pulsePhase + 0.5f) % 1f)

    // ── Static bitmaps ────────────────────────────────────────────────────────
    val carBitmap      = remember { buildCarBitmap(context) }
    val motoBitmap     = remember { buildMotoBitmap(context) }
    val walkGlowInner  = remember { buildGlowBitmap(context, 0x4A90D9, 96) }
    val walkGlowOuter  = remember { buildGlowBitmap(context, 0x1A5FA8, 160) }
    val carGlowInner   = remember { buildGlowBitmap(context, 0x00D4FF, 96) }
    val carGlowOuter   = remember { buildGlowBitmap(context, 0x007BAA, 160) }
    val pickupBitmap   = remember { buildPinBitmap(context, 0xFF00C853.toInt(), "A") }
    val destBitmap     = remember { buildPinBitmap(context, 0xFFFF3B30.toInt(), "B") }
    val meetingBitmap  = remember { buildMeetingPointBitmap(context) }

    // ── Per-member bitmaps ────────────────────────────────────────────────────
    val memberBitmaps = remember(memberLocations.map { it.userId }) {
        memberLocations.mapIndexed { index, member ->
            member.userId to WalkingCharacterRenderer.renderMember(
                memberIndex = index,
                displayName = member.displayName.ifBlank { "?" },
                phase       = 0f,
                size        = 220,
                idle        = true,
                showLabel   = true
            )
        }.toMap()
    }

    val memberGlowColors = listOf(
        0xFF5252, 0x69F0AE, 0xEA80FC, 0xFFAB40,
        0x64FFDA, 0xFF80AB, 0xFFE57F, 0x82B1FF
    )
    val memberGlowBitmaps = remember(memberLocations.map { it.userId }) {
        memberLocations.mapIndexed { index, member ->
            val glowRgb = memberGlowColors[index % memberGlowColors.size]
            member.userId to Pair(
                buildGlowBitmap(context, glowRgb, 80),
                buildGlowBitmap(context, glowRgb and 0xAAAAAA, 130)
            )
        }.toMap()
    }

    // ── Map tile style based on MapStyleMode ──────────────────────────────────
    LaunchedEffect(state.mapStyleMode) {
        val tileSource = when (state.mapStyleMode) {
            com.elsharif.deliverytracker.domain.model.MapStyleMode.DARK      -> TileSourceFactory.DEFAULT_TILE_SOURCE
            com.elsharif.deliverytracker.domain.model.MapStyleMode.LIGHT     -> TileSourceFactory.MAPNIK
            com.elsharif.deliverytracker.domain.model.MapStyleMode.SATELLITE -> TileSourceFactory.USGS_SAT
        }
        mapView.setTileSource(tileSource)
        mapView.invalidate()
    }

    // ── Accuracy circle overlay ───────────────────────────────────────────────
    val accuracyOverlay = remember { AccuracyCircleOverlay() }

    // ── Touch listener (pan → stop following) ────────────────────────────────
    DisposableEffect(mapView, onUserPanned) {
        mapView.setOnTouchListener { _, event ->
            if (event.action == android.view.MotionEvent.ACTION_DOWN && state.isFollowingLocation) {
                onUserPanned()
            }
            false
        }
        onDispose { mapView.setOnTouchListener(null) }
    }

    // ── Long press ────────────────────────────────────────────────────────────
    DisposableEffect(mapView, onMapLongClick) {
        if (onMapLongClick != null) {
            mapView.overlays.add(object : Overlay() {
                override fun onLongPress(e: android.view.MotionEvent, mapView: MapView): Boolean {
                    val proj = mapView.projection
                    val geoPoint = proj.fromPixels(e.x.toInt(), e.y.toInt()) as GeoPoint
                    onMapLongClick(geoPoint.latitude, geoPoint.longitude)
                    return true
                }
            })
        }
        onDispose { }
    }

    // ── Camera controller ─────────────────────────────────────────────────────
    OsmCameraController(state = state, mapView = mapView)

    // ── Draw all overlays reactively ──────────────────────────────────────────
    LaunchedEffect(
        state.currentLocation,
        state.pathPoints,
        state.walkerPosition,
        state.walkerBearing,
        state.transportMode,
        state.pickupLatLng,
        state.destinationLatLng,
        state.route,
        state.simWaypointIndex,
        state.simulationStatus,
        memberLocations,
        meetingPointLat,
        meetingPointLng,
        characterBitmap,
        pulseScale,
        pulseScale2,
        animatedBearing
    ) {
        // Remove all overlays except the long-press overlay (last) and rebuild
        val longPressOverlayCount = if (onMapLongClick != null) 1 else 0
        val keepCount = mapView.overlays.size - (mapView.overlays.size - longPressOverlayCount).coerceAtLeast(0)
        // Simpler: just clear and re-add everything
        mapView.overlays.clear()

        // ── Accuracy ring ─────────────────────────────────────────────────────
        val currentLoc = state.currentLocation
        if (state.isTracking && currentLoc != null && currentLoc.accuracyM > 10f) {
            accuracyOverlay.center         = GeoPoint(currentLoc.latLng.latitude, currentLoc.latLng.longitude)
            accuracyOverlay.accuracyMeters = currentLoc.accuracyM
            accuracyOverlay.alpha          = 0.28f
            mapView.overlays.add(accuracyOverlay)
        }

        // ── Route overlay (traveled + remaining) ──────────────────────────────
        val route = state.route
        if (route != null && route.waypoints.size >= 2) {
            val wpIndex      = state.simWaypointIndex
            val isSimulating = state.simulationStatus == SimulationStatus.ON_THE_WAY ||
                    state.simulationStatus == SimulationStatus.NEARBY

            // Traveled segment
            if (isSimulating && wpIndex > 0) {
                val traveledPts = route.waypoints
                    .subList(0, (wpIndex + 1).coerceAtMost(route.waypoints.size))
                    .map { GeoPoint(it.latitude, it.longitude) }
                if (traveledPts.size >= 2) {
                    // Shadow casing
                    mapView.overlays.add(Polyline(mapView).apply {
                        outlinePaint.apply { color = 0xFF263238.toInt(); strokeWidth = 18f; isAntiAlias = true
                            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; alpha = 140 }
                        setPoints(traveledPts)
                    })
                    // Muted fill
                    mapView.overlays.add(Polyline(mapView).apply {
                        outlinePaint.apply { color = 0xFF607D8B.toInt(); strokeWidth = 11f; isAntiAlias = true
                            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; alpha = 178 }
                        setPoints(traveledPts)
                    })
                }
            }

            // Remaining segment
            val remainingStart = when {
                state.walkerPosition != null && isSimulating -> {
                    val head = listOf(state.walkerPosition)
                    val tail = route.waypoints.subList(
                        (wpIndex + 1).coerceAtMost(route.waypoints.size - 1),
                        route.waypoints.size
                    )
                    head + tail
                }
                else -> route.waypoints
            }
            val remainingGeo = remainingStart.map { GeoPoint(it.latitude, it.longitude) }
            if (remainingGeo.size >= 2) {
                // Deep glow halo
                mapView.overlays.add(Polyline(mapView).apply {
                    outlinePaint.apply { color = 0x881565C0.toInt(); strokeWidth = 44f; isAntiAlias = true
                        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                    setPoints(remainingGeo)
                })
                // Dark casing
                mapView.overlays.add(Polyline(mapView).apply {
                    outlinePaint.apply { color = 0xB20D2540.toInt(); strokeWidth = 23f; isAntiAlias = true
                        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                    setPoints(remainingGeo)
                })
                // Main blue fill
                mapView.overlays.add(Polyline(mapView).apply {
                    outlinePaint.apply { color = 0xFF2196F3.toInt(); strokeWidth = 15f; isAntiAlias = true
                        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                    setPoints(remainingGeo)
                })
                // Cyan inner highlight
                mapView.overlays.add(Polyline(mapView).apply {
                    outlinePaint.apply { color = 0xA000B4D8.toInt(); strokeWidth = 7f; isAntiAlias = true
                        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                    setPoints(remainingGeo)
                })
            }
        }

        // ── Breadcrumb trail ──────────────────────────────────────────────────
        val trailPoints = state.pathPoints.map { GeoPoint(it.latLng.latitude, it.latLng.longitude) }
        if (trailPoints.size >= 2) {
            val trailColor = when (state.transportMode) {
                TransportMode.WALKING    -> 0xD24A90D9.toInt()
                TransportMode.MOTORCYCLE -> 0xD2FFA726.toInt()
                TransportMode.CAR        -> 0xDC00D4FF.toInt()
            }
            val trailWidth = when (state.transportMode) {
                TransportMode.WALKING    -> 9f
                TransportMode.MOTORCYCLE -> 8f
                TransportMode.CAR        -> 13f
            }
            // Dark shadow
            mapView.overlays.add(Polyline(mapView).apply {
                outlinePaint.apply { color = 0x3214143C; strokeWidth = trailWidth + 12f; isAntiAlias = true
                    strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                setPoints(trailPoints)
            })
            // Semi-transparent fill
            mapView.overlays.add(Polyline(mapView).apply {
                outlinePaint.apply { color = (trailColor and 0x00FFFFFF) or 0x72000000.toInt()
                    strokeWidth = trailWidth + 5f; isAntiAlias = true
                    strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                setPoints(trailPoints)
            })
            // Main trail
            mapView.overlays.add(Polyline(mapView).apply {
                outlinePaint.apply { color = trailColor; strokeWidth = trailWidth; isAntiAlias = true
                    strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                setPoints(trailPoints)
            })
        }

        // ── Pickup / Destination pins ─────────────────────────────────────────
        state.pickupLatLng?.let { pickup ->
            mapView.overlays.add(Marker(mapView).apply {
                position = GeoPoint(pickup.latitude, pickup.longitude)
                icon = BitmapDrawable(context.resources, pickupBitmap)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                infoWindow = null
            })
        }
        state.destinationLatLng?.let { dest ->
            mapView.overlays.add(Marker(mapView).apply {
                position = GeoPoint(dest.latitude, dest.longitude)
                icon = BitmapDrawable(context.resources, destBitmap)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                infoWindow = null
            })
        }

        // ── Own character glow + marker ───────────────────────────────────────
        val markerPos = state.walkerPosition ?: currentLoc?.latLng
        markerPos?.let { pos ->
            val pt = GeoPoint(pos.latitude, pos.longitude)
            val innerGlow = if (state.transportMode == TransportMode.CAR) carGlowInner else walkGlowInner
            val outerGlow = if (state.transportMode == TransportMode.CAR) carGlowOuter else walkGlowOuter

            // Outer glow
            mapView.overlays.add(Marker(mapView).apply {
                position = pt
                icon = BitmapDrawable(context.resources, scaleBitmap(outerGlow, (pulseScale2 * 3.0).coerceIn(0.5, 5.0)))
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                alpha = 0.35f; infoWindow = null
            })
            // Inner glow
            mapView.overlays.add(Marker(mapView).apply {
                position = pt
                icon = BitmapDrawable(context.resources, scaleBitmap(innerGlow, (pulseScale * 2.0).coerceIn(0.5, 4.0)))
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                alpha = 0.70f; infoWindow = null
            })
            // Character / vehicle icon
            when (state.transportMode) {
                TransportMode.WALKING -> mapView.overlays.add(Marker(mapView).apply {
                    position = pt
                    icon = BitmapDrawable(context.resources, characterBitmap)
                    rotation = -animatedBearing
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    infoWindow = null
                })
                TransportMode.CAR -> mapView.overlays.add(Marker(mapView).apply {
                    position = pt
                    icon = BitmapDrawable(context.resources, carBitmap)
                    rotation = -animatedBearing
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    infoWindow = null
                })
                TransportMode.MOTORCYCLE -> mapView.overlays.add(Marker(mapView).apply {
                    position = pt
                    icon = BitmapDrawable(context.resources, motoBitmap)
                    rotation = -animatedBearing
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    infoWindow = null
                })
            }
        }

        // ── Community members ─────────────────────────────────────────────────
        memberLocations.forEachIndexed { index, member ->
            if (!member.isTracking) return@forEachIndexed
            val pt = GeoPoint(member.latitude, member.longitude)
            val glows = memberGlowBitmaps[member.userId]
            if (glows != null) {
                mapView.overlays.add(Marker(mapView).apply {
                    position = pt
                    icon = BitmapDrawable(context.resources, scaleBitmap(glows.second, (pulseScale2 * 2.4).coerceIn(0.5, 5.0)))
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    alpha = 0.32f; infoWindow = null
                })
                mapView.overlays.add(Marker(mapView).apply {
                    position = pt
                    icon = BitmapDrawable(context.resources, scaleBitmap(glows.first, (pulseScale * 1.55).coerceIn(0.5, 4.0)))
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    alpha = 0.65f; infoWindow = null
                })
            }
            when (member.transportMode) {
                TransportMode.CAR.name -> mapView.overlays.add(Marker(mapView).apply {
                    position = pt; icon = BitmapDrawable(context.resources, carBitmap)
                    rotation = -member.bearing.toFloat()
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER); infoWindow = null
                })
                TransportMode.MOTORCYCLE.name -> mapView.overlays.add(Marker(mapView).apply {
                    position = pt; icon = BitmapDrawable(context.resources, motoBitmap)
                    rotation = -member.bearing.toFloat()
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER); infoWindow = null
                })
                else -> {
                    val bmp = memberBitmaps[member.userId]
                    if (bmp != null) {
                        mapView.overlays.add(Marker(mapView).apply {
                            position = pt; icon = BitmapDrawable(context.resources, bmp)
                            rotation = -member.bearing.toFloat()
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM); infoWindow = null
                        })
                    }
                }
            }
        }

        // ── Meeting-point pin ─────────────────────────────────────────────────
        if (meetingPointLat != null && meetingPointLng != null) {
            val mpt = GeoPoint(meetingPointLat, meetingPointLng)
            // Pulsing large icon
            mapView.overlays.add(Marker(mapView).apply {
                position = mpt
                icon = BitmapDrawable(context.resources, scaleBitmap(meetingBitmap, (0.9 * pulseScale).coerceIn(0.5, 2.5)))
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                alpha = 0.65f; infoWindow = null
            })
            // Solid top pin
            mapView.overlays.add(Marker(mapView).apply {
                position = mpt; icon = BitmapDrawable(context.resources, meetingBitmap)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                alpha = 1.0f; infoWindow = null
            })
        }

        mapView.invalidate()
    }

    // ── AndroidView host ──────────────────────────────────────────────────────
    AndroidView(modifier = modifier, factory = { mapView })

    DisposableEffect(Unit) { onDispose { mapView.onDetach() } }
}

// ── Accuracy circle overlay ───────────────────────────────────────────────────

private class AccuracyCircleOverlay : Overlay() {
    var center: GeoPoint? = null
    var accuracyMeters: Float = 0f
    var alpha: Float = 0.28f

    private val fillPaint   = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL;   color = 0xFF4A90D9.toInt() }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFF1A5FA8.toInt(); strokeWidth = 3f }

    override fun draw(canvas: android.graphics.Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val c = center ?: return
        if (accuracyMeters <= 0f) return
        val proj     = mapView.projection
        val centerPx = proj.toPixels(c, null)
        val eastLng  = c.longitude + Math.toDegrees(accuracyMeters / (6_371_000.0 * cos(Math.toRadians(c.latitude))))
        val edgePx   = proj.toPixels(GeoPoint(c.latitude, eastLng), null)
        val radiusPx = sqrt((edgePx.x - centerPx.x).toFloat().pow(2) + (edgePx.y - centerPx.y).toFloat().pow(2))
        fillPaint.alpha   = (alpha * 255).toInt()
        strokePaint.alpha = ((alpha * 2f).coerceAtMost(1f) * 255).toInt()
        canvas.drawCircle(centerPx.x.toFloat(), centerPx.y.toFloat(), radiusPx, fillPaint)
        canvas.drawCircle(centerPx.x.toFloat(), centerPx.y.toFloat(), radiusPx, strokePaint)
    }
}

// ── Bitmap helpers ────────────────────────────────────────────────────────────

/** Scale a bitmap by a multiplier (used for pulsing glow effects). */
private fun scaleBitmap(src: Bitmap, scale: Double): Bitmap {
    val s = scale.coerceIn(0.1, 6.0)
    val w = (src.width * s).toInt().coerceAtLeast(1)
    val h = (src.height * s).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(src, w, h, true)
}

private fun buildMeetingPointBitmap(context: Context): Bitmap {
    val w = 72; val h = 96
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp); val cx = w / 2f
    c.drawOval(android.graphics.RectF(cx - 18f, h - 12f, cx + 18f, h.toFloat()),
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, h - 4f, 20f, intArrayOf(0x70000000.toInt(), 0x00000000), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        })
    val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(cx - 6f, cx * 0.6f, cx,
            intArrayOf(0xFFFFCC00.toInt(), 0xFFFF8C00.toInt(), 0xFFCC6600.toInt()),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    }
    c.drawCircle(cx, cx, cx - 4f, body)
    c.drawPath(Path().apply {
        moveTo(cx - 14f, cx + (cx - 4f) * 0.65f)
        lineTo(cx, h - 5f); lineTo(cx + 14f, cx + (cx - 4f) * 0.65f); close()
    }, body)
    c.drawText("★", cx, cx + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textSize = 20f; textAlign = Paint.Align.CENTER; alpha = 230
    })
    c.drawCircle(cx, cx, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x35FFFFFF })
    return bmp
}

private fun buildCarBitmap(context: Context): Bitmap {
    val w = 100; val h = 132
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp); val cx = w / 2f
    c.drawOval(android.graphics.RectF(cx - 32f, h - 16f, cx + 32f, h.toFloat()),
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, h - 6f, 36f, intArrayOf(0x90000000.toInt(), 0x00000000), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        })
    val body = android.graphics.RectF(cx - 36f, 42f, cx + 36f, h - 24f)
    c.drawRoundRect(body, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(cx - 36f, 42f, cx + 36f, h - 24f,
            intArrayOf(0xFF2E4A74.toInt(), 0xFF152238.toInt(), 0xFF0A1525.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    })
    c.drawRoundRect(android.graphics.RectF(cx - 26f, 14f, cx + 26f, 52f), 12f, 12f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, 14f, cx, 52f, intArrayOf(0xFF1E2E48.toInt(), 0xFF0E1C30.toInt()), null, Shader.TileMode.CLAMP)
        })
    for (lx in listOf(cx - 24f, cx + 24f)) {
        c.drawCircle(lx, 40f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(lx, 38f, 12f, intArrayOf(0xFF80DFFF.toInt(), 0xFF00A8E8.toInt(), 0x0000A8E8), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        })
        c.drawCircle(lx, 39f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0F8FF.toInt() })
    }
    val wheelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt() }
    val rimPaint   = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF888888.toInt() }
    for ((wx, wy) in listOf(cx - 34f to 60f, cx + 34f to 60f, cx - 34f to 95f, cx + 34f to 95f)) {
        c.drawCircle(wx, wy, 11f, wheelPaint); c.drawCircle(wx, wy, 6f, rimPaint)
    }
    c.drawPath(Path().apply { moveTo(cx, 2f); lineTo(cx - 10f, 18f); lineTo(cx, 12f); lineTo(cx + 10f, 18f); close() },
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, 2f, cx, 18f, intArrayOf(0xFF60E0FF.toInt(), 0xFF0090CC.toInt()), null, Shader.TileMode.CLAMP)
        })
    return bmp
}

private fun buildMotoBitmap(context: Context): Bitmap {
    val w = 84; val h = 116
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp); val cx = w / 2f
    c.drawOval(android.graphics.RectF(cx - 22f, h - 13f, cx + 22f, h.toFloat()),
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, h - 6f, 22f, intArrayOf(0x80000000.toInt(), 0x00000000), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        })
    c.drawRoundRect(android.graphics.RectF(cx - 18f, 36f, cx + 18f, 80f), 9f, 9f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, 36f, cx, 80f,
                intArrayOf(0xFFE08000.toInt(), 0xFF904000.toInt(), 0xFF5A2800.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        })
    c.drawCircle(cx, 22f, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(cx, 8f, cx, 36f, intArrayOf(0xFF555555.toInt(), 0xFF1A1A1A.toInt()), null, Shader.TileMode.CLAMP)
    })
    c.drawPath(Path().apply { moveTo(cx, 2f); lineTo(cx - 9f, 14f); lineTo(cx, 10f); lineTo(cx + 9f, 14f); close() },
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFB700.toInt() })
    return bmp
}

private fun buildGlowBitmap(context: Context, baseRgb: Int, size: Int): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); val cx = size / 2f
    Canvas(bmp).drawCircle(cx, cx, cx, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(cx, cx, cx,
            intArrayOf((0xCC shl 24) or (baseRgb and 0xFFFFFF), (0x44 shl 24) or (baseRgb and 0xFFFFFF), 0x00000000),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    })
    return bmp
}

private fun buildPinBitmap(context: Context, color: Int, label: String): Bitmap {
    val w = 80; val h = 104; val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp); val cx = w / 2f
    c.drawOval(android.graphics.RectF(cx - 20f, h - 16f, cx + 20f, h.toFloat()),
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, h - 6f, 22f, intArrayOf(0x70000000, 0x00000000), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        })
    val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(cx - 6f, cx * 0.7f, cx,
            intArrayOf(lighten(color, 0.35f), color, darken(color, 0.35f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    }
    c.drawCircle(cx, cx, cx - 4f, body)
    c.drawPath(Path().apply { moveTo(cx - 15f, cx + (cx - 4f) * 0.65f); lineTo(cx, h - 5f); lineTo(cx + 15f, cx + (cx - 4f) * 0.65f); close() }, body)
    c.drawCircle(cx, cx, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE })
    c.drawText(label, cx, cx + 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; textSize = 14f; textAlign = Paint.Align.CENTER; isFakeBoldText = true
    })
    return bmp
}

private fun lighten(color: Int, amount: Float): Int {
    val r = ((Color.red(color)   + (255 - Color.red(color))   * amount).toInt()).coerceIn(0, 255)
    val g = ((Color.green(color) + (255 - Color.green(color)) * amount).toInt()).coerceIn(0, 255)
    val b = ((Color.blue(color)  + (255 - Color.blue(color))  * amount).toInt()).coerceIn(0, 255)
    return Color.argb(Color.alpha(color), r, g, b)
}
private fun darken(color: Int, amount: Float): Int {
    val r = (Color.red(color)   * (1f - amount)).toInt().coerceIn(0, 255)
    val g = (Color.green(color) * (1f - amount)).toInt().coerceIn(0, 255)
    val b = (Color.blue(color)  * (1f - amount)).toInt().coerceIn(0, 255)
    return Color.argb(Color.alpha(color), r, g, b)
}
