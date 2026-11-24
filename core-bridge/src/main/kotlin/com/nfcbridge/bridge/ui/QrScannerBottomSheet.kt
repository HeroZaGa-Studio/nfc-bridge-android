package com.nfcbridge.bridge.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.NfcTheme
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Parsea el contenido raw de un código QR para extraer la información de vinculación con la PC.
 * Soporta JSON estructurado, esquemas URI nfcbridge:// o cadenas directas IP:Puerto.
 */
fun parseQrPayload(raw: String): PcProfile? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    // 1. Formato JSON: {"ip":"192.168.1.50", "port":45362, "name":"PC", "id":"...", "token":"..."}
    try {
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            val json = JSONObject(trimmed)
            val ip = json.optString("ip").ifBlank { json.optString("host") }
            if (ip.isNotBlank()) {
                val port = json.optInt("port", 45362)
                val name = json.optString("name").ifBlank { "Mi PC Windows" }
                val id = json.optString("id").ifBlank { UUID.randomUUID().toString().take(8).uppercase() }
                val token = json.optString("token")
                return PcProfile(
                    id = id,
                    name = name,
                    osType = OsType.WINDOWS,
                    transportType = TransportType.TCP,
                    lastUsedEndpoint = ip,
                    lastPort = port,
                    tokenPin = token
                )
            }
        }
    } catch (_: Exception) {}

    // 2. Formato URI: nfcbridge://192.168.1.50:45362?name=HECTOR-MASTER&id=9AAD58D9
    try {
        if (trimmed.startsWith("nfcbridge://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            val uri = Uri.parse(trimmed)
            val host = uri.host
            if (!host.isNullOrBlank()) {
                val port = if (uri.port > 0) uri.port else 45362
                val name = uri.getQueryParameter("name")?.ifBlank { null } ?: "Mi PC Windows"
                val id = uri.getQueryParameter("id")?.ifBlank { null } ?: UUID.randomUUID().toString().take(8).uppercase()
                val token = uri.getQueryParameter("token") ?: ""
                return PcProfile(
                    id = id,
                    name = name,
                    osType = OsType.WINDOWS,
                    transportType = TransportType.TCP,
                    lastUsedEndpoint = host,
                    lastPort = port,
                    tokenPin = token
                )
            }
        }
    } catch (_: Exception) {}

    // 3. Formato IP simple o IP:Puerto (ej: 192.168.1.50:45362)
    try {
        val parts = trimmed.split(":")
        if (parts.isNotEmpty()) {
            val ip = parts[0].trim()
            val ipRegex = Regex("""^\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}$""")
            if (ipRegex.matches(ip)) {
                val port = parts.getOrNull(1)?.toIntOrNull() ?: 45362
                val name = parts.getOrNull(2)?.trim()?.ifBlank { null } ?: "Mi PC Windows"
                return PcProfile(
                    id = UUID.randomUUID().toString().take(8).uppercase(),
                    name = name,
                    osType = OsType.WINDOWS,
                    transportType = TransportType.TCP,
                    lastUsedEndpoint = ip,
                    lastPort = port
                )
            }
        }
    } catch (_: Exception) {}

    return null
}

/**
 * Panel inferior con visor de cámara en vivo para escanear el código QR de vinculación con la PC.
 * Solicita el permiso de cámara en tiempo de ejecución según el requerimiento explícito del usuario.
 */
