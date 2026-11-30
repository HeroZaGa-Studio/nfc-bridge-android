package com.nfcbridge.tools.model

import kotlinx.serialization.Serializable

enum class ChipFamily(
    val displayName: String,
    val defaultUserBytes: Int,
    val defaultTotalPages: Int,
    val maxUserPage: Int? = null,
    val configBasePage: Int = -1
) {
    NTAG_210("NTAG210", 48, 20, maxUserPage = 15),
    NTAG_210U("NTAG210µ", 48, 20, maxUserPage = 15, configBasePage = 16),
    NTAG_212("NTAG212", 128, 41, maxUserPage = 35, configBasePage = 37),
    NTAG_213("NTAG213", 144, 45, maxUserPage = 39, configBasePage = 41),
    NTAG_213_TT("NTAG213 TagTamper", 144, 45, maxUserPage = 39, configBasePage = 41),
    NTAG_215("NTAG215", 504, 135, maxUserPage = 129, configBasePage = 131),
    NTAG_216("NTAG216", 888, 231, maxUserPage = 225, configBasePage = 227),
    NTAG_223_DNA("NTAG 223 DNA", 144, 45, maxUserPage = 39, configBasePage = 41),
    NTAG_224_DNA("NTAG 224 DNA", 144, 45, maxUserPage = 39, configBasePage = 41),
    NTAG_I2C_1K("NTAG I²C 1K", 888, 232, maxUserPage = 225),
    NTAG_I2C_PLUS_2K("NTAG I²C plus 2K", 1904, 232, maxUserPage = 225),
    NTAG_424_DNA("NTAG 424 DNA", 256, 0),
    NTAG_21X_UNKNOWN("NTAG 21x", 144, 45),
    MIFARE_ULTRALIGHT("MIFARE Ultralight", 48, 16, maxUserPage = 15),
    MIFARE_ULTRALIGHT_C("MIFARE Ultralight C", 144, 48),
    MIFARE_CLASSIC_1K("MIFARE Classic 1K", 752, 64),
    MIFARE_CLASSIC_4K("MIFARE Classic 4K", 3440, 256),
    MIFARE_DESFIRE("MIFARE DESFire", 0, 0),
    MIFARE_DESFIRE_EV2("MIFARE DESFire EV2", 0, 0),
    MIFARE_DESFIRE_EV3("MIFARE DESFire EV3", 0, 0),
    ST25_TA("ST25TA (Type 4)", 0, 0),
    ST25_TV("ST25TV (Type 5)", 256, 64),
    ISO_DEP("ISO-DEP (ISO 14443-4)", 0, 0),
    FELICA("FeliCa (NFC-F)", 2048, 0),
    ISO_15693("ISO 15693 (NFC-V)", 256, 64),
    UNKNOWN("NFC Tag", 0, 0)
}

enum class TagMemoryProtection {
    NONE,
    PASSWORD_PROTECTED,
    READ_ONLY_LOCKED,
    PARTIAL_LOCKED,
    UNKNOWN
}

enum class NdefRecordCategory {
    BASICS_WEB,
    COMMUNICATION,
    GEOLOCATION,
    CONNECTIVITY_TECH
}

enum class NdefRecordType(val category: NdefRecordCategory) {
    // Básicos y Web
    TEXT(NdefRecordCategory.BASICS_WEB),
    URI(NdefRecordCategory.BASICS_WEB),
    CUSTOM_URI(NdefRecordCategory.BASICS_WEB),
    MULTI_LINK(NdefRecordCategory.BASICS_WEB),
    SEARCH(NdefRecordCategory.BASICS_WEB),
    PAYMENT_LINK(NdefRecordCategory.BASICS_WEB),
    SOCIAL(NdefRecordCategory.BASICS_WEB),
    VIDEO(NdefRecordCategory.BASICS_WEB),
    FILE_LINK(NdefRecordCategory.BASICS_WEB),
    APPLICATION(NdefRecordCategory.BASICS_WEB),

    // Comunicación
    EMAIL(NdefRecordCategory.COMMUNICATION),
    VCARD(NdefRecordCategory.COMMUNICATION),
    PHONE(NdefRecordCategory.COMMUNICATION),
    SMS(NdefRecordCategory.COMMUNICATION),
    EMERGENCY(NdefRecordCategory.COMMUNICATION),

