package com.nfcbridge.tools.nfc

import android.content.Context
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
import com.nfcbridge.tools.R
import com.nfcbridge.tools.model.ChipFamily
import com.nfcbridge.tools.model.ParsedNdefRecord
import com.nfcbridge.tools.model.TagMemoryProtection
import com.nfcbridge.tools.model.TagScanResult
import com.nfcbridge.tools.ndef.NdefCodec
import java.util.UUID

internal data class Type5SystemInfo(
    val totalBlocks: Int,
    val blockSizeBytes: Int
)

internal data class IsoDepVersionInfo(
    val family: ChipFamily,
    val storageBytes: Int
)

/**
 * Inspector completo de tarjetas NFC para `NFC Bridge Tools`.
 * Clasifica familia/modelo (NTAG210/210µ/212/213/213TT/215/216, NTAG 223/224/424 DNA,
 * NTAG I²C plus 2K, MIFARE Ultralight/Classic/DESFire EV2/EV3, ST25TA/ST25TV,
 * ISO-DEP, FeliCa, ISO 15693), capacidad, estado de bloqueo/contraseña y
 * decodifica el contenido NDEF (con fallback de protocolo cuando Android Ndef no está disponible).
 */
object ChipInspector {

    internal fun parseNtagGetVersionFamily(ntagGetVersion: ByteArray?): ChipFamily? {
        if (ntagGetVersion == null) return null
        val off = when {
            ntagGetVersion.size >= 8 && (ntagGetVersion[1].toInt() and 0xFF) == 0x04 -> 1
            ntagGetVersion.size >= 7 && (ntagGetVersion[0].toInt() and 0xFF) == 0x04 -> 0
            else -> return null
        }
        val prodType = ntagGetVersion[off + 1].toInt() and 0xFF
        val subType = ntagGetVersion[off + 2].toInt() and 0xFF
        val storage = ntagGetVersion[off + 5].toInt() and 0xFF
        if (prodType != 0x04) return null

        return when {
            subType == 0x05 && storage == 0x15 -> ChipFamily.NTAG_I2C_PLUS_2K
            subType == 0x05 && storage == 0x13 -> ChipFamily.NTAG_I2C_1K
            subType == 0x06 && storage == 0x0F -> ChipFamily.NTAG_213_TT
            subType == 0x08 -> ChipFamily.NTAG_223_DNA
            subType == 0x09 -> ChipFamily.NTAG_224_DNA
            storage == 0x0B -> if (subType == 0x02) ChipFamily.NTAG_210U else ChipFamily.NTAG_210
            storage == 0x0E -> ChipFamily.NTAG_212
            storage == 0x0F -> ChipFamily.NTAG_213
            storage == 0x11 -> ChipFamily.NTAG_215
            storage == 0x13 -> ChipFamily.NTAG_216
            else -> ChipFamily.NTAG_21X_UNKNOWN
        }
    }

    internal fun parseIsoDepGetVersion(hwVer: ByteArray?): IsoDepVersionInfo? {
        if (hwVer == null || hwVer.size < 7) return null
        val off = when {
            (hwVer[0].toInt() and 0xFF) == 0x04 -> 0
            hwVer.size >= 8 && (hwVer[1].toInt() and 0xFF) == 0x04 -> 1
            else -> return null
        }
        val prodType = hwVer[off + 1].toInt() and 0xFF
        val major = hwVer[off + 3].toInt() and 0xFF
        val storage = hwVer[off + 5].toInt() and 0xFF
        val approxBytes = if (storage in 0x0E..0x24) 1 shl (storage ushr 1) else 0

        val family = when (prodType) {
            0x04 -> if (storage == 0x11) ChipFamily.NTAG_424_DNA else ChipFamily.ISO_DEP
            0x01 -> when (major) {
                0x12 -> ChipFamily.MIFARE_DESFIRE_EV2
                0x33 -> ChipFamily.MIFARE_DESFIRE_EV3
                else -> ChipFamily.MIFARE_DESFIRE
            }
            else -> return null
        }
        val effectiveBytes = if (family == ChipFamily.NTAG_424_DNA) 256 else approxBytes
        return IsoDepVersionInfo(family = family, storageBytes = effectiveBytes)
    }

