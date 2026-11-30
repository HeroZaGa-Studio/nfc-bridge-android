package com.nfcbridge.tools.storage

import android.content.Context

/**
 * Persists which accordion categories the user has manually collapsed.
 * By default all categories start expanded (empty set).
 */
internal object AccordionCategoryPrefs {
    private const val PREFS_NAME = "nfc_tools_prefs"
    const val KEY_PRESET_COMMANDS = "collapsed_preset_categories"
    const val KEY_FILAMENT_TAGS = "collapsed_filament_tag_categories"

    fun loadCollapsedIds(context: Context, key: String): Set<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(key, emptySet())
        return if (raw.isNullOrEmpty()) emptySet() else HashSet(raw)
    }

    fun toggleCollapsed(
        context: Context,
        key: String,
        categoryId: String,
        currentCollapsed: Set<String>
    ): Set<String> {
        val next = HashSet(currentCollapsed)
        if (!next.add(categoryId)) {
            next.remove(categoryId)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(key, HashSet(next))
            .apply()
        return next
    }

    fun ensureExpanded(
        context: Context,
        key: String,
        categoryId: String,
        currentCollapsed: Set<String>
    ): Set<String> {
        if (!currentCollapsed.contains(categoryId)) return currentCollapsed
        val next = HashSet(currentCollapsed)
        next.remove(categoryId)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(key, HashSet(next))
            .apply()
        return next
    }
}
