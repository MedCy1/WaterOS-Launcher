package com.medcy1.wateros.launcher.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.BorderStroke
import androidx.tv.material3.Border
import androidx.tv.material3.DenseListItem
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import com.medcy1.wateros.launcher.FireSettings
import com.medcy1.wateros.launcher.data.PreferencesRepository
import com.medcy1.wateros.launcher.data.hasUsageAccess
import com.medcy1.wateros.launcher.data.screensaverState
import com.medcy1.wateros.launcher.model.AppItem
import com.medcy1.wateros.launcher.model.ThemeOption
import com.medcy1.wateros.launcher.theme.Hall
import com.medcy1.wateros.launcher.theme.Motion
import com.medcy1.wateros.launcher.theme.Type
import kotlin.random.Random

/** Opaque velvet, lit from the top like a curtain under a sconce. */
fun Modifier.velvet(panel: Color, raised: Color) = drawWithCache {
    val brush = Brush.verticalGradient(0f to raised, 0.45f to panel, 1f to panel)
    onDrawBehind { drawRect(brush) }
}

/**
 * Panels scroll only as far as needed to show the focused row. Compose's TV default pivots every focus to
 * 30% of the height, which would lift the action sheet's banner into the edge fade before anything moved.
 */
@OptIn(ExperimentalFoundationApi::class)
private val PanelScroll = object : BringIntoViewSpec {
    // A tenth of the list's height stays clear at each end, so the focused row never sits in the edge fade.
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val m = containerSize * 0.1f
        return when {
            offset >= m && offset + size <= containerSize - m -> 0f
            offset < m || size > containerSize - 2 * m -> offset - m
            else -> offset + size - (containerSize - m)
        }
    }
}