    internal fun parseType5SystemInfo(resp: ByteArray?): Type5SystemInfo? {
        if (resp == null || resp.size < 12 || resp[0].toInt() != 0x00) return null
        val infoFlags = resp[1].toInt() and 0xFF
        var idx = 10 // Flags(1) + InfoFlags(1) + UID(8)
        if ((infoFlags and 0x01) != 0) idx += 1 // DSFID
        if ((infoFlags and 0x02) != 0) idx += 1 // AFI
        if ((infoFlags and 0x04) != 0) { // VICC memory size present
            if (idx + 1 >= resp.size) return null
            val numBlocks = (resp[idx].toInt() and 0xFF) + 1
            val blockSize = (resp[idx + 1].toInt() and 0x1F) + 1
            return Type5SystemInfo(totalBlocks = numBlocks, blockSizeBytes = blockSize)
        }
        return null
    }

    fun classifyChip(
        techList: List<String>,
        atqa: ByteArray? = null,
        sak: Short = 0,
        ntagGetVersion: ByteArray? = null,
        mifareClassicSize: Int = 0,
        mifareUltralightType: Int = -1,
        ndefMaxSize: Int = 0,
        isoDepGetVersion: ByteArray? = null,
        uid: ByteArray? = null
    ): ChipFamily {
        // 1. NTAG / Ultralight EV1 / NTAG I2C / TagTamper / DNA 22x por GET_VERSION (0x60)
        parseNtagGetVersionFamily(ntagGetVersion)?.let { return it }

        // 2. ISO-DEP con GET_VERSION (NTAG 424 DNA / DESFire EV2 / DESFire EV3)
        parseIsoDepGetVersion(isoDepGetVersion)?.let { return it.family }

        // 3. MIFARE Classic explícito
        if (techList.any { it.endsWith("MifareClassic") }) {
            return when {
                mifareClassicSize >= 4096 || (sak.toInt() and 0xFF) == 0x18 -> ChipFamily.MIFARE_CLASSIC_4K
                else -> ChipFamily.MIFARE_CLASSIC_1K
            }
        }

        // 4. MIFARE Ultralight / NTAG por capacidad NDEF o tipo Android
        if (techList.any { it.endsWith("MifareUltralight") }) {
            if (mifareUltralightType == MifareUltralight.TYPE_ULTRALIGHT_C) {
                return ChipFamily.MIFARE_ULTRALIGHT_C
            }
            return when (ndefMaxSize) {
                in 46..64 -> ChipFamily.MIFARE_ULTRALIGHT
                in 112..129 -> ChipFamily.NTAG_212
                in 130..160 -> ChipFamily.NTAG_213
                in 480..520 -> ChipFamily.NTAG_215
                in 860..920 -> ChipFamily.NTAG_216
                in 1800..2048 -> ChipFamily.NTAG_I2C_PLUS_2K
                else -> ChipFamily.NTAG_21X_UNKNOWN
            }
        }

        // 5. ISO-DEP genérico / ST25TA / DESFire sin respuesta a 90 60
        if (techList.any { it.endsWith("IsoDep") }) {
            val sakByte = sak.toInt() and 0xFF
            val atqa0 = atqa?.getOrNull(0)?.toInt()?.and(0xFF) ?: 0
            val uid0 = uid?.getOrNull(0)?.toInt()?.and(0xFF) ?: 0
            return when {
                uid0 == 0x02 -> ChipFamily.ST25_TA
                sakByte == 0x20 && atqa0 == 0x44 -> ChipFamily.MIFARE_DESFIRE
                else -> ChipFamily.ISO_DEP
            }
        }

        // 6. FeliCa e ISO 15693 (ST25TV / genérico)
        if (techList.any { it.endsWith("NfcF") }) return ChipFamily.FELICA
        if (techList.any { it.endsWith("NfcV") }) {
            // En UID ISO 15693 (Android invierte a little-endian: byte 7 = 0xE0, byte 6 = fabricante IC; 0x02 = ST)
            val mfrByte = uid?.getOrNull(6)?.toInt()?.and(0xFF) ?: 0
            return if (mfrByte == 0x02) ChipFamily.ST25_TV else ChipFamily.ISO_15693
        }

        // 7. Fallback NfcA puro (ej. NTAG/Type 2 virgen sin MifareUltralight tech)
        if (techList.any { it.endsWith("NfcA") } && (sak.toInt() and 0xFF) == 0x00) {
            return ChipFamily.NTAG_21X_UNKNOWN
        }

        return ChipFamily.UNKNOWN
    }

    fun formatAtqaHex(atqa: ByteArray?): String {
        if (atqa == null || atqa.isEmpty()) return ""
        return if (atqa.size >= 2) {
            "0x%02X%02X".format(atqa[1].toInt() and 0xFF, atqa[0].toInt() and 0xFF)
        } else {
            "0x" + NdefCodec.bytesToHex(atqa)
        }
    }

