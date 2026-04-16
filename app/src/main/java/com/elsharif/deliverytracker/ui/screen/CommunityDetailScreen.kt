package com.elsharif.deliverytracker.ui.screen

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsharif.deliverytracker.domain.model.ChatMessage
import com.elsharif.deliverytracker.domain.model.Community
import com.elsharif.deliverytracker.domain.model.MemberLocation
import com.elsharif.deliverytracker.domain.model.TransportMode
import com.elsharif.deliverytracker.ui.components.WalkingCharacterRenderer
import com.elsharif.deliverytracker.ui.viewmodel.AuthViewModel
import com.elsharif.deliverytracker.ui.viewmodel.CommunityUiState
import com.elsharif.deliverytracker.ui.viewmodel.CommunityViewModel
import com.elsharif.deliverytracker.ui.viewmodel.MapViewModel
import com.mapbox.geojson.Point
import com.mapbox.maps.CameraOptions
import com.mapbox.maps.MapboxExperimental
import com.mapbox.maps.extension.compose.animation.viewport.rememberMapViewportState
import com.mapbox.maps.plugin.animation.MapAnimationOptions
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private val CD_BG       = Color(0xFF080C14)
private val CD_CARD     = Color(0xE6121C2E)
private val CD_CHIP     = Color(0xFF1A2540)
private val CD_CYAN     = Color(0xFF00D4FF)
private val CD_BLUE     = Color(0xFF1A8FFF)
private val CD_GREEN    = Color(0xFF00E676)
private val CD_RED      = Color(0xFFFF4444)
private val CD_WHITE    = Color(0xFFF0F4FF)
private val CD_DIM      = Color(0xFF6B7A99)
private val CD_DIVIDER  = Color(0x14FFFFFF)
private val MSG_ME      = Color(0xFF1A3A5C)
private val MSG_OTHER   = Color(0xFF1A2030)

// Member jacket colors matching WalkingCharacterRenderer palette order
// [shirtA color as Compose Color]
private val MEMBER_JACKET_COLORS = listOf(
    Color(0xFFD42020), // Red
    Color(0xFF1AAD4A), // Green
    Color(0xFF7B2DD4), // Purple
    Color(0xFFD46B1A), // Orange
    Color(0xFF1AA3AD), // Teal
    Color(0xFFD41A6F), // Pink
    Color(0xFFC8A800), // Gold
    Color(0xFF1A8AD4)  // Steel Blue
)

