package com.nfcbridge.ui.settings

import android.app.LocaleManager
import android.content.Context
import android.content.res.Resources
import android.os.Build
import java.util.Locale

/**
 * Resolución centralizada del idioma de la app sin contaminar el idioma real del sistema
 * tras llamadas previas a `Locale.setDefault` o `Resources.updateConfiguration`.
 */
object AppLocaleHelper {
    private val initialSystemLocale: Locale = run {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                Resources.getSystem().configuration.locales[0]
            } else {
                @Suppress("DEPRECATION")
                Resources.getSystem().configuration.locale
            }
        } catch (_: Throwable) {
            Locale.getDefault()
        }
    }

    fun resolveSystemLocale(context: Context? = null): Locale {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && context != null) {
            try {
                val lm = context.getSystemService(LocaleManager::class.java)
                val sysLocales = lm?.systemLocales
                if (sysLocales != null && !sysLocales.isEmpty) {
                    return sysLocales[0]
                }
            } catch (_: Throwable) {
            }
        }
        return initialSystemLocale
    }

    fun resolveLocale(languageCode: String, context: Context? = null): Locale = when (languageCode) {
        "es" -> Locale("es")
        "en" -> Locale("en")
        else -> resolveSystemLocale(context)
    }
}
