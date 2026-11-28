package com.nfcbridge.bridge.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nfcbridge.bridge.discovery.WifiDirectDiscoveryHelper
import com.nfcbridge.bridge.discovery.WifiDirectPeer
import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.bridge.transport.WifiDirectBridgeTransport
import com.nfcbridge.bridge.transport.WifiDirectCredentials
import com.nfcbridge.ui.R
import com.nfcbridge.ui.components.LedState
import com.nfcbridge.ui.components.NfcModalBottomSheet
import com.nfcbridge.ui.components.guardedVerticalScroll
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import java.util.UUID

/**
 * Panel unificado de vinculación Wi-Fi Direct (P2P nativo + Legacy SoftAP automático sin router).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiDirectPairingBottomSheet(
    onConnectProfile: (PcProfile) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val parentConfig = LocalConfiguration.current
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val hasRegistryOwner = LocalActivityResultRegistryOwner.current != null

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun checkPermissionsGranted(): Boolean {
        return requiredPermissions.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    var hasWfdPermissions by remember { mutableStateOf(checkPermissionsGranted()) }
    var manualSoftApMode by rememberSaveable { mutableStateOf(false) }
    var softApSsid by rememberSaveable { mutableStateOf("DIRECT-NB-") }
    var softApPass by rememberSaveable { mutableStateOf("") }
    var softApHostIp by rememberSaveable { mutableStateOf(WifiDirectBridgeTransport.DEFAULT_SOFTAP_HOST) }

    val discoveryHelper = remember(appContext) { WifiDirectDiscoveryHelper(appContext) }
    val discoveryState by discoveryHelper.state.collectAsState()

    val permissionLauncher = if (hasRegistryOwner) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            hasWfdPermissions = results.values.all { it } || checkPermissionsGranted()
        }
    } else {
        null
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(140L)
        if (!hasWfdPermissions && requiredPermissions.isNotEmpty()) {
            permissionLauncher?.launch(requiredPermissions)
        }
    }

    DisposableEffect(discoveryHelper, hasWfdPermissions, manualSoftApMode) {
        if (hasWfdPermissions && !manualSoftApMode) {
            discoveryHelper.start()
        }
        onDispose {
            discoveryHelper.stop()
        }
    }

    NfcModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.surfaceCard,
        tonalElevation = 0.dp,
        modifier = modifier.statusBarsPadding()
    ) {
        CompositionLocalProvider(
            LocalConfiguration provides parentConfig,
            LocalContext provides context
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
                    .guardedVerticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.wfd_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        color = NfcTheme.colors.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.wfd_sheet_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.5.sp,
                        color = NfcTheme.colors.textMuted
                    )
                }

                if (!manualSoftApMode) {
                    if (!hasWfdPermissions) {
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
                                    text = stringResource(R.string.wfd_permission_required_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NfcTheme.colors.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.wfd_permission_required_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NfcTheme.colors.textMuted
                                )
                                Button(
                                    onClick = {
                                        if (requiredPermissions.isNotEmpty()) {
                                            permissionLauncher?.launch(requiredPermissions)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NfcTheme.colors.accent,
                                        contentColor = NfcTheme.colors.onAccent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(stringResource(R.string.wfd_grant_permission))
                                }
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.wfd_nearby_section),
                            style = MaterialTheme.typography.labelSmall,
                            color = NfcTheme.colors.textMuted
                        )

                        if (discoveryState.isScanning && discoveryState.peers.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = NfcTheme.colors.accent
                                )
                                Text(
                                    text = stringResource(R.string.wfd_scanning),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NfcTheme.colors.textMuted
                                )
                            }
                        } else if (discoveryState.peers.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NfcTheme.colors.surfaceCard,
                                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.wfd_empty_peers),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NfcTheme.colors.textMuted,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                discoveryState.peers.forEach { peer ->
                                    WifiDirectPeerCard(
                                        peer = peer,
                                        onClick = {
                                            val creds = WifiDirectCredentials(p2pAddress = peer.address)
                                            onConnectProfile(
                                                PcProfile(
                                                    id = UUID.randomUUID().toString().take(8).uppercase(),
                                                    name = peer.name,
                                                    osType = OsType.WINDOWS,
                                                    lastUsedEndpoint = peer.address,
                                                    lastPort = WifiDirectBridgeTransport.DEFAULT_PORT,
                                                    transportType = TransportType.WIFI_DIRECT,
                                                    tokenPin = creds.encode(),
                                                    status = LedState.DISCONNECTED
                                                )
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { discoveryHelper.discoverPeers() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NfcTheme.colors.accent,
                                contentColor = NfcTheme.colors.onAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.wfd_scan_again),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { manualSoftApMode = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiTethering,
                            contentDescription = null,
                            tint = NfcTheme.colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.wfd_manual_softap_btn),
                            color = NfcTheme.colors.textPrimary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = softApSsid,
                        onValueChange = { softApSsid = it },
                        label = { Text(stringResource(R.string.wfd_ssid_label)) },
                        singleLine = true,
                        shape = NfcTheme.inputShape,
                        colors = NfcTheme.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = softApPass,
                        onValueChange = { softApPass = it },
                        label = { Text(stringResource(R.string.wfd_passphrase_label)) },
                        singleLine = true,
                        shape = NfcTheme.inputShape,
                        colors = NfcTheme.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = softApHostIp,
                        onValueChange = { softApHostIp = it },
                        label = { Text(stringResource(R.string.wfd_host_label)) },
                        singleLine = true,
                        shape = NfcTheme.inputShape,
                        colors = NfcTheme.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val canSubmitSoftAp = softApSsid.trim().isNotEmpty() &&
                        softApPass.trim().length >= 8 &&
                        softApHostIp.trim().isNotEmpty()

                    Button(
                        onClick = {
                            val cleanSsid = softApSsid.trim()
                            val cleanPass = softApPass.trim()
                            val cleanHost = softApHostIp.trim().ifBlank {
                                WifiDirectBridgeTransport.DEFAULT_SOFTAP_HOST
                            }
                            val displayPcName = cleanSsid.removePrefix("DIRECT-NB-").ifBlank { cleanSsid }
                            val creds = WifiDirectCredentials(
                                ssid = cleanSsid,
                                passphrase = cleanPass
                            )
                            onConnectProfile(
                                PcProfile(
                                    id = UUID.randomUUID().toString().take(8).uppercase(),
                                    name = displayPcName,
                                    osType = OsType.WINDOWS,
                                    lastUsedEndpoint = cleanHost,
                                    lastPort = WifiDirectBridgeTransport.DEFAULT_PORT,
                                    transportType = TransportType.WIFI_DIRECT,
                                    tokenPin = creds.encode(),
                                    status = LedState.DISCONNECTED
                                )
                            )
                        },
                        enabled = canSubmitSoftAp,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NfcTheme.colors.accent,
                            contentColor = NfcTheme.colors.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.wfd_connect_softap),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = { manualSoftApMode = false },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.wfd_back_to_p2p),
                            color = NfcTheme.colors.textPrimary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.wfd_footer_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = NfcTheme.colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun WifiDirectPeerCard(
    peer: WifiDirectPeer,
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
                    imageVector = if (peer.isComputer) Icons.Outlined.Computer else Icons.Default.WifiTethering,
                    contentDescription = null,
                    tint = NfcTheme.colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = peer.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.5.sp,
                    color = NfcTheme.colors.textPrimary
                )
                Text(
                    text = peer.address,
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
