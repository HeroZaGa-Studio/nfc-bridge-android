package com.nfcbridge.bridge.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nfcbridge.ui.R
import com.nfcbridge.bridge.discovery.DiscoveredPc
import com.nfcbridge.bridge.discovery.LanDiscoveryService
import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.components.DismissKeyboardOnSheetHide
import com.nfcbridge.ui.components.LedState
import com.nfcbridge.ui.components.NfcModalBottomSheet
import com.nfcbridge.ui.components.guardedVerticalScroll
import com.nfcbridge.ui.theme.AmberPause
import com.nfcbridge.ui.theme.LedGreen
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import java.util.UUID

/**
 * Modos de visualización del panel unificado de vinculación TCP/Wi-Fi.
 */
enum class TcpPairingMode {
    DISCOVERY,  // Búsqueda automática en red Wi-Fi
    MANUAL      // Entrada manual de IP y Puerto
}

/**
 * BottomSheet unificado de Vinculación por Red Local (TCP).
 * Integra auto-descubrimiento en Wi-Fi y formulario manual en un único panel con morphing
 * suave mediante Modifier.animateContentSize(), evitando transiciones bruscas o apertura/cierre de múltiples diálogos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TcpPairingBottomSheet(
    discoveryService: LanDiscoveryService,
    savedProfiles: List<PcProfile>,
    onConnectToProfile: (PcProfile) -> Unit,
    onConnectManual: (name: String, ip: String, port: Int) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    DismissKeyboardOnSheetHide(sheetState)
    val parentConfig = LocalConfiguration.current
    val parentContext = LocalContext.current

    var mode by rememberSaveable { mutableStateOf(TcpPairingMode.DISCOVERY) }

    val defaultPcName = stringResource(R.string.pair_default_pc_name)
    var inputPcName by rememberSaveable { mutableStateOf(defaultPcName) }
    var inputPcIp by rememberSaveable { mutableStateOf("192.168.1.") }
    var inputPort by rememberSaveable { mutableStateOf("45362") }

    val discoveryState by discoveryService.discoveryState.collectAsState()

    // Esperar ~160ms a que termine la apertura del BottomSheet antes de disparar UDP y mutar altura
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(160L)
        discoveryService.startDiscovery(savedProfiles)
    }

    DisposableEffect(Unit) {
        onDispose {
            discoveryService.stopDiscovery()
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
            LocalContext provides parentContext
        ) {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
                    .guardedVerticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        if (targetState == TcpPairingMode.MANUAL) {
                            (slideInHorizontally { width -> width / 2 } + fadeIn(tween(220)))
                                .togetherWith(slideOutHorizontally { width -> -width / 2 } + fadeOut(tween(180)))
                        } else {
                            (slideInHorizontally { width -> -width / 2 } + fadeIn(tween(220)))
                                .togetherWith(slideOutHorizontally { width -> width / 2 } + fadeOut(tween(180)))
                        }
                    },
                    label = "TcpPairingModeTransition"
                ) { currentMode ->
                    when (currentMode) {
                        TcpPairingMode.DISCOVERY -> {
                            DiscoveryContent(
                                isSearching = discoveryState.isSearching,
                                discoveredPcs = discoveryState.discoveredPcs,
                                savedProfiles = savedProfiles,
                                onSelectDiscovered = { pc ->
                                    val existingSaved = savedProfiles.find {
                                        it.id.equals(pc.id, ignoreCase = true) ||
                                            (it.lastUsedEndpoint == pc.ip && it.lastPort == pc.port)
                                    }
                                    val updatedToken = com.nfcbridge.bridge.transport.PairingTokenCodec.withCertSha256(
                                        existingSaved?.tokenPin,
                                        pc.certSha256
                                    )
                                    val profile = PcProfile(
                                        id = existingSaved?.id ?: pc.id,
                                        name = if (existingSaved?.isCustomName == true) existingSaved.name else pc.name,
                                        osType = pc.osType,
                                        lastUsedEndpoint = pc.ip,
                                        lastPort = pc.port,
                                        transportType = TransportType.TCP,
                                        isUsbPrioritized = false,
                                        status = LedState.DISCONNECTED,
                                        tokenPin = updatedToken
                                    )
                                    onConnectToProfile(profile)
                                    onDismissRequest()
                                },
                                onSelectSaved = { profile ->
                                    onConnectToProfile(profile)
                                    onDismissRequest()
                                },
                                onRefresh = {
                                    discoveryService.refresh(savedProfiles)
                                },
                                onSwitchToManual = {
                                    mode = TcpPairingMode.MANUAL
                                }
                            )
                        }

                        TcpPairingMode.MANUAL -> {
                            ManualContent(
                                inputPcName = inputPcName,
                                onNameChange = { inputPcName = it },
                                inputPcIp = inputPcIp,
                                onIpChange = { inputPcIp = it },
                                inputPort = inputPort,
                                onPortChange = { inputPort = it },
                                onBackToDiscovery = {
                                    mode = TcpPairingMode.DISCOVERY
                                },
                                onConnect = {
                                    if (inputPcIp.isNotBlank()) {
                                        val port = inputPort.toIntOrNull() ?: 45362
                                        val finalName = inputPcName.ifBlank { defaultPcName }
                                        onConnectManual(finalName, inputPcIp.trim(), port)
                                        onDismissRequest()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Contenido del modo de Búsqueda Automática en Wi-Fi.
 */
