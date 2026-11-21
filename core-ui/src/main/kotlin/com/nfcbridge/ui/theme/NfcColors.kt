package com.nfcbridge.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Exact Google Stitch design system color tokens for NFC Bridge Lite & Tools.
 */
object NfcColors {
    // Primary & Neutral Dark Surfaces (Stitch tokens)
    val Background = Color(0xFF121212)
    val Surface = Color(0xFF121212)
    val SurfaceCard = Color(0xFF1E1E1E)
    val SurfaceElevated = Color(0xFF262626)
    val Outline = Color(0xFF313030)
    val OutlineVariant = Color(0xFF474646)

    val OnSurface = Color(0xFFF3F0EF)
    val OnSurfaceMuted = Color(0xFFADABAA)
    val OnSurfaceElevated = Color(0xFFE5E2E1)

    // Primary Electric Blue Accent
    val ElectricBlue = Color(0xFF3B82F6)
    val OnElectricBlue = Color(0xFF001A42)
    val ElectricBlueSoft = Color(0xFF16243D)
    val OnElectricBlueSoft = Color(0xFFADC6FF)
    val ElectricBlueBorder = Color(0xFF2573E6)

    // Status LEDs (Traffic Light Signal)
    val LedGreen = Color(0xFF22C55E)
    val LedGreenSoft = Color(0xFF0D2818)

    val AmberPause = Color(0xFFF59E0B)
    val OnAmberPause = Color(0xFF2A1700)
    val AmberPauseSoft = Color(0xFF2A1F0A)
    val OnAmberPauseSoft = Color(0xFFFFB95F)

    val RedDisconnect = Color(0xFFFF8982)
    val RedDisconnectBorder = Color(0xFF7F2929)
    val RedDisconnectSoft = Color(0xFF241414)

    // AMOLED Pure Black Sleep Canvas
    val OledBlack = Color(0xFF000000)
    val OledSurface = Color(0xFF0A0A0A)
    val OledOutline = Color(0xFF1F1F1F)
    val OledDim = Color(0xFF787776)

    // Curated Accent Presets for Custom Accent Picker
    val AccentPresets = listOf(
        ElectricBlue,
        Color(0xFF06B6D4), // Cyan Pulse
        Color(0xFF22C55E), // Emerald Signal
        Color(0xFF8B5CF6), // Cyber Violet
        Color(0xFFF59E0B), // Industrial Amber
        Color(0xFFEC4899), // Neon Magenta
        Color(0xFFEF4444), // Crimson Core
        Color(0xFF14B8A6), // Teal Circuit
    )
}
