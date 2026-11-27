package com.nfcbridge.bridge

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.graphics.drawable.IconCompat
import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R

/**
 * Accesos directos dinámicos del launcher de Android (pulsación larga en el icono de la app)
 * compartidos con reglas específicas para `NFC Bridge Lite` y `NFC Bridge Tools`.
 */
object BridgeShortcutManager {

    const val EXTRA_SHORTCUT_ACTION = "nfcbridge_shortcut_action"
    const val EXTRA_SHORTCUT_PROFILE_ID = "nfcbridge_shortcut_profile_id"
    const val EXTRA_SHORTCUT_TAB = "nfcbridge_shortcut_tab"

    const val ACTION_PAIR = "pair"
    const val ACTION_RECONNECT = "reconnect_profile"
    const val ACTION_OPEN_TAB = "open_tab"

    const val TAB_READ = "read"
    const val TAB_WRITE = "write"
    const val TAB_OTHER = "other"
    const val TAB_TASKS = "tasks"
    const val TAB_SYNC = "sync"

    sealed interface ShortcutLaunchAction {
        data object Pair : ShortcutLaunchAction
        data class Reconnect(val profileId: String) : ShortcutLaunchAction
        data class OpenTab(val tabKey: String) : ShortcutLaunchAction
    }

    fun consumeShortcutAction(intent: Intent?): ShortcutLaunchAction? {
        if (intent == null) return null
        val action = intent.getStringExtra(EXTRA_SHORTCUT_ACTION) ?: return null
        val profileId = intent.getStringExtra(EXTRA_SHORTCUT_PROFILE_ID)
        val tabKey = intent.getStringExtra(EXTRA_SHORTCUT_TAB)
        intent.removeExtra(EXTRA_SHORTCUT_ACTION)
        intent.removeExtra(EXTRA_SHORTCUT_PROFILE_ID)
        intent.removeExtra(EXTRA_SHORTCUT_TAB)
        return when (action) {
            ACTION_PAIR -> ShortcutLaunchAction.Pair
            ACTION_RECONNECT -> profileId?.takeIf { it.isNotBlank() }?.let { ShortcutLaunchAction.Reconnect(it) }
            ACTION_OPEN_TAB -> tabKey?.takeIf { it.isNotBlank() }?.let { ShortcutLaunchAction.OpenTab(it) }
            else -> null
        }
    }

    fun updateLiteShortcuts(
        activity: Activity,
        localizedContext: Context,
        profiles: List<PcProfile>
    ) {
        val maxCount = ShortcutManagerCompat.getMaxShortcutCountPerActivity(activity).coerceAtLeast(4)
        val items = mutableListOf<ShortcutInfoCompat>()

        items.add(
            buildShortcut(
                context = activity,
                id = "lite_pair_pc",
                shortLabel = localizedContext.getString(R.string.pair_computer_button),
                longLabel = localizedContext.getString(R.string.pair_computer_button),
                icon = renderBareShortcutIcon(activity, R.drawable.ic_symbols_sync),
                intent = shortcutIntent(activity) {
                    putExtra(EXTRA_SHORTCUT_ACTION, ACTION_PAIR)
                }
            )
        )

        profiles
            .filter { it.transportType != TransportType.USB }
            .take(3)
            .forEachIndexed { idx, profile ->
                items.add(
                    buildShortcut(
                        context = activity,
                        id = "lite_session_${idx}_${profile.id.take(16)}",
                        shortLabel = profile.name,
                        longLabel = "${profile.name} • ${profile.transportType.name}",
                        icon = renderRoundedSquareOsIcon(activity, osDrawableFor(profile.osType)),
                        intent = shortcutIntent(activity) {
                            putExtra(EXTRA_SHORTCUT_ACTION, ACTION_RECONNECT)
                            putExtra(EXTRA_SHORTCUT_PROFILE_ID, profile.id)
                        }
                    )
                )
            }

        try {
            ShortcutManagerCompat.setDynamicShortcuts(activity, items.take(maxCount))
        } catch (_: Exception) {}
    }

