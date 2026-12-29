package com.medcy1.wateros.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.tv.material3.Border
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.Text
import com.medcy1.wateros.launcher.data.DeviceStatus
import com.medcy1.wateros.launcher.data.readDeviceStatus
import com.medcy1.wateros.launcher.model.AppItem
import com.medcy1.wateros.launcher.theme.Hall
import com.medcy1.wateros.launcher.theme.Motion
import com.medcy1.wateros.launcher.theme.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Height of the screen's centre in the hall, as a fraction: the house light lands from there. */
const val HouseLightY = 0.355f

/** TV safe margin on every edge. */
val Gutter = 48.dp

/**
 * The scope screen, 2.4:1, half the hall's width. Most Fire TV banners are 320x180 px:
 * 190 dp is 380 px at xhdpi, so the banner is drawn at its 2x cap (360 px) and the projection fills the last
 * 20 px from its own edges.
 */
val ScreenHeight = 190.dp
val ScreenWidth = 456.dp

/** A non-state holder: layout positions read at launch time, never during composition. */
class CoordsRef { var coords: LayoutCoordinates? = null }

/** Wall-clock millis, ticking on the second boundary. */
@Composable
fun rememberNow(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(1000 - System.currentTimeMillis() % 1000)
            value = System.currentTimeMillis()
        }
    }
    return now
}

fun frenchDate(millis: Long, pattern: String = "EEEE d MMMM"): String =
    SimpleDateFormat(pattern, Locale.FRENCH).format(Date(millis)).replaceFirstChar { it.uppercase() }

fun clockText(now: Long, seconds: Boolean): String {
    val c = Calendar.getInstance().apply { timeInMillis = now }
    val hm = "%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    return if (seconds) hm + ":%02d".format(c.get(Calendar.SECOND)) else hm
}

/**
 * One line of text that never cuts a word: when it overflows, whole words drop from the end.
 * ponytail: one extra layout pass for long names only; a single overlong word still ellipsises.
 */
@Composable
fun FitText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, align: TextAlign? = null) {
    var shown by remember(text) { mutableStateOf(text) }
    Text(
        shown, style = style, color = color, maxLines = 1, softWrap = false, textAlign = align,
        overflow = TextOverflow.Ellipsis, modifier = modifier,
        onTextLayout = { r ->
            if (r.hasVisualOverflow && shown.trimEnd('…').contains(' ')) shown = shown.trimEnd('…').substringBeforeLast(' ') + "…"
        },
    )
}

@Composable
fun rememberDeviceStatus(): DeviceStatus? {
    val ctx = LocalContext.current
    val status by produceState<DeviceStatus?>(null) {
        while (true) {
            value = withContext(Dispatchers.IO) { runCatching { readDeviceStatus(ctx) }.getOrNull() }
            delay(15_000)
        }
    }
    return status
}

/** One line of true readings: labels dim, values ivory, tabular figures. Offline is the only red. */
@Composable
fun StatusLine(status: DeviceStatus?) {
    val c = Hall.colors
    if (status == null) return
    val items = listOfNotNull(
        null to status.network,
        status.dns?.let { "DNS" to it },
        "Mémoire" to status.memory,
        "Stockage" to status.storage,
        status.temperature?.let { "SoC" to it },
    )
    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        items.forEach { (label, value) ->
            Text(
                buildAnnotatedString {
                    if (label != null) withStyle(SpanStyle(color = c.dim)) { append("$label  ") }
                    val offline = label == null && !status.online
                    withStyle(SpanStyle(color = if (offline) c.negative else c.ivory)) { append(value) }
                },
                style = Type.status, maxLines = 1,
            )
        }
    }
}

/** Clock and date at left, the device's state and the settings door at right. */
@Composable
fun TopLine(showSeconds: Boolean, onOpenSearch: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val c = Hall.colors
    val now = rememberNow()
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(clockText(now, showSeconds), style = Type.clock, color = c.brass)
        Text(frenchDate(now, "EEE d MMM"), style = Type.meta, color = c.dim, modifier = Modifier.padding(start = 14.dp))
        Spacer(Modifier.weight(1f))
        StatusLine(rememberDeviceStatus())
        Spacer(Modifier.width(18.dp))
        HallIconButton(Icons.Outlined.Search, "Rechercher", onOpenSearch)
        Spacer(Modifier.width(8.dp))
        HallIconButton(Icons.Outlined.Settings, "Réglages", onOpenSettings)
    }
}

