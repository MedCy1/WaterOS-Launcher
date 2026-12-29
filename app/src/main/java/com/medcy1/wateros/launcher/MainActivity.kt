package com.medcy1.wateros.launcher

import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.medcy1.wateros.launcher.data.AppRepository
import com.medcy1.wateros.launcher.data.PreferencesRepository
import com.medcy1.wateros.launcher.data.lastUsed
import com.medcy1.wateros.launcher.model.AppItem
import com.medcy1.wateros.launcher.theme.WaterOSTheme
import com.medcy1.wateros.launcher.ui.HomeScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var appRepo: AppRepository
    private lateinit var prefs: PreferencesRepository

    private var apps by mutableStateOf<List<AppItem>>(emptyList())
    private var used by mutableStateOf<Map<String, Long>>(emptyMap())
    private var resumes by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appRepo = AppRepository(this)
        prefs = PreferencesRepository(this)
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"

        setContent {
            val theme by prefs.theme.collectAsState()
            WaterOSTheme(theme) {
                HomeScreen(
                    apps = apps, lastUsed = used, prefs = prefs, theme = theme, version = version,
                    resumeTick = resumes,
                    onLaunch = ::launch,
                    onStart = ::start,
                )
            }
        }
        // The hall paints every pixel; the window's own background would be a second full-screen fill per frame.
        window.setBackgroundDrawable(null)
    }

    override fun onResume() {
        super.onResume()
        resumes++
        refresh()
    }

    private fun refresh() {
        lifecycleScope.launch {
            // Both land in the same frame so the first focus goes to the right row.
            val loaded = appRepo.getInstalledApps()
            used = withContext(Dispatchers.IO) { runCatching { lastUsed(this@MainActivity, prefs.launches.value) }.getOrDefault(prefs.launches.value) }
            apps = loaded
        }
    }

    /** Returns a message for the subtitles when the launch fails, null on success. */
    private fun launch(app: AppItem): String? {
        val intent = app.launchIntent ?: return "${app.label} n'a pas d'écran de lancement"
        start(Intent(intent), app.label)?.let { return it }
        prefs.recordLaunch(app.packageName)
        used = used + (app.packageName to System.currentTimeMillis())
        return null
    }

    // The hall is already dark when this runs, so the next screen fades in out of it rather than sliding.
    private fun start(intent: Intent, what: String): String? =
        runCatching {
            startActivity(
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                ActivityOptions.makeCustomAnimation(this, android.R.anim.fade_in, android.R.anim.fade_out).toBundle(),
            )
        }.exceptionOrNull()?.let { "Impossible d'ouvrir $what" }
}
