package com.elsharif.deliverytracker.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elsharif.deliverytracker.domain.model.MapStyleMode
import com.elsharif.deliverytracker.domain.model.SearchSuggestion
import com.elsharif.deliverytracker.domain.model.SimulationStatus
import com.elsharif.deliverytracker.domain.model.TrackingState
import com.elsharif.deliverytracker.ui.components.PermissionHandler
import com.elsharif.deliverytracker.ui.components.SpeedDashboard
import com.elsharif.deliverytracker.ui.components.TrackingControlBar
// ── Changed: import OsmTrackingView instead of MapboxTrackingView ──────────────
import com.elsharif.deliverytracker.ui.map.OsmTrackingView
import com.elsharif.deliverytracker.ui.viewmodel.MapViewModel

// ── Design Tokens — Ultra Premium Dark ────────────────────────────────────────

private val BG_VOID       = Color(0xFF080C14)
private val BG_SURFACE    = Color(0xFF0F1622)
private val BG_CARD       = Color(0xE6121C2E)
private val BG_GLASS      = Color(0xCC0D1525)
private val BG_CHIP       = Color(0xFF1A2540)

private val ACCENT_CYAN   = Color(0xFF00D4FF)
private val ACCENT_BLUE   = Color(0xFF1A8FFF)
private val ACCENT_GREEN  = Color(0xFF00E676)
private val ACCENT_RED    = Color(0xFFFF4444)
private val ACCENT_GOLD   = Color(0xFFFFCC00)

private val TEXT_PRIMARY   = Color(0xFFF0F4FF)
private val TEXT_SECONDARY = Color(0xFF6B7A99)
private val TEXT_DIM       = Color(0xFF3D4E6B)

private val DIVIDER        = Color(0x14FFFFFF)

private val GradientCyan   = Brush.linearGradient(listOf(ACCENT_CYAN, ACCENT_BLUE))
private val GradientGreen  = Brush.linearGradient(listOf(ACCENT_GREEN, Color(0xFF00B050)))
private val GradientRed    = Brush.linearGradient(listOf(ACCENT_RED,   Color(0xFFCC1111)))

