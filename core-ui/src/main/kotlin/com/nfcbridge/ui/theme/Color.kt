package com.nfcbridge.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// =============================================================================
// Paleta Oficial de Google Stitch (Material 3 Dark - NFC Bridge)
// =============================================================================

// Superficies Oscuras
val CanvasDark = Color(0xFF121212)
val SurfaceCard = Color(0xFF1E1E1E)
val SurfaceElevated = Color(0xFF262626)
val OutlineGhost = Color(0xFF313030)
val OutlineVariant = Color(0xFF474646)

// Tipografía y Contraste
val TextPrimary = Color(0xFFF3F0EF)
val TextMuted = Color(0xFFADABAA)

// Superficies Claras (Stitch Light Mode)
val CanvasLight = Color(0xFFF8F9FA)
val SurfaceCardLight = Color(0xFFFFFFFF)
val SurfaceElevatedLight = Color(0xFFECEEF2)
val OutlineGhostLight = Color(0xFFD8DCE3)
val OutlineVariantLight = Color(0xFFC5CAD4)

// Tipografía Modo Claro
val TextPrimaryLight = Color(0xFF121316)
val TextMutedLight = Color(0xFF5C606B)

// Acento Principal: Electric Blue
val ElectricBlue = Color(0xFF3B82F6)
val OnElectricBlue = Color(0xFF001A42)
val ElectricBlueSoft = Color(0xFF16243D)
val OnElectricBlueSoft = Color(0xFFADC6FF)
val ElectricBlueBorder = Color(0xFF2573E6)

// Señalización Semafórica por Hardware
val LedGreen = Color(0xFF22C55E)
val LedGreenGlow = Color(0x7322C55E)

val AmberPause = Color(0xFFF59E0B)
val AmberPauseLight = Color(0xFFD97706)
val OnAmberPause = Color(0xFF2A1700)
val AmberPauseSoft = Color(0xFF2A1F0A)
val AmberPauseSoftLight = Color(0xFFFEF3C7)
val AmberGlow = Color(0x73F59E0B)

val RedDisconnect = Color(0xFFEF4444)
val RedDisconnectLight = Color(0xFFDC2626)
val RedDisconnectBorder = Color(0xFF991B1B)
val RedDisconnectBorderLight = Color(0xFFFCA5A5)
val RedDisconnectSoft = Color(0xFF2D1212)
val RedDisconnectSoftLight = Color(0xFFFEE2E2)
val RedGlow = Color(0x73EF4444)

// Modo Reposo AMOLED (Negro Absoluto)
val OledBlack = Color(0xFF000000)
val OledSurface = Color(0xFF0A0A0A)
val OledOutline = Color(0xFF1F1F1F)
val OledDim = Color(0xFF787776)

/**
 * Contenedor inmutable de colores semánticos de NFC Bridge para CompositionLocal.
 */
@Immutable
data class NfcCustomColors(
    val canvasDark: Color = CanvasDark,
    val surfaceCard: Color = SurfaceCard,
    val surfaceElevated: Color = SurfaceElevated,
    val outlineGhost: Color = OutlineGhost,
    val textPrimary: Color = TextPrimary,
    val textMuted: Color = TextMuted,
    val accent: Color = ElectricBlue,
    val onAccent: Color = OnElectricBlue,
    val accentSoft: Color = ElectricBlueSoft,
    val accentContent: Color = ElectricBlue,
    val accentOutline: Color = ElectricBlue,
    val hasLowSurfaceContrast: Boolean = false,
    val isDynamic: Boolean = false,
    val ledGreen: Color = LedGreen,
    val ledGreenGlow: Color = LedGreenGlow,
    val amberPause: Color = AmberPause,
    val amberPauseSoft: Color = AmberPauseSoft,
    val amberGlow: Color = AmberGlow,
    val redDisconnect: Color = RedDisconnect,
    val redDisconnectSoft: Color = RedDisconnectSoft,
    val redDisconnectBorder: Color = RedDisconnectBorder,
    val redGlow: Color = RedGlow,
    val oledBlack: Color = OledBlack
)

val LocalNfcColors = staticCompositionLocalOf { NfcCustomColors() }
