package com.nfcbridge.bridge

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
                iconRes = R.drawable.ic_symbols_sync,
                accentBg = true,
                intent = shortcutIntent(activity) {
                    putExtra(EXTRA_SHORTCUT_ACTION, ACTION_PAIR)
                }
            )
        )

        profiles
            .filter { it.transportType != TransportType.USB }
            .take(3)
            .forEachIndexed { idx, profile ->
                val iconRes = when (profile.osType) {
                    OsType.LINUX -> R.drawable.ic_symbols_terminal
                    OsType.MACOS -> R.drawable.ic_brand_apple
                    OsType.WINDOWS -> R.drawable.ic_brand_windows
                }
                items.add(
                    buildShortcut(
                        context = activity,
                        id = "lite_session_${idx}_${profile.id.take(16)}",
                        shortLabel = profile.name,
                        longLabel = "${profile.name} • ${profile.transportType.name}",
                        iconRes = iconRes,
                        accentBg = false,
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

        val tabSpecs = listOf(
            Triple("tools_tab_read", localizedContext.getString(R.string.nav_tab_read), Pair(TAB_READ, R.drawable.ic_symbols_nfc)),
            Triple("tools_tab_write", localizedContext.getString(R.string.nav_tab_write), Pair(TAB_WRITE, R.drawable.ic_symbols_palette)),
            Triple("tools_tab_other", localizedContext.getString(R.string.nav_tab_other), Pair(TAB_OTHER, R.drawable.ic_symbols_settings)),
            Triple("tools_tab_tasks", localizedContext.getString(R.string.nav_tab_tasks), Pair(TAB_TASKS, R.drawable.ic_symbols_play_arrow))
        )

        tabSpecs.forEach { (id, label, tabPair) ->
            items.add(
                buildShortcut(
                    context = activity,
                    id = id,
                    shortLabel = label,
                    longLabel = label,
                    iconRes = tabPair.second,
                    accentBg = false,
                    intent = shortcutIntent(activity) {
                        putExtra(EXTRA_SHORTCUT_ACTION, ACTION_OPEN_TAB)
                        putExtra(EXTRA_SHORTCUT_TAB, tabPair.first)
                    }
                )
            )
        }

        items.add(
            buildShortcut(
                context = activity,
                id = "tools_pair_pc",
                shortLabel = localizedContext.getString(R.string.pair_computer_button),
                longLabel = localizedContext.getString(R.string.pair_computer_button),
                iconRes = R.drawable.ic_symbols_sync,
                accentBg = true,
                intent = shortcutIntent(activity) {
                    putExtra(EXTRA_SHORTCUT_ACTION, ACTION_PAIR)
                }
            )
        )

        val latest = profiles.firstOrNull { it.transportType != TransportType.USB }
        if (latest != null) {
            val osIcon = when (latest.osType) {
                OsType.LINUX -> R.drawable.ic_symbols_terminal
                OsType.MACOS -> R.drawable.ic_brand_apple
                OsType.WINDOWS -> R.drawable.ic_brand_windows
            }
            items.add(
                buildShortcut(
                    context = activity,
                    id = "tools_last_session_${latest.id.take(16)}",
                    shortLabel = latest.name,
                    longLabel = "${latest.name} • ${latest.transportType.name}",
                    iconRes = osIcon,
                    accentBg = false,
                    intent = shortcutIntent(activity) {
                        putExtra(EXTRA_SHORTCUT_ACTION, ACTION_RECONNECT)
                        putExtra(EXTRA_SHORTCUT_PROFILE_ID, latest.id)
                    }
                )
            )
        }

        try {
            ShortcutManagerCompat.setDynamicShortcuts(activity, items.take(maxCount))
        } catch (_: Exception) {}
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
        iconRes: Int,
        accentBg: Boolean,
        intent: Intent
    ): ShortcutInfoCompat {
        val safeShort = shortLabel.ifBlank { "NFC Bridge" }.take(24)
        val safeLong = longLabel.ifBlank { safeShort }.take(48)
        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(safeShort)
            .setLongLabel(safeLong)
            .setIcon(renderShortcutIcon(context, iconRes, accentBg))
            .setIntent(intent)
            .build()
    }

    private fun renderShortcutIcon(
        context: Context,
        drawableRes: Int,
        accentBg: Boolean
    ): IconCompat {
        val sizePx = 108
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (accentBg) Color.parseColor("#E53935") else Color.parseColor("#1D212B")
        }
        val radius = sizePx / 2f
        canvas.drawCircle(radius, radius, radius - 4f, paint)

        val raw = ContextCompat.getDrawable(context, drawableRes)?.mutate()
        if (raw != null) {
            val wrapped = DrawableCompat.wrap(raw)
            DrawableCompat.setTint(wrapped, Color.WHITE)
            val pad = (sizePx * 0.27f).toInt()
            wrapped.setBounds(pad, pad, sizePx - pad, sizePx - pad)
            wrapped.draw(canvas)
        }
        return IconCompat.createWithBitmap(bmp)
    }
}