@Composable
private fun HallIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val c = Hall.colors
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.colors(
            containerColor = Color.Transparent, contentColor = c.dim,
            focusedContainerColor = c.raised, focusedContentColor = c.ivory,
        ),
        border = IconButtonDefaults.border(focusedBorder = Border(BorderStroke(2.dp, c.brass))),
        modifier = Modifier.size(36.dp),
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
    }
}

/** The app's own banner, or a tile composed from its icon on its own colour. */
@Composable
fun BannerArt(app: AppItem, modifier: Modifier = Modifier, iconSize: Dp = 44.dp) {
    if (app.banner != null) {
        Image(
            BitmapPainter(app.banner, filterQuality = FilterQuality.High), contentDescription = null,
            contentScale = ContentScale.Crop, modifier = modifier,
        )
    } else {
        Box(modifier.background(lerp(app.tint, Color.Black, 0.45f)), contentAlignment = Alignment.Center) {
            Image(BitmapPainter(app.icon, filterQuality = FilterQuality.High), contentDescription = null, modifier = Modifier.size(iconSize))
        }
    }
}

/**
 * What the projector puts on the scope screen. The banner fits the screen's height but is never drawn past
 * twice its pixels; its own edge columns are stretched out to the masking (clamp-to-edge), so the screen
 * reads as one picture with the banner's vertical light intact. Columns 2 px in skip the border line some
 * banners carry. Banner-less apps get their icon on their own colour.
 */
@Composable
private fun Projection(app: AppItem?) {
    val c = Hall.colors
    if (app == null) {
        Box(Modifier.fillMaxSize().background(c.raised))
        return
    }
    val banner = app.banner
    if (banner == null || banner.width < 8) {
        Box(Modifier.fillMaxSize().background(lerp(app.tint, Color.Black, 0.5f)), contentAlignment = Alignment.Center) {
            Image(BitmapPainter(app.icon, filterQuality = FilterQuality.High), contentDescription = null, modifier = Modifier.size(96.dp))
        }
        return
    }
    val ground = lerp(app.tint, Color.Black, 0.5f)
    Box(
        Modifier.fillMaxSize().drawBehind {
            val scale = minOf(size.height / banner.height, 2f)
            val w = ((banner.width - 4) * scale).roundToInt()
            val h = (banner.height * scale).roundToInt()
            val left = ((size.width - w) / 2f).roundToInt()
            val top = ((size.height - h) / 2f).roundToInt()
            val bh = banner.height
            val bw = banner.width
            val sw = size.width.roundToInt(); val sh = size.height.roundToInt()
            drawRect(ground)
            // Edge columns run the full height (corners included), then the top and bottom rows fill above and below.
            drawImage(banner, IntOffset(2, 0), IntSize(1, bh), IntOffset(0, 0), IntSize(left + 1, sh), filterQuality = FilterQuality.Low)
            drawImage(banner, IntOffset(bw - 3, 0), IntSize(1, bh), IntOffset(left + w - 1, 0), IntSize(sw - left - w + 1, sh), filterQuality = FilterQuality.Low)
            if (top > 0) {
                drawImage(banner, IntOffset(2, 1), IntSize(bw - 4, 1), IntOffset(left, 0), IntSize(w, top + 1), filterQuality = FilterQuality.Low)
                drawImage(banner, IntOffset(2, bh - 2), IntSize(bw - 4, 1), IntOffset(left, top + h - 1), IntSize(w, sh - top - h + 1), filterQuality = FilterQuality.Low)
            }
            drawImage(banner, IntOffset(2, 0), IntSize(banner.width - 4, bh), IntOffset(left, top), IntSize(w, h), filterQuality = FilterQuality.High)
        },
    )
}

/**
 * The screen at the front of the hall. A projector hotspot falls off toward its corners.
 * [grow] is read in the layer only, so the launch can enlarge it without recomposing anything.
 */
