package com.nfcbridge.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Extended semantic color tokens beyond standard Material 3 slots for LED status indicators,
 * soft accent borders, and AMOLED sleep surfaces.
 */
@Immutable
data class NfcExtendedColors(
    val surfaceCard: Color = NfcColors.SurfaceCard,
    val surfaceElevated: Color = NfcColors.SurfaceElevated,
    val cardBorder: Color = NfcColors.Outline,
    val textMuted: Color = NfcColors.OnSurfaceMuted,
    val textElevated: Color = NfcColors.OnSurfaceElevated,
    val accent: Color = NfcColors.ElectricBlue,
    val onAccent: Color = NfcColors.OnElectricBlue,
    val accentSoft: Color = NfcColors.ElectricBlueSoft,
    val onAccentSoft: Color = NfcColors.OnElectricBlueSoft,
    val accentBorder: Color = NfcColors.ElectricBlueBorder,
    val ledGreen: Color = NfcColors.LedGreen,
    val ledGreenSoft: Color = NfcColors.LedGreenSoft,
    val amberPause: Color = NfcColors.AmberPause,
    val amberPauseSoft: Color = NfcColors.AmberPauseSoft,
    val onAmberPauseSoft: Color = NfcColors.OnAmberPauseSoft,
    val redDisconnect: Color = NfcColors.RedDisconnect,
    val redDisconnectBorder: Color = NfcColors.RedDisconnectBorder,
    val redDisconnectSoft: Color = NfcColors.RedDisconnectSoft,
    val oledBlack: Color = NfcColors.OledBlack
)

val LocalNfcExtendedColors = staticCompositionLocalOf { NfcExtendedColors() }

object NfcTheme {
    val colors: NfcExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalNfcExtendedColors.current
}

val NfcShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun NfcBridgeTheme(
    useDynamicColor: Boolean = false,
    customAccentColor: Color? = null,
    useOledBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseDynamic = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        null
    }

    val resolvedAccent = when {
        customAccentColor != null -> customAccentColor
        baseDynamic != null -> baseDynamic.primary
        else -> NfcColors.ElectricBlue
    }

    val surfaceBg = if (useOledBlack) NfcColors.OledBlack else NfcColors.Surface
    val surfaceCard = if (useOledBlack) NfcColors.OledSurface else NfcColors.SurfaceCard
    val surfaceElevated = if (useOledBlack) Color(0xFF141414) else NfcColors.SurfaceElevated
    val outline = if (useOledBlack) NfcColors.OledOutline else NfcColors.Outline

    val accentSoft = if (customAccentColor == null && baseDynamic == null) {
        NfcColors.ElectricBlueSoft
    } else {
        lerp(surfaceBg, resolvedAccent, 0.22f)
    }
    val onAccentSoft = if (customAccentColor == null && baseDynamic == null) {
        NfcColors.OnElectricBlueSoft
    } else {
        lerp(Color.White, resolvedAccent, 0.35f)
    }
    val accentBorder = if (customAccentColor == null && baseDynamic == null) {
        NfcColors.ElectricBlueBorder
    } else {
        resolvedAccent.copy(alpha = 0.85f)
    }

    val colorScheme = darkColorScheme(
        primary = resolvedAccent,
        onPrimary = if (resolvedAccent == NfcColors.ElectricBlue) NfcColors.OnElectricBlue else Color(0xFF061326),
        primaryContainer = accentSoft,
        onPrimaryContainer = onAccentSoft,
        secondary = NfcColors.LedGreen,
        onSecondary = Color(0xFF042210),
        tertiary = NfcColors.AmberPause,
        onTertiary = NfcColors.OnAmberPause,
        error = NfcColors.RedDisconnect,
        onError = Color(0xFF3A0909),
        errorContainer = NfcColors.RedDisconnectSoft,
        onErrorContainer = NfcColors.RedDisconnect,
        background = surfaceBg,
        onBackground = NfcColors.OnSurface,
        surface = surfaceBg,
        onSurface = NfcColors.OnSurface,
        surfaceVariant = surfaceCard,
        onSurfaceVariant = NfcColors.OnSurfaceMuted,
        surfaceContainerLowest = NfcColors.OledBlack,
        surfaceContainerLow = surfaceBg,
        surfaceContainer = surfaceCard,
        surfaceContainerHigh = surfaceElevated,
        surfaceContainerHighest = Color(0xFF2F2F2F),
        outline = outline,
        outlineVariant = NfcColors.OutlineVariant
    )

    val extended = NfcExtendedColors(
        surfaceCard = surfaceCard,
        surfaceElevated = surfaceElevated,
        cardBorder = outline,
        textMuted = NfcColors.OnSurfaceMuted,
        textElevated = NfcColors.OnSurfaceElevated,
        accent = resolvedAccent,
        onAccent = colorScheme.onPrimary,
        accentSoft = accentSoft,
        onAccentSoft = onAccentSoft,
        accentBorder = accentBorder,
        ledGreen = NfcColors.LedGreen,
        ledGreenSoft = NfcColors.LedGreenSoft,
        amberPause = NfcColors.AmberPause,
        amberPauseSoft = NfcColors.AmberPauseSoft,
        onAmberPauseSoft = NfcColors.OnAmberPauseSoft,
        redDisconnect = NfcColors.RedDisconnect,
        redDisconnectBorder = NfcColors.RedDisconnectBorder,
        redDisconnectSoft = NfcColors.RedDisconnectSoft,
        oledBlack = NfcColors.OledBlack
    )

    CompositionLocalProvider(LocalNfcExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NfcTypography,
            shapes = NfcShapes,
            content = content
        )
    }
}
