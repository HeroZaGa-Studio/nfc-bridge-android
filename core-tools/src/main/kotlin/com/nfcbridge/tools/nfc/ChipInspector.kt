package com.nfcbridge.tools.nfc

import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import com.nfcbridge.tools.model.ChipFamily
import com.nfcbridge.tools.model.ParsedNdefRecord
import com.nfcbridge.tools.model.TagMemoryProtection
import com.nfcbridge.tools.model.TagScanResult
import com.nfcbridge.tools.ndef.NdefCodec
import java.util.UUID

/**
 * Inspector completo de tarjetas NFC para `NFC Bridge Tools`.
 * Clasifica familia/modelo (NTAG213/215/216, MIFARE Ultralight/Classic/DESFire,
 * ISO-DEP, FeliCa, ISO 15693), capacidad, estado de bloqueo/contraseña y
 * decodifica el contenido NDEF asegurando siempre cerrar los tech handles.
 */
object ChipInspector {

    fun classifyChip(
        techList: List<String>,
        atqa: ByteArray? = null,
        sak: Short = 0,
        ntagGetVersion: ByteArray? = null,
        mifareClassicSize: Int = 0,
        mifareUltralightType: Int = -1,
        ndefMaxSize: Int = 0
    ): ChipFamily {
        // 1. NTAG / Ultralight EV1 por respuesta exacta de GET_VERSION (0x60)
        if (ntagGetVersion != null && ntagGetVersion.size >= 8 && (ntagGetVersion[2].toInt() and 0xFF) == 0x04) {
            return when (ntagGetVersion[6].toInt() and 0xFF) {
                0x0F -> ChipFamily.NTAG_213
                0x11 -> ChipFamily.NTAG_215
                0x13 -> ChipFamily.NTAG_216
                else -> ChipFamily.NTAG_21X_UNKNOWN
            }
        }

        // 2. MIFARE Classic explícito
        if (techList.any { it.endsWith("MifareClassic") }) {
            return when {
                mifareClassicSize >= 4096 || (sak.toInt() and 0xFF) == 0x18 -> ChipFamily.MIFARE_CLASSIC_4K
                else -> ChipFamily.MIFARE_CLASSIC_1K
            }
        }

        // 3. MIFARE Ultralight / NTAG por capacidad NDEF o tipo Android
        if (techList.any { it.endsWith("MifareUltralight") }) {
            if (mifareUltralightType == MifareUltralight.TYPE_ULTRALIGHT_C) {
                return ChipFamily.MIFARE_ULTRALIGHT_C
            }
            return when (ndefMaxSize) {
                in 130..160 -> ChipFamily.NTAG_213
                in 480..520 -> ChipFamily.NTAG_215
                in 860..920 -> ChipFamily.NTAG_216
                in 1..64 -> ChipFamily.MIFARE_ULTRALIGHT
                else -> ChipFamily.NTAG_21X_UNKNOWN
            }
        }

        // 4. ISO-DEP / DESFire
        if (techList.any { it.endsWith("IsoDep") }) {
            val sakByte = sak.toInt() and 0xFF
            val atqa0 = atqa?.getOrNull(0)?.toInt()?.and(0xFF) ?: 0
            return if (sakByte == 0x20 && atqa0 == 0x44) {
                ChipFamily.MIFARE_DESFIRE
            } else {
                ChipFamily.ISO_DEP
            }
        }

        // 5. FeliCa e ISO 15693
        if (techList.any { it.endsWith("NfcF") }) return ChipFamily.FELICA
        if (techList.any { it.endsWith("NfcV") }) return ChipFamily.ISO_15693

        return ChipFamily.UNKNOWN
    }

