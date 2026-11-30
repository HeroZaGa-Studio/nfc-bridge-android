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
import com.nfcbridge.tools.ui.picker.*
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


internal fun <T> LazyListScope.groupedPickerItems(
    items: List<T>,
    keyPrefix: String,
    keySelector: (Int, T) -> Any,
    cardColor: Color,
    outlineColor: Color,
    rowContent: @Composable (T) -> Unit
) = groupedCardItems(
    items = items,
    keyPrefix = keyPrefix,
    keySelector = keySelector,
    cardColor = cardColor,
    outlineColor = outlineColor,
    rowContent = rowContent
)

@Composable
internal fun PickerSearchRowWithRefresh(
    search: String,
    onSearchChange: (String) -> Unit,
    placeholder: String,
    isRefreshing: Boolean,
    refreshContentDescription: String,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.weight(1f)) {
            PickerSearchBar(search, onSearchChange, placeholder)
        }
        Surface(
            shape = NfcTheme.inputShape,
            color = NfcTheme.colors.surfaceCard,
            border = BorderStroke(1.dp, NfcTheme.colors.outlineGhost),
            modifier = Modifier
                .size(56.dp)
                .clip(NfcTheme.inputShape)
                .clickable(enabled = !isRefreshing, onClick = onRefresh)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = NfcTheme.colors.accentContent
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_symbols_refresh),
                        contentDescription = refreshContentDescription,
                        tint = NfcTheme.colors.accentContent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun <T> PresetPickerContent(
    items: List<T>,
    keyPrefix: String,
    keySelector: (T) -> Any,
    searchPlaceholder: String,
    iconSelector: (T) -> ImageVector,
    titleSelector: @Composable (T) -> String,
    subtitleSelector: @Composable (T) -> String,
    matchesQuery: (T, String) -> Boolean,
    onSelect: (T) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(items, search) {
        val q = normalizeForSearch(search.trim())
        if (q.isEmpty()) items else items.filter { matchesQuery(it, q) }
    }
    val cardColor = NfcTheme.colors.surfaceCard
    val outlineColor = NfcTheme.colors.outlineGhost

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PickerSearchBar(search, { search = it }, searchPlaceholder)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            groupedPickerItems(
                items = filtered,
                keyPrefix = keyPrefix,
                keySelector = { _, item -> keySelector(item) },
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
                                imageVector = iconSelector(item),
                                contentDescription = null,
                                tint = Color(0xFF1E1E1E),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titleSelector(item),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = NfcTheme.colors.textPrimary
                        )
                        Text(
                            text = subtitleSelector(item),
                            style = MaterialTheme.typography.bodySmall,
                            color = NfcTheme.colors.textMuted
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
                                },
                                onSelectByLink = {
                                    applyAndClose(mapOf("__app_by_link" to "true"))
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
        val dialog = ComponentDialog(activityContext, ToolsR.style.NfcEdgeToEdgeDialogTheme)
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
internal fun PickerPermissionCard(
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
internal fun PickerCompactSearchField(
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
internal fun PickerSearchBar(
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

