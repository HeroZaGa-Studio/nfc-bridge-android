package com.nfcbridge.tools.storage

import android.content.Context
import com.nfcbridge.tools.R
import com.nfcbridge.tools.model.NdefRecordSpec
import com.nfcbridge.tools.model.NdefRecordType
import com.nfcbridge.tools.model.TagProfile
import com.nfcbridge.tools.model.TagScanResult
import com.nfcbridge.ui.settings.NfcBridgeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

private val toolsJson = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Repositorio persistente del historial de lecturas NFC en Tools.
 */
class TagHistoryRepository(
    context: Context,
    private val ioScope: CoroutineScope? = null,
    private val maxEntriesProvider: () -> Int = { 200 }
) {
    private val file = File(context.filesDir, "tools_tag_history.json")
    private val lock = Any()
    private val fileLock = Any()
    private var mutatedBeforeLoad = false

    private val _history = MutableStateFlow(if (ioScope == null) loadFromDisk() else emptyList())
    val history: StateFlow<List<TagScanResult>> = _history.asStateFlow()

    init {
        ioScope?.launch(Dispatchers.IO) {
            val loaded = loadFromDisk()
            synchronized(lock) {
                if (!mutatedBeforeLoad && _history.value.isEmpty() && loaded.isNotEmpty()) {
                    _history.value = loaded
                }
            }
        }
    }

    fun addScan(scan: TagScanResult) {
        synchronized(lock) {
            mutatedBeforeLoad = true
            val limit = maxEntriesProvider().coerceIn(10, 1000)
            val updated = (listOf(scan) + _history.value).take(limit)
            _history.value = updated
            scheduleSave(updated)
        }
    }

    fun removeScan(id: String) {
        synchronized(lock) {
            mutatedBeforeLoad = true
            val updated = _history.value.filterNot { it.id == id }
            _history.value = updated
            scheduleSave(updated)
        }
    }

    fun clear() {
        synchronized(lock) {
            mutatedBeforeLoad = true
            _history.value = emptyList()
            scheduleSave(emptyList())
        }
    }

    fun exportJson(): String = toolsJson.encodeToString(_history.value)

    private fun scheduleSave(items: List<TagScanResult>) {
        if (ioScope != null) {
            ioScope.launch(Dispatchers.IO) { saveToDisk(items) }
        } else {
            saveToDisk(items)
        }
    }

    private fun loadFromDisk(): List<TagScanResult> {
        if (!file.exists()) return emptyList()
        return try {
            val raw = synchronized(fileLock) {
                if (!file.exists()) return emptyList()
                file.readText()
            }
            toolsJson.decodeFromString<List<TagScanResult>>(raw)
        } catch (e: Exception) {
            NfcBridgeLog.logError("TagHistoryRepo", "Failed to load tag history", e)
            emptyList()
        }
    }

    private fun saveToDisk(items: List<TagScanResult>) {
        try {
            val encoded = toolsJson.encodeToString(items)
            synchronized(fileLock) { file.writeText(encoded) }
        } catch (e: Exception) {
            NfcBridgeLog.logError("TagHistoryRepo", "Failed to save tag history", e)
        }
    }
}

/**
 * Repositorio persistente de perfiles de escritura NDEF + importación/exportación JSON y CSV por lotes.
 */
