package com.nfcbridge.bridge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.usb.UsbManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.settings.SettingsRepository
import com.nfcbridge.ui.settings.AppSettingsState
import com.nfcbridge.ui.settings.NfcBridgeLog
import com.nfcbridge.ui.theme.NfcBridgeTheme
import com.nfcbridge.ui.update.AppUpdateManager
import java.util.Locale

/**
 * Actividad base compartida entre `app-lite` y `app-tools` para ciclo de vida NFC/USB,
 * receptores del sistema, resolución de idioma y tema Edge-to-Edge OLED.
 */
abstract class BaseBridgeActivity : ComponentActivity() {

    protected var nfcAdapter: NfcAdapter? = null
    protected lateinit var nfcManager: NfcReaderManager
    protected lateinit var bridgeEngine: BridgeEngine
    protected lateinit var settingsRepository: SettingsRepository

    protected var isForeground by mutableStateOf(false)
    protected var isActivityResumed by mutableStateOf(false)
    protected var pendingOpenSleepMode by mutableStateOf(false)
    protected var pendingOpenPairing by mutableStateOf(false)
    protected var pendingReconnectProfileId by mutableStateOf<String?>(null)

    protected abstract fun handleShortcutIntent(intent: Intent?)

    protected open fun syncNfcReaderMode() {
        BridgeSessionHolder.syncNfcSession(
            activity = this,
            nfcAdapter = nfcAdapter,
            isForeground = isForeground,
            isActivityResumed = isActivityResumed
        )
    }

    protected open fun onBeforeDestroy() = Unit

