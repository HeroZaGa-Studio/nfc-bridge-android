package com.nfcbridge.lite

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.nfcbridge.bridge.BaseBridgeActivity
import com.nfcbridge.bridge.BridgeShortcutManager
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.bridge.ui.BridgeScreenContent
import com.nfcbridge.ui.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : BaseBridgeActivity() {

    override fun handleShortcutIntent(intent: Intent?) {
        when (val action = BridgeShortcutManager.consumeShortcutAction(intent)) {
            BridgeShortcutManager.ShortcutLaunchAction.Pair -> pendingOpenPairing = true
            is BridgeShortcutManager.ShortcutLaunchAction.Reconnect -> pendingReconnectProfileId = action.profileId
            else -> Unit
        }
    }

    // super.onCreate runs inside initializeBridgeHost after prepareStartupTheme
    @SuppressLint("MissingSuperCall")
    override fun onCreate(savedInstanceState: Bundle?) {
        initializeBridgeHost(
            savedInstanceState = savedInstanceState,
            isToolsVariant = false,
            variantSlug = "lite",
            variantDisplayName = "NFC Bridge Lite",
            versionName = BuildConfig.BASE_VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildId = BuildConfig.BUILD_ID
        )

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

            BridgeHostThemeAndLocale(settingsState = settingsState) { localizedContext ->
                LaunchedEffect(savedProfiles, settingsState.language) {
                    withContext(Dispatchers.Default) {
                        BridgeShortcutManager.updateLiteShortcuts(
                            activity = this@MainActivity,
                            localizedContext = localizedContext,
                            profiles = savedProfiles
                        )
                    }
                }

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
