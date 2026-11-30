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
        if (trimmed.equals("Android", ignoreCase = true)) return true
        if (trimmed.startsWith("Android", ignoreCase = true) && trimmed.length <= 10) return true
        if (trimmed.equals("Mi Celular Android", ignoreCase = true)) return true
        if (trimmed.equals("Unknown", ignoreCase = true)) return true
        if (trimmed.equals(Build.MODEL, ignoreCase = true)) return true
        if (trimmed.equals(Build.DEVICE, ignoreCase = true)) return true
        if (trimmed.equals(Build.PRODUCT, ignoreCase = true)) return true
        if (trimmed.equals(Build.BRAND, ignoreCase = true)) return true
        if (trimmed.equals(Build.MANUFACTURER, ignoreCase = true)) return true
        if (trimmed.equals("POCO X6 Pro 5G", ignoreCase = true)) return true
        if (trimmed.equals("POCO 2311DRK48G", ignoreCase = true)) return true
        if (trimmed.equals("2311DRK48G", ignoreCase = true)) return true
        val marketProp = getSystemProperty("ro.product.marketname")
        if (!marketProp.isNullOrBlank() && trimmed.equals(marketProp, ignoreCase = true)) return true
        return false
    }

    private fun extractModelHostnameSuffix(): String? {
        val rawHostname = getSystemProperty("net.hostname")?.trim() ?: return null
        val modelPrefix = "${Build.MODEL}-"
        val candidate = when {
            rawHostname.startsWith(modelPrefix, ignoreCase = true) ->
                rawHostname.substring(modelPrefix.length).trim()
            else -> return null
        }
        return candidate.takeIf { it.isNotBlank() && !isGenericModel(it) }
    }

    fun detectDeviceName(): String {
        // 1. Settings.Global.DEVICE_NAME (AOSP estándar Android 8+ donde Ajustes > Acerca del teléfono escribe el nombre)
        try {
            val name = Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 2. Settings.System "device_name" (Xiaomi / HyperOS / MIUI Ajustes del sistema)
        try {
            val name = Settings.System.getString(context.contentResolver, "device_name")
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 3. Propiedades de Xiaomi / HyperOS:
        //    - En HyperOS 1 / MIUI (Android 13), `persist.sys.device_name` guarda el nombre completo sin truncar
        //      y `net.hostname` suele ser `<MODEL>-<nombre>` (a veces truncado a ~20 caracteres).
        //    - En HyperOS 2 / 3 (Android 15/16), `net.hostname` sigue actualizándose con `<MODEL>-<nombre>`
        //      cuando cambia "Nombre del dispositivo", aunque `persist.sys.device_name` quede congelado.
        val persistName = getSystemProperty("persist.sys.device_name")?.trim()
            ?.takeIf { it.isNotBlank() && !isGenericModel(it) }
        val hostnameSuffix = extractModelHostnameSuffix()
        val miuiVersion = try {
            Settings.Global.getString(context.contentResolver, "miui_version_name")?.trim()
        } catch (_: Exception) {
            null
        }

        resolveXiaomiPropDeviceName(
            sdkInt = Build.VERSION.SDK_INT,
            miuiVersion = miuiVersion,
            persistName = persistName,
            hostnameSuffix = hostnameSuffix
        )?.let { return it }

        // 4. BluetoothAdapter local name (nombre en vivo configurado en Ajustes de Bluetooth)
        try {
            val btAdapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                val btName = btAdapter?.name
                if (!btName.isNullOrBlank() && !isGenericModel(btName)) return btName.trim()
            }
        } catch (_: Exception) {}

        // 5. Settings.Global "bluetooth_name" (AOSP moderno)
        try {
            val name = Settings.Global.getString(context.contentResolver, "bluetooth_name")
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 6. Settings.System "bluetooth_name" (Xiaomi / HyperOS / MIUI)
        try {
            val name = Settings.System.getString(context.contentResolver, "bluetooth_name")
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 7. System Properties de Bluetooth (Android bluetooth stack)
        val netBtName = getSystemProperty("net.bt.name")
        if (!netBtName.isNullOrBlank() && !isGenericModel(netBtName)) return netBtName.trim()

        val persistBtName = getSystemProperty("persist.bluetooth.name")
        if (!persistBtName.isNullOrBlank() && !isGenericModel(persistBtName)) return persistBtName.trim()

        // 8. Settings.Secure "device_name"
        try {
            val name = Settings.Secure.getString(context.contentResolver, "device_name")
            if (!name.isNullOrBlank() && !isGenericModel(name)) return name.trim()
        } catch (_: Exception) {}

        // 9. Fallback: modelo comercial de hardware (ej: "POCO X6 Pro 5G", "POCO C85")
        val fallback = detectDeviceModel()
        return if (fallback.isNotBlank()) fallback else "Android"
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
        val themeModeStr = prefs.getString("theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
        val themeMode = try {
            AppThemeMode.valueOf(themeModeStr)
        } catch (_: Exception) {
            AppThemeMode.SYSTEM
        }

        val isToolsApp = context.applicationContext.packageName.contains("tools", ignoreCase = true)
        val defaultAccentHex = if (isToolsApp) "#EF4444" else "#3B82F6"
        val defaultAccentColor = if (isToolsApp) Color(0xFFEF4444) else Color(0xFF3B82F6)
        val accentHex = prefs.getString("accent_hex", defaultAccentHex) ?: defaultAccentHex
        val accentColor = try {
            Color(android.graphics.Color.parseColor(accentHex))
        } catch (_: Exception) {
            defaultAccentColor
        }

        val detectedModel = detectDeviceModel()
        val detectedName = detectDeviceName()
        val savedName = prefs.getString("device_name", null)
        val isCustomOverride = prefs.getBoolean("device_name_custom_override", false)

        // Limpiar override guardado si ya coincide con el nombre detectado del sistema
        if (savedName.equals(detectedName, ignoreCase = true)) {
            prefs.edit().remove("device_name").putBoolean("device_name_custom_override", false).apply()
        }

        val deviceName = if (isCustomOverride && !savedName.isNullOrBlank() && !isGenericModel(savedName)) {
            savedName
        } else {
            detectedName
        }

        val deviceModel = detectedModel

        val recentRaw = prefs.getString("recent_colors", null)
        val defaultRecent = listOf("#EF4444", "#10B981", "#8B5CF6", "#EC4899", "#F59E0B")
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
            adaptiveAccentContrast = prefs.getBoolean("adaptive_accent_contrast", true),
            pureBlackBackground = prefs.getBoolean("pure_black_background", false),
            language = prefs.getString("language", "system") ?: "system",
            recentColors = recentColors,

            activateOnFaceDown = prefs.getBoolean("activate_on_face_down", true),
            deactivateOnFaceUp = prefs.getBoolean("deactivate_on_face_up", true),
            strictPinning = prefs.getBoolean("strict_pinning", false),
            pureBlackOled = prefs.getBoolean("pure_black_oled", false),

            vibrateOnTag = prefs.getBoolean("vibrate_on_tag", true),
            soundConfirmation = prefs.getBoolean("sound_confirmation", false),
            readOnlyMode = prefs.getBoolean("read_only_mode", false),

            autoReconnect = prefs.getBoolean("auto_reconnect", true),
            autoUsbPriority = prefs.getBoolean("auto_usb_priority", true),
            autoAcceptSyncSwitch = prefs.getBoolean("auto_accept_sync_switch", false),
            keepNotificationOnDisconnect = prefs.getBoolean("keep_notification_on_disconnect", false),
            deviceName = deviceName,
            deviceModel = deviceModel,
            mobileId = resolveOrCreateMobileId()
        )
    }

    private fun resolveOrCreateMobileId(): String {
        val saved = prefs.getString("mobile_id", null)?.trim()
        if (!saved.isNullOrBlank()) {
            return saved
        }
        val hex = java.util.UUID.randomUUID().toString().replace("-", "").uppercase()
        val generated = "${hex.substring(0, 4)}-${hex.substring(4, 8)}-${hex.substring(8, 12)}"
        prefs.edit().putString("mobile_id", generated).apply()
        return generated
    }

    fun updateSettings(newSettings: AppSettingsState) {
        val detected = detectDeviceName()
        val isExplicitNameChange = newSettings.deviceName.isNotBlank() &&
                newSettings.deviceName != _settingsState.value.deviceName &&
                _settingsState.value.deviceName.isNotBlank()

        val isCustomOverride = if (isExplicitNameChange) {
            val isCustom = !newSettings.deviceName.equals(detected, ignoreCase = true) &&
                    !isGenericModel(newSettings.deviceName)
            prefs.edit().putBoolean("device_name_custom_override", isCustom).apply()
            if (isCustom) {
                prefs.edit().putString("device_name", newSettings.deviceName.trim()).apply()
            } else {
                prefs.edit().remove("device_name").apply()
            }
            isCustom
        } else {
            prefs.getBoolean("device_name_custom_override", false)
        }

        val savedName = prefs.getString("device_name", null)
        val finalDeviceName = if (isCustomOverride && !savedName.isNullOrBlank()) {
            savedName
        } else {
            detected
        }

        val previous = _settingsState.value
        val updatedState = newSettings.copy(deviceName = finalDeviceName)
        _settingsState.value = updatedState

        logSettingDiff(previous, updatedState)

        val editor = prefs.edit()
            .putString("theme_mode", updatedState.themeMode.name)
            .putBoolean("dynamic_colors", updatedState.dynamicColors)
            .putString("accent_hex", updatedState.accentHex)
            .putBoolean("adaptive_accent_contrast", updatedState.adaptiveAccentContrast)
            .putBoolean("pure_black_background", updatedState.pureBlackBackground)
            .putString("language", updatedState.language)
            .putBoolean("activate_on_face_down", updatedState.activateOnFaceDown)
            .putBoolean("deactivate_on_face_up", updatedState.deactivateOnFaceUp)
            .putBoolean("strict_pinning", updatedState.strictPinning)
            .putBoolean("pure_black_oled", updatedState.pureBlackOled)
            .putBoolean("vibrate_on_tag", updatedState.vibrateOnTag)
            .putBoolean("sound_confirmation", updatedState.soundConfirmation)
            .putBoolean("read_only_mode", updatedState.readOnlyMode)
            .putBoolean("auto_reconnect", updatedState.autoReconnect)
            .putBoolean("auto_usb_priority", updatedState.autoUsbPriority)
            .putBoolean("auto_accept_sync_switch", updatedState.autoAcceptSyncSwitch)
            .putBoolean("keep_notification_on_disconnect", updatedState.keepNotificationOnDisconnect)
            .putString("mobile_id", updatedState.mobileId)
            .putString("recent_colors", updatedState.recentColors.joinToString(","))
        editor.apply()
    }

    private fun logSettingDiff(prev: AppSettingsState, next: AppSettingsState) {
        val changes = mutableListOf<String>()
        if (prev.themeMode != next.themeMode) changes += "theme=${next.themeMode.name}"
        if (prev.dynamicColors != next.dynamicColors) changes += "dynamicColors=${next.dynamicColors}"
        if (prev.accentHex != next.accentHex) changes += "accent=${next.accentHex}"
        if (prev.adaptiveAccentContrast != next.adaptiveAccentContrast) changes += "adaptiveContrast=${next.adaptiveAccentContrast}"
        if (prev.pureBlackBackground != next.pureBlackBackground) changes += "pureBlack=${next.pureBlackBackground}"
        if (prev.language != next.language) changes += "language=${next.language}"
        if (prev.readOnlyMode != next.readOnlyMode) changes += "readOnly=${next.readOnlyMode}"
        if (prev.autoReconnect != next.autoReconnect) changes += "autoReconnect=${next.autoReconnect}"
        if (prev.autoUsbPriority != next.autoUsbPriority) changes += "autoUsbPriority=${next.autoUsbPriority}"
        if (prev.autoAcceptSyncSwitch != next.autoAcceptSyncSwitch) changes += "autoAcceptSyncSwitch=${next.autoAcceptSyncSwitch}"
        if (prev.keepNotificationOnDisconnect != next.keepNotificationOnDisconnect) changes += "keepNotifOnDisconnect=${next.keepNotificationOnDisconnect}"
        if (prev.deviceName != next.deviceName) changes += "deviceName=${next.deviceName}"
        if (changes.isNotEmpty()) {
            com.nfcbridge.ui.settings.NfcBridgeLog.log("Settings", "Updated: ${changes.joinToString(", ")}")
        }
    }

    fun refreshDeviceName() {
        val isCustomOverride = prefs.getBoolean("device_name_custom_override", false)
        val savedName = prefs.getString("device_name", null)
        if (!isCustomOverride || savedName.isNullOrBlank()) {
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

    fun updateAppBuildInfo(versionName: String, versionCode: Int, buildId: String) {
        _settingsState.value = _settingsState.value.copy(
            appVersion = "$versionName (c$versionCode)",
            buildId = buildId
        )
        com.nfcbridge.ui.settings.NfcBridgeLog.setBuildInfo("$versionName (c$versionCode)", buildId)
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

    companion object {
        internal fun resolveXiaomiPropDeviceName(
            sdkInt: Int,
            miuiVersion: String?,
            persistName: String?,
            hostnameSuffix: String?
        ): String? {
            if (persistName == null) return hostnameSuffix
            if (hostnameSuffix == null) return persistName

            val isModernHyperOs = sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                (sdkInt >= Build.VERSION_CODES.VANILLA_ICE_CREAM ||
                    miuiVersion?.startsWith("2.") == true ||
                    miuiVersion?.startsWith("3.") == true ||
                    miuiVersion?.startsWith("816") == true)

            if (isModernHyperOs) {
                // En HyperOS 2/3 (Android 14-16), `persist.sys.device_name` queda congelado con nombres viejos
                // (ej. "HectorZaGa Pro") mientras `net.hostname` sí se actualiza ("2311DRK48G-HectorZaG").
                // Nunca dejamos que `startsWith` devuelva un `persist.sys.device_name` congelado más largo.
                return hostnameSuffix
            }

            val compactPersist = persistName.replace(" ", "")
            val compactHost = hostnameSuffix.replace(" ", "")
            val persistMatchesHost =
                compactPersist.startsWith(compactHost, ignoreCase = true) ||
                    compactHost.startsWith(compactPersist, ignoreCase = true)
            return if (persistMatchesHost) persistName else hostnameSuffix
        }
    }
}
