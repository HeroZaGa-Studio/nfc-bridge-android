package com.nfcbridge.ui.settings

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Utilidad para comprobar si "Fijar aplicación / Screen Pinning" (`lock_to_app_enabled`)
 * está habilitado en el sistema (incluyendo HyperOS/MIUI) y abrir el acceso directo correspondiente.
 */
object ScreenPinningHelper {

    fun isScreenPinningEnabled(context: Context): Boolean {
        val cr = context.contentResolver
        val sysVal = try {
            Settings.System.getInt(cr, "lock_to_app_enabled", 0)
        } catch (_: Exception) {
            0
        }
        if (sysVal == 1) return true

        val secVal = try {
            Settings.Secure.getInt(cr, "lock_to_app_enabled", 0)
        } catch (_: Exception) {
            0
        }
        if (secVal == 1) return true

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return try {
            am != null && am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
        } catch (_: Exception) {
            false
        }
    }

    fun openScreenPinningSettings(context: Context) {
        val candidates = listOf(
            Intent().apply {
                setClassName(
                    "com.android.settings",
                    "com.android.settings.Settings\$ScreenPinningSettingsActivity"
                )
            },
            Intent().apply {
                setClassName("com.android.settings", "com.android.settings.SubSettings")
                putExtra(":settings:show_fragment", "com.android.settings.security.ScreenPinningSettings")
            },
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            Intent(Settings.ACTION_PRIVACY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )

        for (candidate in candidates) {
            try {
                candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(candidate)
                return
            } catch (_: Exception) {}
        }
    }
}
