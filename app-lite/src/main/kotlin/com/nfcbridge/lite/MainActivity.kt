package com.nfcbridge.lite

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.usb.UsbManager
import android.nfc.NfcAdapter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nfcbridge.bridge.BridgeActivitySupport
import com.nfcbridge.bridge.BridgeEngine
import com.nfcbridge.bridge.BridgeSessionHolder
import com.nfcbridge.bridge.BridgeShortcutManager
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.settings.SettingsRepository
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.bridge.ui.BridgeScreenContent
import com.nfcbridge.ui.R
import com.nfcbridge.ui.settings.AppThemeMode
import com.nfcbridge.ui.settings.NfcBridgeLog
import com.nfcbridge.ui.theme.NfcBridgeTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(BridgeActivitySupport.wrapBaseContext(newBase))
    }

    private var nfcAdapter: NfcAdapter? = null
    private lateinit var nfcManager: NfcReaderManager
    private lateinit var bridgeEngine: BridgeEngine
    private lateinit var settingsRepository: SettingsRepository
    private var isForeground by mutableStateOf(false)
    private var isActivityResumed by mutableStateOf(false)
    private var pendingOpenSleepMode by mutableStateOf(false)
    private var pendingOpenPairing by mutableStateOf(false)
    private var pendingReconnectProfileId by mutableStateOf<String?>(null)

    private fun handleShortcutIntent(intent: Intent?) {
        when (val action = BridgeShortcutManager.consumeShortcutAction(intent)) {
            BridgeShortcutManager.ShortcutLaunchAction.Pair -> pendingOpenPairing = true
            is BridgeShortcutManager.ShortcutLaunchAction.Reconnect -> pendingReconnectProfileId = action.profileId
            else -> Unit
        }
    }

    private fun syncNfcReaderMode() {
        BridgeSessionHolder.syncNfcSession(
            activity = this,
            nfcAdapter = nfcAdapter,
            isForeground = isForeground,
            isActivityResumed = isActivityResumed
        )
    }

    private val nfcStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NfcAdapter.ACTION_ADAPTER_STATE_CHANGED) {
                val state = intent.getIntExtra(NfcAdapter.EXTRA_ADAPTER_STATE, NfcAdapter.STATE_OFF)
                val isEnabled = (state == NfcAdapter.STATE_ON)
                settingsRepository.updateNfcHardwareState(
                    isAvailable = (nfcAdapter != null),
                    isEnabled = isEnabled
                )
                BridgeSessionHolder.refreshEnvironmentState(context ?: this@MainActivity, nfcAdapter = nfcAdapter)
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

    override fun onCreate(savedInstanceState: Bundle?) {
        val startupAppearance = BridgeActivitySupport.prepareStartupTheme(this)
        super.onCreate(savedInstanceState)
        BridgeActivitySupport.applyWindowSystemBars(
            window = window,
            pureBlackBackground = startupAppearance.pureBlackBackground,
            isDarkTheme = startupAppearance.isDarkTheme
        )
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        settingsRepository = SettingsRepository(this)
        settingsRepository.updateAppBuildInfo(
            versionName = BuildConfig.BASE_VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildId = BuildConfig.BUILD_ID
        )
        NfcBridgeLog.init(applicationContext)
        bridgeEngine = BridgeSessionHolder.getOrCreateEngine(this)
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

        if (BridgeActivitySupport.consumeOpenSleepModeExtra(intent)) {
            pendingOpenSleepMode = true
        }
        handleShortcutIntent(intent)
        BridgeActivitySupport.handleUsbAccessoryIntent(
            this,
            intent,
            bridgeEngine,
            settingsRepository.settingsState.value.autoUsbPriority
        )
        BridgeActivitySupport.handleDeepLinkIntent(intent, bridgeEngine)

        setContent {
            val settingsState by settingsRepository.settingsState.collectAsState()
            val savedProfiles by bridgeEngine.profileRepository.savedProfiles.collectAsState()
            val activeProfile by bridgeEngine.profileRepository.activeProfile.collectAsState()
            val ledStatus by bridgeEngine.ledStatus.collectAsState()
            val isPaused by bridgeEngine.isPaused.collectAsState()

            LaunchedEffect(pendingReconnectProfileId) {
                val targetId = pendingReconnectProfileId ?: return@LaunchedEffect
                pendingReconnectProfileId = null
                bridgeEngine.profileRepository.selectProfile(targetId)
                val target = bridgeEngine.profileRepository.savedProfiles.value.firstOrNull { it.id == targetId }
                if (target != null && target.transportType != TransportType.USB) {
                    bridgeEngine.connectToProfile(target)
                }
            }

            LaunchedEffect(
                activeProfile,
                ledStatus,
                isPaused,
                settingsState.isNfcEnabled,
                isForeground,
                isActivityResumed
            ) {
                syncNfcReaderMode()
            }

            LaunchedEffect(settingsState.autoReconnect) {
                if (settingsState.autoReconnect) {
                    val active = bridgeEngine.profileRepository.activeProfile.value
                    if (active != null && active.transportType != TransportType.USB) {
                        bridgeEngine.connectToProfile(active)
                    }
                }
            }

            LaunchedEffect(settingsState.vibrateOnTag, settingsState.soundConfirmation, settingsState.readOnlyMode) {
                bridgeEngine.vibrateOnTag = settingsState.vibrateOnTag
                bridgeEngine.soundConfirmation = settingsState.soundConfirmation
                bridgeEngine.isReadOnlyMode = settingsState.readOnlyMode
            }

            LaunchedEffect(bridgeEngine) {
                bridgeEngine.usbAutoPriorityHint.collect { enabled ->
                    val current = settingsRepository.settingsState.value
                    if (current.autoUsbPriority != enabled) {
                        settingsRepository.updateSettings(current.copy(autoUsbPriority = enabled))
                    }
                }
            }

            val currentConfiguration = LocalConfiguration.current
            val systemAppContext = applicationContext ?: this@MainActivity
            val systemLocaleTag = systemAppContext.resources.configuration.let { cfg ->
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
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
                BridgeActivitySupport.updateLocaleConfiguration(this@MainActivity, settingsState.language)
            }

            val localizedConfiguration = remember(currentLocale, settingsState.language, currentConfiguration.uiMode) {
                Configuration(currentConfiguration).apply {
                    setLocale(currentLocale)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                        setLocales(android.os.LocaleList(currentLocale))
                    }
                }
            }

            val localizedContext = remember(localizedConfiguration, currentLocale, settingsState.language) {
                createConfigurationContext(localizedConfiguration)
            }

            LaunchedEffect(savedProfiles, settingsState.language) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    BridgeShortcutManager.updateLiteShortcuts(
                        activity = this@MainActivity,
                        localizedContext = localizedContext,
                        profiles = savedProfiles
                    )
                }
            }

            val composeSystemIsDark = isSystemInDarkTheme()
            val isDarkTheme = BridgeActivitySupport.resolveIsDarkTheme(
                context = this@MainActivity,
                themeMode = settingsState.themeMode,
                composeSystemIsDark = composeSystemIsDark
            )

            LaunchedEffect(
                settingsState.themeMode,
                settingsState.dynamicColors,
                settingsState.pureBlackBackground,
                isDarkTheme
            ) {
                BridgeActivitySupport.applyWindowSystemBars(
                    window = this@MainActivity.window,
                    pureBlackBackground = settingsState.pureBlackBackground,
                    isDarkTheme = isDarkTheme
                )
                BridgeActivitySupport.applyWindowBackground(
                    window = this@MainActivity.window,
                    context = this@MainActivity,
                    isDarkTheme = isDarkTheme,
                    dynamicColors = settingsState.dynamicColors,
                    pureBlackBackground = settingsState.pureBlackBackground
                )
                BridgeActivitySupport.syncSplashScreenTheme(
                    activity = this@MainActivity,
                    isDarkTheme = isDarkTheme,
                    dynamicColors = settingsState.dynamicColors,
                    pureBlackBackground = settingsState.pureBlackBackground
                )
            }

            CompositionLocalProvider(
                LocalConfiguration provides localizedConfiguration,
                LocalContext provides localizedContext,
                LocalActivityResultRegistryOwner provides this@MainActivity
            ) {
                NfcBridgeTheme(
                    darkTheme = isDarkTheme,
                    dynamicColor = settingsState.dynamicColors,
                    customAccent = if (settingsState.dynamicColors) null else settingsState.accentColor,
                    pureBlackBackground = settingsState.pureBlackBackground,
                    adaptiveContrast = settingsState.adaptiveAccentContrast
                ) {
                    BridgeScreenContent(
                        engine = bridgeEngine,
                        settingsState = settingsState,
                        onSettingsChanged = { updated ->
                            settingsRepository.updateSettings(updated)
                        },
                        appTitle = stringResource(R.string.app_name_lite),
                        externalOpenSleepMode = pendingOpenSleepMode,
                        onExternalOpenSleepModeConsumed = { pendingOpenSleepMode = false },
                        externalOpenPairing = pendingOpenPairing,
                        onExternalOpenPairingConsumed = { pendingOpenPairing = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (BridgeActivitySupport.consumeOpenSleepModeExtra(intent)) {
            pendingOpenSleepMode = true
        }
        handleShortcutIntent(intent)
        BridgeActivitySupport.handleUsbAccessoryIntent(
            this,
            intent,
            bridgeEngine,
            settingsRepository.settingsState.value.autoUsbPriority
        )
        BridgeActivitySupport.handleDeepLinkIntent(intent, bridgeEngine)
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
        if (isFinishing) {
            bridgeEngine.stop()
        }
    }
}
