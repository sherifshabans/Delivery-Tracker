package com.elsharif.deliverytracker.ui.screen

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val SPLASH_BG_TOP    = Color(0xFF080C14)
private val SPLASH_BG_BOTTOM = Color(0xFF0D1828)
private val SPLASH_CYAN      = Color(0xFF00D4FF)

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(200)
        visible = true
        delay(1_800)
        onFinished()
    }

    val scale by animateFloatAsState(
        targetValue   = if (visible) 1f else 0.6f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
        label         = "splash_scale"
    )
    val alpha by animateFloatAsState(
        targetValue   = if (visible) 1f else 0f,
        animationSpec = tween(600),
        label         = "splash_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SPLASH_BG_TOP, SPLASH_BG_BOTTOM))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier            = Modifier.scale(scale),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val infiniteTransition = rememberInfiniteTransition(label = "pulse")
            val pulse by infiniteTransition.animateFloat(
                0.85f, 1.15f,
                infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "pulse_scale"
            )
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .scale(pulse)
                    .background(
                        Brush.radialGradient(listOf(SPLASH_CYAN.copy(alpha = 0.22f), Color.Transparent)),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("📍", fontSize = 44.sp)
            }
            Text("DeliveryTracker", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Track. Share. Arrive.", color = SPLASH_CYAN.copy(alpha = 0.80f * alpha), fontSize = 14.sp)
        }
    }
}
