package com.elsharif.deliverytracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * DeliveryTrackerTheme
 *
 * Material 3 dark colour scheme using the app design tokens from [Color.kt].
 * Background: #0D1117 (deep charcoal). Primary accent: #00D4FF (electric cyan).
 */
private val DarkColorScheme = darkColorScheme(
    primary           = AccentCyan,
    onPrimary         = Background,
    primaryContainer  = AccentCyan.copy(alpha = 0.15f),

    secondary         = AccentGreen,
    onSecondary       = Background,
    secondaryContainer = AccentGreen.copy(alpha = 0.15f),

    tertiary          = AccentAmber,
    onTertiary        = Background,

    error             = AccentRed,
    onError           = TextPrimary,

    background        = Background,
    onBackground      = TextPrimary,

    surface           = Surface,
    onSurface         = TextPrimary,

    surfaceVariant    = SurfaceElevated,
    onSurfaceVariant  = TextSecondary,

    outline           = DividerColor,
)

@Composable
fun DeliveryTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography  = Typography,
        content     = content
    )
}