    fun formatSakHex(sak: Short): String = "0x%02X".format(sak.toInt() and 0xFF)

    fun resolveTagStandardLabel(techList: List<String>): String {
        val hasNfcA = techList.any { it.endsWith("NfcA") }
        val hasNfcB = techList.any { it.endsWith("NfcB") }
        val hasIsoDep = techList.any { it.endsWith("IsoDep") }
        val hasNfcF = techList.any { it.endsWith("NfcF") }
        val hasNfcV = techList.any { it.endsWith("NfcV") }
        return when {
            hasIsoDep -> "ISO 14443-4"
            hasNfcA -> "ISO 14443-3A"
            hasNfcB -> "ISO 14443-3B"
            hasNfcF -> "JIS X 6319-4 (FeliCa)"
            hasNfcV -> "ISO 15693"
            else -> ""
        }
    }

    fun formatMemorySummary(
        family: ChipFamily,
        totalPages: Int,
        pageSizeBytes: Int,
        userBytes: Int,
        context: Context? = null
    ): String = when (family) {
        ChipFamily.MIFARE_CLASSIC_1K -> context?.getString(R.string.tools_chip_mem_1k)
            ?: "1 kB : 16 sectores × 4 bloques (16 B/bloque)"
        ChipFamily.MIFARE_CLASSIC_4K -> context?.getString(R.string.tools_chip_mem_4k)
            ?: "4 kB : 40 sectores (16 B/bloque)"
        ChipFamily.NTAG_210,
        ChipFamily.NTAG_210U,
        ChipFamily.NTAG_212,
        ChipFamily.NTAG_213,
        ChipFamily.NTAG_213_TT,
        ChipFamily.NTAG_215,
        ChipFamily.NTAG_216,
        ChipFamily.NTAG_223_DNA,
        ChipFamily.NTAG_224_DNA,
        ChipFamily.NTAG_I2C_1K,
        ChipFamily.NTAG_I2C_PLUS_2K,
        ChipFamily.NTAG_21X_UNKNOWN,
        ChipFamily.MIFARE_ULTRALIGHT,
        ChipFamily.MIFARE_ULTRALIGHT_C ->
            if (totalPages > 0) {
                context?.getString(R.string.tools_chip_mem_pages, userBytes, totalPages, pageSizeBytes)
                    ?: "$userBytes B útiles : $totalPages páginas ($pageSizeBytes B/pág.)"
            } else ""
        ChipFamily.ST25_TV,
        ChipFamily.ISO_15693 ->
            if (totalPages > 0) {
                context?.getString(R.string.tools_chip_mem_pages, userBytes, totalPages, pageSizeBytes)
                    ?: "$userBytes B útiles : $totalPages bloques ($pageSizeBytes B/bloque)"
            } else if (userBytes > 0) {
                "$userBytes B"
            } else ""
        ChipFamily.MIFARE_DESFIRE,
        ChipFamily.MIFARE_DESFIRE_EV2,
        ChipFamily.MIFARE_DESFIRE_EV3,
        ChipFamily.NTAG_424_DNA,
        ChipFamily.ST25_TA,
        ChipFamily.ISO_DEP,
        ChipFamily.FELICA -> if (userBytes > 0) "$userBytes B NDEF" else ""
        else -> if (userBytes > 0) {
            context?.getString(R.string.tools_chip_mem_bytes, userBytes) ?: "$userBytes bytes útiles"
        } else ""
    }

