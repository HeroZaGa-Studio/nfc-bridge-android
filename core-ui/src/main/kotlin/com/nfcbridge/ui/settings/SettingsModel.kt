package com.nfcbridge.ui.settings

import androidx.compose.ui.graphics.Color
import com.nfcbridge.ui.theme.ElectricBlue

/**
 * Secciones de la pantalla de configuración según Google Stitch.
 */
enum class SettingsSection {
    MAIN,
    APPEARANCE,
    SLEEP_MODE,
    NFC_SECURITY,
    CONNECTION,
    DIAGNOSTICS,
    PRO_TOOLS
}

/**
 * Modo de tema visual de la aplicación.
 */
enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/**
 * Modelo de datos con el estado de todas las preferencias de NFC Bridge Lite.
 */
data class AppSettingsState(
    // 1. Apariencia
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val dynamicColors: Boolean = false,
    val accentColor: Color = ElectricBlue,
    val accentHex: String = "#3B82F6",
    val adaptiveAccentContrast: Boolean = true,
    val pureBlackBackground: Boolean = false,
    val language: String = "system",
    val recentColors: List<String> = listOf("#06B6D4", "#10B981", "#8B5CF6", "#EC4899", "#F59E0B"),

    // 2. Modo Reposo y Bloqueo táctil
    val activateOnFaceDown: Boolean = true,
    val deactivateOnFaceUp: Boolean = true,
    val strictPinning: Boolean = false,
    val pureBlackOled: Boolean = false,

    // 3. Lector NFC y Seguridad
    val vibrateOnTag: Boolean = true,
    val soundConfirmation: Boolean = false,
    val readOnlyMode: Boolean = false,

    // 4. Conexión y Sistema
    val autoReconnect: Boolean = true,
    val autoUsbPriority: Boolean = true,
    val autoAcceptSyncSwitch: Boolean = false,
    val keepNotificationOnDisconnect: Boolean = false,
    val keepNotificationWhenSyncDisabled: Boolean = false,
    val deviceName: String = "",
    val deviceModel: String = "",
    val mobileId: String = "A7B2-901C-44D8",

    // 5. Diagnóstico y Acerca de
    val appVersion: String = "0.1.1",
    val buildId: String = "",
    val protocolVersion: String = "v1.0",
    val isNfcHardwareAvailable: Boolean = true,
    val isNfcEnabled: Boolean = true
)
