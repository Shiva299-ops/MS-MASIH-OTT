package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Official MS Masih Productions Logo Colour Palette
val MidnightNavy = Color(0xFF101A2B)           // Primary Background
val GraphiteNavy = Color(0xFF1C2738)           // Cards and Surfaces
val ElevatedGraphiteNavy = Color(0xFF233046)   // Modals, Chips & Elevated Surfaces
val NavyDivider = Color(0xFF2D3B52)            // Hairline Dividers & Subtle Borders

val LogoBlue = Color(0xFF2588D8)               // Primary Accent (active nav & primary controls)
val LogoBlueHighlight = Color(0xFF56A9EC)      // Readable Highlight Blue on dark navy
val LogoBluePressed = Color(0xFF1B6FB5)        // Pressed Blue
val ActiveBlueContainer = Color(0xFF163554)    // Subtle Active Nav Pill Tint

val LogoOrange = Color(0xFFF39A32)             // Important Actions (Subscribe & key CTAs)
val LogoRed = Color(0xFFB82E3C)                // Limited Special Accents (unread pill, special tag, errors)
val MetallicSilver = Color(0xFFD8DEE8)         // Headings, Primary Text & Icons
val SoftSilver = Color(0xFFA2AEC0)             // Secondary Text (high readability)
val MutedSilver = Color(0xFF7B889E)            // Tertiary / Subtle Labels
val PureCrispWhite = Color(0xFFF4F7FB)         // High-contrast label text on Blue/Red buttons

// Compatibility aliases mapped directly to the official MS Masih Productions palette
// so every existing screen adopts the new theme consistently with zero legacy hex remnants.
val MidnightBlack = MidnightNavy
val DeepNavy = GraphiteNavy
val CardNavy = GraphiteNavy
val ElevatedCardNavy = ElevatedGraphiteNavy
val SlateDivider = NavyDivider

val ElectricBlue = LogoBlue
val LightBlue = LogoBlueHighlight
val DeepElectricBlue = LogoBluePressed

val PureWhite = MetallicSilver
val SoftBlueGray = SoftSilver
val MutedBlueGray = MutedSilver

val DeepCharcoal = MidnightNavy
val CharcoalSurface = GraphiteNavy
val Graphite = GraphiteNavy
val GraphiteElevated = ElevatedGraphiteNavy
val DividerCharcoal = NavyDivider
val ChampagneGold = LogoBlue
val ChampagneHighlight = LogoBlueHighlight
val ChampagneMuted = LogoBluePressed
val ChampagneContainer = ActiveBlueContainer
val WarmIvory = MetallicSilver
val SecondaryText = SoftSilver
val TertiaryText = MutedSilver

// Semantic Feedback Colors
val CrimsonError = LogoRed
val ErrorContainerDark = Color(0xFF341820)
val TealStatus = Color(0xFF4FB8B2)
val WarningAmber = LogoOrange
