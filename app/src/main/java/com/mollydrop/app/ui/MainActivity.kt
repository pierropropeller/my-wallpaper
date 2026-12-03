package com.mollydrop.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mollydrop.app.core.RotateWorker
import com.mollydrop.app.data.Store

/** Sub-screens opened on top of the tabs. Encoded as a string so it survives rotation. */
object Sub {
    const val NONE = ""
    const val NEW_SET = "set:"
    fun set(id: String) = "set:$id"
    fun special(id: String?) = "special:${id.orEmpty()}"
    const val QUOTES = "quotes"
    const val COUNTDOWNS = "countdowns"
    const val PREVIEW = "preview"
    const val LOG = "log"
    const val PROFILES = "profiles"
    const val LOCK_WIDGETS = "lockwidgets"
    fun rule(id: String) = "rule:$id"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        setContent {
            val state by Store.state.collectAsStateWithLifecycle()
            ThemeRevealHost(state.appDark) { App() }
        }
    }

    override fun onResume() {
        super.onResume()
        RotateWorker.kick(this)
    }

    override fun onPause() {
        super.onPause()
        // Settings may have changed: redraw the lock-screen widgets.
        com.mollydrop.app.widget.LockWidget.updateAll(this)
    }
}

@Composable
private fun App() {
    val state by Store.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }
    var sub by rememberSaveable { mutableStateOf(Sub.NONE) }
    var wallPage by rememberSaveable { mutableStateOf(0) }
    val close = { sub = Sub.NONE }
    BackHandler(enabled = sub != Sub.NONE) { close() }

    when {
        sub.startsWith("set:") -> SetEditor(state, sub.removePrefix("set:").ifEmpty { null }, onDone = close)
        sub.startsWith("special:") -> SpecialEditor(state, sub.removePrefix("special:").ifEmpty { null }, onDone = close)
        sub == Sub.QUOTES -> QuoteEditor(state, onDone = close)
        sub == Sub.COUNTDOWNS -> CountdownEditor(state, onDone = close)
        sub == Sub.PREVIEW -> PreviewScreen(state, onDone = close)
        sub == Sub.LOG -> LogScreen(onDone = close)
        sub == Sub.LOCK_WIDGETS -> LockWidgetsScreen(state, onDone = close)
        sub == Sub.PROFILES -> ProfilesScreen(state, openRule = { sub = Sub.rule(it) }, onDone = close)
        sub.startsWith("rule:") -> RuleEditor(
            state, sub.removePrefix("rule:"),
            editLayout = { Store.update { s -> s.editProfile(sub.removePrefix("rule:")) }; tab = 1; close() },
            onDone = { sub = Sub.PROFILES },
        )
        else -> Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Outlined.Wallpaper, null) }, label = { Text("壁紙") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Outlined.BatteryChargingFull, null) }, label = { Text("屏保") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Outlined.Settings, null) }, label = { Text("設定") })
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                when (tab) {
                    0 -> WallpaperTab(
                        state, page = wallPage, onPage = { wallPage = it },
                        onEditSet = { id -> sub = if (id == null) Sub.NEW_SET else Sub.set(id) },
                        onEditSpecial = { id -> sub = Sub.special(id) },
                    )
                    1 -> ScreensaverTab(state, open = { sub = it })
                    else -> SettingsTab(state, openLog = { sub = Sub.LOG }, openLockWidgets = { sub = Sub.LOCK_WIDGETS })
                }
            }
        }
    }
}
