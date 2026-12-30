package com.medcy1.wateros.launcher.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.medcy1.wateros.launcher.SearchActivity
import com.medcy1.wateros.launcher.data.PreferencesRepository
import com.medcy1.wateros.launcher.data.relativeTime
import com.medcy1.wateros.launcher.model.AppItem
import com.medcy1.wateros.launcher.model.ThemeOption
import com.medcy1.wateros.launcher.theme.Hall
import com.medcy1.wateros.launcher.theme.Motion
import com.medcy1.wateros.launcher.theme.Type
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/** Apps in the user's order; apps never placed keep alphabetical order after them. */
fun ordered(apps: List<AppItem>, order: List<String>): List<AppItem> {
    val rank = order.withIndex().associate { it.value to it.index }
    return apps.sortedWith(compareBy<AppItem> { rank[it.packageName] ?: Int.MAX_VALUE }.thenBy { it.label.lowercase() })
}

/** Moves [pkg] by [delta] positions inside [list], clamped to the ends. */
fun moved(list: List<String>, pkg: String, delta: Int): List<String> {
    val from = list.indexOf(pkg).takeIf { it >= 0 } ?: return list
    val to = (from + delta).coerceIn(0, list.lastIndex)
    return list.toMutableList().apply { add(to, removeAt(from)) }
}

/**
 * A row that is fully on screen stays put, so the screen and the first row of seats share the first
 * viewport. Anything else lands on a pivot near the top, which keeps the next row on screen: D-pad down
 * then lands in the same column instead of the first cell of an uncomposed row.
 */
@OptIn(ExperimentalFoundationApi::class)
private val SeatPivot = object : BringIntoViewSpec {
    override val scrollAnimationSpec: AnimationSpec<Float> = tween(440, easing = Motion.expoOut)
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        if (offset >= 0f && offset + size <= containerSize) 0f else offset - containerSize * 0.16f
}

