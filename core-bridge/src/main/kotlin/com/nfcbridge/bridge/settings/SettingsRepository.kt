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

    private fun isGenericModel(name: String?): Boolean {
        if (name.isNullOrBlank()) return true
        val trimmed = name.trim()
        if (trimmed.equals("Mi Celular Android", ignoreCase = true)) return true
        if (trimmed.equals(Build.MODEL, ignoreCase = true)) return true
        if (trimmed.equals(Build.DEVICE, ignoreCase = true)) return true
        if (trimmed.equals(Build.PRODUCT, ignoreCase = true)) return true
        if (trimmed.equals("POCO X6 Pro 5G", ignoreCase = true)) return true
        if (trimmed.equals("POCO 2311DRK48G", ignoreCase = true)) return true
        if (trimmed.equals("2311DRK48G", ignoreCase = true)) return true
        val brand = Build.BRAND
        if (trimmed.equals(brand, ignoreCase = true)) return true
        val marketProp = getSystemProperty("ro.product.marketname")
        if (!marketProp.isNullOrBlank() && trimmed.equals(marketProp, ignoreCase = true)) return true
        return false
    }

    fun detectDeviceName(): String {
        // 1. BluetoothAdapter local name (nombre configurado en Ajustes de Bluetooth de Android)
        try {
            val btAdapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
            val btName = btAdapter?.name
            if (!btName.isNullOrBlank() && !isGenericModel(btName)) return btName.trim()
        } catch (_: Exception) {}

        // 2. Settings.System "bluetooth_name"
        try {
            val name = Settings.System.getString(context.contentResolver, "bluetooth_name")
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 3. Settings.Secure "bluetooth_name"
        try {
            val name = Settings.Secure.getString(context.contentResolver, "bluetooth_name")
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 4. Settings.Global "bluetooth_name"
        try {
            val name = Settings.Global.getString(context.contentResolver, "bluetooth_name")
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 5. System Properties de Bluetooth (Android bluetooth stack)
        val netBtName = getSystemProperty("net.bt.name")
        if (!netBtName.isNullOrBlank() && !isGenericModel(netBtName)) return netBtName.trim()

        val persistBtName = getSystemProperty("persist.bluetooth.name")
        if (!persistBtName.isNullOrBlank() && !isGenericModel(persistBtName)) return persistBtName.trim()

        // 6. Settings.Global "device_name" (Estándar AOSP donde escribe BluetoothSettings)
        try {
            val name = Settings.Global.getString(context.contentResolver, "device_name")
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 7. Settings.System "device_name" (Xiaomi / HyperOS / MIUI Ajustes del sistema)
        try {
            val name = Settings.System.getString(context.contentResolver, "device_name")
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 8. Propiedad de sistema persistente de Xiaomi/MIUI/HyperOS
        val persistName = getSystemProperty("persist.sys.device_name")
        if (!persistName.isNullOrBlank() && !isGenericModel(persistName)) return persistName.trim()

        // 9. Settings.Secure "device_name"
        try {
            val name = Settings.Secure.getString(context.contentResolver, "device_name")
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 10. Fallback: cualquier valor no vacío obtenido de los proveedores de ajustes
        try {
            val btName = Settings.System.getString(context.contentResolver, "bluetooth_name")
            if (!btName.isNullOrBlank()) return btName.trim()
        } catch (_: Exception) {}
        try {
            val sysName = Settings.System.getString(context.contentResolver, "device_name")
            if (!sysName.isNullOrBlank()) return sysName.trim()
        } catch (_: Exception) {}
        try {
            val globalName = Settings.Global.getString(context.contentResolver, "device_name")
            if (!globalName.isNullOrBlank()) return globalName.trim()
        } catch (_: Exception) {}

        val fallback = detectDeviceModel()
        return if (fallback.isNotBlank()) fallback else "Mi Celular Android"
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
        val isCustomOverride = prefs.getBoolean("device_name_custom_override", false)
        val savedName = prefs.getString("device_name", null)

        val deviceName = if (isCustomOverride && !savedName.isNullOrBlank() && !isGenericModel(savedName)) {
            savedName
        } else {
            detectedName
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
        val detected = detectDeviceName()
        val isCustom = newSettings.deviceName.isNotBlank() &&
                !newSettings.deviceName.equals(detected, ignoreCase = true) &&
                !isGenericModel(newSettings.deviceName)

        val finalDeviceName = if (isCustom) newSettings.deviceName.trim() else detected
        val updatedState = newSettings.copy(deviceName = finalDeviceName)
        _settingsState.value = updatedState

        val editor = prefs.edit()
            .putString("theme_mode", updatedState.themeMode.name)
            .putBoolean("dynamic_colors", updatedState.dynamicColors)
            .putString("accent_hex", updatedState.accentHex)
            .putBoolean("pure_black_background", updatedState.pureBlackBackground)
            .putString("language", updatedState.language)
            .putBoolean("activate_on_face_down", updatedState.activateOnFaceDown)
            .putBoolean("deactivate_on_face_up", updatedState.deactivateOnFaceUp)
            .putBoolean("strict_pinning", updatedState.strictPinning)
            .putBoolean("pure_black_oled", updatedState.pureBlackOled)
            .putBoolean("vibrate_on_tag", updatedState.vibrateOnTag)
            .putBoolean("sound_confirmation", updatedState.soundConfirmation)
            .putBoolean("read_when_minimized", updatedState.readWhenMinimized)
            .putBoolean("read_only_mode", updatedState.readOnlyMode)
            .putBoolean("auto_reconnect", updatedState.autoReconnect)
            .putBoolean("auto_usb_priority", updatedState.autoUsbPriority)
            .putBoolean("device_name_custom_override", isCustom)
            .putString("mobile_id", updatedState.mobileId)
            .putString("recent_colors", updatedState.recentColors.joinToString(","))

        if (isCustom) {
            editor.putString("device_name", finalDeviceName)
        } else {
            editor.remove("device_name")
        }
        editor.commit()
    }

    fun refreshDeviceName() {
        val isCustomOverride = prefs.getBoolean("device_name_custom_override", false)
        if (!isCustomOverride) {
            val detected = detectDeviceName()
            if (detected.isNotBlank() && detected != _settingsState.value.deviceName) {
                _settingsState.value = _settingsState.value.copy(deviceName = detected)
            }
        }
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
