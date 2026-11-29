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
import com.nfcbridge.ui.settings.AppLocaleHelper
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
        val lang = prefs.getString("language", "system") ?: "system"
        val locale = resolveLocale(lang, newBase)
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(android.os.LocaleList(locale))
        }
        return newBase.createConfigurationContext(config)
    }

    fun resolveIsDarkTheme(
        context: Context,
        themeMode: AppThemeMode,
        composeSystemIsDark: Boolean
    ): Boolean = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                composeSystemIsDark
            } else {
                try {
                    (android.content.res.Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                } catch (_: Throwable) {
                    composeSystemIsDark
                }
            }
        }
    }

    fun resolveAppearance(context: Context): ResolvedAppearance {
        val prefs = context.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)
        val themeModeName = prefs.getString("theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
        val themeMode = runCatching { AppThemeMode.valueOf(themeModeName) }.getOrDefault(AppThemeMode.SYSTEM)
        val systemIsDark = try {
            (android.content.res.Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        } catch (_: Throwable) {
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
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

    fun syncSplashScreenTheme(
        activity: Activity,
        isDarkTheme: Boolean,
        dynamicColors: Boolean,
        pureBlackBackground: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val themeResId = resolveSplashThemeResId(isDarkTheme, dynamicColors, pureBlackBackground)
                activity.splashScreen.setSplashScreenTheme(themeResId)
            } catch (_: Throwable) {
                // Ignorado en entornos de prueba
            }
        }
    }

    /**
     * Sincroniza el modo nocturno persistido a nivel de sistema (API 31+) en segundo plano
     * al salir de la app (`onStop`), evitando recreaciones o parpadeos en vivo al tocar botones de tema.
     */
    fun syncApplicationNightMode(context: Context, themeMode: AppThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        try {
            val prefs = context.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val synced = prefs.getString("synced_os_night_mode", null)
                if (synced != "AUTO_V33") {
                    prefs.edit().putString("synced_os_night_mode", "AUTO_V33").apply()
                    context.getSystemService(UiModeManager::class.java)
                        ?.setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO)
                }
                return
            }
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
        } catch (_: Throwable) {
            // Ignorado en entornos de prueba sin servicios Android completos
        }
    }

    fun prepareStartupTheme(activity: Activity): ResolvedAppearance {
        val appearance = resolveAppearance(activity)
        activity.setTheme(appearance.splashThemeResId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            syncApplicationNightMode(activity, appearance.themeMode)
        }
        syncSplashScreenTheme(
            activity = activity,
            isDarkTheme = appearance.isDarkTheme,
            dynamicColors = appearance.dynamicColors,
            pureBlackBackground = appearance.pureBlackBackground
        )
        return appearance
    }

    fun resolveLocale(languageCode: String, context: Context? = null): Locale =
        AppLocaleHelper.resolveLocale(languageCode, context)

    fun updateLocaleConfiguration(activity: Activity, languageCode: String) {
        val locale = resolveLocale(languageCode, activity)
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