/**
 * LiveTrackingScreen  —  Ultra-Premium Edition (OSM version)
 *
 * Identical to the Mapbox version in every visible way.
 * Only change: MapboxTrackingView → OsmTrackingView.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTrackingScreen(viewModel: MapViewModel) {
    val context = LocalContext.current
    val state   by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Short)
        }
    }

    PermissionHandler {
        Scaffold(
            snackbarHost   = { SnackbarHost(snackbarHostState) },
            containerColor = Color.Transparent
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(BG_VOID)
            ) {
                // Layer 1: Map  (OsmTrackingView — same API surface as MapboxTrackingView)
                OsmTrackingView(
                    modifier     = Modifier.fillMaxSize(),
                    state        = state,
                    onUserPanned = { viewModel.onUserPanned() }
                )

                // Layer 2: Search panel
                SearchPanel(
                    state            = state,
                    onPickupChanged  = { viewModel.onPickupQueryChanged(it) },
                    onDestChanged    = { viewModel.onDestinationQueryChanged(it) },
                    onPickupSelected = { viewModel.selectPickup(it) },
                    onDestSelected   = { viewModel.selectDestination(it) },
                    modifier         = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 20.dp, start = 16.dp, end = 16.dp)
                )

                // Layer 3: FAB column
                FabColumn(
                    state         = state,
                    onRecenter    = { viewModel.recenterOnUser() },
                    onToggle3D    = { viewModel.toggle3DMode() },
                    onCycleStyle  = { viewModel.cycleMapStyle() },
                    onToggleTrack = {
                        if (state.isTracking) viewModel.stopTracking(context)
                        else                  viewModel.startTracking(context)
                    },
                    onReset = { viewModel.resetTrip() },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp)
                )

                // Layer 4: Bottom sheet
                AnimatedContent(
                    targetState  = state.route != null || state.simulationStatus != SimulationStatus.IDLE,
                    transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(250)) },
                    modifier     = Modifier.align(Alignment.BottomCenter),
                    label        = "bottom_content"
                ) { hasRoute ->
                    if (hasRoute) {
                        TripBottomSheet(
                            state          = state,
                            onStartWalking = { viewModel.startSimulation() },
                            onStopWalking  = { viewModel.stopSimulation() },
                            onSpeedChange  = { viewModel.setSimSpeed(it) }
                        )
                    } else if (state.isTracking) {
                        Column {
                            SpeedDashboard(
                                state    = state,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                            TrackingControlBar(
                                isTracking   = state.isTracking,
                                onStart      = { viewModel.startTracking(context) },
                                onStop       = { viewModel.stopTracking(context) },
                                onClearTrail = { viewModel.clearTrail() }
                            )
                        }
                    } else {
                        TrackingControlBar(
                            isTracking   = state.isTracking,
                            onStart      = { viewModel.startTracking(context) },
                            onStop       = { viewModel.stopTracking(context) },
                            onClearTrail = { viewModel.clearTrail() }
                        )
                    }
                }

                // Layer 5: Route-loading overlay
                if (state.simulationStatus == SimulationStatus.LOADING_ROUTE) {
                    LoadingOverlay()
                }
            }
        }
    }
}

// ── FAB Column ─────────────────────────────────────────────────────────────────

@Composable
private fun FabColumn(
    state: TrackingState,
    onRecenter: () -> Unit,
    onToggle3D: () -> Unit,
    onCycleStyle: () -> Unit,
    onToggleTrack: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Column(
        modifier            = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.End
    ) {
        AnimatedVisibility(
            visible = !state.isFollowingLocation,
            enter   = scaleIn(spring(Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit    = scaleOut(tween(150)) + fadeOut()
        ) {
            PremiumFab(icon = Icons.Default.MyLocation, tint = ACCENT_CYAN, label = "Re-center", onClick = onRecenter)
        }

        StaggeredFab(visible = visible, delay = 0) {
            PremiumFab(
                icon    = if (state.is3DMode) Icons.Default.Layers else Icons.Default.LayersClear,
                tint    = if (state.is3DMode) ACCENT_CYAN else TEXT_SECONDARY,
                label   = if (state.is3DMode) "Flat map" else "3D map",
                onClick = onToggle3D
            )
        }
        StaggeredFab(visible = visible, delay = 70) {
            PremiumFab(
                icon  = when (state.mapStyleMode) {
                    MapStyleMode.DARK      -> Icons.Default.WbSunny
                    MapStyleMode.LIGHT     -> Icons.Default.Satellite
                    MapStyleMode.SATELLITE -> Icons.Default.Nightlight
                },
                tint  = when (state.mapStyleMode) {
                    MapStyleMode.DARK      -> ACCENT_GOLD
                    MapStyleMode.LIGHT     -> Color(0xFF4CAF50)
                    MapStyleMode.SATELLITE -> Color(0xFF90CAF9)
                },
                label   = "Style",
                onClick = onCycleStyle
            )
        }
        StaggeredFab(visible = visible, delay = 140) {
            PremiumFab(
                icon  = if (state.isTracking) Icons.Default.Stop else Icons.Default.PlayArrow,
                tint  = if (state.isTracking) ACCENT_RED else ACCENT_GREEN,
                label = if (state.isTracking) "Stop" else "Track",
                glowing   = state.isTracking,
                glowColor = if (state.isTracking) ACCENT_RED else ACCENT_GREEN,
                onClick   = onToggleTrack
            )
        }
        if (state.route != null || state.pickupLatLng != null) {
            StaggeredFab(visible = visible, delay = 210) {
                PremiumFab(icon = Icons.Default.Refresh, tint = ACCENT_RED, label = "Reset", onClick = onReset)
            }
        }
    }
}

@Composable
private fun StaggeredFab(visible: Boolean, delay: Int, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter   = scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), initialScale = 0f) +
                  fadeIn(tween(220, delayMillis = delay)),
        exit    = scaleOut(tween(130)) + fadeOut(tween(100))
    ) { content() }
}

@Composable
private fun PremiumFab(
    icon: ImageVector, tint: Color, label: String,
    glowing: Boolean = false, glowColor: Color = tint,
    onClick: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.90f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "fab_scale")
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(50.dp)
            .drawBehind {
                if (glowing) {
                    drawCircle(glowColor.copy(alpha = 0.25f), radius = size.minDimension * 0.70f)
                    drawCircle(glowColor.copy(alpha = 0.10f), radius = size.minDimension * 0.90f)
                }
            }
            .shadow(if (glowing) 12.dp else 6.dp, CircleShape, ambientColor = if (glowing) glowColor else Color.Black)
            .clip(CircleShape)
            .background(BG_GLASS)
            .clickable { pressed = true; onClick(); pressed = false },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
    }
}

// ── Search Panel ───────────────────────────────────────────────────────────────

@Composable
private fun SearchPanel(
    state: TrackingState,
    onPickupChanged: (String) -> Unit,
    onDestChanged: (String) -> Unit,
    onPickupSelected: (SearchSuggestion) -> Unit,
    onDestSelected: (SearchSuggestion) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(24.dp), ambientColor = ACCENT_CYAN.copy(alpha = 0.08f))
                .clip(RoundedCornerShape(24.dp))
                .background(BG_CARD)
                .drawBehind {
                    drawRoundRect(
                        brush  = Brush.linearGradient(listOf(ACCENT_CYAN.copy(0.35f), ACCENT_BLUE.copy(0.15f), Color.Transparent)),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx()),
                        style  = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f)
                    )
                }
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                SearchField(value = state.pickupQuery, placeholder = "From — your location",
                    onChange = onPickupChanged, isLoading = state.isSearchingPickup,
                    dotColor = ACCENT_GREEN, icon = Icons.Default.RadioButtonChecked)
                Row(modifier = Modifier.padding(start = 9.dp, top = 2.dp, bottom = 2.dp)) {
                    Spacer(modifier = Modifier.width(1.dp).height(16.dp).background(DIVIDER))
                }
                SearchField(value = state.destinationQuery, placeholder = "To — where are you going?",
                    onChange = onDestChanged, isLoading = state.isSearchingDestination,
                    dotColor = ACCENT_RED, icon = Icons.Default.Place)
            }
        }
        if (state.pickupSuggestions.isNotEmpty()) {
            SuggestionDropdown(state.pickupSuggestions, onPickupSelected)
        }
        if (state.destinationSuggestions.isNotEmpty()) {
            SuggestionDropdown(state.destinationSuggestions, onDestSelected)
        }
    }
}

@Composable
private fun SearchField(
    value: String, placeholder: String, onChange: (String) -> Unit,
    isLoading: Boolean, dotColor: Color, icon: ImageVector
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, contentDescription = null, tint = dotColor, modifier = Modifier.size(16.dp))
        TextField(
            value = value, onValueChange = onChange,
            placeholder = { Text(placeholder, color = TEXT_SECONDARY, fontSize = 14.sp, maxLines = 1) },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor   = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor   = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                cursorColor             = ACCENT_CYAN, focusedTextColor = TEXT_PRIMARY, unfocusedTextColor = TEXT_PRIMARY
            ),
            trailingIcon = if (isLoading) ({
                CircularProgressIndicator(Modifier.size(16.dp), color = ACCENT_CYAN, strokeWidth = 2.dp)
            }) else null,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SuggestionDropdown(suggestions: List<SearchSuggestion>, onSelect: (SearchSuggestion) -> Unit) {
    Spacer(Modifier.height(2.dp))
    Surface(shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
        color = BG_CARD, shadowElevation = 16.dp, modifier = Modifier.fillMaxWidth()) {
        LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
            items(suggestions) { s ->
                Row(modifier = Modifier.fillMaxWidth().clickable { onSelect(s) }
                    .padding(horizontal = 20.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Place, contentDescription = null, tint = TEXT_SECONDARY, modifier = Modifier.size(16.dp))
                    Column {
                        Text(s.name, color = TEXT_PRIMARY, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.address, color = TEXT_SECONDARY, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(color = DIVIDER, thickness = 0.5.dp)
            }
        }
    }
}

// ── Trip Bottom Sheet ──────────────────────────────────────────────────────────

@Composable
private fun TripBottomSheet(
    state: TrackingState,
    onStartWalking: () -> Unit,
    onStopWalking: () -> Unit,
    onSpeedChange: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(32.dp, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp), ambientColor = ACCENT_CYAN.copy(alpha = 0.10f))
            .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
            .background(BG_CARD)
            .drawBehind {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(Color.Transparent, ACCENT_CYAN.copy(0.4f), Color.Transparent)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(32.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f),
                    topLeft = Offset(0f, 0f), size = size
                )
            }
    ) {
        Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(modifier = Modifier.align(Alignment.CenterHorizontally)
                .width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
                .background(TEXT_DIM.copy(alpha = 0.6f)))

            AnimatedContent(targetState = state.statusLabel,
                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
                label = "status") { status ->
                Box(modifier = Modifier.clip(RoundedCornerShape(12.dp))
                    .background(ACCENT_CYAN.copy(alpha = 0.10f)).padding(horizontal = 14.dp, vertical = 7.dp)) {
                    Text(status, color = ACCENT_CYAN, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            state.route?.let { _ ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TripStat("Total",  state.distanceLabel,          ACCENT_BLUE)
                    StatDivider()
                    TripStat("Remain", state.remainingDistanceLabel, ACCENT_CYAN)
                    StatDivider()
                    TripStat("ETA",    state.etaLabel,               ACCENT_GREEN)
                }
                Box(modifier = Modifier.fillMaxWidth().height(8.dp)
                    .clip(RoundedCornerShape(4.dp)).background(TEXT_DIM.copy(alpha = 0.25f))) {
                    Box(modifier = Modifier.fillMaxWidth(state.progressFraction.coerceIn(0f, 1f))
                        .fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(GradientCyan))
                    Box(modifier = Modifier.align(Alignment.CenterStart)
                        .offset(x = ((state.progressFraction.coerceIn(0.05f, 1f)) * 300).dp - 6.dp)
                        .size(12.dp).clip(CircleShape).background(ACCENT_CYAN))
                }
            }

            if (state.simulationStatus == SimulationStatus.ON_THE_WAY ||
                state.simulationStatus == SimulationStatus.IDLE) {
                SpeedSelector(state.simSpeedMultiplier, onSpeedChange)
            }

            when (state.simulationStatus) {
                SimulationStatus.IDLE -> { if (state.route != null) GradientButton("▶   Start Walking", GradientGreen, onStartWalking) }
                SimulationStatus.ON_THE_WAY, SimulationStatus.NEARBY -> GradientButton("⏹   Stop", GradientRed, onStopWalking)
                SimulationStatus.ARRIVED -> Box(modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp)).background(ACCENT_GREEN.copy(alpha = 0.12f)).padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center) {
                    Text("🎉  Arrived!", color = ACCENT_GREEN, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                else -> Unit
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun TripStat(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TEXT_SECONDARY, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(3.dp))
        AnimatedContent(targetState = value, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(200)) }, label = "stat_$label") { v ->
            Text(v, color = accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable private fun StatDivider() {
    Box(modifier = Modifier.width(1.dp).height(36.dp).background(DIVIDER))
}

@Composable
private fun SpeedSelector(current: Int, onSelect: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Speed:", color = TEXT_SECONDARY, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterVertically))
        for (mult in listOf(1, 2, 5, 10)) {
            val sel = mult == current
            Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                .background(if (sel) ACCENT_CYAN.copy(alpha = 0.18f) else BG_CHIP)
                .clickable { onSelect(mult) }.padding(vertical = 9.dp),
                contentAlignment = Alignment.Center) {
                Text("×$mult", color = if (sel) ACCENT_CYAN else TEXT_SECONDARY, fontSize = 13.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun GradientButton(text: String, gradient: Brush, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "btn")
    Box(modifier = Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
        .shadow(12.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
        .background(gradient).clickable { pressed = true; onClick(); pressed = false }.padding(vertical = 15.dp),
        contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

// ── Loading Overlay ────────────────────────────────────────────────────────────

@Composable
private fun LoadingOverlay() {
    val infiniteTransition = rememberInfiniteTransition(label = "loading")
    val angle by infiniteTransition.animateFloat(0f, 360f,
        infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "spin")
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.50f)), contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = ACCENT_CYAN.copy(alpha = 0.3f))
            .clip(RoundedCornerShape(28.dp)).background(BG_CARD).padding(horizontal = 32.dp, vertical = 24.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = angle },
                    color = ACCENT_CYAN, strokeWidth = 2.5.dp)
                Column {
                    Text("Finding route", color = TEXT_PRIMARY, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Connecting to servers…", color = TEXT_SECONDARY, fontSize = 12.sp)
                }
            }
        }
    }
}
