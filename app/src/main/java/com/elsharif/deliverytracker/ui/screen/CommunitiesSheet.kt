package com.elsharif.deliverytracker.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elsharif.deliverytracker.domain.model.Community
import com.elsharif.deliverytracker.ui.viewmodel.CommunityViewModel

// ── Design Tokens ──────────────────────────────────────────────────────────────
private val CS_BG      = Color(0xFF080C14)
private val CS_CARD    = Color(0xF0121C2E)
private val CS_CHIP    = Color(0xFF1A2540)
private val CS_CHIP2   = Color(0xFF1F2D4A)
private val CS_CYAN    = Color(0xFF00D4FF)
private val CS_BLUE    = Color(0xFF1A8FFF)
private val CS_GREEN   = Color(0xFF00E676)
private val CS_RED     = Color(0xFFFF4444)
private val CS_WHITE   = Color(0xFFF0F4FF)
private val CS_DIM     = Color(0xFF6B7A99)
private val CS_DIVIDER = Color(0x18FFFFFF)

private val GradCyan  = Brush.linearGradient(listOf(CS_CYAN, CS_BLUE))
private val GradGreen = Brush.linearGradient(listOf(CS_GREEN, Color(0xFF00B050)))

@Composable
fun CommunitiesSheet(
    viewModel: CommunityViewModel,
    onCommunityOpen: (String) -> Unit,
    onClose: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(40.dp, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                ambientColor = CS_CYAN.copy(alpha = 0.08f))
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(CS_CARD)
            .drawBehind {
                // Subtle top border glow
                drawRoundRect(
                    brush        = Brush.horizontalGradient(
                        listOf(Color.Transparent, CS_CYAN.copy(0.35f), CS_BLUE.copy(0.2f), Color.Transparent)
                    ),
                    cornerRadius = CornerRadius(28.dp.toPx()),
                    style        = Stroke(width = 1.2f)
                )
            }
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {

            // ── Handle ────────────────────────────────────────────────────────
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp).height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(CS_DIM.copy(alpha = 0.4f))
            )
            Spacer(Modifier.height(18.dp))

            // ── Header ────────────────────────────────────────────────────────
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier              = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment    = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Icon badge
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(GradCyan, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Group, contentDescription = null,
                            tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text("Communities", color = CS_WHITE, fontSize = 19.sp,
                            fontWeight = FontWeight.Bold)
                        Text("${state.communities.size} group${if (state.communities.size != 1) "s" else ""}",
                            color = CS_DIM, fontSize = 11.sp)
                    }
                }
                // Close button
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(CS_CHIP)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close",
                        tint = CS_DIM, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(Modifier.height(16.dp))

            // ── Action buttons ────────────────────────────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Create button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(GradGreen)
                        .clickable { viewModel.showCreateSheet(true) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment    = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null,
                            tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Create", color = Color.White, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold)
                    }
                }
                // Join button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CS_CHIP)
                        .border(1.dp, CS_CYAN.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                        .clickable { viewModel.showJoinSheet(true) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment    = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null,
                            tint = CS_CYAN, modifier = Modifier.size(16.dp))
                        Text("Join", color = CS_CYAN, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Divider(color = CS_DIVIDER, thickness = 0.5.dp)
            Spacer(Modifier.height(12.dp))

            // ── Communities list ──────────────────────────────────────────────
            if (state.isLoading && state.communities.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier    = Modifier.size(28.dp),
                        color       = CS_CYAN,
                        strokeWidth = 2.5.dp
                    )
                }
            } else if (state.communities.isEmpty()) {
                EmptyCommunitiesState()
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier            = Modifier.heightIn(max = 340.dp)
                ) {
                    items(state.communities, key = { it.id }) { community ->
                        CommunityRow(community, onClick = { onCommunityOpen(community.id) })
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    // ── Dialogs ───────────────────────────────────────────────────────────────
    if (state.showCreateSheet) {
        CreateCommunityDialog(
            name          = state.createNameInput,
            isLoading     = state.isLoading,
            error         = state.error,
            onNameChanged = viewModel::onCreateNameChanged,
            onCreate      = viewModel::createCommunity,
            onDismiss     = { viewModel.showCreateSheet(false) }
        )
    }
    if (state.showJoinSheet) {
        JoinCommunityDialog(
            code          = state.joinCodeInput,
            isLoading     = state.isLoading,
            error         = state.error,
            onCodeChanged = viewModel::onJoinCodeChanged,
            onJoin        = viewModel::joinCommunity,
            onDismiss     = { viewModel.showJoinSheet(false) }
        )
    }
}

// ── Empty State ────────────────────────────────────────────────────────────────

@Composable
private fun EmptyCommunitiesState() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter   = fadeIn(tween(400)) + slideInVertically(tween(400)) { it / 2 }
    ) {
        Box(
            modifier         = Modifier.fillMaxWidth().padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(CS_CHIP, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("👥", fontSize = 32.sp)
                }
                Text("No communities yet", color = CS_WHITE, fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold)
                Text("Create a group or join one with a code\nto share your location with friends.",
                    color = CS_DIM, fontSize = 12.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    lineHeight = 18.sp)
            }
        }
    }
}

// ── Community Row ──────────────────────────────────────────────────────────────

