package com.nfcbridge.ui.theme

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Tema principal de NFC Bridge basado en las especificaciones oficiales de Google Stitch y Material You.
 * Soporta modo Oscuro, modo Claro, Material You dinámico y modo Negro Puro OLED (#000000).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NfcBridgeTheme(
    customAccent: Color? = null,
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    pureBlackBackground: Boolean = false,
    adaptiveContrast: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isDynamicAvailable = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val dynamicScheme = if (isDynamicAvailable) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null

    val contrastReferenceSurface = when {
        darkTheme && pureBlackBackground -> Color(0xFF0E0E0E)
        darkTheme -> SurfaceCard
        else -> SurfaceCardLight
    }

    val (activeAccent, activeOnAccent) = if (dynamicScheme != null) {
        dynamicScheme.primary to dynamicScheme.onPrimary
    } else {
        val rawAccent = customAccent ?: ElectricBlue
        val effectiveAccent = if (adaptiveContrast) {
            AccentContrastUtils.resolveAccessibleAccent(
                rawAccent = rawAccent,
                darkTheme = darkTheme,
                surfaceColor = contrastReferenceSurface
            )
        } else {
            rawAccent
        }
        val onAccent = AccentContrastUtils.pickContrastingOnColor(effectiveAccent)
        effectiveAccent to onAccent
    }

    val activeAccentContent = AccentContrastUtils.resolveReadableAccentContent(
        accent = activeAccent,
        darkTheme = darkTheme,
        surfaceColor = contrastReferenceSurface
    )
    val activeAccentOutline = AccentContrastUtils.resolveAccentOutline(
        accent = activeAccent,
        darkTheme = darkTheme,
        surfaceColor = contrastReferenceSurface
    )
    val lowSurfaceContrast = AccentContrastUtils.isLowSurfaceContrast(
        accent = activeAccent,
        surfaceColor = contrastReferenceSurface
    )
    val softTintBase = if (lowSurfaceContrast) activeAccentOutline else activeAccent
    val activeAccentSoft = softTintBase.copy(alpha = if (darkTheme) 0.22f else 0.15f)

    val customColors = when {
        dynamicScheme != null -> {
            if (darkTheme) {
                NfcCustomColors(
                    canvasDark = if (pureBlackBackground) Color(0xFF000000) else dynamicScheme.background,
                    surfaceCard = if (pureBlackBackground) Color(0xFF0D0F0E) else dynamicScheme.surfaceContainer,
                    surfaceElevated = dynamicScheme.surfaceContainerHigh,
                    outlineGhost = dynamicScheme.outlineVariant,
                    textPrimary = dynamicScheme.onBackground,
                    textMuted = dynamicScheme.onSurfaceVariant,
                    accent = activeAccent,
                    onAccent = activeOnAccent,
                    accentSoft = activeAccentSoft,
                    accentContent = activeAccentContent,
                    accentOutline = activeAccentOutline,
                    hasLowSurfaceContrast = lowSurfaceContrast,
                    isDarkTheme = true,
                    isDynamic = true,
                    amberPause = AmberPause,
                    amberPauseSoft = AmberPauseSoft,
                    redDisconnect = RedDisconnect,
                    redDisconnectSoft = RedDisconnectSoft,
                    redDisconnectBorder = RedDisconnectBorder
                )
            } else {
                NfcCustomColors(
                    canvasDark = dynamicScheme.background,
                    surfaceCard = dynamicScheme.surfaceContainerLow,
                    surfaceElevated = dynamicScheme.surfaceContainerHigh,
                    outlineGhost = dynamicScheme.outlineVariant,
                    textPrimary = dynamicScheme.onBackground,
                    textMuted = dynamicScheme.onSurfaceVariant,
                    accent = activeAccent,
                    onAccent = activeOnAccent,
                    accentSoft = activeAccentSoft,
                    accentContent = activeAccentContent,
                    accentOutline = activeAccentOutline,
                    hasLowSurfaceContrast = lowSurfaceContrast,
                    isDarkTheme = false,
                    isDynamic = true,
                    amberPause = AmberPauseLight,
                    amberPauseSoft = AmberPauseSoftLight,
                    redDisconnect = RedDisconnectLight,
                    redDisconnectSoft = RedDisconnectSoftLight,
                    redDisconnectBorder = RedDisconnectBorderLight
                )
            }
        }
        darkTheme -> {
            NfcCustomColors(
                canvasDark = if (pureBlackBackground) Color(0xFF000000) else CanvasDark,
                surfaceCard = if (pureBlackBackground) Color(0xFF0E0E0E) else SurfaceCard,
                surfaceElevated = SurfaceElevated,
                outlineGhost = OutlineGhost,
                textPrimary = TextPrimary,
                textMuted = TextMuted,
                accent = activeAccent,
                onAccent = activeOnAccent,
                accentSoft = activeAccentSoft,
                accentContent = activeAccentContent,
                accentOutline = activeAccentOutline,
                hasLowSurfaceContrast = lowSurfaceContrast,
                isDarkTheme = true,
                isDynamic = false,
                amberPause = AmberPause,
                amberPauseSoft = AmberPauseSoft,
                redDisconnect = RedDisconnect,
                redDisconnectSoft = RedDisconnectSoft,
                redDisconnectBorder = RedDisconnectBorder
            )
        }
        else -> {
            NfcCustomColors(
                canvasDark = CanvasLight,
                surfaceCard = SurfaceCardLight,
                surfaceElevated = SurfaceElevatedLight,
                outlineGhost = OutlineGhostLight,
                textPrimary = TextPrimaryLight,
                textMuted = TextMutedLight,
                accent = activeAccent,
                onAccent = activeOnAccent,
                accentSoft = activeAccentSoft,
                accentContent = activeAccentContent,
                accentOutline = activeAccentOutline,
                hasLowSurfaceContrast = lowSurfaceContrast,
                isDarkTheme = false,
                isDynamic = false,
                amberPause = AmberPauseLight,
                amberPauseSoft = AmberPauseSoftLight,
                redDisconnect = RedDisconnectLight,
                redDisconnectSoft = RedDisconnectSoftLight,
                redDisconnectBorder = RedDisconnectBorderLight
            )
        }
    }

    val colorScheme = when {
        dynamicScheme != null -> dynamicScheme
        darkTheme -> darkColorScheme(
            primary = activeAccent,
            onPrimary = activeOnAccent,
            primaryContainer = activeAccentSoft,
            onPrimaryContainer = customColors.textPrimary,
            background = customColors.canvasDark,
            onBackground = customColors.textPrimary,
            surface = customColors.surfaceCard,
            onSurface = customColors.textPrimary,
            surfaceVariant = customColors.surfaceElevated,
            onSurfaceVariant = customColors.textMuted,
            outline = customColors.outlineGhost,
            outlineVariant = OutlineVariant,
            error = RedDisconnect,
            onError = Color.Black
        )
        else -> lightColorScheme(
            primary = activeAccent,
            onPrimary = activeOnAccent,
            primaryContainer = activeAccentSoft,
            onPrimaryContainer = customColors.textPrimary,
            background = customColors.canvasDark,
            onBackground = customColors.textPrimary,
            surface = customColors.surfaceCard,
            onSurface = customColors.textPrimary,
            surfaceVariant = customColors.surfaceElevated,
            onSurfaceVariant = customColors.textMuted,
            outline = customColors.outlineGhost,
            outlineVariant = OutlineVariantLight,
            error = RedDisconnect,
            onError = Color.White
        )
    }

    val rippleConfig = remember(customColors.textPrimary) {
        RippleConfiguration(
            color = customColors.textPrimary,
            rippleAlpha = RippleAlpha(
                draggedAlpha = 0.16f,
                focusedAlpha = 0.12f,
                hoveredAlpha = 0.08f,
                pressedAlpha = 0.12f
            )
        )
    }

    CompositionLocalProvider(
        LocalNfcColors provides customColors,
        LocalContentColor provides customColors.textPrimary
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NfcTypography
        ) {
            CompositionLocalProvider(
                LocalContentColor provides customColors.textPrimary,
                LocalRippleConfiguration provides rippleConfig,
                content = content
            )
        }
    }
}

