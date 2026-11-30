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
// 1. Selector interactivo de Ubicación (Mapa Nativo Compose Canvas + Caché RAM/Disco)
// =============================================================================

private data class MapTileEntry(
    val bitmap: ImageBitmap,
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

    fun keyOf(z: Int, x: Int, y: Int): String =
        "g2_${z}_${x}_$y"

    fun getCached(z: Int, x: Int, y: Int): MapTileEntry? =
        memCache.get(keyOf(z, x, y))

    fun setDesiredNetworkKeys(keys: Set<String>) {
        desiredNetKeys = keys
    }

    fun requestTile(
        context: Context,
        z: Int,
        x: Int,
        y: Int,
        lang: String,
        allowNetwork: Boolean,
        onLoaded: () -> Unit
    ) {
        val key = keyOf(z, x, y)
        if (memCache.get(key) != null) return
        if (!diskInFlight.add(key)) return

        val appContext = context.applicationContext ?: context
        diskScope.launch {
            var loadedFromDisk = false
            val diskDir = File(appContext.cacheDir, "nfc_map_tiles").apply { mkdirs() }
            val diskFile = File(diskDir, "$key.png")
            try {
                if (diskFile.exists() && diskFile.length() > 128L) {
                    val bytes = diskFile.readBytes()
                    val bmp = decodeMapBitmap(bytes)
                    if (bmp != null) {
                        val sizeKb = (bmp.allocationByteCount / 1024).coerceAtLeast(1)
                        memCache.put(key, MapTileEntry(bmp.asImageBitmap(), sizeKb))
                        loadedFromDisk = true
                        withContext(Dispatchers.Main) { onLoaded() }
                    }
                }
            } catch (_: Exception) {
            } finally {
                diskInFlight.remove(key)
            }

            if (!loadedFromDisk && allowNetwork && key in desiredNetKeys) {
                enqueueNetworkTile(diskFile, key, z, x, y, lang, onLoaded)
            }
        }
    }

    private fun enqueueNetworkTile(
        diskFile: File,
        key: String,
        z: Int,
        x: Int,
        y: Int,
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
                val candidates = listOf(
                    "https://mt$mt.google.com/vt/lyrs=m&hl=$safeLang&scale=2&x=$wx&y=$y&z=$z",
                    "https://tile.openstreetmap.org/$z/$wx/$y.png"
                )

                for (urlStr in candidates) {
                    if (key !in desiredNetKeys) break
                    val bytes = downloadTileBytes(urlStr) ?: continue
                    val decoded = decodeMapBitmap(bytes) ?: continue
                    val sizeKb = (decoded.allocationByteCount / 1024).coerceAtLeast(1)
                    memCache.put(key, MapTileEntry(decoded.asImageBitmap(), sizeKb))
                    runCatching {
                        diskFile.writeBytes(bytes)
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
            keys.add(NativeMapTileCache.keyOf(coord.z, coord.wx, coord.ty))
        }
        NativeMapTileCache.setDesiredNetworkKeys(keys)
    }

    // Read immediate parent tiles from local disk first if evicted from RAM (zero network cost)
    for (pCoord in diskParentCoords) {
        NativeMapTileCache.requestTile(context, pCoord.z, pCoord.wx, pCoord.ty, lang, allowNetwork = false, onLoaded = onLoaded)
    }

    for (coord in netQueue) {
        NativeMapTileCache.requestTile(context, coord.z, coord.wx, coord.ty, lang, allowNetwork = allowNetwork, onLoaded = onLoaded)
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
internal fun LocationPickerContent(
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

                                val entry = NativeMapTileCache.getCached(zInt, wrappedTx, ty)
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
                                        val parent = NativeMapTileCache.getCached(pz, px, py)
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
                                                val child = NativeMapTileCache.getCached(cz, cx, cy) ?: continue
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