/** A panel that slides in from the right edge over the dimmed hall. The dialog window traps focus and Back. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SidePanel(onDismiss: () -> Unit, width: Dp = 440.dp, content: LazyListScope.(first: FocusRequester) -> Unit) {
    val c = Hall.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val enter = remember { Animatable(0f) }
        val first = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            runCatching { first.requestFocus() }
            enter.animateTo(1f, tween(420, easing = Motion.expoOut))
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            // The list scrolls inside the safe area: it is clipped 48 dp from every edge, the velvet is not.
            Box(
                Modifier
                    .width(width)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = (1f - enter.value) * 80.dp.toPx(); alpha = enter.value }
                    .velvet(c.panel, c.raised)
                    .padding(start = 24.dp, end = Gutter, top = Gutter, bottom = Gutter),
            ) {
                val list = rememberLazyListState()
                CompositionLocalProvider(LocalBringIntoViewSpec provides PanelScroll) { LazyColumn(
                    state = list,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    // Side room so the focused row's scaled brass outline is never cut by the list's edge.
                    contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 24.dp, bottom = 24.dp),
                    // Rows fade out at the safe line instead of being sliced; a panel-sized layer, only while open.
                    modifier = Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                        drawContent()
                        val f = 32.dp.toPx()
                        // Only an edge with more rows beyond it fades; read in draw, so scrolling never recomposes.
                        // Focus can nudge the list a few px; the top fade grows with the scroll so a list at rest is never veiled.
                        val top = if (list.firstVisibleItemIndex > 0) 1f else (list.firstVisibleItemScrollOffset / f).coerceAtMost(1f)
                        if (top > 0f) drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 1f - top), 0.45f to Color.Black.copy(alpha = 1f - top), 1f to Color.Black, startY = 0f, endY = f), size = Size(size.width, f), blendMode = BlendMode.DstIn)
                        if (list.canScrollForward) drawRect(Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Transparent, 1f to Color.Transparent, startY = size.height - f, endY = size.height), topLeft = Offset(0f, size.height - f), size = Size(size.width, f), blendMode = BlendMode.DstIn)
                    },
                ) { content(first) } }
            }
        }
    }
}

fun LazyListScope.panelTitle(text: String) = item {
    Text(text, style = Type.panelTitle, color = Hall.colors.ivory, modifier = Modifier.padding(start = 16.dp, bottom = 18.dp))
}

fun LazyListScope.panelSection(text: String) = item {
    Text(text, style = Type.section, color = Hall.colors.dim, modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp))
}

/** A sentence between rows: information, never focusable. */
fun LazyListScope.panelNote(text: String) = item {
    Text(text, style = Type.body, color = Hall.colors.dim, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
}

/** Focus is the seats' language: a lifted velvet with a brass line, never a brass slab. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun rowBorder() = Border(BorderStroke(2.dp, Hall.colors.brass), shape = RoundedCornerShape(6.dp)).let {
    ListItemDefaults.border(focusedBorder = it, focusedSelectedBorder = it, pressedBorder = it, pressedSelectedBorder = it)
}

/**
 * A row: lifted with a brass line when focused. A selected row carries a check mark, never colour alone.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PanelRow(
    headline: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    selected: Boolean = false,
    dense: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = Hall.colors
    if (dense) {
        DenseListItem(
            selected = selected, onClick = onClick,
            headlineContent = { Text(headline, style = Type.body) },
            trailingContent = trailing,
            shape = ListItemDefaults.shape(RoundedCornerShape(6.dp)),
            scale = ListItemDefaults.scale(focusedScale = 1.02f),
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent, contentColor = c.ivory,
                focusedContainerColor = c.raised, focusedContentColor = c.ivory,
            ),
            border = rowBorder(),
            modifier = modifier,
        )
        return
    }
    ListItem(
        selected = selected,
        onClick = onClick,
        headlineContent = { Text(headline, style = Type.body) },
        supportingContent = supporting?.let { { Text(it, style = Type.label) } },
        trailingContent = trailing ?: if (selected) { { Icon(Icons.Outlined.Check, contentDescription = "Actif", modifier = Modifier.size(22.dp)) } } else null,
        shape = ListItemDefaults.shape(RoundedCornerShape(6.dp)),
        scale = ListItemDefaults.scale(focusedScale = 1.02f),
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent, contentColor = c.ivory,
            focusedContainerColor = c.raised, focusedContentColor = c.ivory,
            selectedContainerColor = Color.Transparent, selectedContentColor = c.ivory,
            focusedSelectedContainerColor = c.raised, focusedSelectedContentColor = c.ivory,
        ),
        border = rowBorder(),
        modifier = modifier,
    )
}

/** On/off said in words, so the state never rests on a colour; it follows the row's ink when focused. */
@Composable
private fun Toggle(checked: Boolean) = Value(if (checked) "Oui" else "Non")

@Composable
private fun Value(text: String) = Text(text, style = Type.body)

@Composable
fun ActionSheet(
    app: AppItem,
    favorite: Boolean,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMove: () -> Unit,
    onHide: () -> Unit,
    onInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    SidePanel(onDismiss) { first ->
        item {
            Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).size(160.dp, 90.dp).clip(RoundedCornerShape(5.dp))) {
                BannerArt(app, Modifier.fillMaxSize(), iconSize = 48.dp)
            }
        }
        panelTitle(app.label)
        item { PanelRow("Ouvrir", { onDismiss(); onOpen() }, Modifier.focusRequester(first)) }
        item { PanelRow(if (favorite) "Retirer des favoris" else "Épingler aux favoris", { onDismiss(); onToggleFavorite() }) }
        item { PanelRow("Déplacer", { onDismiss(); onMove() }) }
        item { PanelRow("Masquer", { onDismiss(); onHide() }) }
        item { PanelRow("Infos de l'app", { onDismiss(); onInfo() }) }
    }
}