@Composable
private fun DiscoveryContent(
    isSearching: Boolean,
    discoveredPcs: List<DiscoveredPc>,
    savedProfiles: List<PcProfile>,
    onSelectDiscovered: (DiscoveredPc) -> Unit,
    onSelectSaved: (PcProfile) -> Unit,
    onRefresh: () -> Unit,
    onSwitchToManual: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotationState = if (isSearching) {
        val infiniteTransition = rememberInfiniteTransition(label = "SearchRotation")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "RefreshIconRotation"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Encabezado con título y botón de re-escaneo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.tcp_discovery_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = NfcTheme.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp
                )
                Text(
                    text = stringResource(R.string.tcp_discovery_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textMuted,
                    fontSize = 13.5.sp
                )
            }

            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(NfcTheme.colors.surfaceElevated)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.tcp_discovery_refresh),
                    tint = NfcTheme.colors.accent,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            rotationZ = if (isSearching) rotationState.value else 0f
                        }
                )
            }
        }

        // Estado 1: Buscando y aún sin resultados
        if (isSearching && discoveredPcs.isEmpty()) {
            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        color = NfcTheme.colors.accent,
                        strokeWidth = 2.5.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.tcp_discovery_searching),
                            style = MaterialTheme.typography.titleSmall,
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = stringResource(R.string.tcp_udp_broadcast_port),
                            style = MonoSmall,
                            color = NfcTheme.colors.textMuted
                        )
                    }
                }
            }
        }

        // Estado 2: Computadoras detectadas en la red Wi-Fi
        if (discoveredPcs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.tcp_discovered_pcs_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = NfcTheme.colors.textMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isSearching) {
                        Text(
                            text = stringResource(R.string.tcp_discovery_searching),
                            style = MaterialTheme.typography.labelSmall,
                            color = NfcTheme.colors.accent,
                            fontSize = 11.5.sp
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    discoveredPcs.forEach { pc ->
                        androidx.compose.runtime.key(pc.ip, pc.port) {
                            DiscoveredPcCard(
                                pc = pc,
                                onClick = { onSelectDiscovered(pc) }
                            )
                        }
                    }
                }
            }
        }

        // Estado 3: Búsqueda finalizada sin computadoras detectadas
        if (!isSearching && discoveredPcs.isEmpty()) {
            Surface(
                color = NfcTheme.colors.surfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(NfcTheme.colors.surfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WifiFind,
                            contentDescription = null,
                            tint = NfcTheme.colors.textMuted,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Text(
                        text = stringResource(R.string.tcp_discovery_no_pcs_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = stringResource(R.string.tcp_discovery_no_pcs_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = NfcTheme.colors.textMuted,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Sección opcional: Computadoras guardadas previamente
        val tcpSaved = savedProfiles.filter { it.transportType == TransportType.TCP && discoveredPcs.none { d -> d.ip == it.lastUsedEndpoint } }
        if (tcpSaved.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.tcp_saved_pcs_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = NfcTheme.colors.textMuted,
                    fontWeight = FontWeight.SemiBold
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tcpSaved.forEach { profile ->
                        SavedPcCard(
                            profile = profile,
                            onClick = { onSelectSaved(profile) }
                        )
                    }
                }
            }
        }

        // Botón para cambiar a Vinculación Manual por IP (Estilo idéntico a "Pair computer")
        Button(
            onClick = onSwitchToManual,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NfcTheme.colors.accent,
                contentColor = NfcTheme.colors.onAccent
            )
        ) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = NfcTheme.colors.onAccent
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.tcp_discovery_manual_btn),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = NfcTheme.colors.onAccent
            )
        }
    }
}

