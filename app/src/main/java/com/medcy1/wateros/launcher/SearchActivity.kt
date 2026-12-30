package com.medcy1.wateros.launcher

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.medcy1.wateros.launcher.data.AppRepository
import com.medcy1.wateros.launcher.data.PreferencesRepository
import com.medcy1.wateros.launcher.data.RemoteImage
import com.medcy1.wateros.launcher.data.SearchHit
import com.medcy1.wateros.launcher.data.SearchSource
import com.medcy1.wateros.launcher.data.matchApps
import com.medcy1.wateros.launcher.data.searchHits
import com.medcy1.wateros.launcher.data.searchInApp
import com.medcy1.wateros.launcher.data.searchSources
import com.medcy1.wateros.launcher.model.AppItem
import com.medcy1.wateros.launcher.theme.Hall
import com.medcy1.wateros.launcher.theme.Type
import com.medcy1.wateros.launcher.theme.WaterOSTheme
import com.medcy1.wateros.launcher.ui.AppTile
import com.medcy1.wateros.launcher.ui.Gutter
import com.medcy1.wateros.launcher.ui.Subtitles
import com.medcy1.wateros.launcher.ui.houseLight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Search, for the remote and for Alexa. Alexa's voice service (vizzini) sends
 * com.amazon.tv.action.SHOW_SEARCH_RESULTS with the spoken words in `term`/`text`, and
 * com.amazon.intent.action.SHOW_TEXT_SEARCH for the keyboard, to the package named in
 * Settings.Global NF_SEARCH_PACKAGE / FF_SEARCH_PACKAGE (set by `waterstick launcher replace`).
 * Fire OS 8.1.8.6 ignores those keys, so no voice request arrives there (docs/PARITY.md).
 * Results come from the apps themselves through Android TV's global-search providers (data/Search.kt).
 */
class SearchActivity : ComponentActivity() {

    private var query by mutableStateOf("")
    /** True while the text field holds focus (and so the on-screen keyboard is up). */
    private var editing by mutableStateOf(false)
    /** Bumped on every arriving search, so a reused screen puts focus back on the query line. */
    private var arrivals by mutableStateOf(0)
    private var submitted by mutableStateOf("")
    private var apps by mutableStateOf<List<AppItem>>(emptyList())
    private var notice by mutableStateOf<String?>(null)
    private lateinit var prefs: PreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferencesRepository(this)
        read(intent)
        lifecycleScope.launch { apps = AppRepository(this@SearchActivity).getInstalledApps().filter { it.packageName !in prefs.hidden.value } }
        setContent {
            val theme by prefs.theme.collectAsState()
            WaterOSTheme(theme) { SearchScreen() }
        }
        window.setBackgroundDrawable(null)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    /** Spoken or typed words, from extras or from the data URI's query parameters (the launcher accepted both). */
    private fun read(i: Intent) {
        fun param(k: String) = i.getStringExtra(k) ?: runCatching { i.data?.getQueryParameter(k) }.getOrNull()
        val words = (param("term") ?: param("text") ?: i.getStringExtra(android.app.SearchManager.QUERY)).orEmpty().trim()
        // ponytail: keys only, so a future capture (Alexa catalogue payloads, see docs/PARITY.md) knows what arrives.
        Log.i(TAG, "${i.action} extras=${i.extras?.keySet()?.joinToString()} source=${param("source")}")
        query = words
        submitted = words
        // Spoken words arrive ready: show results, keep the keyboard down. An empty search opens it.
        editing = words.isEmpty()
        arrivals++
    }

    private fun open(intent: Intent, what: String, pkg: String? = null) {
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onSuccess { pkg?.let(prefs::recordLaunch) }
            .onFailure { notice = "Impossible d'ouvrir $what" }
    }

    @OptIn(ExperimentalTvMaterial3Api::class)
    @Composable
    private fun SearchScreen() {
        val c = Hall.colors
        val ctx = LocalContext.current
        val sources by produceState(emptyList<SearchSource>()) { value = runCatching { searchSources(ctx) }.getOrDefault(emptyList()) }
        val q = submitted
        val hits by produceState<List<SearchHit>?>(null, q, sources) {
            value = null
            value = if (q.isBlank() || sources.isEmpty()) emptyList() else searchHits(ctx, sources, q)
        }
        val matched = remember(apps, q) { matchApps(apps, { it.label }, q) }
        val field = remember { FocusRequester() }
        LaunchedEffect(editing, arrivals) { delay(50); runCatching { field.requestFocus() } }
        LaunchedEffect(notice) { if (notice != null) { delay(3200); notice = null } }

        Box(Modifier.fillMaxSize().houseLight({ c.houseLight }, c.salle)) {
            LazyColumn(
                contentPadding = PaddingValues(top = Gutter, bottom = Gutter),
                verticalArrangement = Arrangement.spacedBy(28.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item { QueryField(field) }
                if (q.isBlank()) return@LazyColumn
                if (matched.isNotEmpty()) item {
                    Shelf("Apps") {
                        items(matched, key = { it.packageName }) { a ->
                            AppTile(a, showLabel = true, onClick = { open(a.launchIntent ?: return@AppTile, a.label, a.packageName) },
                                onLongClick = {}, onFocused = {}, modifier = Modifier.width(208.dp))
                        }
                    }
                }
                val results = hits
                if (results == null) item { Line("Recherche dans ${sources.count { it.authority != null }} apps…") }
                else results.groupBy { it.source }.forEach { (src, list) ->
                    item(key = "hits:" + src.packageName) {
                        Shelf(src.label) {
                            val icon = apps.firstOrNull { it.packageName == src.packageName }?.icon
                        items(list) { h -> Hit(h, icon) { open(h.open, h.title, src.packageName) } }
                        }
                    }
                }
                if (results != null && results.isEmpty() && matched.isEmpty()) item { Line("Aucun résultat pour « $q ».") }
                val handOff = sources.filter { s -> results?.none { it.source == s } ?: true }
                if (handOff.isNotEmpty()) item {
                    Shelf("Chercher dans") {
                        items(handOff, key = { it.packageName }) { s ->
                            val app = apps.firstOrNull { it.packageName == s.packageName }
                            Card(
                                onClick = { open(searchInApp(s, q), s.label, s.packageName) },
                                shape = CardDefaults.shape(RoundedCornerShape(6.dp)),
                                colors = CardDefaults.colors(containerColor = c.raised, focusedContainerColor = c.raised),
                                border = CardDefaults.border(focusedBorder = androidx.tv.material3.Border(BorderStroke(2.dp, c.brass))),
                                scale = CardDefaults.scale(focusedScale = 1.05f),
                            ) {
                                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    app?.let { Image(BitmapPainter(it.icon), null, Modifier.size(28.dp)) }
                                    Text(s.label, style = Type.body, color = c.ivory, modifier = Modifier.padding(start = if (app != null) 10.dp else 0.dp))
                                }
                            }
                        }
                    }
                }
            }
            Subtitles(notice, Modifier.align(Alignment.BottomCenter).padding(bottom = Gutter))
        }
    }