@Composable
private fun CommunityRow(community: Community, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f,
        spring(Spring.DampingRatioMediumBouncy), label = "row_scale")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CS_CHIP2)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(CS_CYAN.copy(0.12f), Color.Transparent)),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable {
                pressed = true
                onClick()
                pressed = false
            }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Avatar
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(
                    Brush.radialGradient(listOf(CS_CYAN.copy(0.25f), CS_BLUE.copy(0.08f))),
                    CircleShape
                )
                .border(1.dp, CS_CYAN.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                community.name.firstOrNull()?.uppercase() ?: "?",
                color      = CS_CYAN,
                fontSize   = 19.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Info
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                community.name,
                color      = CS_WHITE,
                fontSize   = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines   = 1,
                overflow   = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment    = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Member count pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CS_CHIP)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        "${community.members.size} member${if (community.members.size != 1) "s" else ""}",
                        color    = CS_DIM,
                        fontSize = 11.sp
                    )
                }
                // Code pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CS_CYAN.copy(alpha = 0.10f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        community.code,
                        color      = CS_CYAN,
                        fontSize   = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint     = CS_DIM,
            modifier = Modifier.size(18.dp)
        )
    }
}

// ── Create Dialog ──────────────────────────────────────────────────────────────

@Composable
private fun CreateCommunityDialog(
    name: String,
    isLoading: Boolean,
    error: String?,
    onNameChanged: (String) -> Unit,
    onCreate: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        containerColor   = Color(0xFF0F1622),
        shape            = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment    = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(36.dp).background(GradGreen, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, contentDescription = null,
                        tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Text("New Community", color = CS_WHITE, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Choose a name for your group. Members can join using the generated code.",
                    color = CS_DIM, fontSize = 13.sp, lineHeight = 18.sp)

                OutlinedTextField(
                    value         = name,
                    onValueChange = onNameChanged,
                    label         = { Text("Community name", color = CS_DIM) },
                    placeholder   = { Text("e.g. Weekend Riders", color = CS_DIM.copy(0.5f)) },
                    singleLine    = true,
                    enabled       = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        imeAction       = ImeAction.Done,
                        capitalization  = KeyboardCapitalization.Words
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (name.length >= 2) onCreate() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor   = CS_CYAN,
                        unfocusedBorderColor = CS_DIM.copy(0.4f),
                        focusedTextColor     = CS_WHITE,
                        unfocusedTextColor   = CS_WHITE,
                        cursorColor          = CS_CYAN,
                        focusedLabelColor    = CS_CYAN,
                        disabledTextColor    = CS_DIM
                    ),
                    shape    = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(visible = error != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CS_RED.copy(alpha = 0.12f))
                            .border(1.dp, CS_RED.copy(0.3f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment    = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Error, contentDescription = null,
                                tint = CS_RED, modifier = Modifier.size(14.dp))
                            Text(error ?: "", color = CS_RED, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (name.length >= 2 && !isLoading) GradGreen else Brush.linearGradient(listOf(CS_DIM, CS_DIM)))
                    .clickable(enabled = name.length >= 2 && !isLoading) { onCreate() }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                if (isLoading) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                        Text("Creating…", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text("Create", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!isLoading) onDismiss() }) {
                Text("Cancel", color = CS_DIM)
            }
        }
    )
}

// ── Join Dialog ────────────────────────────────────────────────────────────────

@Composable
private fun JoinCommunityDialog(
    code: String,
    isLoading: Boolean,
    error: String?,
    onCodeChanged: (String) -> Unit,
    onJoin: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        containerColor   = Color(0xFF0F1622),
        shape            = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment    = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(36.dp)
                        .background(Brush.linearGradient(listOf(CS_CYAN, CS_BLUE)), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null,
                        tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Text("Join Community", color = CS_WHITE, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Enter the 6-character code shared by the community admin.",
                    color = CS_DIM, fontSize = 13.sp, lineHeight = 18.sp)

                OutlinedTextField(
                    value         = code,
                    onValueChange = { if (it.length <= 6) onCodeChanged(it) },
                    label         = { Text("Invite code", color = CS_DIM) },
                    placeholder   = { Text("ABC123", color = CS_DIM.copy(0.5f)) },
                    singleLine    = true,
                    enabled       = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        imeAction      = ImeAction.Done,
                        capitalization = KeyboardCapitalization.Characters
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (code.length == 6) onJoin() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor   = CS_CYAN,
                        unfocusedBorderColor = CS_DIM.copy(0.4f),
                        focusedTextColor     = CS_WHITE,
                        unfocusedTextColor   = CS_WHITE,
                        cursorColor          = CS_CYAN,
                        focusedLabelColor    = CS_CYAN,
                        disabledTextColor    = CS_DIM
                    ),
                    shape    = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        Row(
                            verticalAlignment    = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            repeat(6) { i ->
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(
                                            if (i < code.length) CS_CYAN else CS_DIM.copy(0.3f),
                                            CircleShape
                                        )
                                )
                            }
                        }
                    }
                )

                AnimatedVisibility(visible = error != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CS_RED.copy(alpha = 0.12f))
                            .border(1.dp, CS_RED.copy(0.3f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment    = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Error, contentDescription = null,
                                tint = CS_RED, modifier = Modifier.size(14.dp))
                            Text(error ?: "", color = CS_RED, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (code.length == 6 && !isLoading)
                            Brush.linearGradient(listOf(CS_CYAN, CS_BLUE))
                        else
                            Brush.linearGradient(listOf(CS_DIM, CS_DIM))
                    )
                    .clickable(enabled = code.length == 6 && !isLoading) { onJoin() }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                if (isLoading) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                        Text("Joining…", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text("Join", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!isLoading) onDismiss() }) {
                Text("Cancel", color = CS_DIM)
            }
        }
    )
}
