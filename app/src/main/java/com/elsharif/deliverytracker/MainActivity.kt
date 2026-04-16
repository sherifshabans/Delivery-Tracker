package com.elsharif.deliverytracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.elsharif.deliverytracker.ui.screen.*
import com.elsharif.deliverytracker.ui.theme.Background
import com.elsharif.deliverytracker.ui.theme.DeliveryTrackerTheme
import com.elsharif.deliverytracker.ui.viewmodel.AuthState
import com.elsharif.deliverytracker.ui.viewmodel.AuthViewModel
import com.elsharif.deliverytracker.ui.viewmodel.CommunityViewModel
import com.elsharif.deliverytracker.ui.viewmodel.MapViewModel
// ── Removed: import com.mapbox.common.MapboxOptions ──────────────────────────

sealed class Screen {
    object Splash                              : Screen()
    object Login                               : Screen()
    object Map                                 : Screen()
    data class CommunityDetail(val id: String) : Screen()
}

class MainActivity : ComponentActivity() {

    private val mapViewModel:       MapViewModel       by viewModels()
    private val authViewModel:      AuthViewModel      by viewModels()
    private val communityViewModel: CommunityViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // ── Removed: Mapbox token setup ────────────────────────────────────
        // val token = getString(R.string.mapbox_access_token)
        // MapboxOptions.accessToken = token
        // mapViewModel.setMapboxToken(token)
        // No token needed for OpenStreetMap / OSRM / Nominatim.

        setContent {
            DeliveryTrackerTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Background) {
                    AppNavHost(
                        mapViewModel       = mapViewModel,
                        authViewModel      = authViewModel,
                        communityViewModel = communityViewModel,
                        webClientId        = getString(R.string.default_web_client_id)
                    )
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(
    mapViewModel: MapViewModel,
    authViewModel: AuthViewModel,
    communityViewModel: CommunityViewModel,
    webClientId: String
) {
    val authState by authViewModel.authState.collectAsState()
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Splash) }
    var showCommunitiesSheet by remember { mutableStateOf(false) }

    LaunchedEffect(authState) {
        if (authState is AuthState.SignedIn) {
            val user = (authState as AuthState.SignedIn).user
            communityViewModel.setCurrentUser(user.uid, user.name, user.photoUrl)
        }
    }

    AnimatedContent(
        targetState    = currentScreen,
        transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(300)) },
        label          = "nav"
    ) { screen ->
        when (screen) {
            Screen.Splash -> SplashScreen {
                currentScreen = if (authState is AuthState.SignedIn) Screen.Map else Screen.Login
            }
            Screen.Login -> LoginScreen(
                authViewModel = authViewModel,
                webClientId   = webClientId,
                onSignedIn    = { currentScreen = Screen.Map }
            )
            Screen.Map -> MapScreenWithCommunities(
                mapViewModel             = mapViewModel,
                communityViewModel       = communityViewModel,
                authViewModel            = authViewModel,
                showCommunitiesSheet     = showCommunitiesSheet,
                onToggleCommunitiesSheet = { showCommunitiesSheet = !showCommunitiesSheet },
                onOpenCommunity = { id ->
                    communityViewModel.openCommunity(id)
                    currentScreen = Screen.CommunityDetail(id)
                },
                onSignOut = { authViewModel.signOut(); currentScreen = Screen.Login }
            )
            is Screen.CommunityDetail -> CommunityDetailScreen(
                communityId        = screen.id,
                communityViewModel = communityViewModel,
                mapViewModel       = mapViewModel,
                authViewModel      = authViewModel,
                onBack             = { currentScreen = Screen.Map }
            )
        }
    }
}

@Composable
private fun MapScreenWithCommunities(
    mapViewModel: MapViewModel,
    communityViewModel: CommunityViewModel,
    authViewModel: AuthViewModel,
    showCommunitiesSheet: Boolean,
    onToggleCommunitiesSheet: () -> Unit,
    onOpenCommunity: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val mapState by mapViewModel.state.collectAsState()

    LaunchedEffect(mapState.currentLocation) {
        mapState.currentLocation?.let { loc ->
            communityViewModel.updateCurrentLocation(
                lat     = loc.latLng.latitude,
                lng     = loc.latLng.longitude,
                bearing = loc.bearingDeg,
                speed   = loc.speedKmh,
                mode    = mapState.transportMode
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LiveTrackingScreen(viewModel = mapViewModel)

        FloatingActionButton(
            onClick        = onToggleCommunitiesSheet,
            containerColor = Color(0xCC121C2E),
            contentColor   = Color(0xFF00D4FF),
            shape          = CircleShape,
            modifier       = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 76.dp, bottom = 180.dp)
        ) {
            Icon(
                if (showCommunitiesSheet) Icons.Default.Close else Icons.Default.Group,
                contentDescription = "Communities"
            )
        }

        AnimatedVisibility(
            visible  = showCommunitiesSheet,
            enter    = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit     = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            CommunitiesSheet(
                viewModel       = communityViewModel,
                onCommunityOpen = onOpenCommunity,
                onClose         = onToggleCommunitiesSheet
            )
        }
    }
}
