package com.nfcbridge.tools.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.ColorDrawable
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
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.MonoSmall
import com.nfcbridge.ui.theme.NfcTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class RecordPickerMode {
    LOCATION,
    WIFI,
    BLUETOOTH,
    APP,
    PHONE_CONTACT,
    VCARD_CONTACT,
    EMERGENCY_CONTACT,
    FILE,
    SEARCH_ENGINE,
    SOCIAL_NETWORK,
    VIDEO_PLATFORM,
    PAYMENT_PROVIDER
}

private object PickerDataCache {
    @Volatile var apps: List<InstalledAppEntry>? = null
    @Volatile var phones: List<ContactPhoneEntry>? = null
    @Volatile var contacts: List<VcardContactSummary>? = null
}

private fun <T> LazyListScope.groupedPickerItems(
    items: List<T>,
    keyPrefix: String,
    keySelector: (Int, T) -> Any,
    cardColor: Color,
    outlineColor: Color,
    rowContent: @Composable (T) -> Unit
) {
    itemsIndexed(
        items = items,
        key = { idx, item -> "${keyPrefix}_${keySelector(idx, item)}" },
        contentType = { _, _ -> keyPrefix }
    ) { idx, item ->
        val isFirst = idx == 0
        val isLast = idx == items.lastIndex
        val shape = when {
            isFirst && isLast -> RoundedCornerShape(16.dp)
            isFirst -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            isLast -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
            else -> RoundedCornerShape(0.dp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(cardColor)
                .drawBehind {
                    val strokePx = 1.dp.toPx()
                    val r = 16.dp.toPx()
                    val c = outlineColor
                    if (isFirst && isLast) {
                        drawRoundRect(
                            color = c,
                            topLeft = Offset(strokePx / 2f, strokePx / 2f),
                            size = Size(size.width - strokePx, size.height - strokePx),
                            cornerRadius = CornerRadius(r, r),
                            style = Stroke(width = strokePx)
                        )
                    } else {
                        drawLine(c, Offset(strokePx / 2f, if (isFirst) r else 0f), Offset(strokePx / 2f, if (isLast) size.height - r else size.height), strokePx)
                        drawLine(c, Offset(size.width - strokePx / 2f, if (isFirst) r else 0f), Offset(size.width - strokePx / 2f, if (isLast) size.height - r else size.height), strokePx)
                        if (isFirst) {
                            drawLine(c, Offset(r, strokePx / 2f), Offset(size.width - r, strokePx / 2f), strokePx)
                            drawArc(c, 180f, 90f, false, Offset(strokePx / 2f, strokePx / 2f), Size(r * 2f, r * 2f), style = Stroke(strokePx))
                            drawArc(c, 270f, 90f, false, Offset(size.width - r * 2f - strokePx / 2f, strokePx / 2f), Size(r * 2f, r * 2f), style = Stroke(strokePx))
                        }
                        if (isLast) {
                            drawLine(c, Offset(r, size.height - strokePx / 2f), Offset(size.width - r, size.height - strokePx / 2f), strokePx)
                            drawArc(c, 90f, 90f, false, Offset(strokePx / 2f, size.height - r * 2f - strokePx / 2f), Size(r * 2f, r * 2f), style = Stroke(strokePx))
                            drawArc(c, 0f, 90f, false, Offset(size.width - r * 2f - strokePx / 2f, size.height - r * 2f - strokePx / 2f), Size(r * 2f, r * 2f), style = Stroke(strokePx))
                        }
                    }
                }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                rowContent(item)
                if (!isLast) {
                    HorizontalDivider(color = outlineColor)
                }
            }
        }
    }
}

/**
 * Pantalla superpuesta a pantalla completa con la misma transición lateral GPU que Configuración,
 * manteniendo abierto el BottomSheet de edición por debajo.
 */
