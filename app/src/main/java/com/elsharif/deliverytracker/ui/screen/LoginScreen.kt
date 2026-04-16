package com.elsharif.deliverytracker.ui.screen

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsharif.deliverytracker.ui.viewmodel.AuthState
import com.elsharif.deliverytracker.ui.viewmodel.AuthViewModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException

private val LOGIN_BG      = Color(0xFF080C14)
private val LOGIN_SURFACE = Color(0xFF0F1622)
private val LOGIN_CYAN    = Color(0xFF00D4FF)
private val LOGIN_BLUE    = Color(0xFF1A8FFF)
private val LOGIN_WHITE   = Color(0xFFF0F4FF)
private val LOGIN_DIM     = Color(0xFF6B7A99)

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    webClientId: String,
    onSignedIn: () -> Unit
) {
    val context = LocalContext.current
    val state   by authViewModel.authState.collectAsState()

    LaunchedEffect(state) {
        if (state is AuthState.SignedIn) onSignedIn()
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                account.idToken?.let { authViewModel.signInWithGoogle(it) }
            } catch (_: ApiException) { }
        }
    }

    fun launchGoogleSignIn() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .requestProfile()
            .build()
        launcher.launch(GoogleSignIn.getClient(context, gso).signInIntent)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(LOGIN_BG, Color(0xFF0D1828)))),
        contentAlignment = Alignment.Center
    ) {
        // Background ambient glow
        Box(
            modifier = Modifier
                .size(360.dp)
                .background(Brush.radialGradient(listOf(LOGIN_CYAN.copy(alpha = 0.07f), Color.Transparent)), CircleShape)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            val pulse by rememberInfiniteTransition(label = "login_glow").animateFloat(
                0.9f, 1.1f,
                infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "p"
            )
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .scale(pulse)
                    .background(Brush.radialGradient(listOf(LOGIN_CYAN.copy(alpha = 0.18f), Color.Transparent)), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("📍", fontSize = 52.sp) }

            Text("DeliveryTracker", color = LOGIN_WHITE, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(
                "Track routes · Share live location\nChat with your community",
                color = LOGIN_DIM, fontSize = 14.sp, textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            val isLoading = state is AuthState.Loading
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(LOGIN_SURFACE)
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(LOGIN_CYAN.copy(0.5f), LOGIN_BLUE.copy(0.3f))),
                        RoundedCornerShape(18.dp)
                    )
                    .clickable(enabled = !isLoading) { launchGoogleSignIn() }
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = LOGIN_CYAN, strokeWidth = 2.dp)
                } else {
                    Row(
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("G", color = LOGIN_CYAN, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("Continue with Google", color = LOGIN_WHITE, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state is AuthState.Error) {
                Text(
                    (state as AuthState.Error).message,
                    color = Color(0xFFFF4444), fontSize = 12.sp, textAlign = TextAlign.Center
                )
            }
        }
    }
}
