package com.nfcbridge.tools

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PaintFlagsDrawFilter
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Environment
import android.provider.ContactsContract
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.ContextCompat
import com.nfcbridge.bridge.BridgeEngine
import com.nfcbridge.bridge.nfc.NfcTagEvent
import com.nfcbridge.bridge.sensor.HapticFeedbackHelper
import com.nfcbridge.bridge.settings.SettingsRepository
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.settings.NfcBridgeLog
import kotlinx.coroutines.CoroutineExceptionHandler
import com.nfcbridge.protocol.model.MessageType
import com.nfcbridge.tools.hce.NfcBridgeHceRepository
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.model.TagMemoryDumpResult
import com.nfcbridge.tools.model.TagScanResult
import com.nfcbridge.tools.model.WriteOperationResult
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.tools.nfc.ChipInspector
import com.nfcbridge.tools.nfc.NfcIoClass
import com.nfcbridge.tools.nfc.TagLowLevelEngine
import com.nfcbridge.tools.storage.NfcPasswordVault
import com.nfcbridge.tools.storage.TagHistoryRepository
import com.nfcbridge.tools.storage.WriteProfilesRepository
import com.nfcbridge.tools.sync.SyncDataCodec
import com.nfcbridge.tools.sync.SyncDataKind
import com.nfcbridge.tools.sync.SyncDataPacket
import com.nfcbridge.tools.tasks.TasksEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

enum class ToolsOperationMode {
    INSPECT,
    WRITE_NDEF,
    WRITE_CSV_BATCH,
    WRITE_TASKS_TAG,
    CLONE_ONCE,
    CLONE_LOOP,
    WIPE,
    FORMAT,
    LOCK,
    SET_PASSWORD,
    REMOVE_PASSWORD,
    DUMP_READ,
    DUMP_WRITE,
    RAW_COMMAND
}

enum class DangerousOperationKind {
    WIPE,
    FORMAT,
    LOCK,
    DUMP_WRITE
}

data class PendingDangerousConfirmation(
    val kind: DangerousOperationKind,
    val step: Int,
    val totalSteps: Int,
    val dumpBytes: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PendingDangerousConfirmation) return false
        return kind == other.kind &&
            step == other.step &&
            totalSteps == other.totalSteps &&
            dumpBytes.contentEquals(other.dumpBytes)
    }

    override fun hashCode(): Int {
        var result = kind.hashCode()
        result = 31 * result + step
        result = 31 * result + totalSteps
        result = 31 * result + (dumpBytes?.contentHashCode() ?: 0)
        return result
    }
}

data class PendingPasswordParams(
    val pwdHexOrAscii: String = "",
    val protectFromPage: Int = 4
)

private val rawEntryIdGen = AtomicLong(1L)

data class RawConsoleEntry(
    val timestampMs: Long,
    val commandHex: String,
    val responseHex: String,
    val isError: Boolean,
    val ioClassLabel: String = "",
    val id: Long = rawEntryIdGen.getAndIncrement()
)

data class SavedRawCommand(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val hex: String,
    val ioClass: NfcIoClass = NfcIoClass.NFC_A
)

/**
 * Controlador principal de `NFC Bridge Tools` (local).
 * Coordina el arbitraje exclusivo de la antena NFC frente a `BridgeEngine`
 * mediante `isSyncModeEnabled`, mantiene el último escaneo y ejecuta las
 * operaciones locales de `Leer`, `Escribir`, `Otro` y `Tareas`.
 */
