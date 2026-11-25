package com.nfcbridge.ui.settings

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import java.io.BufferedReader
import java.io.InputStreamReader

data class DeviceNameProbeResult(
    val source: String,
    val value: String
)

object DeviceNameDebugHelper {

    private fun getSystemProperty(key: String): String? {
        return try {
            val propClass = Class.forName("android.os.SystemProperties")
            val getMethod = propClass.getMethod("get", String::class.java)
            val value = getMethod.invoke(null, key) as? String
            value?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun querySettingsValue(
        context: Context,
        label: String,
        getter: () -> String?
    ): DeviceNameProbeResult {
        val raw = try {
            getter()
        } catch (e: Exception) {
            "[Error: ${e.javaClass.simpleName}]"
        }
        return DeviceNameProbeResult(
            source = label,
            value = raw?.takeIf { it.isNotBlank() } ?: "<null/empty>"
        )
    }

    private fun scanSettingsTable(
        context: Context,
        tableLabel: String,
        uri: Uri,
        knownKeys: Set<String>
    ): List<DeviceNameProbeResult> {
        val results = mutableListOf<DeviceNameProbeResult>()
        val keywords = listOf("name", "device", "bluetooth", "bt_", "_bt", "p2p", "hotspot", "miui", "hyper")
        val excluded = listOf("account", "token", "password", "pin", "android_id", "key", "package", "component", "activity")

        try {
            context.contentResolver.query(uri, arrayOf("name", "value"), null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                val valIdx = cursor.getColumnIndex("value")
                if (nameIdx >= 0 && valIdx >= 0) {
                    while (cursor.moveToNext()) {
                        val key = cursor.getString(nameIdx) ?: continue
                        val value = cursor.getString(valIdx) ?: continue
                        if (value.isBlank()) continue
                        val lower = key.lowercase()
                        if (key in knownKeys) continue
                        if (keywords.any { lower.contains(it) } && excluded.none { lower.contains(it) }) {
                            results.add(DeviceNameProbeResult("$tableLabel.$key", value))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            results.add(DeviceNameProbeResult("$tableLabel (scan)", "[Error: ${e.javaClass.simpleName}]"))
        }

        return results.sortedBy { it.source }
    }

    fun collectAllProbes(context: Context): List<DeviceNameProbeResult> {
        val cr = context.contentResolver
        val list = mutableListOf<DeviceNameProbeResult>()

        val explicitGlobalKeys = listOf(
            Settings.Global.DEVICE_NAME,
            "bluetooth_name",
            "market_name",
            "wifi_p2p_device_name",
            "miui_device_name"
        )
        val explicitSystemKeys = listOf(
            "device_name",
            "bluetooth_name",
            "market_name",
            "wifi_p2p_device_name",
            "miui_device_name"
        )
        val explicitSecureKeys = listOf(
            "device_name",
            "bluetooth_name",
            "wifi_p2p_device_name"
        )

        // 1. Settings.Global claves directas
        list.add(querySettingsValue(context, "Settings.Global.DEVICE_NAME") {
            Settings.Global.getString(cr, Settings.Global.DEVICE_NAME)
        })
        explicitGlobalKeys.filter { it != Settings.Global.DEVICE_NAME }.forEach { key ->
            list.add(querySettingsValue(context, "Settings.Global[\"$key\"]") {
                Settings.Global.getString(cr, key)
            })
        }

        // 2. Settings.System claves directas
        explicitSystemKeys.forEach { key ->
            list.add(querySettingsValue(context, "Settings.System[\"$key\"]") {
                Settings.System.getString(cr, key)
            })
        }

        // 3. Settings.Secure claves directas
        explicitSecureKeys.forEach { key ->
            list.add(querySettingsValue(context, "Settings.Secure[\"$key\"]") {
                Settings.Secure.getString(cr, key)
            })
        }

        // 4. BluetoothAdapter.name
        val hasBtPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        if (hasBtPerm) {
            list.add(querySettingsValue(context, "BluetoothAdapter.name") {
                val btMgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                btMgr?.adapter?.name
            })
        } else {
            list.add(DeviceNameProbeResult("BluetoothAdapter.name", "<No BLUETOOTH_CONNECT permission>"))
        }

        // 5. SystemProperties
        val sysProps = listOf(
            "persist.sys.device_name",
            "persist.sys.bluetooth.name",
            "net.bt.name",
            "persist.bluetooth.name",
            "persist.sys.p2p_device_name",
            "persist.vendor.bt.name",
            "net.hostname",
            "ro.product.marketname",
            "ro.product.odm.marketname",
            "ro.product.vendor.marketname",
            "ro.product.model",
            "ro.product.vendor.model"
        )
        sysProps.forEach { prop ->
            list.add(DeviceNameProbeResult("SystemProp[\"$prop\"]", getSystemProperty(prop) ?: "<null/empty>"))
        }

        // 6. Build constants
        list.add(DeviceNameProbeResult("Build.MANUFACTURER", Build.MANUFACTURER))
        list.add(DeviceNameProbeResult("Build.BRAND", Build.BRAND))
        list.add(DeviceNameProbeResult("Build.MODEL", Build.MODEL))
        list.add(DeviceNameProbeResult("Build.DEVICE", Build.DEVICE))
        list.add(DeviceNameProbeResult("Build.PRODUCT", Build.PRODUCT))

        // 7. APIs internas de Xiaomi / HyperOS (MiuiSettings, Wifi SoftAP y getprop completo filtrado)
        list.add(querySettingsValue(context, "MiuiSettings.System.getDeviceName") {
            val clazz = Class.forName("android.provider.MiuiSettings\$System")
            val method = clazz.getMethod("getDeviceName", Context::class.java)
            method.invoke(null, context) as? String
        })
        list.add(querySettingsValue(context, "MiuiSettings.System.getString(device_name)") {
            val clazz = Class.forName("android.provider.MiuiSettings\$System")
            val method = clazz.getMethod("getString", android.content.ContentResolver::class.java, String::class.java)
            method.invoke(null, cr, "device_name") as? String
        })
        list.add(querySettingsValue(context, "WifiManager.softApConfiguration.ssid") {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val cfg = wm?.javaClass?.getMethod("getSoftApConfiguration")?.invoke(wm)
            val ssidObj = cfg?.javaClass?.getMethod("getWifiSsid")?.invoke(cfg)
                ?: cfg?.javaClass?.getMethod("getSsid")?.invoke(cfg)
            ssidObj?.toString()
        })
        list.addAll(scanGetProp())

        // 8. Escaneo dinámico adicional en Global, System y Secure para detectar claves OEM ocultas (HyperOS/MIUI)
        list.addAll(scanSettingsTable(context, "Global", Settings.Global.CONTENT_URI, explicitGlobalKeys.toSet()))
        list.addAll(scanSettingsTable(context, "System", Settings.System.CONTENT_URI, explicitSystemKeys.toSet()))
        list.addAll(scanSettingsTable(context, "Secure", Settings.Secure.CONTENT_URI, explicitSecureKeys.toSet()))

        return list
    }

    private fun scanGetProp(): List<DeviceNameProbeResult> {
        val results = mutableListOf<DeviceNameProbeResult>()
        val keyHints = listOf("name", "host", "p2p", "hotspot", "ap", "bt", "mishare", "cast")
        val valueHints = listOf("morduuk", "hector", "zamu", "vero")
        val skippedPrefixes = listOf("ro.build.", "ro.bootimage.", "ro.system.", "ro.vendor.", "ro.product.build.")

        try {
            val proc = Runtime.getRuntime().exec(arrayOf("getprop"))
            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val raw = line ?: continue
                    val sep = raw.indexOf("]: [")
                    if (sep <= 1 || !raw.startsWith("[") || !raw.endsWith("]")) continue
                    val key = raw.substring(1, sep)
                    val value = raw.substring(sep + 4, raw.length - 1)
                    if (value.isBlank()) continue
                    if (skippedPrefixes.any { key.startsWith(it) }) continue

                    val lowerKey = key.lowercase()
                    val lowerVal = value.lowercase()
                    val matchesVal = valueHints.any { lowerVal.contains(it) }
                    val matchesKey = keyHints.any { lowerKey.contains(it) } &&
                        (lowerKey.contains("persist.") || lowerKey.contains("net.") || lowerKey.contains("sys.") || lowerKey.contains("miui") || lowerKey.contains("hyper"))
                    if (matchesVal || matchesKey) {
                        results.add(DeviceNameProbeResult("getprop[$key]", value))
                    }
                }
            }
        } catch (e: Exception) {
            results.add(DeviceNameProbeResult("getprop", "[Error: ${e.javaClass.simpleName}]"))
        }
        return results.sortedBy { it.source }
    }

    fun formatReport(probes: List<DeviceNameProbeResult>): String = buildString {
        appendLine("=== Device Name Debug (${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE}) ===")
        probes.forEach { p ->
            appendLine("${p.source} = ${p.value}")
        }
    }
}