    /**
     * The query line. At rest it is a focusable line (OK edits it), so arriving with Alexa's words does not
     * throw the keyboard over the results; while editing it is a text field with the system keyboard.
     */
    @Composable
    private fun QueryField(focus: FocusRequester) {
        val c = Hall.colors
        val interaction = remember { MutableInteractionSource() }
        val focused by interaction.collectIsFocusedAsState()
        Row(
            Modifier.padding(horizontal = Gutter).fillMaxWidth()
                .clip(RoundedCornerShape(6.dp)).background(c.raised)
                .border(2.dp, if (focused) c.brass else Color.Transparent, RoundedCornerShape(6.dp))
                .then(if (editing) Modifier else Modifier.focusRequester(focus).clickable(interaction, null) { editing = true })
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = c.dim, modifier = Modifier.size(26.dp))
            Box(Modifier.padding(start = 14.dp).weight(1f)) {
                if (query.isEmpty()) Text("Titre, chaîne, app…", style = Type.title, color = c.faint)
                if (!editing) { Text(query, style = Type.title, color = c.ivory, maxLines = 1, overflow = TextOverflow.Ellipsis); return@Box }
                BasicTextField(
                    value = query, onValueChange = { query = it },
                    textStyle = Type.title.copy(color = c.ivory), cursorBrush = SolidColor(c.brass), singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitted = query.trim(); if (submitted.isNotEmpty()) editing = false }),
                    interactionSource = interaction,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        }
    }

    @Composable
    private fun Line(text: String) =
        Text(text, style = Type.body, color = Hall.colors.dim, modifier = Modifier.padding(horizontal = Gutter + 16.dp))

    @Composable
    private fun Shelf(title: String, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
        Column {
            Text(title, style = Type.section, color = Hall.colors.dim, modifier = Modifier.padding(start = Gutter, bottom = 12.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(horizontal = Gutter, vertical = 8.dp),
                content = content,
            )
        }
    }

    /** A result from another app: its own thumbnail, title and line of detail, lit with brass on focus. */
    @OptIn(ExperimentalTvMaterial3Api::class)
    @Composable
    private fun Hit(h: SearchHit, icon: androidx.compose.ui.graphics.ImageBitmap?, onClick: () -> Unit) {
        val c = Hall.colors
        val thumb by produceState(h.imageUrl?.let(RemoteImage::cached), h.imageUrl) {
            if (value == null) value = h.imageUrl?.let { RemoteImage.load(it) }
        }
        Card(
            onClick = onClick,
            modifier = Modifier.width(256.dp),
            shape = CardDefaults.shape(RoundedCornerShape(5.dp)),
            colors = CardDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
            border = CardDefaults.border(focusedBorder = androidx.tv.material3.Border(BorderStroke(2.dp, c.brass))),
            scale = CardDefaults.scale(focusedScale = 1.05f),
        ) {
            Column {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(5.dp)).background(c.raised)) {
                    val t = thumb
                    when {
                        // Posters (portrait) are shown whole on the velvet; stills fill the frame.
                        t != null -> Image(BitmapPainter(t.asImageBitmap(), filterQuality = FilterQuality.Medium), null,
                            contentScale = if (t.height > t.width) ContentScale.Fit else ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        icon != null -> Image(BitmapPainter(icon), null, Modifier.align(Alignment.Center).size(48.dp))
                    }
                    h.durationMs?.takeIf { it > 0 }?.let { ms ->
                        val s = ms / 1000
                        Text(
                            if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60),
                            style = Type.status, color = c.ivory,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                                .clip(RoundedCornerShape(3.dp)).background(Color.Black.copy(alpha = 0.75f)).padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(h.title, style = Type.label.copy(fontSize = 15.sp), color = c.ivory, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 10.dp, start = 8.dp, end = 8.dp).height(38.dp))
                Text(h.subtitle.orEmpty(), style = Type.label, color = c.faint, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp, start = 8.dp, end = 8.dp, bottom = 10.dp))
            }
        }
    }

    companion object { private const val TAG = "WaterOSSearch" }
}
