package com.medcy1.wateros.launcher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.medcy1.wateros.launcher.data.PreferencesRepository
import com.medcy1.wateros.launcher.theme.Hall
import com.medcy1.wateros.launcher.theme.Type
import com.medcy1.wateros.launcher.theme.WaterOSTheme
import com.medcy1.wateros.launcher.ui.Gutter
import com.medcy1.wateros.launcher.ui.PanelRow
import com.medcy1.wateros.launcher.ui.Subtitles
import com.medcy1.wateros.launcher.ui.houseLight
import com.medcy1.wateros.launcher.ui.panelNote
import kotlinx.coroutines.delay

/** One entry of Amazon's settings app, opened by its own intent action. */
data class FireSetting(val label: String, val action: String)

/**
 * The Fire TV main settings menu lived inside Amazon's launcher, which WaterStick disables. These actions
 * all resolve to com.amazon.tv.settings.v2 on Fire OS 8. android.settings.SETTINGS and ACCESSIBILITY_SETTINGS
 * are left out on purpose: on Fire TV they land on CTS placeholder screens.
 */
object FireSettings {
    val all = listOf(
        FireSetting("Réseau", "android.settings.WIFI_SETTINGS"),
        FireSetting("Affichage et sons", "android.settings.DISPLAY_SETTINGS"),
        FireSetting("Applications", "com.amazon.device.settings.action.APPLICATIONS"),
        FireSetting("Manettes et appareils Bluetooth", "android.settings.CONTROLLERS_SETTINGS"),
        FireSetting("Préférences", "com.amazon.device.settings.action.PRIVACY_SETTINGS"),
        FireSetting("Ma Fire TV", "com.amazon.device.settings.action.DEVICE"),
        FireSetting("Compte et profils", "com.amazon.device.settings.action.AMAZON_ACCOUNT"),
        FireSetting("Rechercher un réglage", "com.amazon.tv.device.settings.action.SEARCH_SETTINGS"),
    )

    /** Only the entries this device can open, so nothing on screen leads nowhere. */
    fun available(ctx: Context): List<FireSetting> =
        all.filter { s ->
            runCatching {
                val ai = ctx.packageManager.resolveActivity(Intent(s.action), 0)?.activityInfo ?: return@runCatching false
                // An entry guarded by a permission WaterOS does not hold (Amazon's profile picker is
                // signature-only) would only fail on press, so it is not offered.
                ai.permission == null || ctx.checkSelfPermission(ai.permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        }

    /**
     * What the list cannot offer, in words. Fire OS 8.1.8.6 reserves some pages for Amazon's own apps
     * (signature permission); its quick menu still reaches most of them.
     */
    fun notes(ctx: Context, available: List<FireSetting>): List<String> = buildList {
        val stockEnabled = runCatching { ctx.packageManager.getApplicationInfo("com.amazon.tv.launcher", 0).enabled }.getOrDefault(false)
        val scale = Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (amazonMenuBlocked(stockEnabled, scale)) {
            add("Le menu ☰ d'Amazon est bloqué par des animations trop rapides. Pour le réparer, mettez WaterStick à jour puis lancez « waterstick launcher clean ».")
        }
        if (available.isNotEmpty() && available.none { it.action == "android.settings.DISPLAY_SETTINGS" }) {
            add("Affichage, audio et accessibilité : maintenez la touche Accueil. Préférences et compte : réservés au launcher Amazon.")
        }
    }
}

/** Below 1x, the Fire OS 8.1.8.6 launcher closes its side menu without opening the chosen entry. */
fun amazonMenuBlocked(stockEnabled: Boolean, animatorScale: Float) = stockEnabled && animatorScale < 1f

/** Answers amazon.intent.action.MAINSETTINGS (the quick menu's Settings button) with the list above. */
class FireSettingsActivity : ComponentActivity() {

    private var notice by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = PreferencesRepository(this)
        val entries = FireSettings.available(this)
        val notes = FireSettings.notes(this, entries)
        setContent {
            val theme by prefs.theme.collectAsState()
            WaterOSTheme(theme) {
                val c = Hall.colors
                val first = remember { FocusRequester() }
                LaunchedEffect(Unit) { withFrameNanos { }; runCatching { first.requestFocus() } }
                LaunchedEffect(notice) { if (notice != null) { delay(3200); notice = null } }
                Box(Modifier.fillMaxSize().houseLight({ c.houseLight }, c.salle)) {
                    // A programme centred in the hall; eight dense rows fit inside the safe area without scrolling.
                    Column(Modifier.align(Alignment.TopCenter).padding(top = Gutter, bottom = Gutter).width(560.dp)) {
                        Text("Paramètres Fire TV", style = Type.title, color = c.ivory, modifier = Modifier.padding(start = 16.dp))
                        Spacer(Modifier.height(20.dp))
                        if (entries.isEmpty()) {
                            Text("Cet appareil n'a pas les réglages Fire TV.", style = Type.body, color = c.dim, modifier = Modifier.padding(start = 16.dp))
                        }
                        LazyColumn {
                            notes.forEach { panelNote(it) }
                            itemsIndexed(entries, key = { _, s -> s.action }) { i, s ->
                                PanelRow(s.label, { open(s) }, if (i == 0) Modifier.focusRequester(first) else Modifier, dense = true)
                            }
                        }
                    }
                    Subtitles(notice, Modifier.align(Alignment.BottomCenter).padding(bottom = Gutter))
                }
            }
        }
    }

    private fun open(s: FireSetting) {
        runCatching { startActivity(Intent(s.action)) }.onFailure { notice = "Impossible d'ouvrir ${s.label}" }
    }
}
