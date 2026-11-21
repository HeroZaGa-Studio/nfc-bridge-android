package com.nfcbridge.bridge.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nfcbridge.bridge.model.BridgeUiState
import com.nfcbridge.bridge.model.PairedComputer
import com.nfcbridge.ui.components.ComputerListItem
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Shared Stitch Screen 03 ("Mis computadoras"): paired PC list, mDNS discovered LAN hosts,
 * active selection, unlink confirmation, and QR pairing trigger.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyComputersScreen(
    uiState: BridgeUiState,
    onBack: () -> Unit,
    onSelectComputer: (PairedComputer) -> Unit,
    onUnlinkComputer: (String) -> Unit,
    onOpenPairingQr: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NfcTheme.colors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Mis computadoras",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("my_computers_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenPairingQr,
                containerColor = ext.accent,
                contentColor = ext.onAccent,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = "Vincular nueva PC"
                    )
                },
                text = { Text("Vincular PC") },
                modifier = Modifier.testTag("add_computer_fab")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 600.dp)
        ) {
            if (uiState.savedComputers.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        modifier = Modifier.size(72.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = ext.surfaceCard,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Computer,
                            contentDescription = "Sin computadoras guardadas",
                            tint = ext.accent,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Ninguna computadora vinculada",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Escanea el código QR desde NFC Bridge Desktop en Windows o ingresa la IP local para enlazar tu lector.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onOpenPairingQr,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.accent,
                            contentColor = ext.onAccent
                        ),
                        modifier = Modifier.testTag("empty_pair_pc_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("  Vincular ahora")
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Text(
                            text = "DISPOSITIVOS EMPAREJADOS (${uiState.savedComputers.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textMuted,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    items(uiState.savedComputers, key = { it.uuid }) { pc ->
                        val isActive = uiState.activeComputer?.uuid == pc.uuid
                        ComputerListItem(
                            name = pc.name,
                            uuid = pc.uuid,
                            endpointSummary = pc.endpointSummary(),
                            isActive = isActive,
                            ledState = uiState.ledState,
                            onSelect = { onSelectComputer(pc) },
                            onUnlink = { onUnlinkComputer(pc.uuid) }
                        )
                    }

                    if (uiState.discoveredHosts.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Radar,
                                    contentDescription = "mDNS",
                                    tint = ext.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "DETECTADAS EN RED LOCAL (mDNS)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.textMuted
                                )
                            }
                        }
                        items(uiState.discoveredHosts) { hostName ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ext.surfaceCard,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = hostName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "_nfcbridge._tcp",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textMuted
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(84.dp)) }
                }
            }
        }
    }
}