    fun inspectTag(tag: Tag, nowMs: Long = System.currentTimeMillis()): TagScanResult {
        val uidBytes = tag.id ?: ByteArray(0)
        val uidHex = NdefCodec.bytesToHex(uidBytes)
        val uidColon = uidBytes.joinToString(":") { "%02X".format(it) }
        val rawTechs = tag.techList.toList()
        val shortTechs = rawTechs.map { it.substringAfterLast('.') }

        var atqaHex = ""
        var sakHex = ""
        var historicalHex = ""
        var atqaBytes: ByteArray? = null
        var sakVal: Short = 0

        var ntagVersion: ByteArray? = null
        var mifareSize = 0
        var ultralightType = -1

        var maxNdefBytes = 0
        var usedNdefBytes = 0
        var isNdefFormatted = false
        var isWritable = false
        var canMakeReadOnly = false
        var rawNdefBytes = ByteArray(0)
        var parsedRecords: List<ParsedNdefRecord> = emptyList()
        var protection = TagMemoryProtection.UNKNOWN
        var totalPages = 0
        var pageSizeBytes = 4
        var readError: String? = null

        // A) Lectura NDEF estándar (si existe)
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            isNdefFormatted = true
            maxNdefBytes = ndef.maxSize
            isWritable = ndef.isWritable
            canMakeReadOnly = ndef.canMakeReadOnly()
            try {
                ndef.connect()
                val msg = ndef.cachedNdefMessage ?: ndef.ndefMessage
                if (msg != null) {
                    rawNdefBytes = msg.toByteArray()
                    usedNdefBytes = rawNdefBytes.size
                    parsedRecords = NdefCodec.decodeMessageBytes(rawNdefBytes)
                }
            } catch (e: Exception) {
                readError = e.message
            } finally {
                try { ndef.close() } catch (_: Exception) {}
            }
        } else if (NdefFormatable.get(tag) != null) {
            isWritable = true
        }

        // B) Metadatos NfcA + sondeo seguro GET_VERSION / páginas de bloqueo en NTAG/Ultralight
        val nfcA = NfcA.get(tag)
        if (nfcA != null) {
            atqaBytes = nfcA.atqa
            sakVal = nfcA.sak
            atqaHex = NdefCodec.bytesToHex(atqaBytes)
            sakHex = "%02X".format(sakVal.toInt() and 0xFF)
            if (rawTechs.any { it.endsWith("MifareUltralight") }) {
                try {
                    nfcA.connect()
                    nfcA.timeout = 800
                    // GET_VERSION (0x60) solo soportado en NTAG21x / Ultralight EV1
                    try {
                        val ver = nfcA.transceive(byteArrayOf(0x60))
                        if (ver != null && ver.size >= 8) {
                            ntagVersion = ver
                        }
                    } catch (_: Exception) {}

                    // Leer páginas 0..3 (CMD READ = 0x30 addr 0x00) para detectar Lock bytes + CC
                    val p0to3 = try { nfcA.transceive(byteArrayOf(0x30, 0x00)) } catch (_: Exception) { null }
                    val chipGuess = classifyChip(
                        techList = rawTechs,
                        atqa = atqaBytes,
                        sak = sakVal,
                        ntagGetVersion = ntagVersion,
                        ndefMaxSize = maxNdefBytes
                    )
                    totalPages = chipGuess.defaultTotalPages
                    if (maxNdefBytes == 0 && p0to3 != null && p0to3.size >= 16) {
                        val cc2 = p0to3[14].toInt() and 0xFF
                        if (cc2 > 0) maxNdefBytes = cc2 * 8
                    }
                    protection = detectNtagProtection(nfcA, p0to3, chipGuess, isWritable)
                } catch (e: Exception) {
                    if (readError == null) readError = e.message
                } finally {
                    try { nfcA.close() } catch (_: Exception) {}
                }
            }
        }

