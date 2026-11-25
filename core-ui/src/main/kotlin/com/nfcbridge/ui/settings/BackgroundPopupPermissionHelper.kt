package com.nfcbridge.ui.settings

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

/**
 * Utilidad para detectar y guiar el permiso especial de Xiaomi HyperOS / MIUI
 * ("Mostrar ventanas emergentes mientras se ejecuta en segundo plano", op 10021)
 * requerido para despachar etiquetas NFC a [NfcBackgroundDispatchActivity] cuando la app está minimizada.
 */
object BackgroundPopupPermissionHelper {

    private const val OP_BACKGROUND_START_ACTIVITY = 10021

    fun isXiaomiOrMiui(): Boolean {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        if (manufacturer.contains("xiaomi") ||
            brand.contains("xiaomi") ||
            brand.contains("redmi") ||
            brand.contains("poco")
        ) {
            return true
        }
        try {
            val sysProps = Class.forName("android.os.SystemProperties")
            val get = sysProps.getMethod("get", String::class.java)
            val miuiVer = get.invoke(null, "ro.miui.ui.version.name") as? String
            return miuiVer != null && miuiVer.isNotBlank()
        } catch (_: Exception) {
            return false
        }
    }

    fun getBackgroundPopupOpMode(context: Context): Int? {
        if (!isXiaomiOrMiui()) return null
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return null
            val checkOp = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
            checkOp.invoke(
                appOps,
                OP_BACKGROUND_START_ACTIVITY,
                Process.myUid(),
                context.packageName
            ) as? Int
        } catch (_: Exception) {
            null
        }
    }

    /**
     * En dispositivos Xiaomi/HyperOS consulta `OP_BACKGROUND_START_ACTIVITY` (10021).
     * En otros fabricantes devuelve `true`.
     */
    fun isBackgroundPopupAllowed(context: Context): Boolean {
        val mode = getBackgroundPopupOpMode(context) ?: return true
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Abre directamente la pantalla "Otros permisos" de HyperOS/MIUI para esta app,
     * o la ficha estándar de Detalles de la aplicación como fallback.
     */
    fun openBackgroundPermissions(context: Context) {
        val pkg = context.packageName
        val miuiIntent = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            setClassName(
                "com.miui.securitycenter",
                "com.miui.permcenter.permissions.PermissionsEditorActivity"
            )
            putExtra("extra_pkgname", pkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(miuiIntent)
            return
        } catch (_: Exception) {}

        val miuiGenericIntent = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            putExtra("extra_pkgname", pkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(miuiGenericIntent)
            return
        } catch (_: Exception) {}

        try {
            val appDetailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$pkg")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(appDetailsIntent)
        } catch (_: Exception) {}
    }
}
