package com.nfcbridge.lite

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.usb.UsbAccessory
import android.hardware.usb.UsbManager
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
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
import com.nfcbridge.bridge.BridgeEngine
import com.nfcbridge.bridge.BridgeSessionHolder
import com.nfcbridge.bridge.LedStatus
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.settings.SettingsRepository
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.bridge.transport.UsbBridgeTransport
import com.nfcbridge.bridge.ui.BridgeScreenContent
import com.nfcbridge.ui.settings.AppThemeMode
import com.nfcbridge.ui.theme.NfcBridgeTheme
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)
        val lang = prefs.getString("language", "en") ?: "en"
        val locale = when (lang) {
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
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        val context = newBase.createConfigurationContext(config)
        super.attachBaseContext(context)
    }

    private var nfcAdapter: NfcAdapter? = null
    private lateinit var nfcManager: NfcReaderManager
    private lateinit var bridgeEngine: BridgeEngine
    private lateinit var settingsRepository: SettingsRepository
    private var isActivityResumed by mutableStateOf(false)

    private fun syncNfcReaderMode() {
        BridgeSessionHolder.syncNfcSession(
            activity = this,
            nfcAdapter = nfcAdapter,
            isActivityResumed = isActivityResumed,
            readWhenMinimized = settingsRepository.settingsState.value.readWhenMinimized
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
                syncNfcReaderMode()
            }
        }
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val ctx = context ?: return

            when (action) {
                UsbManager.ACTION_USB_ACCESSORY_ATTACHED -> {
                    val accessory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(UsbManager.EXTRA_ACCESSORY, UsbAccessory::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(UsbManager.EXTRA_ACCESSORY)
                    }
                    if (settingsRepository.settingsState.value.autoUsbPriority) {
                        bridgeEngine.scope.launch {
                            bridgeEngine.connectUsbAoa(ctx, accessory)
                        }
                    }
                }
                UsbManager.ACTION_USB_ACCESSORY_DETACHED -> {
                    if (bridgeEngine.profileRepository.activeProfile.value?.isUsbPrioritized == true) {
                        bridgeEngine.releaseUsbBridge()
                    }
                }
                "android.hardware.usb.action.USB_STATE",
                Intent.ACTION_POWER_CONNECTED,
                Intent.ACTION_POWER_DISCONNECTED -> {
                    val isHost = UsbBridgeTransport.isUsbConnectedToHost(ctx)
                    if (!isHost && bridgeEngine.profileRepository.activeProfile.value?.isUsbPrioritized == true) {
                        bridgeEngine.releaseUsbBridge()
                    } else if (isHost && settingsRepository.settingsState.value.autoUsbPriority) {
                        val accessory = UsbBridgeTransport.findMatchingAccessory(ctx)
                        if (accessory != null) {
                            bridgeEngine.scope.launch {
                                bridgeEngine.connectUsbAoa(ctx, accessory)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BridgeSessionHolder.setBackgroundDispatchEnabled(this, false)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        settingsRepository = SettingsRepository(this)
        settingsRepository.updateAppBuildInfo(
            versionName = BuildConfig.BASE_VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildId = BuildConfig.BUILD_ID
        )
        bridgeEngine = BridgeSessionHolder.getOrCreateEngine(this)
        nfcManager = bridgeEngine.nfcManager

        // Sincronizar estado inicial del sensor NFC
        val isAvailable = (nfcAdapter != null)
        val isEnabled = (nfcAdapter?.isEnabled == true)
        settingsRepository.updateNfcHardwareState(isAvailable, isEnabled)

        handleNfcIntent(intent)
        handleUsbAccessoryIntent(intent)
        handleDeepLinkIntent(intent)

        setContent {
            val settingsState by settingsRepository.settingsState.collectAsState()
            val activeProfile by bridgeEngine.profileRepository.activeProfile.collectAsState()
            val ledStatus by bridgeEngine.ledStatus.collectAsState()
            val isPaused by bridgeEngine.isPaused.collectAsState()

            LaunchedEffect(
                activeProfile,
                ledStatus,
                isPaused,
                settingsState.isNfcEnabled,
                settingsState.readWhenMinimized,
                isActivityResumed
            ) {
                syncNfcReaderMode()
            }

            LaunchedEffect(settingsState.language) {
                updateLocaleConfiguration(settingsState.language)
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

            val currentLocale = remember(settingsState.language) {
                val loc = when (settingsState.language) {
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
                Locale.setDefault(loc)
                loc
            }

            val localizedConfiguration = remember(currentLocale, settingsState.language) {
                Configuration(resources.configuration).apply {
                    setLocale(currentLocale)
                }
            }

            val localizedContext = remember(currentLocale, settingsState.language) {
                createConfigurationContext(localizedConfiguration)
            }

            val isDarkTheme = when (settingsState.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            LaunchedEffect(settingsState.pureBlackBackground, isDarkTheme) {
                val window = this@MainActivity.window
                if (settingsState.pureBlackBackground && isDarkTheme) {
                    window.statusBarColor = android.graphics.Color.BLACK
                    window.navigationBarColor = android.graphics.Color.BLACK
                } else {
                    val barColor = if (isDarkTheme) android.graphics.Color.parseColor("#0A0D14") else android.graphics.Color.parseColor("#F8F9FA")
                    window.statusBarColor = barColor
                    window.navigationBarColor = barColor
                }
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
                    pureBlackBackground = settingsState.pureBlackBackground
                ) {
                    BridgeScreenContent(
                        engine = bridgeEngine,
                        settingsState = settingsState,
                        onSettingsChanged = { updated ->
                            settingsRepository.updateSettings(updated)
                        },
                        onOpenPairing = {}
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNfcIntent(intent)
        handleUsbAccessoryIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val rawUri = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString ?: return
        val profile = com.nfcbridge.bridge.ui.parseQrPayload(rawUri) ?: return
        bridgeEngine.connectToProfile(profile)
    }

    private fun handleUsbAccessoryIntent(intent: Intent?) {
        if (intent?.action != UsbManager.ACTION_USB_ACCESSORY_ATTACHED) return
        val accessory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(UsbManager.EXTRA_ACCESSORY, UsbAccessory::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(UsbManager.EXTRA_ACCESSORY)
        }
        if (accessory != null && settingsRepository.settingsState.value.autoUsbPriority) {
            bridgeEngine.scope.launch {
                bridgeEngine.connectUsbAoa(this@MainActivity, accessory)
            }
        }
    }

    private fun handleNfcIntent(intent: Intent?) {
        if (intent == null) return
        val hasProfile = bridgeEngine.profileRepository.activeProfile.value != null
        val isConnected = bridgeEngine.ledStatus.value == LedStatus.GREEN
        val isPaused = bridgeEngine.isPaused.value
        if (!hasProfile || !isConnected || isPaused) return

        val action = intent.action
        if (action == NfcAdapter.ACTION_TECH_DISCOVERED ||
            action == NfcAdapter.ACTION_TAG_DISCOVERED ||
            action == NfcAdapter.ACTION_NDEF_DISCOVERED
        ) {
            val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
            }
            if (tag != null) {
                bridgeEngine.scope.launch {
                    nfcManager.onTagDiscovered(tag)
                }
            }
        }
    }

    private fun updateLocaleConfiguration(languageCode: String) {
        val locale = when (languageCode) {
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
        Locale.setDefault(locale)
        val config = Configuration(resources.configuration)
        config.setLocale(locale)
        @Suppress("DEPRECATION")
        resources.updateConfiguration(config, resources.displayMetrics)
        @Suppress("DEPRECATION")
        applicationContext.resources.updateConfiguration(config, applicationContext.resources.displayMetrics)
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        settingsRepository.refreshDeviceName()
        val isEnabled = (nfcAdapter?.isEnabled == true)
        settingsRepository.updateNfcHardwareState(nfcAdapter != null, isEnabled)
        com.nfcbridge.ui.settings.NfcBridgeLog.log("Main", "onResume nfcEnabled=$isEnabled")
        syncNfcReaderMode()
        val filter = IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)
        registerReceiver(nfcStateReceiver, filter)

        val usbFilter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_ACCESSORY_ATTACHED)
            addAction(UsbManager.ACTION_USB_ACCESSORY_DETACHED)
            addAction("android.hardware.usb.action.USB_STATE")
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        registerReceiver(usbReceiver, usbFilter)

        handleNfcIntent(intent)
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
        com.nfcbridge.ui.settings.NfcBridgeLog.log("Main", "onPause")
        syncNfcReaderMode()
        try {
            unregisterReceiver(nfcStateReceiver)
        } catch (_: Exception) {}
        try {
            unregisterReceiver(usbReceiver)
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        super.onDestroy()
        isActivityResumed = false
        if (!isChangingConfigurations) {
            BridgeSessionHolder.setBackgroundDispatchEnabled(this, false)
            nfcManager.disableReaderMode(this, nfcAdapter)
        }
        if (isFinishing) {
            bridgeEngine.stop()
        }
    }
}
