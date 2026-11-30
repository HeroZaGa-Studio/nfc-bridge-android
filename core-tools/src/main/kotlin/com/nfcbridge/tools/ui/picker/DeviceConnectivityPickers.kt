package com.nfcbridge.tools.ui.picker

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.Looper
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.LruCache
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.activity.addCallback
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Currency
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh

import com.nfcbridge.tools.storage.AccordionCategoryPrefs
import com.nfcbridge.tools.ui.*
import com.nfcbridge.ui.settings.NfcBridgeLog

// =============================================================================
// 2. Selector de Redes Wi-Fi
// =============================================================================

private data class ScannedWifiEntry(
    val ssid: String,
    val authMode: String,
    val encMode: String,
    val levelDbm: Int,
    val isCurrent: Boolean = false
)

@SuppressLint("MissingPermission")
@Composable
internal fun WifiPickerContent(
    onSelect: (ssid: String, auth: String, enc: String) -> Unit
) {
    val context = LocalContext.current
    val wifiManager = remember {
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    }
    val requiredPerms = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }.toTypedArray()
    }
    fun checkPerms(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED)

    var hasPerm by remember { mutableStateOf(checkPerms()) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasPerm = checkPerms() }

    var networks by remember { mutableStateOf<List<ScannedWifiEntry>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    val wifiScope = rememberCoroutineScope()

    fun refreshWifi(triggerActiveScan: Boolean = true) {
        if (!hasPerm || wifiManager == null) return
        if (triggerActiveScan) {
            scanning = true
            try {
                @Suppress("DEPRECATION")
                wifiManager.startScan()
            } catch (_: Exception) {
            }
            wifiScope.launch {
                delay(1800)
                scanning = false
            }
        }
        val entries = LinkedHashMap<String, ScannedWifiEntry>()
        try {
            @Suppress("DEPRECATION")
            val curSsid = wifiManager.connectionInfo?.ssid?.removeSurrounding("\"")
                ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
            if (curSsid != null) {
                entries[curSsid] = ScannedWifiEntry(curSsid, "WPA/WPA2-Personal", "AES/TKIP", wifiManager.connectionInfo?.rssi ?: -50, isCurrent = true)
            }
            wifiManager.scanResults.orEmpty()
                .sortedByDescending { it.level }
                .forEach { res ->
                    @Suppress("DEPRECATION")
                    val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        res.wifiSsid?.toString()?.removeSurrounding("\"").orEmpty()
                    } else {
                        res.SSID.orEmpty()
                    }
                    if (ssid.isNotBlank()) {
                        val caps = res.capabilities.uppercase()
                        val auth = when {
                            caps.contains("EAP") && caps.contains("RSN") -> "WPA2-Enterprise"
                            caps.contains("EAP") -> "WPA-Enterprise"
                            (caps.contains("WPA2") || caps.contains("RSN")) && caps.contains("WPA-") -> "WPA/WPA2-Personal"
                            caps.contains("WPA2") || caps.contains("RSN") || caps.contains("SAE") -> "WPA2-Personal"
                            caps.contains("WPA") -> "WPA-Personal"
                            caps.contains("WEP") -> "Shared"
                            else -> "Open"
                        }
                        val enc = when {
                            auth == "Open" -> "None"
                            caps.contains("WEP") -> "WEP"
                            caps.contains("CCMP") && caps.contains("TKIP") -> "AES/TKIP"
                            caps.contains("CCMP") -> "AES"
                            caps.contains("TKIP") -> "TKIP"
                            else -> "AES/TKIP"
                        }
                        if (!entries.containsKey(ssid) || entries[ssid]?.isCurrent == true) {
                            entries[ssid] = ScannedWifiEntry(
                                ssid = ssid,
                                authMode = auth,
                                encMode = enc,
                                levelDbm = res.level,
                                isCurrent = entries[ssid]?.isCurrent == true
                            )
                        }
                    }
                }
        } catch (_: Exception) {
        }
        networks = entries.values.toList()
        if (!triggerActiveScan) {
            scanning = false
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPerm) permLauncher.launch(requiredPerms)
    }

    DisposableEffect(hasPerm) {
        if (hasPerm) refreshWifi(triggerActiveScan = true)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshWifi(triggerActiveScan = false)
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    val filtered = remember(networks, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) networks else networks.filter { normalizedContains(it.ssid, q) }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasPerm) {
            PickerPermissionCard(
                message = stringResource(ToolsR.string.picker_wifi_perm_msg),
                buttonLabel = stringResource(ToolsR.string.picker_perm_grant),
                onRequest = { permLauncher.launch(requiredPerms) }
            )
        }
        PickerSearchRowWithRefresh(
            search = search,
            onSearchChange = { search = it },
            placeholder = stringResource(ToolsR.string.picker_wifi_filter),
            isRefreshing = scanning,
            refreshContentDescription = stringResource(ToolsR.string.picker_wifi_refresh),
            onRefresh = { refreshWifi(triggerActiveScan = true) }
        )

        if (filtered.isEmpty()) {
            ToolsCard {
                Text(
                    text = if (scanning) stringResource(ToolsR.string.picker_wifi_scanning) else stringResource(ToolsR.string.picker_wifi_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textMuted
                )
            }
        } else {
            val cardColor = NfcTheme.colors.surfaceCard
            val outlineColor = NfcTheme.colors.outlineGhost
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                groupedPickerItems(
                    items = filtered,
                    keyPrefix = "wifi",
                    keySelector = { _, net -> net.ssid },
                    cardColor = cardColor,
                    outlineColor = outlineColor
                ) { net ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(net.ssid, net.authMode, net.encMode) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Wifi, contentDescription = null, tint = NfcTheme.colors.accentContent, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(net.ssid, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = NfcTheme.colors.textPrimary)
                            Text(
                                text = buildString {
                                    append(net.authMode)
                                    append(" · ")
                                    append("${net.levelDbm} dBm")
                                    if (net.isCurrent) append(" · ${context.getString(ToolsR.string.picker_wifi_connected)}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = NfcTheme.colors.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 3. Selector de Dispositivos Bluetooth
// =============================================================================

private data class BtDeviceEntry(
    val address: String,
    val name: String,
    val bonded: Boolean
)

@SuppressLint("MissingPermission")
@Composable
internal fun BluetoothPickerContent(
    onSelect: (mac: String, name: String) -> Unit
) {
    val context = LocalContext.current
    val adapter = remember {
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }
    val requiredPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    fun checkPerms(): Boolean = requiredPerms.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    var hasPerm by remember { mutableStateOf(checkPerms()) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasPerm = checkPerms() }

    val devices = remember { mutableStateMapOf<String, BtDeviceEntry>() }
    var search by remember { mutableStateOf("") }
    var isScanning by remember { mutableStateOf(false) }

    fun loadBondedAndScan() {
        if (!hasPerm || adapter == null) return
        try {
            adapter.bondedDevices.orEmpty().forEach { d ->
                devices[d.address] = BtDeviceEntry(d.address, d.name.orEmpty(), bonded = true)
            }
            if (adapter.isEnabled) {
                if (adapter.isDiscovering) adapter.cancelDiscovery()
                isScanning = adapter.startDiscovery()
            }
        } catch (_: Exception) {
            isScanning = false
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPerm) permLauncher.launch(requiredPerms)
    }

    DisposableEffect(hasPerm) {
        if (hasPerm) loadBondedAndScan()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        @Suppress("DEPRECATION")
                        val dev = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        if (dev != null) {
                            try {
                                val existing = devices[dev.address]
                                val name = dev.name.orEmpty().ifBlank { existing?.name.orEmpty() }
                                devices[dev.address] = BtDeviceEntry(dev.address, name, existing?.bonded == true)
                            } catch (_: SecurityException) {
                            }
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        isScanning = false
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            try {
                context.unregisterReceiver(receiver)
                if (hasPerm && adapter?.isDiscovering == true) adapter.cancelDiscovery()
            } catch (_: Exception) {
            }
        }
    }

    val list by remember(search) {
        derivedStateOf {
            val all = devices.values.sortedWith(compareByDescending<BtDeviceEntry> { it.bonded }.thenBy { it.name.ifBlank { it.address } })
            val q = normalizeForSearch(search.trim())
            if (q.isEmpty()) all else all.filter { normalizedContains(it.name, q) || normalizedContains(it.address, q) }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasPerm) {
            PickerPermissionCard(
                message = stringResource(ToolsR.string.picker_bt_perm_msg),
                buttonLabel = stringResource(ToolsR.string.picker_perm_grant),
                onRequest = { permLauncher.launch(requiredPerms) }
            )
        }
        PickerSearchRowWithRefresh(
            search = search,
            onSearchChange = { search = it },
            placeholder = stringResource(ToolsR.string.picker_bt_filter),
            isRefreshing = isScanning,
            refreshContentDescription = stringResource(ToolsR.string.tools_action_search),
            onRefresh = { loadBondedAndScan() }
        )

        if (list.isEmpty()) {
            ToolsCard {
                Text(
                    text = if (isScanning) stringResource(ToolsR.string.picker_bt_scanning) else stringResource(ToolsR.string.picker_bt_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textMuted
                )
            }
        } else {
            val cardColor = NfcTheme.colors.surfaceCard
            val outlineColor = NfcTheme.colors.outlineGhost
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                groupedPickerItems(
                    items = list,
                    keyPrefix = "bt",
                    keySelector = { _, dev -> dev.address },
                    cardColor = cardColor,
                    outlineColor = outlineColor
                ) { dev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(dev.address, dev.name) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Bluetooth, contentDescription = null, tint = NfcTheme.colors.accentContent, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dev.name.ifBlank { stringResource(ToolsR.string.picker_bt_unnamed) },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = NfcTheme.colors.textPrimary
                            )
                            Text(
                                text = "${dev.address} · ${stringResource(if (dev.bonded) ToolsR.string.picker_bt_paired else ToolsR.string.picker_bt_detected)}",
                                style = MonoSmall,
                                color = NfcTheme.colors.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

