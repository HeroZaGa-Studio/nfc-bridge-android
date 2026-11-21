package com.nfcbridge.tools.viewmodel

import android.content.Context
import android.net.Uri
import android.nfc.NdefRecord
import android.nfc.Tag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nfcbridge.bridge.nfc.NfcReaderManager
import com.nfcbridge.protocol.toHexString
import com.nfcbridge.tools.chip.Ntag215Manager
import com.nfcbridge.tools.chip.NtagDump
import com.nfcbridge.tools.hce.BridgeHostApduService
import com.nfcbridge.tools.ndef.NdefCodec
import com.nfcbridge.tools.ndef.NdefReadResult
import com.nfcbridge.tools.tasks.NfcAutomationRule
import com.nfcbridge.tools.tasks.NfcTaskEngine
import com.nfcbridge.tools.tasks.TaskActionType
import com.nfcbridge.tools.tasks.TaskExecutionLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class WriteMode {
    IDLE,
    ARMED_NDEF,
    ARMED_NTAG215_BIN,
    ARMED_ERASE
}

data class SavedBinDump(
    val fileName: String,
    val sizeBytes: Int,
    val lastModifiedMs: Long
)

data class ToolsUiState(
    val lastReadUid: String? = null,
    val lastReadTechs: List<String> = emptyList(),
    val lastNdefResult: NdefReadResult? = null,
    val lastNtagDump: NtagDump? = null,
    val isReadingChip: Boolean = false,
    val writeMode: WriteMode = WriteMode.IDLE,
    val pendingWriteRecords: List<NdefRecord> = emptyList(),
    val pendingWriteRecordDescriptions: List<String> = emptyList(),
    val loadedBinForWrite: ByteArray? = null,
    val loadedBinName: String? = null,
    val savedLocalDumps: List<SavedBinDump> = emptyList(),
    val isHceEnabled: Boolean = false,
    val hcePayload: String = "https://github.com/HectorZaGa/nfc-bridge-android",
    val hceHits: Int = 0,
    val automationRules: List<NfcAutomationRule> = emptyList(),
    val executionLogs: List<TaskExecutionLog> = emptyList(),
    val lastOperationMessage: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ToolsUiState) return false
        return lastReadUid == other.lastReadUid &&
            lastReadTechs == other.lastReadTechs &&
            lastNdefResult == other.lastNdefResult &&
            lastNtagDump == other.lastNtagDump &&
            isReadingChip == other.isReadingChip &&
            writeMode == other.writeMode &&
            pendingWriteRecordDescriptions == other.pendingWriteRecordDescriptions &&
            loadedBinName == other.loadedBinName &&
            savedLocalDumps == other.savedLocalDumps &&
            isHceEnabled == other.isHceEnabled &&
            hcePayload == other.hcePayload &&
            hceHits == other.hceHits &&
            automationRules == other.automationRules &&
            executionLogs == other.executionLogs &&
            lastOperationMessage == other.lastOperationMessage
    }

    override fun hashCode(): Int = lastReadUid.hashCode()
}

/**
 * UDF ViewModel powering the 4 local NFC Tools tabs (Leer, Escribir, Otro, Tareas)
 * and `.bin` dump collection management.
 */
