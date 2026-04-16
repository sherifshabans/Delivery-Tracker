package com.elsharif.deliverytracker.ui.map

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import com.elsharif.deliverytracker.domain.model.LatLng
import com.elsharif.deliverytracker.domain.model.SimulationStatus
import com.elsharif.deliverytracker.domain.model.TrackingState
import com.mapbox.geojson.Point
import com.mapbox.maps.MapboxExperimental
import com.mapbox.maps.extension.compose.annotation.generated.PolylineAnnotation
import com.mapbox.maps.extension.style.layers.properties.generated.LineJoin
import androidx.compose.ui.graphics.Color

/**
 * RouteOverlay — Premium AAA navigation-grade route renderer.
 *
 * Visual stack (back → front) for the REMAINING segment:
 *   1. Deep glow halo   — very wide, blurred, low opacity  (depth / atmosphere)
 *   2. Outer casing     — medium-wide dark stroke           (edge definition)
 *   3. Colour fill      — main route, pulsing alpha         (primary readability)
 *   4. Inner casing     — brighter stroke                   (border pop)
 *   5. Specular stripe  — 1 px white centre line            (premium "lit" look)
 *
 * TRAVELED portion uses a muted 2-layer treatment so the user can clearly
 * distinguish consumed vs remaining route at a glance.
 *
 * Animations:
 *   • pulseAlpha : remaining route breathes 75 % ↔ 100 % over 1.1 s
 *   • glowAlpha  : halo counter-pulses 22 % ↔ 48 % for extra life
 *
 * Must be called INSIDE a [MapboxMap] content lambda.
 */
@OptIn(MapboxExperimental::class)
@Composable
fun RouteOverlay(state: TrackingState) {

    val route     = state.route ?: return
    val waypoints = route.waypoints
    if (waypoints.size < 2) return

    // ── Split route into traveled / remaining ─────────────────────────────────
    val wpIndex      = state.simWaypointIndex
    val isSimulating = state.simulationStatus == SimulationStatus.ON_THE_WAY ||
            state.simulationStatus == SimulationStatus.NEARBY

    val traveledPoints: List<Point> = if (isSimulating && wpIndex > 0) {
        waypoints
            .subList(0, (wpIndex + 1).coerceAtMost(waypoints.size))
            .map { it.toPoint() }
    } else emptyList()

    val remainingStart: List<LatLng> = when {
        state.walkerPosition != null && isSimulating -> {
            val head = listOf(state.walkerPosition)
            val tail = waypoints.subList(
                (wpIndex + 1).coerceAtMost(waypoints.size - 1),
                waypoints.size
            )
            head + tail
        }
        else -> waypoints
    }
    val remainingPoints = remainingStart.map { it.toPoint() }

    // ── Animations ────────────────────────────────────────────────────────────
    val infinite = rememberInfiniteTransition(label = "routeAnim")

    // Core route pulse: 78 % → 100 % opacity
    val pulseAlpha by infinite.animateFloat(
        initialValue  = 0.78f,
        targetValue   = 1.00f,
        animationSpec = infiniteRepeatable(
            animation  = tween(1_100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "routePulse"
    )

    // Glow aura counter-pulse (opposite phase = more dynamic / alive)
    val glowAlpha by infinite.animateFloat(
        initialValue  = 0.48f,
        targetValue   = 0.22f,
        animationSpec = infiniteRepeatable(
            animation  = tween(1_100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    // ── Route colour palette ──────────────────────────────────────────────────
    // Electric blue — crisp and readable on every map style (dark/day/satellite)
    val routeBlue   = Color(0xFF2196F3)
    val routeCyan   = Color(0xFF00B4D8)
    val routeShadow = Color(0xFF0D2540)
    val glowColor   = Color(0xFF1565C0)

    // ── REMAINING route: 5-layer premium stack ────────────────────────────────
    if (remainingPoints.size >= 2) {

        // Layer 1 — Deep outer glow halo (atmospheric depth)
        PolylineAnnotation(points = remainingPoints) {
            lineColor   = glowColor.copy(alpha = glowAlpha)
            lineWidth   = 22.0
            lineBlur    = 8.0
            lineJoin    = LineJoin.ROUND
            lineOpacity = glowAlpha.toDouble()
        }

        // Layer 2 — Dark outer casing (edge definition + depth)
        PolylineAnnotation(points = remainingPoints) {
            lineColor   = routeShadow.copy(alpha = 0.70f)
            lineWidth   = 11.5
            lineJoin    = LineJoin.ROUND
            lineOpacity = 0.70
        }

        // Layer 3 — Main colour fill (primary, pulsing)
        PolylineAnnotation(points = remainingPoints) {
            lineColor   = routeBlue.copy(alpha = pulseAlpha)
            lineWidth   = 7.5
            lineJoin    = LineJoin.ROUND
            lineOpacity = pulseAlpha.toDouble()
        }

        // Layer 4 — Inner highlight border (cyan tint pop)
        PolylineAnnotation(points = remainingPoints) {
            lineColor   = routeCyan.copy(alpha = pulseAlpha * 0.65f)
            lineWidth   = 3.5
            lineJoin    = LineJoin.ROUND
            lineOpacity = (pulseAlpha * 0.65).toDouble()
        }

        // Layer 5 — Specular centre stripe (premium "lit from above" finish)
        PolylineAnnotation(points = remainingPoints) {
            lineColor   = Color.White.copy(alpha = pulseAlpha * 0.55f)
            lineWidth   = 1.2
            lineJoin    = LineJoin.ROUND
            lineOpacity = (pulseAlpha * 0.55).toDouble()
        }
    }

    // ── TRAVELED portion: 2-layer muted treatment ─────────────────────────────
    if (traveledPoints.size >= 2) {

        // Soft casing shadow
        PolylineAnnotation(points = traveledPoints) {
            lineColor   = Color(0xFF263238).copy(alpha = 0.55f)
            lineWidth   = 9.0
            lineJoin    = LineJoin.ROUND
            lineOpacity = 0.55
        }

        // Muted blue-grey fill — clearly "consumed" at a glance
        PolylineAnnotation(points = traveledPoints) {
            lineColor   = Color(0xFF607D8B).copy(alpha = 0.70f)
            lineWidth   = 5.5
            lineJoin    = LineJoin.ROUND
            lineOpacity = 0.70
        }
    }
}

// ── Extension ─────────────────────────────────────────────────────────────────

private fun LatLng.toPoint(): Point = Point.fromLngLat(longitude, latitude)
