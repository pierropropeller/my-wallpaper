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
import com.mollydrop.app.core.Wifi
import com.mollydrop.app.data.RuleContext
import com.mollydrop.app.data.Store
import com.mollydrop.app.data.WifiMode
import java.time.LocalDateTime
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

        // Pick which screensaver to show once, when it starts: first matching rule wins.
        val st0 = Store.state.value
        val now = LocalDateTime.now()
        val needScan = st0.profiles.any { it.rule.useWifi && it.rule.wifiMode != WifiMode.CONNECTED }
        val ctx = RuleContext(now.dayOfWeek.value, now.hour * 60 + now.minute, Wifi.connected(this), if (needScan) Wifi.nearby(this) else null)
        val pickedId = st0.pickProfile(ctx)
        if (pickedId == null) {
            // Nothing matches and no fallback: no screensaver.
            Store.log("屏保：沒有符合的規則，不顯示")
            finish()
            return
        }

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@MollyDream)
            setViewTreeSavedStateRegistryOwner(this@MollyDream)
            setContent {
                val state by Store.state.collectAsStateWithLifecycle()
                ScreensaverContent(state.showing(pickedId), onBackgroundTap = { finish() })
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
