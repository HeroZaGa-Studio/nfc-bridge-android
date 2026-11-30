package com.nfcbridge.tools.nfc.ops

import android.content.Context
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import android.nfc.tech.TagTechnology
import androidx.annotation.StringRes
import com.nfcbridge.tools.R
import com.nfcbridge.tools.nfc.NfcIoClass

internal fun tagStr(
    context: Context?,
    @StringRes resId: Int,
    fallback: String,
    vararg args: Any
): String = if (context != null) {
    if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args)
} else {
    fallback
}

internal object RawTransceiveEngine {

    fun sendRawCommandSequence(
        tag: Tag,
        commands: List<ByteArray>,
        ioClass: NfcIoClass = NfcIoClass.AUTO,
        timeoutMs: Int = 1500,
        context: Context? = null
    ): List<Pair<ByteArray, Result<ByteArray>>> {
        if (commands.isEmpty()) return emptyList()
        if (commands.size == 1 && commands[0].isEmpty()) {
            val msg = tagStr(context, R.string.tools_tag_err_raw_empty, "Empty command")
            return listOf(commands[0] to Result.failure(IllegalArgumentException(msg)))
        }
        val effectiveClass = if (ioClass == NfcIoClass.AUTO) {
            when {
                IsoDep.get(tag) != null -> NfcIoClass.ISO_DEP
                NfcA.get(tag) != null -> NfcIoClass.NFC_A
                NfcB.get(tag) != null -> NfcIoClass.NFC_B
                NfcF.get(tag) != null -> NfcIoClass.NFC_F
                NfcV.get(tag) != null -> NfcIoClass.NFC_V
                else -> {
                    val msg = tagStr(context, R.string.tools_tag_err_no_nfc_tech, "No compatible NFC technology")
                    return listOf(commands[0] to Result.failure(IllegalStateException(msg)))
                }
            }
        } else ioClass

        fun missingMsg(techName: String): String =
            tagStr(context, R.string.tools_tag_err_tech_unsupported, "Tag does not support $techName", techName)

        return when (effectiveClass) {
            NfcIoClass.NFC_A -> runTechSequence(NfcA.get(tag), missingMsg("NfcA"), commands) { t, c ->
                t.timeout = timeoutMs
                t.transceive(c)
            }
            NfcIoClass.NFC_B -> runTechSequence(NfcB.get(tag), missingMsg("NfcB"), commands) { t, c ->
                t.transceive(c)
            }
            NfcIoClass.NFC_F -> runTechSequence(NfcF.get(tag), missingMsg("NfcF"), commands) { t, c ->
                t.timeout = timeoutMs
                t.transceive(c)
            }
            NfcIoClass.NFC_V -> runTechSequence(NfcV.get(tag), missingMsg("NfcV"), commands) { t, c ->
                t.transceive(c)
            }
            NfcIoClass.ISO_DEP -> runTechSequence(IsoDep.get(tag), missingMsg("IsoDep"), commands) { t, c ->
                t.timeout = timeoutMs
                t.transceive(c)
            }
            NfcIoClass.MIFARE_CLASSIC -> runTechSequence(MifareClassic.get(tag), missingMsg("MifareClassic"), commands) { t, c ->
                t.timeout = timeoutMs
                t.transceive(c)
            }
            NfcIoClass.MIFARE_ULTRALIGHT -> runTechSequence(MifareUltralight.get(tag), missingMsg("MifareUltralight"), commands) { t, c ->
                t.timeout = timeoutMs
                t.transceive(c)
            }
            NfcIoClass.AUTO -> emptyList()
        }
    }

    private inline fun <T : TagTechnology> runTechSequence(
        tech: T?,
        missingMsg: String,
        commands: List<ByteArray>,
        transceive: (T, ByteArray) -> ByteArray
    ): List<Pair<ByteArray, Result<ByteArray>>> {
        if (tech == null) {
            return listOf(commands.first() to Result.failure(IllegalStateException(missingMsg)))
        }
        val results = mutableListOf<Pair<ByteArray, Result<ByteArray>>>()
        try {
            tech.connect()
            for (cmd in commands) {
                val stepResult = try {
                    Result.success(transceive(tech, cmd))
                } catch (e: Exception) {
                    Result.failure(e)
                }
                results += cmd to stepResult
                if (stepResult.isFailure) break
            }
        } catch (e: Exception) {
            if (results.isEmpty()) {
                results += commands.first() to Result.failure(e)
            }
        } finally {
            try { tech.close() } catch (_: Exception) {}
        }
        return results
    }
}