    // Geolocalización
    LOCATION(NdefRecordCategory.GEOLOCATION),
    CUSTOM_LOCATION(NdefRecordCategory.GEOLOCATION),
    ADDRESS(NdefRecordCategory.GEOLOCATION),
    DESTINATION_ADDRESS(NdefRecordCategory.GEOLOCATION),
    PROXIMITY_SEARCH(NdefRecordCategory.GEOLOCATION),
    STREET_VIEW(NdefRecordCategory.GEOLOCATION),

    // Conectividad y Técnicos
    BLUETOOTH_OOB(NdefRecordCategory.CONNECTIVITY_TECH),
    WIFI_WSC(NdefRecordCategory.CONNECTIVITY_TECH),
    PRINT_3D_FILAMENT(NdefRecordCategory.CONNECTIVITY_TECH),
    MIME_CUSTOM(NdefRecordCategory.CONNECTIVITY_TECH),
    EXTERNAL_TYPE(NdefRecordCategory.CONNECTIVITY_TECH),

    // Decodificados solo lectura / especiales
    SMART_POSTER(NdefRecordCategory.BASICS_WEB),
    UNKNOWN_RAW(NdefRecordCategory.CONNECTIVITY_TECH)
}

@Serializable
data class NdefRecordSpec(
    val id: String = "",
    val type: NdefRecordType,
    val fields: Map<String, String> = emptyMap(),
    val rawPayloadHex: String = ""
)

@Serializable
data class ParsedNdefRecord(
    val index: Int,
    val type: NdefRecordType,
    val tnf: Short,
    val typeLabel: String,
    val summary: String,
    val detailLines: List<String> = emptyList(),
    val rawPayloadHex: String = "",
    val totalByteSize: Int = 0,
    val editableSpec: NdefRecordSpec? = null
)

@Serializable
data class TagScanResult(
    val id: String,
    val timestampMs: Long,
    val uidHex: String,
    val uidColonHex: String,
    val technologies: List<String>,
    val chipFamily: ChipFamily,
    val chipDisplayName: String,
    val tagStandardLabel: String = "",
    val memorySummary: String = "",
    val atqaHex: String = "",
    val sakHex: String = "",
    val historicalHex: String = "",
    val totalUserBytes: Int = 0,
    val maxNdefBytes: Int = 0,
    val usedNdefBytes: Int = 0,
    val isNdefFormatted: Boolean = false,
    val isWritable: Boolean = true,
    val canMakeReadOnly: Boolean = false,
    val protection: TagMemoryProtection = TagMemoryProtection.UNKNOWN,
    val ndefRecords: List<ParsedNdefRecord> = emptyList(),
    val rawNdefHex: String = "",
    val totalPages: Int = 0,
    val pageSizeBytes: Int = 4,
    val readError: String? = null
)

@Serializable
data class TagProfile(
    val id: String,
    val name: String,
    val notes: String = "",
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val records: List<NdefRecordSpec>
)

data class WriteOperationResult(
    val success: Boolean,
    val bytesWritten: Int = 0,
    val verifiedAfterWrite: Boolean = false,
    val message: String = "",
    val incompleteRepairHint: Boolean = false
)

data class TagMemoryPage(
    val pageIndex: Int,
    val bytes: ByteArray,
    val label: String = ""
) {
    override fun equals(other: Any?): Boolean =
        other is TagMemoryPage && pageIndex == other.pageIndex && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = 31 * pageIndex + bytes.contentHashCode()
}

data class TagMemoryDumpResult(
    val success: Boolean,
    val uidHex: String = "",
    val chipFamily: ChipFamily = ChipFamily.UNKNOWN,
    val pageSizeBytes: Int = 4,
    val pages: List<TagMemoryPage> = emptyList(),
    val rawDump: ByteArray = ByteArray(0),
    val error: String? = null
) {
    override fun equals(other: Any?): Boolean =
        other is TagMemoryDumpResult &&
            success == other.success &&
            uidHex == other.uidHex &&
            rawDump.contentEquals(other.rawDump)

    override fun hashCode(): Int = 31 * uidHex.hashCode() + rawDump.contentHashCode()
}
