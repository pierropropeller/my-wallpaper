@file:OptIn(ExperimentalMaterial3Api::class)

package com.mollydrop.app.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.BuildConfig
import com.mollydrop.app.MollyApp
import com.mollydrop.app.core.RotateWorker
import com.mollydrop.app.core.WallpaperApplier
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.Store
import com.mollydrop.app.data.Toggles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsTab(state: AppState, openLog: () -> Unit, openLockWidgets: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickTime by remember { mutableStateOf(false) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun toggle(f: (Toggles) -> Toggles) {
        Store.update { it.copy(toggles = f(it.toggles)) }
        RotateWorker.schedule(context)
        RotateWorker.kick(context)
    }
    val t = state.toggles

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle("設定", "出 bug 就先關掉對應的開關")

        SectionLabel("功能開關")
        SectionCard {
            SwitchRow("自動每日換壁紙", if (t.autoRotate) "開啟中" else "關掉就停在現在這張", t.autoRotate) { v -> toggle { it.copy(autoRotate = v) } }
            SwitchRow("套用到主畫面", null, t.applyHome) { v -> toggle { it.copy(applyHome = v) } }
            SwitchRow("套用到鎖定畫面", "部分手機的鎖屏會另外處理", t.applyLock) { v -> toggle { it.copy(applyLock = v) } }
            SwitchRow("跟隨系統深淺色", "關掉的話固定用淺色排程", t.followTheme) { v -> toggle { it.copy(followTheme = v) } }
            SwitchRow("啟用 MollyDrop 屏保", "關掉後系統屏保清單裡就不會出現它", t.dreamEnabled) { v ->
                Store.update { it.copy(toggles = it.toggles.copy(dreamEnabled = v)) }
                MollyApp.setDreamEnabled(context, v)
            }
            SwitchRow("屏保防烙印微移", "整個畫面每分鐘慢慢挪幾個像素", t.burnInShift) { v -> Store.update { it.copy(toggles = it.toggles.copy(burnInShift = v)) } }
            SwitchRow("換圖失敗時通知我", null, t.notifyOnFail) { v ->
                Store.update { it.copy(toggles = it.toggles.copy(notifyOnFail = v)) }
                if (v && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        SectionLabel("其他")
        SectionCard {
            LabeledRow("App 外觀") {
                Picker(listOf<Boolean?>(null, false, true), state.appDark, { when (it) { null -> "跟隨系統"; false -> "淺色"; true -> "深色" } }) { v ->
                    Store.update { it.copy(appDark = v) }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ClickRow("每天換圖時間", "%02d:%02d".format(state.changeHour, state.changeMinute)) { pickTime = true }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ClickRow("立即重新套用今天", "套用") {
                scope.launch {
                    val r = withContext(Dispatchers.Default) { WallpaperApplier.applyIfNeeded(context, force = true) }
                    val msg = when (r) {
                        is WallpaperApplier.Result.Applied -> "已套用「${r.setName}」"
                        is WallpaperApplier.Result.NothingScheduled -> "${r.day}沒有指定套組"
                        is WallpaperApplier.Result.Failed -> r.reason
                        WallpaperApplier.Result.Skipped -> "主畫面和鎖屏都關掉了"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ClickRow("鎖屏小工具", "已勾 ${state.lockPicks.size}/3", openLockWidgets)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ClickRow("查看紀錄", "最近 50 筆", openLog)
        }
        Text(
            "MollyDrop v${BuildConfig.VERSION_NAME}" + (Store.lastAppliedAt?.let { " · 上次換圖 $it" } ?: ""),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(24.dp))
    }

    if (pickTime) {
        val tp = rememberTimePickerState(initialHour = state.changeHour, initialMinute = state.changeMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text("每天幾點換？") },
            text = { TimePicker(state = tp) },
            confirmButton = {
                TextButton(onClick = {
                    Store.update { it.copy(changeHour = tp.hour, changeMinute = tp.minute) }
                    RotateWorker.kick(context)
                    pickTime = false
                }) { Text("確定") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun ClickRow(title: String, value: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp)) {
        Text(title, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun LogScreen(onDone: () -> Unit) {
    var lines by remember { mutableStateOf(Store.readLog()) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("紀錄") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = { TextButton(onClick = { Store.clearLog(); lines = emptyList() }) { Text("清空") } },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (lines.isEmpty()) Text("目前沒有紀錄", color = MaterialTheme.colorScheme.onSurfaceVariant)
            lines.forEach { Text(it, fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
        }
    }
}
