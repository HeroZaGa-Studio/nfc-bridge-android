package com.nfcbridge.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.os.Build
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registro circular en memoria + Logcat para depurar eventos de sesión NFC,
 * ReaderMode, ForegroundService y despacho en segundo plano (`NfcBackgroundDispatchActivity`).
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
        val pm = appCtx.packageManager
        val bgComponent = ComponentName(appCtx.packageName, "com.nfcbridge.bridge.nfc.NfcBackgroundDispatchActivity")
        val compState = try {
            when (pm.getComponentEnabledSetting(bgComponent)) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> "DEFAULT"
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> "ENABLED"
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> "DISABLED"
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER -> "DISABLED_USER"
                else -> "OTHER"
            }
        } catch (e: Exception) {
            "ERR(${e.message})"
        }

        val tagHandlers = try {
            val intent = Intent(NfcAdapter.ACTION_TAG_DISCOVERED).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                .joinToString { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
                .ifBlank { "<none>" }
        } catch (e: Exception) {
            "ERR(${e.message})"
        }

        val nfcAdapter = NfcAdapter.getDefaultAdapter(appCtx)
        val bgOpMode = BackgroundPopupPermissionHelper.getBackgroundPopupOpMode(appCtx)
        val bgAllowed = BackgroundPopupPermissionHelper.isBackgroundPopupAllowed(appCtx)

        return buildString {
            appendLine("=== NFC Bridge Debug Snapshot ===")
            appendLine("Version: $appVersionLabel${if (appBuildId.isNotBlank()) " | Build: $appBuildId" else ""}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.BRAND} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Package: ${appCtx.packageName}")
            appendLine("NFC available=${nfcAdapter != null} enabled=${nfcAdapter?.isEnabled}")
            appendLine("Pref readWhenMinimized=${state.readWhenMinimized}")
            appendLine("Xiaomi/HyperOS=${BackgroundPopupPermissionHelper.isXiaomiOrMiui()} op10021Mode=$bgOpMode allowed=$bgAllowed")
            appendLine("BgDispatchComponentState=$compState")
            appendLine("Query TAG_DISCOVERED=$tagHandlers")
            appendLine("--- Recent Events (${entries.size}) ---")
            val snapshot = getEntries()
            if (snapshot.isEmpty()) {
                appendLine("(sin eventos aún)")
            } else {
                snapshot.forEach { appendLine(it) }
            }
        }
    }
}
