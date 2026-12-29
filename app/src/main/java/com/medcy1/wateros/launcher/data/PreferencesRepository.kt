package com.medcy1.wateros.launcher.data

import android.content.Context
import com.medcy1.wateros.launcher.model.ThemeOption
import kotlinx.coroutines.flow.MutableStateFlow

class PreferencesRepository(context: Context) {

    private val prefs = context.getSharedPreferences("wateros_prefs", Context.MODE_PRIVATE)

    val theme = MutableStateFlow(ThemeOption.fromStored(prefs.getString(KEY_THEME, null)))
    val favorites = MutableStateFlow(prefs.getStringSet(KEY_FAVORITES, emptySet())!!.toSet())
    val hidden = MutableStateFlow(prefs.getStringSet(KEY_HIDDEN, emptySet())!!.toSet())
    val order = MutableStateFlow(prefs.getString(KEY_ORDER, "")!!.split(',').filter { it.isNotBlank() })
    val launches = MutableStateFlow(
        prefs.getStringSet(KEY_LAUNCHES, emptySet())!!.mapNotNull { e ->
            e.substringAfterLast('=').toLongOrNull()?.let { e.substringBeforeLast('=') to it }
        }.toMap()
    )
    val gridColumns = MutableStateFlow(prefs.getInt(KEY_GRID_COLUMNS, 5))
    val showSeconds = MutableStateFlow(prefs.getBoolean(KEY_SHOW_SECONDS, false))
    val showLabels = MutableStateFlow(prefs.getBoolean(KEY_SHOW_LABELS, true))
    val ambient = MutableStateFlow(prefs.getBoolean(KEY_AMBIENT, true))

    fun setTheme(v: ThemeOption) = put(theme, v) { putString(KEY_THEME, v.name) }
    fun setGridColumns(v: Int) = v.coerceIn(3, 7).let { c -> put(gridColumns, c) { putInt(KEY_GRID_COLUMNS, c) } }
    fun setShowSeconds(v: Boolean) = put(showSeconds, v) { putBoolean(KEY_SHOW_SECONDS, v) }
    fun setShowLabels(v: Boolean) = put(showLabels, v) { putBoolean(KEY_SHOW_LABELS, v) }
    fun setAmbient(v: Boolean) = put(ambient, v) { putBoolean(KEY_AMBIENT, v) }

    fun toggleFavorite(pkg: String) = toggle(favorites, KEY_FAVORITES, pkg)
    fun toggleHidden(pkg: String) = toggle(hidden, KEY_HIDDEN, pkg)

    fun setOrder(pkgs: List<String>) = put(order, pkgs) { putString(KEY_ORDER, pkgs.joinToString(",")) }

    fun recordLaunch(pkg: String, at: Long = System.currentTimeMillis()) {
        // ponytail: keep the 20 latest launches, enough for the Recents row and "opened 2 h ago".
        val m = (launches.value + (pkg to at)).entries.sortedByDescending { it.value }.take(20).associate { it.toPair() }
        put(launches, m) { putStringSet(KEY_LAUNCHES, m.map { "${it.key}=${it.value}" }.toSet()) }
    }

    private fun toggle(flow: MutableStateFlow<Set<String>>, key: String, pkg: String) {
        val s = if (pkg in flow.value) flow.value - pkg else flow.value + pkg
        put(flow, s) { putStringSet(key, s) }
    }

    private inline fun <T> put(flow: MutableStateFlow<T>, v: T, write: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(write).apply()
        flow.value = v
    }

    companion object {
        private const val KEY_THEME = "key_theme"
        private const val KEY_FAVORITES = "key_favorites"
        private const val KEY_HIDDEN = "key_hidden"
        private const val KEY_ORDER = "key_order"
        private const val KEY_LAUNCHES = "key_launches"
        private const val KEY_GRID_COLUMNS = "key_grid_columns"
        private const val KEY_SHOW_SECONDS = "key_show_seconds"
        private const val KEY_SHOW_LABELS = "key_show_labels"
        private const val KEY_AMBIENT = "key_ambient"
    }
}
