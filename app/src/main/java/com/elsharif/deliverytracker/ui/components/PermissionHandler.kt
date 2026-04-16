package com.elsharif.deliverytracker.ui.components

import android.Manifest
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.accompanist.permissions.*

/**
 * PermissionHandler
 *
 * Guards [onAllGranted] behind the two permissions the app needs:
 *  • ACCESS_FINE_LOCATION  — always required.
 *  • POST_NOTIFICATIONS    — required on API 33+ (Android 13).
 *
 * Shows a polished rationale card with per-permission Allow buttons
 * until both are granted. Each button re-requests only its own permission.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionHandler(
    onAllGranted: @Composable () -> Unit
) {
    val locationPerm = rememberPermissionState(Manifest.permission.ACCESS_FINE_LOCATION)

    val notifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS)
    } else null

    val allGranted = locationPerm.status.isGranted &&
            (notifPerm == null || notifPerm.status.isGranted)

    if (allGranted) {
        onAllGranted()
    } else {
        PermissionRationaleScreen(
            locationGranted      = locationPerm.status.isGranted,
            notificationGranted  = notifPerm?.status?.isGranted ?: true,
            onRequestLocation    = { locationPerm.launchPermissionRequest() },
            onRequestNotification = { notifPerm?.launchPermissionRequest() }
        )
    }
}

// ── Rationale UI ──────────────────────────────────────────────────────────────

@Composable
private fun PermissionRationaleScreen(
    locationGranted: Boolean,
    notificationGranted: Boolean,
    onRequestLocation: () -> Unit,
    onRequestNotification: () -> Unit
) {
    Box(
        modifier         = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1117)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier  = Modifier
                .fillMaxWidth(0.88f)
                .wrapContentHeight(),
            shape     = RoundedCornerShape(24.dp),
            colors    = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
            elevation = CardDefaults.cardElevation(12.dp)
        ) {
            Column(
                modifier            = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Icon(
                    imageVector        = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint               = Color(0xFF42A5F5),
                    modifier           = Modifier.size(64.dp)
                )

                Text(
                    text       = "Permissions Required",
                    color      = Color.White,
                    fontSize   = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text      = "GPS Tracker needs the following permissions to record your route in real time.",
                    color     = Color.White.copy(alpha = 0.7f),
                    fontSize  = 14.sp,
                    textAlign = TextAlign.Center
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

                PermissionRow(
                    label    = "📍  Precise Location",
                    subtitle = "Track your position on the map",
                    granted  = locationGranted,
                    onClick  = onRequestLocation
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionRow(
                        label    = "🔔  Notifications",
                        subtitle = "Show tracking status in the notification bar",
                        granted  = notificationGranted,
                        onClick  = onRequestNotification
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text       = label,
                color      = Color.White,
                fontSize   = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text    = subtitle,
                color   = Color.White.copy(alpha = 0.5f),
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.width(12.dp))
        if (granted) {
            Text("✓", color = Color(0xFF66BB6A), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        } else {
            Button(
                onClick        = onClick,
                colors         = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                shape          = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Allow", fontSize = 13.sp)
            }
        }
    }
}