@Composable
fun RecordPickerOverlayDialog(
    mode: RecordPickerMode,
    initialFields: Map<String, String>,
    onDismiss: () -> Unit,
    onApplyFields: (Map<String, String>) -> Unit
) {
    val scope = rememberCoroutineScope()
    val panelAnim = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }

    fun animateClose(afterClose: () -> Unit = onDismiss) {
        if (closing) return
        closing = true
        scope.launch {
            panelAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
            afterClose()
        }
    }

    fun applyAndClose(updates: Map<String, String>) {
        onApplyFields(updates)
        animateClose(onDismiss)
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        panelAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
        )
    }

    val title = when (mode) {
        RecordPickerMode.LOCATION -> stringResource(ToolsR.string.picker_title_location)
        RecordPickerMode.WIFI -> stringResource(ToolsR.string.picker_title_wifi)
        RecordPickerMode.BLUETOOTH -> stringResource(ToolsR.string.picker_title_bt)
        RecordPickerMode.APP -> stringResource(ToolsR.string.picker_title_app)
        RecordPickerMode.PHONE_CONTACT -> stringResource(ToolsR.string.picker_title_phone)
        RecordPickerMode.VCARD_CONTACT -> stringResource(ToolsR.string.picker_title_vcard)
        RecordPickerMode.EMERGENCY_CONTACT -> stringResource(ToolsR.string.picker_title_emergency)
        RecordPickerMode.FILE -> stringResource(ToolsR.string.picker_title_file)
        RecordPickerMode.SEARCH_ENGINE -> stringResource(ToolsR.string.picker_title_search)
        RecordPickerMode.SOCIAL_NETWORK -> stringResource(ToolsR.string.picker_title_social)
        RecordPickerMode.VIDEO_PLATFORM -> stringResource(ToolsR.string.picker_title_video)
        RecordPickerMode.PAYMENT_PROVIDER -> stringResource(ToolsR.string.picker_title_payment)
    }

    val isLight = MaterialTheme.colorScheme.background.red > 0.5f
    val hostContext = LocalContext.current
    val density = LocalDensity.current
    val hostNavBottomDp = remember(hostContext) {
        val activity = generateSequence(hostContext) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
        val decor = activity?.window?.decorView
        val insets = decor?.let { ViewCompat.getRootWindowInsets(it) }
        val bottomPx = maxOf(
            insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0,
            insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.mandatorySystemGestures())?.bottom ?: 0,
            insets?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0,
            insets?.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures())?.bottom ?: 0
        )
        with(density) { bottomPx.toDp() }
    }

    Dialog(
        onDismissRequest = { animateClose() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        val view = LocalView.current
        val dialogInsetsBottomDp = maxOf(
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            WindowInsets.mandatorySystemGestures.asPaddingValues().calculateBottomPadding()
        )
        val effectiveBottomPadding = maxOf(hostNavBottomDp, dialogInsetsBottomDp)
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            if (window != null) {
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                @Suppress("DEPRECATION")
                window.clearFlags(
                    WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                        WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                        WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
                )
                window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val attrs = window.attributes
                    if (attrs.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES) {
                        attrs.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        window.attributes = attrs
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                @Suppress("DEPRECATION")
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setDimAmount(0f)
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = isLight
                    isAppearanceLightNavigationBars = isLight
                }
            }
        }

        BackHandler(enabled = !closing) {
            animateClose()
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = NfcTheme.colors.canvasDark,
                contentColor = NfcTheme.colors.textPrimary,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = size.width * (1f - panelAnim.value)
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(bottom = effectiveBottomPadding + 20.dp)
                        .padding(horizontal = 20.dp)
                        .padding(top = 16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { animateClose() },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = NfcTheme.colors.textPrimary
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NfcTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        when (mode) {
                            RecordPickerMode.LOCATION -> LocationPickerContent(
                                initialLat = initialFields["lat"]?.toDoubleOrNull(),
                                initialLon = initialFields["lon"]?.toDoubleOrNull(),
                                onConfirm = { lat, lon ->
                                    applyAndClose(
                                        mapOf(
                                            "lat" to String.format(Locale.US, "%.6f", lat),
                                            "lon" to String.format(Locale.US, "%.6f", lon)
                                        )
                                    )
                                }
                            )
                            RecordPickerMode.WIFI -> WifiPickerContent(
                                onSelect = { ssid, auth, enc ->
                                    applyAndClose(mapOf("ssid" to ssid, "auth" to auth, "enc" to enc))
                                }
                            )
                            RecordPickerMode.BLUETOOTH -> BluetoothPickerContent(
                                onSelect = { mac, name ->
                                    val updates = buildMap {
                                        put("mac", mac)
                                        if (name.isNotBlank()) put("name", name)
                                    }
                                    applyAndClose(updates)
                                }
                            )
                            RecordPickerMode.APP -> AppPickerContent(
                                onSelect = { pkg ->
                                    applyAndClose(mapOf("package" to pkg))
                                }
                            )
                            RecordPickerMode.PHONE_CONTACT -> PhoneContactPickerContent(
                                onSelect = { number ->
                                    applyAndClose(mapOf("phone" to number))
                                }
                            )
                            RecordPickerMode.VCARD_CONTACT -> VcardContactPickerContent(
                                onSelect = { fields ->
                                    applyAndClose(fields)
                                }
                            )
                            RecordPickerMode.EMERGENCY_CONTACT -> EmergencyContactPickerContent(
                                onSelect = { contactName, contactPhone ->
                                    applyAndClose(
                                        buildMap {
                                            if (contactName.isNotBlank()) put("contactName", contactName)
                                            if (contactPhone.isNotBlank()) put("contactPhone", contactPhone)
                                        }
                                    )
                                }
                            )
                            RecordPickerMode.FILE -> FilePickerContent(
                                onSelect = { uriOrPath ->
                                    applyAndClose(mapOf("url" to uriOrPath))
                                }
                            )
                            RecordPickerMode.SEARCH_ENGINE -> SearchEnginePickerContent(
                                onSelect = { preset ->
                                    if (preset.isCustom) {
                                        applyAndClose(mapOf("__search_custom" to "true"))
                                    } else {
                                        applyAndClose(
                                            mapOf(
                                                "__search_custom" to "false",
                                                "engine" to preset.domain
                                            )
                                        )
                                    }
                                }
                            )
                            RecordPickerMode.SOCIAL_NETWORK -> SocialNetworkPickerContent(
                                onSelect = { preset ->
                                    if (preset.isCustom) {
                                        applyAndClose(mapOf("__social_custom" to "true"))
                                    } else {
                                        applyAndClose(
                                            mapOf(
                                                "__social_custom" to "false",
                                                "network" to preset.prefixUrl
                                            )
                                        )
                                    }
                                }
                            )
                            RecordPickerMode.VIDEO_PLATFORM -> VideoPlatformPickerContent(
                                onSelect = { preset ->
                                    applyAndClose(mapOf("__video_base" to preset.basePrefix))
                                }
                            )
                            RecordPickerMode.PAYMENT_PROVIDER -> PaymentProviderPickerContent(
                                onSelect = { preset ->
                                    if (preset.isCustom) {
                                        applyAndClose(mapOf("__payment_custom" to "true"))
                                    } else {
                                        applyAndClose(
                                            mapOf(
                                                "__payment_custom" to "false",
                                                "provider" to preset.name
                                            )
                                        )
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

@Composable
private fun PickerPermissionCard(
    message: String,
    buttonLabel: String,
    onRequest: () -> Unit
) {
    ToolsCard {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = NfcTheme.colors.textPrimary
        )
        Button(
            onClick = onRequest,
            colors = ButtonDefaults.buttonColors(
                containerColor = NfcTheme.colors.accent,
                contentColor = NfcTheme.colors.onAccent
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(buttonLabel, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PickerSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null, tint = NfcTheme.colors.textMuted)
        },
        singleLine = true,
        shape = NfcTheme.inputShape,
        colors = NfcTheme.outlinedTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

// =============================================================================
// 1. Selector interactivo de Ubicación (Mapa Vectorial MapLibre GL + GPS + Geocoder)
// =============================================================================

private class LocationMapJsBridge(
    private val onPin: (Double, Double) -> Unit,
    private val onReady: () -> Unit
) {
    @JavascriptInterface
    fun onPinMoved(lat: Double, lon: Double) {
        onPin(lat, lon)
    }

    @JavascriptInterface
    fun onMapReady() {
        onReady()
    }
}

private fun buildVectorMapHtml(
    initLat: Double,
    initLon: Double,
    isLight: Boolean,
    accentHex: String,
    lang: String
): String {
    val bg = if (isLight) "#EEF1F6" else "#12151C"
    val gridColor = if (isLight) "rgba(0,0,0,0.035)" else "rgba(255,255,255,0.04)"
    val tileFilter = if (isLight) "none" else "invert(92%) hue-rotate(180deg) brightness(94%) contrast(92%) saturate(0.95)"
    val safeLang = lang.take(2).ifBlank { "en" }
    return """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
<style>
  *{box-sizing:border-box;-webkit-tap-highlight-color:transparent;}
  html,body,#map{margin:0;padding:0;width:100%;height:100%;overflow:hidden;background:$bg;touch-action:none;user-select:none;}
  #map{position:relative;background-image:linear-gradient($gridColor 1px,transparent 1px),linear-gradient(90deg,$gridColor 1px,transparent 1px);background-size:32px 32px;}
  .layer{position:absolute;left:0;top:0;width:100%;height:100%;transform-origin:0 0;pointer-events:none;filter:$tileFilter;will-change:transform;}
  .tile{position:absolute;width:256px;height:256px;image-rendering:auto;opacity:0;transition:opacity 160ms ease-out;pointer-events:none;}
  .tile.u{transition:none;opacity:1;}
  .tile.ready{opacity:1;}
  .marker{position:absolute;transform:translate(-50%,-50%);pointer-events:none;will-change:left,top;}
  .pin-wrap{width:32px;height:32px;border-radius:50%;background:rgba(239,68,68,0.25);display:flex;align-items:center;justify-content:center;z-index:20;}
  .pin-dot{width:15px;height:15px;border-radius:50%;background:#EF4444;border:3px solid #FFFFFF;box-shadow:0 2px 6px rgba(0,0,0,0.45);}
  .gps-wrap{width:28px;height:28px;border-radius:50%;background:rgba(59,130,246,0.22);display:flex;align-items:center;justify-content:center;z-index:15;}
  .gps-dot{width:10px;height:10px;border-radius:50%;background:$accentHex;border:2.5px solid #FFFFFF;box-shadow:0 1px 4px rgba(0,0,0,0.35);}
</style>
</head>
<body>
<div id="map">
  <div id="under" class="layer"></div>
  <div id="fg" class="layer"></div>
  <div id="gps" class="marker gps-wrap" style="display:none"><div class="gps-dot"></div></div>
  <div id="pin" class="marker pin-wrap"><div class="pin-dot"></div></div>
</div>
<script>
(function(){
  var mapEl=document.getElementById('map');
  var underEl=document.getElementById('under');
  var fgEl=document.getElementById('fg');
  var pinEl=document.getElementById('pin');
  var gpsEl=document.getElementById('gps');

  var cLat=$initLat, cLon=$initLon, zoom=15.0;
  var pinLat=$initLat, pinLon=$initLon, gpsPos=null;
  var tiles=Object.create(null), underTiles=Object.create(null);
  var animRaf=0;

  function clampLat(lat){return Math.max(-85.0511,Math.min(85.0511,lat));}
  function wrapLon(lon){var x=((lon+180)%360+360)%360-180;return x===-180?180:x;}
  function worldSize(z){return 256*Math.pow(2,z);}
  function llToWorld(lat,lon,z){
    var s=worldSize(z);
    var sin=Math.sin(clampLat(lat)*Math.PI/180);
    var y=0.5-Math.log((1+sin)/(1-sin))/(4*Math.PI);
    return {x:(wrapLon(lon)+180)/360*s, y:Math.max(0,Math.min(s,y*s))};
  }
  function worldToLl(wx,wy,z){
    var s=worldSize(z);
    var lon=wrapLon(wx/s*360-180);
    var n=Math.PI-2*Math.PI*wy/s;
    var lat=180/Math.PI*Math.atan(0.5*(Math.exp(n)-Math.exp(-n)));
    return {lat:clampLat(lat), lon:lon};
  }
  function tileUrl(z,x,y){
    var n=1<<z, wx=((x%n)+n)%n;
    var mt=(wx+y)&3;
    return 'https://mt'+mt+'.google.com/vt/lyrs=m&hl=$safeLang&scale=2&x='+wx+'&y='+y+'&z='+z;
  }
  function osmUrl(z,x,y){
    var n=1<<z, wx=((x%n)+n)%n;
    return 'https://tile.openstreetmap.org/'+z+'/'+wx+'/'+y+'.png';
  }
  function makeTileImg(z,x,y,isUnder){
    var img=document.createElement('img');
    img.className=isUnder?'tile u':'tile';
    img.decoding='async';
    img.loading='eager';
    img.draggable=false;
    img.onload=function(){img.classList.add('ready');};
    img.onerror=function(){
      if(!img.dataset.osm){
        img.dataset.osm='1';
        img.src=osmUrl(z,x,y);
      }
    };
    img.src=tileUrl(z,x,y);
    return img;
  }
  function syncTiles(targetZ,container,cache,isUnder,cxWorld,cyWorld,vw,vh){
    var scale=Math.pow(2,zoom-targetZ);
    var leftW=cxWorld/scale - vw/(2*scale);
    var topW=cyWorld/scale - vh/(2*scale);
    var rightW=leftW + vw/scale;
    var bottomW=topW + vh/scale;
    var maxT=(1<<targetZ);
    var minX=Math.floor(leftW/256)-1, maxX=Math.floor(rightW/256)+1;
    var minY=Math.max(0,Math.floor(topW/256)-1), maxY=Math.min(maxT-1,Math.floor(bottomW/256)+1);
    var seen=Object.create(null);
    for(var tx=minX;tx<=maxX;tx++){
      for(var ty=minY;ty<=maxY;ty++){
        var k=targetZ+'_'+tx+'_'+ty;
        seen[k]=true;
        var el=cache[k];
        if(!el){
          el=makeTileImg(targetZ,tx,ty,isUnder);
          el.style.left=(tx*256)+'px';
          el.style.top=(ty*256)+'px';
          cache[k]=el;
          container.appendChild(el);
        }
      }
    }
    for(var k in cache){
      if(!seen[k]){
        var node=cache[k];
        if(node && node.parentNode) node.parentNode.removeChild(node);
        delete cache[k];
      }
    }
    var ox=vw/2 - cxWorld;
    var oy=vh/2 - cyWorld;
    container.style.transform='translate3d('+ox.toFixed(2)+'px,'+oy.toFixed(2)+'px,0) scale('+scale.toFixed(5)+')';
  }
  function positionMarkers(cxWorld,cyWorld,vw,vh){
    var p=llToWorld(pinLat,pinLon,zoom);
    pinEl.style.left=(vw/2+(p.x-cxWorld))+'px';
    pinEl.style.top=(vh/2+(p.y-cyWorld))+'px';
    if(gpsPos){
      var g=llToWorld(gpsPos[0],gpsPos[1],zoom);
      gpsEl.style.display='flex';
      gpsEl.style.left=(vw/2+(g.x-cxWorld))+'px';
      gpsEl.style.top=(vh/2+(g.y-cyWorld))+'px';
    }
  }
  function render(){
    var vw=mapEl.clientWidth||window.innerWidth||360;
    var vh=mapEl.clientHeight||window.innerHeight||360;
    var zInt=Math.max(2,Math.min(19,Math.round(zoom)));
    var uZ=Math.max(2,zInt-2);
    var c=llToWorld(cLat,cLon,zoom);
    syncTiles(uZ,underEl,underTiles,true,c.x,c.y,vw,vh);
    syncTiles(zInt,fgEl,tiles,false,c.x,c.y,vw,vh);
    positionMarkers(c.x,c.y,vw,vh);
  }
  function animateTo(tLat,tLon,tZ,dur){
    if(animRaf) cancelAnimationFrame(animRaf);
    var sLat=cLat,sLon=cLon,sZ=zoom,t0=performance.now();
    tZ=Math.max(2,Math.min(19,tZ));
    function step(now){
      var p=Math.min(1,(now-t0)/dur);
      var e=1-Math.pow(1-p,3);
      cLat=sLat+(tLat-sLat)*e;
      cLon=sLon+(tLon-sLon)*e;
      zoom=sZ+(tZ-sZ)*e;
      render();
      if(p<1) animRaf=requestAnimationFrame(step);
      else animRaf=0;
    }
    animRaf=requestAnimationFrame(step);
  }

  window.setGps=function(lat,lon,fly){
    gpsPos=[lat,lon];
    if(fly){
      pinLat=lat;pinLon=lon;
      animateTo(lat,lon,Math.max(zoom,15),320);
    }else render();
  };
  window.goTo=function(lat,lon,z){
    pinLat=lat;pinLon=lon;
    animateTo(lat,lon,z||15,320);
  };
  window.zoomBy=function(delta){
    animateTo(cLat,cLon,zoom+delta,180);
  };

  var dragging=false, moved=false, lastX=0, lastY=0, startX=0, startY=0;
  var pinchDist=0, pinchZoom=zoom;
  mapEl.addEventListener('touchstart',function(ev){
    if(animRaf){cancelAnimationFrame(animRaf);animRaf=0;}
    if(ev.touches.length===1){
      var t=ev.touches[0];
      dragging=true;moved=false;lastX=startX=t.clientX;lastY=startY=t.clientY;
    }else if(ev.touches.length===2){
      dragging=false;moved=true;
      var dx=ev.touches[0].clientX-ev.touches[1].clientX;
      var dy=ev.touches[0].clientY-ev.touches[1].clientY;
      pinchDist=Math.hypot(dx,dy);pinchZoom=zoom;
    }
  },{passive:false});
  mapEl.addEventListener('touchmove',function(ev){
    ev.preventDefault();
    if(ev.touches.length===1 && dragging){
      var t=ev.touches[0];
      var dx=t.clientX-lastX, dy=t.clientY-lastY;
      if(Math.hypot(t.clientX-startX,t.clientY-startY)>8) moved=true;
      var c=llToWorld(cLat,cLon,zoom);
      var n=worldToLl(c.x-dx,c.y-dy,zoom);
      cLat=n.lat;cLon=n.lon;lastX=t.clientX;lastY=t.clientY;
      render();
    }else if(ev.touches.length===2 && pinchDist>0){
      var dx=ev.touches[0].clientX-ev.touches[1].clientX;
      var dy=ev.touches[0].clientY-ev.touches[1].clientY;
      var d=Math.hypot(dx,dy);
      if(d>0){
        zoom=Math.max(2,Math.min(19,pinchZoom+Math.log2(d/pinchDist)));
        render();
      }
    }
  },{passive:false});
  mapEl.addEventListener('touchend',function(ev){
    if(dragging && !moved && ev.changedTouches.length===1){
      var t=ev.changedTouches[0];
      var rect=mapEl.getBoundingClientRect();
      var vw=rect.width, vh=rect.height;
      var c=llToWorld(cLat,cLon,zoom);
      var tapped=worldToLl(c.x+(t.clientX-rect.left-vw/2), c.y+(t.clientY-rect.top-vh/2), zoom);
      pinLat=tapped.lat;pinLon=tapped.lon;
      render();
      if(window.AndroidBridge) AndroidBridge.onPinMoved(pinLat,pinLon);
    }
    if(ev.touches.length<2) pinchDist=0;
    if(ev.touches.length===0) dragging=false;
  });

  window.addEventListener('resize', render);
  render();
  if(window.AndroidBridge) AndroidBridge.onMapReady();
})();
</script>
</body>
</html>
    """.trimIndent()
}

@SuppressLint("MissingPermission", "SetJavaScriptEnabled")
@Composable
private fun LocationPickerContent(
    initialLat: Double?,
    initialLon: Double?,
    onConfirm: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasInitialCoords = initialLat != null && initialLon != null
    val startLat = initialLat ?: -12.0464
    val startLon = initialLon ?: -77.0428
    var pinLat by remember { mutableDoubleStateOf(startLat) }
    var pinLon by remember { mutableDoubleStateOf(startLon) }
    var gpsLat by remember { mutableStateOf<Double?>(null) }
    var gpsLon by remember { mutableStateOf<Double?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var hasAutoCentered by remember { mutableStateOf(hasInitialCoords) }
    var mapReady by remember { mutableStateOf(false) }
    var mapLoading by remember { mutableStateOf(true) }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    var permissionGranted by remember { mutableStateOf(hasLocationPermission()) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permissionGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    LaunchedEffect(Unit) {
        if (!permissionGranted) {
            permLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val isLight = MaterialTheme.colorScheme.background.red > 0.5f
    val accentHex = String.format(Locale.US, "#%06X", 0xFFFFFF and NfcTheme.colors.accent.toArgb())
    val surfaceBgArgb = NfcTheme.colors.surfaceCard.toArgb()
    val langCode = Locale.getDefault().language

    val webView = remember {
        WebView(context).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            setBackgroundColor(surfaceBgArgb)
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    mapLoading = false
                }
            }
            addJavascriptInterface(
                LocationMapJsBridge(
                    onPin = { lat, lon ->
                        post {
                            pinLat = lat
                            pinLon = lon
                        }
                    },
                    onReady = {
                        post {
                            mapReady = true
                            mapLoading = false
                        }
                    }
                ),
                "AndroidBridge"
            )
            loadDataWithBaseURL(
                "https://localhost/",
                buildVectorMapHtml(startLat, startLon, isLight, accentHex, langCode),
                "text/html",
                "utf-8",
                null
            )
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    DisposableEffect(permissionGranted) {
        if (!permissionGranted) {
            onDispose { }
        } else {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val providers = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    add(LocationManager.FUSED_PROVIDER)
                }
                add(LocationManager.GPS_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
                add(LocationManager.PASSIVE_PROVIDER)
            }
            val bestLast = providers.mapNotNull { provider ->
                try {
                    if (lm?.isProviderEnabled(provider) == true) lm.getLastKnownLocation(provider) else null
                } catch (_: Exception) {
                    null
                }
            }.maxByOrNull { it.time }

            if (bestLast != null) {
                gpsLat = bestLast.latitude
                gpsLon = bestLast.longitude
                if (!hasAutoCentered) {
                    pinLat = bestLast.latitude
                    pinLon = bestLast.longitude
                    hasAutoCentered = true
                }
            }

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    gpsLat = location.latitude
                    gpsLon = location.longitude
                    val shouldFly = !hasAutoCentered
                    if (shouldFly) {
                        pinLat = location.latitude
                        pinLon = location.longitude
                        hasAutoCentered = true
                    }
                    if (mapReady) {
                        webView.evaluateJavascript(
                            "window.setGps(${location.latitude}, ${location.longitude}, $shouldFly);",
                            null
                        )
                    }
                }
            }

            providers.filter { it != LocationManager.PASSIVE_PROVIDER }.forEach { p ->
                try {
                    if (lm?.isProviderEnabled(p) == true) {
                        lm.requestLocationUpdates(p, 2000L, 5f, listener, Looper.getMainLooper())
                    }
                } catch (_: Exception) {
                }
            }

            onDispose {
                try {
                    lm?.removeUpdates(listener)
                } catch (_: Exception) {
                }
            }
        }
    }

    LaunchedEffect(mapReady, gpsLat, gpsLon) {
        val glat = gpsLat
        val glon = gpsLon
        if (mapReady && glat != null && glon != null) {
            val flyToStart = !hasInitialCoords
            webView.evaluateJavascript("window.setGps($glat, $glon, $flyToStart);", null)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = NfcTheme.colors.surfaceCard,
            contentColor = NfcTheme.colors.textPrimary,
            border = BorderStroke(1.dp, NfcTheme.colors.accent.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onConfirm(pinLat, pinLon) }
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = NfcTheme.colors.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(ToolsR.string.picker_loc_use_data),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = NfcTheme.colors.textPrimary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NfcTheme.colors.surfaceElevated,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Lat : ${String.format(Locale.US, "%.6f", pinLat)}",
                            style = MonoSmall,
                            color = NfcTheme.colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NfcTheme.colors.surfaceElevated,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Lng : ${String.format(Locale.US, "%.6f", pinLon)}",
                            style = MonoSmall,
                            color = NfcTheme.colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (!permissionGranted) {
            PickerPermissionCard(
                message = stringResource(ToolsR.string.picker_loc_perm_msg),
                buttonLabel = stringResource(ToolsR.string.picker_loc_perm_btn),
                onRequest = {
                    permLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(ToolsR.string.picker_loc_search_hint)) },
                singleLine = true,
                shape = NfcTheme.inputShape,
                colors = NfcTheme.outlinedTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = NfcTheme.inputShape,
                color = NfcTheme.colors.surfaceCard,
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier
                    .size(56.dp)
                    .clip(NfcTheme.inputShape)
                    .clickable(enabled = !isSearching) {
                        val q = searchQuery.trim()
                        if (q.isNotEmpty()) {
                            isSearching = true
                            scope.launch(Dispatchers.IO) {
                                try {
                                    @Suppress("DEPRECATION")
                                    val results = Geocoder(context, Locale.getDefault()).getFromLocationName(q, 1)
                                    val hit = results?.firstOrNull()
                                    if (hit != null) {
                                        withContext(Dispatchers.Main) {
                                            pinLat = hit.latitude
                                            pinLon = hit.longitude
                                            webView.evaluateJavascript("window.goTo(${hit.latitude}, ${hit.longitude}, 16);", null)
                                        }
                                    }
                                } catch (_: Exception) {
                                } finally {
                                    withContext(Dispatchers.Main) {
                                        isSearching = false
                                    }
                                }
                            }
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = NfcTheme.colors.accent
                        )
                    } else {
                        Icon(Icons.Default.Search, contentDescription = stringResource(ToolsR.string.tools_action_search), tint = NfcTheme.colors.accent)
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = NfcTheme.colors.surfaceCard,
            border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
            ) {
                AndroidView(
                    factory = { webView },
                    modifier = Modifier.fillMaxSize()
                )

                if (mapLoading) {
                    CircularProgressIndicator(
                        color = NfcTheme.colors.accent,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                Surface(
                    color = NfcTheme.colors.surfaceCard.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = stringResource(ToolsR.string.picker_loc_tap_pin),
                        style = MaterialTheme.typography.labelSmall,
                        color = NfcTheme.colors.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = NfcTheme.colors.surfaceCard,
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (!permissionGranted) {
                                    permLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                } else {
                                    val glat = gpsLat
                                    val glon = gpsLon
                                    if (glat != null && glon != null) {
                                        pinLat = glat
                                        pinLon = glon
                                        webView.evaluateJavascript("window.goTo($glat, $glon, 16);", null)
                                    }
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.MyLocation, contentDescription = stringResource(ToolsR.string.picker_loc_my_loc), tint = NfcTheme.colors.accent)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NfcTheme.colors.surfaceCard,
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost)
                    ) {
                        Column {
                            IconButton(
                                onClick = { webView.evaluateJavascript("window.zoomBy(1);", null) },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = stringResource(ToolsR.string.picker_loc_zoom_in), tint = NfcTheme.colors.textPrimary)
                            }
                            HorizontalDivider(color = NfcTheme.colors.outlineGhost, modifier = Modifier.width(42.dp))
                            IconButton(
                                onClick = { webView.evaluateJavascript("window.zoomBy(-1);", null) },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = stringResource(ToolsR.string.picker_loc_zoom_out), tint = NfcTheme.colors.textPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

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
private fun WifiPickerContent(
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_wifi_filter))
            }
            Surface(
                shape = NfcTheme.inputShape,
                color = NfcTheme.colors.surfaceCard,
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier
                    .size(56.dp)
                    .clip(NfcTheme.inputShape)
                    .clickable(enabled = !scanning) { refreshWifi(triggerActiveScan = true) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (scanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = NfcTheme.colors.accent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(ToolsR.string.picker_wifi_refresh),
                            tint = NfcTheme.colors.accent
                        )
                    }
                }
            }
        }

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
                    keySelector = { _, net -> System.identityHashCode(net) },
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
                        Icon(Icons.Default.Wifi, contentDescription = null, tint = NfcTheme.colors.accent, modifier = Modifier.size(22.dp))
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
private fun BluetoothPickerContent(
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_bt_filter))
            }
            Surface(
                shape = NfcTheme.inputShape,
                color = NfcTheme.colors.surfaceCard,
                border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                modifier = Modifier
                    .size(56.dp)
                    .clip(NfcTheme.inputShape)
                    .clickable(enabled = !isScanning) { loadBondedAndScan() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = NfcTheme.colors.accent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(ToolsR.string.tools_action_search),
                            tint = NfcTheme.colors.accent
                        )
                    }
                }
            }
        }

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
                        Icon(Icons.Default.Bluetooth, contentDescription = null, tint = NfcTheme.colors.accent, modifier = Modifier.size(22.dp))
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

// =============================================================================
// 4. Selector de Aplicaciones Instaladas
// =============================================================================

private data class InstalledAppEntry(
    val label: String,
    val packageName: String,
    val icon: ImageBitmap?
)

@Composable
private fun AppPickerContent(
    onSelect: (packageName: String) -> Unit
) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf(PickerDataCache.apps ?: emptyList()) }
    var loading by remember { mutableStateOf(PickerDataCache.apps == null) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (PickerDataCache.apps == null) {
            delay(180)
            val loaded = withContext(Dispatchers.IO) {
                val pm = context.packageManager
                val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolved = pm.queryIntentActivities(mainIntent, 0)
                val seen = LinkedHashMap<String, InstalledAppEntry>(resolved.size)
                resolved.forEach { ri ->
                    val pkg = ri.activityInfo?.packageName ?: return@forEach
                    if (!seen.containsKey(pkg)) {
                        val label = ri.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                        val bmp = drawableToImageBitmap(ri.loadIcon(pm))
                        seen[pkg] = InstalledAppEntry(label, pkg, bmp)
                    }
                }
                seen.values.sortedBy { it.label.lowercase() }
            }
            PickerDataCache.apps = loaded
            apps = loaded
        }
        loading = false
    }

    val filtered = remember(apps, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) apps
        else apps.filter { normalizedContains(it.label, q) || normalizedContains(it.packageName, q) }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_app_filter))

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NfcTheme.colors.accent)
            }
        } else if (filtered.isEmpty()) {
            ToolsCard {
                Text(stringResource(ToolsR.string.picker_app_empty), color = NfcTheme.colors.textMuted)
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
                    keyPrefix = "app",
                    keySelector = { _, app -> app.packageName },
                    cardColor = cardColor,
                    outlineColor = outlineColor
                ) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(app.packageName) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (app.icon != null) {
                            Image(
                                bitmap = app.icon,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Icon(Icons.Default.Apps, contentDescription = null, tint = NfcTheme.colors.accent, modifier = Modifier.size(30.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = NfcTheme.colors.textPrimary)
                            Text(app.packageName, style = MonoSmall, color = NfcTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

private fun drawableToImageBitmap(drawable: android.graphics.drawable.Drawable?): ImageBitmap? {
    if (drawable == null) return null
    return try {
        val size = 72
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        bmp.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

// =============================================================================
// 5. Selector de Números de Contacto (Teléfono y SMS)
// =============================================================================

private data class ContactExtraMetadata(
    val nickname: String = "",
    val searchTerms: String = ""
)

private fun loadContactExtrasMap(context: Context): Map<Long, ContactExtraMetadata> {
    val nickMap = HashMap<Long, String>(64)
    val termsMap = HashMap<Long, StringBuilder>(128)
    val mimeTypes = arrayOf(
        ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE,
        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE,
        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
        ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE,
        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE
    )
    val selection = "${ContactsContract.Data.MIMETYPE} IN (?,?,?,?,?)"
    try {
        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(
                ContactsContract.Data.CONTACT_ID,
                ContactsContract.Data.MIMETYPE,
                ContactsContract.Data.DATA1,
                ContactsContract.Data.DATA4
            ),
            selection,
            mimeTypes,
            null
        )?.use { c ->
            val cidIdx = c.getColumnIndex(ContactsContract.Data.CONTACT_ID)
            val mimeIdx = c.getColumnIndex(ContactsContract.Data.MIMETYPE)
            val d1Idx = c.getColumnIndex(ContactsContract.Data.DATA1)
            val d4Idx = c.getColumnIndex(ContactsContract.Data.DATA4)
            while (c.moveToNext()) {
                if (cidIdx < 0 || mimeIdx < 0) continue
                val cid = c.getLong(cidIdx)
                val mime = c.getString(mimeIdx) ?: continue
                val d1 = if (d1Idx >= 0) c.getString(d1Idx).orEmpty().trim() else ""
                val d4 = if (d4Idx >= 0) c.getString(d4Idx).orEmpty().trim() else ""
                if (mime == ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE && d1.isNotEmpty() && !nickMap.containsKey(cid)) {
                    nickMap[cid] = d1
                }
                if (d1.isNotEmpty() || d4.isNotEmpty()) {
                    val sb = termsMap.getOrPut(cid) { StringBuilder() }
                    if (d1.isNotEmpty()) {
                        if (sb.isNotEmpty()) sb.append(' ')
                        sb.append(d1)
                    }
                    if (d4.isNotEmpty() && mime == ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE) {
                        if (sb.isNotEmpty()) sb.append(' ')
                        sb.append(d4)
                    }
                }
            }
        }
    } catch (_: Exception) {
    }
    val allIds = HashSet<Long>(nickMap.size + termsMap.size).apply {
        addAll(nickMap.keys)
        addAll(termsMap.keys)
    }
    return allIds.associateWith { cid ->
        ContactExtraMetadata(
            nickname = nickMap[cid].orEmpty(),
            searchTerms = termsMap[cid]?.toString().orEmpty()
        )
    }
}

private data class ContactPhoneEntry(
    val id: String,
    val name: String,
    val number: String,
    val label: String,
    val nickname: String = "",
    val normalizedSearch: String = normalizeForSearch("$name $number")
)

private fun fastPhoneTypeLabel(context: Context, type: Int, customLabel: String?): String = when (type) {
    ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> context.getString(ToolsR.string.picker_phone_type_mobile)
    ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> context.getString(ToolsR.string.picker_phone_type_home)
    ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> context.getString(ToolsR.string.picker_phone_type_work)
    ContactsContract.CommonDataKinds.Phone.TYPE_MAIN -> context.getString(ToolsR.string.picker_phone_type_main)
    ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK -> context.getString(ToolsR.string.picker_phone_type_fax_work)
    ContactsContract.CommonDataKinds.Phone.TYPE_FAX_HOME -> context.getString(ToolsR.string.picker_phone_type_fax_home)
    ContactsContract.CommonDataKinds.Phone.TYPE_CUSTOM -> customLabel?.takeIf { it.isNotBlank() }
        ?: context.getString(ToolsR.string.preset_custom_name)
    else -> context.getString(ToolsR.string.picker_phone_type_other)
}

private suspend fun loadCachedPhoneEntries(context: Context): List<ContactPhoneEntry> {
    PickerDataCache.phones?.let { return it }
    delay(180)
    return withContext(Dispatchers.IO) {
        val extrasMap = loadContactExtrasMap(context)
        val res = ArrayList<ContactPhoneEntry>(256)
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone._ID,
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
        )?.use { c ->
            val idIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
            val cidIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
            val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val typeIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
            val lblIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LABEL)
            while (c.moveToNext()) {
                val number = if (numIdx >= 0) c.getString(numIdx).orEmpty().trim() else ""
                if (number.isEmpty()) continue
                val id = if (idIdx >= 0) c.getString(idIdx).orEmpty() else "${res.size}"
                val cid = if (cidIdx >= 0) c.getLong(cidIdx) else -1L
                val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty().ifBlank { number } else number
                val typeInt = if (typeIdx >= 0) c.getInt(typeIdx) else ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                val customLbl = if (lblIdx >= 0) c.getString(lblIdx) else null
                val typeLabel = fastPhoneTypeLabel(context, typeInt, customLbl)
                val extras = extrasMap[cid]
                val nickname = extras?.nickname.orEmpty()
                val searchBlob = normalizeForSearch(
                    buildString {
                        append(name).append(' ').append(number)
                        if (!extras?.searchTerms.isNullOrBlank()) {
                            append(' ').append(extras!!.searchTerms)
                        }
                    }
                )
                res += ContactPhoneEntry(
                    id = "${id}_$number",
                    name = name,
                    number = number,
                    label = typeLabel,
                    nickname = nickname,
                    normalizedSearch = searchBlob
                )
            }
        }
        PickerDataCache.phones = res
        res
    }
}

@Composable
private fun PhoneContactPickerContent(
    onSelect: (phone: String) -> Unit
) {
    PhoneOrEmergencyContactPickerContent(
        permissionMessage = stringResource(ToolsR.string.picker_phone_perm_msg),
        onSelectEntry = { entry -> onSelect(entry.number) }
    )
}

@Composable
private fun EmergencyContactPickerContent(
    onSelect: (name: String, phone: String) -> Unit
) {
    PhoneOrEmergencyContactPickerContent(
        permissionMessage = stringResource(ToolsR.string.picker_emergency_perm_msg),
        onSelectEntry = { entry -> onSelect(entry.name, entry.number) }
    )
}

@Composable
private fun PhoneOrEmergencyContactPickerContent(
    permissionMessage: String,
    onSelectEntry: (ContactPhoneEntry) -> Unit
) {
    val context = LocalContext.current
    var hasPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPerm = granted }

    var itemsList by remember { mutableStateOf(PickerDataCache.phones ?: emptyList()) }
    var loading by remember { mutableStateOf(hasPerm && PickerDataCache.phones == null) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (!hasPerm) permLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

    LaunchedEffect(hasPerm) {
        if (!hasPerm) return@LaunchedEffect
        if (PickerDataCache.phones == null) {
            loading = true
            itemsList = loadCachedPhoneEntries(context)
        } else {
            itemsList = PickerDataCache.phones.orEmpty()
        }
        loading = false
    }

    val filtered = remember(itemsList, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) itemsList
        else itemsList.filter { it.normalizedSearch.contains(q) }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasPerm) {
            PickerPermissionCard(
                message = permissionMessage,
                buttonLabel = stringResource(ToolsR.string.picker_contacts_allow),
                onRequest = { permLauncher.launch(Manifest.permission.READ_CONTACTS) }
            )
            return@Column
        }

        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_phone_filter))

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NfcTheme.colors.accent)
            }
        } else if (filtered.isEmpty()) {
            ToolsCard {
                Text(stringResource(ToolsR.string.picker_phone_empty), color = NfcTheme.colors.textMuted)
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
                    keyPrefix = "phone",
                    keySelector = { _, entry -> System.identityHashCode(entry) },
                    cardColor = cardColor,
                    outlineColor = outlineColor
                ) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectEntry(entry) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(NfcTheme.colors.accentSoft, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = NfcTheme.colors.accent, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = NfcTheme.colors.textPrimary)
                            val subLine = if (entry.nickname.isNotBlank()) {
                                "${entry.nickname} · ${entry.number} · ${entry.label}"
                            } else {
                                "${entry.number} · ${entry.label}"
                            }
                            Text(subLine, style = MaterialTheme.typography.bodySmall, color = NfcTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 6. Selector de Contactos Completos (vCard auto-rellenado)
// =============================================================================

private data class VcardContactSummary(
    val contactId: Long,
    val displayName: String,
    val subtitle: String,
    val normalizedSearch: String = normalizeForSearch("$displayName $subtitle")
)

@Composable
private fun VcardContactPickerContent(
    onSelect: (Map<String, String>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPerm = granted }

    var contacts by remember { mutableStateOf(PickerDataCache.contacts ?: emptyList()) }
    var loading by remember { mutableStateOf(hasPerm && PickerDataCache.contacts == null) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (!hasPerm) permLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

    LaunchedEffect(hasPerm) {
        if (!hasPerm) return@LaunchedEffect
        if (PickerDataCache.contacts == null) {
            loading = true
            delay(180)
            val loaded = withContext(Dispatchers.IO) {
                val extrasMap = loadContactExtrasMap(context)
                val phoneMap = HashMap<Long, String>(256)
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.NUMBER),
                    null,
                    null,
                    null
                )?.use { c ->
                    val cidIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                    val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (c.moveToNext()) {
                        if (cidIdx >= 0 && numIdx >= 0) {
                            val cid = c.getLong(cidIdx)
                            val num = c.getString(numIdx).orEmpty().trim()
                            if (num.isNotEmpty() && !phoneMap.containsKey(cid)) phoneMap[cid] = num
                        }
                    }
                }

                val list = ArrayList<VcardContactSummary>(256)
                val defaultTapHint = context.getString(ToolsR.string.picker_vcard_tap_import)
                context.contentResolver.query(
                    ContactsContract.Contacts.CONTENT_URI,
                    arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
                    null,
                    null,
                    "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} ASC"
                )?.use { c ->
                    val idIdx = c.getColumnIndex(ContactsContract.Contacts._ID)
                    val nameIdx = c.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                    while (c.moveToNext()) {
                        val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                        val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty().trim() else ""
                        if (name.isEmpty()) continue
                        val extras = extrasMap[id]
                        val phone = phoneMap[id].orEmpty()
                        val sub = when {
                            !extras?.nickname.isNullOrBlank() && phone.isNotBlank() -> "${extras!!.nickname} · $phone"
                            !extras?.nickname.isNullOrBlank() -> extras!!.nickname
                            phone.isNotBlank() -> phone
                            else -> defaultTapHint
                        }
                        val searchBlob = normalizeForSearch(
                            buildString {
                                append(name)
                                if (phone.isNotBlank()) append(' ').append(phone)
                                if (!extras?.searchTerms.isNullOrBlank()) append(' ').append(extras!!.searchTerms)
                            }
                        )
                        list += VcardContactSummary(id, name, sub, searchBlob)
                    }
                }
                list
            }
            PickerDataCache.contacts = loaded
            contacts = loaded
        } else {
            contacts = PickerDataCache.contacts.orEmpty()
        }
        loading = false
    }

    val filtered = remember(contacts, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) contacts
        else contacts.filter { it.normalizedSearch.contains(q) }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasPerm) {
            PickerPermissionCard(
                message = stringResource(ToolsR.string.picker_vcard_perm_msg),
                buttonLabel = stringResource(ToolsR.string.picker_contacts_allow),
                onRequest = { permLauncher.launch(Manifest.permission.READ_CONTACTS) }
            )
            return@Column
        }

        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_vcard_filter))

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NfcTheme.colors.accent)
            }
        } else if (filtered.isEmpty()) {
            ToolsCard {
                Text(stringResource(ToolsR.string.picker_vcard_empty), color = NfcTheme.colors.textMuted)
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
                    keyPrefix = "vcard",
                    keySelector = { _, person -> person.contactId },
                    cardColor = cardColor,
                    outlineColor = outlineColor
                ) { person ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    val fields = loadVcardFieldsForContact(context, person.contactId, person.displayName)
                                    onSelect(fields)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(NfcTheme.colors.accentSoft, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = NfcTheme.colors.accent, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(person.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = NfcTheme.colors.textPrimary)
                            Text(person.subtitle, style = MaterialTheme.typography.bodySmall, color = NfcTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

private suspend fun loadVcardFieldsForContact(
    context: Context,
    contactId: Long,
    fallbackName: String
): Map<String, String> = withContext(Dispatchers.IO) {
    var fullName = fallbackName
    var org = ""
    var phone = ""
    var email = ""
    var address = ""
    var website = ""

    context.contentResolver.query(
        ContactsContract.Data.CONTENT_URI,
        null,
        "${ContactsContract.Data.CONTACT_ID} = ?",
        arrayOf(contactId.toString()),
        null
    )?.use { c ->
        val mimeIdx = c.getColumnIndex(ContactsContract.Data.MIMETYPE)
        while (c.moveToNext()) {
            val mime = if (mimeIdx >= 0) c.getString(mimeIdx) else continue
            when (mime) {
                ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                    val given = c.getColumnIndex(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME)
                        .takeIf { it >= 0 }?.let { c.getString(it) }.orEmpty().trim()
                    val family = c.getColumnIndex(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME)
                        .takeIf { it >= 0 }?.let { c.getString(it) }.orEmpty().trim()
                    val combined = "$given $family".trim()
                    if (combined.isNotEmpty()) fullName = combined
                }
                ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                    if (org.isEmpty()) {
                        org = c.getColumnIndex(ContactsContract.CommonDataKinds.Organization.COMPANY)
                            .takeIf { it >= 0 }?.let { c.getString(it) }.orEmpty().trim()
                    }
                }
                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                    if (phone.isEmpty()) {
                        phone = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                            .takeIf { it >= 0 }?.let { c.getString(it) }.orEmpty().trim()
                    }
                }
                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                    if (email.isEmpty()) {
                        email = c.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                            .takeIf { it >= 0 }?.let { c.getString(it) }.orEmpty().trim()
                    }
                }
                ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                    if (address.isEmpty()) {
                        address = c.getColumnIndex(ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS)
                            .takeIf { it >= 0 }?.let { c.getString(it) }.orEmpty().trim()
                    }
                }
                ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE -> {
                    if (website.isEmpty()) {
                        website = c.getColumnIndex(ContactsContract.CommonDataKinds.Website.URL)
                            .takeIf { it >= 0 }?.let { c.getString(it) }.orEmpty().trim()
                    }
                }
            }
        }
    }

    mapOf(
        "name" to fullName,
        "org" to org,
        "phone" to phone,
        "email" to email,
        "address" to address,
        "website" to website
    )
}

