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

private object PickerDataCache {
    @Volatile var apps: List<InstalledAppEntry>? = null
    val appIcons = LruCache<String, ImageBitmap>(100)
    @Volatile var phones: List<ContactPhoneEntry>? = null
    @Volatile var emails: List<ContactEmailEntry>? = null
    @Volatile var contacts: List<VcardContactSummary>? = null
}

// =============================================================================
// 4. Selector de Aplicaciones Instaladas
// =============================================================================

private data class InstalledAppEntry(
    val label: String,
    val packageName: String
)

@Composable
internal fun AppPickerContent(
    onSelect: (packageName: String) -> Unit,
    onSelectByLink: (() -> Unit)? = null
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
                        seen[pkg] = InstalledAppEntry(label, pkg)
                    }
                }
                seen.values.sortedBy { it.label.lowercase() }
            }
            PickerDataCache.apps = loaded
            apps = loaded
        }
        loading = false
    }

    val linkTitle = stringResource(ToolsR.string.picker_app_by_link)
    val linkSub = stringResource(ToolsR.string.picker_app_by_link_sub)
    val showByLinkOption = remember(onSelectByLink, search, linkTitle, linkSub) {
        if (onSelectByLink == null) false
        else {
            val q = normalizeForSearch(search.trim())
            q.isEmpty() ||
                normalizedContains(linkTitle, q) ||
                normalizedContains(linkSub, q) ||
                normalizedContains("play store url", q)
        }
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
        } else if (filtered.isEmpty() && !showByLinkOption) {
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
                if (showByLinkOption && onSelectByLink != null) {
                    item(key = "app_by_link_header") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cardColor,
                            border = BorderStroke(1.dp, outlineColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (filtered.isNotEmpty()) 10.dp else 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectByLink() }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(NfcTheme.colors.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    com.nfcbridge.ui.components.SymbolIcon(
                                        symbol = com.nfcbridge.ui.components.Symbols.LINK,
                                        contentDescription = null,
                                        tint = NfcTheme.colors.accentContent,
                                        size = 20.dp
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = linkTitle,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = NfcTheme.colors.textPrimary
                                    )
                                    Text(
                                        text = linkSub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NfcTheme.colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                groupedPickerItems(
                    items = filtered,
                    keyPrefix = "app",
                    keySelector = { _, app -> app.packageName },
                    cardColor = cardColor,
                    outlineColor = outlineColor
                ) { app ->
                    var appIcon by remember(app.packageName) {
                        mutableStateOf(PickerDataCache.appIcons.get(app.packageName))
                    }
                    LaunchedEffect(app.packageName) {
                        if (appIcon == null) {
                            val bmp = withContext(Dispatchers.IO) {
                                PickerDataCache.appIcons.get(app.packageName) ?: runCatching {
                                    drawableToImageBitmap(context.packageManager.getApplicationIcon(app.packageName))
                                }.getOrNull()?.also { PickerDataCache.appIcons.put(app.packageName, it) }
                            }
                            if (bmp != null) appIcon = bmp
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(app.packageName) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val bmp = appIcon
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            com.nfcbridge.ui.components.SymbolIcon(
                                symbol = com.nfcbridge.ui.components.Symbols.APPS,
                                contentDescription = null,
                                tint = NfcTheme.colors.accentContent,
                                size = 30.dp
                            )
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
internal fun PhoneContactPickerContent(
    onSelect: (phone: String) -> Unit
) {
    PhoneOrEmergencyContactPickerContent(
        permissionMessage = stringResource(ToolsR.string.picker_phone_perm_msg),
        onSelectEntry = { entry -> onSelect(entry.number) }
    )
}

@Composable
internal fun EmergencyContactPickerContent(
    onSelect: (name: String, phone: String) -> Unit
) {
    PhoneOrEmergencyContactPickerContent(
        permissionMessage = stringResource(ToolsR.string.picker_emergency_perm_msg),
        onSelectEntry = { entry -> onSelect(entry.name, entry.number) }
    )
}

private data class ContactEmailEntry(
    val id: String,
    val name: String,
    val email: String,
    val nickname: String = "",
    val normalizedSearch: String = normalizeForSearch("$name $email")
)

private suspend fun loadCachedEmailEntries(context: Context): List<ContactEmailEntry> {
    PickerDataCache.emails?.let { return it }
    delay(180)
    return withContext(Dispatchers.IO) {
        val extrasMap = loadContactExtrasMap(context)
        val res = ArrayList<ContactEmailEntry>(128)
        val seenPairs = HashSet<String>(128)
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Email._ID,
            ContactsContract.CommonDataKinds.Email.CONTACT_ID,
            ContactsContract.CommonDataKinds.Email.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Email.ADDRESS
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Email.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Email.DISPLAY_NAME_PRIMARY} ASC"
        )?.use { c ->
            val idIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Email._ID)
            val cidIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Email.CONTACT_ID)
            val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Email.DISPLAY_NAME_PRIMARY)
            val addrIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
            while (c.moveToNext()) {
                val email = if (addrIdx >= 0) c.getString(addrIdx).orEmpty().trim() else ""
                if (email.isEmpty()) continue
                val id = if (idIdx >= 0) c.getString(idIdx).orEmpty() else "${res.size}"
                val cid = if (cidIdx >= 0) c.getLong(cidIdx) else -1L
                val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty().ifBlank { email } else email
                val dedupKey = "$name|${email.lowercase()}"
                if (!seenPairs.add(dedupKey)) continue
                val extras = extrasMap[cid]
                val nickname = extras?.nickname.orEmpty()
                val searchBlob = normalizeForSearch(
                    buildString {
                        append(name).append(' ').append(email)
                        if (!extras?.searchTerms.isNullOrBlank()) {
                            append(' ').append(extras!!.searchTerms)
                        }
                    }
                )
                res += ContactEmailEntry(
                    id = "${id}_$email",
                    name = name,
                    email = email,
                    nickname = nickname,
                    normalizedSearch = searchBlob
                )
            }
        }
        PickerDataCache.emails = res
        res
    }
}

@Composable
internal fun EmailContactPickerContent(
    onSelect: (email: String) -> Unit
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

    var itemsList by remember { mutableStateOf(PickerDataCache.emails ?: emptyList()) }
    var loading by remember { mutableStateOf(hasPerm && PickerDataCache.emails == null) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (!hasPerm) permLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

    LaunchedEffect(hasPerm) {
        if (!hasPerm) return@LaunchedEffect
        if (PickerDataCache.emails == null) {
            loading = true
            itemsList = loadCachedEmailEntries(context)
        } else {
            itemsList = PickerDataCache.emails.orEmpty()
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
                message = stringResource(ToolsR.string.picker_email_perm_msg),
                buttonLabel = stringResource(ToolsR.string.picker_contacts_allow),
                onRequest = { permLauncher.launch(Manifest.permission.READ_CONTACTS) }
            )
            return@Column
        }

        PickerSearchBar(search, { search = it }, stringResource(ToolsR.string.picker_email_filter))

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NfcTheme.colors.accentContent)
            }
        } else if (filtered.isEmpty()) {
            ToolsCard {
                Text(stringResource(ToolsR.string.picker_email_empty), color = NfcTheme.colors.textMuted)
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
                    keyPrefix = "email",
                    keySelector = { _, entry -> entry.id },
                    cardColor = cardColor,
                    outlineColor = outlineColor
                ) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(entry.email) }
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
                            com.nfcbridge.ui.components.SymbolIcon(
                                symbol = com.nfcbridge.ui.components.Symbols.ALTERNATE_EMAIL,
                                contentDescription = null,
                                tint = NfcTheme.colors.accentContent,
                                size = 18.dp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = NfcTheme.colors.textPrimary)
                            val subLine = if (entry.nickname.isNotBlank()) {
                                "${entry.nickname} \u00B7 ${entry.email}"
                            } else {
                                entry.email
                            }
                            Text(subLine, style = MaterialTheme.typography.bodySmall, color = NfcTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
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
                    keySelector = { _, entry -> entry.id },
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
                            com.nfcbridge.ui.components.SymbolIcon(symbol = com.nfcbridge.ui.components.Symbols.PHONE, contentDescription = null, tint = NfcTheme.colors.accentContent, size = 18.dp)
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
internal fun VcardContactPickerContent(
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
                            com.nfcbridge.ui.components.SymbolIcon(symbol = com.nfcbridge.ui.components.Symbols.PERSON, contentDescription = null, tint = NfcTheme.colors.accentContent, size = 18.dp)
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
internal fun FilePickerContent(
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
                com.nfcbridge.ui.components.SymbolIcon(symbol = com.nfcbridge.ui.components.Symbols.FOLDER_OPEN, contentDescription = null, tint = NfcTheme.colors.accentContent, size = 24.dp)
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
                        com.nfcbridge.ui.components.SymbolIcon(
                            symbol = symbolForFileName(file.name),
                            contentDescription = null,
                            tint = NfcTheme.colors.accentContent,
                            size = 22.dp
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

private fun symbolForFileName(fileName: String): Char {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (ext) {
        in videoFileExts -> com.nfcbridge.ui.components.Symbols.VIDEO_FILE
        in audioFileExts -> com.nfcbridge.ui.components.Symbols.AUDIO_FILE
        in imageFileExts -> com.nfcbridge.ui.components.Symbols.IMAGE
        in contactFileExts -> com.nfcbridge.ui.components.Symbols.CONTACT_PAGE
        in compressedFileExts -> com.nfcbridge.ui.components.Symbols.FOLDER_ZIP
        else -> com.nfcbridge.ui.components.Symbols.DESCRIPTION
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

private fun formatFileSize(bytes: Long, defaultLabel: String = "File"): String = when {
    bytes <= 0L -> defaultLabel
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}