/** One clock for the intro: each band reads its own window of the same progress. */
private fun Modifier.reveal(progress: () -> Float, index: Int) = graphicsLayer {
    // Bands start 75 ms apart (0.05 of 1.5 s); the sixth and later share the last slot, so every window ends by 0.95.
    val t = Motion.expoOut.transform(((progress() - 0.2f - index.coerceAtMost(5) * 0.05f) / 0.5f).coerceIn(0f, 1f))
    alpha = t
    translationY = (1f - t) * 22.dp.toPx()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    apps: List<AppItem>,
    lastUsed: Map<String, Long>,
    prefs: PreferencesRepository,
    theme: ThemeOption,
    version: String,
    /** Bumped by the activity on every resume: the house lights come back up. */
    resumeTick: Int,
    /** Starts the app; returns a message for the subtitles when it fails. */
    onLaunch: (AppItem) -> String?,
    /** Starts any other screen (app info, system settings); returns a message when it fails. */
    onStart: (Intent, String) -> String?,
) {
    val c = Hall.colors
    val ctx = LocalContext.current
    val favorites by prefs.favorites.collectAsState()
    val hidden by prefs.hidden.collectAsState()
    val order by prefs.order.collectAsState()
    val columns by prefs.gridColumns.collectAsState()
    val showSeconds by prefs.showSeconds.collectAsState()
    val showLabels by prefs.showLabels.collectAsState()
    val ambient by prefs.ambient.collectAsState()

    val visible = remember(apps, hidden, order) { ordered(apps.filter { it.packageName !in hidden }, order) }
    val favApps = remember(visible, favorites) { visible.filter { it.packageName in favorites } }
    val recents = remember(visible, lastUsed) {
        visible.filter { lastUsed[it.packageName] != null }.sortedByDescending { lastUsed[it.packageName] }.take(8)
    }

    var focused by remember { mutableStateOf<AppItem?>(null) }
    var actionsFor by remember { mutableStateOf<AppItem?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }
    var movingPkg by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val firstTile = remember { FocusRequester() }
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()

    // ponytail: "Remove animations" (WaterStick can set it) turns the lights into a cut; Compose alone does not honour it.
    val motionOff = remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    fun ms(d: Int) = if (motionOff) 0 else d

    // House lights: 1 = hall dark, 0 = lights up. The hall starts dark and the lights rise with every resume.
    val lights = remember { Animatable(1f) }
    val intro = remember { Animatable(if (motionOff) 1f else 0f) }
    val screenRef = remember { CoordsRef() }
    var dimTarget by remember { mutableStateOf<Rect?>(null) }
    var launchingPkg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { intro.animateTo(1f, tween(ms(1500), easing = LinearEasing)) }
    LaunchedEffect(resumeTick) {
        launchingPkg = null
        lights.animateTo(0f, tween(ms(1100), easing = Motion.dimmer))
        dimTarget = null
    }
    LaunchedEffect(visible.isNotEmpty()) { if (visible.isNotEmpty()) runCatching { firstTile.requestFocus() } }
    LaunchedEffect(notice) { if (notice != null) { delay(3200); notice = null } }

    BackHandler(enabled = movingPkg != null) { movingPkg = null }

    /** The signature: the hall goes dark from its edges toward the screen (or the seat), then the app starts. */
    fun launch(app: AppItem, from: LayoutCoordinates?) {
        if (launchingPkg != null) return
        val screen = screenRef.coords?.takeIf { it.isAttached }?.boundsInRoot()?.takeIf { it.top >= 0f && it.height > 0f }
        dimTarget = screen ?: from?.takeIf { it.isAttached }?.boundsInRoot()
        launchingPkg = app.packageName
        scope.launch {
            lights.animateTo(1f, tween(ms(520), easing = Motion.power3Out))
            onLaunch(app)?.let {
                notice = it
                launchingPkg = null
                lights.animateTo(0f, tween(ms(700), easing = Motion.dimmer))
            }
        }
    }

    fun start(intent: Intent, what: String) {
        onStart(intent, what)?.let { settingsOpen = false; notice = it }
    }

    fun tile(app: AppItem, modifier: Modifier = Modifier, firstRow: Boolean = false, labelled: Boolean = true) = @Composable {
        AppTile(
            app = app, showLabel = showLabels && labelled, moving = app.packageName == movingPkg,
            onClick = { from -> if (movingPkg != null) movingPkg = null else launch(app, from) },
            onLongClick = { actionsFor = app },
            onFocused = {
                focused = app
                if (firstRow) scope.launch { withFrameNanos { }; if (grid.firstVisibleItemIndex != 0 || grid.firstVisibleItemScrollOffset != 0) grid.animateScrollToItem(0) }
            },
            modifier = modifier
                // The launched seat grows with the dark, read in the layer only.
                .graphicsLayer {
                    val g = if (app.packageName == launchingPkg && dimTarget != null && screenRef.coords?.isAttached != true) lights.value else 0f
                    scaleX = 1f + 0.08f * g; scaleY = scaleX
                }
                .onPreviewKeyEvent { e ->
                    if (e.key == Key.Menu && e.type == KeyEventType.KeyUp && movingPkg == null) { actionsFor = app; true } else false
                },
        )
    }

    Box(Modifier.fillMaxSize()) {
        HallGround({ focused }, ambient)

        CompositionLocalProvider(LocalBringIntoViewSpec provides SeatPivot) {
            LazyVerticalGrid(
                state = grid,
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = Gutter, end = Gutter, top = Gutter, bottom = 64.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "stage") {
                    Stage(
                        focused = { focused }, lastUsed = lastUsed,
                        showSeconds = showSeconds, screenRef = screenRef,
                        grow = { lights.value },
                        intro = { intro.value },
                        onOpenSettings = { settingsOpen = true },
                    )
                }

                val firstSection = when { favApps.isNotEmpty() -> 0; recents.isNotEmpty() -> 1; else -> 2 }
                fun first(section: Int, i: Int) = if (section == firstSection && i == 0) Modifier.focusRequester(firstTile) else Modifier
                var band = 3
                if (favApps.isNotEmpty()) {
                    header("Favoris", band++, { intro.value })
                    // The first row sits under the title card, which already names the focused seat.
                    shelf(favApps, band++, { intro.value }) { a, i -> tile(a, first(0, i), firstRow = firstSection == 0, labelled = firstSection != 0)() }
                }
                if (recents.isNotEmpty()) {
                    header("Récents", band++, { intro.value })
                    shelf(recents, band++, { intro.value }) { a, i -> tile(a, first(1, i), firstRow = firstSection == 1, labelled = firstSection != 1)() }
                }
                // Nothing is listed while the apps load (a cold start after an app freed memory), never "0".
                if (visible.isNotEmpty()) header("Toutes les apps", band++, { intro.value }, "${visible.size}")
                val gridBand = band
                itemsIndexed(visible, key = { _, it -> "all:" + it.packageName }) { index, app ->
                    val moving = app.packageName == movingPkg
                    val row = index / columns
                    tile(
                        app,
                        Modifier
                            .animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = spring(dampingRatio = 0.85f, stiffness = 400f))
                            .then(if (row < 2) Modifier.reveal({ intro.value }, gridBand + row) else Modifier)
                            .then(first(2, index))
                            .then(if (index % columns == columns - 1 || index == visible.lastIndex) Modifier.endOfRow() else Modifier)
                            .onPreviewKeyEvent { e ->
                                if (!moving || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                val delta = when (e.key) {
                                    Key.DirectionLeft -> -1; Key.DirectionRight -> 1
                                    Key.DirectionUp -> -columns; Key.DirectionDown -> columns
                                    else -> return@onPreviewKeyEvent false
                                }
                                prefs.setOrder(moved(visible.map { it.packageName }, app.packageName, delta))
                                true
                            },
                        firstRow = firstSection == 2 && row == 0,
                    )()
                }
            }
        }

        // While a seat is being moved the way to place it stays on screen, wherever the grid has scrolled.
        Subtitles(if (movingPkg != null) "Flèches pour déplacer, OK pour poser" else notice, Modifier.align(Alignment.BottomCenter).padding(bottom = Gutter))
        HouseLights({ lights.value }, { dimTarget ?: screenRef.coords?.takeIf { it.isAttached }?.boundsInRoot() })
    }

    actionsFor?.let { app ->
        val fav = app.packageName in favorites
        ActionSheet(
            app, fav,
            onOpen = { launch(app, null) },
            onToggleFavorite = {
                prefs.toggleFavorite(app.packageName)
                notice = if (fav) "${app.label} retirée des favoris" else "${app.label} épinglée aux favoris"
            },
            onMove = { movingPkg = app.packageName },
            onHide = {
                prefs.toggleHidden(app.packageName)
                notice = "${app.label} masquée. Réglages pour la rétablir."
            },
            onInfo = { start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}")), app.label) },
            onDismiss = { actionsFor = null },
        )
    }

    if (settingsOpen) {
        SettingsPanel(
            prefs, theme, apps.filter { it.packageName in hidden }, version,
            onDismiss = { settingsOpen = false },
            onStart = ::start,
        )
    }
}

