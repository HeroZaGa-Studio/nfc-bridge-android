package com.nfcbridge.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Tema principal de NFC Bridge basado en las especificaciones oficiales de Google Stitch.
 * Soporta modo Oscuro (OLED/Dark #121212), modo Claro (#F8F9FA) y Material You dinámico.
 */
@Composable
fun NfcBridgeTheme(
    customAccent: Color? = null,
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val dynamicPrimary = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
    } else null

    val activeAccent = if (dynamicColor) (dynamicPrimary ?: ElectricBlue) else (customAccent ?: ElectricBlue)
    val activeAccentSoft = activeAccent.copy(alpha = 0.2f)

    val customColors = if (darkTheme) {
        NfcCustomColors(
            canvasDark = CanvasDark,
            surfaceCard = SurfaceCard,
            surfaceElevated = SurfaceElevated,
            outlineGhost = OutlineGhost,
            textPrimary = TextPrimary,
            textMuted = TextMuted,
            accent = activeAccent,
            onAccent = OnElectricBlue,
            accentSoft = activeAccentSoft
        )
    } else {
        NfcCustomColors(
            canvasDark = CanvasLight,
            surfaceCard = SurfaceCardLight,
            surfaceElevated = SurfaceElevatedLight,
            outlineGhost = OutlineGhostLight,
            textPrimary = TextPrimaryLight,
            textMuted = TextMutedLight,
            accent = activeAccent,
            onAccent = Color.White,
            accentSoft = activeAccent.copy(alpha = 0.15f)
        )
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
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
        else -> lightColorScheme(
            primary = activeAccent,
            onPrimary = Color.White,
            primaryContainer = activeAccent.copy(alpha = 0.15f),
            onPrimaryContainer = TextPrimaryLight,
            background = CanvasLight,
            onBackground = TextPrimaryLight,
            surface = SurfaceCardLight,
            onSurface = TextPrimaryLight,
            surfaceVariant = SurfaceElevatedLight,
            onSurfaceVariant = TextMutedLight,
            outline = OutlineGhostLight,
            outlineVariant = OutlineVariantLight,
            error = RedDisconnect,
            onError = Color.White
        )
    }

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