class ToolsController(
    private val context: Context,
    private val bridgeEngine: BridgeEngine,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, t ->
            NfcBridgeLog.logError("ToolsScope", "Uncaught coroutine error", t)
        }
    )
) {
    private val prefs = context.getSharedPreferences("nfc_tools_prefs", Context.MODE_PRIVATE)
    private val haptics = HapticFeedbackHelper(context)

    private fun hasNfcHardware(): Boolean =
        settingsRepository.settingsState.value.isNfcHardwareAvailable &&
            NfcAdapter.getDefaultAdapter(context) != null

    private val _isSyncModeEnabled = MutableStateFlow(
        if (hasNfcHardware()) prefs.getBoolean(KEY_SYNC_ENABLED, false) else false
    )
    val isSyncModeEnabled: StateFlow<Boolean> = _isSyncModeEnabled.asStateFlow()

    private val _verifyAfterWrite = MutableStateFlow(prefs.getBoolean(KEY_VERIFY_AFTER_WRITE, true))
    val verifyAfterWrite: StateFlow<Boolean> = _verifyAfterWrite.asStateFlow()

    private val _historyLimit = MutableStateFlow(prefs.getInt(KEY_HISTORY_LIMIT, 50).coerceIn(10, 200))
    val historyLimit: StateFlow<Int> = _historyLimit.asStateFlow()

    private val _autoSaveToVault = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SAVE_VAULT, true))
    val autoSaveToVault: StateFlow<Boolean> = _autoSaveToVault.asStateFlow()

    private val _confirmDangerousOps = MutableStateFlow(prefs.getBoolean(KEY_CONFIRM_DANGEROUS, true))
    val confirmDangerousOps: StateFlow<Boolean> = _confirmDangerousOps.asStateFlow()

    val historyRepository = TagHistoryRepository(context, ioScope = scope) { _historyLimit.value }
    val profilesRepository = WriteProfilesRepository(context, ioScope = scope)
    val passwordVault = NfcPasswordVault(context, ioScope = scope)
    val bridgeConnectionState = bridgeEngine.connectionState
    val isBridgePaused = bridgeEngine.isPaused
    val tasksEngine = TasksEngine(context = context, scope = scope, asyncIo = true) { param ->
        when (param) {
            "ON" -> setSyncModeEnabled(true)
            "OFF" -> setSyncModeEnabled(false)
            else -> toggleSyncMode()
        }
    }

    private val _activeOperation = MutableStateFlow(ToolsOperationMode.INSPECT)
    val activeOperation: StateFlow<ToolsOperationMode> = _activeOperation.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingDangerousConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingDangerousConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _lastScan = MutableStateFlow<TagScanResult?>(null)
    val lastScan: StateFlow<TagScanResult?> = _lastScan.asStateFlow()

    private val _lastOperationResult = MutableStateFlow<WriteOperationResult?>(null)
    val lastOperationResult: StateFlow<WriteOperationResult?> = _lastOperationResult.asStateFlow()

    private val _lastDump = MutableStateFlow<TagMemoryDumpResult?>(null)
    val lastDump: StateFlow<TagMemoryDumpResult?> = _lastDump.asStateFlow()

    private val _writeRecords = MutableStateFlow<List<NdefRecordSpec>>(emptyList())
    val writeRecords: StateFlow<List<NdefRecordSpec>> = _writeRecords.asStateFlow()

    private val _csvQueue = MutableStateFlow<List<List<NdefRecordSpec>>>(emptyList())
    val csvQueue: StateFlow<List<List<NdefRecordSpec>>> = _csvQueue.asStateFlow()

    private val _csvCursorIndex = MutableStateFlow(0)
    val csvCursorIndex: StateFlow<Int> = _csvCursorIndex.asStateFlow()

    private val _cloneTemplateRecords = MutableStateFlow<List<NdefRecordSpec>>(emptyList())
    val cloneTemplateRecords: StateFlow<List<NdefRecordSpec>> = _cloneTemplateRecords.asStateFlow()

    private val _cloneCount = MutableStateFlow(0)
    val cloneCount: StateFlow<Int> = _cloneCount.asStateFlow()

    private val _pendingDumpToWrite = MutableStateFlow<ByteArray?>(null)
    val pendingDumpToWrite: StateFlow<ByteArray?> = _pendingDumpToWrite.asStateFlow()

    private val _pendingPassword = MutableStateFlow(PendingPasswordParams())
    val pendingPassword: StateFlow<PendingPasswordParams> = _pendingPassword.asStateFlow()

    private val _pendingRawCommandHex = MutableStateFlow("")
    val pendingRawCommandHex: StateFlow<String> = _pendingRawCommandHex.asStateFlow()

    private val _pendingRawIoClass = MutableStateFlow(NfcIoClass.NFC_A)
    val pendingRawIoClass: StateFlow<NfcIoClass> = _pendingRawIoClass.asStateFlow()

    private val _rawConsoleHistory = MutableStateFlow<List<RawConsoleEntry>>(emptyList())
    val rawConsoleHistory: StateFlow<List<RawConsoleEntry>> = _rawConsoleHistory.asStateFlow()

    private val _savedRawCommands = MutableStateFlow<List<SavedRawCommand>>(emptyList())
    val savedRawCommands: StateFlow<List<SavedRawCommand>> = _savedRawCommands.asStateFlow()

    @Volatile
    private var savedRawMutatedBeforeLoad = false

    private var listenerJob: Job? = null

    init {
        com.nfcbridge.bridge.BridgeSessionHolder.onEnableSyncRequested = {
            setSyncModeEnabled(true)
        }
        applySyncSuspension(_isSyncModeEnabled.value, triggerReconnect = false)
        startListeningNfcEvents()
        scope.launch {
            val loaded = loadSavedRawCommands()
            if (!savedRawMutatedBeforeLoad && _savedRawCommands.value.isEmpty() && loaded.isNotEmpty()) {
                _savedRawCommands.value = loaded
            }
        }
        scope.launch {
            bridgeEngine.incomingSyncData.collect { bytes ->
                handleIncomingSyncData(bytes)
            }
        }
    }

    private fun handleIncomingSyncData(bytes: ByteArray) {
        val pkt = SyncDataCodec.decode(bytes) ?: return
        when (pkt.kind) {
            SyncDataKind.HCE_START -> {
                if (pkt.body.isNotEmpty()) {
                    NfcBridgeHceRepository.startEmulation(
                        ndefPayloadBytes = pkt.body,
                        summaryLabel = pkt.itemName.ifBlank { "Sync HCE (${pkt.body.size} B)" }
                    )
                    NfcBridgeLog.log("ToolsHce", "Started HCE emulation via Sync: ${pkt.itemName} (${pkt.body.size} B)")
                }
            }
            SyncDataKind.HCE_STOP -> {
                NfcBridgeHceRepository.stopEmulation()
                NfcBridgeLog.log("ToolsHce", "Stopped HCE emulation via Sync")
            }
            SyncDataKind.REMOTE_APPS_REQ -> {
                scope.launch(Dispatchers.IO) { sendInstalledAppsOverSync() }
            }
            SyncDataKind.REMOTE_FILES_REQ -> {
                val filterScope = pkt.itemName.ifBlank { "downloads" }
                scope.launch(Dispatchers.IO) { sendPhoneFilesOverSync(filterScope) }
            }
            SyncDataKind.REMOTE_CONTACTS_REQ -> {
                scope.launch(Dispatchers.IO) { sendPhoneContactsOverSync() }
            }
            else -> Unit
        }
    }

    private fun renderAppIconRgbaBase64(pm: PackageManager, pkg: String): String? {
        return try {
            val drawable = pm.getApplicationIcon(pkg)
            for (dim in intArrayOf(96, 48)) {
                val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawFilter = PaintFlagsDrawFilter(0, Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                drawable.setBounds(0, 0, dim, dim)
                drawable.draw(canvas)
                val baos = java.io.ByteArrayOutputStream(3072)
                bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
                bmp.recycle()
                val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                if (b64.length <= 26_000 || dim == 48) {
                    return b64
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun sendInstalledAppsOverSync() {
        val arr = JSONArray()
        val orderedPkgs = ArrayList<String>()
        try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(mainIntent, 0)
            val seen = LinkedHashMap<String, String>(resolved.size)
            resolved.forEach { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@forEach
                if (!seen.containsKey(pkg)) {
                    val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                    seen[pkg] = label
                }
            }
            var approxJsonBytes = 2
            seen.entries
                .sortedBy { it.value.lowercase() }
                .forEach { (pkg, label) ->
                    val entryBytes = label.toByteArray(Charsets.UTF_8).size + pkg.length + 24
                    if (approxJsonBytes + entryBytes > 56_000) return@forEach
                    approxJsonBytes += entryBytes
                    orderedPkgs.add(pkg)
                    arr.put(JSONObject().apply {
                        put("name", label)
                        put("pkg", pkg)
                    })
                }
        } catch (t: Throwable) {
            NfcBridgeLog.logError("ToolsSync", "Failed querying installed apps", t)
        }
        val payload = SyncDataCodec.encode(
            SyncDataPacket(
                kind = SyncDataKind.REMOTE_APPS_RESP,
                itemName = "apps.json",
                timestampMs = System.currentTimeMillis(),
                body = arr.toString().toByteArray(Charsets.UTF_8)
            )
        )
        bridgeEngine.sendExtensionFrame(MessageType.SYNC_DATA, payload)

        // Stream 24x24 RGBA app icons in <32 KB batches so frames never approach the 64 KB limit.
        try {
            val pm = context.packageManager
            var chunk = JSONArray()
            var approxBytes = 2
            for (pkg in orderedPkgs) {
                val b64 = renderAppIconRgbaBase64(pm, pkg) ?: continue
                val entryLen = pkg.length + b64.length + 28
                if (chunk.length() > 0 && (approxBytes + entryLen > 30_000 || chunk.length() >= 8)) {
                    val iconPayload = SyncDataCodec.encode(
                        SyncDataPacket(
                            kind = SyncDataKind.REMOTE_APP_ICONS_CHUNK,
                            itemName = "icons_chunk",
                            timestampMs = System.currentTimeMillis(),
                            body = chunk.toString().toByteArray(Charsets.UTF_8)
                        )
                    )
                    bridgeEngine.sendExtensionFrame(MessageType.SYNC_DATA, iconPayload)
                    chunk = JSONArray()
                    approxBytes = 2
                }
                chunk.put(JSONObject().apply {
                    put("pkg", pkg)
                    put("rgbaB64", b64)
                })
                approxBytes += entryLen
            }
            if (chunk.length() > 0) {
                val iconPayload = SyncDataCodec.encode(
                    SyncDataPacket(
                        kind = SyncDataKind.REMOTE_APP_ICONS_CHUNK,
                        itemName = "icons_chunk",
                        timestampMs = System.currentTimeMillis(),
                        body = chunk.toString().toByteArray(Charsets.UTF_8)
                    )
                )
                bridgeEngine.sendExtensionFrame(MessageType.SYNC_DATA, iconPayload)
            }
        } catch (t: Throwable) {
            NfcBridgeLog.logError("ToolsSync", "Failed streaming app icons", t)
        }
    }

    private fun sendPhoneContactsOverSync() {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            val deniedPayload = SyncDataCodec.encode(
                SyncDataPacket(
                    kind = SyncDataKind.REMOTE_CONTACTS_RESP,
                    itemName = "contacts_denied",
                    timestampMs = System.currentTimeMillis(),
                    body = "[]".toByteArray(Charsets.UTF_8)
                )
            )
            bridgeEngine.sendExtensionFrame(MessageType.SYNC_DATA, deniedPayload)
            return
        }

        val entries = ArrayList<JSONObject>(128)
        try {
            val resolver = context.contentResolver
            val map = LinkedHashMap<Long, MutableMap<String, String>>(128)
            fun entryFor(cid: Long): MutableMap<String, String> =
                map.getOrPut(cid) { HashMap(8) }

            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data.CONTACT_ID,
                    ContactsContract.Data.DISPLAY_NAME_PRIMARY,
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.Data.DATA1,
                    ContactsContract.Data.DATA2,
                    ContactsContract.Data.DATA3
                ),
                "${ContactsContract.Data.MIMETYPE} IN (?,?,?,?,?,?)",
                arrayOf(
                    ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE,
                    ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE
                ),
                "${ContactsContract.Data.DISPLAY_NAME_PRIMARY} ASC"
            )?.use { c ->
                val cidIdx = c.getColumnIndex(ContactsContract.Data.CONTACT_ID)
                val dispIdx = c.getColumnIndex(ContactsContract.Data.DISPLAY_NAME_PRIMARY)
                val mimeIdx = c.getColumnIndex(ContactsContract.Data.MIMETYPE)
                val d1Idx = c.getColumnIndex(ContactsContract.Data.DATA1)
                val d2Idx = c.getColumnIndex(ContactsContract.Data.DATA2)
                val d3Idx = c.getColumnIndex(ContactsContract.Data.DATA3)
                while (c.moveToNext()) {
                    val cid = if (cidIdx >= 0) c.getLong(cidIdx) else continue
                    val disp = if (dispIdx >= 0) c.getString(dispIdx).orEmpty().trim() else ""
                    val mime = if (mimeIdx >= 0) c.getString(mimeIdx).orEmpty() else continue
                    val d1 = if (d1Idx >= 0) c.getString(d1Idx).orEmpty().trim() else ""
                    val d2 = if (d2Idx >= 0) c.getString(d2Idx).orEmpty().trim() else ""
                    val d3 = if (d3Idx >= 0) c.getString(d3Idx).orEmpty().trim() else ""
                    val m = entryFor(cid)
                    if (m["name"].isNullOrBlank() && disp.isNotBlank()) m["name"] = disp
                    when (mime) {
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                            val combined = listOf(d2, d3).filter { it.isNotBlank() }.joinToString(" ").ifBlank { d1 }
                            if (combined.isNotBlank()) m["name"] = combined
                        }
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                            if (d1.isNotBlank() && m["phone"].isNullOrBlank()) m["phone"] = d1
                        }
                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                            if (d1.isNotBlank() && m["email"].isNullOrBlank()) m["email"] = d1
                        }
                        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                            if (d1.isNotBlank() && m["org"].isNullOrBlank()) m["org"] = d1
                        }
                        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                            if (d1.isNotBlank() && m["address"].isNullOrBlank()) m["address"] = d1
                        }
                        ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE -> {
                            if (d1.isNotBlank() && m["website"].isNullOrBlank()) m["website"] = d1
                        }
                    }
                    if (map.size >= 400) break
                }
            }

            map.values
                .filter { !it["name"].isNullOrBlank() || !it["phone"].isNullOrBlank() || !it["email"].isNullOrBlank() }
                .sortedBy { (it["name"] ?: it["phone"] ?: it["email"]).orEmpty().lowercase() }
                .forEach { m ->
                    entries.add(JSONObject().apply {
                        put("name", m["name"].orEmpty())
                        put("org", m["org"].orEmpty())
                        put("phone", m["phone"].orEmpty())
                        put("email", m["email"].orEmpty())
                        put("address", m["address"].orEmpty())
                        put("website", m["website"].orEmpty())
                    })
                }
        } catch (t: Throwable) {
            NfcBridgeLog.logError("ToolsSync", "Failed querying phone contacts", t)
        }

        if (entries.isEmpty()) {
            val donePayload = SyncDataCodec.encode(
                SyncDataPacket(
                    kind = SyncDataKind.REMOTE_CONTACTS_RESP,
                    itemName = "contacts_done",
                    timestampMs = System.currentTimeMillis(),
                    body = "[]".toByteArray(Charsets.UTF_8)
                )
            )
            bridgeEngine.sendExtensionFrame(MessageType.SYNC_DATA, donePayload)
            return
        }

        var idx = 0
        while (idx < entries.size) {
            val batch = JSONArray()
            var approxBytes = 2
            while (idx < entries.size) {
                val obj = entries[idx]
                val sLen = obj.toString().length + 2
                if (batch.length() > 0 && (approxBytes + sLen > 32_000 || batch.length() >= 80)) break
                batch.put(obj)
                approxBytes += sLen
                idx++
            }
            val isLast = idx >= entries.size
            val chunkPayload = SyncDataCodec.encode(
                SyncDataPacket(
                    kind = SyncDataKind.REMOTE_CONTACTS_RESP,
                    itemName = if (isLast) "contacts_done" else "contacts_chunk",
                    timestampMs = System.currentTimeMillis(),
                    body = batch.toString().toByteArray(Charsets.UTF_8)
                )
            )
            bridgeEngine.sendExtensionFrame(MessageType.SYNC_DATA, chunkPayload)
        }
    }

    private fun sendPhoneFilesOverSync(scopeFilter: String) {
        val arr = JSONArray()
        val seenUris = HashSet<String>()
        fun addFile(name: String, uri: String, detail: String) {
            if (name.isBlank() || uri.isBlank() || !seenUris.add(uri)) return
            arr.put(JSONObject().apply {
                put("name", name)
                put("uri", uri)
                put("detail", detail)
            })
        }
        fun fmtSize(bytes: Long): String = when {
            bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> "${bytes / 1024L} KB"
            else -> "$bytes B"
        }
        try {
            if (scopeFilter.equals("downloads", ignoreCase = true) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    arrayOf(
                        MediaStore.Downloads._ID,
                        MediaStore.Downloads.DISPLAY_NAME,
                        MediaStore.Downloads.SIZE,
                        MediaStore.Downloads.DATA
                    ),
                    "${MediaStore.Downloads.SIZE} > 0",
                    null,
                    "${MediaStore.Downloads.DATE_MODIFIED} DESC"
                )?.use { c ->
                    val idIdx = c.getColumnIndex(MediaStore.Downloads._ID)
                    val nameIdx = c.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(MediaStore.Downloads.SIZE)
                    val dataIdx = c.getColumnIndex(MediaStore.Downloads.DATA)
                    while (c.moveToNext() && arr.length() < 120) {
                        val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                        val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else ""
                        if (name.isBlank() || name.startsWith(".")) continue
                        val sz = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                        val rawPath = if (dataIdx >= 0) c.getString(dataIdx) else null
                        val uriStr = if (!rawPath.isNullOrBlank()) "file://$rawPath"
                        else ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id).toString()
                        addFile(name, uriStr, fmtSize(sz))
                    }
                }
            } else {
                context.contentResolver.query(
                    MediaStore.Files.getContentUri("external"),
                    arrayOf(
                        MediaStore.Files.FileColumns._ID,
                        MediaStore.Files.FileColumns.DISPLAY_NAME,
                        MediaStore.Files.FileColumns.SIZE,
                        MediaStore.Files.FileColumns.DATA
                    ),
                    "${MediaStore.Files.FileColumns.SIZE} > 0",
                    null,
                    "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                )?.use { c ->
                    val idIdx = c.getColumnIndex(MediaStore.Files.FileColumns._ID)
                    val nameIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val dataIdx = c.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    while (c.moveToNext() && arr.length() < 150) {
                        val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                        val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else ""
                        if (name.isBlank() || name.startsWith(".")) continue
                        val sz = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                        val rawPath = if (dataIdx >= 0) c.getString(dataIdx) else null
                        val uriStr = if (!rawPath.isNullOrBlank()) "file://$rawPath"
                        else ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), id).toString()
                        addFile(name, uriStr, fmtSize(sz))
                    }
                }
            }
            @Suppress("DEPRECATION")
            val dir = if (scopeFilter.equals("downloads", ignoreCase = true)) {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            } else {
                Environment.getExternalStorageDirectory()
            }
            dir?.listFiles()?.take(80)?.forEach { f ->
                if (f.isFile && !f.name.startsWith(".") && f.length() > 0L) {
                    addFile(f.name, "file://${f.absolutePath}", fmtSize(f.length()))
                }
            }
        } catch (t: Throwable) {
            NfcBridgeLog.logError("ToolsSync", "Failed querying phone files", t)
        }
        val payload = SyncDataCodec.encode(
            SyncDataPacket(
                kind = SyncDataKind.REMOTE_FILES_RESP,
                itemName = scopeFilter,
                timestampMs = System.currentTimeMillis(),
                body = arr.toString().toByteArray(Charsets.UTF_8)
            )
        )
        bridgeEngine.sendExtensionFrame(MessageType.SYNC_DATA, payload)
    }

    fun close() {
        com.nfcbridge.bridge.BridgeSessionHolder.onEnableSyncRequested = null
        listenerJob?.cancel()
        listenerJob = null
        scope.cancel()
    }

    fun setSyncModeEnabled(enabled: Boolean) {
        val targetEnabled = enabled && hasNfcHardware()
        if (_isSyncModeEnabled.value == targetEnabled) return
        NfcBridgeLog.log("ToolsSync", "setSyncModeEnabled -> $targetEnabled")
        _isSyncModeEnabled.value = targetEnabled
        if (hasNfcHardware()) {
            prefs.edit().putBoolean(KEY_SYNC_ENABLED, targetEnabled).apply()
        }
        applySyncSuspension(targetEnabled, triggerReconnect = true)
    }

    fun toggleSyncMode() {
        setSyncModeEnabled(!_isSyncModeEnabled.value)
    }

    fun setVerifyAfterWrite(enabled: Boolean) {
        _verifyAfterWrite.value = enabled
        prefs.edit().putBoolean(KEY_VERIFY_AFTER_WRITE, enabled).apply()
    }

    fun setHistoryLimit(limit: Int) {
        val clamped = limit.coerceIn(10, 200)
        _historyLimit.value = clamped
        prefs.edit().putInt(KEY_HISTORY_LIMIT, clamped).apply()
    }

    fun setAutoSaveToVault(enabled: Boolean) {
        _autoSaveToVault.value = enabled
        prefs.edit().putBoolean(KEY_AUTO_SAVE_VAULT, enabled).apply()
    }

    fun setConfirmDangerousOps(enabled: Boolean) {
        _confirmDangerousOps.value = enabled
        prefs.edit().putBoolean(KEY_CONFIRM_DANGEROUS, enabled).apply()
    }

    fun setOperationMode(mode: ToolsOperationMode) {
        _pendingConfirmation.value = null
        _activeOperation.value = mode
        _lastOperationResult.value = null
    }

    fun requestDangerousConfirmation(
        kind: DangerousOperationKind,
        dumpBytes: ByteArray? = null
    ) {
        val confirm = _confirmDangerousOps.value
        when (kind) {
            DangerousOperationKind.WIPE -> {
                if (confirm) {
                    _pendingConfirmation.value = PendingDangerousConfirmation(kind, step = 1, totalSteps = 1)
                } else {
                    setOperationMode(ToolsOperationMode.WIPE)
                }
            }
            DangerousOperationKind.FORMAT -> {
                if (confirm) {
                    _pendingConfirmation.value = PendingDangerousConfirmation(kind, step = 1, totalSteps = 1)
                } else {
                    setOperationMode(ToolsOperationMode.FORMAT)
                }
            }
            DangerousOperationKind.DUMP_WRITE -> {
                if (dumpBytes == null || dumpBytes.isEmpty()) return
                if (confirm) {
                    _pendingConfirmation.value = PendingDangerousConfirmation(
                        kind = kind,
                        step = 1,
                        totalSteps = 1,
                        dumpBytes = dumpBytes
                    )
                } else {
                    prepareDumpForWrite(dumpBytes)
                }
            }
            DangerousOperationKind.LOCK -> {
                val startStep = if (confirm) 1 else 2
                _pendingConfirmation.value = PendingDangerousConfirmation(
                    kind = kind,
                    step = startStep,
                    totalSteps = 2
                )
            }
        }
    }

    fun advanceOrConfirmPendingOperation() {
        val current = _pendingConfirmation.value ?: return
        if (current.step < current.totalSteps) {
            _pendingConfirmation.value = current.copy(step = current.step + 1)
        } else {
            _pendingConfirmation.value = null
            when (current.kind) {
                DangerousOperationKind.WIPE -> setOperationMode(ToolsOperationMode.WIPE)
                DangerousOperationKind.FORMAT -> setOperationMode(ToolsOperationMode.FORMAT)
                DangerousOperationKind.LOCK -> setOperationMode(ToolsOperationMode.LOCK)
                DangerousOperationKind.DUMP_WRITE -> prepareDumpForWrite(current.dumpBytes)
            }
        }
    }

    fun dismissPendingConfirmation() {
        _pendingConfirmation.value = null
    }

    fun updateWriteRecords(records: List<NdefRecordSpec>) {
        val seen = HashSet<String>()
        _writeRecords.value = records.map { spec ->
            val uniqueId = if (spec.id.isNotBlank() && seen.add(spec.id)) {
                spec.id
            } else {
                UUID.randomUUID().toString().also { seen.add(it) }
            }
            if (uniqueId == spec.id) spec else spec.copy(id = uniqueId)
        }
    }

    fun loadCsvBatches(batches: List<List<NdefRecordSpec>>) {
        _csvQueue.value = batches
        _csvCursorIndex.value = 0
        if (batches.isNotEmpty()) {
            _activeOperation.value = ToolsOperationMode.WRITE_CSV_BATCH
            _lastOperationResult.value = null
        }
    }

    fun prepareDumpForWrite(bytes: ByteArray?) {
        _pendingDumpToWrite.value = bytes
        if (bytes != null) {
            _activeOperation.value = ToolsOperationMode.DUMP_WRITE
            _lastOperationResult.value = null
        }
    }

    fun preparePasswordParams(params: PendingPasswordParams) {
        _pendingPassword.value = params
    }

    fun prepareRawCommandHex(hex: String, ioClass: NfcIoClass = NfcIoClass.NFC_A) {
        _pendingRawCommandHex.value = hex
        _pendingRawIoClass.value = ioClass
        _lastOperationResult.value = null
        _activeOperation.value = ToolsOperationMode.RAW_COMMAND
    }

    fun clearRawConsoleHistory() {
        _rawConsoleHistory.value = emptyList()
    }

    fun saveCustomRawCommand(name: String, hex: String, ioClass: NfcIoClass) {
        val cleanName = name.trim()
        val cleanHex = hex.trim()
        if (cleanName.isEmpty() || cleanHex.isEmpty()) return
        savedRawMutatedBeforeLoad = true
        val newEntry = SavedRawCommand(name = cleanName, hex = cleanHex, ioClass = ioClass)
        val updated = listOf(newEntry) + _savedRawCommands.value
        _savedRawCommands.value = updated
        scope.launch { persistSavedRawCommands(updated) }
    }

    fun deleteCustomRawCommand(id: String) {
        savedRawMutatedBeforeLoad = true
        val updated = _savedRawCommands.value.filterNot { it.id == id }
        _savedRawCommands.value = updated
        scope.launch { persistSavedRawCommands(updated) }
    }

    private fun loadSavedRawCommands(): List<SavedRawCommand> {
        val raw = prefs.getString(KEY_SAVED_RAW_COMMANDS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = o.optString("name").trim()
                val hex = o.optString("hex").trim()
                val ioName = o.optString("ioClass")
                val ioClass = NfcIoClass.entries.firstOrNull { it.name == ioName } ?: NfcIoClass.NFC_A
                if (name.isEmpty() || hex.isEmpty()) null
                else SavedRawCommand(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = name,
                    hex = hex,
                    ioClass = ioClass
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistSavedRawCommands(commands: List<SavedRawCommand>) {
        val arr = JSONArray()
        commands.forEach { cmd ->
            arr.put(
                JSONObject().apply {
                    put("id", cmd.id)
                    put("name", cmd.name)
                    put("hex", cmd.hex)
                    put("ioClass", cmd.ioClass.name)
                }
            )
        }
        prefs.edit().putString(KEY_SAVED_RAW_COMMANDS, arr.toString()).apply()
    }

    fun resetCloneTemplate() {
        _cloneTemplateRecords.value = emptyList()
        _cloneCount.value = 0
    }

    fun syncProfilesToPc(): Boolean {
        val json = profilesRepository.exportProfilesJson()
        val payload = SyncDataCodec.encode(
            SyncDataPacket(
                kind = SyncDataKind.PROFILES_PUSH,
                itemName = "profiles_bundle.json",
                timestampMs = System.currentTimeMillis(),
                body = json.toByteArray(Charsets.UTF_8)
            )
        )
        return bridgeEngine.sendExtensionFrame(MessageType.SYNC_DATA, payload)
    }

    fun syncLastDumpToPc(): Boolean {
        val dump = _lastDump.value ?: return false
        if (!dump.success || dump.rawDump.isEmpty()) return false
        val name = "${dump.chipFamily.name.lowercase()}_${dump.uidHex}.bin"
        val payload = SyncDataCodec.encode(
            SyncDataPacket(
                kind = SyncDataKind.BIN_DUMP,
                itemName = name,
                timestampMs = System.currentTimeMillis(),
                body = dump.rawDump
            )
        )
        return bridgeEngine.sendExtensionFrame(MessageType.SYNC_DATA, payload)
    }

    fun buildTaskTriggerNdefSpecs(): List<NdefRecordSpec> {
        val activeIds = tasksEngine.rules.value
            .filter { it.enabled }
            .joinToString(",") { it.id }
        val payload = if (activeIds.isNotEmpty()) "nfcbridge://tasks?ids=$activeIds" else "nfcbridge://tasks"
        return listOf(
            NdefRecordSpec(
                id = "tasks_trigger",
                type = NdefRecordType.EXTERNAL_TYPE,
                fields = mapOf(
                    "domainType" to "nfcbridge.com:task",
                    "data" to payload
                )
            )
        )
    }

    private fun applySyncSuspension(syncEnabled: Boolean, triggerReconnect: Boolean) {
        val connState = bridgeEngine.connectionState.value
        NfcBridgeLog.log(
            "ToolsSync",
            "applySyncSuspension syncEnabled=$syncEnabled triggerReconnect=$triggerReconnect conn=${connState::class.simpleName}"
        )
        bridgeEngine.suspendForLocalTools(!syncEnabled)
        if (syncEnabled && triggerReconnect && settingsRepository.settingsState.value.autoReconnect) {
            val alreadyActive = connState is ConnectionState.Connected || connState is ConnectionState.Connecting
            if (!alreadyActive) {
                scope.launch(Dispatchers.IO) {
                    val active = bridgeEngine.profileRepository.activeProfile.value
                    val liveConn = bridgeEngine.connectionState.value
                    if (active != null &&
                        active.transportType != TransportType.USB &&
                        liveConn !is ConnectionState.Connected &&
                        liveConn !is ConnectionState.Connecting
                    ) {
                        NfcBridgeLog.log("ToolsSync", "Triggering reconnect for ${active.name} (${active.transportType.name})")
                        bridgeEngine.connectToProfile(active)
                    }
                }
            }
        }
    }

    private fun startListeningNfcEvents() {
        listenerJob?.cancel()
        listenerJob = scope.launch {
            bridgeEngine.nfcManager.events.collect { event ->
                if (_isSyncModeEnabled.value && !bridgeEngine.isPaused.value) return@collect
                if (event !is NfcTagEvent.Attached) return@collect
                handleLocalTag(event.tag)
            }
        }
    }

    private fun handleLocalTag(tag: Tag) {
        if (_isBusy.value) return
        _isBusy.value = true
        try {
            val s = settingsRepository.settingsState.value
            if (s.vibrateOnTag) haptics.performTagDetected()
            if (s.soundConfirmation) haptics.playConfirmationSound()

            val mode = _activeOperation.value
            val verify = _verifyAfterWrite.value
            NfcBridgeLog.log("ToolsNfc", "handleLocalTag mode=${mode.name} techs=${tag.techList.size}")

            when (mode) {
                ToolsOperationMode.INSPECT -> {
                    val scan = ChipInspector.inspectTag(tag, context = context)
                    _lastScan.value = scan
                    historyRepository.addScan(scan)
                    tasksEngine.onTagScanned(scan)
                }
                ToolsOperationMode.WRITE_NDEF -> {
                    val scan = ChipInspector.inspectTag(tag, context = context)
                    val vaultPwd = passwordVault.findByUid(scan.uidHex)?.let { NdefCodec.hexToBytes(it.passwordHex) }
                    val res = TagLowLevelEngine.writeNdefMessage(
                        tag = tag,
                        specs = _writeRecords.value,
                        verifyAfterWrite = verify,
                        password4Bytes = vaultPwd,
                        context = context
                    )
                    _lastOperationResult.value = if (res.success && vaultPwd != null) {
                        res.copy(message = context.getString(R.string.tools_ctrl_unlocked_vault, res.message))
                    } else {
                        res
                    }
                    if (res.success) _activeOperation.value = ToolsOperationMode.INSPECT
                }
                ToolsOperationMode.WRITE_CSV_BATCH -> {
                    val queue = _csvQueue.value
                    val idx = _csvCursorIndex.value
                    if (idx in queue.indices) {
                        val res = TagLowLevelEngine.writeNdefMessage(tag, queue[idx], verifyAfterWrite = verify, context = context)
                        _lastOperationResult.value = res
                        if (res.success) {
                            val nextIdx = idx + 1
                            _csvCursorIndex.value = nextIdx
                            if (nextIdx >= queue.size) {
                                _activeOperation.value = ToolsOperationMode.INSPECT
                            }
                        }
                    } else {
                        _activeOperation.value = ToolsOperationMode.INSPECT
                    }
                }
                ToolsOperationMode.WRITE_TASKS_TAG -> {
                    val scan = ChipInspector.inspectTag(tag, context = context)
                    val vaultPwd = passwordVault.findByUid(scan.uidHex)?.let { NdefCodec.hexToBytes(it.passwordHex) }
                    val res = TagLowLevelEngine.writeNdefMessage(
                        tag = tag,
                        specs = buildTaskTriggerNdefSpecs(),
                        verifyAfterWrite = verify,
                        password4Bytes = vaultPwd,
                        context = context
                    )
                    _lastOperationResult.value = res
                    if (res.success) _activeOperation.value = ToolsOperationMode.INSPECT
                }
                ToolsOperationMode.CLONE_ONCE, ToolsOperationMode.CLONE_LOOP -> {
                    val template = _cloneTemplateRecords.value
                    if (template.isEmpty()) {
                        val scan = ChipInspector.inspectTag(tag, context = context)
                        _lastScan.value = scan
                        val specs = scan.ndefRecords.mapNotNull { it.editableSpec }
                        if (specs.isEmpty()) {
                            _lastOperationResult.value = WriteOperationResult(
                                success = false,
                                message = context.getString(R.string.tools_ctrl_clone_empty)
                            )
                        } else {
                            _cloneTemplateRecords.value = specs
                            _lastOperationResult.value = WriteOperationResult(
                                success = true,
                                message = context.getString(R.string.tools_ctrl_clone_captured, specs.size)
                            )
                        }
                    } else {
                        val res = TagLowLevelEngine.writeNdefMessage(tag, template, verifyAfterWrite = verify, context = context)
                        _lastOperationResult.value = res
                        if (res.success) {
                            _cloneCount.value += 1
                            if (mode == ToolsOperationMode.CLONE_ONCE) {
                                _cloneTemplateRecords.value = emptyList()
                                _activeOperation.value = ToolsOperationMode.INSPECT
                            }
                        }
                    }
                }
                ToolsOperationMode.WIPE -> {
                    val res = TagLowLevelEngine.wipeTag(tag, verifyAfterWrite = verify, context = context)
                    _lastOperationResult.value = res
                    if (res.success) _activeOperation.value = ToolsOperationMode.INSPECT
                }
                ToolsOperationMode.FORMAT -> {
                    val res = TagLowLevelEngine.formatTag(tag, context = context)
                    _lastOperationResult.value = res
                    if (res.success) _activeOperation.value = ToolsOperationMode.INSPECT
                }
                ToolsOperationMode.LOCK -> {
                    val res = TagLowLevelEngine.lockTagPermanently(tag, context = context)
                    _lastOperationResult.value = res
                    if (res.success) _activeOperation.value = ToolsOperationMode.INSPECT
                }
                ToolsOperationMode.SET_PASSWORD -> {
                    val scan = ChipInspector.inspectTag(tag, context = context)
                    val pwdBytes = parsePassword4Bytes(_pendingPassword.value.pwdHexOrAscii)
                    val res = if (pwdBytes == null) {
                        WriteOperationResult(success = false, message = context.getString(R.string.tools_ctrl_pwd_4b_hint))
                    } else {
                        val writeRes = TagLowLevelEngine.setNtagPassword(
                            tag = tag,
                            family = scan.chipFamily,
                            pwd4Bytes = pwdBytes,
                            protectFromPage = _pendingPassword.value.protectFromPage,
                            context = context
                        )
                        if (writeRes.success && _autoSaveToVault.value) {
                            passwordVault.savePassword(
                                uidHex = scan.uidHex,
                                label = "${scan.chipDisplayName} (${scan.uidHex.take(6)})",
                                chipName = scan.chipDisplayName,
                                passwordHex = NdefCodec.bytesToHex(pwdBytes)
                            )
                            writeRes.copy(message = context.getString(R.string.tools_ctrl_pwd_saved_vault, writeRes.message))
                        } else {
                            writeRes
                        }
                    }
                    _lastOperationResult.value = res
                    if (res.success) _activeOperation.value = ToolsOperationMode.INSPECT
                }
                ToolsOperationMode.REMOVE_PASSWORD -> {
                    val scan = ChipInspector.inspectTag(tag, context = context)
                    val manualBytes = parsePassword4Bytes(_pendingPassword.value.pwdHexOrAscii)
                    val vaultBytes = passwordVault.findByUid(scan.uidHex)?.let { NdefCodec.hexToBytes(it.passwordHex) }
                    val pwdBytes = manualBytes ?: vaultBytes
                    val res = if (pwdBytes == null) {
                        WriteOperationResult(success = false, message = context.getString(R.string.tools_ctrl_pwd_current_hint))
                    } else {
                        val remRes = TagLowLevelEngine.removeNtagPassword(tag, scan.chipFamily, pwdBytes, context = context)
                        if (remRes.success) {
                            passwordVault.findByUid(scan.uidHex)?.let { passwordVault.removeEntry(it.id) }
                        }
                        remRes
                    }
                    _lastOperationResult.value = res
                    if (res.success) _activeOperation.value = ToolsOperationMode.INSPECT
                }
                ToolsOperationMode.DUMP_READ -> {
                    val scan = ChipInspector.inspectTag(tag, context = context)
                    val vaultPwd = passwordVault.findByUid(scan.uidHex)?.let { NdefCodec.hexToBytes(it.passwordHex) }
                    val dump = TagLowLevelEngine.readMemoryDump(tag, unlockPwd4Bytes = vaultPwd, context = context)
                    _lastDump.value = dump
                    _lastOperationResult.value = WriteOperationResult(
                        success = dump.success,
                        bytesWritten = dump.rawDump.size,
                        message = if (dump.success) {
                            context.getString(R.string.tools_ctrl_dump_read_ok, dump.pages.size, dump.rawDump.size)
                        } else {
                            dump.error ?: context.getString(R.string.tools_ctrl_dump_read_err)
                        }
                    )
                    _activeOperation.value = ToolsOperationMode.INSPECT
                }
                ToolsOperationMode.DUMP_WRITE -> {
                    val scan = ChipInspector.inspectTag(tag, context = context)
                    val vaultPwd = passwordVault.findByUid(scan.uidHex)?.let { NdefCodec.hexToBytes(it.passwordHex) }
                    val bin = _pendingDumpToWrite.value
                    val res = if (bin == null) {
                        WriteOperationResult(success = false, message = context.getString(R.string.tools_ctrl_no_bin))
                    } else {
                        TagLowLevelEngine.writeMemoryDump(tag, bin, unlockPwd4Bytes = vaultPwd, verifyAfterWrite = verify, context = context)
                    }
                    _lastOperationResult.value = res
                    if (res.success) _activeOperation.value = ToolsOperationMode.INSPECT
                }
                ToolsOperationMode.RAW_COMMAND -> {
                    val hex = _pendingRawCommandHex.value
                    val ioClass = _pendingRawIoClass.value
                    val commands = NdefCodec.parseHexCommandSequence(hex)
                    if (commands.isEmpty()) {
                        val entry = RawConsoleEntry(
                            timestampMs = System.currentTimeMillis(),
                            commandHex = hex.trim(),
                            responseHex = context.getString(R.string.tools_ctrl_hex_invalid),
                            isError = true,
                            ioClassLabel = ioClass.label
                        )
                        _rawConsoleHistory.value = (listOf(entry) + _rawConsoleHistory.value).take(50)
                        _lastOperationResult.value = WriteOperationResult(success = false, message = entry.responseHex)
                    } else {
                        val now = System.currentTimeMillis()
                        val stepResults = TagLowLevelEngine.sendRawCommandSequence(tag, commands, ioClass = ioClass, context = context)
                        val batchEntries = stepResults.map { (cmd, res) ->
                            res.fold(
                                onSuccess = { resp ->
                                    RawConsoleEntry(
                                        timestampMs = now,
                                        commandHex = NdefCodec.bytesToHex(cmd),
                                        responseHex = NdefCodec.bytesToHex(resp),
                                        isError = false,
                                        ioClassLabel = ioClass.label
                                    )
                                },
                                onFailure = { err ->
                                    RawConsoleEntry(
                                        timestampMs = now,
                                        commandHex = NdefCodec.bytesToHex(cmd),
                                        responseHex = err.message ?: context.getString(R.string.tools_raw_error),
                                        isError = true,
                                        ioClassLabel = ioClass.label
                                    )
                                }
                            )
                        }
                        _rawConsoleHistory.value = (batchEntries + _rawConsoleHistory.value).take(50)
                        val lastEntry = batchEntries.lastOrNull()
                        val hasError = batchEntries.any { it.isError }
                        _lastOperationResult.value = WriteOperationResult(
                            success = !hasError,
                            message = when {
                                lastEntry == null -> context.getString(R.string.tools_raw_no_response)
                                hasError -> lastEntry.responseHex
                                batchEntries.size > 1 -> context.getString(R.string.tools_raw_batch_ok, batchEntries.size, lastEntry.responseHex)
                                else -> "RX: ${lastEntry.responseHex}"
                            }
                        )
                    }
                    _activeOperation.value = ToolsOperationMode.INSPECT
                }
            }
        } catch (t: Throwable) {
            NfcBridgeLog.logError("ToolsNfc", "handleLocalTag error", t)
            _lastOperationResult.value = WriteOperationResult(
                success = false,
                message = t.message ?: "NFC operation failed"
            )
        } finally {
            _isBusy.value = false
        }
    }

    fun parsePassword4Bytes(input: String): ByteArray? {
        val trimmed = input.trim()
        val hexClean = trimmed.replace(" ", "").replace(":", "")
        if (hexClean.length == 8 && hexClean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            return NdefCodec.hexToBytes(hexClean)
        }
        val ascii = trimmed.toByteArray(Charsets.UTF_8)
        return if (ascii.size == 4) ascii else null
    }

    companion object {
        private const val KEY_SYNC_ENABLED = "tools_sync_mode_enabled"
        private const val KEY_VERIFY_AFTER_WRITE = "tools_verify_after_write"
        private const val KEY_HISTORY_LIMIT = "tools_history_limit"
        private const val KEY_AUTO_SAVE_VAULT = "tools_auto_save_vault"
        private const val KEY_CONFIRM_DANGEROUS = "tools_confirm_dangerous"
        private const val KEY_SAVED_RAW_COMMANDS = "tools_saved_raw_commands"
    }
}
