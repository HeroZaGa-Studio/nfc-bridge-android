package com.nfcbridge.ui.settings

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import java.util.Locale

/**
 * Resolución centralizada del idioma de la app leyendo siempre la configuración real del sistema
 * (sin contaminarla con `Resources.updateConfiguration` ni `Locale.setDefault`), normalizando
 * cualquier variante regional de español (`es-ES`, `es-419`, `es-PE`, etc.) a `"es"`, inglés a
 * `"en"`, y cualquier idioma no soportado a inglés (`"en"`) por defecto.
 */
object AppLocaleHelper {
    @Volatile
    private var capturedSystemLocale: Locale? = null

    fun normalizeSupportedLocale(locale: Locale?): Locale {
        val lang = locale?.language?.lowercase(Locale.ROOT).orEmpty()
        return when (lang) {
            "es" -> Locale("es")
            "en" -> Locale("en")
            else -> Locale("en")
        }
    }

    fun extractPrimaryLocale(config: Configuration?): Locale? {
        if (config == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.locales.takeIf { !it.isEmpty }?.get(0)
        } else {
            @Suppress("DEPRECATION")
            config.locale
        }
    }

    fun captureSystemLocaleFromConfiguration(config: Configuration?) {
        extractPrimaryLocale(config)?.let {
            capturedSystemLocale = normalizeSupportedLocale(it)
        }
    }

    fun resolveSystemLocale(context: Context? = null): Locale {
        val appConfig = context?.applicationContext?.resources?.configuration
        val appPrimary = extractPrimaryLocale(appConfig)
        if (appPrimary != null) {
            return normalizeSupportedLocale(appPrimary)
        }

        val sysPrimary = try {
            extractPrimaryLocale(Resources.getSystem().configuration)
        } catch (_: Throwable) {
            null
        }
        if (sysPrimary != null) {
            return normalizeSupportedLocale(sysPrimary)
        }

        return capturedSystemLocale ?: Locale("en")
    }

    fun resolveLocale(languageCode: String, context: Context? = null): Locale = when (languageCode) {
        "es" -> Locale("es")
        "en" -> Locale("en")
        else -> resolveSystemLocale(context)
    }
}