/**
 * The hall's ground and its house light. With the ambient option the light follows the focused app in
 * brightness only: the velvet's hue never changes, a pale banner just raises the light a little.
 */
@Composable
private fun HallGround(focused: () -> AppItem?, ambient: Boolean) {
    val c = Hall.colors
    val app = focused()
    val light = animateColorAsState(
        if (ambient && c.ambient && app != null) c.houseLight.brighter(0.85f + 0.75f * app.tint.luminance()) else c.houseLight,
        tween(800, easing = Motion.power3Out), label = "house-light",
    )
    Box(Modifier.fillMaxSize().houseLight({ light.value }, c.salle))
}

/** Top line, the screen, and the title card under it. */
@Composable
private fun Stage(
    focused: () -> AppItem?,
    lastUsed: Map<String, Long>,
    showSeconds: Boolean,
    screenRef: CoordsRef,
    grow: () -> Float,
    intro: () -> Float,
    onOpenSettings: () -> Unit,
) {
    val c = Hall.colors
    val app = focused()
    val now = rememberNow() / 60_000 * 60_000
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val ctx = LocalContext.current
        TopLine(showSeconds, { ctx.startActivity(Intent(ctx, SearchActivity::class.java)) }, onOpenSettings, Modifier.reveal(intro, 0))
        Spacer(Modifier.height(8.dp))
        Screen(app, screenRef, grow, Modifier.reveal(intro, 1))
        Spacer(Modifier.height(12.dp))
        Column(Modifier.reveal(intro, 2), horizontalAlignment = Alignment.CenterHorizontally) {
            FitText(app?.label.orEmpty(), Type.title, c.ivory, Modifier.fillMaxWidth(), TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(
                app?.let { a -> lastUsed[a.packageName]?.let { relativeTime(it, now) } }.orEmpty(),
                style = Type.meta, color = c.dim, maxLines = 1,
            )
        }
    }
}