class WriteProfilesRepository(
    context: Context,
    private val ioScope: CoroutineScope? = null
) {
    private val appContext = context.applicationContext ?: context
    private val file = File(context.filesDir, "tools_write_profiles.json")
    private val lock = Any()
    private val fileLock = Any()
    private var mutatedBeforeLoad = false

    private val _profiles = MutableStateFlow(if (ioScope == null) loadFromDisk() else emptyList())
    val profiles: StateFlow<List<TagProfile>> = _profiles.asStateFlow()

    init {
        ioScope?.launch(Dispatchers.IO) {
            val loaded = loadFromDisk()
            synchronized(lock) {
                if (!mutatedBeforeLoad && _profiles.value.isEmpty() && loaded.isNotEmpty()) {
                    _profiles.value = loaded
                }
            }
        }
    }

    fun saveProfile(name: String, records: List<NdefRecordSpec>, notes: String = "", existingId: String? = null): TagProfile {
        synchronized(lock) {
            mutatedBeforeLoad = true
            val now = System.currentTimeMillis()
            val cur = _profiles.value.toMutableList()
            val prev = existingId?.let { id -> cur.find { it.id == id } }
            val defaultName = runCatching { appContext.getString(R.string.tools_profile_default_name) }
                .getOrDefault("NFC Profile")
            val saved = TagProfile(
                id = prev?.id ?: UUID.randomUUID().toString(),
                name = name.trim().ifBlank { defaultName },
                notes = notes.trim(),
                createdAtMs = prev?.createdAtMs ?: now,
                updatedAtMs = now,
                records = records
            )
            cur.removeAll { it.id == saved.id }
            cur.add(0, saved)
            _profiles.value = cur
            scheduleSave(cur)
            return saved
        }
    }

    fun deleteProfile(id: String) {
        synchronized(lock) {
            mutatedBeforeLoad = true
            val updated = _profiles.value.filterNot { it.id == id }
            _profiles.value = updated
            scheduleSave(updated)
        }
    }

    fun exportProfilesJson(): String = toolsJson.encodeToString(_profiles.value)

    fun importProfilesJson(rawJson: String): Int {
        val incoming = toolsJson.decodeFromString<List<TagProfile>>(rawJson)
        synchronized(lock) {
            mutatedBeforeLoad = true
            val existingById = _profiles.value.associateBy { it.id }.toMutableMap()
            var count = 0
            for (prof in incoming) {
                val clean = if (prof.id.isBlank()) prof.copy(id = UUID.randomUUID().toString()) else prof
                existingById[clean.id] = clean
                count++
            }
            val merged = existingById.values.sortedByDescending { it.updatedAtMs }
            _profiles.value = merged
            scheduleSave(merged)
            return count
        }
    }

    private fun scheduleSave(items: List<TagProfile>) {
        if (ioScope != null) {
            ioScope.launch(Dispatchers.IO) { saveToDisk(items) }
        } else {
            saveToDisk(items)
        }
    }

    private fun loadFromDisk(): List<TagProfile> {
        if (!file.exists()) return emptyList()
        return try {
            val raw = synchronized(fileLock) {
                if (!file.exists()) return emptyList()
                file.readText()
            }
            toolsJson.decodeFromString<List<TagProfile>>(raw)
        } catch (e: Exception) {
            NfcBridgeLog.logError("WriteProfilesRepo", "Failed to load write profiles", e)
            emptyList()
        }
    }

    private fun saveToDisk(items: List<TagProfile>) {
        try {
            val encoded = toolsJson.encodeToString(items)
            synchronized(fileLock) { file.writeText(encoded) }
        } catch (e: Exception) {
            NfcBridgeLog.logError("WriteProfilesRepo", "Failed to save write profiles", e)
        }
    }

    companion object {
        /**
         * Parsea un archivo CSV en lotes de escritura NDEF (una etiqueta por fila).
         * Soporta columnas estándar: `type,text,url,lang,ssid,password,auth,mac,name,phone,email,package,lat,lon`.
         */
        fun parseCsvToBatches(csvContent: String): List<List<NdefRecordSpec>> {
            val lines = csvContent
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .toList()
            if (lines.isEmpty()) return emptyList()

            val firstCols = splitCsvLine(lines.first()).map { it.trim().lowercase() }
            val hasHeader = firstCols.any {
                it in setOf("type", "tipo", "text", "url", "uri", "ssid", "phone", "email", "package")
            }

            val headers = if (hasHeader) firstCols else listOf("type", "text", "url")
            val dataLines = if (hasHeader) lines.drop(1) else lines

            return dataLines.mapNotNull { line ->
                val vals = splitCsvLine(line)
                if (vals.all { it.isBlank() }) return@mapNotNull null
                val row = headers.mapIndexed { idx, key ->
                    key to vals.getOrElse(idx) { "" }.trim()
                }.toMap()

                val rawType = (row["type"] ?: row["tipo"] ?: "").uppercase()
                val recType = when {
                    rawType == "URL" || rawType == "URI" || rawType == "LINK" -> NdefRecordType.URI
                    rawType == "TEXT" || rawType == "TEXTO" -> NdefRecordType.TEXT
                    rawType == "WIFI" || rawType == "WIFI_WSC" -> NdefRecordType.WIFI_WSC
                    rawType == "BT" || rawType == "BLUETOOTH" -> NdefRecordType.BLUETOOTH_OOB
                    rawType == "TEL" || rawType == "PHONE" -> NdefRecordType.PHONE
                    rawType == "EMAIL" || rawType == "MAIL" -> NdefRecordType.EMAIL
                    rawType == "APP" || rawType == "AAR" -> NdefRecordType.APPLICATION
                    rawType == "GEO" || rawType == "LOCATION" -> NdefRecordType.LOCATION
                    !row["url"].isNullOrBlank() || !row["uri"].isNullOrBlank() -> NdefRecordType.URI
                    !row["ssid"].isNullOrBlank() -> NdefRecordType.WIFI_WSC
                    else -> NdefRecordType.TEXT
                }

                val fields = buildMap {
                    row["text"]?.takeIf { it.isNotBlank() }?.let { put("text", it) }
                    (row["url"] ?: row["uri"])?.takeIf { it.isNotBlank() }?.let { put("url", it) }
                    row["lang"]?.takeIf { it.isNotBlank() }?.let { put("lang", it) }
                    row["ssid"]?.takeIf { it.isNotBlank() }?.let { put("ssid", it) }
                    row["password"]?.takeIf { it.isNotBlank() }?.let { put("password", it) }
                    row["auth"]?.takeIf { it.isNotBlank() }?.let { put("auth", it) }
                    row["mac"]?.takeIf { it.isNotBlank() }?.let { put("mac", it) }
                    row["name"]?.takeIf { it.isNotBlank() }?.let { put("name", it) }
                    row["phone"]?.takeIf { it.isNotBlank() }?.let { put("phone", it) }
                    row["email"]?.takeIf { it.isNotBlank() }?.let { put("to", it) }
                    row["package"]?.takeIf { it.isNotBlank() }?.let { put("package", it) }
                    row["lat"]?.takeIf { it.isNotBlank() }?.let { put("lat", it) }
                    row["lon"]?.takeIf { it.isNotBlank() }?.let { put("lon", it) }
                }

                listOf(NdefRecordSpec(id = UUID.randomUUID().toString(), type = recType, fields = fields))
            }
        }

        private fun splitCsvLine(line: String): List<String> {
            val result = mutableListOf<String>()
            val cur = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val c = line[i]
                when {
                    c == '"' -> {
                        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                            cur.append('"')
                            i++
                        } else {
                            inQuotes = !inQuotes
                        }
                    }
                    c == ',' && !inQuotes -> {
                        result.add(cur.toString())
                        cur.clear()
                    }
                    else -> cur.append(c)
                }
                i++
            }
            result.add(cur.toString())
            return result
        }
    }
}
