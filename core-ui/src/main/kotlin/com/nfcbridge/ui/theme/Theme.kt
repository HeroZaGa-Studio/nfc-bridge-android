package com.nfcbridge.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/**
 * Tema principal de NFC Bridge basado en las especificaciones de Google Stitch.
 */
@Composable
fun NfcBridgeTheme(
    customAccent: Color? = null,
    content: @Composable () -> Unit
) {
    val activeAccent = customAccent ?: ElectricBlue
    val activeAccentSoft = customAccent?.copy(alpha = 0.2f) ?: ElectricBlueSoft

    val customColors = NfcCustomColors(
        accent = activeAccent,
        accentSoft = activeAccentSoft
    )

    val colorScheme = darkColorScheme(
        primary = activeAccent,
        onPrimary = OnElectricBlue,
        primaryContainer = activeAccentSoft,
        onPrimaryContainer = TextPrimary,
        background = CanvasDark,
        onBackground = TextPrimary,
        surface = SurfaceCard,
        onSurface = TextPrimary,
        surfaceVariant = SurfaceElevated,
        onSurfaceVariant = TextMuted,
        outline = OutlineGhost,
        outlineVariant = OutlineVariant,
        error = RedDisconnect,
        onError = Color.Black
    )

    CompositionLocalProvider(
        LocalNfcColors provides customColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NfcTypography,
            content = content
        )
    }
}

/**
 * Acceso directo a los tokens de color extendidos de NFC Bridge.
 */
object NfcTheme {
    val colors: NfcCustomColors
        @Composable
        get() = LocalNfcColors.current
}