/**
 * Tarjeta de computadora detectada automáticamente en la red.
 */
@Composable
private fun DiscoveredPcCard(
    pc: DiscoveredPc,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latencyColor = if (pc.latencyMs >= 150L) AmberPause else LedGreen

    Surface(
        color = NfcTheme.colors.surfaceCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(NfcTheme.colors.accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    com.nfcbridge.ui.components.OsLogoIcon(
                        osName = pc.osType.name,
                        tint = NfcTheme.colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = pc.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.5.sp
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(latencyColor)
                        )
                        Text(
                            text = "${pc.ip}:${pc.port}",
                            style = MonoSmall,
                            color = NfcTheme.colors.textMuted
                        )
                        Text(
                            text = "• ${pc.latencyMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = latencyColor,
                            fontSize = 11.5.sp
                        )
                    }
                }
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

/**
 * Tarjeta de computadora guardada en perfiles previos.
 */
@Composable
private fun SavedPcCard(
    profile: PcProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = NfcTheme.colors.surfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(NfcTheme.colors.surfaceCard),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Computer,
                        contentDescription = null,
                        tint = NfcTheme.colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = NfcTheme.colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "${profile.lastUsedEndpoint}:${profile.lastPort}",
                        style = MonoSmall,
                        color = NfcTheme.colors.textMuted
                    )
                }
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

/**
 * Contenido del modo Manual (Formulario de IP y Puerto).
 */
@Composable
private fun ManualContent(
    inputPcName: String,
    onNameChange: (String) -> Unit,
    inputPcIp: String,
    onIpChange: (String) -> Unit,
    inputPort: String,
    onPortChange: (String) -> Unit,
    onBackToDiscovery: () -> Unit,
    onConnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Encabezado con flecha de retorno y título (Estilo limpio sin círculo, idéntico a Configuración)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onBackToDiscovery,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.tcp_discovery_back_to_search),
                    tint = NfcTheme.colors.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.pair_manual_ip_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = NfcTheme.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp
                )
                Text(
                    text = stringResource(R.string.pair_manual_ip_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NfcTheme.colors.textMuted,
                    fontSize = 13.5.sp
                )
            }
        }

        OutlinedTextField(
            value = inputPcName,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.pair_pc_name_hint)) },
            singleLine = true,
            shape = NfcTheme.inputShape,
            colors = NfcTheme.outlinedTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = inputPcIp,
                onValueChange = onIpChange,
                label = { Text(stringResource(R.string.pair_manual_ip_hint)) },
                singleLine = true,
                shape = NfcTheme.inputShape,
                colors = NfcTheme.outlinedTextFieldColors(),
                modifier = Modifier.weight(2f)
            )
            OutlinedTextField(
                value = inputPort,
                onValueChange = onPortChange,
                label = { Text(stringResource(R.string.pair_port_label)) },
                singleLine = true,
                shape = NfcTheme.inputShape,
                colors = NfcTheme.outlinedTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = onConnect,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NfcTheme.colors.accent,
                contentColor = NfcTheme.colors.onAccent
            )
        ) {
            Text(
                text = stringResource(R.string.pair_connect_button),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
        }
    }
}