    private val nfcStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NfcAdapter.ACTION_ADAPTER_STATE_CHANGED) {
                val state = intent.getIntExtra(NfcAdapter.EXTRA_ADAPTER_STATE, NfcAdapter.STATE_OFF)
                val isEnabled = (state == NfcAdapter.STATE_ON)
                settingsRepository.updateNfcHardwareState(
                    isAvailable = (nfcAdapter != null),
                    isEnabled = isEnabled
                )
                BridgeSessionHolder.refreshEnvironmentState(context ?: this@BaseBridgeActivity, nfcAdapter = nfcAdapter)
                syncNfcReaderMode()
            }
        }
    }

    private val screenStateReceiver = BridgeActivitySupport.createScreenStateReceiver {
        syncNfcReaderMode()
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val ctx = context ?: return
            BridgeActivitySupport.handleUsbBroadcast(
                context = ctx,
                intent = intent,
                engine = bridgeEngine,
                autoUsbPriority = settingsRepository.settingsState.value.autoUsbPriority
            )
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(BridgeActivitySupport.wrapBaseContext(newBase))
    }

    protected fun initializeBridgeHost(
        savedInstanceState: Bundle?,
        isToolsVariant: Boolean,
        variantSlug: String,
        variantDisplayName: String,
        versionName: String,
        versionCode: Int,
        buildId: String
    ) {
        val startupAppearance = BridgeActivitySupport.prepareStartupTheme(this)
        super.onCreate(savedInstanceState)
        BridgeActivitySupport.applyWindowSystemBars(
            window = window,
            isDarkTheme = startupAppearance.isDarkTheme
        )
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        AppUpdateManager.configureVariant(variantSlug, variantDisplayName)
        settingsRepository = SettingsRepository(this, isToolsVariant = isToolsVariant)
        settingsRepository.updateAppBuildInfo(
            versionName = versionName,
            versionCode = versionCode,
            buildId = buildId
        )
        NfcBridgeLog.init(applicationContext)
        bridgeEngine = BridgeSessionHolder.getOrCreateEngine(this, settingsRepository)
        nfcManager = bridgeEngine.nfcManager

        val isAvailable = (nfcAdapter != null)
        val isEnabled = (nfcAdapter?.isEnabled == true)
        settingsRepository.updateNfcHardwareState(isAvailable, isEnabled)

        registerReceiver(nfcStateReceiver, IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED))
        registerReceiver(
            screenStateReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
        )

        processIncomingIntent(intent)
    }

    private fun processIncomingIntent(targetIntent: Intent?) {
        if (BridgeActivitySupport.consumeOpenSleepModeExtra(targetIntent)) {
            pendingOpenSleepMode = true
        }
        handleShortcutIntent(targetIntent)
        BridgeActivitySupport.handleUsbAccessoryIntent(
            this,
            targetIntent,
            bridgeEngine,
            settingsRepository.settingsState.value.autoUsbPriority
        )
        BridgeActivitySupport.handleDeepLinkIntent(targetIntent, bridgeEngine)
    }

    @Composable
    protected fun BridgeHostThemeAndLocale(
        settingsState: AppSettingsState,
        content: @Composable (localizedContext: Context) -> Unit
    ) {
        LaunchedEffect(bridgeEngine) {
            bridgeEngine.usbAutoPriorityHint.collect { enabled ->
                val current = settingsRepository.settingsState.value
                if (current.autoUsbPriority != enabled) {
                    settingsRepository.updateSettings(current.copy(autoUsbPriority = enabled))
                }
            }
        }

        val currentConfiguration = LocalConfiguration.current
        val systemAppContext = applicationContext ?: this
        val systemLocaleTag = systemAppContext.resources.configuration.let { cfg ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                cfg.locales.toLanguageTags()
            } else {
                @Suppress("DEPRECATION")
                cfg.locale?.toLanguageTag().orEmpty()
            }
        }
        val currentLocale = remember(settingsState.language, systemLocaleTag, currentConfiguration.locales) {
            BridgeActivitySupport.resolveLocale(settingsState.language, systemAppContext).also {
                Locale.setDefault(it)
            }
        }

        LaunchedEffect(settingsState.language, currentLocale) {
            BridgeActivitySupport.updateLocaleConfiguration(this@BaseBridgeActivity, settingsState.language)
        }

        val localizedConfiguration = remember(currentLocale, settingsState.language, currentConfiguration.uiMode) {
            Configuration(currentConfiguration).apply {
                setLocale(currentLocale)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    setLocales(android.os.LocaleList(currentLocale))
                }
            }
        }

        val localizedContext = remember(localizedConfiguration, currentLocale, settingsState.language) {
            createConfigurationContext(localizedConfiguration)
        }

        val composeSystemIsDark = isSystemInDarkTheme()
        val isDarkTheme = BridgeActivitySupport.resolveIsDarkTheme(
            context = this@BaseBridgeActivity,
            themeMode = settingsState.themeMode,
            composeSystemIsDark = composeSystemIsDark
        )

        LaunchedEffect(
            settingsState.themeMode,
            settingsState.dynamicColors,
            settingsState.pureBlackBackground,
            isDarkTheme
        ) {
            BridgeActivitySupport.applyWindowSystemBars(window = this@BaseBridgeActivity.window, isDarkTheme = isDarkTheme)
            BridgeActivitySupport.applyWindowBackground(
                window = this@BaseBridgeActivity.window,
                context = this@BaseBridgeActivity,
                isDarkTheme = isDarkTheme,
                dynamicColors = settingsState.dynamicColors,
                pureBlackBackground = settingsState.pureBlackBackground
            )
            BridgeActivitySupport.syncSplashScreenTheme(
                activity = this@BaseBridgeActivity,
                isDarkTheme = isDarkTheme,
                dynamicColors = settingsState.dynamicColors,
                pureBlackBackground = settingsState.pureBlackBackground
            )
        }

        CompositionLocalProvider(
            LocalConfiguration provides localizedConfiguration,
            LocalContext provides localizedContext,
            LocalActivityResultRegistryOwner provides this
        ) {
            NfcBridgeTheme(
                darkTheme = isDarkTheme,
                dynamicColor = settingsState.dynamicColors,
                customAccent = if (settingsState.dynamicColors) null else settingsState.accentColor,
                pureBlackBackground = settingsState.pureBlackBackground,
                adaptiveContrast = settingsState.adaptiveAccentContrast
            ) {
                content(localizedContext)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processIncomingIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        isForeground = true
        syncNfcReaderMode()
    }

    override fun onResume() {
        super.onResume()
        isForeground = true
        isActivityResumed = true
        settingsRepository.refreshDeviceName()
        val isEnabled = (nfcAdapter?.isEnabled == true)
        settingsRepository.updateNfcHardwareState(nfcAdapter != null, isEnabled)
        NfcBridgeLog.log("Main", "onResume nfcEnabled=$isEnabled")
        syncNfcReaderMode()

        val usbFilter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_ACCESSORY_ATTACHED)
            addAction(UsbManager.ACTION_USB_ACCESSORY_DETACHED)
            addAction("android.hardware.usb.action.USB_STATE")
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        registerReceiver(usbReceiver, usbFilter)
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
        NfcBridgeLog.log("Main", "onPause")
        syncNfcReaderMode()
        try {
            unregisterReceiver(usbReceiver)
        } catch (_: Exception) {}
    }

    override fun onStop() {
        super.onStop()
        isForeground = false
        syncNfcReaderMode()
        BridgeActivitySupport.syncApplicationNightMode(this, settingsRepository.settingsState.value.themeMode)
    }

    override fun onDestroy() {
        super.onDestroy()
        isForeground = false
        isActivityResumed = false
        try {
            unregisterReceiver(nfcStateReceiver)
        } catch (_: Exception) {}
        try {
            unregisterReceiver(screenStateReceiver)
        } catch (_: Exception) {}
        if (!isChangingConfigurations) {
            nfcManager.disableReaderMode(this, nfcAdapter)
        }
        onBeforeDestroy()
        if (isFinishing) {
            bridgeEngine.stop()
        }
    }
}
