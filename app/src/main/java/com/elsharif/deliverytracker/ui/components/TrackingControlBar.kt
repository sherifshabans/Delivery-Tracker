package com.elsharif.deliverytracker.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * TrackingControlBar
 *
 * Pinned to the bottom of the screen.
 *
 * Idle state    → full-width "Start Tracking" button.
 * Tracking state → "Clear Trail" (outlined) + "Stop" (red) row.
 *
 * Uses [AnimatedContent] for a smooth crossfade + scale transition.
 */
@Composable
fun TrackingControlBar(
    isTracking: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onClearTrail: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0D1117).copy(alpha = 0.0f),
                        Color(0xFF0D1117).copy(alpha = 0.95f)
                    )
                )
            )
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState  = isTracking,
            transitionSpec = {
                fadeIn(tween(300)) + scaleIn(
                    animationSpec = tween(300),
                    initialScale = 0.92f
                ) togetherWith
                        fadeOut(tween(200)) + scaleOut(
                    animationSpec = tween(200),
                    targetScale = 0.92f
                )    },
            label = "control_bar_state"
        ) { tracking ->
            if (tracking) {
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick  = onClearTrail,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape  = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color.White.copy(alpha = 0.7f)
                        )
                    ) {
                        Icon(
                            imageVector        = Icons.Default.Delete,
                            contentDescription = null,
                            modifier           = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Clear Trail", fontSize = 14.sp)
                    }

                    Button(
                        onClick  = onStop,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape  = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C))
                    ) {
                        Icon(
                            imageVector        = Icons.Default.Stop,
                            contentDescription = null,
                            modifier           = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Stop", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Button(
                    onClick  = onStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape  = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
                ) {
                    Icon(
                        imageVector        = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier           = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text       = "Start Tracking",
                        fontSize   = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
