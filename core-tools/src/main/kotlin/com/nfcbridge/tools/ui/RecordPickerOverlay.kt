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
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import android.provider.Settings
import android.util.LruCache
import android.view.ContextThemeWrapper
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
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.mutableFloatStateOf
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
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.tan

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
    PAYMENT_PROVIDER,
    CURRENCY,
    FILAMENT_TAGS,
    FILAMENT_CERTIFICATIONS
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
        RecordPickerMode.CURRENCY -> stringResource(ToolsR.string.picker_title_currency)
        RecordPickerMode.FILAMENT_TAGS -> stringResource(ToolsR.string.picker_title_filament_tags)
        RecordPickerMode.FILAMENT_CERTIFICATIONS -> stringResource(ToolsR.string.picker_title_filament_certs)
    }

    val isLight = MaterialTheme.colorScheme.background.red > 0.5f
    val hostContext = LocalContext.current
    val hostConfig = LocalConfiguration.current
    val hostView = LocalView.current
    val parentComposition = rememberCompositionContext()
    val density = LocalDensity.current
    val activityContext = remember(hostView, hostContext) {
        generateSequence(hostView.context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
            ?: generateSequence(hostContext) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>()
                .firstOrNull()
            ?: hostView.context
    }
    val (hostStatusTopDp, hostNavBottomDp) = remember(activityContext) {
        val activity = activityContext as? Activity
        val decor = activity?.window?.decorView
        val insets = decor?.let { ViewCompat.getRootWindowInsets(it) }
        val topPx = maxOf(
            insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())?.top ?: 0,
            insets?.getInsets(WindowInsetsCompat.Type.statusBars())?.top ?: 0
        )
        val bottomPx = insets?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
        with(density) { topPx.toDp() to bottomPx.toDp() }
    }

    val overlayContent: @Composable () -> Unit = {
        val dialogStatusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val dialogVisibleNavBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val dialogImeBottomDp = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        val effectiveTopPadding = maxOf(hostStatusTopDp, dialogStatusTopDp)
        val visibleNavBottomDp = maxOf(hostNavBottomDp, dialogVisibleNavBottomDp)
        val baseBottomPadding = if (visibleNavBottomDp >= 36.dp) visibleNavBottomDp + 20.dp else 20.dp
        val effectiveBottomPadding = maxOf(baseBottomPadding, dialogImeBottomDp)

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
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = effectiveTopPadding + 16.dp,
                            bottom = effectiveBottomPadding
                        )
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
                            RecordPickerMode.CURRENCY -> CurrencyPickerContent(
                                onSelect = { preset ->
                                    if (preset.isCustom) {
                                        applyAndClose(mapOf("__currency_custom" to "true"))
                                    } else {
                                        applyAndClose(
                                            mapOf(
                                                "__currency_custom" to "false",
                                                "currency" to preset.code
                                            )
                                        )
                                    }
                                }
                            )
                            RecordPickerMode.FILAMENT_TAGS -> FilamentTagsPickerContent(
                                initialSelectedRaw = initialFields["tags"].orEmpty(),
                                onConfirm = { joined ->
                                    applyAndClose(mapOf("tags" to joined))
                                }
                            )
                            RecordPickerMode.FILAMENT_CERTIFICATIONS -> FilamentCertificationsPickerContent(
                                initialSelectedRaw = initialFields["certifications"].orEmpty(),
                                onConfirm = { joined ->
                                    applyAndClose(mapOf("certifications" to joined))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val currentContent by rememberUpdatedState(overlayContent)
    val currentAnimateClose by rememberUpdatedState { animateClose() }
    val currentIsLight by rememberUpdatedState(isLight)

    val dialogHolder = remember(hostView, activityContext) {
        val dialog = ComponentDialog(activityContext, R.style.NfcEdgeToEdgeDialogTheme)
        val win = dialog.window
        if (win != null) {
            win.setBackgroundDrawableResource(android.R.color.transparent)
            WindowCompat.setDecorFitsSystemWindows(win, false)
        }
        val composeView = ComposeView(activityContext).apply {
            setTag(androidx.compose.ui.R.id.compose_view_saveable_id_tag, "PickerDialog")
            clipChildren = false
            setParentCompositionContext(parentComposition)
        }
        dialog.setContentView(composeView)
        composeView.setViewTreeLifecycleOwner(hostView.findViewTreeLifecycleOwner())
        composeView.setViewTreeViewModelStoreOwner(hostView.findViewTreeViewModelStoreOwner())
        composeView.setViewTreeSavedStateRegistryOwner(hostView.findViewTreeSavedStateRegistryOwner())
        if (win != null) {
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            win.setSoftInputMode(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                }
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                win.isStatusBarContrastEnforced = false
                win.isNavigationBarContrastEnforced = false
            }
            @Suppress("DEPRECATION")
            win.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            win.navigationBarColor = android.graphics.Color.TRANSPARENT
            win.setDimAmount(0f)
        }
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        dialog.onBackPressedDispatcher.addCallback(dialog) {
            currentAnimateClose()
        }
        composeView.setContent {
            SideEffect {
                dialog.window?.let { dWin ->
                    WindowCompat.getInsetsController(dWin, composeView).apply {
                        isAppearanceLightStatusBars = currentIsLight
                        isAppearanceLightNavigationBars = currentIsLight
                    }
                }
            }
            CompositionLocalProvider(
                LocalContext provides hostContext,
                LocalConfiguration provides hostConfig
            ) {
                currentContent()
            }
        }
        dialog to composeView
    }

    DisposableEffect(dialogHolder) {
        val (dialog, composeView) = dialogHolder
        dialog.show()
        onDispose {
            dialog.dismiss()
            composeView.disposeComposition()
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
            border = NfcTheme.filledButtonBorder(),
            colors = NfcTheme.filledButtonColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(buttonLabel, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PickerCompactSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    showLeadingIcon: Boolean,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor = if (isFocused) NfcTheme.colors.accentContent else NfcTheme.colors.outlineGhost
    val borderWidth = if (isFocused) 2.dp else 1.dp

    Surface(
        shape = NfcTheme.inputShape,
        color = Color.Transparent,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier
            .height(56.dp)
            .clip(NfcTheme.inputShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showLeadingIcon) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = if (isFocused) NfcTheme.colors.accentContent else NfcTheme.colors.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = NfcTheme.colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    interactionSource = interactionSource,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = NfcTheme.colors.textPrimary),
                    cursorBrush = SolidColor(NfcTheme.colors.accentContent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PickerSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    PickerCompactSearchField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        showLeadingIcon = true,
        modifier = Modifier.fillMaxWidth()
    )
}

// =============================================================================
// 1. Selector interactivo de Ubicación (Mapa Nativo Compose Canvas + Caché RAM/Disco)
// =============================================================================

private data class MapTileEntry(
    val bitmap: ImageBitmap,
    val needsDarkInvert: Boolean,
    val sizeKb: Int
)

private data class MapTileCoord(
    val z: Int,
    val wx: Int,
    val ty: Int
)

@OptIn(ExperimentalCoroutinesApi::class)
private object NativeMapTileCache {
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private val memCache = object : LruCache<String, MapTileEntry>(64 * 1024) {
        override fun sizeOf(key: String, value: MapTileEntry): Int = value.sizeKb
    }
    private val diskInFlight = ConcurrentHashMap.newKeySet<String>()
    private val netInFlight = ConcurrentHashMap.newKeySet<String>()
    private val diskScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(4))
    private val netScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(8))

    @Volatile
    private var desiredNetKeys: Set<String> = emptySet()

    fun keyOf(z: Int, x: Int, y: Int, @Suppress("UNUSED_PARAMETER") isLight: Boolean): String =
        "g2_${z}_${x}_$y"

    fun getCached(z: Int, x: Int, y: Int, isLight: Boolean): MapTileEntry? =
        memCache.get(keyOf(z, x, y, isLight))

    fun setDesiredNetworkKeys(keys: Set<String>) {
        desiredNetKeys = keys
    }

    fun requestTile(
        context: Context,
        z: Int,
        x: Int,
        y: Int,
        isLight: Boolean,
        lang: String,
        allowNetwork: Boolean,
        onLoaded: () -> Unit
    ) {
        val key = keyOf(z, x, y, isLight)
        if (memCache.get(key) != null) return
        if (!diskInFlight.add(key)) return

        val appContext = context.applicationContext ?: context
        diskScope.launch {
            var loadedFromDisk = false
            val diskDir = File(appContext.cacheDir, "nfc_map_tiles").apply { mkdirs() }
            val diskFile = File(diskDir, "$key.png")
            val invertFile = File(diskDir, "$key.inv")
            try {
                if (diskFile.exists() && diskFile.length() > 128L) {
                    val bytes = diskFile.readBytes()
                    val bmp = decodeMapBitmap(bytes)
                    if (bmp != null) {
                        val sizeKb = (bmp.allocationByteCount / 1024).coerceAtLeast(1)
                        memCache.put(key, MapTileEntry(bmp.asImageBitmap(), invertFile.exists(), sizeKb))
                        loadedFromDisk = true
                        withContext(Dispatchers.Main) { onLoaded() }
                    }
                }
            } catch (_: Exception) {
            } finally {
                diskInFlight.remove(key)
            }

            if (!loadedFromDisk && allowNetwork && key in desiredNetKeys) {
                enqueueNetworkTile(diskFile, invertFile, key, z, x, y, isLight, lang, onLoaded)
            }
        }
    }

    private fun enqueueNetworkTile(
        diskFile: File,
        invertFile: File,
        key: String,
        z: Int,
        x: Int,
        y: Int,
        isLight: Boolean,
        lang: String,
        onLoaded: () -> Unit
    ) {
        if (memCache.get(key) != null || key !in desiredNetKeys || !netInFlight.add(key)) return
        netScope.launch {
            try {
                if (memCache.get(key) != null || key !in desiredNetKeys) return@launch
                val safeLang = lang.take(2).ifBlank { "en" }
                val n = 1 shl z
                val wx = ((x % n) + n) % n
                val mt = (wx + y) and 3
                val candidates: List<Pair<String, Boolean>> = listOf(
                    "https://mt$mt.google.com/vt/lyrs=m&hl=$safeLang&scale=2&x=$wx&y=$y&z=$z" to !isLight,
                    "https://tile.openstreetmap.org/$z/$wx/$y.png" to !isLight
                )

                for ((urlStr, needsInvert) in candidates) {
                    if (key !in desiredNetKeys) break
                    val bytes = downloadTileBytes(urlStr) ?: continue
                    val decoded = decodeMapBitmap(bytes) ?: continue
                    val sizeKb = (decoded.allocationByteCount / 1024).coerceAtLeast(1)
                    memCache.put(key, MapTileEntry(decoded.asImageBitmap(), needsInvert, sizeKb))
                    runCatching {
                        diskFile.writeBytes(bytes)
                        if (needsInvert) invertFile.writeText("1") else invertFile.delete()
                    }
                    withContext(Dispatchers.Main) { onLoaded() }
                    break
                }
            } finally {
                netInFlight.remove(key)
            }
        }
    }

    private fun decodeMapBitmap(bytes: ByteArray): Bitmap? {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun downloadTileBytes(urlStr: String): ByteArray? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "image/webp,image/png,image/*,*/*;q=0.8")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { it.readBytes() }?.takeIf { it.size > 128 }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}

private fun scheduleViewportTiles(
    context: Context,
    targetLat: Double,
    targetLon: Double,
    targetZoom: Double,
    viewportSize: IntSize,
    tileBasePx: Double,
    isLight: Boolean,
    lang: String,
    allowNetwork: Boolean,
    onLoaded: () -> Unit
) {
    val vw = viewportSize.width.toDouble()
    val vh = viewportSize.height.toDouble()
    if (vw <= 0.0 || vh <= 0.0) return

    val zInt = targetZoom.roundToInt().coerceIn(2, 19)
    val scale = 2.0.pow(targetZoom - zInt)
    val scaledTilePx = tileBasePx * scale
    val (cxWorld, cyWorld) = latLonToWorldPx(targetLat, targetLon, targetZoom, tileBasePx)
    val leftW = cxWorld - vw / 2.0
    val topW = cyWorld - vh / 2.0
    val rightW = leftW + vw
    val bottomW = topW + vh
    val maxT = 1 shl zInt

    val minX = floor(leftW / scaledTilePx).toInt()
    val maxX = floor(rightW / scaledTilePx).toInt()
    val minY = floor(topW / scaledTilePx).toInt().coerceAtLeast(0)
    val maxY = floor(bottomW / scaledTilePx).toInt().coerceAtMost(maxT - 1)

    val cTileX = cxWorld / scaledTilePx
    val cTileY = cyWorld / scaledTilePx

    val visibleTiles = ArrayList<Pair<MapTileCoord, Double>>((maxX - minX + 1) * (maxY - minY + 1))
    val diskParentCoords = LinkedHashSet<MapTileCoord>()

    for (tx in minX..maxX) {
        val wrappedTx = ((tx % maxT) + maxT) % maxT
        for (ty in minY..maxY) {
            val dx = (tx + 0.5) - cTileX
            val dy = (ty + 0.5) - cTileY
            visibleTiles.add(MapTileCoord(zInt, wrappedTx, ty) to (dx * dx + dy * dy))
            if (zInt > 2) {
                diskParentCoords.add(MapTileCoord(zInt - 1, wrappedTx shr 1, ty shr 1))
            }
        }
    }
    visibleTiles.sortBy { it.second }

    val netQueue = ArrayList<MapTileCoord>(visibleTiles.size + 1)
    visibleTiles.forEach { netQueue.add(it.first) }

    if (allowNetwork && zInt >= 4) {
        val uZ = zInt - 2
        val uMax = 1 shl uZ
        val ux = ((floor(cTileX / 4.0).toInt() % uMax) + uMax) % uMax
        val uy = floor(cTileY / 4.0).toInt().coerceIn(0, uMax - 1)
        netQueue.add(MapTileCoord(uZ, ux, uy))
    }

    if (allowNetwork) {
        val keys = HashSet<String>(netQueue.size)
        for (coord in netQueue) {
            keys.add(NativeMapTileCache.keyOf(coord.z, coord.wx, coord.ty, isLight))
        }
        NativeMapTileCache.setDesiredNetworkKeys(keys)
    }

    // Read immediate parent tiles from local disk first if evicted from RAM (zero network cost)
    for (pCoord in diskParentCoords) {
        NativeMapTileCache.requestTile(context, pCoord.z, pCoord.wx, pCoord.ty, isLight, lang, allowNetwork = false, onLoaded = onLoaded)
    }

    for (coord in netQueue) {
        NativeMapTileCache.requestTile(context, coord.z, coord.wx, coord.ty, isLight, lang, allowNetwork = allowNetwork, onLoaded = onLoaded)
    }
}

private val darkInvertColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.5051f, -1.2584f, -0.1267f, 0f, 246.4f,
            -0.3749f, -0.3784f, -0.1267f, 0f, 246.4f,
            -0.3749f, -1.2584f, 0.7533f, 0f, 246.4f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

private fun clampMercatorLat(lat: Double): Double = lat.coerceIn(-85.0511, 85.0511)

private fun wrapMercatorLon(lon: Double): Double {
    val x = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
    return if (x == -180.0) 180.0 else x
}

private fun latLonToWorldPx(lat: Double, lon: Double, zoom: Double, tilePx: Double): Pair<Double, Double> {
    val world = tilePx * 2.0.pow(zoom)
    val sinLat = sin(clampMercatorLat(lat) * PI / 180.0)
    val yNorm = 0.5 - ln((1.0 + sinLat) / (1.0 - sinLat)) / (4.0 * PI)
    val wx = ((wrapMercatorLon(lon) + 180.0) / 360.0) * world
    val wy = (yNorm * world).coerceIn(0.0, world)
    return wx to wy
}

private fun worldPxToLatLon(wx: Double, wy: Double, zoom: Double, tilePx: Double): Pair<Double, Double> {
    val world = tilePx * 2.0.pow(zoom)
    val lon = wrapMercatorLon((wx / world) * 360.0 - 180.0)
    val n = PI - 2.0 * PI * wy / world
    val lat = (180.0 / PI) * atan(sinh(n))
    return clampMercatorLat(lat) to lon
}

@SuppressLint("MissingPermission")
@Composable
private fun LocationPickerContent(
    initialLat: Double?,
    initialLon: Double?,
    onConfirm: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val hasInitialCoords = initialLat != null && initialLon != null
    val startLat = initialLat ?: -12.0464
    val startLon = initialLon ?: -77.0428

    var centerLat by remember { mutableDoubleStateOf(startLat) }
    var centerLon by remember { mutableDoubleStateOf(startLon) }
    var zoom by remember { mutableDoubleStateOf(15.0) }
    var pinLat by remember { mutableDoubleStateOf(startLat) }
    var pinLon by remember { mutableDoubleStateOf(startLon) }
    var gpsLat by remember { mutableStateOf<Double?>(null) }
    var gpsLon by remember { mutableStateOf<Double?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var hasAutoCentered by remember { mutableStateOf(hasInitialCoords) }
    var tileRevision by remember { mutableIntStateOf(0) }
    var mapSizePx by remember { mutableStateOf(IntSize.Zero) }
    var cameraAnimJob by remember { mutableStateOf<Job?>(null) }
    var isCameraAnimating by remember { mutableStateOf(false) }
    var isGesturing by remember { mutableStateOf(false) }
    var animTargetZoom by remember { mutableDoubleStateOf(15.0) }

    val isLight = MaterialTheme.colorScheme.background.red > 0.5f
    val accentColor = NfcTheme.colors.accentContent
    val langCode = Locale.getDefault().language
    val tileBasePx = with(density) { 256.dp.toPx().toDouble() }
    val tapSlopPx = with(density) { 10.dp.toPx() }
    val mapBgColor = if (isLight) Color(0xFFEEF1F6) else Color(0xFF12151C)
    val gridStrokeColor = if (isLight) Color(0x0D000000) else Color(0x0FFFFFFF)

    fun animateCameraTo(targetLat: Double, targetLon: Double, targetZoom: Double) {
        cameraAnimJob?.cancel()
        val cZoom = targetZoom.coerceIn(2.0, 19.0)
        animTargetZoom = cZoom
        if (mapSizePx.width > 0 && mapSizePx.height > 0) {
            scheduleViewportTiles(
                context = context,
                targetLat = targetLat,
                targetLon = targetLon,
                targetZoom = cZoom,
                viewportSize = mapSizePx,
                tileBasePx = tileBasePx,
                isLight = isLight,
                lang = langCode,
                allowNetwork = true
            ) { tileRevision++ }
        }
        cameraAnimJob = scope.launch {
            isCameraAnimating = true
            try {
                val sLat = centerLat
                val sLon = centerLon
                val sZoom = zoom
                val anim = Animatable(0f)
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                ) {
                    val p = value.toDouble()
                    centerLat = sLat + (targetLat - sLat) * p
                    centerLon = sLon + (targetLon - sLon) * p
                    zoom = sZoom + (cZoom - sZoom) * p
                }
            } finally {
                isCameraAnimating = false
            }
        }
    }

    LaunchedEffect(centerLat, centerLon, zoom, mapSizePx, isLight, isCameraAnimating, isGesturing) {
        if (mapSizePx.width <= 0 || mapSizePx.height <= 0) return@LaunchedEffect
        if (isCameraAnimating) {
            // Disk-only reads during intermediate camera flight frames; destination HTTP is already running
            scheduleViewportTiles(
                context = context,
                targetLat = centerLat,
                targetLon = centerLon,
                targetZoom = zoom,
                viewportSize = mapSizePx,
                tileBasePx = tileBasePx,
                isLight = isLight,
                lang = langCode,
                allowNetwork = false
            ) { tileRevision++ }
            return@LaunchedEffect
        }
        if (isGesturing) {
            scheduleViewportTiles(
                context = context,
                targetLat = centerLat,
                targetLon = centerLon,
                targetZoom = zoom,
                viewportSize = mapSizePx,
                tileBasePx = tileBasePx,
                isLight = isLight,
                lang = langCode,
                allowNetwork = false
            ) { tileRevision++ }
            delay(75)
        }
        scheduleViewportTiles(
            context = context,
            targetLat = centerLat,
            targetLon = centerLon,
            targetZoom = zoom,
            viewportSize = mapSizePx,
            tileBasePx = tileBasePx,
            isLight = isLight,
            lang = langCode,
            allowNetwork = true
        ) { tileRevision++ }
    }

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
                    centerLat = bestLast.latitude
                    centerLon = bestLast.longitude
                    hasAutoCentered = true
                }
            }

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    gpsLat = location.latitude
                    gpsLon = location.longitude
                    if (!hasAutoCentered) {
                        pinLat = location.latitude
                        pinLon = location.longitude
                        centerLat = location.latitude
                        centerLon = location.longitude
                        hasAutoCentered = true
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

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = NfcTheme.colors.surfaceCard,
            contentColor = NfcTheme.colors.textPrimary,
            border = BorderStroke(1.dp, NfcTheme.colors.accentOutline.copy(alpha = 0.75f)),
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
                        tint = NfcTheme.colors.accentContent,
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
            PickerCompactSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = stringResource(ToolsR.string.picker_loc_search_hint),
                showLeadingIcon = false,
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
                                            animateCameraTo(hit.latitude, hit.longitude, 16.0)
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
                            color = NfcTheme.colors.accentContent
                        )
                    } else {
                        Icon(Icons.Default.Search, contentDescription = stringResource(ToolsR.string.tools_action_search), tint = NfcTheme.colors.accentContent)
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = mapBgColor,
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
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { mapSizePx = it }
                        .background(mapBgColor)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                isGesturing = true
                                try {
                                    cameraAnimJob?.cancel()
                                    isCameraAnimating = false
                                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                                    val downPos = firstDown.position
                                    var totalDragDist = 0f
                                    var multiTouchUsed = false
                                    do {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.count { it.pressed }
                                        if (pressed >= 2) {
                                            multiTouchUsed = true
                                        }
                                        if (pressed >= 1) {
                                            val zoomFactor = event.calculateZoom()
                                            val pan = event.calculatePan()
                                            val centroid = event.calculateCentroid()
                                            if (zoomFactor != 1f && zoomFactor > 0f) {
                                                val oldZ = zoom
                                                val newZ = (oldZ + log2(zoomFactor.toDouble())).coerceIn(2.0, 19.0)
                                                if (centroid.isSpecified) {
                                                    val vw = size.width.toDouble()
                                                    val vh = size.height.toDouble()
                                                    val (cWx, cWy) = latLonToWorldPx(centerLat, centerLon, oldZ, tileBasePx)
                                                    val anchorWx = cWx + (centroid.x - vw / 2.0)
                                                    val anchorWy = cWy + (centroid.y - vh / 2.0)
                                                    val (aLat, aLon) = worldPxToLatLon(anchorWx, anchorWy, oldZ, tileBasePx)
                                                    val (newAnchorWx, newAnchorWy) = latLonToWorldPx(aLat, aLon, newZ, tileBasePx)
                                                    val newCWx = newAnchorWx - (centroid.x - vw / 2.0)
                                                    val newCWy = newAnchorWy - (centroid.y - vh / 2.0)
                                                    val (nLat, nLon) = worldPxToLatLon(newCWx, newCWy, newZ, tileBasePx)
                                                    centerLat = nLat
                                                    centerLon = nLon
                                                }
                                                zoom = newZ
                                            }
                                            if (pan != Offset.Zero) {
                                                totalDragDist += hypot(pan.x, pan.y)
                                                val (cWx, cWy) = latLonToWorldPx(centerLat, centerLon, zoom, tileBasePx)
                                                val (nLat, nLon) = worldPxToLatLon(cWx - pan.x, cWy - pan.y, zoom, tileBasePx)
                                                centerLat = nLat
                                                centerLon = nLon
                                            }
                                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                                        }
                                    } while (event.changes.any { it.pressed })

                                    val upChange = currentEvent.changes.firstOrNull() ?: firstDown
                                    val delta = hypot(upChange.position.x - downPos.x, upChange.position.y - downPos.y)
                                    if (!multiTouchUsed && totalDragDist <= tapSlopPx && delta <= tapSlopPx) {
                                        val vw = size.width.toDouble()
                                        val vh = size.height.toDouble()
                                        val (cWx, cWy) = latLonToWorldPx(centerLat, centerLon, zoom, tileBasePx)
                                        val tapWx = cWx + (upChange.position.x - vw / 2.0)
                                        val tapWy = cWy + (upChange.position.y - vh / 2.0)
                                        val (tLat, tLon) = worldPxToLatLon(tapWx, tapWy, zoom, tileBasePx)
                                        pinLat = tLat
                                        pinLon = tLon
                                    }
                                } finally {
                                    isGesturing = false
                                }
                            }
                        }
                ) {
                    @Suppress("UNUSED_VARIABLE")
                    val rev = tileRevision
                    val vw = size.width.toDouble()
                    val vh = size.height.toDouble()
                    if (vw <= 0.0 || vh <= 0.0) return@Canvas

                    clipRect {
                        // Subtle metric grid (visible immediately on frame 0)
                        val gridStep = with(density) { 32.dp.toPx() }
                        var gx = 0f
                        while (gx <= size.width) {
                            drawLine(gridStrokeColor, Offset(gx, 0f), Offset(gx, size.height), 1f)
                            gx += gridStep
                        }
                        var gy = 0f
                        while (gy <= size.height) {
                            drawLine(gridStrokeColor, Offset(0f, gy), Offset(size.width, gy), 1f)
                            gy += gridStep
                        }

                        val zInt = zoom.roundToInt().coerceIn(2, 19)
                        val scale = 2.0.pow(zoom - zInt)
                        val scaledTilePx = tileBasePx * scale
                        val (cxWorld, cyWorld) = latLonToWorldPx(centerLat, centerLon, zoom, tileBasePx)
                        val leftW = cxWorld - vw / 2.0
                        val topW = cyWorld - vh / 2.0
                        val rightW = leftW + vw
                        val bottomW = topW + vh
                        val maxT = 1 shl zInt
                        val minX = floor(leftW / scaledTilePx).toInt()
                        val maxX = floor(rightW / scaledTilePx).toInt()
                        val minY = floor(topW / scaledTilePx).toInt().coerceAtLeast(0)
                        val maxY = floor(bottomW / scaledTilePx).toInt().coerceAtMost(maxT - 1)

                        for (tx in minX..maxX) {
                            val wrappedTx = ((tx % maxT) + maxT) % maxT
                            for (ty in minY..maxY) {
                                val dstX = (tx * scaledTilePx - leftW).roundToInt()
                                val dstY = (ty * scaledTilePx - topW).roundToInt()
                                val dstX2 = ((tx + 1) * scaledTilePx - leftW).roundToInt()
                                val dstY2 = ((ty + 1) * scaledTilePx - topW).roundToInt()
                                val dstW = (dstX2 - dstX).coerceAtLeast(1)
                                val dstH = (dstY2 - dstY).coerceAtLeast(1)

                                val entry = NativeMapTileCache.getCached(zInt, wrappedTx, ty, isLight)
                                if (entry != null) {
                                    drawImage(
                                        image = entry.bitmap,
                                        dstOffset = IntOffset(dstX, dstY),
                                        dstSize = IntSize(dstW, dstH),
                                        colorFilter = if (!isLight) darkInvertColorFilter else null,
                                        filterQuality = FilterQuality.Medium
                                    )
                                } else {
                                    var drewFallback = false
                                    // Draw nearest cached ancestor tile (up to z = 2) so fast zoom-in never blanks out
                                    for (dz in 1..(zInt - 2)) {
                                        val pz = zInt - dz
                                        val px = wrappedTx shr dz
                                        val py = ty shr dz
                                        val parent = NativeMapTileCache.getCached(pz, px, py, isLight)
                                        if (parent != null) {
                                            val factor = 1 shl dz
                                            val bmpW = parent.bitmap.width
                                            val bmpH = parent.bitmap.height
                                            val subW = (bmpW / factor).coerceAtLeast(1)
                                            val subH = (bmpH / factor).coerceAtLeast(1)
                                            val fracX = (wrappedTx and (factor - 1)).toDouble() / factor.toDouble()
                                            val fracY = (ty and (factor - 1)).toDouble() / factor.toDouble()
                                            val subX = (fracX * bmpW).toInt().coerceIn(0, (bmpW - subW).coerceAtLeast(0))
                                            val subY = (fracY * bmpH).toInt().coerceIn(0, (bmpH - subH).coerceAtLeast(0))
                                            drawImage(
                                                image = parent.bitmap,
                                                srcOffset = IntOffset(subX, subY),
                                                srcSize = IntSize(subW, subH),
                                                dstOffset = IntOffset(dstX, dstY),
                                                dstSize = IntSize(dstW, dstH),
                                                colorFilter = if (!isLight) darkInvertColorFilter else null,
                                                filterQuality = FilterQuality.Low
                                            )
                                            drewFallback = true
                                            break
                                        }
                                    }
                                    // Or draw cached child quadrants (zInt + 1) when zooming out quickly
                                    if (!drewFallback && zInt < 19) {
                                        val cz = zInt + 1
                                        val cMax = 1 shl cz
                                        val baseCx = wrappedTx * 2
                                        val baseCy = ty * 2
                                        val halfW = (dstW / 2).coerceAtLeast(1)
                                        val halfH = (dstH / 2).coerceAtLeast(1)
                                        for (qx in 0..1) {
                                            val cx = ((baseCx + qx) % cMax + cMax) % cMax
                                            val qDstX = if (qx == 0) dstX else dstX + halfW
                                            val qDstW = if (qx == 0) halfW else (dstW - halfW).coerceAtLeast(1)
                                            for (qy in 0..1) {
                                                val cy = baseCy + qy
                                                if (cy !in 0 until cMax) continue
                                                val child = NativeMapTileCache.getCached(cz, cx, cy, isLight) ?: continue
                                                val qDstY = if (qy == 0) dstY else dstY + halfH
                                                val qDstH = if (qy == 0) halfH else (dstH - halfH).coerceAtLeast(1)
                                                drawImage(
                                                    image = child.bitmap,
                                                    dstOffset = IntOffset(qDstX, qDstY),
                                                    dstSize = IntSize(qDstW, qDstH),
                                                    colorFilter = if (!isLight) darkInvertColorFilter else null,
                                                    filterQuality = FilterQuality.Low
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // GPS Dot
                        val glat = gpsLat
                        val glon = gpsLon
                        if (glat != null && glon != null) {
                            val (gWx, gWy) = latLonToWorldPx(glat, glon, zoom, tileBasePx)
                            val gxPx = (vw / 2.0 + (gWx - cxWorld)).toFloat()
                            val gyPx = (vh / 2.0 + (gWy - cyWorld)).toFloat()
                            val gCenter = Offset(gxPx, gyPx)
                            drawCircle(accentColor.copy(alpha = 0.24f), radius = with(density) { 14.dp.toPx() }, center = gCenter)
                            drawCircle(Color.White, radius = with(density) { 7.dp.toPx() }, center = gCenter)
                            drawCircle(accentColor, radius = with(density) { 5.dp.toPx() }, center = gCenter)
                        }

                        // Selected Red Target Pin
                        val (pWx, pWy) = latLonToWorldPx(pinLat, pinLon, zoom, tileBasePx)
                        val pxScreen = (vw / 2.0 + (pWx - cxWorld)).toFloat()
                        val pyScreen = (vh / 2.0 + (pWy - cyWorld)).toFloat()
                        val pinCenter = Offset(pxScreen, pyScreen)
                        drawCircle(Color(0x40EF4444), radius = with(density) { 16.dp.toPx() }, center = pinCenter)
                        drawCircle(Color(0x38000000), radius = with(density) { 9.5.dp.toPx() }, center = pinCenter + Offset(0f, with(density) { 1.5.dp.toPx() }))
                        drawCircle(Color.White, radius = with(density) { 9.dp.toPx() }, center = pinCenter)
                        drawCircle(Color(0xFFEF4444), radius = with(density) { 6.5.dp.toPx() }, center = pinCenter)
                    }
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
                    val isAtMyLocation = remember(gpsLat, gpsLon, pinLat, pinLon, centerLat, centerLon) {
                        val glat = gpsLat
                        val glon = gpsLon
                        if (glat == null || glon == null) {
                            false
                        } else {
                            val pinDist = FloatArray(1)
                            val camDist = FloatArray(1)
                            Location.distanceBetween(glat, glon, pinLat, pinLon, pinDist)
                            Location.distanceBetween(glat, glon, centerLat, centerLon, camDist)
                            pinDist[0] <= 25f && camDist[0] <= 25f
                        }
                    }
                    val myLocIconTint by animateColorAsState(
                        targetValue = if (isAtMyLocation) NfcTheme.colors.textPrimary else NfcTheme.colors.accentContent,
                        animationSpec = tween(durationMillis = 180),
                        label = "MyLocationIconTint"
                    )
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
                                        animateCameraTo(glat, glon, 16.0)
                                    }
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = stringResource(ToolsR.string.picker_loc_my_loc),
                                tint = myLocIconTint
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NfcTheme.colors.surfaceCard,
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost)
                    ) {
                        Column {
                            IconButton(
                                onClick = {
                                    val baseZ = if (isCameraAnimating) animTargetZoom else zoom
                                    animateCameraTo(centerLat, centerLon, baseZ + 1.0)
                                },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = stringResource(ToolsR.string.picker_loc_zoom_in), tint = NfcTheme.colors.textPrimary)
                            }
                            HorizontalDivider(color = NfcTheme.colors.outlineGhost, modifier = Modifier.width(42.dp))
                            IconButton(
                                onClick = {
                                    val baseZ = if (isCameraAnimating) animTargetZoom else zoom
                                    animateCameraTo(centerLat, centerLon, baseZ - 1.0)
                                },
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
                            color = NfcTheme.colors.accentContent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(ToolsR.string.picker_wifi_refresh),
                            tint = NfcTheme.colors.accentContent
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
                            color = NfcTheme.colors.accentContent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(ToolsR.string.tools_action_search),
                            tint = NfcTheme.colors.accentContent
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
                CircularProgressIndicator(color = NfcTheme.colors.accentContent)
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
                            Icon(Icons.Default.Apps, contentDescription = null, tint = NfcTheme.colors.accentContent, modifier = Modifier.size(30.dp))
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
                CircularProgressIndicator(color = NfcTheme.colors.accentContent)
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
                            Icon(Icons.Default.Phone, contentDescription = null, tint = NfcTheme.colors.accentContent, modifier = Modifier.size(18.dp))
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
                CircularProgressIndicator(color = NfcTheme.colors.accentContent)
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
                            Icon(Icons.Default.Person, contentDescription = null, tint = NfcTheme.colors.accentContent, modifier = Modifier.size(18.dp))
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
    val detail: String,
    val modifiedSec: Long = 0L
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
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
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
    fun checkMediaPerms(): Boolean = requiredPerms.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
    fun checkAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    var hasPerm by remember { mutableStateOf(checkMediaPerms()) }
    var hasAllFiles by remember { mutableStateOf(checkAllFilesAccess()) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPerm = checkMediaPerms()
        hasAllFiles = checkAllFilesAccess()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPerm = checkMediaPerms()
                hasAllFiles = checkAllFilesAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
        if (!hasPerm && !hasAllFiles) permLauncher.launch(requiredPerms)
    }

    LaunchedEffect(hasPerm, hasAllFiles, selectedTab) {
        files = withContext(Dispatchers.IO) {
            val out = LinkedHashMap<String, LocalFileEntry>()
            val defaultName = context.getString(ToolsR.string.picker_file_default_name)

            fun addCandidate(key: String, entry: LocalFileEntry) {
                val existing = out[key]
                if (existing == null || entry.modifiedSec > existing.modifiedSec) {
                    out[key] = entry
                }
            }

            fun collectDirectoryFiles(dir: File?, maxDepth: Int, cap: Int) {
                if (dir == null || !dir.exists() || !dir.isDirectory) return
                val queue = ArrayDeque<Pair<File, Int>>()
                queue.add(dir to 0)
                var added = 0
                while (queue.isNotEmpty() && added < cap) {
                    val (current, depth) = queue.removeFirst()
                    val children = try {
                        current.listFiles()
                    } catch (_: Exception) {
                        null
                    } ?: continue
                    for (child in children) {
                        val name = child.name
                        if (name.isBlank() || name.startsWith(".") || name.startsWith(".trashed", ignoreCase = true)) continue
                        if (child.isDirectory) {
                            if (depth < maxDepth && !name.equals("Android", ignoreCase = true)) {
                                queue.add(child to depth + 1)
                            }
                        } else if (child.isFile && child.length() > 0L) {
                            val path = "file://${child.absolutePath}"
                            addCandidate(
                                path,
                                LocalFileEntry(
                                    name = name,
                                    pathOrUri = path,
                                    detail = formatFileSize(child.length(), defaultName),
                                    modifiedSec = child.lastModified() / 1000L
                                )
                            )
                            added++
                            if (added >= cap) break
                        }
                    }
                }
            }

            if (selectedTab == FileFilterTab.DOWNLOADS) {
                // 1a. MediaStore Downloads (Android Q+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try {
                        context.contentResolver.query(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                            arrayOf(
                                MediaStore.Downloads._ID,
                                MediaStore.Downloads.DISPLAY_NAME,
                                MediaStore.Downloads.SIZE,
                                MediaStore.Downloads.DATA,
                                MediaStore.Downloads.DATE_MODIFIED
                            ),
                            "${MediaStore.Downloads.SIZE} > 0",
                            null,
                            "${MediaStore.Downloads.DATE_MODIFIED} DESC"
                        )?.use { c ->
                            val idIdx = c.getColumnIndex(MediaStore.Downloads._ID)
                            val nameIdx = c.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                            val sizeIdx = c.getColumnIndex(MediaStore.Downloads.SIZE)
                            val dataIdx = c.getColumnIndex(MediaStore.Downloads.DATA)
                            val dateIdx = c.getColumnIndex(MediaStore.Downloads.DATE_MODIFIED)
                            var count = 0
                            while (c.moveToNext() && count < 120) {
                                val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                                val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else defaultName
                                if (name.isBlank() || name.startsWith(".") || name.startsWith(".trashed", ignoreCase = true)) continue
                                val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                                val mod = if (dateIdx >= 0) c.getLong(dateIdx) else 0L
                                val rawPath = if (dataIdx >= 0) c.getString(dataIdx) else null
                                if (rawPath != null && (rawPath.contains("/.trashed", ignoreCase = true) || rawPath.contains("/."))) continue
                                val uriStr = if (!rawPath.isNullOrBlank()) "file://$rawPath"
                                else ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id).toString()
                                addCandidate(uriStr, LocalFileEntry(name, uriStr, formatFileSize(size, defaultName), mod))
                                count++
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
                // 1b. Escaneo directo de Descargas (incluye PDF/JSON/etc. con MANAGE_EXTERNAL_STORAGE o Android <= 10)
                collectDirectoryFiles(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    maxDepth = 1,
                    cap = 150
                )
            } else {
                // 2a. MediaStore Files global ordenado por fecha de modificación
                if (hasPerm || hasAllFiles) {
                    try {
                        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            "${MediaStore.Files.FileColumns.SIZE} > 0 AND ${MediaStore.MediaColumns.IS_PENDING} = 0 AND ${MediaStore.MediaColumns.IS_TRASHED} = 0"
                        } else {
                            "${MediaStore.Files.FileColumns.SIZE} > 0"
                        }
                        context.contentResolver.query(
                            MediaStore.Files.getContentUri("external"),
                            arrayOf(
                                MediaStore.Files.FileColumns._ID,
                                MediaStore.Files.FileColumns.DISPLAY_NAME,
                                MediaStore.Files.FileColumns.SIZE,
                                MediaStore.Files.FileColumns.DATA,
                                MediaStore.Files.FileColumns.DATE_MODIFIED
                            ),
                            selection,
                            null,
                            "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                        )?.use { c ->
                            val idIdx = c.getColumnIndex(MediaStore.Files.FileColumns._ID)
                            val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                            val sizeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                            val dataIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                            val dateIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                            var count = 0
                            while (c.moveToNext() && count < 150) {
                                val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                                val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else continue
                                if (name.isBlank() || name.startsWith(".") || name.startsWith(".trashed", ignoreCase = true)) continue
                                val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                                if (size <= 0L) continue
                                val mod = if (dateIdx >= 0) c.getLong(dateIdx) else 0L
                                val rawPath = if (dataIdx >= 0) c.getString(dataIdx) else null
                                if (rawPath != null && (rawPath.contains("/.trashed", ignoreCase = true) || rawPath.contains("/.") || rawPath.contains("/Android/", ignoreCase = true))) continue
                                val uriStr = if (!rawPath.isNullOrBlank()) "file://$rawPath"
                                else ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), id).toString()
                                addCandidate(uriStr, LocalFileEntry(name, uriStr, formatFileSize(size, defaultName), mod))
                                count++
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
                // 2b. Carpetas públicas (PDF/JSON/documentos recientes cuando hay acceso completo o Android <= 10)
                listOf(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
                ).forEach { dir ->
                    collectDirectoryFiles(dir, maxDepth = 1, cap = 60)
                }
            }

            out.values.sortedByDescending { it.modifiedSec }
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
            border = BorderStroke(1.dp, NfcTheme.colors.accentOutline.copy(alpha = 0.75f)),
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
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = NfcTheme.colors.accentContent)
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FileFilterTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                FilterChip(
                    selected = selected,
                    onClick = { selectedTab = tab },
                    label = { Text(stringResource(tab.labelRes)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NfcTheme.colors.accentSoft,
                        selectedLabelColor = NfcTheme.colors.accentContent
                    )
                )
            }
            if (!hasPerm && !hasAllFiles) {
                OutlinedButton(
                    onClick = { permLauncher.launch(requiredPerms) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(ToolsR.string.picker_file_allow), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !hasAllFiles) {
                OutlinedButton(
                    onClick = {
                        val pkgIntent = Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        try {
                            context.startActivity(pkgIntent)
                        } catch (_: Exception) {
                            try {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                            } catch (_: Exception) {
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(ToolsR.string.picker_file_all_files_btn),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                            tint = NfcTheme.colors.accentContent,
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

// =============================================================================
// 11B. Selector de Moneda (Banderas 1:1 SVG + Búsqueda + Personalizado)
// =============================================================================

private data class ResolvedCurrencyItem(
    val preset: CurrencyPreset,
    val title: String,
    val subtitle: String,
    val searchKeywords: String
)

private fun resolveCurrencyItem(
    preset: CurrencyPreset,
    locale: Locale,
    customTitle: String,
    customSubtitle: String
): ResolvedCurrencyItem {
    if (preset.isCustom) {
        return ResolvedCurrencyItem(
            preset = preset,
            title = customTitle,
            subtitle = customSubtitle,
            searchKeywords = "$customTitle $customSubtitle custom personalizado"
        )
    }
    val curr = runCatching { Currency.getInstance(preset.code) }.getOrNull()
    val displayName = curr?.getDisplayName(locale)?.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(locale) else it.toString()
    } ?: preset.code
    val displayNameEn = curr?.getDisplayName(Locale.ENGLISH).orEmpty()
    val symbol = curr?.getSymbol(locale).orEmpty().takeIf { it.isNotBlank() && it != preset.code }
    val countryName = if (preset.countryIso == "EU") {
        if (locale.language.startsWith("es")) "Unión Europea" else "European Union"
    } else {
        Locale("", preset.countryIso).getDisplayCountry(locale)
    }
    val countryNameEn = if (preset.countryIso == "EU") {
        "European Union"
    } else {
        Locale("", preset.countryIso).getDisplayCountry(Locale.ENGLISH)
    }
    val titleText = if (symbol != null) "${preset.code} · $displayName ($symbol)" else "${preset.code} · $displayName"
    val keywords = "${preset.code} $displayName $displayNameEn $countryName $countryNameEn ${symbol.orEmpty()}"
    return ResolvedCurrencyItem(
        preset = preset,
        title = titleText,
        subtitle = countryName,
        searchKeywords = keywords
    )
}

@Composable
private fun CurrencyPickerContent(
    onSelect: (CurrencyPreset) -> Unit
) {
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        @Suppress("DEPRECATION")
        configuration.locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
    }
    val customTitle = stringResource(ToolsR.string.preset_custom_name)
    val customSubtitle = stringResource(ToolsR.string.preset_custom_currency_sub)
    val allItems = remember(locale, customTitle, customSubtitle) {
        val (customs, standard) = currencyPresets()
            .map { preset -> resolveCurrencyItem(preset, locale, customTitle, customSubtitle) }
            .partition { it.preset.isCustom }
        customs + standard.sortedBy { it.preset.code }
    }
    var search by remember { mutableStateOf("") }
    val filtered = remember(allItems, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) allItems
        else allItems.filter { it.preset.isCustom || normalizedContains(it.searchKeywords, q) }
    }
    val cardColor = NfcTheme.colors.surfaceCard
    val outlineColor = NfcTheme.colors.outlineGhost

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_currency_filter))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            groupedPickerItems(
                items = filtered,
                keyPrefix = "currency",
                keySelector = { _, item -> item.preset.code },
                cardColor = cardColor,
                outlineColor = outlineColor
            ) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(item.preset) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (item.preset.isCustom || item.preset.flagRes == 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF3F4F6),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = Color(0xFF1E1E1E),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(0.5.dp, outlineColor, RoundedCornerShape(10.dp))
                        ) {
                            Image(
                                painter = painterResource(id = item.preset.flagRes),
                                contentDescription = item.subtitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = NfcTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = NfcTheme.colors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

// =============================================================================
// 12. Selector de Etiquetas de Filamento 3D (Acordeón + Switches + Búsqueda)
// =============================================================================

private fun parseCommaSeparatedSelection(raw: String): Set<String> =
    raw.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.equals("Ninguno", ignoreCase = true) }
        .toCollection(LinkedHashSet())

@Composable
private fun FilamentTagsPickerContent(
    initialSelectedRaw: String,
    onConfirm: (String) -> Unit
) {
    val selectedLabels = remember(initialSelectedRaw) {
        mutableStateMapOf<String, Boolean>().apply {
            parseCommaSeparatedSelection(initialSelectedRaw).forEach { label ->
                put(label, true)
            }
        }
    }
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var collapsedCategories by remember {
        mutableStateOf(
            AccordionCategoryPrefs.loadCollapsedIds(context, AccordionCategoryPrefs.KEY_FILAMENT_TAGS)
        )
    }

    val normalizedQuery = normalizeForSearch(search.trim())
    val filteredCategories = openPrintTagTagCategories.mapNotNull { cat ->
        val catTitle = stringResource(cat.titleRes)
        val catMatches = normalizedQuery.isNotEmpty() && normalizedContains(catTitle, normalizedQuery)
        val visibleTags = if (normalizedQuery.isEmpty() || catMatches) {
            cat.tags
        } else {
            cat.tags.filter { normalizedContains(it.label, normalizedQuery) }
        }
        if (visibleTags.isEmpty()) null else cat to visibleTags
    }

    val selectedCount = selectedLabels.count { it.value }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_tags_filter))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 4.dp)
        ) {
            filteredCategories.forEach { (cat, tags) ->
                item(key = "tag_cat_${cat.id}") {
                    val isSearching = normalizedQuery.isNotEmpty()
                    val isExpanded = if (isSearching) true else !collapsedCategories.contains(cat.id)
                    val selectedInCat = cat.tags.count { selectedLabels[it.label] == true }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NfcTheme.colors.surfaceCard,
                        border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (!isSearching) {
                                            collapsedCategories = AccordionCategoryPrefs.toggleCollapsed(
                                                context = context,
                                                key = AccordionCategoryPrefs.KEY_FILAMENT_TAGS,
                                                categoryId = cat.id,
                                                currentCollapsed = collapsedCategories
                                            )
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(cat.titleRes),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NfcTheme.colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (selectedInCat > 0) {
                                        Surface(
                                            shape = CircleShape,
                                            color = NfcTheme.colors.accentSoft
                                        ) {
                                            Text(
                                                text = "$selectedInCat",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = NfcTheme.colors.accentContent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = NfcTheme.colors.textMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            AnimatedVisibility(
                                visible = isExpanded,
                                enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                                exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    tags.forEach { tag ->
                                        HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                                        val checked = selectedLabels[tag.label] == true
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedLabels[tag.label] = !checked }
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = tag.label,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = NfcTheme.colors.textPrimary,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 12.dp)
                                            )
                                            Switch(
                                                checked = checked,
                                                onCheckedChange = { selectedLabels[tag.label] = it },
                                                colors = NfcTheme.switchColors()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FilamentSwitchPickerFooter(
            selectedCount = selectedCount,
            onClear = { selectedLabels.clear() },
            onApply = {
                val ordered = openPrintTagTagCategories
                    .flatMap { it.tags }
                    .map { it.label }
                    .filter { selectedLabels[it] == true }
                onConfirm(ordered.joinToString(", "))
            }
        )
    }
}

// =============================================================================
// 13. Selector de Certificaciones de Filamento 3D (Solo Switches)
// =============================================================================

@Composable
private fun FilamentCertificationsPickerContent(
    initialSelectedRaw: String,
    onConfirm: (String) -> Unit
) {
    val selectedLabels = remember(initialSelectedRaw) {
        mutableStateMapOf<String, Boolean>().apply {
            parseCommaSeparatedSelection(initialSelectedRaw).forEach { label ->
                put(label, true)
            }
        }
    }
    val selectedCount = selectedLabels.count { it.value }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 4.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NfcTheme.colors.surfaceCard,
                    border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        openPrintTagCertifications.forEachIndexed { idx, cert ->
                            val checked = selectedLabels[cert.label] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedLabels[cert.label] = !checked }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = cert.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = NfcTheme.colors.textPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp)
                                )
                                Switch(
                                    checked = checked,
                                    onCheckedChange = { selectedLabels[cert.label] = it },
                                    colors = NfcTheme.switchColors()
                                )
                            }
                            if (idx < openPrintTagCertifications.lastIndex) {
                                HorizontalDivider(color = NfcTheme.colors.outlineGhost)
                            }
                        }
                    }
                }
            }
        }

        FilamentSwitchPickerFooter(
            selectedCount = selectedCount,
            onClear = { selectedLabels.clear() },
            onApply = {
                val ordered = openPrintTagCertifications
                    .map { it.label }
                    .filter { selectedLabels[it] == true }
                onConfirm(ordered.joinToString(", "))
            }
        )
    }
}

@Composable
private fun FilamentSwitchPickerFooter(
    selectedCount: Int,
    onClear: () -> Unit,
    onApply: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onClear,
            enabled = selectedCount > 0,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(stringResource(ToolsR.string.tools_action_clear))
        }
        Button(
            onClick = onApply,
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            border = NfcTheme.filledButtonBorder(),
            colors = NfcTheme.filledButtonColors()
        ) {
            val applyText = if (selectedCount > 0) {
                "${stringResource(ToolsR.string.tools_action_apply)} ($selectedCount)"
            } else {
                stringResource(ToolsR.string.tools_action_apply)
            }
            Text(applyText, fontWeight = FontWeight.SemiBold)
        }
    }
}
