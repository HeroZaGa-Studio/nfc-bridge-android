package com.nfcbridge.tools.tasks

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.nfcbridge.tools.R
import com.nfcbridge.tools.model.TagScanResult
import com.nfcbridge.ui.settings.NfcBridgeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

@Serializable
enum class TaskTriggerType {
    ANY_TAG,
    BY_UID,
    BY_NDEF_CONTAINS
}

@Serializable
enum class TaskActionType {
    OPEN_URL,
    OPEN_APP,
    WEBHOOK_HTTP,
    SHOW_NOTIFICATION,
    SET_VOLUME_MODE,
    OPEN_WIFI_SETTINGS,
    OPEN_BLUETOOTH_SETTINGS,
    TOGGLE_SYNC_MODE
}

@Serializable
data class TagTaskRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val enabled: Boolean = true,
    val triggerType: TaskTriggerType = TaskTriggerType.ANY_TAG,
    val triggerFilter: String = "",
    val actionType: TaskActionType,
    val actionParam: String = "",
    val secondaryParam: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class SavedTaskProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val rules: List<TagTaskRule>,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class TaskExecutionLog(
    val timestampMs: Long,
    val ruleName: String,
    val success: Boolean,
    val detail: String,
    val id: String = UUID.randomUUID().toString()
)

/**
 * Motor de automatizaciones locales (`Tareas`) al escanear tags NFC cuando `Sync` está en OFF.
 */