@Composable
fun SettingsPanel(
    prefs: PreferencesRepository,
    theme: ThemeOption,
    hiddenApps: List<AppItem>,
    version: String,
    onDismiss: () -> Unit,
    onStart: (Intent, String) -> Unit,
) {
    val ctx = LocalContext.current
    val usage = remember { hasUsageAccess(ctx) }
    val saver = remember { screensaverState(ctx) }
    val fire = remember { FireSettings.available(ctx) }
    val notes = remember { FireSettings.notes(ctx, fire) }
    val cols by prefs.gridColumns.collectAsState()
    val ambient by prefs.ambient.collectAsState()
    val seconds by prefs.showSeconds.collectAsState()
    val labels by prefs.showLabels.collectAsState()
    val hasLight = Hall.colors.ambient

    SidePanel(onDismiss, width = 460.dp) { first ->
        panelTitle("Réglages")
        notes.forEach { panelNote(it) }
        if (fire.isNotEmpty()) {
            panelSection("Paramètres Fire TV")
            fire.forEachIndexed { i, s ->
                item(key = s.action) {
                    // No icons here, so every row in the panel shares one text inset.
                    PanelRow(s.label, { onStart(Intent(s.action), s.label) }, if (i == 0) Modifier.focusRequester(first) else Modifier)
                }
            }
        }
        panelSection("Thème")
        ThemeOption.entries.forEachIndexed { i, t ->
            item(key = t.name) {
                PanelRow(t.displayName, { prefs.setTheme(t) }, if (i == 0 && fire.isEmpty()) Modifier.focusRequester(first) else Modifier, selected = t == theme)
            }
        }
        panelSection("Affichage")
        // Noir has no house light to tint, so the switch is not offered there rather than shown doing nothing.
        if (hasLight) {
            item { PanelRow("Lumière selon l'app", { prefs.setAmbient(!ambient) }) { Toggle(ambient) } }
        }
        item { PanelRow("Secondes sur l'horloge", { prefs.setShowSeconds(!seconds) }) { Toggle(seconds) } }
        item { PanelRow("Noms sous les apps", { prefs.setShowLabels(!labels) }) { Toggle(labels) } }
        item {
            PanelRow(
                "Colonnes", { prefs.setGridColumns(if (cols >= 7) 3 else cols + 1) },
                Modifier.stepper({ prefs.setGridColumns(cols - 1) }, { prefs.setGridColumns(cols + 1) }),
            ) { Value("$cols") }
        }
        panelSection("Apps masquées")
        if (hiddenApps.isEmpty()) {
            item { Text("Aucune", style = Type.body, color = Hall.colors.faint, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) }
        } else {
            hiddenApps.forEach { a -> item(key = a.packageName) { PanelRow(a.label, { prefs.toggleHidden(a.packageName) }) { Value("Rétablir") } } }
        }
        panelSection("Système")
        item {
            PanelRow("Économiseur d'écran", { onStart(Intent(Settings.ACTION_DREAM_SETTINGS), "l'économiseur d'écran") }) {
                Value(if (saver.ours) "WaterOS, ${saver.minutes} min" else "Autre")
            }
        }
        item {
            PanelRow("Statistiques d'usage", { onStart(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS), "les statistiques d'usage") }) {
                Value(if (usage) "Accordées" else "Non accordées")
            }
        }
        item { PanelRow("Version", {}) { Value(version) } }
    }
}

/** Left/right on a row changes its value; OK keeps cycling. */
private fun Modifier.stepper(dec: () -> Unit, inc: () -> Unit) = onPreviewKeyEvent {
    if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (it.key) {
        Key.DirectionLeft -> { dec(); true }
        Key.DirectionRight -> { inc(); true }
        else -> false
    }
}

/** Transient feedback set as a subtitle: ivory on a band of the hall's black, bottom centre. Replaces toasts. */
@Composable
fun Subtitles(text: String?, modifier: Modifier = Modifier) {
    val c = Hall.colors
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn(tween(220)) + slideInVertically(tween(380, easing = Motion.expoOut)) { it / 3 },
        exit = fadeOut(tween(220)),
        modifier = modifier,
    ) {
        Text(
            text.orEmpty(), style = Type.body.copy(fontSize = 19.sp), color = c.ivory, textAlign = TextAlign.Center,
            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.82f)).padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}

/** The screensaver face (see BoardDream): the hall with its lights out, the time alone, moved each minute against burn-in. */
@Composable
fun BoardClockScreen() {
    val c = Hall.colors
    val now = rememberNow()
    val minute = now / 60_000
    val dx = remember(minute) { Random.nextInt(-180, 180) }
    val dy = remember(minute) { Random.nextInt(-110, 110) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fade.animateTo(1f, tween(1600, easing = Motion.dimmer)) }
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(dx.dp, dy.dp).graphicsLayer { alpha = fade.value * 0.85f },
        ) {
            Text(clockText(now, false), style = Type.title.copy(fontSize = 96.sp, fontFeatureSettings = "lnum, tnum"), color = c.ivory)
            Spacer(Modifier.height(14.dp))
            Text(frenchDate(now), style = Type.meta.copy(fontSize = 22.sp), color = c.dim)
        }
    }
}