// =============================================================================
// 7. Selector de Archivos (Explorador integrado + Archivos nativo del sistema)
// =============================================================================

private data class LocalFileEntry(
    val name: String,
    val pathOrUri: String,
    val detail: String
)

private enum class FileFilterTab(@StringRes val labelRes: Int) {
    DOWNLOADS(ToolsR.string.picker_file_tab_downloads),
    RECENT(ToolsR.string.picker_file_tab_recent)
}

@Composable
private fun FilePickerContent(
    onSelect: (uriOrPath: String) -> Unit
) {
    val context = LocalContext.current
    val requiredPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    fun checkPerms(): Boolean = requiredPerms.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    var hasPerm by remember { mutableStateOf(checkPerms()) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasPerm = checkPerms() }

    val openNativeDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val resolved = resolveSelectedDocumentPath(context, uri)
            onSelect(resolved)
        }
    }

    var selectedTab by remember { mutableStateOf(FileFilterTab.DOWNLOADS) }
    var files by remember { mutableStateOf<List<LocalFileEntry>>(emptyList()) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (!hasPerm) permLauncher.launch(requiredPerms)
    }

    LaunchedEffect(hasPerm, selectedTab) {
        files = withContext(Dispatchers.IO) {
            val out = LinkedHashMap<String, LocalFileEntry>()
            // 1. Descargas públicas / MediaStore Downloads
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    context.contentResolver.query(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        arrayOf(
                            MediaStore.Downloads._ID,
                            MediaStore.Downloads.DISPLAY_NAME,
                            MediaStore.Downloads.SIZE,
                            MediaStore.Downloads.DATA
                        ),
                        null,
                        null,
                        "${MediaStore.Downloads.DATE_MODIFIED} DESC"
                    )?.use { c ->
                        val idIdx = c.getColumnIndex(MediaStore.Downloads._ID)
                        val nameIdx = c.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                        val sizeIdx = c.getColumnIndex(MediaStore.Downloads.SIZE)
                        val dataIdx = c.getColumnIndex(MediaStore.Downloads.DATA)
                        while (c.moveToNext() && out.size < 80) {
                            val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                            val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else context.getString(ToolsR.string.picker_file_default_name)
                            val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                            val rawPath = if (dataIdx >= 0) c.getString(dataIdx) else null
                            val uriStr = if (!rawPath.isNullOrBlank()) "file://$rawPath"
                            else ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id).toString()
                            out[uriStr] = LocalFileEntry(name, uriStr, formatFileSize(size, context.getString(ToolsR.string.picker_file_default_name)))
                        }
                    }
                } catch (_: Exception) {
                }
            }

            if (selectedTab == FileFilterTab.RECENT && hasPerm) {
                try {
                    context.contentResolver.query(
                        MediaStore.Files.getContentUri("external"),
                        arrayOf(
                            MediaStore.Files.FileColumns._ID,
                            MediaStore.Files.FileColumns.DISPLAY_NAME,
                            MediaStore.Files.FileColumns.SIZE,
                            MediaStore.Files.FileColumns.DATA
                        ),
                        null,
                        null,
                        "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                    )?.use { c ->
                        val idIdx = c.getColumnIndex(MediaStore.Files.FileColumns._ID)
                        val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                        val sizeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                        val dataIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                        while (c.moveToNext() && out.size < 100) {
                            val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                            val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else continue
                            if (name.isBlank() || name.startsWith(".") || name.startsWith(".trashed", ignoreCase = true)) continue
                            val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                            val rawPath = if (dataIdx >= 0) c.getString(dataIdx) else null
                            if (rawPath != null && (rawPath.contains("/.trashed", ignoreCase = true) || rawPath.contains("/."))) continue
                            val uriStr = if (!rawPath.isNullOrBlank()) "file://$rawPath"
                            else ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), id).toString()
                            out.putIfAbsent(uriStr, LocalFileEntry(name, uriStr, formatFileSize(size, context.getString(ToolsR.string.picker_file_default_name))))
                        }
                    }
                } catch (_: Exception) {
                }
            }

            // 2. Fallback directorio público Descargas / Documentos
            listOf(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            ).forEach { dir ->
                try {
                    dir?.listFiles()?.filter { it.isFile && !it.name.startsWith(".") && !it.name.startsWith(".trashed", ignoreCase = true) }
                        ?.sortedByDescending { it.lastModified() }?.take(40)?.forEach { f ->
                        val path = "file://${f.absolutePath}"
                        out.putIfAbsent(path, LocalFileEntry(f.name, path, formatFileSize(f.length(), context.getString(ToolsR.string.picker_file_default_name))))
                    }
                } catch (_: Exception) {
                }
            }

            out.values.toList()
        }
    }

    val filtered = remember(files, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) files else files.filter { normalizedContains(it.name, q) }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Acceso directo al selector nativo de Archivos del sistema
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = NfcTheme.colors.surfaceCard,
            contentColor = NfcTheme.colors.textPrimary,
            border = BorderStroke(1.dp, NfcTheme.colors.accent.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { openNativeDocLauncher.launch(arrayOf("*/*")) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = NfcTheme.colors.accent)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(ToolsR.string.picker_file_open_native),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = NfcTheme.colors.textPrimary
                    )
                    Text(
                        text = stringResource(ToolsR.string.picker_file_open_native_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = NfcTheme.colors.textMuted
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FileFilterTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                FilterChip(
                    selected = selected,
                    onClick = { selectedTab = tab },
                    label = { Text(stringResource(tab.labelRes)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NfcTheme.colors.accentSoft,
                        selectedLabelColor = NfcTheme.colors.accent
                    )
                )
            }
            if (!hasPerm) {
                OutlinedButton(
                    onClick = { permLauncher.launch(requiredPerms) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(ToolsR.string.picker_file_allow))
                }
            }
        }

        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_file_filter))

        if (filtered.isEmpty()) {
            ToolsCard {
                Text(
                    text = stringResource(ToolsR.string.picker_file_empty),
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
                    keyPrefix = "file",
                    keySelector = { _, file -> file.pathOrUri },
                    cardColor = cardColor,
                    outlineColor = outlineColor
                ) { file ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(file.pathOrUri) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = iconForFileName(file.name),
                            contentDescription = null,
                            tint = NfcTheme.colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = NfcTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(file.detail, style = MaterialTheme.typography.bodySmall, color = NfcTheme.colors.textMuted)
                        }
                    }
                }
            }
        }
    }
}