    fun updateToolsShortcuts(
        activity: Activity,
        localizedContext: Context,
        profiles: List<PcProfile>
    ) {
        val maxCount = ShortcutManagerCompat.getMaxShortcutCountPerActivity(activity).coerceAtLeast(4)
        val items = mutableListOf<ShortcutInfoCompat>()

        // 1. Leer
        items.add(
            buildShortcut(
                context = activity,
                id = "tools_tab_read",
                shortLabel = localizedContext.getString(R.string.nav_tab_read),
                longLabel = localizedContext.getString(R.string.nav_tab_read),
                icon = renderBareShortcutIcon(activity, R.drawable.ic_symbols_nfc),
                intent = shortcutIntent(activity) {
                    putExtra(EXTRA_SHORTCUT_ACTION, ACTION_OPEN_TAB)
                    putExtra(EXTRA_SHORTCUT_TAB, TAB_READ)
                }
            )
        )

        // 2. Escribir (lápiz igual que en la barra de navegación)
        items.add(
            buildShortcut(
                context = activity,
                id = "tools_tab_write",
                shortLabel = localizedContext.getString(R.string.nav_tab_write),
                longLabel = localizedContext.getString(R.string.nav_tab_write),
                icon = renderBareShortcutIcon(activity, R.drawable.ic_symbols_edit),
                intent = shortcutIntent(activity) {
                    putExtra(EXTRA_SHORTCUT_ACTION, ACTION_OPEN_TAB)
                    putExtra(EXTRA_SHORTCUT_TAB, TAB_WRITE)
                }
            )
        )

        // 3. Vincular computadora (icono Sync)
        items.add(
            buildShortcut(
                context = activity,
                id = "tools_pair_pc",
                shortLabel = localizedContext.getString(R.string.pair_computer_button),
                longLabel = localizedContext.getString(R.string.pair_computer_button),
                icon = renderBareShortcutIcon(activity, R.drawable.ic_symbols_sync),
                intent = shortcutIntent(activity) {
                    putExtra(EXTRA_SHORTCUT_ACTION, ACTION_PAIR)
                }
            )
        )

        // 4. Última sesión guardada (muestra el nombre real + icono OS en cuadrado redondeado)
        val latest = profiles.firstOrNull { it.transportType != TransportType.USB }
        if (latest != null) {
            items.add(
                buildShortcut(
                    context = activity,
                    id = "tools_last_session_${latest.id.take(16)}",
                    shortLabel = latest.name,
                    longLabel = "${latest.name} • ${latest.transportType.name}",
                    icon = renderRoundedSquareOsIcon(activity, osDrawableFor(latest.osType)),
                    intent = shortcutIntent(activity) {
                        putExtra(EXTRA_SHORTCUT_ACTION, ACTION_RECONNECT)
                        putExtra(EXTRA_SHORTCUT_PROFILE_ID, latest.id)
                    }
                )
            )
        } else {
            // Si aún no hay ninguna PC emparejada, completa el 4.º espacio con Otros
            items.add(
                buildShortcut(
                    context = activity,
                    id = "tools_tab_other",
                    shortLabel = localizedContext.getString(R.string.nav_tab_other),
                    longLabel = localizedContext.getString(R.string.nav_tab_other),
                    icon = renderBareShortcutIcon(activity, R.drawable.ic_symbols_settings),
                    intent = shortcutIntent(activity) {
                        putExtra(EXTRA_SHORTCUT_ACTION, ACTION_OPEN_TAB)
                        putExtra(EXTRA_SHORTCUT_TAB, TAB_OTHER)
                    }
                )
            )
        }

        try {
            ShortcutManagerCompat.setDynamicShortcuts(activity, items.take(maxCount))
        } catch (_: Exception) {}
    }

    private fun osDrawableFor(osType: OsType): Int = when (osType) {
        OsType.LINUX -> R.drawable.ic_symbols_terminal
        OsType.MACOS -> R.drawable.ic_brand_apple
        OsType.WINDOWS -> R.drawable.ic_brand_windows
    }

    private fun shortcutIntent(
        activity: Activity,
        configure: Intent.() -> Unit
    ): Intent = Intent(activity, activity::class.java).apply {
        action = Intent.ACTION_VIEW
        setPackage(activity.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        configure()
    }

    private fun buildShortcut(
        context: Context,
        id: String,
        shortLabel: String,
        longLabel: String,
        icon: IconCompat,
        intent: Intent
    ): ShortcutInfoCompat {
        val safeShort = shortLabel.ifBlank { "NFC Bridge" }.take(24)
        val safeLong = longLabel.ifBlank { safeShort }.take(48)
        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(safeShort)
            .setLongLabel(safeLong)
            .setIcon(icon)
            .setIntent(intent)
            .build()
    }

    private fun renderBareShortcutIcon(
        context: Context,
        drawableRes: Int
    ): IconCompat {
        val sizePx = 108
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val raw = ContextCompat.getDrawable(context, drawableRes)?.mutate()
        if (raw != null) {
            val wrapped = DrawableCompat.wrap(raw)
            DrawableCompat.setTint(wrapped, Color.WHITE)
            val pad = (sizePx * 0.14f).toInt()
            wrapped.setBounds(pad, pad, sizePx - pad, sizePx - pad)
            wrapped.draw(canvas)
        }
        return IconCompat.createWithBitmap(bmp)
    }

    private fun renderRoundedSquareOsIcon(
        context: Context,
        drawableRes: Int
    ): IconCompat {
        val sizePx = 108
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val boxPad = 12f
        val rect = RectF(boxPad, boxPad, sizePx - boxPad, sizePx - boxPad)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#272B35")
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3D4352")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(rect, 20f, 20f, bgPaint)
        canvas.drawRoundRect(rect, 20f, 20f, strokePaint)

        val raw = ContextCompat.getDrawable(context, drawableRes)?.mutate()
        if (raw != null) {
            val wrapped = DrawableCompat.wrap(raw)
            DrawableCompat.setTint(wrapped, Color.WHITE)
            val iconPad = (sizePx * 0.28f).toInt()
            wrapped.setBounds(iconPad, iconPad, sizePx - iconPad, sizePx - iconPad)
            wrapped.draw(canvas)
        }
        return IconCompat.createWithBitmap(bmp)
    }
}