/**
 * Acceso directo a los tokens de color extendidos de NFC Bridge.
 */
object NfcTheme {
    val colors: NfcCustomColors
        @Composable
        get() = LocalNfcColors.current

    val inputShape: RoundedCornerShape = RoundedCornerShape(14.dp)

    @Composable
    fun outlinedTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedBorderColor = colors.accentContent,
        unfocusedBorderColor = colors.outlineGhost,
        focusedLabelColor = colors.accentContent,
        unfocusedLabelColor = colors.textMuted,
        cursorColor = colors.accentContent
    )

    @Composable
    fun filledButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
        containerColor = colors.accent,
        contentColor = colors.onAccent,
        disabledContainerColor = colors.surfaceElevated,
        disabledContentColor = colors.textMuted.copy(alpha = 0.55f)
    )

    @Composable
    fun filledButtonBorder(): BorderStroke? =
        if (colors.hasLowSurfaceContrast) BorderStroke(1.dp, colors.accentOutline) else null

    @Composable
    fun switchColors(): SwitchColors {
        val isLight = MaterialTheme.colorScheme.background.red > 0.5f
        return if (colors.isDynamic) {
            SwitchDefaults.colors()
        } else {
            SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                checkedBorderColor = if (colors.hasLowSurfaceContrast) colors.accentOutline else Color.Transparent,
                uncheckedThumbColor = if (isLight) Color(0xFF747775) else Color(0xFFC4C7C5),
                uncheckedTrackColor = if (isLight) Color(0xFFE1E3DE) else Color(0xFF353535),
                uncheckedBorderColor = if (isLight) Color(0xFF747775) else Color(0xFF8E918F)
            )
        }
    }
}
