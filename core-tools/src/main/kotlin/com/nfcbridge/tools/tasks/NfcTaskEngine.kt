package com.nfcbridge.tools.tasks

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.nfcbridge.tools.ndef.ParsedNdefRecord
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class TaskActionType(val label: String) {
    OPEN_URL("Abrir enlace URL"),
    COPY_CLIPBOARD("Copiar texto al portapapeles"),
    LAUNCH_APP("Abrir aplicación"),
    TOGGLE_BRIDGE("Alternar puente PC")
}

data class NfcAutomationRule(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val triggerUid: String, // Empty = any NFC tag
    val actionType: TaskActionType,
    val actionPayload: String,
    val enabled: Boolean = true
)

data class TaskExecutionLog(
    val ruleName: String,
    val tagUid: String,
    val resultSummary: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Local NFC automation rule persistence and execution engine for the "Tareas" tab.
 */
class NfcTaskEngine(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadRules(): List<NfcAutomationRule> {
        val raw = prefs.getString(KEY_RULES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        NfcAutomationRule(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            triggerUid = obj.optString("triggerUid", ""),
                            actionType = runCatching {
                                TaskActionType.valueOf(obj.getString("actionType"))
                            }.getOrDefault(TaskActionType.COPY_CLIPBOARD),
                            actionPayload = obj.optString("actionPayload", ""),
                            enabled = obj.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveRules(rules: List<NfcAutomationRule>) {
        val arr = JSONArray()
        rules.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("triggerUid", r.triggerUid)
                    put("actionType", r.actionType.name)
                    put("actionPayload", r.actionPayload)
                    put("enabled", r.enabled)
                }
            )
        }
        prefs.edit().putString(KEY_RULES, arr.toString()).apply()
    }

    /**
     * Evaluates all enabled rules against an observed tag tap and executes matching actions.
     */
    fun executeMatchingRules(
        rules: List<NfcAutomationRule>,
        tagUid: String,
        records: List<ParsedNdefRecord>,
        onToggleBridgeRequested: () -> Unit
    ): List<TaskExecutionLog> {
        val normalizedUid = tagUid.trim().uppercase()
        val matched = rules.filter { rule ->
            rule.enabled && (rule.triggerUid.isBlank() ||
                rule.triggerUid.trim().uppercase() == normalizedUid)
        }

        return matched.map { rule ->
            val outcome = executeSingleRule(rule, records, onToggleBridgeRequested)
            TaskExecutionLog(
                ruleName = rule.name,
                tagUid = tagUid,
                resultSummary = outcome
            )
        }
    }

    private fun executeSingleRule(
        rule: NfcAutomationRule,
        records: List<ParsedNdefRecord>,
        onToggleBridgeRequested: () -> Unit
    ): String {
        return when (rule.actionType) {
            TaskActionType.OPEN_URL -> {
                val targetUrl = rule.actionPayload.ifBlank {
                    records.filterIsInstance<ParsedNdefRecord.UriRecord>().firstOrNull()?.uri.orEmpty()
                }
                if (targetUrl.isBlank()) {
                    "Sin URL configurada ni en la etiqueta"
                } else {
                    val launched = runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        appContext.startActivity(intent)
                    }.isSuccess
                    if (launched) "Abierto: $targetUrl" else "No se pudo abrir $targetUrl"
                }
            }

            TaskActionType.COPY_CLIPBOARD -> {
                val text = rule.actionPayload.ifBlank {
                    records.firstOrNull()?.summary ?: "Etiqueta NFC"
                }
                val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("NFC Bridge Task", text))
                "Copiado al portapapeles: ${text.take(40)}"
            }

            TaskActionType.LAUNCH_APP -> {
                val pkg = rule.actionPayload.trim()
                val launch = appContext.packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    appContext.startActivity(launch)
                    "Iniciada app: $pkg"
                } else {
                    "Paquete no instalado: $pkg"
                }
            }

            TaskActionType.TOGGLE_BRIDGE -> {
                onToggleBridgeRequested()
                "Estado de Puente PC alternado"
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "nfc_tools_tasks_v1"
        private const val KEY_RULES = "automation_rules_json"
    }
}
