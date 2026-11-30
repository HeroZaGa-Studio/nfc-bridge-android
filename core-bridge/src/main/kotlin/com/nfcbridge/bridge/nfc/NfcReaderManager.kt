package com.nfcbridge.bridge.nfc

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import android.nfc.tech.TagTechnology
import android.os.Bundle
import com.nfcbridge.protocol.model.TagInfo
import com.nfcbridge.protocol.model.TechnologyFlags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.lang.ref.WeakReference

/**
 * Gestor del lector de hardware NFC con ReaderMode exclusivo de baja latencia
 * para tecnologías IsoDep, NfcA, NfcB, NfcF (FeliCa) y NfcV (ISO 15693).
 */
class NfcReaderManager(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    private val _events = MutableSharedFlow<NfcTagEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<NfcTagEvent> = _events.asSharedFlow()

    private val _antennaProbeHits = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val antennaProbeHits: SharedFlow<String> = _antennaProbeHits.asSharedFlow()

    private val tagMutex = Mutex()
    private var activeTag: Tag? = null
    private var activeTech: TagTechnology? = null
    private var currentAdapter: NfcAdapter? = null
    private var activeActivityRef: WeakReference<Activity>? = null
    private var isReaderActive: Boolean = false

    @Volatile
    private var isPassiveIgnoreMode: Boolean = false

    @Volatile
    var isAntennaProbeActive: Boolean = false

    @Volatile
    var localDirectMode: Boolean = false

    private var activeUidHex: String? = null
    private var presenceJob: Job? = null

    /**
     * Banderas optimizadas para lectura de hardware pura sin interrupción de sonidos ni chequeo NDEF del SO.
     */
    private val readerFlags: Int = NfcAdapter.FLAG_READER_NFC_A or
        NfcAdapter.FLAG_READER_NFC_B or
        NfcAdapter.FLAG_READER_NFC_F or
        NfcAdapter.FLAG_READER_NFC_V or
        NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS or
        NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK

    /**
     * Habilita el modo lector exclusivo sobre la Activity.
     * Con `passiveIgnore = true` absorbe silenciosamente el campo NFC mientras la app está abierta
     * pero desconectada o pausada, evitando que Android muestre avisos del sistema.
     */
    fun enableReaderMode(activity: Activity, nfcAdapter: NfcAdapter?, passiveIgnore: Boolean = false) {
        if (nfcAdapter == null || !nfcAdapter.isEnabled) return
        if (isReaderActive &&
            isPassiveIgnoreMode == passiveIgnore &&
            currentAdapter === nfcAdapter &&
            activeActivityRef?.get() === activity
        ) {
            return
        }
        if (isReaderActive && isPassiveIgnoreMode != passiveIgnore) {
            disableReaderMode(activity, nfcAdapter)
        }
        this.currentAdapter = nfcAdapter
        this.activeActivityRef = WeakReference(activity)
        this.isPassiveIgnoreMode = passiveIgnore
        this.isReaderActive = true

        val options = Bundle().apply {
            putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 250)
        }

        try {
            nfcAdapter.enableReaderMode(activity, { tag ->
                val uidHex = tag.id.joinToString("") { "%02X".format(it) }
                if (isAntennaProbeActive) {
                    _antennaProbeHits.tryEmit(uidHex)
                    return@enableReaderMode
                }
                if (!isPassiveIgnoreMode) {
                    scope.launch { onTagDiscovered(tag) }
                }
            }, readerFlags, options)
            com.nfcbridge.ui.settings.NfcBridgeLog.log("NFC", "enableReaderMode passiveIgnore=$passiveIgnore local=$localDirectMode")
        } catch (e: Exception) {
            isReaderActive = false
            com.nfcbridge.ui.settings.NfcBridgeLog.logError("NFC", "enableReaderMode failed", e)
        }
    }

    /**
     * Deshabilita el modo lector al pausar, desconectar o destruir la Activity.
     */
    fun disableReaderMode(activity: Activity, nfcAdapter: NfcAdapter?) {
        if (!isReaderActive && activeTag == null) return
        isReaderActive = false
        isPassiveIgnoreMode = false
        activeActivityRef = null
        try {
            nfcAdapter?.disableReaderMode(activity)
        } catch (_: Exception) {}
        currentAdapter = null
        scope.launch { resetActiveTag() }
    }

    /**
     * Procesa una etiqueta NFC detectada y extrae su información técnica.
     */
    suspend fun onTagDiscovered(tag: Tag) {
        tagMutex.withLock {
            val newUidHex = tag.id.joinToString("") { "%02X".format(it) }
            val localOnly = localDirectMode

            if (!localOnly) {
                val currentStillConnected = try {
                    activeTech?.isConnected == true
                } catch (_: Exception) {
                    false
                }
                if (newUidHex == activeUidHex && activeTag != null && currentStillConnected) {
                    return
                }
            }

            resetActiveTagInternal()
            activeTag = tag
            activeUidHex = newUidHex

            var techMask: Short = 0
            for (tech in tag.techList) {
                val flag = when (tech) {
                    NfcA::class.java.name -> TechnologyFlags.NFC_A
                    NfcB::class.java.name -> TechnologyFlags.NFC_B
                    IsoDep::class.java.name -> TechnologyFlags.ISO_DEP
                    NfcF::class.java.name -> TechnologyFlags.NFC_F
                    NfcV::class.java.name -> TechnologyFlags.NFC_V
                    MifareClassic::class.java.name -> TechnologyFlags.MIFARE_CLASSIC
                    MifareUltralight::class.java.name -> TechnologyFlags.MIFARE_ULTRALIGHT
                    else -> 0.toShort()
                }
                techMask = (techMask.toInt() or flag.toInt()).toShort()
            }

            var atqa: Short = 0
            var sak: Byte = 0
            var historicalBytes = ByteArray(0)

            val nfcA = NfcA.get(tag)
            if (nfcA != null) {
                try {
                    atqa = bytesToShort(nfcA.atqa)
                    sak = nfcA.sak.toByte()
                } catch (_: Exception) {}
            }

            if (localOnly) {
                // En modo Tools local no retenemos TagTechnology abierto para que
                // Inspector / Ndef / Mifare puedan abrir y cerrar sin conflicto.
                IsoDep.get(tag)?.let { iso ->
                    historicalBytes = iso.historicalBytes ?: iso.hiLayerResponse ?: ByteArray(0)
                }
                if (historicalBytes.isEmpty()) {
                    NfcF.get(tag)?.let { felica ->
                        val sys = felica.systemCode ?: ByteArray(0)
                        val pmm = felica.manufacturer ?: ByteArray(0)
                        historicalBytes = sys + pmm
                    }
                }
                val tagInfo = TagInfo(
                    uid = tag.id,
                    technologyMask = techMask,
                    atqa = atqa,
                    sak = sak,
                    historicalBytes = historicalBytes
                )
                _events.emit(NfcTagEvent.Attached(tag, tagInfo))
                return
            }

            // Conectar priorizando IsoDep -> NfcA -> NfcB -> NfcF -> NfcV
            val isoDep = IsoDep.get(tag)
            if (isoDep != null) {
                try {
                    isoDep.connect()
                    isoDep.timeout = 2000
                    activeTech = isoDep
                    historicalBytes = isoDep.historicalBytes ?: isoDep.hiLayerResponse ?: ByteArray(0)
                } catch (_: Exception) {
                    try { isoDep.close() } catch (_: Exception) {}
                }
            }

            if (activeTech == null && nfcA != null) {
                try {
                    nfcA.connect()
                    nfcA.timeout = 1000
                    activeTech = nfcA
                } catch (_: Exception) {
                    try { nfcA.close() } catch (_: Exception) {}
                }
            }

            if (activeTech == null) {
                val nfcB = NfcB.get(tag)
                if (nfcB != null) {
                    try {
                        nfcB.connect()
                        activeTech = nfcB
                        if (historicalBytes.isEmpty()) {
                            historicalBytes = nfcB.applicationData ?: ByteArray(0)
                        }
                    } catch (_: Exception) {
                        try { nfcB.close() } catch (_: Exception) {}
                    }
                }
            }

            if (activeTech == null) {
                val nfcF = NfcF.get(tag)
                if (nfcF != null) {
                    try {
                        nfcF.connect()
                        nfcF.timeout = 1000
                        activeTech = nfcF
                        if (historicalBytes.isEmpty()) {
                            val sys = nfcF.systemCode ?: ByteArray(0)
                            val pmm = nfcF.manufacturer ?: ByteArray(0)
                            historicalBytes = sys + pmm
                        }
                    } catch (_: Exception) {
                        try { nfcF.close() } catch (_: Exception) {}
                    }
                }
            }

            if (activeTech == null) {
                val nfcV = NfcV.get(tag)
                if (nfcV != null) {
                    try {
                        nfcV.connect()
                        activeTech = nfcV
                        if (historicalBytes.isEmpty()) {
                            historicalBytes = byteArrayOf(nfcV.dsfId, nfcV.responseFlags)
                        }
                    } catch (_: Exception) {
                        try { nfcV.close() } catch (_: Exception) {}
                    }
                }
            }

            val tagInfo = TagInfo(
                uid = tag.id,
                technologyMask = techMask,
                atqa = atqa,
                sak = sak,
                historicalBytes = historicalBytes
            )

            _events.emit(NfcTagEvent.Attached(tag, tagInfo))

            if (activeTech != null) {
                startPresenceMonitorLocked(newUidHex)
            }
        }
    }

    private fun startPresenceMonitorLocked(monitoredUid: String) {
        presenceJob?.cancel()
        presenceJob = scope.launch {
            while (isActive) {
                delay(300L)
                var detached = false
                tagMutex.withLock {
                    if (activeTag == null || activeUidHex != monitoredUid) {
                        return@launch
                    }
                    val stillConnected = try {
                        activeTech?.isConnected == true
                    } catch (_: Exception) {
                        false
                    }
                    if (!stillConnected) {
                        resetActiveTagInternal()
                        detached = true
                    }
                }
                if (detached) {
                    _events.emit(NfcTagEvent.Detached)
                    break
                }
            }
        }
    }

    /**
     * Ejecuta una orden transceive directa hacia el chip NFC activo.
     */
    suspend fun transceive(command: ByteArray, timeoutMs: Int = 1000): TransceiveResult {
        return tagMutex.withLock {
            val tech = activeTech ?: return@withLock TransceiveResult.TagLost
            try {
                if (!tech.isConnected) {
                    resetActiveTagInternal()
                    _events.emit(NfcTagEvent.Detached)
                    return@withLock TransceiveResult.TagLost
                }
                val response = when (tech) {
                    is IsoDep -> {
                        tech.timeout = timeoutMs
                        tech.transceive(command)
                    }
                    is NfcA -> {
                        tech.timeout = timeoutMs
                        tech.transceive(command)
                    }
                    is NfcB -> tech.transceive(command)
                    is NfcF -> {
                        tech.timeout = timeoutMs
                        tech.transceive(command)
                    }
                    is NfcV -> tech.transceive(command)
                    else -> return@withLock TransceiveResult.Failure("Unsupported tag technology")
                }
                TransceiveResult.Success(response)
            } catch (e: TagLostException) {
                resetActiveTagInternal()
                _events.emit(NfcTagEvent.Detached)
                TransceiveResult.TagLost
            } catch (e: IOException) {
                TransceiveResult.Failure(e.message ?: "Transceive I/O error")
            } catch (e: Exception) {
                TransceiveResult.Failure(e.message ?: "Unknown error")
            }
        }
    }

    /**
     * Libera la conexión con la tarjeta activa.
     */
    suspend fun resetActiveTag() {
        var wasActive = false
        tagMutex.withLock {
            if (activeTag != null) {
                wasActive = true
            }
            resetActiveTagInternal()
        }
        if (wasActive) {
            _events.emit(NfcTagEvent.Detached)
        }
    }

    private fun resetActiveTagInternal() {
        presenceJob?.cancel()
        presenceJob = null
        activeUidHex = null
        try { activeTech?.close() } catch (_: Exception) {}
        activeTech = null
        activeTag = null
    }

    private fun bytesToShort(bytes: ByteArray?): Short {
        if (bytes == null || bytes.size < 2) return 0
        return (((bytes[0].toInt() and 0xFF) shl 8) or (bytes[1].toInt() and 0xFF)).toShort()
    }
}
