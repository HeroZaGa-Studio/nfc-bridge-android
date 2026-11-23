package com.nfcbridge.bridge.settings

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.graphics.Color
import com.nfcbridge.ui.settings.AppSettingsState
import com.nfcbridge.ui.settings.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repositorio de preferencias persistentes en SharedPreferences para NFC Bridge.
 */
class SettingsRepository(private val context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)

    private val _settingsState = MutableStateFlow(loadSettings())
    val settingsState: StateFlow<AppSettingsState> = _settingsState.asStateFlow()

    private fun detectDeviceName(): String {
        return try {
            Settings.Global.getString(context.contentResolver, "device_name")
                ?: Settings.Secure.getString(context.contentResolver, "bluetooth_name")
                ?: Build.MODEL
        } catch (_: Exception) {
            Build.MODEL
        }
    }

    private fun loadSettings(): AppSettingsState {
        val themeModeStr = prefs.getString("theme_mode", AppThemeMode.DARK.name) ?: AppThemeMode.DARK.name
        val themeMode = try {
            AppThemeMode.valueOf(themeModeStr)
        } catch (_: Exception) {
            AppThemeMode.DARK
        }

        val accentHex = prefs.getString("accent_hex", "#3B82F6") ?: "#3B82F6"
        val accentColor = try {
            Color(android.graphics.Color.parseColor(accentHex))
        } catch (_: Exception) {
            Color(0xFF3B82F6)
        }

        val deviceName = prefs.getString("device_name", null) ?: detectDeviceName()

        return AppSettingsState(
            themeMode = themeMode,
            dynamicColors = prefs.getBoolean("dynamic_colors", false),
            accentColor = accentColor,
            accentHex = accentHex,
            pureBlackBackground = prefs.getBoolean("pure_black_background", false),
            language = prefs.getString("language", "system") ?: "system",

            activateOnFaceDown = prefs.getBoolean("activate_on_face_down", true),
            deactivateOnFaceUp = prefs.getBoolean("deactivate_on_face_up", true),
            strictPinning = prefs.getBoolean("strict_pinning", false),
            pureBlackOled = prefs.getBoolean("pure_black_oled", false),

            vibrateOnTag = prefs.getBoolean("vibrate_on_tag", true),
            soundConfirmation = prefs.getBoolean("sound_confirmation", false),
            readWhenMinimized = prefs.getBoolean("read_when_minimized", true),
            readOnlyMode = prefs.getBoolean("read_only_mode", false),

            autoReconnect = prefs.getBoolean("auto_reconnect", true),
            autoUsbPriority = prefs.getBoolean("auto_usb_priority", true),
            deviceName = deviceName,
            mobileId = prefs.getString("mobile_id", "A7B2-901C-44D8") ?: "A7B2-901C-44D8"
        )
    }

    fun updateSettings(newSettings: AppSettingsState) {
        _settingsState.value = newSettings
        prefs.edit()
            .putString("theme_mode", newSettings.themeMode.name)
            .putBoolean("dynamic_colors", newSettings.dynamicColors)
            .putString("accent_hex", newSettings.accentHex)
            .putBoolean("pure_black_background", newSettings.pureBlackBackground)
            .putString("language", newSettings.language)
            .putBoolean("activate_on_face_down", newSettings.activateOnFaceDown)
            .putBoolean("deactivate_on_face_up", newSettings.deactivateOnFaceUp)
            .putBoolean("strict_pinning", newSettings.strictPinning)
            .putBoolean("pure_black_oled", newSettings.pureBlackOled)
            .putBoolean("vibrate_on_tag", newSettings.vibrateOnTag)
            .putBoolean("sound_confirmation", newSettings.soundConfirmation)
            .putBoolean("read_when_minimized", newSettings.readWhenMinimized)
            .putBoolean("read_only_mode", newSettings.readOnlyMode)
            .putBoolean("auto_reconnect", newSettings.autoReconnect)
            .putBoolean("auto_usb_priority", newSettings.autoUsbPriority)
            .putString("device_name", newSettings.deviceName)
            .putString("mobile_id", newSettings.mobileId)
            .apply()
    }

    fun updateNfcHardwareState(isAvailable: Boolean, isEnabled: Boolean) {
        _settingsState.value = _settingsState.value.copy(
            isNfcHardwareAvailable = isAvailable,
            isNfcEnabled = isEnabled
        )
    }

    fun updateAccent(color: Color, hex: String) {
        val updated = _settingsState.value.copy(accentColor = color, accentHex = hex, dynamicColors = false)
        updateSettings(updated)
    }

    fun updateThemeMode(themeMode: AppThemeMode) {
        val updated = _settingsState.value.copy(themeMode = themeMode)
        updateSettings(updated)
    }

    fun updateDynamicColors(enabled: Boolean) {
        val updated = _settingsState.value.copy(dynamicColors = enabled)
        updateSettings(updated)
    }

    fun updateLanguage(language: String) {
        val updated = _settingsState.value.copy(language = language)
        updateSettings(updated)
    }
}
