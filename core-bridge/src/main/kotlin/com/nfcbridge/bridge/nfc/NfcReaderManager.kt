package com.nfcbridge.bridge.nfc

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareUltralight
import android.nfc.tech.NfcA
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
 * Gestor del lector de hardware NFC con ReaderMode exclusivo de baja latencia.
 */
class NfcReaderManager(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    private val _events = MutableSharedFlow<NfcTagEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<NfcTagEvent> = _events.asSharedFlow()

    private val tagMutex = Mutex()
    private var activeTag: Tag? = null
    private var activeNfcA: NfcA? = null
    private var activeIsoDep: IsoDep? = null
    private var currentAdapter: NfcAdapter? = null
    private var activeActivityRef: WeakReference<Activity>? = null
    private var isReaderActive: Boolean = false
    @Volatile
    private var isPassiveIgnoreMode: Boolean = false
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
                if (!isPassiveIgnoreMode) {
                    scope.launch { onTagDiscovered(tag) }
                }
            }, readerFlags, options)
        } catch (_: Exception) {
            isReaderActive = false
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

            // Deduplicación estricta: Si es exactamente la misma tarjeta física y sigue conectada,
            // no redisparamos vibración, sonido ni reinicio de animación.
            val currentStillConnected = (activeIsoDep?.isConnected == true) || (activeNfcA?.isConnected == true)
            if (newUidHex == activeUidHex && activeTag != null && currentStillConnected) {
                return
            }

            // Nueva tarjeta física presentada: resetear sesión anterior de forma limpia
            resetActiveTagInternal()
            activeTag = tag
            activeUidHex = newUidHex

            var techMask: Short = 0
            val techList = tag.techList

            for (tech in techList) {
                when (tech) {
                    NfcA::class.java.name -> techMask = (techMask.toInt() or TechnologyFlags.NFC_A.toInt()).toShort()
                    IsoDep::class.java.name -> techMask = (techMask.toInt() or TechnologyFlags.ISO_DEP.toInt()).toShort()
                    MifareUltralight::class.java.name -> techMask = (techMask.toInt() or TechnologyFlags.MIFARE_ULTRALIGHT.toInt()).toShort()
                }
            }

            var atqa: Short = 0
            var sak: Byte = 0
            var historicalBytes = ByteArray(0)

            // 1. Obtener ATQA y SAK de NfcA si está disponible
            val nfcA = NfcA.get(tag)
            if (nfcA != null) {
                try {
                    atqa = ByteBufferToShort(nfcA.atqa)
                    sak = nfcA.sak.toByte()
                } catch (_: Exception) {}
            }

            // 2. Priorizar conexión IsoDep (tarjetas de crédito, débito, transporte, DNIe, smartcards y APDU)
            val isoDep = IsoDep.get(tag)
            if (isoDep != null) {
                try {
                    isoDep.connect()
                    isoDep.timeout = 2000
                    activeIsoDep = isoDep
                    historicalBytes = isoDep.historicalBytes ?: ByteArray(0)
                } catch (_: Exception) {
                    // Fallback a NfcA si falla conexión IsoDep
                }
            }

            // 3. Si no es IsoDep o falló la conexión IsoDep, conectar NfcA directo (Mifare Classic, Ultralight, NTAG)
            if (activeIsoDep == null && nfcA != null) {
                try {
                    nfcA.connect()
                    nfcA.timeout = 1000
                    activeNfcA = nfcA
                } catch (_: Exception) {
                    // Fallback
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

            // 4. Monitorear presencia física continua (isPresent a través de isConnected)
            // SIN usar nfc.ignore(), para no desconectar el chip mientras siga apoyado.
            val hasConnectedTech = activeIsoDep != null || activeNfcA != null
            if (hasConnectedTech) {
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
                        (activeIsoDep?.isConnected == true) || (activeNfcA?.isConnected == true)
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
            val nfcA = activeNfcA
            val isoDep = activeIsoDep

            if (nfcA == null && isoDep == null) {
                return@withLock TransceiveResult.TagLost
            }

            try {
                if (nfcA != null && nfcA.isConnected) {
                    nfcA.timeout = timeoutMs
                    val response = nfcA.transceive(command)
                    return@withLock TransceiveResult.Success(response)
                } else if (isoDep != null && isoDep.isConnected) {
                    isoDep.timeout = timeoutMs
                    val response = isoDep.transceive(command)
                    return@withLock TransceiveResult.Success(response)
                } else {
                    resetActiveTagInternal()
                    _events.emit(NfcTagEvent.Detached)
                    return@withLock TransceiveResult.TagLost
                }
            } catch (e: TagLostException) {
                resetActiveTagInternal()
                _events.emit(NfcTagEvent.Detached)
                return@withLock TransceiveResult.TagLost
            } catch (e: IOException) {
                return@withLock TransceiveResult.Failure(e.message ?: "Transceive I/O error")
            } catch (e: Exception) {
                return@withLock TransceiveResult.Failure(e.message ?: "Unknown error")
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
        try { activeNfcA?.close() } catch (_: Exception) {}
        try { activeIsoDep?.close() } catch (_: Exception) {}
        activeNfcA = null
        activeIsoDep = null
        activeTag = null
    }

    private fun ByteBufferToShort(bytes: ByteArray?): Short {
        if (bytes == null || bytes.size < 2) return 0
        return (((bytes[0].toInt() and 0xFF) shl 8) or (bytes[1].toInt() and 0xFF)).toShort()
    }
}
