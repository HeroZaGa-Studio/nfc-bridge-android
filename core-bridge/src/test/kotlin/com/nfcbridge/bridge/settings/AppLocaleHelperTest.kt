package com.nfcbridge.bridge.settings

import com.google.common.truth.Truth.assertThat
import com.nfcbridge.ui.settings.AppLocaleHelper
import org.junit.Test
import java.util.Locale

class AppLocaleHelperTest {

    @Test
    fun normalizeSupportedLocale_mapsAllSpanishRegionalVariantsToEs() {
        assertThat(AppLocaleHelper.normalizeSupportedLocale(Locale("es", "ES")).language).isEqualTo("es")
        assertThat(AppLocaleHelper.normalizeSupportedLocale(Locale("es", "419")).language).isEqualTo("es")
        assertThat(AppLocaleHelper.normalizeSupportedLocale(Locale("es", "PE")).language).isEqualTo("es")
        assertThat(AppLocaleHelper.normalizeSupportedLocale(Locale("es", "US")).language).isEqualTo("es")
        assertThat(AppLocaleHelper.normalizeSupportedLocale(Locale("es")).language).isEqualTo("es")
    }

    @Test
    fun normalizeSupportedLocale_mapsEnglishAndUnsupportedToEn() {
        assertThat(AppLocaleHelper.normalizeSupportedLocale(Locale("en", "US")).language).isEqualTo("en")
        assertThat(AppLocaleHelper.normalizeSupportedLocale(Locale("en", "GB")).language).isEqualTo("en")
        assertThat(AppLocaleHelper.normalizeSupportedLocale(Locale("pt", "BR")).language).isEqualTo("en")
        assertThat(AppLocaleHelper.normalizeSupportedLocale(Locale("fr", "FR")).language).isEqualTo("en")
        assertThat(AppLocaleHelper.normalizeSupportedLocale(null).language).isEqualTo("en")
    }

    @Test
    fun resolveLocale_explicitOverridesReturnExpectedLanguage() {
        assertThat(AppLocaleHelper.resolveLocale("es", null).language).isEqualTo("es")
        assertThat(AppLocaleHelper.resolveLocale("en", null).language).isEqualTo("en")
    }
}
