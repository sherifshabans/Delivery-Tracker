package com.elsharif.deliverytracker.ui.theme

import androidx.compose.ui.graphics.Color

// ── Primary palette — Hyper-professional dark tracking app ───────────────────

/** Deep charcoal canvas — nearly black with slight blue cast. */
val Background       = Color(0xFF0D1117)

/** Surface card — slightly lighter than background. */
val Surface          = Color(0xFF161B22)

/** Elevated surface — cards, dialogs, bottom sheets. */
val SurfaceElevated  = Color(0xFF1C2128)

// ── Accent colours ────────────────────────────────────────────────────────────

/** Electric cyan — primary interactive accent. */
val AccentCyan       = Color(0xFF00D4FF)

/** Neon green — success, walking mode, "go" actions. */
val AccentGreen      = Color(0xFF00C853)

/** Warm amber — motorcycle mode, warnings. */
val AccentAmber      = Color(0xFFFF8C00)

/** Alert red — stop actions, errors, destination pin. */
val AccentRed        = Color(0xFFFF3B30)

/** Gold — direction chevron highlight. */
val AccentGold       = Color(0xFFFFD700)

// ── Text hierarchy ────────────────────────────────────────────────────────────

val TextPrimary      = Color.White
val TextSecondary    = Color(0xFF8892A0)
val TextDisabled     = Color(0xFF4A5568)

// ── Utility ───────────────────────────────────────────────────────────────────

val DividerColor     = Color(0x1AFFFFFF)   // 10 % white
val GlassDark        = Color(0xCC0D1117)   // 80 % Background
val GlassCard        = Color(0xCC161B22)   // 80 % Surface
val Overlay          = Color(0x80000000)   // 50 % black scrim
