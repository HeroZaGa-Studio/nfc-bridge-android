package com.nfcbridge.bridge.nfc

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareUltralight
import android.nfc.tech.NfcA
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.nfcbridge.protocol.model.TagInfo
import com.nfcbridge.protocol.model.TechnologyFlags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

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
    private var presenceCheckJob: Job? = null
    private var currentAdapter: NfcAdapter? = null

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
     * Con EXTRA_READER_PRESENCE_CHECK_DELAY calibrado para detección instantánea de presencia y retiro.
     */
    fun enableReaderMode(activity: Activity, nfcAdapter: NfcAdapter?) {
        if (nfcAdapter == null || !nfcAdapter.isEnabled) return
        this.currentAdapter = nfcAdapter

        val options = Bundle().apply {
            putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 200)
        }

        nfcAdapter.enableReaderMode(activity, { tag ->
            scope.launch { onTagDiscovered(tag, nfcAdapter) }
        }, readerFlags, options)
    }

    /**
     * Deshabilita el modo lector al pausar o destruir la Activity.
     */
    fun disableReaderMode(activity: Activity, nfcAdapter: NfcAdapter?) {
        nfcAdapter?.disableReaderMode(activity)
        currentAdapter = null
        scope.launch { resetActiveTag() }
    }

    /**
     * Procesa una etiqueta NFC detectada y extrae su información técnica.
     */
    suspend fun onTagDiscovered(tag: Tag, adapter: NfcAdapter? = currentAdapter) {
        tagMutex.withLock {
            resetActiveTagInternal()
            activeTag = tag

            // 1. Escuchar la desconexión física de la etiqueta usando la API nativa de Android a nivel hardware
            val nfc = adapter ?: currentAdapter
            var ignoreRegistered = false
            if (nfc != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    ignoreRegistered = nfc.ignore(tag, 250, NfcAdapter.OnTagRemovedListener {
                        scope.launch {
                            tagMutex.withLock {
                                resetActiveTagInternal()
                                _events.emit(NfcTagEvent.Detached)
                            }
                        }
                    }, Handler(Looper.getMainLooper()))
                } catch (_: Exception) {
                    ignoreRegistered = false
                }
            }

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

            // 2. Obtener ATQA y SAK de NfcA si está disponible (sin conectarse aún para no adueñarse del socket si es IsoDep)
            val nfcA = NfcA.get(tag)
            if (nfcA != null) {
                try {
                    atqa = ByteBufferToShort(nfcA.atqa)
                    sak = nfcA.sak.toByte()
                } catch (_: Exception) {}
            }

            // 3. Priorizar conexión IsoDep (tarjetas de crédito, débito, transporte, DNIe, smartcards y APDU)
            val isoDep = IsoDep.get(tag)
            if (isoDep != null) {
                try {
                    isoDep.connect()
                    isoDep.timeout = 2000
                    activeIsoDep = isoDep
                    historicalBytes = isoDep.historicalBytes ?: ByteArray(0)
                } catch (e: Exception) {
                    // Fallback a NfcA si falla conexión IsoDep
                }
            }

            // 4. Si no es IsoDep o falló la conexión IsoDep, conectar NfcA directo (Mifare Classic, Ultralight, NTAG)
            if (activeIsoDep == null && nfcA != null) {
                try {
                    nfcA.connect()
                    nfcA.timeout = 1000
                    activeNfcA = nfcA
                } catch (e: Exception) {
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

            // Si el hardware no soportó ignore() o falló su registro, iniciar verificación periódica por software
            if (!ignoreRegistered) {
                startPresenceCheck()
            }
        }
    }

    private fun startPresenceCheck() {
        presenceCheckJob?.cancel()
        presenceCheckJob = scope.launch {
            while (isActive) {
                kotlinx.coroutines.delay(350)
                tagMutex.withLock {
                    val nfcA = activeNfcA
                    val isoDep = activeIsoDep

                    if (nfcA == null && isoDep == null) {
                        return@launch
                    }

                    try {
                        if (isoDep != null) {
                            if (!isoDep.isConnected) {
                                resetActiveTagInternal()
                                _events.emit(NfcTagEvent.Detached)
                                return@launch
                            }
                            isoDep.timeout = 200
                            isoDep.transceive(byteArrayOf(0x00, 0xC0.toByte(), 0x00, 0x00, 0x00))
                        } else if (nfcA != null) {
                            if (!nfcA.isConnected) {
                                resetActiveTagInternal()
                                _events.emit(NfcTagEvent.Detached)
                                return@launch
                            }
                            nfcA.timeout = 200
                            nfcA.transceive(byteArrayOf(0x30, 0x00))
                        }
                    } catch (_: TagLostException) {
                        resetActiveTagInternal()
                        _events.emit(NfcTagEvent.Detached)
                        return@launch
                    } catch (_: IOException) {
                        resetActiveTagInternal()
                        _events.emit(NfcTagEvent.Detached)
                        return@launch
                    } catch (_: Exception) {}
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
                    return@withLock TransceiveResult.TagLost
                }
            } catch (e: TagLostException) {
                resetActiveTagInternal()
                _events.emit(NfcTagEvent.Detached)
                return@withLock TransceiveResult.TagLost
            } catch (e: IOException) {
                return@withLock TransceiveResult.Failure(e.message ?: "Error de E/S en transcepción")
            } catch (e: Exception) {
                return@withLock TransceiveResult.Failure(e.message ?: "Error desconocido")
            }
        }
    }

    /**
     * Libera la conexión con la tarjeta activa.
     */
    suspend fun resetActiveTag() {
        tagMutex.withLock {
            resetActiveTagInternal()
            _events.emit(NfcTagEvent.Detached)
        }
    }

    private fun resetActiveTagInternal() {
        presenceCheckJob?.cancel()
        presenceCheckJob = null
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
