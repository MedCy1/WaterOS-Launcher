package com.medcy1.wateros.launcher.data

import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.XmlResourceParser
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.Normalizer

/**
 * Search without a catalogue of our own: Android TV's global-search contract.
 * Apps that accept ACTION_SEARCH can be handed the query ("Chercher dans SmartTube"), and the ones
 * whose searchable.xml declares a suggest provider (includeInGlobalSearch) return results inline:
 * SmartTube gives YouTube videos with thumbnails, Pluto TV gives shows. Nothing is hardcoded per app.
 */
data class SearchSource(
    val packageName: String,
    val label: String,
    val activity: ComponentName,
    /** null when the app only accepts ACTION_SEARCH and has no inline results. */
    val authority: String?,
    val path: String?,
    val intentAction: String?,
    val intentData: String?,
)

data class SearchHit(
    val source: SearchSource,
    val title: String,
    val subtitle: String?,
    val imageUrl: String?,
    val durationMs: Long?,
    val open: Intent,
)

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

// Test shims and the stock browser's dispatcher answer ACTION_SEARCH but are not searches a viewer wants.
private val IGNORED = setOf("com.android.cts.priv.ctsshim", "com.android.cts.ctsshim")

fun searchSources(ctx: Context): List<SearchSource> {
    val pm = ctx.packageManager
    return pm.queryIntentActivities(Intent(Intent.ACTION_SEARCH), PackageManager.GET_META_DATA)
        .filter { it.activityInfo.packageName !in IGNORED && it.activityInfo.packageName != ctx.packageName }
        .distinctBy { it.activityInfo.packageName }
        .map { ri ->
            val ai = ri.activityInfo
            var authority: String? = null; var path: String? = null; var action: String? = null; var data: String? = null
            runCatching {
                ai.loadXmlMetaData(pm, "android.app.searchable")?.use { xml ->
                    while (xml.next() != XmlResourceParser.END_DOCUMENT) {
                        if (xml.eventType == XmlResourceParser.START_TAG && xml.name == "searchable") {
                            if (xml.getAttributeBooleanValue(ANDROID_NS, "includeInGlobalSearch", false)) {
                                authority = xml.getAttributeValue(ANDROID_NS, "searchSuggestAuthority")
                                path = xml.getAttributeValue(ANDROID_NS, "searchSuggestPath")
                                action = xml.getAttributeValue(ANDROID_NS, "searchSuggestIntentAction")
                                data = xml.getAttributeValue(ANDROID_NS, "searchSuggestIntentData")
                            }
                            break
                        }
                    }
                }
            }
            SearchSource(
                packageName = ai.packageName,
                label = ai.applicationInfo.loadLabel(pm).toString(),
                activity = ComponentName(ai.packageName, ai.name),
                authority = authority, path = path, intentAction = action, intentData = data,
            )
        }
        .sortedWith(compareBy<SearchSource> { it.authority == null }.thenBy { it.label.lowercase() })
}

/** Hands the query to the app's own search screen. */
fun searchInApp(source: SearchSource, query: String): Intent =
    Intent(Intent.ACTION_SEARCH)
        .setComponent(source.activity)
        .putExtra(SearchManager.QUERY, query)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Inline results from every source with a suggest provider, queried in parallel, each capped in time. */
suspend fun searchHits(ctx: Context, sources: List<SearchSource>, query: String, perSource: Int = 12): List<SearchHit> =
    withContext(Dispatchers.IO) {
        coroutineScope {
            sources.filter { it.authority != null }.map { s ->
                async { withTimeoutOrNull(6_000) { runCatching { querySource(ctx, s, query, perSource) }.getOrNull() }.orEmpty() }
            }.awaitAll().flatten()
        }
    }

private fun querySource(ctx: Context, s: SearchSource, query: String, limit: Int): List<SearchHit> {
    val uri = Uri.Builder().scheme("content").authority(s.authority)
        .apply { s.path?.let { appendEncodedPath(it) } }
        .appendPath(SearchManager.SUGGEST_URI_PATH_QUERY)
        .appendPath(query)
        // ponytail: no ?limit= — SmartTube's provider returns nothing when it is present; capped below instead.
        .build()
    val out = mutableListOf<SearchHit>()
    ctx.contentResolver.query(uri, null, null, arrayOf(query), null)?.use { c ->
        fun str(col: String) = c.getColumnIndex(col).takeIf { it >= 0 }?.let { c.getString(it) }
        while (c.moveToNext() && out.size < limit) {
            val title = str(SearchManager.SUGGEST_COLUMN_TEXT_1) ?: continue
            val action = str(SearchManager.SUGGEST_COLUMN_INTENT_ACTION) ?: s.intentAction ?: Intent.ACTION_VIEW
            val data = str(SearchManager.SUGGEST_COLUMN_INTENT_DATA)
                ?: s.intentData?.let { base -> str(SearchManager.SUGGEST_COLUMN_INTENT_DATA_ID)?.let { "$base/${Uri.encode(it)}" } ?: base }
            // As in SearchManager's contract, the suggestion's intent goes to the app's searchable activity:
            // SmartTube's action "GLOBALSEARCH" matches no filter and only resolves there.
            val open = Intent(action)
                .apply { data?.let { setData(Uri.parse(it)) } }
                .setComponent(s.activity)
                .putExtra(SearchManager.QUERY, query)
                .putExtra(SearchManager.EXTRA_DATA_KEY, str(SearchManager.SUGGEST_COLUMN_INTENT_EXTRA_DATA))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            out += SearchHit(
                source = s,
                title = title,
                subtitle = str(SearchManager.SUGGEST_COLUMN_TEXT_2),
                imageUrl = str(SearchManager.SUGGEST_COLUMN_RESULT_CARD_IMAGE) ?: str(SearchManager.SUGGEST_COLUMN_ICON_1),
                durationMs = str(SearchManager.SUGGEST_COLUMN_DURATION)?.toLongOrNull(),
                open = open,
            )
        }
    }
    return out
}

/** Accent- and case-insensitive form used to match app names against a spoken query. */
fun fold(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim()

/** Installed apps whose name matches the query: whole query first, then every word present. */
fun <T> matchApps(items: List<T>, label: (T) -> String, query: String): List<T> {
    val q = fold(query)
    if (q.isEmpty()) return emptyList()
    val words = q.split(Regex("\\s+"))
    return items
        .map { it to fold(label(it)) }
        // A spoken query often wraps the name ("netflix s'il te plaît"): accept a label contained in the
        // query, but only when it is long enough not to match by accident ("TV").
        .filter { (_, l) -> l.contains(q) || words.all { w -> l.contains(w) } || (l.length >= 4 && q.contains(l)) }
        .sortedBy { (_, l) -> if (l.startsWith(q) || q.startsWith(l)) 0 else 1 }
        .map { it.first }
}