@Composable
fun Screen(app: AppItem?, ref: CoordsRef, grow: () -> Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(ScreenWidth, ScreenHeight)
            .onPlaced { ref.coords = it }
            .graphicsLayer {
                val s = 1f + 0.06f * grow()
                scaleX = s; scaleY = s
            }
            .clip(RoundedCornerShape(3.dp))
            .drawWithCache {
                val hotspot = Brush.radialGradient(
                    0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.32f),
                    center = Offset(size.width / 2f, size.height / 2f), radius = size.width * 0.62f,
                )
                onDrawWithContent {
                    drawContent()
                    drawRect(hotspot)
                }
            },
    ) {
        AnimatedContent(
            targetState = app,
            contentKey = { it?.packageName },
            transitionSpec = { fadeIn(tween(240, easing = Motion.power3Out)) togetherWith fadeOut(tween(180)) },
            label = "projection",
        ) { Projection(it) }
    }
}

/**
 * A seat in the hall: the app's banner, a little dimmed until focused. Focus raises it and sets a brass
 * outline off its edge, inside the scaled layer; no glow. Moving shows a move mark, not just a colour.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(
    app: AppItem,
    showLabel: Boolean,
    onClick: (LayoutCoordinates?) -> Unit,
    onLongClick: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
    moving: Boolean = false,
) {
    val c = Hall.colors
    var focused by remember { mutableStateOf(false) }
    val ref = remember { CoordsRef() }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        when { pressed -> 0.97f; focused || moving -> 1.07f; else -> 1f },
        spring(dampingRatio = 0.78f, stiffness = 520f), label = "seat-scale",
    )
    val lit by animateFloatAsState(if (focused || moving) 1f else 0f, tween(200, easing = Motion.power3Out), label = "seat-lit")

    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .onPlaced { ref.coords = it }
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .drawWithContent {
                    drawContent()
                    if (lit > 0f) {
                        val o = 4.dp.toPx(); val w = 2.5.dp.toPx()
                        drawRoundRect(
                            c.brass, alpha = lit,
                            topLeft = Offset(-o, -o), size = Size(size.width + 2 * o, size.height + 2 * o),
                            cornerRadius = CornerRadius(9.dp.toPx()), style = Stroke(w),
                        )
                    }
                }
                .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocused() }
                .combinedClickable(interactionSource = interaction, indication = null, onClick = { onClick(ref.coords) }, onLongClick = onLongClick)
                .semantics { contentDescription = app.label }
                .clip(RoundedCornerShape(5.dp))
                .background(c.raised)
                // Seats in the dark: unfocused banners sit under a veil of the hall's own black.
                .drawWithContent {
                    drawContent()
                    if (lit < 1f) drawRect(c.salle, alpha = 0.22f * (1f - lit))
                },
        ) {
            BannerArt(app, Modifier.fillMaxSize())
            if (moving) {
                Icon(
                    Icons.Outlined.OpenWith, contentDescription = "En déplacement", tint = c.salle,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp)
                        .clip(RoundedCornerShape(13.dp)).background(c.brass).padding(4.dp),
                )
            }
        }
        if (showLabel) {
            FitText(
                app.label, Type.label, if (focused) c.ivory else c.faint,
                Modifier.padding(top = 10.dp, start = 2.dp),
            )
        }
    }
}

/**
 * The house light: a velvet falloff landing from the screen onto the hall, wider than tall like a
 * pool of light, cached until its colour changes.
 */
fun Modifier.houseLight(color: () -> Color, salle: Color) = drawWithCache {
    val col = color()
    val cx = size.width / 2f
    val cy = size.height * HouseLightY
    val sx = 1.8f
    val brush = Brush.radialGradient(
        // ponytail: three stops with the middle at 0.5 stay an analytic gradient in Android 11's Skia; more stops
        // fall back to a gradient texture rebuilt on every frame of the ambient colour change.
        0f to col, 0.5f to lerp(col, salle, 0.3f), 1f to salle,
        center = Offset(cx, cy), radius = size.height * 0.85f,
    )
    // One full-screen pass: in the stretched space this rect covers the whole window, its rim already salle.
    onDrawBehind {
        scale(sx, 1f, Offset(cx, cy)) { drawRect(brush, topLeft = Offset(cx - cx / sx, 0f), size = Size(size.width / sx, size.height)) }
    }
}
