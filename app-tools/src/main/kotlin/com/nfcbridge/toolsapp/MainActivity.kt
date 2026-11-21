package com.nfcbridge.toolsapp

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import com.nfcbridge.bridge.model.BridgeUiEffect
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.bridge.viewmodel.BridgeViewModel
import com.nfcbridge.tools.viewmodel.ToolsViewModel
import com.nfcbridge.toolsapp.ui.ToolsApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val nfcReaderManager by lazy { NfcReaderManager(applicationContext) }

    private val bridgeViewModel: BridgeViewModel by viewModels {
        BridgeViewModel.Factory(applicationContext, nfcReaderManager, isToolsSuite = true)
    }

    private val toolsViewModel: ToolsViewModel by viewModels {
        ToolsViewModel.Factory(applicationContext, nfcReaderManager)
    }

    private val runtimePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Individual features gracefully inspect permission state before use */ }

    private val exportBinLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            toolsViewModel.exportLastDumpToUri(uri)
        }
    }

    private val importBinLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            toolsViewModel.importBinFromUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        requestRuntimePermissionsIfNeeded()

        setContent {
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            LaunchedEffect(bridgeViewModel) {
                bridgeViewModel.effects.collect { effect ->
                    when (effect) {
                        is BridgeUiEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                        BridgeUiEffect.VibrateTagDetected -> performShortHaptic()
                        BridgeUiEffect.OpenNfcSettings -> {
                            runCatching { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
                        }
                    }
                }
            }

            LaunchedEffect(toolsViewModel) {
                toolsViewModel.messages.collect { message ->
                    snackbarHostState.showSnackbar(message)
                }
            }

            ToolsApp(
                bridgeViewModel = bridgeViewModel,
                toolsViewModel = toolsViewModel,
                snackbarHostState = snackbarHostState,
                onRequestExportBin = {
                    val uid = toolsViewModel.uiState.value.lastNtagDump?.uidHex
                        ?.replace(":", "") ?: "ntag215"
                    exportBinLauncher.launch("dump_${uid}_540B.bin")
                },
                onRequestImportBin = {
                    importBinLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                },
                onSyncBinsWithPcMessage = { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        bridgeViewModel.onActivityResumed(this)
    }

    override fun onPause() {
        super.onPause()
        bridgeViewModel.onActivityPaused(this)
    }

    private fun requestRuntimePermissionsIfNeeded() {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.BLUETOOTH_CONNECT)
                }
            }
        }
        if (needed.isNotEmpty()) {
            runtimePermissionsLauncher.launch(needed.toTypedArray())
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
