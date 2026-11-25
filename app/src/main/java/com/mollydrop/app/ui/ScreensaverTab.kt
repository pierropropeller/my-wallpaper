@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.mollydrop.app.ui

import android.content.Intent
import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.core.WorkDays
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.ClockCfg
import com.mollydrop.app.data.ClockSize
import com.mollydrop.app.data.CountdownStyle
import com.mollydrop.app.data.FontChoice
import com.mollydrop.app.data.ImageSpec
import com.mollydrop.app.data.QuoteMode
import com.mollydrop.app.data.SaverBg
import com.mollydrop.app.data.WorkText
import com.mollydrop.app.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val intervals = listOf(0 to "每次開屏保", 1 to "1 分鐘", 5 to "5 分鐘", 15 to "15 分鐘", 30 to "30 分鐘", 60 to "1 小時", 180 to "3 小時", 1440 to "每天")

@Composable
fun ScreensaverTab(state: AppState, open: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val path = runCatching { withContext(Dispatchers.IO) { Store.importImage(uri) } }.getOrNull() ?: return@launch
            Store.update { it.copy(saver = it.saver.copy(bg = SaverBg.CUSTOM, custom = ImageSpec(path))) }
            Store.cleanupImages()
        }
    }
    fun clock(f: (ClockCfg) -> ClockCfg) = Store.update { it.copy(clock = f(it.clock)) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ScreenTitle("屏保", "只有充電時才會出現的畫面，跟鎖屏壁紙分開設定")

        // ---- preview + background ----
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier
                    .width(120.dp)
                    .aspectRatio(9f / 19.5f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .clickable { open(Sub.PREVIEW) },
            ) { ScreensaverContent(state, Modifier.fillMaxSize(), scale = 0.33f) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("背景用哪張", fontSize = 14.sp)
                SaverBg.entries.forEach { bg ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            if (bg == SaverBg.CUSTOM && state.saver.custom == null) {
                                customPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } else {
                                Store.update { it.copy(saver = it.saver.copy(bg = bg)) }
                            }
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = state.saver.bg == bg, onClick = null, modifier = Modifier.size(36.dp))
                        Text(bg.label, fontSize = 13.sp)
                    }
                }
                if (state.saver.bg == SaverBg.CUSTOM) {
                    TextButton(onClick = { customPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text("換自訂圖")
                    }
                }
                Text("調暗 ${(state.saver.dim * 100).toInt()}%", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = state.saver.dim, valueRange = 0f..0.8f, steps = 7,
                    onValueChange = { v -> Store.update { it.copy(saver = it.saver.copy(dim = v)) } },
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { open(Sub.PREVIEW) }, modifier = Modifier.weight(1f)) { Text("全屏預覽") }
            OutlinedButton(
                onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }
                        .onFailure { Toast.makeText(context, "這支手機找不到屏保設定頁", Toast.LENGTH_LONG).show() }
                },
                modifier = Modifier.weight(1f),
            ) { Text("設為系統屏保") }
        }

        // ---- clock ----
        SectionCard {
            CardHeader("數字時鐘", state.clock.enabled) { v -> clock { it.copy(enabled = v) } }
            if (state.clock.enabled) {
                LabeledRow("大小") {
                    Segmented(ClockSize.entries.toList(), state.clock.size, { it.label }, { v -> clock { it.copy(size = v) } }, Modifier.width(180.dp))
                }
                LabeledRow("字體") { Picker(FontChoice.entries.toList(), state.clock.font, { it.label }) { v -> clock { it.copy(font = v) } } }
                SwitchRow("顯示秒數", checked = state.clock.showSeconds) { v -> clock { it.copy(showSeconds = v) } }
                SwitchRow("24 小時制", checked = state.clock.use24h) { v -> clock { it.copy(use24h = v) } }
                Text("日期顯示", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(state.clock.showYear, { clock { it.copy(showYear = !it.showYear) } }, { Text("年") })
                    FilterChip(state.clock.showMonthDay, { clock { it.copy(showMonthDay = !it.showMonthDay) } }, { Text("月日") })
                    FilterChip(state.clock.showWeekday, { clock { it.copy(showWeekday = !it.showWeekday) } }, { Text("星期幾") })
                    FilterChip(state.clock.showLunar, { clock { it.copy(showLunar = !it.showLunar) } }, { Text("農曆") })
                }
            }
        }

        // ---- quote ----
        SectionCard {
            val q = state.quote
            CardHeader("摘錄", q.enabled) { v -> Store.update { it.copy(quote = it.quote.copy(enabled = v)) } }
            if (q.enabled) {
                LabeledRow("句子清單") {
                    OutlinedButton(onClick = { open(Sub.QUOTES) }) { Text("${q.quotes.size} 句 · 編輯 / 匯入", fontSize = 13.sp) }
                }
                LabeledRow("播放方式") {
                    Segmented(QuoteMode.entries.toList(), q.mode, { it.label }, { v -> Store.update { it.copy(quote = it.quote.copy(mode = v)) } }, Modifier.width(200.dp))
                }
                if (q.mode == QuoteMode.PINNED && q.quotes.isNotEmpty()) {
                    LabeledRow("固定哪一句") {
                        Picker(q.quotes.indices.toList(), q.pinnedIndex.coerceIn(0, q.quotes.lastIndex), { q.quotes[it] }) { i ->
                            Store.update { it.copy(quote = it.quote.copy(pinnedIndex = i)) }
                        }
                    }
                } else {
                    LabeledRow("刷新間隔") {
                        Picker(intervals, intervals.firstOrNull { it.first == q.intervalMinutes } ?: intervals[4], { it.second }) { v ->
                            Store.update { it.copy(quote = it.quote.copy(intervalMinutes = v.first)) }
                        }
                    }
                }
                LabeledRow("字體") { Picker(FontChoice.entries.toList(), q.font, { it.label }) { v -> Store.update { it.copy(quote = it.quote.copy(font = v)) } } }
            }
        }

        // ---- resignation countdown ----
        SectionCard {
            val c = state.countdown
            CardHeader(c.title, c.enabled) { v -> Store.update { it.copy(countdown = it.countdown.copy(enabled = v)) } }
            if (c.enabled) {
                val now = rememberNow()
                val stats = remember(c, state.hkHolidays, now) { runCatching { WorkDays.compute(c, state, now) }.getOrNull() }
                if (stats == null) {
                    Text("還沒設定上班日期。", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    WorkSummary(stats)
                }
                OutlinedButton(onClick = { open(Sub.COUNTDOWNS) }, modifier = Modifier.fillMaxWidth()) { Text("設定上班日期 / 假期") }
                Text("樣式", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CountdownStyle.entries.forEach { s ->
                        FilterChip(c.style == s, { Store.update { it.copy(countdown = it.countdown.copy(style = s)) } }, { Text(s.label) })
                    }
                }
                Text("屏保上顯示（可多選）", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkText.entries.forEach { t ->
                        val on = t in c.texts
                        FilterChip(on, {
                            Store.update { st ->
                                val list = if (on) st.countdown.texts - t else st.countdown.texts + t
                                st.copy(countdown = st.countdown.copy(texts = list))
                            }
                        }, { Text(stats?.let { WorkDays.text(t, it) } ?: t.label) })
                    }
                }
                LabeledRow("字體") { Picker(FontChoice.entries.toList(), c.font, { it.label }) { v -> Store.update { it.copy(countdown = it.countdown.copy(font = v)) } } }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * Real full-screen preview, exactly like the screensaver. 橫向 actually turns the screen 90°
 * (instead of squeezing a landscape box into a portrait phone). Tap to show / hide the controls.
 */
@Composable
fun PreviewScreen(state: AppState, onDone: () -> Unit) {
    var landscape by rememberSaveable { mutableStateOf(false) }
    var controls by rememberSaveable { mutableStateOf(true) }
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current

    DisposableEffect(landscape) {
        activity?.requestedOrientation =
            if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose { }
    }
    DisposableEffect(Unit) {
        val window = activity?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            bars?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { controls = !controls },
    ) {
        ScreensaverContent(state, Modifier.fillMaxSize())
        if (controls) Row(
            Modifier.align(Alignment.TopCenter).padding(top = 20.dp)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { landscape = !landscape }) {
                Text(if (landscape) "轉回直向" else "轉成橫向", color = Color.White)
            }
            TextButton(onClick = onDone) { Text("關閉", color = Color.White) }
        }
    }
}
