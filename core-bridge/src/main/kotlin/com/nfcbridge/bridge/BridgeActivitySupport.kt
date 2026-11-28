package com.nfcbridge.bridge

import android.app.Activity
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.hardware.usb.UsbAccessory
import android.hardware.usb.UsbManager
import android.os.Build
import android.view.Window
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.toArgb
import com.nfcbridge.bridge.service.BridgeForegroundService
import com.nfcbridge.bridge.transport.UsbBridgeTransport
import com.nfcbridge.bridge.ui.parseQrPayload
import com.nfcbridge.ui.R as UiR
import com.nfcbridge.ui.settings.AppThemeMode
import com.nfcbridge.ui.theme.CanvasDark
import com.nfcbridge.ui.theme.CanvasLight
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Utilidades compartidas entre las `MainActivity` de `app-lite` y `app-tools`
 * para ciclo de vida NFC/USB, idioma, tema de arranque, bloqueo de pantalla y notificaciones.
 */
object BridgeActivitySupport {

    data class ResolvedAppearance(
        val themeMode: AppThemeMode,
        val isDarkTheme: Boolean,
        val dynamicColors: Boolean,
        val pureBlackBackground: Boolean,
        val splashThemeResId: Int
    )

    fun wrapBaseContext(newBase: Context): Context {
        val prefs = newBase.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)
        val lang = prefs.getString("language", "en") ?: "en"
        val locale = resolveLocale(lang)
        Locale.setDefault(locale)
        val themeModeName = prefs.getString("theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
        val themeMode = runCatching { AppThemeMode.valueOf(themeModeName) }.getOrDefault(AppThemeMode.SYSTEM)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(android.os.LocaleList(locale))
        }
        when (themeMode) {
            AppThemeMode.LIGHT -> config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
            AppThemeMode.DARK -> config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
            AppThemeMode.SYSTEM -> Unit
        }
        return newBase.createConfigurationContext(config)
    }

    fun resolveAppearance(context: Context): ResolvedAppearance {
        val prefs = context.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)
        val themeModeName = prefs.getString("theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
        val themeMode = runCatching { AppThemeMode.valueOf(themeModeName) }.getOrDefault(AppThemeMode.SYSTEM)
        val systemIsDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val isDarkTheme = when (themeMode) {
            AppThemeMode.SYSTEM -> systemIsDark
            AppThemeMode.LIGHT -> false
            AppThemeMode.DARK -> true
        }
        val dynamicColors = prefs.getBoolean("dynamic_colors", false) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val pureBlackBackground = prefs.getBoolean("pure_black_background", false)
        return ResolvedAppearance(
            themeMode = themeMode,
            isDarkTheme = isDarkTheme,
            dynamicColors = dynamicColors,
            pureBlackBackground = pureBlackBackground,
            splashThemeResId = resolveSplashThemeResId(isDarkTheme, dynamicColors, pureBlackBackground)
        )
    }

    fun resolveSplashThemeResId(
        isDarkTheme: Boolean,
        dynamicColors: Boolean,
        pureBlackBackground: Boolean
    ): Int {
        val useDynamic = dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        return when {
            isDarkTheme && pureBlackBackground && useDynamic -> UiR.style.Theme_NFCBridge_DarkDynamicOled
            isDarkTheme && pureBlackBackground -> UiR.style.Theme_NFCBridge_DarkOled
            isDarkTheme && useDynamic -> UiR.style.Theme_NFCBridge_DarkDynamic
            isDarkTheme -> UiR.style.Theme_NFCBridge_Dark
            useDynamic -> UiR.style.Theme_NFCBridge_LightDynamic
            else -> UiR.style.Theme_NFCBridge_Light
        }
    }

    fun resolveWindowBackgroundArgb(
        context: Context,
        isDarkTheme: Boolean,
        dynamicColors: Boolean,
        pureBlackBackground: Boolean
    ): Int = when {
        isDarkTheme && pureBlackBackground -> Color.BLACK
        dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDarkTheme) {
                dynamicDarkColorScheme(context).background.toArgb()
            } else {
                dynamicLightColorScheme(context).background.toArgb()
            }
        }
        isDarkTheme -> CanvasDark.toArgb()
        else -> CanvasLight.toArgb()
    }

    fun applyWindowBackground(
        window: Window,
        context: Context,
        isDarkTheme: Boolean,
        dynamicColors: Boolean,
        pureBlackBackground: Boolean
    ) {
        val argb = resolveWindowBackgroundArgb(context, isDarkTheme, dynamicColors, pureBlackBackground)
        window.setBackgroundDrawable(ColorDrawable(argb))
    }

    fun syncSystemAppearance(
        context: Context,
        themeMode: AppThemeMode,
        dynamicColors: Boolean,
        pureBlackBackground: Boolean,
        activity: Activity? = null
    ) {
        try {
            val systemIsDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val isDarkTheme = when (themeMode) {
                AppThemeMode.SYSTEM -> systemIsDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            val prefs = context.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val synced = prefs.getString("synced_os_night_mode", null)
                if (synced != themeMode.name) {
                    prefs.edit().putString("synced_os_night_mode", themeMode.name).apply()
                    val uiModeManager = context.getSystemService(UiModeManager::class.java)
                    val targetNightMode = when (themeMode) {
                        AppThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                        AppThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                        AppThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
                    }
                    uiModeManager?.setApplicationNightMode(targetNightMode)
                }
            }
            if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val themeResId = resolveSplashThemeResId(isDarkTheme, dynamicColors, pureBlackBackground)
                activity.splashScreen.setSplashScreenTheme(themeResId)
            }
        } catch (_: Throwable) {
            // Ignorado en entornos de prueba sin servicios Android completos
        }
    }

    fun prepareStartupTheme(activity: Activity): ResolvedAppearance {
        val appearance = resolveAppearance(activity)
        activity.setTheme(appearance.splashThemeResId)
        syncSystemAppearance(
            context = activity,
            themeMode = appearance.themeMode,
            dynamicColors = appearance.dynamicColors,
            pureBlackBackground = appearance.pureBlackBackground,
            activity = activity
        )
        return appearance
    }

    fun resolveLocale(languageCode: String): Locale = when (languageCode) {
        "es" -> Locale("es")
        "en" -> Locale("en")
        else -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                android.content.res.Resources.getSystem().configuration.locales[0]
            } else {
                @Suppress("DEPRECATION")
                android.content.res.Resources.getSystem().configuration.locale
            }
        }
    }

    fun updateLocaleConfiguration(activity: Activity, languageCode: String) {
        val locale = resolveLocale(languageCode)
        Locale.setDefault(locale)
        val config = Configuration(activity.resources.configuration)
        config.setLocale(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(android.os.LocaleList(locale))
        }
        @Suppress("DEPRECATION")
        activity.resources.updateConfiguration(config, activity.resources.displayMetrics)
        @Suppress("DEPRECATION")
        activity.applicationContext.resources.updateConfiguration(
            config,
            activity.applicationContext.resources.displayMetrics
        )
    }

    fun applyWindowSystemBars(window: Window, pureBlackBackground: Boolean, isDarkTheme: Boolean) {
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDarkTheme
            isAppearanceLightNavigationBars = !isDarkTheme
        }
    }

    fun consumeOpenSleepModeExtra(intent: Intent?): Boolean {
        if (intent == null) return false
        val open = intent.getBooleanExtra(BridgeForegroundService.EXTRA_OPEN_SLEEP_MODE, false)
        if (open) {
            intent.removeExtra(BridgeForegroundService.EXTRA_OPEN_SLEEP_MODE)
        }
        return open
    }

    fun handleDeepLinkIntent(intent: Intent?, engine: BridgeEngine) {
        val rawUri = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString ?: return
        val profile = parseQrPayload(rawUri) ?: return
        engine.connectToProfile(profile)
    }

    fun handleUsbAccessoryIntent(
        context: Context,
        intent: Intent?,
        engine: BridgeEngine,
        autoUsbPriority: Boolean
    ) {
        if (intent?.action != UsbManager.ACTION_USB_ACCESSORY_ATTACHED) return
        val accessory = extractUsbAccessory(intent)
        if (accessory != null && autoUsbPriority) {
            engine.scope.launch {
                engine.connectUsbAoa(context, accessory)
            }
        }
    }

    fun handleUsbBroadcast(
        context: Context,
        intent: Intent?,
        engine: BridgeEngine,
        autoUsbPriority: Boolean
    ) {
        val action = intent?.action ?: return
        when (action) {
            UsbManager.ACTION_USB_ACCESSORY_ATTACHED -> {
                engine.usbUserOverrodeToWireless = false
                val accessory = extractUsbAccessory(intent)
                if (autoUsbPriority) {
                    engine.scope.launch {
                        engine.connectUsbAoa(context, accessory)
                    }
                }
            }
            UsbManager.ACTION_USB_ACCESSORY_DETACHED -> {
                engine.usbUserOverrodeToWireless = false
                engine.profileRepository.clearLastUsbPcName()
                if (engine.profileRepository.activeProfile.value?.isUsbPrioritized == true) {
                    engine.releaseUsbBridge()
                }
            }
            "android.hardware.usb.action.USB_STATE",
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED -> {
                val isHost = UsbBridgeTransport.isUsbConnectedToHost(context)
                if (!isHost) {
                    engine.usbUserOverrodeToWireless = false
                    engine.profileRepository.clearLastUsbPcName()
                    if (engine.profileRepository.activeProfile.value?.isUsbPrioritized == true) {
                        engine.releaseUsbBridge()
                    }
                } else if (autoUsbPriority && !engine.usbUserOverrodeToWireless) {
                    val accessory = UsbBridgeTransport.findMatchingAccessory(context)
                    if (accessory != null && engine.profileRepository.activeProfile.value?.isUsbPrioritized != true) {
                        engine.scope.launch {
                            engine.connectUsbAoa(context, accessory)
                        }
                    }
                }
            }
        }
    }

    fun createScreenStateReceiver(onEnvironmentChanged: () -> Unit): BroadcastReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val appContext = context ?: return
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        BridgeSessionHolder.refreshEnvironmentState(appContext, forceScreenLocked = true)
                        onEnvironmentChanged()
                    }
                    Intent.ACTION_USER_PRESENT -> {
                        BridgeSessionHolder.refreshEnvironmentState(appContext, forceScreenLocked = false)
                        onEnvironmentChanged()
                    }
                }
            }
        }

    private fun extractUsbAccessory(intent: Intent): UsbAccessory? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(UsbManager.EXTRA_ACCESSORY, UsbAccessory::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(UsbManager.EXTRA_ACCESSORY)
        }
}