private val videoFileExts = setOf("mp4", "mkv", "avi", "mov", "webm", "wmv", "flv", "m4v", "3gp", "mpeg", "mpg", "ts")
private val audioFileExts = setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "wma", "opus", "amr", "mid", "midi", "aiff")
private val imageFileExts = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "tiff", "tif", "ico", "raw", "dng", "avif")
private val contactFileExts = setOf("vcf", "vcard")
private val compressedFileExts = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "lz", "lzma", "cab", "iso")

private fun iconForFileName(fileName: String): androidx.compose.ui.graphics.vector.ImageVector {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (ext) {
        in videoFileExts -> Icons.Default.VideoFile
        in audioFileExts -> Icons.Default.AudioFile
        in imageFileExts -> Icons.Default.Image
        in contactFileExts -> Icons.Default.ContactPage
        in compressedFileExts -> Icons.Default.FolderZip
        else -> Icons.Default.Description
    }
}

private fun resolveSelectedDocumentPath(context: Context, uri: Uri): String {
    if (uri.scheme == "file") return uri.toString()
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = c.getString(idx).orEmpty()
                    if (name.isNotBlank()) {
                        val downloadCandidate = File(
                            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                            name
                        )
                        if (downloadCandidate.exists()) return "file://${downloadCandidate.absolutePath}"
                    }
                }
            }
        }
    } catch (_: Exception) {
    }
    return uri.toString()
}

