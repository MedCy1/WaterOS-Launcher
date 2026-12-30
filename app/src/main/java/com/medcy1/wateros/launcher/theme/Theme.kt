package com.medcy1.wateros.launcher.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.medcy1.wateros.launcher.R
import com.medcy1.wateros.launcher.model.ThemeOption

/**
 * Salle obscure. The hall is dark ([salle]); the house light ([houseLight]) lands on it from the screen;
 * ivory is the projected light and the ink; brass marks only what is focused, selected or timed.
 */
@Immutable
data class HallColors(
    val salle: Color,
    /** Colour of the house-light falloff around the screen. Equal to [salle] when the variant has none. */
    val houseLight: Color,
    /** Side panels: opaque velvet. */
    val panel: Color,
    /** A step up from the panel, for the selected row and empty screens. */
    val raised: Color,
    val ivory: Color = Color(0xFFF4EFE6),
    val dim: Color = Color(0xFFA89A8C),
    val faint: Color = Color(0xFF9A8C80),
    val brass: Color = Color(0xFFC9A25B),
    val negative: Color = Color(0xFFE5675A),
    /** Whether the house light may take the focused app's colour. */
    val ambient: Boolean = true,
)

fun hallColors(theme: ThemeOption): HallColors = when (theme) {
    ThemeOption.VELOURS -> HallColors(
        salle = Color(0xFF0B0708), houseLight = Color(0xFF3A0F14),
        panel = Color(0xFF170A0C), raised = Color(0xFF2A1215),
    )
    ThemeOption.AMBRE -> HallColors(
        salle = Color(0xFF0A0806), houseLight = Color(0xFF3A2410),
        panel = Color(0xFF15100A), raised = Color(0xFF281D11),
    )
    // ponytail: Noir keeps every pixel outside the screen at true black, so the house light and its tint are off.
    ThemeOption.NOIR -> HallColors(
        salle = Color(0xFF000000), houseLight = Color(0xFF000000),
        panel = Color(0xFF0E0C0C), raised = Color(0xFF1E1A1A), ambient = false,
    )
}

/** Title cards: Bodoni Moda instanced at a small optical size, so its hairlines hold at three metres. */
val Bodoni = FontFamily(
    Font(R.font.bodonimoda_semibold, FontWeight.SemiBold),
)

/** Every reading: Archivo, tabular figures where numbers change. */
val Archivo = FontFamily(
    Font(R.font.archivo_regular, FontWeight.Normal),
    Font(R.font.archivo_medium, FontWeight.Medium),
    Font(R.font.archivo_semibold, FontWeight.SemiBold),
)

private val trimmed = PlatformTextStyle(includeFontPadding = false)

object Type {
    val title = TextStyle(fontFamily = Bodoni, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, platformStyle = trimmed)
    val panelTitle = TextStyle(fontFamily = Bodoni, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, platformStyle = trimmed)
    val clock = TextStyle(fontFamily = Archivo, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, fontFeatureSettings = "tnum", platformStyle = trimmed)
    val section = TextStyle(fontFamily = Archivo, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, platformStyle = trimmed)
    val meta = TextStyle(fontFamily = Archivo, fontWeight = FontWeight.Medium, fontSize = 16.sp, fontFeatureSettings = "tnum", platformStyle = trimmed)
    val body = TextStyle(fontFamily = Archivo, fontWeight = FontWeight.Medium, fontSize = 17.sp, fontFeatureSettings = "tnum", platformStyle = trimmed)
    val status = TextStyle(fontFamily = Archivo, fontWeight = FontWeight.Medium, fontSize = 14.sp, fontFeatureSettings = "tnum", platformStyle = trimmed)
    val label = TextStyle(fontFamily = Archivo, fontWeight = FontWeight.Medium, fontSize = 13.sp, platformStyle = trimmed)
}

/** Motion tokens, GSAP names. One dimmer curve for the house lights, the only motion allowed to be slow. */
object Motion {
    val power3Out = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
    val expoOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val dimmer = CubicBezierEasing(0.45f, 0f, 0.2f, 1f)
}

val LocalHall = staticCompositionLocalOf { hallColors(ThemeOption.VELOURS) }

object Hall {
    val colors: HallColors
        @Composable get() = LocalHall.current
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun WaterOSTheme(theme: ThemeOption, content: @Composable () -> Unit) {
    val c = hallColors(theme)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = c.brass, onPrimary = c.salle,
            surface = c.panel, onSurface = c.ivory, onSurfaceVariant = c.dim,
            inverseSurface = c.brass, inverseOnSurface = c.salle,
            background = c.salle, onBackground = c.ivory,
            border = c.brass, error = c.negative,
        ),
    ) {
        CompositionLocalProvider(LocalHall provides c, content = content)
    }
}
