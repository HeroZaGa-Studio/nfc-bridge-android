package com.nfcbridge.toolsapp

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import com.nfcbridge.bridge.BridgeShortcutManager
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.tools.R as ToolsR
import com.nfcbridge.ui.R as UiR

/**
 * Accesos directos dinámicos específicos de `NFC Bridge Tools` (`Leer`, `Escribir`, `Vincular`,
 * última sesión o `Otros`) aislados del módulo compartido `:core-bridge`.
 */
object ToolsShortcutHelper {

    const val ACTION_OPEN_TAB = "open_tab"
    const val EXTRA_SHORTCUT_TAB = "nfcbridge_shortcut_tab"

    const val TAB_READ = "read"
    const val TAB_WRITE = "write"
    const val TAB_OTHER = "other"
    const val TAB_TASKS = "tasks"
    const val TAB_SYNC = "sync"

    sealed interface LaunchAction {
        data object Pair : LaunchAction
        data class Reconnect(val profileId: String) : LaunchAction
        data class OpenTab(val tabKey: String) : LaunchAction
    }

    fun consumeShortcutAction(intent: Intent?): LaunchAction? {
        if (intent == null) return null
        val action = intent.getStringExtra(BridgeShortcutManager.EXTRA_SHORTCUT_ACTION) ?: return null
        if (action == ACTION_OPEN_TAB) {
            val tabKey = intent.getStringExtra(EXTRA_SHORTCUT_TAB)
            intent.removeExtra(BridgeShortcutManager.EXTRA_SHORTCUT_ACTION)
            intent.removeExtra(EXTRA_SHORTCUT_TAB)
            return tabKey?.takeIf { it.isNotBlank() }?.let { LaunchAction.OpenTab(it) }
        }
        return when (val base = BridgeShortcutManager.consumeShortcutAction(intent)) {
            BridgeShortcutManager.ShortcutLaunchAction.Pair -> LaunchAction.Pair
            is BridgeShortcutManager.ShortcutLaunchAction.Reconnect -> LaunchAction.Reconnect(base.profileId)
            null -> null
        }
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
            BridgeShortcutManager.buildShortcut(
                context = activity,
                id = "tools_tab_read",
                shortLabel = localizedContext.getString(ToolsR.string.nav_tab_read),
                longLabel = localizedContext.getString(ToolsR.string.nav_tab_read),
                icon = BridgeShortcutManager.renderBareShortcutIcon(activity, UiR.drawable.ic_symbols_nfc),
                intent = BridgeShortcutManager.shortcutIntent(activity) {
                    putExtra(BridgeShortcutManager.EXTRA_SHORTCUT_ACTION, ACTION_OPEN_TAB)
                    putExtra(EXTRA_SHORTCUT_TAB, TAB_READ)
                }
            )
        )

        // 2. Escribir (lápiz igual que en la barra de navegación)
        items.add(
            BridgeShortcutManager.buildShortcut(
                context = activity,
                id = "tools_tab_write",
                shortLabel = localizedContext.getString(ToolsR.string.nav_tab_write),
                longLabel = localizedContext.getString(ToolsR.string.nav_tab_write),
                icon = BridgeShortcutManager.renderBareShortcutIcon(activity, R.drawable.ic_symbols_edit),
                intent = BridgeShortcutManager.shortcutIntent(activity) {
                    putExtra(BridgeShortcutManager.EXTRA_SHORTCUT_ACTION, ACTION_OPEN_TAB)
                    putExtra(EXTRA_SHORTCUT_TAB, TAB_WRITE)
                }
            )
        )

        // 3. Vincular PC (icono Sync)
        items.add(
            BridgeShortcutManager.buildShortcut(
                context = activity,
                id = "tools_pair_pc",
                shortLabel = localizedContext.getString(UiR.string.shortcut_pair_pc),
                longLabel = localizedContext.getString(UiR.string.shortcut_pair_pc),
                icon = BridgeShortcutManager.renderBareShortcutIcon(activity, UiR.drawable.ic_symbols_sync),
                intent = BridgeShortcutManager.shortcutIntent(activity) {
                    putExtra(BridgeShortcutManager.EXTRA_SHORTCUT_ACTION, BridgeShortcutManager.ACTION_PAIR)
                }
            )
        )

        // 4. Última sesión guardada (o pestaña Otros si aún no hay PC emparejada)
        val latest = profiles.firstOrNull { it.transportType != TransportType.USB }
        if (latest != null) {
            items.add(
                BridgeShortcutManager.buildShortcut(
                    context = activity,
                    id = "tools_last_session_${latest.id.take(16)}",
                    shortLabel = latest.name,
                    longLabel = "${latest.name} • ${latest.transportType.name}",
                    icon = BridgeShortcutManager.renderRoundedSquareOsIcon(
                        activity,
                        BridgeShortcutManager.osDrawableFor(latest.osType)
                    ),
                    intent = BridgeShortcutManager.shortcutIntent(activity) {
                        putExtra(BridgeShortcutManager.EXTRA_SHORTCUT_ACTION, BridgeShortcutManager.ACTION_RECONNECT)
                        putExtra(BridgeShortcutManager.EXTRA_SHORTCUT_PROFILE_ID, latest.id)
                    }
                )
            )
        } else {
            items.add(
                BridgeShortcutManager.buildShortcut(
                    context = activity,
                    id = "tools_tab_other",
                    shortLabel = localizedContext.getString(ToolsR.string.nav_tab_other),
                    longLabel = localizedContext.getString(ToolsR.string.nav_tab_other),
                    icon = BridgeShortcutManager.renderBareShortcutIcon(activity, UiR.drawable.ic_symbols_settings),
                    intent = BridgeShortcutManager.shortcutIntent(activity) {
                        putExtra(BridgeShortcutManager.EXTRA_SHORTCUT_ACTION, ACTION_OPEN_TAB)
                        putExtra(EXTRA_SHORTCUT_TAB, TAB_OTHER)
                    }
                )
            )
        }

        try {
            ShortcutManagerCompat.setDynamicShortcuts(activity, items.take(maxCount))
        } catch (_: Exception) {}
    }
}
