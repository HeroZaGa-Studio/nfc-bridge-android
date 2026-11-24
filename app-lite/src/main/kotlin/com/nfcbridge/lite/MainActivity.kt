package com.nfcbridge.lite

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.nfcbridge.bridge.BridgeEngine
import com.nfcbridge.bridge.model.PcProfileRepository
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
    private val nfcManager = NfcReaderManager()
    private val usbTransport = UsbBridgeTransport()
    private lateinit var bridgeEngine: BridgeEngine
    private lateinit var settingsRepository: SettingsRepository

    private val nfcStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NfcAdapter.ACTION_ADAPTER_STATE_CHANGED) {
                val state = intent.getIntExtra(NfcAdapter.EXTRA_ADAPTER_STATE, NfcAdapter.STATE_OFF)
                val isEnabled = (state == NfcAdapter.STATE_ON)
                settingsRepository.updateNfcHardwareState(
                    isAvailable = (nfcAdapter != null),
                    isEnabled = isEnabled
                )
                if (isEnabled) {
                    nfcManager.enableReaderMode(this@MainActivity, nfcAdapter)
                } else {
                    nfcManager.disableReaderMode(this@MainActivity, nfcAdapter)
                }
            }
        }
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == "android.hardware.usb.action.USB_STATE" ||
                action == Intent.ACTION_POWER_CONNECTED ||
                action == Intent.ACTION_POWER_DISCONNECTED
            ) {
                val ctx = context ?: return
                val isHost = UsbBridgeTransport.isUsbConnectedToHost(ctx)
                if (isHost && settingsRepository.settingsState.value.autoUsbPriority) {
                    bridgeEngine.scope.launch {
                        val isReachable = UsbBridgeTransport.probeUsbBridgeReachable()
                        if (isReachable) {
                            val ok = bridgeEngine.transport.connect("127.0.0.1", 45362)
                            if (ok) {
                                bridgeEngine.profileRepository.setUsbPriority(true)
                            }
                        }
                    }
                } else if (!isHost && bridgeEngine.profileRepository.activeProfile.value?.isUsbPrioritized == true) {
                    bridgeEngine.releaseUsbBridge()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        settingsRepository = SettingsRepository(this)
        val profileRepository = PcProfileRepository(this)
        bridgeEngine = BridgeEngine(
            nfcManager = nfcManager,
            transport = usbTransport,
            profileRepository = profileRepository,
            context = this
        )
        bridgeEngine.start()

        // Sincronizar estado inicial del sensor NFC
        val isAvailable = (nfcAdapter != null)
        val isEnabled = (nfcAdapter?.isEnabled == true)
        settingsRepository.updateNfcHardwareState(isAvailable, isEnabled)

        handleNfcIntent(intent)

        setContent {
            val settingsState by settingsRepository.settingsState.collectAsState()

            LaunchedEffect(settingsState.language) {
                updateLocaleConfiguration(settingsState.language)
            }

            LaunchedEffect(settingsState.autoReconnect) {
                if (settingsState.autoReconnect) {
                    val active = bridgeEngine.profileRepository.activeProfile.value
                    if (active != null && active.transportType != TransportType.USB) {
                        bridgeEngine.connect(active.lastUsedEndpoint, active.lastPort)
                    }
                }
            }

            LaunchedEffect(settingsState.vibrateOnTag, settingsState.soundConfirmation, settingsState.readOnlyMode) {
                bridgeEngine.vibrateOnTag = settingsState.vibrateOnTag
                bridgeEngine.soundConfirmation = settingsState.soundConfirmation
                bridgeEngine.isReadOnlyMode = settingsState.readOnlyMode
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
                updateLocaleConfiguration(settingsState.language)
                loc
            }

            val localizedConfiguration = remember(currentLocale) {
                Configuration(resources.configuration).apply {
                    setLocale(currentLocale)
                }
            }

            val localizedContext = remember(currentLocale) {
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
                LocalContext provides localizedContext
            ) {
                NfcBridgeTheme(
                    darkTheme = isDarkTheme,
                    dynamicColor = settingsState.dynamicColors,
                    customAccent = if (settingsState.dynamicColors) null else settingsState.accentColor,
                    pureBlackBackground = settingsState.pureBlackBackground
                ) {
                    androidx.compose.runtime.key(settingsState.language) {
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
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNfcIntent(intent)
    }

    private fun handleNfcIntent(intent: Intent?) {
        if (intent == null) return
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
                    nfcManager.onTagDiscovered(tag, nfcAdapter)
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
        settingsRepository.refreshDeviceName()
        val isEnabled = (nfcAdapter?.isEnabled == true)
        settingsRepository.updateNfcHardwareState(nfcAdapter != null, isEnabled)
        if (isEnabled) {
            nfcManager.enableReaderMode(this, nfcAdapter)
        }
        val filter = IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)
        registerReceiver(nfcStateReceiver, filter)

        val usbFilter = IntentFilter().apply {
            addAction("android.hardware.usb.action.USB_STATE")
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        registerReceiver(usbReceiver, usbFilter)

        handleNfcIntent(intent)
    }

    override fun onPause() {
        super.onPause()
        if (!settingsRepository.settingsState.value.readWhenMinimized) {
            nfcManager.disableReaderMode(this, nfcAdapter)
        }
        try {
            unregisterReceiver(nfcStateReceiver)
        } catch (_: Exception) {}
        try {
            unregisterReceiver(usbReceiver)
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        super.onDestroy()
        bridgeEngine.stop()
    }
}