private fun formatFileSize(bytes: Long, defaultLabel: String = "Archivo"): String = when {
    bytes <= 0L -> defaultLabel
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

// =============================================================================
// 8. Selector de Motores de Búsqueda
// =============================================================================

@Composable
private fun SearchEnginePickerContent(
    onSelect: (SearchEnginePreset) -> Unit
) {
    val engines = remember { searchEnginePresets() }
    var search by remember { mutableStateOf("") }
    val filtered = remember(engines, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) engines
        else engines.filter { it.isCustom || normalizedContains(it.name, q) || normalizedContains(it.domain, q) }
    }
    val cardColor = NfcTheme.colors.surfaceCard
    val outlineColor = NfcTheme.colors.outlineGhost

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_search_filter))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            groupedPickerItems(
                items = filtered,
                keyPrefix = "search",
                keySelector = { _, item -> item.id },
                cardColor = cardColor,
                outlineColor = outlineColor
            ) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(item) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF3F4F6),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = Color(0xFF1E1E1E),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (item.nameRes != 0) stringResource(item.nameRes) else item.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = NfcTheme.colors.textPrimary
                        )
                        Text(
                            text = if (item.subtitleRes != 0) stringResource(item.subtitleRes) else item.domain,
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.textMuted
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NfcTheme.colors.textMuted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

// =============================================================================
// 9. Selector de Redes Sociales (img 10-12 + Personalizado)
// =============================================================================

@Composable
private fun SocialNetworkPickerContent(
    onSelect: (SocialNetworkPreset) -> Unit
) {
    val all = remember { socialNetworkPresets() }
    var search by remember { mutableStateOf("") }
    val filtered = remember(all, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) all
        else all.filter { it.isCustom || normalizedContains(it.name, q) || normalizedContains(it.subtitle, q) }
    }
    val cardColor = NfcTheme.colors.surfaceCard
    val outlineColor = NfcTheme.colors.outlineGhost

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_social_filter))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            groupedPickerItems(
                items = filtered,
                keyPrefix = "social",
                keySelector = { _, net -> net.id },
                cardColor = cardColor,
                outlineColor = outlineColor
            ) { net ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(net) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF3F4F6),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = net.icon,
                                contentDescription = null,
                                tint = Color(0xFF1E1E1E),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (net.nameRes != 0) stringResource(net.nameRes) else net.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = NfcTheme.colors.textPrimary
                        )
                        Text(
                            text = if (net.subtitleRes != 0) stringResource(net.subtitleRes) else net.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.textMuted
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NfcTheme.colors.textMuted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

// =============================================================================
// 10. Selector de Plataformas de Video (img 13 + Personalizado)
// =============================================================================

@Composable
private fun VideoPlatformPickerContent(
    onSelect: (VideoPlatformPreset) -> Unit
) {
    val platforms = remember { videoPlatformPresets() }
    var search by remember { mutableStateOf("") }
    val filtered = remember(platforms, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) platforms
        else platforms.filter { it.isCustom || normalizedContains(it.name, q) || normalizedContains(it.subtitle, q) }
    }
    val cardColor = NfcTheme.colors.surfaceCard
    val outlineColor = NfcTheme.colors.outlineGhost

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_video_filter))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            groupedPickerItems(
                items = filtered,
                keyPrefix = "video",
                keySelector = { _, item -> item.id },
                cardColor = cardColor,
                outlineColor = outlineColor
            ) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(item) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF3F4F6),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = Color(0xFF1E1E1E),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (item.nameRes != 0) stringResource(item.nameRes) else item.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = NfcTheme.colors.textPrimary
                        )
                        Text(
                            text = if (item.subtitleRes != 0) stringResource(item.subtitleRes) else item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.textMuted
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NfcTheme.colors.textMuted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

// =============================================================================
// 11. Selector de Proveedores de Pago
// =============================================================================

@Composable
private fun PaymentProviderPickerContent(
    onSelect: (PaymentProviderPreset) -> Unit
) {
    val providers = remember { paymentProviderPresets() }
    var search by remember { mutableStateOf("") }
    val filtered = remember(providers, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) providers
        else providers.filter { it.isCustom || normalizedContains(it.name, q) || normalizedContains(it.subtitle, q) }
    }
    val cardColor = NfcTheme.colors.surfaceCard
    val outlineColor = NfcTheme.colors.outlineGhost

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_payment_filter))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            groupedPickerItems(
                items = filtered,
                keyPrefix = "payment",
                keySelector = { _, item -> item.id },
                cardColor = cardColor,
                outlineColor = outlineColor
            ) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(item) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF3F4F6),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = Color(0xFF1E1E1E),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (item.nameRes != 0) stringResource(item.nameRes) else item.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = NfcTheme.colors.textPrimary
                        )
                        Text(
                            text = if (item.subtitleRes != 0) stringResource(item.subtitleRes) else item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.textMuted
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NfcTheme.colors.textMuted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