        // C) Metadatos MIFARE Classic / Ultralight / ISO-DEP / FeliCa / NFC-V
        MifareClassic.get(tag)?.let { mc ->
            mifareSize = mc.size
            totalPages = mc.blockCount
            pageSizeBytes = 16
        }
        MifareUltralight.get(tag)?.let { mu ->
            ultralightType = mu.type
        }
        IsoDep.get(tag)?.let { iso ->
            val hist = iso.historicalBytes ?: iso.hiLayerResponse
            if (hist != null) historicalHex = NdefCodec.bytesToHex(hist)
        }
        NfcF.get(tag)?.let { nf ->
            val sys = nf.systemCode ?: ByteArray(0)
            val pmm = nf.manufacturer ?: ByteArray(0)
            historicalHex = NdefCodec.bytesToHex(sys + pmm)
        }
        NfcV.get(tag)?.let { nv ->
            historicalHex = NdefCodec.bytesToHex(byteArrayOf(nv.dsfId, nv.responseFlags))
        }
        NfcB.get(tag)?.let { nb ->
            if (historicalHex.isEmpty()) {
                historicalHex = NdefCodec.bytesToHex(nb.applicationData ?: ByteArray(0))
            }
        }

        val chipFamily = classifyChip(
            techList = rawTechs,
            atqa = atqaBytes,
            sak = sakVal,
            ntagGetVersion = ntagVersion,
            mifareClassicSize = mifareSize,
            mifareUltralightType = ultralightType,
            ndefMaxSize = maxNdefBytes
        )
        if (totalPages == 0) totalPages = chipFamily.defaultTotalPages
        val finalUserBytes = if (maxNdefBytes > 0) maxNdefBytes else chipFamily.defaultUserBytes
        if (protection == TagMemoryProtection.UNKNOWN) {
            protection = if (!isWritable && isNdefFormatted) {
                TagMemoryProtection.READ_ONLY_LOCKED
            } else {
                TagMemoryProtection.NONE
            }
        }

        return TagScanResult(
            id = UUID.randomUUID().toString(),
            timestampMs = nowMs,
            uidHex = uidHex,
            uidColonHex = uidColon,
            technologies = shortTechs,
            chipFamily = chipFamily,
            chipDisplayName = chipFamily.displayName,
            atqaHex = atqaHex,
            sakHex = sakHex,
            historicalHex = historicalHex,
            totalUserBytes = finalUserBytes,
            maxNdefBytes = maxNdefBytes,
            usedNdefBytes = usedNdefBytes,
            isNdefFormatted = isNdefFormatted,
            isWritable = isWritable,
            canMakeReadOnly = canMakeReadOnly,
            protection = protection,
            ndefRecords = parsedRecords,
            rawNdefHex = NdefCodec.bytesToHex(rawNdefBytes),
            totalPages = totalPages,
            pageSizeBytes = pageSizeBytes,
            readError = readError
        )
    }

    private fun detectNtagProtection(
        nfcA: NfcA,
        p0to3: ByteArray?,
        family: ChipFamily,
        ndefWritable: Boolean
    ): TagMemoryProtection {
        // Static lock bits en página 2 bytes 2..3 (offsets 10..11)
        val lock0 = p0to3?.getOrNull(10)?.toInt()?.and(0xFF) ?: 0
        val lock1 = p0to3?.getOrNull(11)?.toInt()?.and(0xFF) ?: 0
        // CC byte 3 (offset 15): 0x0F = read-only, 0x00 = read-write
        val cc3 = p0to3?.getOrNull(15)?.toInt()?.and(0xFF) ?: 0

        if (!ndefWritable || cc3 == 0x0F || (lock0 == 0xFF && lock1 == 0xFF)) {
            return TagMemoryProtection.READ_ONLY_LOCKED
        }

        val cfg0Page = when (family) {
            ChipFamily.NTAG_213 -> 41
            ChipFamily.NTAG_215 -> 131
            ChipFamily.NTAG_216 -> 227
            else -> -1
        }
        if (cfg0Page > 0) {
            val cfgResp = try {
                nfcA.transceive(byteArrayOf(0x30, cfg0Page.toByte()))
            } catch (_: Exception) {
                null
            }
            val auth0 = cfgResp?.getOrNull(3)?.toInt()?.and(0xFF) ?: 0xFF
            if (auth0 < cfg0Page) {
                return TagMemoryProtection.PASSWORD_PROTECTED
            }
        }

        return if (lock0 != 0 || lock1 != 0) {
            TagMemoryProtection.PARTIAL_LOCKED
        } else {
            TagMemoryProtection.NONE
        }
    }
}