@OptIn(ExperimentalGetImage::class)
@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun QrScannerBottomSheet(
    onDismissRequest: () -> Unit,
    onProfileScanned: (PcProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val parentConfig = LocalConfiguration.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var cameraInstance by remember { mutableStateOf<Camera?>(null) }
    var isTorchOn by remember { mutableStateOf(false) }
    var isScanned by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = NfcTheme.colors.canvasDark,
        tonalElevation = 0.dp,
        modifier = modifier
    ) {
        CompositionLocalProvider(
            LocalConfiguration provides parentConfig,
            LocalContext provides context
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Barra superior del panel
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.qr_scanner_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = NfcTheme.colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = stringResource(R.string.qr_scanner_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = NfcTheme.colors.textMuted,
                            fontSize = 13.5.sp
                        )
                    }

                    if (hasCameraPermission) {
                        IconButton(
                            onClick = {
                                val next = !isTorchOn
                                isTorchOn = next
                                cameraInstance?.cameraControl?.enableTorch(next)
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (isTorchOn) NfcTheme.colors.accent else NfcTheme.colors.surfaceCard,
                                contentColor = if (isTorchOn) NfcTheme.colors.onAccent else NfcTheme.colors.textPrimary
                            )
                        ) {
                            Icon(
                                imageVector = if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = stringResource(R.string.qr_torch_toggle)
                            )
                        }
                    }
                }

                if (!hasCameraPermission) {
                    // Estado sin permiso de cámara
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = NfcTheme.colors.surfaceCard,
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(NfcTheme.colors.accent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoCamera,
                                    contentDescription = null,
                                    tint = NfcTheme.colors.accent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = stringResource(R.string.camera_permission_required_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = NfcTheme.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = stringResource(R.string.camera_permission_required_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = NfcTheme.colors.textMuted,
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NfcTheme.colors.accent,
                                    contentColor = NfcTheme.colors.onAccent
                                )
                            ) {
                                Text(
                                    text = stringResource(R.string.camera_permission_grant),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                } else {
                    // Vista previa de Cámara con CameraX y ML Kit
                    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                    DisposableEffect(Unit) {
                        onDispose {
                            cameraExecutor.shutdown()
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, NfcTheme.colors.outlineGhost, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }

                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()

                                    val preview = Preview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }

                                    val barcodeScanner = BarcodeScanning.getClient(
                                        BarcodeScannerOptions.Builder()
                                            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                            .build()
                                    )

                                    val imageAnalysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                        .also { analysis ->
                                            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                                val mediaImage = imageProxy.image
                                                if (mediaImage != null && !isScanned) {
                                                    val inputImage = InputImage.fromMediaImage(
                                                        mediaImage,
                                                        imageProxy.imageInfo.rotationDegrees
                                                    )
                                                    barcodeScanner.process(inputImage)
                                                        .addOnSuccessListener { barcodes ->
                                                            if (!isScanned) {
                                                                for (barcode in barcodes) {
                                                                    val rawValue = barcode.rawValue
                                                                    if (!rawValue.isNullOrBlank()) {
                                                                        val profile = parseQrPayload(rawValue)
                                                                        if (profile != null) {
                                                                            isScanned = true
                                                                            try {
                                                                                val vibrator = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                                                                                vibrator?.vibrate(
                                                                                    VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE)
                                                                                )
                                                                            } catch (_: Exception) {}
                                                                            previewView.post {
                                                                                onProfileScanned(profile)
                                                                            }
                                                                            break
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        .addOnCompleteListener {
                                                            imageProxy.close()
                                                        }
                                                } else {
                                                    imageProxy.close()
                                                }
                                            }
                                        }

                                    try {
                                        cameraProvider.unbindAll()
                                        val camera = cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            imageAnalysis
                                        )
                                        cameraInstance = camera
                                    } catch (_: Exception) {}
                                }, ContextCompat.getMainExecutor(ctx))

                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Cuadro objetivo (Viewfinder) de escaneo QR
                        Box(
                            modifier = Modifier
                                .size(210.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(2.5.dp, NfcTheme.colors.accent, RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            // Línea láser de escaneo animada
                            val transition = rememberInfiniteTransition(label = "LaserScan")
                            val laserOffset by transition.animateFloat(
                                initialValue = -95f,
                                targetValue = 95f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1800, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "LaserY"
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .height(2.dp)
                                    .offset { IntOffset(0, laserOffset.toInt().dp.roundToPx()) }
                                    .background(NfcTheme.colors.accent.copy(alpha = 0.85f))
                            )
                        }
                    }
                }

                // Botón Cancelar
                Button(
                    onClick = onDismissRequest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NfcTheme.colors.surfaceCard,
                        contentColor = NfcTheme.colors.textPrimary
                    ),
                    border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost)
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
