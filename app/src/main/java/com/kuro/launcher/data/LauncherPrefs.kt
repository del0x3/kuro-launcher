package com.kuro.launcher.data

import android.content.Context
import com.kuro.launcher.domain.CatalogEngine
import com.kuro.launcher.domain.SemanticGroup

class LauncherPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var groupedMode: Boolean
        get() = prefs.getBoolean(KEY_GROUPED_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_GROUPED_MODE, value).apply()

    val favoritesCustomized: Boolean
        get() = prefs.getBoolean(KEY_FAVORITES_CUSTOMIZED, false)

    fun getFavoriteOrder(): List<String> {
        val raw = prefs.getString(KEY_FAVORITE_ORDER, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(PIPE).filter { it.isNotBlank() }
    }

    fun setFavorite(packageName: String, favorite: Boolean, currentSeed: List<String>) {
        val mutable = (if (favoritesCustomized) getFavoriteOrder() else currentSeed).toMutableList()
        if (favorite) {
            if (packageName !in mutable && mutable.size < CatalogEngine.MAX_FAVORITES) {
                mutable.add(packageName)
            }
        } else {
            mutable.remove(packageName)
        }
        prefs.edit()
            .putBoolean(KEY_FAVORITES_CUSTOMIZED, true)
            .putString(KEY_FAVORITE_ORDER, mutable.joinToString(PIPE))
            .apply()
    }

    fun getAliases(packages: Iterable<String>): Map<String, String> = buildMap {
        for (pkg in packages) {
            val alias = prefs.getString(ALIAS_PREFIX + pkg, null)?.trim()
            if (!alias.isNullOrEmpty()) {
                put(pkg, alias)
            }
        }
    }

    fun setAlias(packageName: String, alias: String) {
        val editor = prefs.edit()
        val trimmed = alias.trim()
        if (trimmed.isEmpty()) {
            editor.remove(ALIAS_PREFIX + packageName)
        } else {
            editor.putString(ALIAS_PREFIX + packageName, trimmed)
        }
        editor.apply()
    }

    fun getCustomGroups(packages: Iterable<String>): Map<String, SemanticGroup> = buildMap {
        for (pkg in packages) {
            val raw = prefs.getString(GROUP_PREFIX + pkg, null) ?: continue
            runCatching { SemanticGroup.valueOf(raw) }.getOrNull()?.let { put(pkg, it) }
        }
    }

    fun setCustomGroup(packageName: String, group: SemanticGroup) {
        prefs.edit().putString(GROUP_PREFIX + packageName, group.name).apply()
    }

    fun getHiddenPackages(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN_PACKAGES, emptySet()).orEmpty().toSet()

    fun setHidden(packageName: String, hidden: Boolean) {
        val updated = getHiddenPackages().toMutableSet()
        if (hidden) updated.add(packageName) else updated.remove(packageName)
        prefs.edit().putStringSet(KEY_HIDDEN_PACKAGES, updated).apply()
    }

    fun recordLaunch(packageName: String) {
        val key = LAUNCH_PREFIX + packageName
        val next = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, next).apply()
    }

    fun getLaunchCounts(packages: Iterable<String>): Map<String, Int> = buildMap {
        for (pkg in packages) {
            val count = prefs.getInt(LAUNCH_PREFIX + pkg, 0)
            if (count > 0) put(pkg, count)
        }
    }

    companion object {
        private const val PREFS_NAME = "kuro_launcher_prefs"
        private const val KEY_GROUPED_MODE = "grouped_mode"
        private const val KEY_FAVORITES_CUSTOMIZED = "favorites_customized"
        private const val KEY_FAVORITE_ORDER = "favorite_order"
        private const val KEY_HIDDEN_PACKAGES = "hidden_packages"
        private const val ALIAS_PREFIX = "alias_"
        private const val GROUP_PREFIX = "group_"
        private const val LAUNCH_PREFIX = "launch_"
        private const val PIPE = "|"
    }
}
