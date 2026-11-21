package com.nfcbridge.lite

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import com.nfcbridge.bridge.model.BridgeUiEffect
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.viewmodel.BridgeViewModel
import com.nfcbridge.lite.ui.LiteApp

class MainActivity : ComponentActivity() {

    private val nfcReaderManager by lazy { NfcReaderManager(applicationContext) }
    private val viewModel: BridgeViewModel by viewModels {
        BridgeViewModel.Factory(applicationContext, nfcReaderManager, isToolsSuite = false)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Foreground service continues gracefully even if notification is suppressed */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        requestNotificationPermissionIfNeeded()

        setContent {
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(viewModel) {
                viewModel.effects.collect { effect ->
                    when (effect) {
                        is BridgeUiEffect.ShowMessage -> {
                            snackbarHostState.showSnackbar(effect.message)
                        }

                        BridgeUiEffect.VibrateTagDetected -> performShortHaptic()
                        BridgeUiEffect.OpenNfcSettings -> {
                            runCatching {
                                startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                            }
                        }
                    }
                }
            }

            LiteApp(
                viewModel = viewModel,
                snackbarHostState = snackbarHostState
            )
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onActivityResumed(this)
    }

    override fun onPause() {
        super.onPause()
        viewModel.onActivityPaused(this)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun performShortHaptic() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        runCatching {
            vibrator.vibrate(VibrationEffect.createOneShot(35L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}