class ToolsViewModel(
    context: Context,
    private val nfcReaderManager: NfcReaderManager
) : ViewModel() {

    private val appContext = context.applicationContext
    private val taskEngine = NfcTaskEngine(appContext)
    private val dumpsDir = File(appContext.filesDir, "nfc_dumps").apply { mkdirs() }

    private val _uiState = MutableStateFlow(
        ToolsUiState(
            savedLocalDumps = loadSavedDumps(),
            isHceEnabled = BridgeHostApduService.isEnabled.value,
            hcePayload = BridgeHostApduService.emulatedPayload.value,
            hceHits = BridgeHostApduService.apduHits.value,
            automationRules = taskEngine.loadRules()
        )
    )
    val uiState: StateFlow<ToolsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var bridgeMasterActive: Boolean = true
    private var toggleBridgeCallback: (() -> Unit)? = null

    init {
        observeHceFlows()
        observeActiveTag()
    }

    fun syncBridgeMasterState(isBridgeMasterEnabled: Boolean, onToggleBridge: () -> Unit) {
        bridgeMasterActive = isBridgeMasterEnabled
        toggleBridgeCallback = onToggleBridge
    }

    private fun observeHceFlows() {
        viewModelScope.launch {
            BridgeHostApduService.isEnabled.collect { enabled ->
                _uiState.update { it.copy(isHceEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            BridgeHostApduService.apduHits.collect { hits ->
                _uiState.update { it.copy(hceHits = hits) }
            }
        }
    }

    private fun observeActiveTag() {
        viewModelScope.launch {
            nfcReaderManager.activeTag.collect { tag ->
                if (tag == null) return@collect
                // Only process locally when Master PC Bridge is OFF or an explicit Write/Erase is armed
                if (bridgeMasterActive && _uiState.value.writeMode == WriteMode.IDLE) {
                    return@collect
                }
                handleLocalTagTap(tag)
            }
        }
    }

    private suspend fun handleLocalTagTap(tag: Tag) {
        val uidHex = tag.id?.toHexString(":") ?: "00:00:00:00"
        val currentMode = _uiState.value.writeMode

        when (currentMode) {
            WriteMode.ARMED_NDEF -> {
                val records = _uiState.value.pendingWriteRecords
                val result = NdefCodec.writeToTag(tag, records)
                _uiState.update { it.copy(writeMode = WriteMode.IDLE) }
                if (result.isSuccess) {
                    emitInfo("NDEF escrito correctamente (${result.getOrThrow()} bytes) en $uidHex")
                } else {
                    emitInfo("Error al escribir NDEF: ${result.exceptionOrNull()?.message}")
                }
            }

            WriteMode.ARMED_NTAG215_BIN -> {
                val bin = _uiState.value.loadedBinForWrite
                if (bin != null) {
                    val result = Ntag215Manager.writeUserMemory(tag, bin)
                    _uiState.update { it.copy(writeMode = WriteMode.IDLE) }
                    if (result.isSuccess) {
                        emitInfo("Escritas ${result.getOrThrow()} páginas de usuario en NTAG215 ($uidHex)")
                    } else {
                        emitInfo("Error al escribir .bin: ${result.exceptionOrNull()?.message}")
                    }
                }
            }

            WriteMode.ARMED_ERASE -> {
                val result = NdefCodec.eraseTag(tag)
                _uiState.update { it.copy(writeMode = WriteMode.IDLE) }
                if (result.isSuccess) {
                    emitInfo("Etiqueta $uidHex formateada / borrada correctamente")
                } else {
                    emitInfo("Error al borrar etiqueta: ${result.exceptionOrNull()?.message}")
                }
            }

            WriteMode.IDLE -> {
                inspectTagNow(tag)
            }
        }
    }

    /**
     * Reads both NDEF records and full 135-page NTAG215 hex memory from the attached tag.
     */
    fun readCurrentTagFull() {
        val tag = nfcReaderManager.activeTag.value
        if (tag == null) {
            emitInfo("Acerca una etiqueta NFC al lector para leer su memoria")
            return
        }
        viewModelScope.launch { inspectTagNow(tag) }
    }

    private suspend fun inspectTagNow(tag: Tag) {
        _uiState.update { it.copy(isReadingChip = true) }
        val uidHex = tag.id?.toHexString(":") ?: "00:00:00:00"
        val techs = tag.techList.map { it.substringAfterLast('.') }

        val ndefResult = NdefCodec.readFromTag(tag).getOrNull()
        val ntagDump = Ntag215Manager.readFullDump(tag).getOrNull()

        val logs = taskEngine.executeMatchingRules(
            rules = _uiState.value.automationRules,
            tagUid = uidHex,
            records = ndefResult?.records.orEmpty(),
            onToggleBridgeRequested = { toggleBridgeCallback?.invoke() }
        )

        _uiState.update { state ->
            state.copy(
                lastReadUid = uidHex,
                lastReadTechs = techs,
                lastNdefResult = ndefResult,
                lastNtagDump = ntagDump,
                isReadingChip = false,
                executionLogs = (logs + state.executionLogs).take(30),
                lastOperationMessage = buildString {
                    append("Leído UID $uidHex")
                    if (ntagDump != null) append(" • ${ntagDump.rawBytes.size} B (páginas 0-134)")
                }
            )
        }

        if (ntagDump != null) {
            saveDumpInternally(ntagDump)
        }
        if (logs.isNotEmpty()) {
            emitInfo("Ejecutada tarea: ${logs.first().ruleName}")
        }
    }

    fun addPendingTextRecord(text: String, language: String) {
        if (text.isBlank()) return
        val rec = NdefCodec.buildTextRecord(text.trim(), language.ifBlank { "es" })
        appendPendingRecord(rec, "Texto [$language]: ${text.trim()}")
    }

    fun addPendingUriRecord(uri: String) {
        if (uri.isBlank()) return
        val rec = NdefCodec.buildUriRecord(uri.trim())
        appendPendingRecord(rec, "URL: ${uri.trim()}")
    }

    fun addPendingWifiRecord(ssid: String, password: String) {
        if (ssid.isBlank()) return
        val rec = NdefCodec.buildWifiRecord(ssid.trim(), password)
        appendPendingRecord(rec, "Wi-Fi: ${ssid.trim()}")
    }

    fun addPendingAppRecord(packageName: String) {
        if (packageName.isBlank()) return
        val rec = NdefCodec.buildAppRecord(packageName.trim())
        appendPendingRecord(rec, "App: ${packageName.trim()}")
    }

    fun removePendingRecord(index: Int) {
        _uiState.update { state ->
            if (index !in state.pendingWriteRecords.indices) return@update state
            state.copy(
                pendingWriteRecords = state.pendingWriteRecords.filterIndexed { i, _ -> i != index },
                pendingWriteRecordDescriptions = state.pendingWriteRecordDescriptions.filterIndexed { i, _ -> i != index }
            )
        }
    }

    fun clearPendingRecords() {
        _uiState.update {
            it.copy(
                pendingWriteRecords = emptyList(),
                pendingWriteRecordDescriptions = emptyList(),
                writeMode = WriteMode.IDLE
            )
        }
    }

    fun armWriteNdef() {
        if (_uiState.value.pendingWriteRecords.isEmpty()) {
            emitInfo("Agrega al menos un registro NDEF antes de escribir")
            return
        }
        _uiState.update { it.copy(writeMode = WriteMode.ARMED_NDEF) }
        emitInfo("Modo escritura armado: acerca la etiqueta NFC")
    }

    fun armWriteLoadedBin() {
        if (_uiState.value.loadedBinForWrite == null) {
            emitInfo("Importa primero un archivo .bin de 540 bytes")
            return
        }
        _uiState.update { it.copy(writeMode = WriteMode.ARMED_NTAG215_BIN) }
        emitInfo("Escritura NTAG215 lista: acerca un chip NTAG215")
    }

    fun armEraseTag() {
        _uiState.update { it.copy(writeMode = WriteMode.ARMED_ERASE) }
        emitInfo("Acerca una etiqueta para formatear/borrar NDEF")
    }

    fun cancelArmedOperation() {
        _uiState.update { it.copy(writeMode = WriteMode.IDLE) }
    }

    fun exportLastDumpToUri(uri: Uri) {
        val dump = _uiState.value.lastNtagDump
        if (dump == null) {
            emitInfo("Lee primero un chip NTAG215 para exportar .bin")
            return
        }
        viewModelScope.launch {
            val result = Ntag215Manager.exportBinToUri(appContext, uri, dump.rawBytes)
            if (result.isSuccess) {
                emitInfo("Volcado exportado (${result.getOrThrow()} bytes)")
            } else {
                emitInfo("Error al exportar .bin: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun importBinFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = Ntag215Manager.importBinFromUri(appContext, uri)
            if (result.isSuccess) {
                val bytes = result.getOrThrow()
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "import_${bytes.size}B.bin"
                val parsed = Ntag215Manager.parseDump("BIN-IMPORT", bytes)
                _uiState.update {
                    it.copy(
                        loadedBinForWrite = bytes,
                        loadedBinName = name,
                        lastNtagDump = parsed
                    )
                }
                emitInfo("Archivo $name cargado (${bytes.size} bytes)")
            } else {
                emitInfo("Error al importar .bin: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun loadSavedDumpForInspection(dumpMeta: SavedBinDump) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = File(dumpsDir, dumpMeta.fileName)
            if (!file.exists()) return@launch
            val bytes = file.readBytes()
            val uid = dumpMeta.fileName.removePrefix("ntag_").removeSuffix(".bin").replace("_", ":")
            val parsed = Ntag215Manager.parseDump(uid, bytes)
            _uiState.update {
                it.copy(
                    lastNtagDump = parsed,
                    loadedBinForWrite = bytes,
                    loadedBinName = dumpMeta.fileName
                )
            }
            emitInfo("Cargado volcado ${dumpMeta.fileName} (${bytes.size} B)")
        }
    }

    fun deleteSavedDump(fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            File(dumpsDir, fileName).delete()
            _uiState.update { it.copy(savedLocalDumps = loadSavedDumps()) }
        }
    }

    fun setHceConfig(enabled: Boolean, payload: String) {
        BridgeHostApduService.configure(enabled = enabled, payload = payload)
        _uiState.update { it.copy(isHceEnabled = enabled, hcePayload = payload) }
        emitInfo(if (enabled) "Emulación HCE Tipo 4 activada" else "Emulación HCE desactivada")
    }

    fun addAutomationRule(
        name: String,
        triggerUid: String,
        actionType: TaskActionType,
        payload: String
    ) {
        if (name.isBlank()) return
        val newRule = NfcAutomationRule(
            name = name.trim(),
            triggerUid = triggerUid.trim(),
            actionType = actionType,
            actionPayload = payload.trim()
        )
        val updated = listOf(newRule) + _uiState.value.automationRules
        taskEngine.saveRules(updated)
        _uiState.update { it.copy(automationRules = updated) }
        emitInfo("Regla \"${newRule.name}\" guardada")
    }

    fun toggleAutomationRule(ruleId: String) {
        val updated = _uiState.value.automationRules.map { rule ->
            if (rule.id == ruleId) rule.copy(enabled = !rule.enabled) else rule
        }
        taskEngine.saveRules(updated)
        _uiState.update { it.copy(automationRules = updated) }
    }

    fun deleteAutomationRule(ruleId: String) {
        val updated = _uiState.value.automationRules.filterNot { it.id == ruleId }
        taskEngine.saveRules(updated)
        _uiState.update { it.copy(automationRules = updated) }
    }

    private fun appendPendingRecord(record: NdefRecord, label: String) {
        _uiState.update { state ->
            state.copy(
                pendingWriteRecords = state.pendingWriteRecords + record,
                pendingWriteRecordDescriptions = state.pendingWriteRecordDescriptions + label
            )
        }
    }

    private suspend fun saveDumpInternally(dump: NtagDump) = withContext(Dispatchers.IO) {
        val safeUid = dump.uidHex.replace(":", "_").take(24)
        val file = File(dumpsDir, "ntag_${safeUid}.bin")
        runCatching { file.writeBytes(dump.rawBytes) }
        _uiState.update { it.copy(savedLocalDumps = loadSavedDumps()) }
    }

    private fun loadSavedDumps(): List<SavedBinDump> {
        val files = dumpsDir.listFiles { f -> f.extension.equals("bin", ignoreCase = true) }
            ?: return emptyList()
        return files.sortedByDescending { it.lastModified() }.map { f ->
            SavedBinDump(
                fileName = f.name,
                sizeBytes = f.length().toInt(),
                lastModifiedMs = f.lastModified()
            )
        }
    }

    private fun emitInfo(text: String) {
        _uiState.update { it.copy(lastOperationMessage = text) }
        _messages.tryEmit(text)
    }

    class Factory(
        private val context: Context,
        private val nfcReaderManager: NfcReaderManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ToolsViewModel(context, nfcReaderManager) as T
        }
    }
}