    fun inspectTag(tag: Tag, nowMs: Long = System.currentTimeMillis(), context: Context? = null): TagScanResult {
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
        var isoDepVersion: ByteArray? = null
        var isoDepStorageBytes = 0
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

        // A) Lectura NDEF estándar (si el stack Android lo expone)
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
            atqaHex = formatAtqaHex(atqaBytes)
            sakHex = formatSakHex(sakVal)
            val isType2OrPlainNfcA = rawTechs.any { it.endsWith("MifareUltralight") } ||
                (!rawTechs.any { it.endsWith("IsoDep") } && !rawTechs.any { it.endsWith("MifareClassic") } && (sakVal.toInt() and 0xFF) == 0x00)
            if (isType2OrPlainNfcA) {
                try {
                    nfcA.connect()
                    nfcA.timeout = 800
                    // GET_VERSION (0x60) soportado en NTAG21x / Ultralight EV1 / NTAG I2C / NTAG 22x / TT
                    try {
                        val ver = nfcA.transceive(byteArrayOf(0x60))
                        if (ver != null && ver.size >= 7) {
                            ntagVersion = ver
                        }
                    } catch (_: Exception) {}

                    val p0to3 = try { nfcA.transceive(byteArrayOf(0x30, 0x00)) } catch (_: Exception) { null }
                    val chipGuess = classifyChip(
                        techList = rawTechs,
                        atqa = atqaBytes,
                        sak = sakVal,
                        ntagGetVersion = ntagVersion,
                        ndefMaxSize = maxNdefBytes,
                        uid = uidBytes
                    )
                    totalPages = chipGuess.defaultTotalPages
                    if (maxNdefBytes == 0 && p0to3 != null && p0to3.size >= 16 && (p0to3[12].toInt() and 0xFF) == 0xE1) {
                        val cc2 = p0to3[14].toInt() and 0xFF
                        if (cc2 > 0) maxNdefBytes = cc2 * 8
                    }
                    protection = detectNtagProtection(nfcA, p0to3, chipGuess, isWritable || !isNdefFormatted)
                    if (!isNdefFormatted && protection != TagMemoryProtection.READ_ONLY_LOCKED) {
                        isWritable = true
                    }
                } catch (e: Exception) {
                    if (readError == null) readError = e.message
                } finally {
                    try { nfcA.close() } catch (_: Exception) {}
                }
            }
        }

