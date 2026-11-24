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

    private fun getSystemProperty(key: String): String? {
        return try {
            val propClass = Class.forName("android.os.SystemProperties")
            val getMethod = propClass.getMethod("get", String::class.java)
            val value = getMethod.invoke(null, key) as? String
            if (!value.isNullOrBlank()) value else null
        } catch (_: Exception) {
            null
        }
    }

    private fun detectDeviceName(): String {
        // 1. Xiaomi / HyperOS / MIUI: nombre personalizado por el usuario (Ajustes > Acerca del teléfono > Nombre del dispositivo)
        try {
            val sysName = Settings.System.getString(context.contentResolver, "device_name")
            if (!sysName.isNullOrBlank()) return sysName
        } catch (_: Exception) {}

        // 2. Propiedad de sistema persistente de Xiaomi/MIUI para el nombre del dispositivo
        val persistName = getSystemProperty("persist.sys.device_name")
        if (!persistName.isNullOrBlank()) return persistName

        // 3. Nombre asignado en Ajustes de Bluetooth o conexión
        try {
            val btAdapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
            val btName = btAdapter?.name
            if (!btName.isNullOrBlank()) return btName
        } catch (_: Exception) {}

        // 4. Settings.Secure "bluetooth_name"
        try {
            val name = Settings.Secure.getString(context.contentResolver, "bluetooth_name")
            if (!name.isNullOrBlank()) return name
        } catch (_: Exception) {}

        // 5. Settings.System "bluetooth_name"
        try {
            val name = Settings.System.getString(context.contentResolver, "bluetooth_name")
            if (!name.isNullOrBlank()) return name
        } catch (_: Exception) {}

        // 6. Settings.Global "device_name" (Estándar AOSP)
        try {
            val name = Settings.Global.getString(context.contentResolver, "device_name")
            if (!name.isNullOrBlank()) return name
        } catch (_: Exception) {}

        // 7. Settings.Secure "device_name"
        try {
            val name = Settings.Secure.getString(context.contentResolver, "device_name")
            if (!name.isNullOrBlank()) return name
        } catch (_: Exception) {}

        return "Mi Celular Android"
    }

    private fun detectDeviceModel(): String {
        // 1. Propiedad de hardware comercial de Xiaomi/MIUI/HyperOS (ej: "POCO X6 Pro 5G")
        val marketProp = getSystemProperty("ro.product.marketname")
        if (!marketProp.isNullOrBlank()) return marketProp

        // 2. En Xiaomi / POCO (HyperOS / MIUI), el nombre comercial también puede estar en market_name
        try {
            val marketName = Settings.Global.getString(context.contentResolver, "market_name")
            if (!marketName.isNullOrBlank()) return marketName
        } catch (_: Exception) {}

        try {
            val systemMarketName = Settings.System.getString(context.contentResolver, "market_name")
            if (!systemMarketName.isNullOrBlank()) return systemMarketName
        } catch (_: Exception) {}

        // 3. Si en Settings.Global.device_name viene el nombre comercial ("POCO X6 Pro 5G"), usarlo si difiere del nombre de usuario
        try {
            val globalName = Settings.Global.getString(context.contentResolver, "device_name")
            val userName = Settings.System.getString(context.contentResolver, "device_name")
            if (!globalName.isNullOrBlank() && globalName != userName && globalName.contains("POCO", ignoreCase = true)) {
                return globalName
            }
        } catch (_: Exception) {}

        val brand = Build.BRAND.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        val model = Build.MODEL
        return if (model.startsWith(brand, ignoreCase = true)) {
            model
        } else {
            "$brand $model"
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

        val detectedModel = detectDeviceModel()
        val detectedName = detectDeviceName()
        val savedName = prefs.getString("device_name", null)

        // Si el valor guardado es el modelo genérico o no está inicializado, actualizarlo con el nombre personalizado del usuario
        val isGenericOrModel = savedName.isNullOrBlank() ||
                savedName.equals(detectedModel, ignoreCase = true) ||
                savedName.equals(Build.MODEL, ignoreCase = true) ||
                savedName.equals("POCO X6 Pro 5G", ignoreCase = true) ||
                savedName == "Mi Celular Android"

        val deviceName = if (isGenericOrModel && detectedName.isNotBlank() && detectedName != "Mi Celular Android") {
            detectedName
        } else {
            savedName ?: detectedName
        }

        val deviceModel = detectedModel

        val recentRaw = prefs.getString("recent_colors", null)
        val defaultRecent = listOf("#06B6D4", "#10B981", "#8B5CF6", "#EC4899", "#F59E0B")
        val recentColors = if (!recentRaw.isNullOrBlank()) {
            recentRaw.split(",").filter { it.isNotBlank() }
        } else {
            defaultRecent
        }

        return AppSettingsState(
            themeMode = themeMode,
            dynamicColors = prefs.getBoolean("dynamic_colors", false),
            accentColor = accentColor,
            accentHex = accentHex,
            pureBlackBackground = prefs.getBoolean("pure_black_background", false),
            language = prefs.getString("language", "en") ?: "en",
            recentColors = recentColors,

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
            deviceModel = deviceModel,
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
            .putString("recent_colors", newSettings.recentColors.joinToString(","))
            .commit()
    }

    fun addRecentColor(hex: String) {
        val current = _settingsState.value.recentColors.toMutableList()
        current.removeAll { it.equals(hex, ignoreCase = true) }
        current.add(0, hex)
        val trimmed = current.take(5)
        val updated = _settingsState.value.copy(recentColors = trimmed)
        updateSettings(updated)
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