@Composable
fun CommunityDetailScreen(
    communityId: String,
    communityViewModel: CommunityViewModel,
    mapViewModel: MapViewModel,
    authViewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val comState   by communityViewModel.state.collectAsState()
    val community  = comState.activeCommunity ?: return
    val currentUid = authViewModel.currentUserId ?: ""
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize().background(CD_BG)) {

        // ── Top bar ───────────────────────────────────────────────────────────
        Box(modifier = Modifier.fillMaxWidth().background(CD_CARD).statusBarsPadding()) {
            Row(
                modifier              = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = { communityViewModel.closeCommunity(); onBack() }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = CD_CYAN)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(community.name, color = CD_WHITE, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    // Live member count: sharing vs total
                    val sharingCount = comState.memberLocations.count { it.isTracking }
                    Text(
                        "${community.members.size} members · $sharingCount live · Code: ${community.code}",
                        color = CD_DIM, fontSize = 12.sp
                    )
                }
                val isSharing = comState.isSharingLocation
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSharing) CD_RED.copy(alpha = 0.18f) else CD_GREEN.copy(alpha = 0.14f))
                        .clickable {
                            if (isSharing) communityViewModel.stopSharingLocation()
                            else           communityViewModel.startSharingLocation()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Row(
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(
                                    if (isSharing) CD_RED else CD_GREEN.copy(alpha = 0.7f),
                                    CircleShape
                                )
                        )
                        Text(
                            if (isSharing) "Live" else "Offline",
                            color      = if (isSharing) CD_RED else CD_GREEN,
                            fontSize   = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // ── Tab row ───────────────────────────────────────────────────────────
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor   = CD_CARD,
            contentColor     = CD_CYAN,
            indicator = { tabPositions ->
                TabRowDefaults.Indicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = CD_CYAN
                )
            }
        ) {
            listOf("Map", "Chat", "Members").forEachIndexed { i, title ->
                Tab(
                    selected = selectedTab == i,
                    onClick  = { selectedTab = i },
                    text = {
                        Text(
                            title,
                            color    = if (selectedTab == i) CD_CYAN else CD_DIM,
                            fontSize = 13.sp
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            0 -> CommunityMapTab(comState, mapViewModel, communityViewModel)
            1 -> ChatTab(
                messages       = comState.messages,
                chatInput      = comState.chatInput,
                currentUid     = currentUid,
                onInputChanged = communityViewModel::onChatInputChanged,
                onSend         = communityViewModel::sendMessage
            )
            2 -> MembersTab(community, comState.memberLocations, currentUid)
        }
    }
}

// ── Community Map Tab ─────────────────────────────────────────────────────────

@SuppressLint("MissingPermission")
@OptIn(MapboxExperimental::class)
@Composable
private fun CommunityMapTab(
    comState: CommunityUiState,
    mapViewModel: MapViewModel,
    communityViewModel: CommunityViewModel
) {
    val context  = LocalContext.current
    val mapState by mapViewModel.state.collectAsState()

    val viewportState = rememberMapViewportState {
        setCameraOptions { zoom(3.5); pitch(0.0) }
    }

    LaunchedEffect(Unit) {
        val loc = getBestLocation(context)
        if (loc != null) {
            viewportState.flyTo(
                cameraOptions = CameraOptions.Builder()
                    .center(Point.fromLngLat(loc.second, loc.first))
                    .zoom(15.5)
                    .pitch(0.0)
                    .build(),
                animationOptions = MapAnimationOptions.mapAnimationOptions { duration(400L) }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        com.elsharif.deliverytracker.ui.map.MapboxTrackingView(
            modifier           = Modifier.fillMaxSize(),
            state              = mapState,
            onUserPanned       = { /* community map */ },
            memberLocations    = comState.memberLocations,
            meetingPointLat    = comState.meetingPointLat,
            meetingPointLng    = comState.meetingPointLng,
            onMapLongClick     = { lat, lng -> communityViewModel.setMeetingPoint(lat, lng) },
            externalViewport   = viewportState
        )

        // Meeting-point info banner
        if (comState.meetingPointLat != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                    .shadow(16.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(CD_CARD)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment    = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("📍", fontSize = 20.sp)
                    Column {
                        Text("Meeting Point", color = CD_CYAN, fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold)
                        Text(
                            "%.4f, %.4f".format(
                                comState.meetingPointLat,
                                comState.meetingPointLng
                            ),
                            color = CD_DIM, fontSize = 11.sp
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    // Clear meeting point button
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CD_RED.copy(0.15f))
                            .clickable { communityViewModel.setMeetingPoint(0.0, 0.0) }
                            .padding(6.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear",
                            tint = CD_RED, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        // Live members count bubble (bottom-left)
        val activeCount = comState.memberLocations.count { it.isTracking }
        if (activeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(CD_CARD.copy(alpha = 0.92f))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(7.dp).background(CD_GREEN, CircleShape))
                    Text("$activeCount live", color = CD_GREEN, fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Long-press hint (bottom-center)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Text(
                "Long-press to set meeting point",
                color    = CD_DIM,
                fontSize = 11.sp
            )
        }
    }
}

@SuppressLint("MissingPermission")
private fun getBestLocation(context: Context): Pair<Double, Double>? = try {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.FUSED_PROVIDER
    ).firstNotNullOfOrNull { provider ->
        if (!lm.isProviderEnabled(provider)) return@firstNotNullOfOrNull null
        val loc = lm.getLastKnownLocation(provider) ?: return@firstNotNullOfOrNull null
        if (loc.latitude != 0.0 || loc.longitude != 0.0)
            Pair(loc.latitude, loc.longitude)
        else null
    }
} catch (e: Exception) { null }

// ── Chat Tab ───────────────────────────────────────────────────────────────────

@Composable
private fun ChatTab(
    messages: List<ChatMessage>,
    chatInput: String,
    currentUid: String,
    onInputChanged: (String) -> Unit,
    onSend: () -> Unit
) {
    val listState = rememberLazyListState()
    val scope     = rememberCoroutineScope()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty())
            scope.launch { listState.animateScrollToItem(messages.size - 1) }
    }

    Column(modifier = Modifier.fillMaxSize()) {

        LazyColumn(
            state               = listState,
            modifier            = Modifier.weight(1f).padding(horizontal = 12.dp),
            contentPadding      = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Box(
                        modifier         = Modifier.fillMaxWidth().padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("💬", fontSize = 40.sp)
                            Text("No messages yet", color = CD_DIM, fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold)
                            Text(
                                "Say hello to your community!",
                                color     = CD_DIM.copy(alpha = 0.7f),
                                fontSize  = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            items(messages, key = { it.id }) { msg ->
                ChatBubble(msg = msg, isMe = msg.senderId == currentUid)
            }
        }

        // Input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CD_CARD)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .navigationBarsPadding(),
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextField(
                value         = chatInput,
                onValueChange = onInputChanged,
                placeholder   = { Text("Message…", color = CD_DIM) },
                modifier      = Modifier.weight(1f),
                singleLine    = false,
                maxLines      = 4,
                shape         = RoundedCornerShape(20.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor   = CD_CHIP,
                    unfocusedContainerColor = CD_CHIP,
                    focusedIndicatorColor   = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor        = CD_WHITE,
                    unfocusedTextColor      = CD_WHITE,
                    cursorColor             = CD_CYAN
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() })
            )
            IconButton(
                onClick  = onSend,
                enabled  = chatInput.isNotBlank(),
                modifier = Modifier
                    .size(46.dp)
                    .background(
                        if (chatInput.isNotBlank()) CD_CYAN else CD_DIM.copy(0.3f),
                        CircleShape
                    )
            ) {
                Icon(
                    Icons.Default.Send,
                    contentDescription = "Send",
                    tint     = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// ── Chat Bubble ────────────────────────────────────────────────────────────────

@Composable
private fun ChatBubble(msg: ChatMessage, isMe: Boolean) {
    val timeStr = remember(msg.timestamp) {
        msg.timestamp?.toDate()
            ?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(it) } ?: ""
    }

    val avatarGrad = remember(msg.senderName) {
        val colors = listOf(
            listOf(Color(0xFF00D4FF), Color(0xFF1A8FFF)),
            listOf(Color(0xFF00E676), Color(0xFF00B050)),
            listOf(Color(0xFFFF8C00), Color(0xFFCC4400)),
            listOf(Color(0xFFE040FB), Color(0xFF7B1FA2)),
            listOf(Color(0xFFFF4081), Color(0xFFC2185B)),
        )
        colors[(msg.senderName.hashCode().and(0x7FFFFFFF)) % colors.size]
    }
    val gradBrush = Brush.linearGradient(avatarGrad)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment     = Alignment.Bottom
    ) {
        if (!isMe) {
            AvatarCircle(name = msg.senderName, brush = gradBrush, size = 34)
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 270.dp)
        ) {
            Row(
                Modifier.padding(start = 4.dp, end = 4.dp, bottom = 3.dp),
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isMe) {
                    Text(
                        msg.senderName,
                        color      = avatarGrad[0],
                        fontSize   = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(timeStr, color = CD_DIM, fontSize = 10.sp)
                if (isMe) {
                    Text(
                        "You",
                        color      = CD_CYAN,
                        fontSize   = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(
                        RoundedCornerShape(
                            topStart    = if (isMe) 18.dp else 4.dp,
                            topEnd      = if (isMe) 4.dp  else 18.dp,
                            bottomStart = 18.dp,
                            bottomEnd   = 18.dp
                        )
                    )
                    .background(if (isMe) MSG_ME else MSG_OTHER)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(msg.text, color = CD_WHITE, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }

        if (isMe) {
            Spacer(Modifier.width(8.dp))
            AvatarCircle(
                name  = msg.senderName,
                brush = Brush.linearGradient(listOf(CD_CYAN, CD_BLUE)),
                size  = 34
            )
        }
    }
}

@Composable
private fun AvatarCircle(name: String, brush: Brush, size: Int) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .background(brush, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.firstOrNull()?.uppercase() ?: "?",
            color      = Color.White,
            fontSize   = (size * 0.42).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// ── Members Tab ────────────────────────────────────────────────────────────────
// Shows the unique colored character for each member so they can see
// what they'll look like on the map.

@Composable
private fun MembersTab(
    community: Community,
    memberLocations: List<MemberLocation>,
    currentUid: String
) {
    val locationByUid = remember(memberLocations) { memberLocations.associateBy { it.userId } }

    // Pre-generate member bitmaps once
    val memberBitmaps = remember(community.members) {
        community.members.mapIndexed { index, uid ->
            val name = community.memberNames[uid] ?: "?"
            val bmp  = WalkingCharacterRenderer.renderMember(
                memberIndex = index,
                displayName = name,
                phase       = 0f,
                size        = 120,
                idle        = true,
                showLabel   = false
            )
            uid to bmp
        }.toMap()
    }

    LazyColumn(
        contentPadding      = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(community.members) { uid ->
            val name     = community.memberNames[uid] ?: "Member"
            val isMe     = uid == currentUid
            val locInfo  = locationByUid[uid]
            val isOnline = locInfo?.isTracking == true
            val memberIndex = community.members.indexOf(uid)
            val jacketColor = if (isMe) CD_CYAN
            else MEMBER_JACKET_COLORS[memberIndex % MEMBER_JACKET_COLORS.size]

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isOnline) CD_CHIP.copy(alpha = 0.95f)
                        else CD_CHIP.copy(alpha = 0.65f)
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Character preview (mini bitmap)
                val bmp = memberBitmaps[uid]
                if (bmp != null && !isMe) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(jacketColor.copy(0.18f), Color.Transparent)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap         = bmp.asImageBitmap(),
                            contentDescription = name,
                            modifier       = Modifier.size(42.dp),
                            contentScale   = ContentScale.Fit
                        )
                    }
                } else {
                    // Own character — cyan circle with "You"
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(
                                Brush.radialGradient(listOf(CD_CYAN.copy(0.30f), Color.Transparent)),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            name.firstOrNull()?.uppercase() ?: "?",
                            color      = CD_CYAN,
                            fontSize   = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Name + status
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment    = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            name + if (isMe) " (you)" else "",
                            color      = CD_WHITE,
                            fontSize   = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (isOnline) {
                            Box(modifier = Modifier.size(7.dp).background(CD_GREEN, CircleShape))
                        }
                    }
                    Text(
                        when {
                            isOnline -> "Live · ${locInfo?.transportMode?.lowercase() ?: "walking"}"
                            else     -> "Not sharing"
                        },
                        color    = if (isOnline) CD_GREEN.copy(alpha = 0.85f) else CD_DIM,
                        fontSize = 12.sp
                    )
                    if (isOnline && locInfo?.speedKmh != null && locInfo.speedKmh > 0.5) {
                        Text(
                            "%.1f km/h".format(locInfo.speedKmh),
                            color    = CD_DIM,
                            fontSize = 11.sp
                        )
                    }
                }

                // Transport mode icon + jacket color dot
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isOnline) {
                        Text(
                            when (locInfo?.transportMode) {
                                TransportMode.WALKING.name    -> "🚶"
                                TransportMode.MOTORCYCLE.name -> "🏍"
                                TransportMode.CAR.name        -> "🚗"
                                else -> "🚶"
                            },
                            fontSize = 20.sp
                        )
                    }
                    // Color dot = jacket color on map
                    if (!isMe) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(jacketColor, CircleShape)
                        )
                    }
                }
            }
        }
    }
}