        // C) Metadatos MIFARE Classic / Ultralight / ISO-DEP / FeliCa / NFC-V + fallbacks de lectura NDEF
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
            try {
                iso.connect()
                iso.timeout = 800
                // GET_VERSION ISO-wrapped (DESFire EV1/EV2/EV3 y NTAG 424 DNA)
                val verHw = TagLowLevelEngine.probeIsoDepGetVersion(iso)
                if (verHw != null) {
                    isoDepVersion = verHw
                    isoDepStorageBytes = parseIsoDepGetVersion(verHw)?.storageBytes ?: 0
                }
                // Si Android no expuso Ndef.get(), intentar lectura directa Type 4 (AID D2760000850101)
                if (!isNdefFormatted) {
                    val t4 = TagLowLevelEngine.readType4NdefDirect(iso)
                    if (t4 != null) {
                        isNdefFormatted = t4.hasNdefContainer
                        if (t4.maxNdefBytes > 0) maxNdefBytes = t4.maxNdefBytes
                        isWritable = t4.isWritable
                        if (t4.ndefBytes.isNotEmpty()) {
                            rawNdefBytes = t4.ndefBytes
                            usedNdefBytes = rawNdefBytes.size
                            parsedRecords = NdefCodec.decodeMessageBytes(rawNdefBytes)
                        }
                    } else if (!isNdefFormatted) {
                        // DESFire / Type 4 virgen suele permitir formateo e inicialización NDEF
                        isWritable = true
                    }
                }
            } catch (_: Exception) {
                if (!isNdefFormatted) isWritable = true
            } finally {
                try { iso.close() } catch (_: Exception) {}
            }
        }
        NfcF.get(tag)?.let { nf ->
            val sys = nf.systemCode ?: ByteArray(0)
            val pmm = nf.manufacturer ?: ByteArray(0)
            historicalHex = NdefCodec.bytesToHex(sys + pmm)
            if (!isNdefFormatted && sys.size >= 2 && (sys[0].toInt() and 0xFF) == 0x12 && (sys[1].toInt() and 0xFF) == 0xFC) {
                // FeliCa Type 3 (NFC Forum): intentar lectura directa si Android Ndef.get() fue nulo
                try {
                    nf.connect()
                    nf.timeout = 800
                    val t3 = TagLowLevelEngine.readFeliCaType3NdefDirect(nf, uidBytes)
                    if (t3 != null) {
                        isNdefFormatted = true
                        isWritable = t3.isWritable
                        if (t3.maxNdefBytes > 0) maxNdefBytes = t3.maxNdefBytes
                        if (t3.ndefBytes.isNotEmpty()) {
                            rawNdefBytes = t3.ndefBytes
                            usedNdefBytes = rawNdefBytes.size
                            parsedRecords = NdefCodec.decodeMessageBytes(rawNdefBytes)
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    try { nf.close() } catch (_: Exception) {}
                }
            }
        }
        NfcV.get(tag)?.let { nv ->
            historicalHex = NdefCodec.bytesToHex(byteArrayOf(nv.dsfId, nv.responseFlags))
            try {
                nv.connect()
                val sysInfoResp = TagLowLevelEngine.transceiveNfcVWithAddressFallback(nv, uidBytes, byteArrayOf(0x2B))
                val sysInfo = parseType5SystemInfo(sysInfoResp)
                if (sysInfo != null) {
                    totalPages = sysInfo.totalBlocks
                    pageSizeBytes = sysInfo.blockSizeBytes
                    val rawUserCap = (sysInfo.totalBlocks * sysInfo.blockSizeBytes - sysInfo.blockSizeBytes).coerceAtLeast(0)
                    if (maxNdefBytes == 0 && rawUserCap > 0) maxNdefBytes = rawUserCap
                }
                if (!isNdefFormatted) {
                    val t5 = TagLowLevelEngine.readType5NdefDirect(nv, uidBytes, sysInfo?.totalBlocks ?: 64)
                    if (t5 != null) {
                        isNdefFormatted = t5.hasNdefContainer
                        if (t5.maxNdefBytes > 0) maxNdefBytes = t5.maxNdefBytes
                        isWritable = t5.isWritable
                        if (t5.ndefBytes.isNotEmpty()) {
                            rawNdefBytes = t5.ndefBytes
                            usedNdefBytes = rawNdefBytes.size
                            parsedRecords = NdefCodec.decodeMessageBytes(rawNdefBytes)
                        }
                    } else {
                        isWritable = true
                    }
                }
            } catch (_: Exception) {
                if (!isNdefFormatted) isWritable = true
            } finally {
                try { nv.close() } catch (_: Exception) {}
            }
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
            ndefMaxSize = maxNdefBytes,
            isoDepGetVersion = isoDepVersion,
            uid = uidBytes
        )
        if (totalPages == 0) totalPages = chipFamily.defaultTotalPages
        val finalUserBytes = when {
            maxNdefBytes > 0 -> maxNdefBytes
            isoDepStorageBytes > 0 -> isoDepStorageBytes
            else -> chipFamily.defaultUserBytes
        }
        if (protection == TagMemoryProtection.UNKNOWN) {
            protection = if (!isWritable && isNdefFormatted) {
                TagMemoryProtection.READ_ONLY_LOCKED
            } else {
                TagMemoryProtection.NONE
            }
        }
        if (!isNdefFormatted &&
            (chipFamily == ChipFamily.MIFARE_CLASSIC_1K || chipFamily == ChipFamily.MIFARE_CLASSIC_4K) &&
            protection != TagMemoryProtection.READ_ONLY_LOCKED
        ) {
            isWritable = true
        }
        val tagStandardLabel = resolveTagStandardLabel(rawTechs)
        val memorySummary = formatMemorySummary(
            family = chipFamily,
            totalPages = totalPages,
            pageSizeBytes = pageSizeBytes,
            userBytes = finalUserBytes,
            context = context
        )

        return TagScanResult(
            id = UUID.randomUUID().toString(),
            timestampMs = nowMs,
            uidHex = uidHex,
            uidColonHex = uidColon,
            technologies = shortTechs,
            chipFamily = chipFamily,
            chipDisplayName = chipFamily.displayName,
            tagStandardLabel = tagStandardLabel,
            memorySummary = memorySummary,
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

    internal fun configBasePageForFamily(family: ChipFamily): Int = when (family) {
        ChipFamily.NTAG_210U -> 16
        ChipFamily.NTAG_212 -> 37
        ChipFamily.NTAG_213,
        ChipFamily.NTAG_213_TT,
        ChipFamily.NTAG_223_DNA,
        ChipFamily.NTAG_224_DNA -> 41
        ChipFamily.NTAG_215 -> 131
        ChipFamily.NTAG_216 -> 227
        else -> -1
    }

    private fun detectNtagProtection(
        nfcA: NfcA,
        p0to3: ByteArray?,
        family: ChipFamily,
        ndefWritable: Boolean
    ): TagMemoryProtection {
        val lock0 = p0to3?.getOrNull(10)?.toInt()?.and(0xFF) ?: 0
        val lock1 = p0to3?.getOrNull(11)?.toInt()?.and(0xFF) ?: 0
        val cc3 = p0to3?.getOrNull(15)?.toInt()?.and(0xFF) ?: 0

        if (!ndefWritable || cc3 == 0x0F || (lock0 == 0xFF && lock1 == 0xFF)) {
            return TagMemoryProtection.READ_ONLY_LOCKED
        }

        val cfg0Page = configBasePageForFamily(family)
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
