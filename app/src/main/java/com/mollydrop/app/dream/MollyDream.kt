package com.mollydrop.app.dream

import android.service.dreams.DreamService
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.mollydrop.app.data.Store
import com.mollydrop.app.ui.ScreensaverContent

/** The charging screensaver ("Daydream"). Hosts the same Compose UI as the in-app preview. */
class MollyDream : DreamService(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Interactive so the stress button / countdown toggle can be tapped; a tap on empty space closes it.
        isInteractive = true
        isFullscreen = true
        isScreenBright = false

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@MollyDream)
            setViewTreeSavedStateRegistryOwner(this@MollyDream)
            setContent {
                val state by Store.state.collectAsStateWithLifecycle()
                // Pick ☀ / ☾ once, by the time the screensaver starts.
                val minute = androidx.compose.runtime.remember { java.time.LocalTime.now().let { it.hour * 60 + it.minute } }
                ScreensaverContent(state.forMinute(minute), onBackgroundTap = { finish() })
            }
        }
        setContentView(view)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDreamingStopped() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onDreamingStopped()
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }
}
