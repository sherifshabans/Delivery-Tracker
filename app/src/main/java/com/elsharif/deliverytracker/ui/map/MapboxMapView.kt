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
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.elsharif.deliverytracker.domain.model.CharacterState
import com.elsharif.deliverytracker.domain.model.MapStyleMode
import com.elsharif.deliverytracker.domain.model.MemberLocation
import com.elsharif.deliverytracker.domain.model.SimulationStatus
import com.elsharif.deliverytracker.domain.model.TrackingState
import com.elsharif.deliverytracker.domain.model.TransportMode
import com.elsharif.deliverytracker.ui.components.WalkingCharacterRenderer
import com.elsharif.deliverytracker.utils.AnimationUtils
import com.mapbox.geojson.Point
import com.mapbox.maps.MapboxExperimental
import com.mapbox.maps.Style
import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.animation.viewport.rememberMapViewportState
import com.mapbox.maps.extension.compose.annotation.IconImage
import com.mapbox.maps.extension.compose.annotation.generated.PointAnnotation
import com.mapbox.maps.extension.compose.annotation.generated.PolylineAnnotation
import com.mapbox.maps.extension.compose.style.ColorValue
import com.mapbox.maps.extension.compose.style.DoubleValue
import com.mapbox.maps.extension.compose.style.BooleanValue
import com.mapbox.maps.extension.compose.style.MapStyle
import com.mapbox.maps.extension.compose.style.StringValue
import com.mapbox.maps.extension.compose.style.layers.Filter
import com.mapbox.maps.extension.compose.style.layers.generated.FillExtrusionLayer
import com.mapbox.maps.extension.compose.style.layers.generated.LineLayer
import com.mapbox.maps.extension.compose.style.sources.generated.rememberVectorSourceState
import com.mapbox.maps.extension.style.expressions.dsl.generated.eq
import com.mapbox.maps.extension.style.expressions.dsl.generated.get
import com.mapbox.maps.extension.style.expressions.dsl.generated.literal
import com.mapbox.maps.extension.style.layers.properties.generated.IconAnchor
import com.mapbox.maps.extension.style.layers.properties.generated.LineJoin
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import androidx.compose.ui.graphics.Color as ComposeColor

