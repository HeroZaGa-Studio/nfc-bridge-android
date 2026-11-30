package com.nfcbridge.ui.settings

import android.content.Context
import android.nfc.NfcAdapter
import android.os.Build
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Registro circular persistente en disco + Logcat para depurar eventos de sesión NFC,
 * navegación, ajustes, transporte y capturar crashes no controlados entre reinicios.
 */
object NfcBridgeLog {
    private const val TAG = "NFCBridge"
    private const val MAX_LINES = 1200
    private const val MAX_FILE_BYTES = 384 * 1024L
    private const val LOG_FILE_NAME = "nfc_bridge_logs.txt"

    private val lock = Any()
    private val fileLock = Any()
    private val entries = ArrayDeque<String>(MAX_LINES)
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "NfcBridgeLogWriter").apply { isDaemon = true }
    }

    @Volatile
    private var appVersionLabel: String = "0.1.1"

    @Volatile
    private var appBuildId: String = ""

    @Volatile
    private var logFile: File? = null

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    private var crashHandlerInstalled: Boolean = false

    @Volatile
    private var previousExceptionHandler: Thread.UncaughtExceptionHandler? = null

    fun init(context: Context) {
        val appCtx = context.applicationContext ?: return
        val file = File(appCtx.filesDir, LOG_FILE_NAME)
        val shouldLoadPersisted = synchronized(lock) {
            logFile = file
            if (!initialized) {
                initialized = true
                true
            } else {
                false
            }
        }
        installUncaughtExceptionHandler()
        if (shouldLoadPersisted) {
            ioExecutor.execute {
                loadPersistedEntriesAsync(file)
            }
            log(
                "App",
                "Session started pkg=${appCtx.packageName} ver=$appVersionLabel${if (appBuildId.isNotBlank()) " ($appBuildId)" else ""} android=${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
            )
        }
    }

    private fun installUncaughtExceptionHandler() {
        if (crashHandlerInstalled) return
        synchronized(lock) {
            if (crashHandlerInstalled) return
            previousExceptionHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                recordCrashSync(thread, throwable)
                try {
                    previousExceptionHandler?.uncaughtException(thread, throwable)
                } catch (_: Throwable) {
                }
            }
            crashHandlerInstalled = true
        }
    }

    fun logUnhandledCrash(thread: Thread, throwable: Throwable) {
        recordCrashSync(thread, throwable)
    }

    private fun recordCrashSync(thread: Thread, throwable: Throwable) {
        val ts = synchronized(lock) { timeFormat.format(Date()) }
        val stack = try {
            throwable.stackTraceToString().trimEnd().ifBlank {
                Log.getStackTraceString(throwable).trimEnd()
            }
        } catch (_: Throwable) {
            "${throwable.javaClass.name}: ${throwable.message ?: "null"}"
        }
        val crashBlock = buildString {
            appendLine("$ts [CRASH] Uncaught exception in thread '${thread.name}': ${throwable.javaClass.name}: ${throwable.message ?: "null"}")
            stack.lineSequence().forEach { traceLine ->
                appendLine("    $traceLine")
            }
        }.trimEnd()
        val lines = crashBlock.lines()

        try {
            Log.e(TAG, crashBlock)
        } catch (_: Throwable) {}

        synchronized(lock) {
            lines.forEach { line ->
                if (entries.size >= MAX_LINES) {
                    entries.removeFirst()
                }
                entries.addLast(line)
            }
        }
        val file = logFile
        if (file != null) {
            synchronized(fileLock) {
                try {
                    FileOutputStream(file, true).use { fos ->
                        fos.write((crashBlock + "\n").toByteArray(Charsets.UTF_8))
                        fos.flush()
                        try {
                            fos.fd.sync()
                        } catch (_: Throwable) {}
                    }
                    trimFileIfOversizedLocked(file)
                } catch (_: Throwable) {}
            }
        }
    }

    private fun loadPersistedEntriesAsync(file: File) {
        if (!file.exists()) return
        try {
            val allLines = synchronized(fileLock) {
                if (!file.exists()) return
                file.readLines(Charsets.UTF_8)
            }
            val tail = if (allLines.size > MAX_LINES) allLines.takeLast(MAX_LINES) else allLines
            synchronized(lock) {
                val startupLines = entries.toList()
                entries.clear()
                val combined = (tail + startupLines).takeLast(MAX_LINES)
                combined.forEach { entries.addLast(it) }
            }
            if (allLines.size > MAX_LINES) {
                synchronized(fileLock) {
                    rewriteFileLocked(file, tail)
                }
            }
        } catch (_: Throwable) {}
    }

    private fun trimFileIfOversizedLocked(file: File) {
        if (!file.exists() || file.length() <= MAX_FILE_BYTES) return
        val tail = synchronized(lock) { entries.toList() }
        rewriteFileLocked(file, tail)
    }

    private fun rewriteFileLocked(file: File, lines: List<String>) {
        try {
            FileOutputStream(file, false).use { fos ->
                if (lines.isNotEmpty()) {
                    fos.write((lines.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8))
                }
                fos.flush()
            }
        } catch (_: Throwable) {}
    }

    fun setBuildInfo(versionLabel: String, buildId: String) {
        appVersionLabel = versionLabel
        appBuildId = buildId
    }

    fun log(category: String, message: String) {
        val ts = synchronized(lock) { timeFormat.format(Date()) }
        val sanitized = message.replace('\n', ' ').replace('\r', ' ').trim()
        val line = "$ts [$category] $sanitized"
        try {
            Log.i(TAG, line)
        } catch (_: Throwable) {}
        appendLineAndPersist(line)
    }

    fun logError(category: String, message: String, throwable: Throwable? = null) {
        val ts = synchronized(lock) { timeFormat.format(Date()) }
        val suffix = if (throwable != null) {
            ": ${throwable.javaClass.simpleName}: ${throwable.message ?: "unknown"}"
        } else {
            ""
        }
        val line = "$ts [ERROR/$category] ${message.replace('\n', ' ').trim()}$suffix"
        try {
            Log.e(TAG, line, throwable)
        } catch (_: Throwable) {}
        appendLineAndPersist(line)
        if (throwable != null) {
            val traceSnippet = throwable.stackTraceToString()
                .lineSequence()
                .take(12)
                .joinToString(" | ") { it.trim() }
            if (traceSnippet.isNotBlank()) {
                appendLineAndPersist("$ts [TRACE/$category] $traceSnippet")
            }
        }
    }

    private fun appendLineAndPersist(line: String) {
        val targetFile: File?
        synchronized(lock) {
            if (entries.size >= MAX_LINES) {
                entries.removeFirst()
            }
            entries.addLast(line)
            targetFile = logFile
        }
        if (targetFile != null) {
            ioExecutor.execute {
                synchronized(fileLock) {
                    try {
                        FileOutputStream(targetFile, true).use { fos ->
                            fos.write((line + "\n").toByteArray(Charsets.UTF_8))
                            fos.flush()
                        }
                        trimFileIfOversizedLocked(targetFile)
                    } catch (_: Throwable) {}
                }
            }
        }
    }

    fun getEntries(errorsOnly: Boolean = false): List<String> = synchronized(lock) {
        if (!errorsOnly) {
            entries.toList()
        } else {
            filterErrorEntriesLocked()
        }
    }

    fun errorCount(): Int = synchronized(lock) {
        entries.count { isTimestampedEntry(it) && isErrorOrCrashLine(it) && !it.contains("[TRACE/") }
    }

    fun totalCount(): Int = synchronized(lock) {
        entries.size
    }

    fun hasRecordedCrash(): Boolean = synchronized(lock) {
        entries.any { it.contains("[CRASH]") || it.contains("[ERROR/") }
    }

    fun clear(context: Context? = null) {
        val file = synchronized(lock) {
            entries.clear()
            logFile ?: context?.applicationContext?.let { File(it.filesDir, LOG_FILE_NAME) }
        }
        if (file != null) {
            ioExecutor.execute {
                synchronized(fileLock) {
                    rewriteFileLocked(file, emptyList())
                }
            }
        }
        log("App", "Activity logs cleared by user")
    }

    private fun filterErrorEntriesLocked(): List<String> {
        val result = ArrayList<String>(entries.size)
        var inErrorBlock = false
        for (line in entries) {
            if (isTimestampedEntry(line)) {
                inErrorBlock = isErrorOrCrashLine(line)
                if (inErrorBlock) {
                    result.add(line)
                }
            } else if (inErrorBlock) {
                // Conservar todas las líneas indentadas del stack trace (`at ...`, `Caused by:`, etc.)
                result.add(line)
            } else if (isErrorOrCrashLine(line)) {
                result.add(line)
            }
        }
        return result
    }

    private fun isTimestampedEntry(line: String): Boolean {
        return line.length >= 24 &&
            line[4] == '-' &&
            line[7] == '-' &&
            line[10] == ' ' &&
            line[13] == ':' &&
            line[16] == ':' &&
            line[23] == ' '
    }

    private fun isErrorOrCrashLine(line: String): Boolean {
        return line.contains("[CRASH]") ||
            line.contains("[ERROR/") ||
            line.contains("[TRACE/") ||
            line.contains("failed", ignoreCase = true) ||
            line.contains("error", ignoreCase = true) ||
            line.contains("err=", ignoreCase = true) ||
            line.contains("Excepción", ignoreCase = true) ||
            line.contains("Exception", ignoreCase = true)
    }

    fun buildDiagnosticText(
        context: Context,
        state: AppSettingsState,
        errorsOnly: Boolean = false
    ): String {
        val appCtx = context.applicationContext ?: context
        val nfcAdapter = try {
            NfcAdapter.getDefaultAdapter(appCtx)
        } catch (_: Throwable) {
            null
        }
        val snapshot = getEntries(errorsOnly = errorsOnly)

        return buildString {
            appendLine("=== NFC Bridge Debug Snapshot ===")
            appendLine("Version: $appVersionLabel${if (appBuildId.isNotBlank()) " | Build: $appBuildId" else ""}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.BRAND} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Package: ${appCtx.packageName}")
            appendLine("Mobile ID: ${state.mobileId} | Name: ${state.deviceName}")
            appendLine("NFC available=${nfcAdapter != null} enabled=${nfcAdapter?.isEnabled}")
            appendLine("UI: theme=${state.themeMode.name} dynamic=${state.dynamicColors} pureBlack=${state.pureBlackBackground} lang=${state.language}")
            appendLine("Prefs: readOnly=${state.readOnlyMode} vibrate=${state.vibrateOnTag} sound=${state.soundConfirmation} autoReconnect=${state.autoReconnect} autoUsb=${state.autoUsbPriority} keepNotif=${state.keepNotificationOnDisconnect}")
            val headerLabel = if (errorsOnly) "Errors & Crashes" else "Recent Events"
            appendLine("--- $headerLabel (${snapshot.size}/${totalCount()}) ---")
            if (snapshot.isEmpty()) {
                appendLine(
                    try {
                        context.getString(com.nfcbridge.ui.R.string.diag_log_no_events)
                    } catch (_: Throwable) {
                        "No recorded events yet"
                    }
                )
            } else {
                snapshot.forEach { appendLine(it) }
            }
        }
    }
}
