package com.nfcbridge.tools.ui

import android.content.Context
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.tools.nfc.NfcIoClass

internal data class AdvancedCommandPreset(
    val title: String,
    val subtitle: String? = null,
    val hex: String,
    val ioClass: NfcIoClass,
    val savedId: String? = null
)

internal data class AdvancedCommandCategory(
    val id: String,
    val title: String,
    val items: List<AdvancedCommandPreset>
)

internal fun buildStaticAdvancedCommandCategories(context: Context): List<AdvancedCommandCategory> = listOf(
    AdvancedCommandCategory(
        id = "general",
        title = context.getString(ToolsR.string.tools_other_cat_general),
        items = listOf(
            AdvancedCommandPreset("GET_VERSION", context.getString(ToolsR.string.tools_other_preset_get_version), "60", NfcIoClass.NFC_A),
            AdvancedCommandPreset(context.getString(ToolsR.string.tools_other_preset_read0_title), context.getString(ToolsR.string.tools_other_preset_read0), "30 00", NfcIoClass.NFC_A),
            AdvancedCommandPreset("READ Page 4 (NDEF)", context.getString(ToolsR.string.tools_other_preset_read4), "30 04", NfcIoClass.NFC_A),
            AdvancedCommandPreset("READ_SIG", context.getString(ToolsR.string.tools_other_preset_sig), "3C 00", NfcIoClass.NFC_A),
            AdvancedCommandPreset("READ_CNT", context.getString(ToolsR.string.tools_other_preset_cnt), "39 02", NfcIoClass.NFC_A),
            AdvancedCommandPreset("SELECT PPSE", context.getString(ToolsR.string.tools_other_preset_ppse), "00 A4 04 00 0E 32 50 41 59 2E 53 59 53 2E 44 44 46 30 31 00", NfcIoClass.ISO_DEP),
            AdvancedCommandPreset("SELECT NDEF AID", context.getString(ToolsR.string.tools_other_preset_ndef_aid), "00 A4 04 00 07 D2 76 00 00 85 01 01 00", NfcIoClass.ISO_DEP),
            AdvancedCommandPreset("GET CHALLENGE", context.getString(ToolsR.string.tools_other_preset_challenge), "00 84 00 00 08", NfcIoClass.ISO_DEP),
            AdvancedCommandPreset("GET SYSTEM INFO", context.getString(ToolsR.string.tools_other_preset_sysinfo), "02 2B", NfcIoClass.NFC_V),
            AdvancedCommandPreset("POLLING FeliCa", context.getString(ToolsR.string.tools_other_preset_felica), "06 00 FF FF 00 00", NfcIoClass.NFC_F)
        )
    ),
    AdvancedCommandCategory(
        id = "type2",
        title = "Tag Type 2 (ISO 14443-3A)",
        items = listOf(
            AdvancedCommandPreset("Read 16 bytes (eg: from block 0x04)", hex = "30:04", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("Write 4 bytes (eg: FF:FF:FF:FF on block 0x04)", hex = "A2:04:FF:FF:FF:FF", ioClass = NfcIoClass.NFC_A)
        )
    ),
    AdvancedCommandCategory(
        id = "type5",
        title = "Tag Type 5 (ISO 15693)",
        items = listOf(
            AdvancedCommandPreset("Read single block (eg: block 0x00)", hex = "02:20:00", ioClass = NfcIoClass.NFC_V),
            AdvancedCommandPreset("Read multiple block (eg: 4 blocks from 0x00)", hex = "02:23:00:04", ioClass = NfcIoClass.NFC_V),
            AdvancedCommandPreset("Write single block (eg: FF:FF:FF:FF on block 0x00)", hex = "02:21:00:FF:FF:FF:FF", ioClass = NfcIoClass.NFC_V),
            AdvancedCommandPreset("Lock block (eg: block 00)", hex = "02:22:00", ioClass = NfcIoClass.NFC_V),
            AdvancedCommandPreset("Get info", hex = "02:2B", ioClass = NfcIoClass.NFC_V)
        )
    ),
    AdvancedCommandCategory(
        id = "nxp",
        title = "NXP",
        items = listOf(
            AdvancedCommandPreset("NTAG21x: Read signature", hex = "3C:00", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG21x: Read counter", hex = "39:02", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG21x: Get product version", hex = "60", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG21x: Read multiple pages (eg: 04 to 08)", hex = "3A:04:08", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG213: NFC counter ON (ACCESS: 0x10)", hex = "A2:2A:10:05:00:00", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG215: NFC counter ON (ACCESS: 0x10)", hex = "A2:84:10:05:00:00", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG216: NFC counter ON (ACCESS: 0x10)", hex = "A2:E4:10:05:00:00", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG213: NFC counter OFF (ACCESS: 0x00)", hex = "A2:2A:00:05:00:00", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG215: NFC counter OFF (ACCESS: 0x00)", hex = "A2:84:00:05:00:00", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG216: NFC counter OFF (ACCESS: 0x00)", hex = "A2:E4:00:05:00:00", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG424 DNA: Read signature", hex = "00:A4:04:00:07:D2:76:00:00:85:01:00,90:3C:00:00:01:00:00", ioClass = NfcIoClass.ISO_DEP),
            AdvancedCommandPreset("NTAG213 TT: Tag Tamper ON (TT: 0x02)", hex = "A2:29:00:02:00:FF", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG213 TT: Tag Tamper OFF (TT: 0x00)", hex = "A2:29:00:00:00:FF", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("NTAG213 TT: Tag Tamper STATUS", hex = "A4:00", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("MIFARE Ultralight EV1 48b: Format NDEF", hex = "A2:03:E1:10:06:00,A2:04:03:04:D8:00,A2:05:00:00:FE:00", ioClass = NfcIoClass.NFC_A),
            AdvancedCommandPreset("MIFARE Ultralight EV1 128b: Format NDEF", hex = "A2:03:E1:10:10:00,A2:04:03:04:D8:00,A2:05:00:00:FE:00", ioClass = NfcIoClass.NFC_A)
        )
    ),
    AdvancedCommandCategory(
        id = "em",
        title = "EM Microelectronic",
        items = listOf(
            AdvancedCommandPreset("Read System Configuration (64bits)", hex = "02:20:60:00:00:00:00:00:00:00:00", ioClass = NfcIoClass.NFC_V),
            AdvancedCommandPreset("Activate HF Crypto Mode", hex = "02:21:60:00:00:00:00:01:00:00:00", ioClass = NfcIoClass.NFC_V),
            AdvancedCommandPreset("Read Tamper Alarm - V10 & V16", hex = "02:20:C2", ioClass = NfcIoClass.NFC_V),
            AdvancedCommandPreset("Read Tamper Alarm - V11 & V12", hex = "02:20:61", ioClass = NfcIoClass.NFC_V),
            AdvancedCommandPreset("V10 Personalization", hex = "02:21:60:00:00:00:80:F0:27:04:71,02:21:2F:00:00:00:00:00:00:00:F8,02:21:E1:40:17:09:03:00:FE:00,02:21:61:00:00:00:00:88:00:00:00,02:21:60:00:00:00:80:F1:27:04:71", ioClass = NfcIoClass.NFC_V),
            AdvancedCommandPreset("V16 Personalization", hex = "02:21:60:00:00:00:80:C0:07:01:61,02:21:61:01:80:00:00:80:00:00:01", ioClass = NfcIoClass.NFC_V),
            AdvancedCommandPreset("V11 Personalization", hex = "02:21:60:00:00:00:78:F0:07:3F:20,02:21:61:01:80:00:00:00:00:00:00", ioClass = NfcIoClass.NFC_V)
        )
    )
)
