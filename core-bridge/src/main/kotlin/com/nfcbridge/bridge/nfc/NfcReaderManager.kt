package com.nfcbridge.bridge.nfc

import android.app.Activity
import android.content.Context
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
import android.os.Bundle
import com.nfcbridge.bridge.model.NfcTagSnapshot
import com.nfcbridge.protocol.NfcMessage
import com.nfcbridge.protocol.TechFlags
import com.nfcbridge.protocol.TransceiveStatus
import com.nfcbridge.protocol.toHexString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Ultra-low-latency (<5 ms) NFC ReaderMode controller.
 * Uses [NfcAdapter.enableReaderMode] with SKIP_NDEF_CHECK & NO_PLATFORM_SOUNDS so raw APDUs
 * and NTAG/Mifare frames can be transceived without Android system NDEF dispatch overhead.
 */
class NfcReaderManager(
    context: Context
) {
    private val appContext = context.applicationContext
    private val nfcAdapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val transceiveMutex = Mutex()

    private var presenceMonitorJob: Job? = null
    private var readerActiveForActivity: Activity? = null

    private val _activeTag = MutableStateFlow<Tag?>(null)
    val activeTag: StateFlow<Tag?> = _activeTag.asStateFlow()

    private val _tagSnapshot = MutableStateFlow<NfcTagSnapshot?>(null)
    val tagSnapshot: StateFlow<NfcTagSnapshot?> = _tagSnapshot.asStateFlow()

    private val _tagAttachedEvents = MutableSharedFlow<NfcMessage.TagAttached>(extraBufferCapacity = 8)
    val tagAttachedEvents: SharedFlow<NfcMessage.TagAttached> = _tagAttachedEvents.asSharedFlow()

    private val _tagDetachedEvents = MutableSharedFlow<NfcMessage.TagDetached>(extraBufferCapacity = 8)
    val tagDetachedEvents: SharedFlow<NfcMessage.TagDetached> = _tagDetachedEvents.asSharedFlow()

    @Volatile
    private var paused: Boolean = false

    val isHardwareSupported: Boolean
        get() = nfcAdapter != null

    val isNfcEnabled: Boolean
        get() = nfcAdapter?.isEnabled == true

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
        if (isPaused) {
            clearActiveTag()
        }
    }

    /**
     * Enables exclusive NFC ReaderMode on [activity] with deterministic low-latency flags.
     */
    fun enable(activity: Activity) {
        val adapter = nfcAdapter ?: return
        if (!adapter.isEnabled) return

        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or
            NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS

        val extras = Bundle().apply {
            putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 250)
        }

        readerActiveForActivity = activity
        runCatching {
            adapter.enableReaderMode(
                activity,
                { tag -> handleTagDiscovered(tag) },
                flags,
                extras
            )
        }
    }

    fun disable(activity: Activity) {
        val adapter = nfcAdapter ?: return
        if (readerActiveForActivity === activity) {
            readerActiveForActivity = null
        }
        runCatching { adapter.disableReaderMode(activity) }
        clearActiveTag()
    }

    private fun handleTagDiscovered(tag: Tag) {
        if (paused) return

        val uid = tag.id ?: ByteArray(0)
        val techSet = tag.techList.toSet()
        var flags = 0
        var atqa = byteArrayOf(0x00, 0x00)
        var sak: Byte = 0x00
        var historical = ByteArray(0)

        if (NfcA::class.java.name in techSet) {
            flags = flags or TechFlags.NFC_A
            NfcA.get(tag)?.let { nfcA ->
                atqa = nfcA.atqa ?: byteArrayOf(0x00, 0x00)
                sak = nfcA.sak.toByte()
            }
        }
        if (NfcB::class.java.name in techSet) flags = flags or TechFlags.NFC_B
        if (IsoDep::class.java.name in techSet) {
            flags = flags or TechFlags.ISO_DEP
            IsoDep.get(tag)?.let { iso ->
                historical = iso.historicalBytes ?: iso.hiLayerResponse ?: ByteArray(0)
            }
        }
        if (NfcF::class.java.name in techSet) flags = flags or TechFlags.NFC_F
        if (NfcV::class.java.name in techSet) flags = flags or TechFlags.NFC_V
        if (MifareClassic::class.java.name in techSet) flags = flags or TechFlags.MIFARE_CLASSIC
        if (MifareUltralight::class.java.name in techSet) flags = flags or TechFlags.MIFARE_ULTRALIGHT

        val snapshot = NfcTagSnapshot(
            uidHex = uid.toHexString(":"),
            uidBytes = uid,
            techFlags = flags,
            techLabels = TechFlags.toLabels(flags),
            atqaHex = atqa.toHexString(""),
            sakHex = "%02X".format(sak.toInt() and 0xFF),
            historicalHex = historical.toHexString("")
        )

        _activeTag.value = tag
        _tagSnapshot.value = snapshot

        _tagAttachedEvents.tryEmit(
            NfcMessage.TagAttached(
                uid = uid,
                techFlags = flags,
                atqa = atqa,
                sak = sak,
                historicalBytes = historical
            )
        )

        startPresenceMonitor(tag, uid)
    }

    /**
     * Transceives raw APDU or RF command bytes directly to the attached NFC chip.
     */
    suspend fun transceive(command: ByteArray, timeoutMs: Int): NfcMessage.TransceiveResp =
        withContext(Dispatchers.IO) {
            transceiveMutex.withLock {
                val tag = _activeTag.value
                    ?: return@withLock NfcMessage.TransceiveResp(TransceiveStatus.TAG_LOST)

                val clampedTimeout = timeoutMs.coerceIn(100, 10_000)

                try {
                    val response = IsoDep.get(tag)?.let { iso ->
                        if (!iso.isConnected) iso.connect()
                        iso.timeout = clampedTimeout
                        iso.transceive(command)
                    } ?: NfcA.get(tag)?.let { nfcA ->
                        if (!nfcA.isConnected) nfcA.connect()
                        nfcA.timeout = clampedTimeout
                        nfcA.transceive(command)
                    } ?: MifareUltralight.get(tag)?.let { ul ->
                        if (!ul.isConnected) ul.connect()
                        ul.timeout = clampedTimeout
                        ul.transceive(command)
                    } ?: NfcB.get(tag)?.let { nfcB ->
                        if (!nfcB.isConnected) nfcB.connect()
                        nfcB.transceive(command)
                    } ?: NfcV.get(tag)?.let { nfcV ->
                        if (!nfcV.isConnected) nfcV.connect()
                        nfcV.transceive(command)
                    } ?: NfcF.get(tag)?.let { nfcF ->
                        if (!nfcF.isConnected) nfcF.connect()
                        nfcF.timeout = clampedTimeout
                        nfcF.transceive(command)
                    } ?: return@withLock NfcMessage.TransceiveResp(TransceiveStatus.TRANSCEIVE_FAILED)

                    NfcMessage.TransceiveResp(TransceiveStatus.OK, response)
                } catch (_: TagLostException) {
                    clearActiveTag()
                    NfcMessage.TransceiveResp(TransceiveStatus.TAG_LOST)
                } catch (_: SocketTimeoutException) {
                    NfcMessage.TransceiveResp(TransceiveStatus.TIMEOUT)
                } catch (_: IOException) {
                    NfcMessage.TransceiveResp(TransceiveStatus.TRANSCEIVE_FAILED)
                } catch (_: SecurityException) {
                    clearActiveTag()
                    NfcMessage.TransceiveResp(TransceiveStatus.TAG_LOST)
                }
            }
        }

    private fun startPresenceMonitor(tag: Tag, uid: ByteArray) {
        presenceMonitorJob?.cancel()
        presenceMonitorJob = scope.launch {
            while (isActive && _activeTag.value === tag) {
                delay(350L)
                val stillPresent = transceiveMutex.withLock {
                    isTagStillReachable(tag)
                }
                if (!stillPresent) {
                    if (_activeTag.value === tag) {
                        _activeTag.value = null
                        _tagSnapshot.value = null
                        _tagDetachedEvents.tryEmit(NfcMessage.TagDetached(uid))
                    }
                    break
                }
            }
        }
    }

    private fun isTagStillReachable(tag: Tag): Boolean {
        return try {
            IsoDep.get(tag)?.let { iso ->
                if (!iso.isConnected) iso.connect()
                iso.isConnected
            } ?: NfcA.get(tag)?.let { nfcA ->
                if (!nfcA.isConnected) nfcA.connect()
                nfcA.isConnected
            } ?: NfcB.get(tag)?.let { nfcB ->
                if (!nfcB.isConnected) nfcB.connect()
                nfcB.isConnected
            } ?: NfcV.get(tag)?.let { nfcV ->
                if (!nfcV.isConnected) nfcV.connect()
                nfcV.isConnected
            } ?: NfcF.get(tag)?.let { nfcF ->
                if (!nfcF.isConnected) nfcF.connect()
                nfcF.isConnected
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun clearActiveTag() {
        presenceMonitorJob?.cancel()
        presenceMonitorJob = null
        val previous = _tagSnapshot.value
        _activeTag.value = null
        _tagSnapshot.value = null
        if (previous != null) {
            _tagDetachedEvents.tryEmit(NfcMessage.TagDetached(previous.uidBytes))
        }
    }
}
