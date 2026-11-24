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
    DIAGNOSTICS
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
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val dynamicColors: Boolean = false,
    val accentColor: Color = ElectricBlue,
    val accentHex: String = "#3B82F6",
    val pureBlackBackground: Boolean = false,
    val language: String = "en",
    val recentColors: List<String> = listOf("#06B6D4", "#10B981", "#8B5CF6", "#EC4899", "#F59E0B"),

    // 2. Modo Reposo y Bloqueo táctil
    val activateOnFaceDown: Boolean = true,
    val deactivateOnFaceUp: Boolean = true,
    val strictPinning: Boolean = false,
    val pureBlackOled: Boolean = false,

    // 3. Lector NFC y Seguridad
    val vibrateOnTag: Boolean = true,
    val soundConfirmation: Boolean = false,
    val readWhenMinimized: Boolean = true,
    val readOnlyMode: Boolean = false,

    // 4. Conexión y Sistema
    val autoReconnect: Boolean = true,
    val autoUsbPriority: Boolean = true,
    val deviceName: String = "Dispositivo Android",
    val deviceModel: String = "POCO X6 Pro 5G",
    val mobileId: String = "A7B2-901C-44D8",

    // 5. Diagnóstico y Acerca de
    val appVersion: String = "v1.0.0 (Build 100)",
    val protocolVersion: String = "v1.0",
    val isNfcHardwareAvailable: Boolean = true,
    val isNfcEnabled: Boolean = true
)
