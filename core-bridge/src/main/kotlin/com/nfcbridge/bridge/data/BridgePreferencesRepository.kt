package com.nfcbridge.bridge.data

import android.content.Context
import android.content.SharedPreferences
import com.nfcbridge.bridge.model.BridgeConfig
import com.nfcbridge.bridge.model.PairedComputer
import com.nfcbridge.bridge.model.TransportType
import com.nfcbridge.protocol.ProtocolConstants
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local SharedPreferences repository persisting paired Windows PCs, active selection,
 * and Stitch visual/hardware preferences across sessions.
 */
class BridgePreferencesRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadComputers(): List<PairedComputer> {
        val raw = prefs.getString(KEY_COMPUTERS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        PairedComputer(
                            uuid = obj.getString("uuid"),
                            name = obj.getString("name"),
                            host = obj.getString("host"),
                            port = obj.optInt("port", ProtocolConstants.DEFAULT_TCP_PORT),
                            preferredTransport = runCatching {
                                TransportType.valueOf(obj.optString("transport", TransportType.TCP_WIFI.name))
                            }.getOrDefault(TransportType.TCP_WIFI),
                            bluetoothAddress = obj.optString("btAddress", ""),
                            certFingerprint = obj.optString("fingerprint", ""),
                            lastSeenEpochMs = obj.optLong("lastSeen", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveComputers(computers: List<PairedComputer>) {
        val array = JSONArray()
        computers.forEach { pc ->
            array.put(
                JSONObject().apply {
                    put("uuid", pc.uuid)
                    put("name", pc.name)
                    put("host", pc.host)
                    put("port", pc.port)
                    put("transport", pc.preferredTransport.name)
                    put("btAddress", pc.bluetoothAddress)
                    put("fingerprint", pc.certFingerprint)
                    put("lastSeen", pc.lastSeenEpochMs)
                }
            )
        }
        prefs.edit().putString(KEY_COMPUTERS, array.toString()).apply()
    }

    fun loadActiveComputerUuid(): String? = prefs.getString(KEY_ACTIVE_UUID, null)

    fun saveActiveComputerUuid(uuid: String?) {
        prefs.edit().apply {
            if (uuid == null) remove(KEY_ACTIVE_UUID) else putString(KEY_ACTIVE_UUID, uuid)
        }.apply()
    }

    fun loadConfig(): BridgeConfig {
        val hasCustomAccent = prefs.contains(KEY_CUSTOM_ACCENT)
        val transportName = prefs.getString(KEY_PREFERRED_TRANSPORT, TransportType.TCP_WIFI.name)
        return BridgeConfig(
            autoSleepFaceDown = prefs.getBoolean(KEY_AUTO_SLEEP, true),
            vibrateOnTag = prefs.getBoolean(KEY_VIBRATE, true),
            usbPriorityAutoSwitch = prefs.getBoolean(KEY_USB_PRIORITY, true),
            useDynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false),
            useOledBlack = prefs.getBoolean(KEY_OLED_BLACK, false),
            customAccentArgb = if (hasCustomAccent) prefs.getInt(KEY_CUSTOM_ACCENT, 0) else null,
            preferredTransport = runCatching {
                TransportType.valueOf(transportName ?: TransportType.TCP_WIFI.name)
            }.getOrDefault(TransportType.TCP_WIFI)
        )
    }

    fun saveConfig(config: BridgeConfig) {
        prefs.edit().apply {
            putBoolean(KEY_AUTO_SLEEP, config.autoSleepFaceDown)
            putBoolean(KEY_VIBRATE, config.vibrateOnTag)
            putBoolean(KEY_USB_PRIORITY, config.usbPriorityAutoSwitch)
            putBoolean(KEY_DYNAMIC_COLOR, config.useDynamicColor)
            putBoolean(KEY_OLED_BLACK, config.useOledBlack)
            putString(KEY_PREFERRED_TRANSPORT, config.preferredTransport.name)
            if (config.customAccentArgb != null) {
                putInt(KEY_CUSTOM_ACCENT, config.customAccentArgb)
            } else {
                remove(KEY_CUSTOM_ACCENT)
            }
        }.apply()
    }

    companion object {
        private const val PREFS_NAME = "nfc_bridge_prefs_v1"
        private const val KEY_COMPUTERS = "paired_computers_json"
        private const val KEY_ACTIVE_UUID = "active_computer_uuid"
        private const val KEY_AUTO_SLEEP = "auto_sleep_face_down"
        private const val KEY_VIBRATE = "vibrate_on_tag"
        private const val KEY_USB_PRIORITY = "usb_priority_auto_switch"
        private const val KEY_DYNAMIC_COLOR = "use_dynamic_color"
        private const val KEY_OLED_BLACK = "use_oled_black"
        private const val KEY_CUSTOM_ACCENT = "custom_accent_argb"
        private const val KEY_PREFERRED_TRANSPORT = "preferred_transport"
    }
}
