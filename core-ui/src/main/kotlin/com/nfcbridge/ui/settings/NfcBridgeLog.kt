package com.nfcbridge.ui.settings

import android.content.Context
import android.nfc.NfcAdapter
import android.os.Build
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registro circular en memoria + Logcat para depurar eventos de sesión NFC,
 * ReaderMode y ForegroundService.
 */
object NfcBridgeLog {
    private const val TAG = "NFCBridge"
    private const val MAX_LINES = 100
    private val lock = Any()
    private val entries = ArrayDeque<String>(MAX_LINES)
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    @Volatile
    private var appVersionLabel: String = "0.1.1"

    @Volatile
    private var appBuildId: String = ""

    fun setBuildInfo(versionLabel: String, buildId: String) {
        appVersionLabel = versionLabel
        appBuildId = buildId
    }

    fun log(category: String, message: String) {
        val ts = synchronized(lock) { timeFormat.format(Date()) }
        val line = "$ts [$category] $message"
        try {
            Log.i(TAG, line)
        } catch (_: Throwable) {}
        synchronized(lock) {
            if (entries.size >= MAX_LINES) {
                entries.removeFirst()
            }
            entries.addLast(line)
        }
    }

    fun getEntries(): List<String> = synchronized(lock) { entries.toList() }

    fun clear() = synchronized(lock) { entries.clear() }

    fun buildDiagnosticText(context: Context, state: AppSettingsState): String {
        val appCtx = context.applicationContext
        val nfcAdapter = NfcAdapter.getDefaultAdapter(appCtx)

        return buildString {
            appendLine("=== NFC Bridge Debug Snapshot ===")
            appendLine("Version: $appVersionLabel${if (appBuildId.isNotBlank()) " | Build: $appBuildId" else ""}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.BRAND} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Package: ${appCtx.packageName}")
            appendLine("NFC available=${nfcAdapter != null} enabled=${nfcAdapter?.isEnabled}")
            appendLine("Pref readOnly=${state.readOnlyMode} vibrate=${state.vibrateOnTag} sound=${state.soundConfirmation}")
            appendLine("--- Recent Events (${entries.size}) ---")
            val snapshot = getEntries()
            if (snapshot.isEmpty()) {
                appendLine(context.getString(com.nfcbridge.ui.R.string.diag_log_no_events))
            } else {
                snapshot.forEach { appendLine(it) }
            }
        }
    }
}
