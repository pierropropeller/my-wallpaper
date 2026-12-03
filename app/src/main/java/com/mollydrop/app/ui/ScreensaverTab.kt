@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.mollydrop.app.ui

import android.content.Intent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mollydrop.app.core.NowPlaying
import com.mollydrop.app.data.MusicCfg
import com.mollydrop.app.data.MusicLook
import com.mollydrop.app.data.LockPick
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import com.mollydrop.app.core.Fonts
import com.mollydrop.app.data.BarMode
import com.mollydrop.app.data.CountdownCfg
import com.mollydrop.app.data.SaverCfg
import com.mollydrop.app.data.SaverItem
import com.mollydrop.app.data.Slot
import com.mollydrop.app.data.Speed
import com.mollydrop.app.data.StressCfg
import com.mollydrop.app.data.StressLook
import com.mollydrop.app.data.TextSize
import kotlin.math.roundToInt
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.Switch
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
    // null = editing the background (also what you get when you first open the tab).
    var selName by rememberSaveable { mutableStateOf<String?>(null) }
    val sel = selName?.let { n -> Slot.entries.firstOrNull { it.name == n } }
    val primary = MaterialTheme.colorScheme.primary

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ScreenTitle("屏保")
        ProfileSwitcher(state, open) { selName = null }

        // ---- editable preview: same size as the phone frames in 編輯套組 ----
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val w = (maxWidth - 36.dp) / 2 - 8.dp
            val h = w * (19.5f / 9f)
            val screenH = LocalConfiguration.current.screenHeightDp.coerceAtLeast(1)
            Box(
                Modifier
                    .align(Alignment.Center)
                    .width(w)
                    .height(h)
                    .clip(RoundedCornerShape(16.dp))
                    .border(3.dp, if (sel == null) primary else MaterialTheme.colorScheme.onSurface, RoundedCornerShape(16.dp)),
            ) {
                ScreensaverContent(
                    state, Modifier.fillMaxSize(), scale = h.value / screenH,
                    onBackgroundTap = { selName = null },
                    editor = SaverEditor(
                        selected = sel,
                        onSelect = { selName = it.name },
                        onMove = { slot, p ->
                            Store.update { st ->
                                val l = st.saver.layout
                                st.copy(saver = st.saver.copy(layout = if (slot == Slot.UPPER) l.copy(upperPos = p) else l.copy(lowerPos = p)))
                            }
                        },
                    ),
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

        // ---- one thing at a time ----
        SectionCard {
            Text(sel?.label ?: "背景", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (sel == null) {
                BackgroundPanel(state) { customPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            } else {
                val item = state.saver.layout.at(sel)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SaverItem.entries.forEach { it ->
                        FilterChip(item == it, {
                            Store.update { st ->
                                val music = st.saver.music
                                // The fallback can't be something that's now shown in its own slot.
                                val m = if (it != SaverItem.NONE && music.fallback == it) music.copy(fallback = SaverItem.NONE) else music
                                st.copy(saver = st.saver.copy(layout = st.saver.layout.put(sel, it), music = m))
                            }
                        }, { Text(it.label) })
                    }
                }
                if (item != SaverItem.CLOCK && item != SaverItem.NONE) LockToggle(state, item, open)
                val small = sel.textOnly
                when (item) {
                    SaverItem.CLOCK -> ClockPanel(state, small)
                    SaverItem.DATE -> DatePanel(state, small)
                    SaverItem.QUOTE -> QuotePanel(state, open)
                    SaverItem.COUNTDOWN -> CountdownPanel(state, small, open)
                    SaverItem.STRESS -> StressPanel(state, small)
                    SaverItem.MUSIC -> MusicPanel(state, small, open)
                    SaverItem.NONE -> Unit
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** ① ② ③ … pills to pick which screensaver to edit, plus when it's used (opens the rules). */
@Composable
private fun ProfileSwitcher(state: AppState, open: (String) -> Unit, onSwitched: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.profiles.forEachIndexed { i, p ->
                    FilterChip(
                        p.id == state.editId,
                        { if (p.id != state.editId) { Store.update { it.editProfile(p.id) }; onSwitched() } },
                        { Text("${i + 1}  ${p.name}") },
                    )
                }
            }
            IconButton(onClick = { open(Sub.PROFILES) }) { Icon(Icons.Filled.Tune, "屏保規則和排序") }
        }
        val cur = state.profile(state.editId)
        if (cur != null) OutlinedCard(onClick = { open(Sub.rule(cur.id)) }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("這個屏保什麼時候用", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(state.ruleSummary(cur), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Text("規則 ›", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun hhmm(min: Int) = "%02d:%02d".format(min / 60, min % 60)

@Composable
private fun MusicPanel(state: AppState, small: Boolean, open: (String) -> Unit) {
    val context = LocalContext.current
    val m = state.saver.music
    fun upd(f: (MusicCfg) -> MusicCfg) = saver { it.copy(music = f(it.music)) }
    // Re-check when coming back from the settings page.
    var access by remember { mutableStateOf(NowPlaying.hasAccess(context)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) { access = NowPlaying.hasAccess(context); NowPlaying.refresh(context) } }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    if (!access) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("要開「通知存取權」才讀到正在播的歌", fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            }) { Text("去開") }
        }
    }
    if (!small) LabeledRow("樣子") {
        Segmented(MusicLook.entries.toList(), m.look, { it.label }, { v -> upd { it.copy(look = v) } }, Modifier.width(200.dp))
    }
    if (!small && m.look == MusicLook.CARD) {
        SwitchRow("顯示封面", checked = m.showArt) { v -> upd { it.copy(showArt = v) } }
        SwitchRow("播放按鈕", "上一首／暫停／下一首，放正中才有", m.controls) { v -> upd { it.copy(controls = v) } }
    }
    LabeledRow("文字大小") {
        Segmented(TextSize.entries.toList(), m.size, { it.label }, { v -> upd { it.copy(size = v) } }, Modifier.width(180.dp))
    }
    if (!small && m.look == MusicLook.CARD && m.showArt) {
        LabeledRow("圖片大小") {
            Segmented(TextSize.entries.toList(), m.artSize, { it.label }, { v -> upd { it.copy(artSize = v) } }, Modifier.width(180.dp))
        }
        LabeledRow("封面圓角") {
            Slider(
                value = m.artRadius.toFloat(),
                onValueChange = { v -> upd { it.copy(artRadius = v.toInt()) } },
                valueRange = 0f..50f,
                modifier = Modifier.width(150.dp),
            )
            Text("${m.artRadius}%", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(40.dp).padding(start = 6.dp))
        }
    }
    FontPills(m.font) { f -> upd { it.copy(font = f) } }
    Text("沒在播的時候顯示", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val used = Slot.entries.map { state.saver.layout.at(it) }.toSet()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(SaverItem.STRESS, SaverItem.CLOCK, SaverItem.DATE, SaverItem.QUOTE, SaverItem.COUNTDOWN, SaverItem.NONE).forEach { it ->
            val taken = it != SaverItem.NONE && it in used
            FilterChip(m.fallback == it, { upd { c -> c.copy(fallback = it) } }, { Text(if (taken) "${it.label}（已用）" else it.label) }, enabled = !taken)
        }
    }
    // The fallback's own settings, right here.
    val fb = m.fallback
    if (fb != SaverItem.NONE && fb !in used) {
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        Text("沒在播時的「${fb.label}」", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        when (fb) {
            SaverItem.CLOCK -> ClockPanel(state, small)
            SaverItem.DATE -> DatePanel(state, small)
            SaverItem.QUOTE -> QuotePanel(state, open)
            SaverItem.COUNTDOWN -> CountdownPanel(state, small, open)
            SaverItem.STRESS -> StressPanel(state, small)
            else -> Unit
        }
    }
}

/** 也放上鎖屏小工具: tick this profile's [item] for the lock screen (at most 3 in total). */
@Composable
private fun LockToggle(state: AppState, item: SaverItem, open: (String) -> Unit) {
    val id = state.editId
    val on = state.lockPicks.any { it.profileId == id && it.item == item }
    val full = !on && state.lockPicks.size >= LockPick.MAX
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("也放上鎖屏小工具", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Switch(checked = on, enabled = !full, onCheckedChange = { Store.update { it.toggleLock(id, item) } })
        }
        Text(
            if (full) "已經勾滿 ${LockPick.MAX} 樣（全部屏保加起來），要先拿走一樣" else "已勾 ${state.lockPicks.size}/${LockPick.MAX} 樣 · 位置在鎖屏那邊拖",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable { open(Sub.LOCK_WIDGETS) },
        )
    }
}

/** Font choices as pills, each written in its own font. */
@Composable
private fun FontPills(selected: FontChoice, onSelect: (FontChoice) -> Unit) {
    Text("字體", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FontChoice.entries.forEach { f ->
            FilterChip(f == selected, { onSelect(f) }, { Text(f.label, fontFamily = Fonts.family(f)) })
        }
    }
}

private fun saver(f: (SaverCfg) -> SaverCfg) = Store.update { it.copy(saver = f(it.saver)) }

@Composable
private fun BackgroundPanel(state: AppState, pickCustom: () -> Unit) {
    SaverBg.entries.forEach { bg ->
        Row(
            Modifier.fillMaxWidth().clickable {
                if (bg == SaverBg.CUSTOM && state.saver.custom == null) pickCustom() else saver { it.copy(bg = bg) }
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = state.saver.bg == bg, onClick = null, modifier = Modifier.size(36.dp))
            Text(bg.label, fontSize = 14.sp)
        }
    }
    if (state.saver.bg == SaverBg.CUSTOM) TextButton(onClick = pickCustom) { Text("換自訂圖") }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("調暗", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = state.saver.dim, valueRange = 0f..0.8f, steps = 7,
            onValueChange = { v -> saver { it.copy(dim = v) } },
            modifier = Modifier.weight(1f),
        )
        Text("${(state.saver.dim * 100).roundToInt()}%", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ClockPanel(state: AppState, small: Boolean) {
    fun clock(f: (ClockCfg) -> ClockCfg) = Store.update { it.copy(clock = f(it.clock)) }
    LabeledRow("大小") {
        Segmented(ClockSize.entries.toList(), state.clock.size, { it.label }, { v -> clock { it.copy(size = v) } }, Modifier.width(180.dp))
    }
    FontPills(state.clock.font) { v -> clock { it.copy(font = v) } }
    SwitchRow("顯示秒數", checked = state.clock.showSeconds) { v -> clock { it.copy(showSeconds = v) } }
    SwitchRow("24 小時制", checked = state.clock.use24h) { v -> clock { it.copy(use24h = v) } }
}

@Composable
private fun DatePanel(state: AppState, small: Boolean) {
    fun clock(f: (ClockCfg) -> ClockCfg) = Store.update { it.copy(clock = f(it.clock)) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(state.clock.showYear, { clock { it.copy(showYear = !it.showYear) } }, { Text("年") })
        FilterChip(state.clock.showMonthDay, { clock { it.copy(showMonthDay = !it.showMonthDay) } }, { Text("月日") })
        FilterChip(state.clock.showWeekday, { clock { it.copy(showWeekday = !it.showWeekday) } }, { Text("星期幾") })
        FilterChip(state.clock.showLunar, { clock { it.copy(showLunar = !it.showLunar) } }, { Text("農曆") })
    }
    LabeledRow("大小") {
        Segmented(TextSize.entries.toList(), state.saver.date.size, { it.label }, { v -> saver { it.copy(date = it.date.copy(size = v)) } }, Modifier.width(180.dp))
    }
    FontPills(state.saver.date.font) { v -> saver { it.copy(date = it.date.copy(font = v)) } }
}

@Composable
private fun QuotePanel(state: AppState, open: (String) -> Unit) {
    val q = state.quote
    LabeledRow("句子") {
        OutlinedButton(onClick = { open(Sub.QUOTES) }) { Text("${q.quotes.size} 句 · 編輯", fontSize = 13.sp) }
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
    LabeledRow("大小") {
        Segmented(TextSize.entries.toList(), q.size, { it.label }, { v -> Store.update { it.copy(quote = it.quote.copy(size = v)) } }, Modifier.width(180.dp))
    }
    FontPills(q.font) { v -> Store.update { it.copy(quote = it.quote.copy(font = v)) } }
}

@Composable
private fun CountdownPanel(state: AppState, small: Boolean, open: (String) -> Unit) {
    val c = state.countdown
    fun upd(f: (CountdownCfg) -> CountdownCfg) = Store.update { it.copy(countdown = f(it.countdown)) }
    val now = rememberNow()
    val stats = remember(c, state, now) { runCatching { WorkDays.compute(c, state, now) }.getOrNull() }
    if (!small) {
        Text("進度條", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Segmented(BarMode.entries.toList(), c.bar, { it.label }, { v -> upd { it.copy(bar = v) } }, Modifier.fillMaxWidth())
        if (c.bar == BarMode.MAX) Text("全年和本日哪個大就顯示哪個", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("寬度", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = c.barWidth, valueRange = 0.4f..1f, steps = 11,
                onValueChange = { v -> upd { it.copy(barWidth = v) } },
                modifier = Modifier.weight(1f),
            )
            Text("${(c.barWidth * 100).roundToInt()}%", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Text("顯示內容", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    LabeledRow("文字大小") {
        Segmented(TextSize.entries.toList(), c.textSize, { it.label }, { v -> upd { it.copy(textSize = v) } }, Modifier.width(180.dp))
    }
    FontPills(c.font) { v -> upd { it.copy(font = v) } }
    OutlinedButton(onClick = { open(Sub.COUNTDOWNS) }, modifier = Modifier.fillMaxWidth()) { Text("設定上班日期 / 假期") }
}

@Composable
private fun StressPanel(state: AppState, small: Boolean) {
    val s = state.saver.stress
    fun upd(f: (StressCfg) -> StressCfg) = saver { it.copy(stress = f(it.stress)) }
    if (!small) LabeledRow("樣子") {
        Segmented(StressLook.entries.toList(), s.look, { it.label }, { v -> upd { it.copy(look = v) } }, Modifier.width(180.dp))
    }
    if (small || s.look == StressLook.KAO) {
        listOf("平時", "點幾下", "點好多下").forEachIndexed { i, label ->
            OutlinedTextField(
                value = s.kaos.getOrElse(i) { "" },
                onValueChange = { v ->
                    upd { st ->
                        val list = st.kaos.toMutableList()
                        while (list.size < 3) list += ""
                        list[i] = v
                        st.copy(kaos = list)
                    }
                },
                label = { Text(label) }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    LabeledRow("大小") {
        Segmented(TextSize.entries.toList(), s.size, { it.label }, { v -> upd { it.copy(size = v) } }, Modifier.width(180.dp))
    }
    LabeledRow("變回去速度") {
        Segmented(Speed.entries.toList(), s.decay, { it.label }, { v -> upd { it.copy(decay = v) } }, Modifier.width(180.dp))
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

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        ScreensaverContent(state, Modifier.fillMaxSize(), onBackgroundTap = { controls = !controls })
        if (controls) Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp)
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