// ─────────────────────────────────────────────────────────────────────────────
//  MapboxTrackingView — v3
//
//  IMPROVEMENTS:
//   • Each community member gets a UNIQUE colored character (renderMember)
//     indexed by their position in the member list — guaranteed distinct
//   • Member icons are cached by (userId + phase bucket) to avoid per-frame
//     bitmap allocation flooding the GC
//   • Member bitmaps include a name initial badge for at-a-glance ID
//   • Own character pulse glow stays cyan; member glow matches jacket color
//   • Map long-press haptic-friendly hint updated
//   • Meeting-point pin uses a gold-star design instead of plain circle
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(MapboxExperimental::class)
@Composable
fun MapboxTrackingView(
    modifier: Modifier = Modifier,
    state: TrackingState,
    onUserPanned: () -> Unit,
    memberLocations: List<MemberLocation> = emptyList(),
    meetingPointLat: Double? = null,
    meetingPointLng: Double? = null,
    onMapLongClick: ((Double, Double) -> Unit)? = null,
    externalViewport: com.mapbox.maps.extension.compose.animation.viewport.MapViewportState? = null
) {
    val context = LocalContext.current

    val internalViewportState = rememberMapViewportState {
        setCameraOptions { zoom(3.5); pitch(0.0) }
    }
    val viewportState = externalViewport ?: internalViewportState

    if (externalViewport == null) {
        CameraController(state = state, viewportState = viewportState)
    }

    // ── Smooth bearing ────────────────────────────────────────────────────────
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
    val turnDirection by remember(characterState, state.walkerBearing) {
        derivedStateOf {
            if (characterState == CharacterState.TURNING) {
                val delta = (state.walkerBearing - prevBearing + 540f) % 360f - 180f
                if (delta > 0) 1f else -1f
            } else 0f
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
    val characterBitmap: Bitmap by remember(walkPhase, characterState, turnDirection) {
        derivedStateOf {
            WalkingCharacterRenderer.render(
                phase = walkPhase, size = 288, idle = !isWalking,
                turning = characterState == CharacterState.TURNING,
                turnDirection = turnDirection
            )
        }
    }
    val characterIcon by remember(characterBitmap) { derivedStateOf { IconImage(characterBitmap) } }

    // ── Triple-layer pulsing glow ─────────────────────────────────────────────
    var pulsePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var t = 0
        while (true) { pulsePhase = sin(t / 30f * PI.toFloat()); t = (t + 1) % 60; delay(33L) }
    }
    val pulseScale  = 1f + 0.30f * pulsePhase
    val pulseScale2 = 1f + 0.18f * ((pulsePhase + 0.5f) % 1f)

    // ── Meeting-point pulse ───────────────────────────────────────────────────
    val infiniteMeeting = rememberInfiniteTransition(label = "meeting_pulse")
    val meetingPulse by infiniteMeeting.animateFloat(
        0.75f, 1.35f,
        infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mp"
    )

    // ── Static bitmaps ────────────────────────────────────────────────────────
    val carBitmap      = remember { buildCarBitmap(context) }
    val motoBitmap     = remember { buildMotoBitmap(context) }
    val walkGlowInner  = remember { buildGlowBitmap(context, 0x4A90D9, 96) }
    val walkGlowOuter  = remember { buildGlowBitmap(context, 0x1A5FA8, 160) }
    val carGlowInner   = remember { buildGlowBitmap(context, 0x00D4FF, 96) }
    val carGlowOuter   = remember { buildGlowBitmap(context, 0x007BAA, 160) }
    val pickupBitmap   = remember { buildPinBitmap(context, 0xFF00C853.toInt(), "A") }
    val destBitmap     = remember { buildPinBitmap(context, 0xFFFF3B30.toInt(), "B") }
    val gpsBitmap      = remember { buildGpsDotBitmap(context) }
    val accuracyBitmap = remember { buildAccuracyRingBitmap(context) }
    val meetingBitmap  = remember { buildMeetingPointBitmap(context) }

    val carIcon      = remember(carBitmap)      { IconImage(carBitmap) }
    val motoIcon     = remember(motoBitmap)     { IconImage(motoBitmap) }
    val walkGlowIn   = remember(walkGlowInner)  { IconImage(walkGlowInner) }
    val walkGlowOut_ = remember(walkGlowOuter)  { IconImage(walkGlowOuter) }
    val carGlowIn    = remember(carGlowInner)   { IconImage(carGlowInner) }
    val carGlowOut_  = remember(carGlowOuter)   { IconImage(carGlowOuter) }
    val pickupIcon   = remember(pickupBitmap)   { IconImage(pickupBitmap) }
    val destIcon     = remember(destBitmap)     { IconImage(destBitmap) }
    val gpsIcon      = remember(gpsBitmap)      { IconImage(gpsBitmap) }
    val accIcon      = remember(accuracyBitmap) { IconImage(accuracyBitmap) }
    val meetingIcon  = remember(meetingBitmap)  { IconImage(meetingBitmap) }

    // ── Per-member bitmaps — generated ONCE per member, not per frame ─────────
    // Key: userId → (bitmap, iconImage)
    // We rebuild only when memberLocations list composition changes.
    val memberIcons = remember(memberLocations.map { it.userId }) {
        memberLocations.mapIndexed { index, member ->
            val bmp  = WalkingCharacterRenderer.renderMember(
                memberIndex = index,
                displayName = member.displayName.ifBlank { "?" },
                phase       = 0f,
                size        = 220,
                idle        = true,
                showLabel   = true
            )
            member.userId to IconImage(bmp)
        }.toMap()
    }

    // Per-member glow bitmaps (color matches jacket palette index)
    // Palette glow colors matching WalkingCharacterRenderer.MEMBER_PALETTES[i][3]
    val memberGlowColors = listOf(
        0xFF5252, 0x69F0AE, 0xEA80FC, 0xFFAB40,
        0x64FFDA, 0xFF80AB, 0xFFE57F, 0x82B1FF
    )
    val memberGlowBitmaps = remember(memberLocations.map { it.userId }) {
        memberLocations.mapIndexed { index, member ->
            val glowRgb = memberGlowColors[index % memberGlowColors.size]
            val inner   = buildGlowBitmap(context, glowRgb, 80)
            val outer   = buildGlowBitmap(context, glowRgb and 0xAAAAAA, 130)
            member.userId to Pair(IconImage(inner), IconImage(outer))
        }.toMap()
    }

    // ── Style URI ─────────────────────────────────────────────────────────────
    val styleUri = remember(state.mapStyleMode) {
        when (state.mapStyleMode) {
            MapStyleMode.DARK      -> "mapbox://styles/mapbox/navigation-night-v1"
            MapStyleMode.LIGHT     -> "mapbox://styles/mapbox/navigation-day-v1"
            MapStyleMode.SATELLITE -> Style.SATELLITE_STREETS
        }
    }

    val trafficSource  = rememberVectorSourceState { url = StringValue("mapbox://mapbox.mapbox-traffic-v1") }
    val buildingSource = rememberVectorSourceState { url = StringValue("mapbox://mapbox.mapbox-streets-v8") }

    val trailPoints = remember(state.pathPoints) {
        state.pathPoints.map { Point.fromLngLat(it.latLng.longitude, it.latLng.latitude) }
    }
    val trailColor = remember(state.transportMode) {
        when (state.transportMode) {
            TransportMode.WALKING    -> ComposeColor(Color.argb(210, 74, 144, 217))
            TransportMode.MOTORCYCLE -> ComposeColor(Color.argb(210, 255, 167, 38))
            TransportMode.CAR        -> ComposeColor(Color.argb(220, 0, 212, 255))
        }
    }
    val trailWidth = remember(state.transportMode) {
        when (state.transportMode) {
            TransportMode.WALKING    -> 4.5
            TransportMode.MOTORCYCLE -> 4.0
            TransportMode.CAR        -> 6.5
        }
    }

    // ── Map ───────────────────────────────────────────────────────────────────
    MapboxMap(
        modifier         = modifier,
        mapViewportState = viewportState,
        style = {
            MapStyle(style = styleUri)

            // 3D buildings
            if (state.is3DMode) {
                FillExtrusionLayer(sourceState = buildingSource, layerId = "3d-buildings-extrusion") {
                    sourceLayer = StringValue("building")
                    filter = Filter(eq { get { literal("extrude") }; literal("true") })
                    fillExtrusionColor = ColorValue(when (state.mapStyleMode) {
                        MapStyleMode.DARK      -> ComposeColor(0xFF22304A)
                        MapStyleMode.LIGHT     -> ComposeColor(0xFFCED4DE)
                        MapStyleMode.SATELLITE -> ComposeColor(0xFF354560)
                    })
                    fillExtrusionHeight  = DoubleValue(get { literal("height") })
                    fillExtrusionBase    = DoubleValue(get { literal("min_height") })
                    fillExtrusionOpacity = DoubleValue(0.90)
                    fillExtrusionVerticalGradient          = BooleanValue(true)
                    fillExtrusionAmbientOcclusionIntensity = DoubleValue(0.40)
                    fillExtrusionAmbientOcclusionRadius    = DoubleValue(4.0)
                }
            }

            // Traffic (satellite mode)
            if (state.mapStyleMode == MapStyleMode.SATELLITE) {
                LineLayer(sourceState = trafficSource, layerId = "traffic-low") {
                    sourceLayer = StringValue("traffic")
                    filter = Filter(eq { get { literal("congestion") }; literal("low") })
                    lineColor = ColorValue(ComposeColor(0xFF4CAF50)); lineWidth = DoubleValue(3.2); lineOpacity = DoubleValue(0.85)
                }
                LineLayer(sourceState = trafficSource, layerId = "traffic-moderate") {
                    sourceLayer = StringValue("traffic")
                    filter = Filter(eq { get { literal("congestion") }; literal("moderate") })
                    lineColor = ColorValue(ComposeColor(0xFFFFC107)); lineWidth = DoubleValue(3.4); lineOpacity = DoubleValue(0.88)
                }
                LineLayer(sourceState = trafficSource, layerId = "traffic-heavy") {
                    sourceLayer = StringValue("traffic")
                    filter = Filter(eq { get { literal("congestion") }; literal("heavy") })
                    lineColor = ColorValue(ComposeColor(0xFFFF5722)); lineWidth = DoubleValue(3.8); lineOpacity = DoubleValue(0.90)
                }
                LineLayer(sourceState = trafficSource, layerId = "traffic-severe") {
                    sourceLayer = StringValue("traffic")
                    filter = Filter(eq { get { literal("congestion") }; literal("severe") })
                    lineColor = ColorValue(ComposeColor(0xFFE53935)); lineWidth = DoubleValue(4.5); lineOpacity = DoubleValue(0.95)
                }
            }
        },
        onMapClickListener     = { onUserPanned(); false },
        onMapLongClickListener = { point ->
            onMapLongClick?.invoke(point.latitude(), point.longitude())
            true
        }
    ) {
        // Route overlay
        RouteOverlay(state = state)

        // Breadcrumb trail
        if (trailPoints.size >= 2) {
            PolylineAnnotation(points = trailPoints) {
                lineColor = ComposeColor(Color.argb(50, 20, 60, 160))
                lineWidth = trailWidth + 6.0; lineBlur = 4.0; lineJoin = LineJoin.ROUND
            }
            PolylineAnnotation(points = trailPoints) {
                lineColor = trailColor.copy(alpha = 0.45f)
                lineWidth = trailWidth + 2.5; lineBlur = 1.5; lineJoin = LineJoin.ROUND
            }
            PolylineAnnotation(points = trailPoints) {
                lineColor = trailColor; lineWidth = trailWidth; lineJoin = LineJoin.ROUND
            }
        }

        // Pickup / destination pins
        state.pickupLatLng?.let { pickup ->
            PointAnnotation(point = Point.fromLngLat(pickup.longitude, pickup.latitude)) {
                iconImage = pickupIcon; iconAnchor = IconAnchor.BOTTOM; iconSize = 1.0
            }
        }
        state.destinationLatLng?.let { dest ->
            PointAnnotation(point = Point.fromLngLat(dest.longitude, dest.latitude)) {
                iconImage = destIcon; iconAnchor = IconAnchor.BOTTOM; iconSize = 1.0
            }
        }

        // GPS accuracy ring
        val currentLoc = state.currentLocation
        if (state.isTracking && currentLoc != null && currentLoc.accuracyM > 10f) {
            PointAnnotation(point = Point.fromLngLat(currentLoc.latLng.longitude, currentLoc.latLng.latitude)) {
                iconImage = accIcon; iconAnchor = IconAnchor.CENTER
                iconSize = (currentLoc.accuracyM / 10.0).coerceIn(0.5, 5.0) * pulseScale; iconOpacity = 0.28
            }
        }

        // Own character glow + marker
        val markerPos = state.walkerPosition ?: currentLoc?.latLng
        markerPos?.let { pos ->
            val innerGlow = if (state.transportMode == TransportMode.CAR) carGlowIn else walkGlowIn
            val outerGlow = if (state.transportMode == TransportMode.CAR) carGlowOut_ else walkGlowOut_
            PointAnnotation(point = Point.fromLngLat(pos.longitude, pos.latitude)) {
                iconImage = outerGlow; iconAnchor = IconAnchor.CENTER
                iconSize = pulseScale2.toDouble() * 3.0; iconOpacity = 0.35
            }
            PointAnnotation(point = Point.fromLngLat(pos.longitude, pos.latitude)) {
                iconImage = innerGlow; iconAnchor = IconAnchor.CENTER
                iconSize = pulseScale.toDouble() * 2.0; iconOpacity = 0.70
            }
            when (state.transportMode) {
                TransportMode.WALKING -> PointAnnotation(point = Point.fromLngLat(pos.longitude, pos.latitude)) {
                    iconImage = characterIcon; iconAnchor = IconAnchor.BOTTOM
                    iconRotate = animatedBearing.toDouble(); iconSize = 0.62; iconOpacity = 1.0
                }
                TransportMode.CAR -> PointAnnotation(point = Point.fromLngLat(pos.longitude, pos.latitude)) {
                    iconImage = carIcon; iconAnchor = IconAnchor.CENTER
                    iconRotate = animatedBearing.toDouble(); iconSize = 1.0
                }
                TransportMode.MOTORCYCLE -> PointAnnotation(point = Point.fromLngLat(pos.longitude, pos.latitude)) {
                    iconImage = motoIcon; iconAnchor = IconAnchor.CENTER
                    iconRotate = animatedBearing.toDouble(); iconSize = 1.0
                }
            }
        }

        // ── Community member markers — UNIQUE character per member ────────────
        memberLocations.forEachIndexed { index, member ->
            if (!member.isTracking) return@forEachIndexed
            val pt = Point.fromLngLat(member.longitude, member.latitude)

            // Member-specific glow (color matches jacket)
            val glows = memberGlowBitmaps[member.userId]
            if (glows != null) {
                PointAnnotation(point = pt) {
                    iconImage = glows.second; iconAnchor = IconAnchor.CENTER
                    iconSize = pulseScale2.toDouble() * 2.4; iconOpacity = 0.32
                }
                PointAnnotation(point = pt) {
                    iconImage = glows.first; iconAnchor = IconAnchor.CENTER
                    iconSize = pulseScale.toDouble() * 1.55; iconOpacity = 0.65
                }
            }

            // Character or vehicle icon
            when (member.transportMode) {
                TransportMode.CAR.name -> PointAnnotation(point = pt) {
                    iconImage = carIcon; iconAnchor = IconAnchor.CENTER
                    iconRotate = member.bearing.toDouble(); iconSize = 0.85
                }
                TransportMode.MOTORCYCLE.name -> PointAnnotation(point = pt) {
                    iconImage = motoIcon; iconAnchor = IconAnchor.CENTER
                    iconRotate = member.bearing.toDouble(); iconSize = 0.80
                }
                else -> {
                    // Walking — use unique colored character with name badge
                    val memberIcon = memberIcons[member.userId]
                    if (memberIcon != null) {
                        PointAnnotation(point = pt) {
                            iconImage = memberIcon; iconAnchor = IconAnchor.BOTTOM
                            iconRotate = member.bearing.toDouble(); iconSize = 0.52; iconOpacity = 1.0
                        }
                    }
                }
            }
        }

        // ── Meeting-point pulsing pin ─────────────────────────────────────────
        if (meetingPointLat != null && meetingPointLng != null) {
            val mpt = Point.fromLngLat(meetingPointLng, meetingPointLat)
            PointAnnotation(point = mpt) {
                iconImage = meetingIcon; iconAnchor = IconAnchor.BOTTOM
                iconSize  = meetingPulse.toDouble(); iconOpacity = 0.65
            }
            PointAnnotation(point = mpt) {
                iconImage = meetingIcon; iconAnchor = IconAnchor.BOTTOM
                iconSize  = 0.90; iconOpacity = 1.0
            }
        }
    }
}

// ── Bitmap factories ──────────────────────────────────────────────────────────

private fun buildMeetingPointBitmap(context: Context): Bitmap {
    val w = 72; val h = 96
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp); val cx = w / 2f
    // Shadow
    c.drawOval(android.graphics.RectF(cx - 18f, h - 12f, cx + 18f, h.toFloat()),
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, h - 4f, 20f,
                intArrayOf(0x70000000.toInt(), 0x00000000), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        })
    // Pin body (gold gradient)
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
    // Star icon inside pin
    val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); alpha = 220 }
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
    c.drawRoundRect(android.graphics.RectF(cx - 19f, 18f, cx + 19f, 48f), 9f, 9f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx - 19f, 18f, cx + 19f, 48f, intArrayOf(0xFF1A3A6A.toInt(), 0xFF0A2245.toInt()), null, Shader.TileMode.CLAMP)
        })
    for (lx in listOf(cx - 24f, cx + 24f)) {
        c.drawCircle(lx, 40f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(lx, 38f, 12f, intArrayOf(0xFF80DFFF.toInt(), 0xFF00A8E8.toInt(), 0x0000A8E8), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        })
        c.drawCircle(lx, 39f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0F8FF.toInt() })
    }
    for (lx in listOf(cx - 28f, cx + 28f)) {
        c.drawRoundRect(android.graphics.RectF(lx - 8f, h - 36f, lx + 8f, h - 28f), 4f, 4f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(lx, h - 32f, 10f, intArrayOf(0xFFFF4444.toInt(), 0xFF880000.toInt()), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
            })
    }
    val wheelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt() }
    val rimPaint   = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF888888.toInt() }
    for ((wx, wy) in listOf(cx - 34f to 60f, cx + 34f to 60f, cx - 34f to 95f, cx + 34f to 95f)) {
        c.drawCircle(wx, wy, 11f, wheelPaint); c.drawCircle(wx, wy, 6f, rimPaint)
        c.drawCircle(wx, wy, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF444444.toInt() })
    }
    c.drawPath(Path().apply { moveTo(cx, 2f); lineTo(cx - 10f, 18f); lineTo(cx, 12f); lineTo(cx + 10f, 18f); close() },
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, 2f, cx, 18f, intArrayOf(0xFF60E0FF.toInt(), 0xFF0090CC.toInt()), null, Shader.TileMode.CLAMP)
        })
    c.drawRoundRect(body, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0A1520.toInt(); style = Paint.Style.STROKE; strokeWidth = 2f })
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
    c.drawOval(android.graphics.RectF(cx - 10f, 38f, cx + 10f, 55f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x25FFFFFF })
    c.drawCircle(cx, 22f, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(cx, 8f, cx, 36f, intArrayOf(0xFF555555.toInt(), 0xFF1A1A1A.toInt()), null, Shader.TileMode.CLAMP)
    })
    c.drawRoundRect(android.graphics.RectF(cx - 9f, 15f, cx + 9f, 28f), 5f, 5f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, 18f, 9f, intArrayOf(0xFFA0D0FF.toInt(), 0x40204080), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        })
    c.drawCircle(cx, 80f, 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt() })
    c.drawCircle(cx, 80f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF666666.toInt() })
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
    c.drawCircle(cx - 6f, cx - 8f, (cx - 4f) * 0.38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0x40FFFFFF })
    c.drawCircle(cx, cx - 1f, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.WHITE })
    c.drawText(label, cx, cx + 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; textSize = 14f; textAlign = Paint.Align.CENTER; isFakeBoldText = true
    })
    return bmp
}

private fun buildAccuracyRingBitmap(context: Context): Bitmap {
    val size = 80; val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); val cx = size / 2f
    Canvas(bmp).drawCircle(cx, cx, cx - 2f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF4A90D9.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f; alpha = 140 })
    return bmp
}

private fun buildGpsDotBitmap(context: Context): Bitmap {
    val size = 64; val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); val cx = size / 2f
    Canvas(bmp).drawCircle(cx, cx, cx, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(cx, cx, cx, intArrayOf(0xFF4A90D9.toInt(), 0x004A90D9), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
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