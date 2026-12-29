package com.medcy1.wateros.launcher.service

import android.service.dreams.DreamService
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.medcy1.wateros.launcher.data.PreferencesRepository
import com.medcy1.wateros.launcher.theme.WaterOSTheme
import com.medcy1.wateros.launcher.ui.BoardClockScreen

/**
 * System screensaver: the board's clock alone on black, drifting each minute.
 * Replaces Amazon's ad screensaver once selected as the dream component (WaterStick does it over ADB).
 * Compose needs a lifecycle and saved-state owner, which a DreamService does not provide on its own.
 */
class BoardDream : DreamService(), LifecycleOwner, SavedStateRegistryOwner {

    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        val theme = PreferencesRepository(this).theme.value
        window.decorView.setViewTreeLifecycleOwner(this)
        window.decorView.setViewTreeSavedStateRegistryOwner(this)
        setContentView(ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@BoardDream)
            setViewTreeSavedStateRegistryOwner(this@BoardDream)
            setContent { WaterOSTheme(theme) { BoardClockScreen() } }
        })
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        registry.currentState = Lifecycle.State.RESUMED
    }

    override fun onDreamingStopped() {
        registry.currentState = Lifecycle.State.CREATED
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        registry.currentState = Lifecycle.State.DESTROYED
        super.onDetachedFromWindow()
    }
}
