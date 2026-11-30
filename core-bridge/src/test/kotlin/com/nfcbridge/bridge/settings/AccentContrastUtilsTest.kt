package com.nfcbridge.bridge.settings

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import com.nfcbridge.ui.theme.AccentContrastUtils
import com.nfcbridge.ui.theme.SurfaceCard
import com.nfcbridge.ui.theme.SurfaceCardLight
import org.junit.Test

class AccentContrastUtilsTest {

    @Test
    fun whiteAccentOnLightSurface_adaptsToReadableContrast() {
        val adapted = AccentContrastUtils.resolveAccessibleAccent(
            rawAccent = Color.White,
            darkTheme = false,
            surfaceColor = SurfaceCardLight
        )
        assertThat(AccentContrastUtils.contrastRatio(adapted, SurfaceCardLight)).isAtLeast(4.0f)
        assertThat(AccentContrastUtils.colorsDiffer(adapted, Color.White)).isTrue()
    }

    @Test
    fun blackAccentOnDarkSurface_adaptsToReadableContrast() {
        val adapted = AccentContrastUtils.resolveAccessibleAccent(
            rawAccent = Color.Black,
            darkTheme = true,
            surfaceColor = SurfaceCard
        )
        assertThat(AccentContrastUtils.contrastRatio(adapted, SurfaceCard)).isAtLeast(4.0f)
        assertThat(AccentContrastUtils.colorsDiffer(adapted, Color.Black)).isTrue()
    }

    @Test
    fun builtInPresetAccents_remainUnchangedOnLightAndDark() {
        val presets = listOf(
            Color(0xFF3B82F6),
            Color(0xFFEF4444),
            Color(0xFF10B981),
            Color(0xFF8B5CF6),
            Color(0xFFEC4899),
            Color(0xFFF59E0B),
            Color(0xFF06B6D4)
        )
        presets.forEach { preset ->
            val onLight = AccentContrastUtils.resolveAccessibleAccent(preset, darkTheme = false, surfaceColor = SurfaceCardLight)
            val onDark = AccentContrastUtils.resolveAccessibleAccent(preset, darkTheme = true, surfaceColor = SurfaceCard)
            assertThat(onLight).isEqualTo(preset)
            assertThat(onDark).isEqualTo(preset)
        }
    }

    @Test
    fun pickContrastingOnColor_usesWhiteForVibrantPresetsAndDarkForAmberOrWhite() {
        val whiteTextPresets = listOf(
            Color(0xFF3B82F6), // Azul eléctrico
            Color(0xFFEF4444), // Rojo coral
            Color(0xFF10B981), // Esmeralda
            Color(0xFF8B5CF6), // Violeta
            Color(0xFFEC4899), // Rosa
            Color(0xFF06B6D4)  // Cian
        )
        whiteTextPresets.forEach { bg ->
            assertThat(AccentContrastUtils.pickContrastingOnColor(bg)).isEqualTo(Color.White)
        }
        assertThat(AccentContrastUtils.pickContrastingOnColor(Color(0xFFF59E0B))).isEqualTo(Color(0xFF101211))
        assertThat(AccentContrastUtils.pickContrastingOnColor(Color.White)).isEqualTo(Color(0xFF101211))
    }
}
