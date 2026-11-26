package com.nfcbridge.bridge

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.hardware.usb.UsbAccessory
import android.hardware.usb.UsbManager
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.view.Window
import com.nfcbridge.bridge.service.BridgeForegroundService
import com.nfcbridge.bridge.transport.UsbBridgeTransport
import com.nfcbridge.bridge.ui.parseQrPayload
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Utilidades compartidas entre las `MainActivity` de `app-lite` y `app-tools`
 * para ciclo de vida NFC/USB, idioma, bloqueo de pantalla y acciones de notificación.
 */
object BridgeActivitySupport {

    fun wrapBaseContext(newBase: Context): Context {
        val prefs = newBase.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)
        val lang = prefs.getString("language", "en") ?: "en"
        val locale = resolveLocale(lang)
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        return newBase.createConfigurationContext(config)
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
        @Suppress("DEPRECATION")
        activity.resources.updateConfiguration(config, activity.resources.displayMetrics)
        @Suppress("DEPRECATION")
        activity.applicationContext.resources.updateConfiguration(
            config,
            activity.applicationContext.resources.displayMetrics
        )
    }

    fun applyWindowSystemBars(window: Window, pureBlackBackground: Boolean, isDarkTheme: Boolean) {
        if (pureBlackBackground && isDarkTheme) {
            window.statusBarColor = Color.BLACK
            window.navigationBarColor = Color.BLACK
        } else {
            val barColor = if (isDarkTheme) Color.parseColor("#0A0D14") else Color.parseColor("#F8F9FA")
            window.statusBarColor = barColor
            window.navigationBarColor = barColor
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
                val accessory = extractUsbAccessory(intent)
                if (autoUsbPriority) {
                    engine.scope.launch {
                        engine.connectUsbAoa(context, accessory)
                    }
                }
            }
            UsbManager.ACTION_USB_ACCESSORY_DETACHED -> {
                if (engine.profileRepository.activeProfile.value?.isUsbPrioritized == true) {
                    engine.releaseUsbBridge()
                }
            }
            "android.hardware.usb.action.USB_STATE",
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED -> {
                val isHost = UsbBridgeTransport.isUsbConnectedToHost(context)
                if (!isHost && engine.profileRepository.activeProfile.value?.isUsbPrioritized == true) {
                    engine.releaseUsbBridge()
                } else if (isHost && autoUsbPriority) {
                    val accessory = UsbBridgeTransport.findMatchingAccessory(context)
                    if (accessory != null) {
                        engine.scope.launch {
                            engine.connectUsbAoa(context, accessory)
                        }
                    }
                }
            }
        }
    }

    fun handleNfcIntent(intent: Intent?, engine: BridgeEngine) {
        if (intent == null) return
        val hasProfile = engine.profileRepository.activeProfile.value != null
        val isConnected = engine.ledStatus.value == LedStatus.GREEN
        val isPaused = engine.isPaused.value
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
                engine.scope.launch {
                    engine.nfcManager.onTagDiscovered(tag)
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