class TasksEngine(
    private val context: Context?,
    private val rulesFile: File,
    private val onToggleSyncRequest: (String) -> Unit = {},
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val asyncIo: Boolean = false
) {
    constructor(
        context: Context,
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        asyncIo: Boolean = false,
        onToggleSyncRequest: (String) -> Unit
    ) : this(
        context = context.applicationContext,
        rulesFile = File(context.filesDir, "tools_tasks_rules.json"),
        onToggleSyncRequest = onToggleSyncRequest,
        scope = scope,
        asyncIo = asyncIo
    )

    private val lock = Any()
    private val fileLock = Any()
    private var rulesMutatedBeforeLoad = false
    private var profilesMutatedBeforeLoad = false
    private val profilesFile = File(rulesFile.parentFile ?: File("."), "tools_task_profiles.json")
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _tasksMasterEnabled = MutableStateFlow(true)
    val tasksMasterEnabled: StateFlow<Boolean> = _tasksMasterEnabled.asStateFlow()

    private val _rules = MutableStateFlow(if (asyncIo) emptyList() else loadRules())
    val rules: StateFlow<List<TagTaskRule>> = _rules.asStateFlow()

    private val _profiles = MutableStateFlow(if (asyncIo) emptyList() else loadProfiles())
    val profiles: StateFlow<List<SavedTaskProfile>> = _profiles.asStateFlow()

    private val _logs = MutableStateFlow<List<TaskExecutionLog>>(emptyList())
    val logs: StateFlow<List<TaskExecutionLog>> = _logs.asStateFlow()

    init {
        if (asyncIo) {
            scope.launch(Dispatchers.IO) {
                val loadedRules = loadRules()
                val loadedProfiles = loadProfiles()
                synchronized(lock) {
                    if (!rulesMutatedBeforeLoad && _rules.value.isEmpty() && loadedRules.isNotEmpty()) {
                        _rules.value = loadedRules
                    }
                    if (!profilesMutatedBeforeLoad && _profiles.value.isEmpty() && loadedProfiles.isNotEmpty()) {
                        _profiles.value = loadedProfiles
                    }
                }
            }
        }
    }

    fun setMasterEnabled(enabled: Boolean) {
        _tasksMasterEnabled.value = enabled
    }

    fun addOrUpdateRule(rule: TagTaskRule) {
        synchronized(lock) {
            rulesMutatedBeforeLoad = true
            val list = _rules.value.toMutableList()
            list.removeAll { it.id == rule.id }
            list.add(0, rule)
            _rules.value = list
            scheduleSaveRules(list)
        }
    }

    fun toggleRuleEnabled(id: String, enabled: Boolean) {
        synchronized(lock) {
            rulesMutatedBeforeLoad = true
            val list = _rules.value.map { if (it.id == id) it.copy(enabled = enabled) else it }
            _rules.value = list
            scheduleSaveRules(list)
        }
    }

    fun deleteRule(id: String) {
        synchronized(lock) {
            rulesMutatedBeforeLoad = true
            val list = _rules.value.filterNot { it.id == id }
            _rules.value = list
            scheduleSaveRules(list)
        }
    }

    fun clearRules() {
        synchronized(lock) {
            rulesMutatedBeforeLoad = true
            _rules.value = emptyList()
            scheduleSaveRules(emptyList())
        }
    }

    fun moveRule(id: String, delta: Int) {
        synchronized(lock) {
            rulesMutatedBeforeLoad = true
            val list = _rules.value.toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            val target = idx + delta
            if (idx >= 0 && target in list.indices) {
                val moved = list.removeAt(idx)
                list.add(target, moved)
                _rules.value = list
                scheduleSaveRules(list)
            }
        }
    }

    fun exportRulesJson(): String = json.encodeToString(_rules.value)

    fun saveProfile(name: String, defaultName: String = "Task Profile"): SavedTaskProfile {
        synchronized(lock) {
            profilesMutatedBeforeLoad = true
            val saved = SavedTaskProfile(
                name = name.trim().ifBlank { defaultName },
                rules = _rules.value.toList(),
                updatedAtMs = System.currentTimeMillis()
            )
            val updated = listOf(saved) + _profiles.value
            _profiles.value = updated
            scheduleSaveProfiles(updated)
            return saved
        }
    }

    fun loadProfile(profileId: String): Boolean {
        synchronized(lock) {
            val profile = _profiles.value.firstOrNull { it.id == profileId } ?: return false
            rulesMutatedBeforeLoad = true
            _rules.value = profile.rules
            scheduleSaveRules(profile.rules)
            return true
        }
    }

    fun deleteProfile(profileId: String) {
        synchronized(lock) {
            profilesMutatedBeforeLoad = true
            val updated = _profiles.value.filterNot { it.id == profileId }
            _profiles.value = updated
            scheduleSaveProfiles(updated)
        }
    }

    fun importRulesJson(raw: String): Int {
        val imported = json.decodeFromString<List<TagTaskRule>>(raw)
        if (imported.isEmpty()) return 0
        synchronized(lock) {
            rulesMutatedBeforeLoad = true
            val existingIds = _rules.value.map { it.id }.toSet()
            val merged = _rules.value + imported.filter { it.id !in existingIds }
            _rules.value = merged
            scheduleSaveRules(merged)
        }
        return imported.size
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun onTagScanned(scan: TagScanResult): Int {
        if (!_tasksMasterEnabled.value) return 0
        val matching = findMatchingRules(_rules.value, scan)
        matching.forEach { rule -> executeRuleAsync(rule, scan) }
        return matching.size
    }

    fun runRuleManually(rule: TagTaskRule) {
        executeRuleAsync(rule, null)
    }

    private fun executeRuleAsync(rule: TagTaskRule, scan: TagScanResult?) {
        scope.launch {
            val (ok, detail) = try {
                executeRuleSync(rule, scan)
            } catch (e: Exception) {
                false to (e.message ?: "Error")
            }
            val entry = TaskExecutionLog(
                timestampMs = System.currentTimeMillis(),
                ruleName = rule.name,
                success = ok,
                detail = detail
            )
            _logs.value = (listOf(entry) + _logs.value).take(40)
        }
    }

    private fun executeRuleSync(rule: TagTaskRule, scan: TagScanResult?): Pair<Boolean, String> {
        val ctx = context ?: return false to "No Android context"
        return when (rule.actionType) {
            TaskActionType.OPEN_URL -> {
                val raw = rule.actionParam.trim()
                val uri = if (raw.contains("://")) raw else "https://$raw"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(intent)
                true to ctx.getString(R.string.tools_task_res_url_opened, uri)
            }
            TaskActionType.OPEN_APP -> {
                val pkg = rule.actionParam.trim()
                val launch = ctx.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                } ?: return false to ctx.getString(R.string.tools_task_res_app_not_found, pkg)
                ctx.startActivity(launch)
                true to ctx.getString(R.string.tools_task_res_app_started, pkg)
            }
            TaskActionType.WEBHOOK_HTTP -> {
                val urlStr = rule.actionParam.trim()
                val method = rule.secondaryParam.ifBlank { "POST" }.uppercase()
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 5000
                    readTimeout = 5000
                    if (method == "POST") {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                }
                try {
                    if (method == "POST") {
                        val body = org.json.JSONObject().apply {
                            put("uid", scan?.uidHex ?: "MANUAL")
                            put("chip", scan?.chipDisplayName ?: "-")
                            put("rule", rule.name)
                        }.toString()
                        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    }
                    val code = conn.responseCode
                    (code in 200..299) to "HTTP $method -> $code"
                } finally {
                    conn.disconnect()
                }
            }
            TaskActionType.SHOW_NOTIFICATION -> {
                val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val ch = NotificationChannel(TASK_CHANNEL_ID, "NFC Bridge Tasks", NotificationManager.IMPORTANCE_DEFAULT)
                    mgr.createNotificationChannel(ch)
                }
                val title = rule.actionParam.ifBlank { rule.name }
                val body = rule.secondaryParam.ifBlank {
                    scan?.let { "Tag ${it.chipDisplayName} (${it.uidColonHex})" } ?: ctx.getString(R.string.tools_task_res_done)
                }
                val notif = NotificationCompat.Builder(ctx, TASK_CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.stat_notify_more)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setAutoCancel(true)
                    .build()
                mgr.notify((System.currentTimeMillis() % 100000).toInt(), notif)
                true to ctx.getString(R.string.tools_task_res_notif)
            }
            TaskActionType.SET_VOLUME_MODE -> {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val mode = rule.actionParam.trim().uppercase()
                when (mode) {
                    "SILENT" -> {
                        am.ringerMode = AudioManager.RINGER_MODE_SILENT
                        true to ctx.getString(R.string.tools_task_res_silent)
                    }
                    "VIBRATE" -> {
                        am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                        true to ctx.getString(R.string.tools_task_res_vibrate)
                    }
                    "NORMAL" -> {
                        am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                        true to ctx.getString(R.string.tools_task_res_normal)
                    }
                    else -> {
                        val pct = mode.toIntOrNull()?.coerceIn(0, 100)
                            ?: return false to ctx.getString(R.string.tools_task_res_vol_hint)
                        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        val target = (max * (pct / 100f)).toInt().coerceIn(0, max)
                        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                        true to ctx.getString(R.string.tools_task_res_vol_pct, pct)
                    }
                }
            }
            TaskActionType.OPEN_WIFI_SETTINGS -> {
                val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Settings.Panel.ACTION_WIFI
                } else {
                    Settings.ACTION_WIFI_SETTINGS
                }
                ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true to ctx.getString(R.string.tools_task_res_wifi)
            }
            TaskActionType.OPEN_BLUETOOTH_SETTINGS -> {
                ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true to ctx.getString(R.string.tools_task_res_bt)
            }
            TaskActionType.TOGGLE_SYNC_MODE -> {
                val arg = rule.actionParam.ifBlank { "ON" }.uppercase()
                onToggleSyncRequest(arg)
                true to ctx.getString(R.string.tools_task_res_sync, arg)
            }
        }
    }

    private fun scheduleSaveRules(list: List<TagTaskRule>) {
        if (asyncIo) {
            scope.launch(Dispatchers.IO) { saveRules(list) }
        } else {
            saveRules(list)
        }
    }

    private fun scheduleSaveProfiles(list: List<SavedTaskProfile>) {
        if (asyncIo) {
            scope.launch(Dispatchers.IO) { saveProfiles(list) }
        } else {
            saveProfiles(list)
        }
    }

    private fun loadRules(): List<TagTaskRule> {
        if (!rulesFile.exists()) return emptyList()
        return try {
            val raw = synchronized(fileLock) {
                if (!rulesFile.exists()) return emptyList()
                rulesFile.readText()
            }
            json.decodeFromString<List<TagTaskRule>>(raw)
        } catch (e: Exception) {
            NfcBridgeLog.logError("TasksEngine", "Failed to load task rules", e)
            emptyList()
        }
    }

    private fun saveRules(list: List<TagTaskRule>) {
        try {
            val encoded = json.encodeToString(list)
            synchronized(fileLock) { rulesFile.writeText(encoded) }
        } catch (e: Exception) {
            NfcBridgeLog.logError("TasksEngine", "Failed to save task rules", e)
        }
    }

    private fun loadProfiles(): List<SavedTaskProfile> {
        if (!profilesFile.exists()) return emptyList()
        return try {
            val raw = synchronized(fileLock) {
                if (!profilesFile.exists()) return emptyList()
                profilesFile.readText()
            }
            json.decodeFromString<List<SavedTaskProfile>>(raw)
        } catch (e: Exception) {
            NfcBridgeLog.logError("TasksEngine", "Failed to load task profiles", e)
            emptyList()
        }
    }

    private fun saveProfiles(list: List<SavedTaskProfile>) {
        try {
            val encoded = json.encodeToString(list)
            synchronized(fileLock) { profilesFile.writeText(encoded) }
        } catch (e: Exception) {
            NfcBridgeLog.logError("TasksEngine", "Failed to save task profiles", e)
        }
    }

    companion object {
        private const val TASK_CHANNEL_ID = "nfc_bridge_tools_tasks"

        fun findMatchingRules(rules: List<TagTaskRule>, scan: TagScanResult): List<TagTaskRule> {
            val normUid = scan.uidHex.replace(":", "").replace("-", "").uppercase()
            val ndefJoined = scan.ndefRecords.joinToString("\n") {
                "${it.summary} ${it.detailLines.joinToString(" ")}"
            }
            return rules.filter { rule ->
                if (!rule.enabled) return@filter false
                val encodedTaskTagMatch = ndefJoined.contains("nfcbridge://tasks") &&
                    ndefJoined.contains(rule.id)
                encodedTaskTagMatch || when (rule.triggerType) {
                    TaskTriggerType.ANY_TAG -> true
                    TaskTriggerType.BY_UID -> {
                        val expected = rule.triggerFilter.replace(":", "").replace("-", "").trim().uppercase()
                        expected.isNotEmpty() && normUid == expected
                    }
                    TaskTriggerType.BY_NDEF_CONTAINS -> {
                        val q = rule.triggerFilter.trim()
                        q.isNotEmpty() && ndefJoined.contains(q, ignoreCase = true)
                    }
                }
            }
        }
    }
}