/**
 * The house lights. At 1 the hall is black outside the lit rectangle; on the way there the dark comes in
 * from the corners toward it, as an ellipse shaped like the rectangle. Read in draw only: no recomposition.
 */
@Composable
private fun HouseLights(lights: () -> Float, target: () -> Rect?) {
    val salle = Hall.colors.salle
    val black = lerp(salle, Color.Black, 0.5f)
    Box(
        Modifier.fillMaxSize().drawBehind {
            val t = lights()
            if (t <= 0.002f) return@drawBehind
            val r = target() ?: Size(ScreenWidth.toPx(), ScreenHeight.toPx()).let { sz ->
                Rect(Offset((size.width - sz.width) / 2f, size.height * HouseLightY - sz.height / 2f), sz)
            }
            val cx = r.center.x; val cy = r.center.y
            val a = (r.width / r.height).coerceIn(1f, 3f)
            // In the x-compressed space the rectangle is a square; its corners sit at 0.71 of its height.
            val inner = r.height * 0.74f
            val far = max(max(hypot(cx / a, cy), hypot((size.width - cx) / a, cy)), max(hypot(cx / a, size.height - cy), hypot((size.width - cx) / a, size.height - cy)))
            val soft = far * 0.22f
            val radius = far + soft
            val front = inner + (far - inner) * (1f - t)
            val brush = Brush.radialGradient(
                0f to Color.Transparent,
                (front / radius) to Color.Transparent,
                ((front + soft) / radius).coerceAtMost(1f) to black.copy(alpha = 0.96f),
                1f to black.copy(alpha = 0.96f),
                center = Offset(cx, cy), radius = radius,
            )
            scale(a, 1f, Offset(cx, cy)) {
                drawRect(brush, topLeft = Offset(cx - cx / a, 0f), size = Size(size.width / a, size.height), alpha = (t * 2.2f).coerceAtMost(1f))
            }
            // Last stretch: everything outside the lit rectangle (grown with the screen) goes fully dark,
            // the status line and the settings door included, so only the picture is left.
            val close = ((t - 0.55f) / 0.45f).coerceIn(0f, 1f)
            if (close > 0f) {
                val g = 1f + 0.06f * t
                val lit = Rect(cx - r.width * g / 2f, cy - r.height * g / 2f, cx + r.width * g / 2f, cy + r.height * g / 2f)
                clipRect(lit.left, lit.top, lit.right, lit.bottom, ClipOp.Difference) { drawRect(black, alpha = close * 0.96f) }
            }
        },
    )
}

private fun LazyGridScope.header(title: String, band: Int, intro: () -> Float, count: String? = null) =
    item(span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
        val c = Hall.colors
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append(title)
                if (count != null) {
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = c.faint)); append("  $count"); pop()
                }
            },
            style = Type.section, color = c.dim,
            modifier = Modifier.padding(top = 4.dp).reveal(intro, band),
        )
    }

private fun Color.brighter(f: Float) = Color((red * f).coerceIn(0f, 1f), (green * f).coerceIn(0f, 1f), (blue * f).coerceIn(0f, 1f))

/** Right from the last tile of a row stays put instead of jumping to whatever lies right of it. */
private fun Modifier.endOfRow() = focusProperties { right = FocusRequester.Cancel }

/** A row of seats; padding inside the row keeps the focus lift and outline unclipped. */
private fun LazyGridScope.shelf(apps: List<AppItem>, band: Int, intro: () -> Float, tile: @Composable (AppItem, Int) -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }, contentType = "shelf") {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.fillMaxWidth().offset(x = (-12).dp).reveal(intro, band),
        ) {
            items(apps.size, key = { apps[it].packageName }) { i ->
                Box(Modifier.width(150.dp).then(if (i == apps.lastIndex) Modifier.endOfRow() else Modifier)) { tile(apps[i], i) }
            }
        }
    }
