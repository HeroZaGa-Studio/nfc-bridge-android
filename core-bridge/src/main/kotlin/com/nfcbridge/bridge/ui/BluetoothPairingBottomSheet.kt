package com.nfcbridge.bridge.ui

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.BluetoothBridgeTransport
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.LedState
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import java.util.UUID

private data class BtDeviceEntry(
    val name: String,
    val address: String,
    val isComputer: Boolean,
    val isBonded: Boolean
)

/**
 * Panel dedicado para vinculación Bluetooth RFCOMM SPP con PCs que ejecutan NFC Bridge Driver.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BluetoothPairingBottomSheet(
    onConnectProfile: (PcProfile) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val parentConfig = LocalConfiguration.current
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val adapter = remember { BluetoothBridgeTransport.getAdapter(appContext) }
    val hasRegistryOwner = LocalActivityResultRegistryOwner.current != null

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyArray()
        }
    }

    fun checkPermissionsGranted(): Boolean {
        return requiredPermissions.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    var hasBtPermissions by remember { mutableStateOf(checkPermissionsGranted()) }
    var isScanning by remember { mutableStateOf(false) }
    var pairingAddress by remember { mutableStateOf<String?>(null) }

    val bondedDevices = remember { mutableStateListOf<BtDeviceEntry>() }
    val nearbyDevices = remember { mutableStateListOf<BtDeviceEntry>() }

    @SuppressLint("MissingPermission")
    fun refreshBondedDevices() {
        bondedDevices.clear()
        if (!hasBtPermissions || adapter == null || !adapter.isEnabled) return
        try {
            val entries = adapter.bondedDevices
                .orEmpty()
                .map { dev ->
                    val major = dev.bluetoothClass?.majorDeviceClass
                    BtDeviceEntry(
                        name = dev.name ?: dev.address,
                        address = dev.address,
                        isComputer = major == BluetoothClass.Device.Major.COMPUTER,
                        isBonded = true
                    )
                }
                .sortedWith(compareByDescending<BtDeviceEntry> { it.isComputer }.thenBy { it.name.lowercase() })
            bondedDevices.addAll(entries)
        } catch (_: SecurityException) {
            hasBtPermissions = false
        }
    }

    @SuppressLint("MissingPermission")
    fun startNearbyScan() {
        if (!hasBtPermissions || adapter == null || !adapter.isEnabled) return
        nearbyDevices.clear()
        try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
            isScanning = adapter.startDiscovery()
        } catch (_: SecurityException) {
            isScanning = false
        }
    }

    val permissionLauncher = if (hasRegistryOwner) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            hasBtPermissions = results.values.all { it } || checkPermissionsGranted()
            if (hasBtPermissions) {
                refreshBondedDevices()
            }
        }
    } else {
        null
    }

    LaunchedEffect(Unit) {
        if (hasBtPermissions) {
            refreshBondedDevices()
        } else if (requiredPermissions.isNotEmpty()) {
            permissionLauncher?.launch(requiredPermissions)
        }
    }

    DisposableEffect(appContext, hasBtPermissions) {
        val receiver = object : BroadcastReceiver() {
            @SuppressLint("MissingPermission")
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        } ?: return

                        try {
                            if (device.bondState == BluetoothDevice.BOND_BONDED) return
                            val name = device.name ?: return
                            val address = device.address ?: return
                            val isComputer = device.bluetoothClass?.majorDeviceClass ==
                                BluetoothClass.Device.Major.COMPUTER
                            if (nearbyDevices.none { it.address == address }) {
                                nearbyDevices.add(
                                    BtDeviceEntry(
                                        name = name,
                                        address = address,
                                        isComputer = isComputer,
                                        isBonded = false
                                    )
                                )
                            }
                        } catch (_: SecurityException) {}
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        isScanning = false
                    }
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        } ?: return
                        val state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                        if (device.address == pairingAddress) {
                            when (state) {
                                BluetoothDevice.BOND_BONDED -> {
                                    pairingAddress = null
                                    refreshBondedDevices()
                                    val name = try {
                                        device.name ?: device.address
                                    } catch (_: SecurityException) {
                                        device.address
                                    }
                                    onConnectProfile(
                                        PcProfile(
                                            id = UUID.randomUUID().toString().take(8).uppercase(),
                                            name = name,
                                            osType = OsType.WINDOWS,
                                            transportType = TransportType.BLUETOOTH,
                                            lastUsedEndpoint = device.address,
                                            lastPort = 0,
                                            isUsbPrioritized = false,
                                            status = LedState.DISCONNECTED
                                        )
                                    )
                                }
                                BluetoothDevice.BOND_NONE -> {
                                    pairingAddress = null
                                }
                            }
                        }
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_EXPORTED)

        onDispose {
            try {
                if (hasBtPermissions && adapter?.isDiscovering == true) {
                    @SuppressLint("MissingPermission")
                    adapter.cancelDiscovery()
                }
            } catch (_: Exception) {}
            try {
                appContext.unregisterReceiver(receiver)
            } catch (_: Exception) {}
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.canvasDark,
        tonalElevation = 0.dp,
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 16.dp)
    ) {
        CompositionLocalProvider(
            LocalConfiguration provides parentConfig,
            LocalContext provides context
        ) {
            val infiniteTransition = rememberInfiniteTransition(label = "BtSearchRotation")
            val rotation by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "BtRefreshIconRotation"
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.bt_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                            color = NfcTheme.colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.bt_sheet_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.5.sp,
                            color = NfcTheme.colors.textMuted
                        )
                    }
                    if (hasBtPermissions) {
                        IconButton(
                            onClick = {
                                refreshBondedDevices()
                                startNearbyScan()
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(NfcTheme.colors.surfaceElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.bt_scan_nearby),
                                tint = NfcTheme.colors.accent,
                                modifier = Modifier
                                    .size(20.dp)
                                    .then(if (isScanning) Modifier.rotate(rotation) else Modifier)
                            )
                        }
                    }
                }

                if (!hasBtPermissions) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NfcTheme.colors.surfaceCard,
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.bt_permission_required_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = NfcTheme.colors.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.bt_permission_required_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = NfcTheme.colors.textMuted
                            )
                            Button(
                                onClick = {
                                    if (requiredPermissions.isNotEmpty()) {
                                        permissionLauncher?.launch(requiredPermissions)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NfcTheme.colors.accent,
                                    contentColor = NfcTheme.colors.onAccent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.bt_grant_permission))
                            }
                        }
                    }
                } else {
                    if (pairingAddress != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NfcTheme.colors.accent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, NfcTheme.colors.accent.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = NfcTheme.colors.accent
                                )
                                Text(
                                    text = stringResource(R.string.bt_pairing_in_progress),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NfcTheme.colors.textPrimary
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.bt_bonded_section),
                        style = MaterialTheme.typography.labelSmall,
                        color = NfcTheme.colors.textMuted
                    )

                    if (bondedDevices.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NfcTheme.colors.surfaceCard,
                            border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.bt_empty_bonded),
                                style = MaterialTheme.typography.bodyMedium,
                                color = NfcTheme.colors.textMuted,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            bondedDevices.forEach { dev ->
                                BtDeviceCard(
                                    entry = dev,
                                    onClick = {
                                        onConnectProfile(
                                            PcProfile(
                                                id = UUID.randomUUID().toString().take(8).uppercase(),
                                                name = dev.name,
                                                osType = OsType.WINDOWS,
                                                transportType = TransportType.BLUETOOTH,
                                                lastUsedEndpoint = dev.address,
                                                lastPort = 0,
                                                isUsbPrioritized = false,
                                                status = LedState.DISCONNECTED
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { startNearbyScan() },
                        enabled = !isScanning,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NfcTheme.colors.accent,
                            contentColor = NfcTheme.colors.onAccent,
                            disabledContainerColor = NfcTheme.colors.accent.copy(alpha = 0.6f),
                            disabledContentColor = NfcTheme.colors.onAccent.copy(alpha = 0.85f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = NfcTheme.colors.onAccent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.bt_scanning),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = NfcTheme.colors.onAccent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.BluetoothSearching,
                                contentDescription = null,
                                tint = NfcTheme.colors.onAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.bt_scan_nearby),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = NfcTheme.colors.onAccent
                            )
                        }
                    }

                    if (nearbyDevices.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.bt_nearby_section),
                            style = MaterialTheme.typography.labelSmall,
                            color = NfcTheme.colors.textMuted
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            nearbyDevices.forEach { dev ->
                                BtDeviceCard(
                                    entry = dev,
                                    subtitleSuffix = stringResource(R.string.bt_pair_and_connect),
                                    onClick = {
                                        try {
                                            @SuppressLint("MissingPermission")
                                            val remote = adapter?.getRemoteDevice(dev.address)
                                            if (remote != null) {
                                                pairingAddress = dev.address
                                                @SuppressLint("MissingPermission")
                                                val started = remote.createBond()
                                                if (!started) {
                                                    pairingAddress = null
                                                }
                                            }
                                        } catch (_: SecurityException) {
                                            pairingAddress = null
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.bt_footer_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = NfcTheme.colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun BtDeviceCard(
    entry: BtDeviceEntry,
    subtitleSuffix: String? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NfcTheme.colors.surfaceCard,
        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(NfcTheme.colors.accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.isComputer) Icons.Outlined.Computer else Icons.Default.Bluetooth,
                    contentDescription = null,
                    tint = NfcTheme.colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.5.sp,
                    color = NfcTheme.colors.textPrimary
                )
                Text(
                    text = if (subtitleSuffix != null) "${entry.address} · $subtitleSuffix" else entry.address,
                    style = MonoSmall,
                    color = NfcTheme.colors.textMuted
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = NfcTheme.colors.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
