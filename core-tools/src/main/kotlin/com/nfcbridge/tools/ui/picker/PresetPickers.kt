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
// 8. Selector de Motores de Búsqueda
// =============================================================================

@Composable
internal fun SearchEnginePickerContent(
    onSelect: (SearchEnginePreset) -> Unit
) {
    val engines = remember { searchEnginePresets() }
    PresetPickerContent(
        items = engines,
        keyPrefix = "search",
        keySelector = { it.id },
        searchPlaceholder = stringResource(ToolsR.string.picker_search_filter),
        iconSelector = { it.icon },
        titleSelector = { if (it.nameRes != 0) stringResource(it.nameRes) else it.name },
        subtitleSelector = { if (it.subtitleRes != 0) stringResource(it.subtitleRes) else it.domain },
        matchesQuery = { item, q -> item.isCustom || normalizedContains(item.name, q) || normalizedContains(item.domain, q) },
        onSelect = onSelect
    )
}

// =============================================================================
// 9. Selector de Redes Sociales (img 10-12 + Personalizado)
// =============================================================================

@Composable
internal fun SocialNetworkPickerContent(
    onSelect: (SocialNetworkPreset) -> Unit
) {
    val all = remember { socialNetworkPresets() }
    PresetPickerContent(
        items = all,
        keyPrefix = "social",
        keySelector = { it.id },
        searchPlaceholder = stringResource(ToolsR.string.picker_social_filter),
        iconSelector = { it.icon },
        titleSelector = { if (it.nameRes != 0) stringResource(it.nameRes) else it.name },
        subtitleSelector = { if (it.subtitleRes != 0) stringResource(it.subtitleRes) else it.subtitle },
        matchesQuery = { net, q -> net.isCustom || normalizedContains(net.name, q) || normalizedContains(net.subtitle, q) },
        onSelect = onSelect
    )
}

// =============================================================================
// 10. Selector de Plataformas de Video (img 13 + Personalizado)
// =============================================================================

@Composable
internal fun VideoPlatformPickerContent(
    onSelect: (VideoPlatformPreset) -> Unit
) {
    val platforms = remember { videoPlatformPresets() }
    PresetPickerContent(
        items = platforms,
        keyPrefix = "video",
        keySelector = { it.id },
        searchPlaceholder = stringResource(ToolsR.string.picker_video_filter),
        iconSelector = { it.icon },
        titleSelector = { if (it.nameRes != 0) stringResource(it.nameRes) else it.name },
        subtitleSelector = { if (it.subtitleRes != 0) stringResource(it.subtitleRes) else it.subtitle },
        matchesQuery = { item, q -> item.isCustom || normalizedContains(item.name, q) || normalizedContains(item.subtitle, q) },
        onSelect = onSelect
    )
}

// =============================================================================
// 11. Selector de Proveedores de Pago
// =============================================================================

@Composable
internal fun PaymentProviderPickerContent(
    onSelect: (PaymentProviderPreset) -> Unit
) {
    val providers = remember { paymentProviderPresets() }
    PresetPickerContent(
        items = providers,
        keyPrefix = "payment",
        keySelector = { it.id },
        searchPlaceholder = stringResource(ToolsR.string.picker_payment_filter),
        iconSelector = { it.icon },
        titleSelector = { if (it.nameRes != 0) stringResource(it.nameRes) else it.name },
        subtitleSelector = { if (it.subtitleRes != 0) stringResource(it.subtitleRes) else it.subtitle },
        matchesQuery = { item, q -> item.isCustom || normalizedContains(item.name, q) || normalizedContains(item.subtitle, q) },
        onSelect = onSelect
    )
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
    customSubtitle: String,
    euLabel: String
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
        euLabel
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
internal fun CurrencyPickerContent(
    onSelect: (CurrencyPreset) -> Unit
) {
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        @Suppress("DEPRECATION")
        configuration.locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
    }
    val customTitle = stringResource(ToolsR.string.preset_custom_name)
    val customSubtitle = stringResource(ToolsR.string.preset_custom_currency_sub)
    val euLabel = stringResource(ToolsR.string.tools_region_eu)
    val allItems = remember(locale, customTitle, customSubtitle, euLabel) {
        val (customs, standard) = currencyPresets()
            .map { preset -> resolveCurrencyItem(preset, locale, customTitle, customSubtitle, euLabel) }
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
internal fun FilamentTagsPickerContent(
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

    val normalizedQuery = remember(search) { normalizeForSearch(search.trim()) }
    val filteredCategories = remember(normalizedQuery, context) {
        openPrintTagTagCategories.mapNotNull { cat ->
            val catTitle = context.getString(cat.titleRes)
            val catMatches = normalizedQuery.isNotEmpty() && normalizedContains(catTitle, normalizedQuery)
            val visibleTags = if (normalizedQuery.isEmpty() || catMatches) {
                cat.tags
            } else {
                cat.tags.filter { normalizedContains(it.label, normalizedQuery) }
            }
            if (visibleTags.isEmpty()) null else cat to visibleTags
        }
    }

    val selectedCount by remember {
        androidx.compose.runtime.derivedStateOf { selectedLabels.count { it.value } }
    }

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
internal fun FilamentCertificationsPickerContent(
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

