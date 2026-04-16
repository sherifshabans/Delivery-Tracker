package com.elsharif.deliverytracker.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsharif.deliverytracker.domain.model.GpsQuality
import com.elsharif.deliverytracker.domain.model.TrackingState
import com.elsharif.deliverytracker.domain.model.TransportMode

// ── Design tokens ─────────────────────────────────────────────────────────────

private val GlassBackground  = Color(0xCC0D1117)   // ~80% opaque dark
private val AccentCyan       = Color(0xFF00D4FF)
private val AccentGreen      = Color(0xFF00C853)
private val AccentOrange     = Color(0xFFFF8C00)
private val TextMuted        = Color(0xFF8892A0)
private val DividerAlpha     = Color(0x1AFFFFFF)

/**
 * SpeedDashboard
 *
 * Premium glassmorphism HUD showing:
 *  - Current street name (reverse geocoded).
 *  - GPS signal quality indicator with icon + bars.
 *  - Transport mode with animated label.
 *  - Speed (large animated counter) + unit.
 *  - Max speed + avg speed chips.
 *  - Distance + elapsed time.
 *  - Pause indicator when auto-paused.
 */
@Composable
fun SpeedDashboard(
    state: TrackingState,
    modifier: Modifier = Modifier
) {
    val modeColor = rememberModeColor(state.transportMode)

    // Animate speed number
    val animatedSpeed by animateFloatAsState(
        targetValue   = state.speedKmh.toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label         = "speed_anim"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, GlassBackground, GlassBackground)
                )
            )
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            // ── Street name + GPS quality row ─────────────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                // Street name
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector        = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint               = AccentCyan,
                        modifier           = Modifier.size(14.dp)
                    )
                    AnimatedContent(
                        targetState  = state.currentStreetName.ifBlank { "Locating…" },
                        transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(300)) },
                        label = "street_name"
                    ) { name ->
                        Text(
                            text       = name,
                            color      = Color.White.copy(alpha = 0.85f),
                            fontSize   = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines   = 1
                        )
                    }
                }

                // GPS quality indicator
                GpsQualityWidget(quality = state.gpsQuality)
            }

            HorizontalDivider(color = DividerAlpha)

            // ── Mode icon + pause indicator ───────────────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PulsingDot(color = modeColor, isActive = state.isTracking && !state.isPaused)

                    AnimatedContent(
                        targetState  = state.transportMode,
                        transitionSpec = {
                            slideInVertically { -it } + fadeIn() togetherWith
                            slideOutVertically { it } + fadeOut()
                        },
                        label = "mode_label"
                    ) { mode ->
                        Text(
                            text       = "${mode.icon}  ${mode.label}",
                            color      = modeColor,
                            fontSize   = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Auto-pause badge
                AnimatedVisibility(
                    visible = state.isPaused,
                    enter   = fadeIn() + scaleIn(),
                    exit    = fadeOut() + scaleOut()
                ) {
                    Surface(
                        shape  = RoundedCornerShape(20.dp),
                        color  = Color(0xFFFF8C00).copy(alpha = 0.2f)
                    ) {
                        Text(
                            text     = "⏸ Paused",
                            color    = Color(0xFFFF8C00),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // ── Big speed display ─────────────────────────────────────────────
            Row(
                verticalAlignment     = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
                modifier              = Modifier.fillMaxWidth()
            ) {
                Text(
                    text       = "%.1f".format(animatedSpeed),
                    color      = Color.White,
                    fontSize   = 52.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 52.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text     = "km/h",
                    color    = TextMuted,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            HorizontalDivider(color = DividerAlpha)

            // ── Stats row: max speed, avg speed ──────────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MiniStatChip(
                    icon  = Icons.Default.Speed,
                    label = "Max",
                    value = "%.0f km/h".format(state.maxSpeedKmh),
                    tint  = Color(0xFFFF6060)
                )
                VerticalDivider(modifier = Modifier.height(32.dp), color = DividerAlpha)
                MiniStatChip(
                    icon  = Icons.Default.Speed,
                    label = "Avg",
                    value = "%.0f km/h".format(state.avgSpeedKmh),
                    tint  = Color(0xFFCE93D8)
                )
                if (state.transportMode == TransportMode.WALKING) {
                    VerticalDivider(modifier = Modifier.height(32.dp), color = DividerAlpha)
                    MiniStatChip(
                        icon  = Icons.Default.Timer,
                        label = "Cal",
                        value = "${state.caloriesBurned} kcal",
                        tint  = Color(0xFF80DEEA)
                    )
                }
            }

            HorizontalDivider(color = DividerAlpha)

            // ── Distance + elapsed ────────────────────────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatChip(
                    icon  = Icons.Default.Route,
                    label = state.distanceLabel,
                    tint  = Color(0xFF80DEEA)
                )
                StatChip(
                    icon  = Icons.Default.Timer,
                    label = state.elapsedLabel,
                    tint  = Color(0xFFCE93D8)
                )
            }
        }
    }
}

// ── Supporting composables ────────────────────────────────────────────────────

@Composable
private fun GpsQualityWidget(quality: GpsQuality) {
    val color = when (quality) {
        GpsQuality.EXCELLENT -> Color(0xFF00C853)
        GpsQuality.GOOD      -> Color(0xFF69F0AE)
        GpsQuality.FAIR      -> Color(0xFFFFD740)
        GpsQuality.POOR      -> Color(0xFFFF6D00)
        GpsQuality.NO_SIGNAL -> Color(0xFF616161)
    }
    val icon = when (quality) {
        GpsQuality.NO_SIGNAL -> Icons.Default.GpsOff
        GpsQuality.POOR      -> Icons.Default.GpsNotFixed
        else                 -> Icons.Default.GpsFixed
    }

    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector        = icon,
            contentDescription = "GPS ${quality.label}",
            tint               = color,
            modifier           = Modifier.size(14.dp)
        )
        // Signal bars
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (i in 1..4) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height((4 + i * 3).dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(
                            if (i <= quality.bars) color else color.copy(alpha = 0.2f)
                        )
                )
            }
        }
    }
}

@Composable
private fun StatChip(
    icon: ImageVector,
    label: String,
    tint: Color
) {
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector        = icon,
            contentDescription = null,
            tint               = tint,
            modifier           = Modifier.size(16.dp)
        )
        Text(
            text       = label,
            color      = Color.White,
            fontSize   = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun MiniStatChip(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text     = label,
            color    = TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
        AnimatedContent(
            targetState  = value,
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
            label = "stat_value"
        ) { v ->
            Text(
                text       = v,
                color      = tint,
                fontSize   = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PulsingDot(color: Color, isActive: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue  = if (isActive) 0.3f else 1f,
        targetValue   = 1f,
        animationSpec = infiniteRepeatable(
            animation  = tween(900, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = if (isActive) alpha else 0.4f))
    )
}

@Composable
private fun rememberModeColor(mode: TransportMode): Color = remember(mode) {
    when (mode) {
        TransportMode.WALKING    -> Color(0xFF66BB6A)
        TransportMode.MOTORCYCLE -> Color(0xFFFFA726)
        TransportMode.CAR        -> Color(0xFF00D4FF)
    }
}
