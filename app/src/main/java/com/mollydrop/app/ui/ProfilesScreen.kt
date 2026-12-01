@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.mollydrop.app.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.core.Wifi
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.ProfileRule
import com.mollydrop.app.data.SaverProfile
import com.mollydrop.app.data.Store
import com.mollydrop.app.data.WifiMode

private val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
private fun hm(min: Int) = "%02d:%02d".format(min / 60, min % 60)

fun ProfileRule.timeText(): String? {
    if (!useTime) return null
    val d = days.sorted()
    val dayText = when {
        d.size == 7 -> "每天"
        d == listOf(1, 2, 3, 4, 5) -> "週一至五"
        d == listOf(6, 7) -> "週六、日"
        d.isEmpty() -> "沒揀日子"
        else -> "週" + d.joinToString("、") { dayLabels[it - 1] }
    }
    return dayText + if (allDay) " 全天" else " ${hm(startMin)}–${hm(endMin)}"
}

fun ProfileRule.wifiText(): String? {
    if (!useWifi) return null
    if (ssids.isEmpty()) return "${wifiMode.label}（還沒加 Wi‑Fi）"
    return wifiMode.label + ssids.joinToString("、") { "「$it」" }
}

/** One line for the screensaver tab. */
fun AppState.ruleSummary(p: SaverProfile): String {
    val parts = listOfNotNull(p.rule.timeText(), p.rule.wifiText())
    val base = when {
        parts.isEmpty() -> null
        parts.size == 2 -> parts.joinToString(if (p.rule.needBoth) " 而且 " else " 或者 ")
        else -> parts[0]
    }
    val fb = fallbackId == p.id
    return when {
        base != null && fb -> "$base；全部都不符合時也用這個"
        base != null -> base
        fb -> "全部都不符合時用這個"
        else -> "沒有規則，不會自動用"
    }
}

/** 屏保規則: priority list (top = 1 = first), reorder, and what to use when nothing matches. */
@Composable
fun ProfilesScreen(state: AppState, openRule: (String) -> Unit, onDone: () -> Unit) {
    fun move(i: Int, d: Int) = Store.update { s ->
        val l = s.profiles.toMutableList()
        val j = i + d
        if (j !in l.indices) return@update s
        val t = l[i]; l[i] = l[j]; l[j] = t
        s.copy(profiles = l)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("屏保規則") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "充電開屏保時，由上往下檢查，第一個符合的就用。按 ▲▼ 改先後，越上面越優先。",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
            OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                state.profiles.forEachIndexed { i, p ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val first = i == 0
                        Box(
                            Modifier.size(28.dp).clip(CircleShape)
                                .background(if (first) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${i + 1}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (first) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(Modifier.weight(1f).clickable { openRule(p.id) }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(p.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            p.rule.timeText()?.let { RuleLine(Icons.Filled.Schedule, it) }
                            p.rule.wifiText()?.let { RuleLine(Icons.Filled.Wifi, it) }
                            if (p.rule.useTime && p.rule.useWifi) {
                                Text(if (p.rule.needBoth) "兩個都要符合" else "符合一個就行", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            if (!p.rule.useTime && !p.rule.useWifi) {
                                Text("沒有規則", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column {
                            IconButton(onClick = { move(i, -1) }, enabled = i > 0, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.KeyboardArrowUp, "往上") }
                            IconButton(onClick = { move(i, 1) }, enabled = i < state.profiles.lastIndex, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.KeyboardArrowDown, "往下") }
                        }
                    }
                    HorizontalDivider()
                }
                TextButton(
                    onClick = {
                        val id = Store.newId()
                        Store.update { s ->
                            // A new one starts as a copy of the one being edited, with no rule yet.
                            val src = s.profile(s.editId)!!
                            s.copy(profiles = s.profiles + src.copy(id = id, name = "屏保 ${s.profiles.size + 1}", rule = ProfileRule()))
                        }
                        openRule(id)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("＋ 新增屏保", fontWeight = FontWeight.SemiBold) }
            }

            SectionCard {
                Text("全部都不符合的時候", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                FallbackOption("不開屏保", state.fallbackId == null) { Store.update { it.copy(fallbackId = null) } }
                state.profiles.forEachIndexed { i, p ->
                    FallbackOption("用「${i + 1} ${p.name}」", state.fallbackId == p.id) { Store.update { it.copy(fallbackId = p.id) } }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RuleLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FallbackOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.size(36.dp))
        Text(label, fontSize = 14.sp)
    }
}

/** Edit one screensaver's name and when it applies. */
@Composable
fun RuleEditor(state: AppState, id: String, editLayout: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val p = state.profiles.firstOrNull { it.id == id }
    if (p == null) { LaunchedEffect(Unit) { onDone() }; return }
    val index = state.profiles.indexOf(p)
    var name by remember(id) { mutableStateOf(p.name) }
    var rule by remember(id) { mutableStateOf(p.rule) }
    var timeFor by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var hasLoc by remember { mutableStateOf(Wifi.hasPermission(context)) }
    var scanTick by remember { mutableIntStateOf(0) }
    val askLoc = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasLoc = Wifi.hasPermission(context); scanTick++
    }
    fun save() = Store.update { it.updateProfile(id) { pr -> pr.copy(name = name.trim().ifEmpty { pr.name }, rule = rule) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("屏保 ${index + 1}") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = { TextButton(onClick = { save(); onDone() }) { Text("儲存", fontSize = 16.sp, fontWeight = FontWeight.Bold) } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard {
                OutlinedTextField(name, { name = it }, label = { Text("名稱") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }

            // ---- time ----
            SectionCard {
                SwitchRow("按時間", checked = rule.useTime) { rule = rule.copy(useTime = it) }
                if (rule.useTime) {
                    val wk = setOf(1, 2, 3, 4, 5); val we = setOf(6, 7); val all = (1..7).toSet()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(rule.days == wk, { rule = rule.copy(days = wk) }, { Text("平日") })
                        FilterChip(rule.days == we, { rule = rule.copy(days = we) }, { Text("週末") })
                        FilterChip(rule.days == all, { rule = rule.copy(days = all) }, { Text("每天") })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        dayLabels.forEachIndexed { i, l ->
                            val d = i + 1
                            val on = d in rule.days
                            Box(
                                Modifier.size(38.dp).clip(CircleShape)
                                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { rule = rule.copy(days = if (on) rule.days - d else rule.days + d) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(l, fontSize = 14.sp, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    SwitchRow("全天", checked = rule.allDay) { rule = rule.copy(allDay = it) }
                    if (!rule.allDay) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { timeFor = "start" }) { Text(hm(rule.startMin)) }
                            Text("到", modifier = Modifier.align(Alignment.CenterVertically))
                            OutlinedButton(onClick = { timeFor = "end" }) { Text(hm(rule.endMin)) }
                        }
                        Text("結束比開始早＝過夜，例如 23:00 到 08:00", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // ---- Wi‑Fi ----
            SectionCard {
                SwitchRow("按 Wi‑Fi", checked = rule.useWifi) { on ->
                    rule = rule.copy(useWifi = on)
                    if (on && !hasLoc) askLoc.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                if (rule.useWifi) {
                    Segmented(WifiMode.entries.toList(), rule.wifiMode, { it.label }, { rule = rule.copy(wifiMode = it) }, Modifier.fillMaxWidth())
                    if (rule.ssids.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rule.ssids.forEach { s ->
                                InputChip(
                                    selected = true, onClick = { rule = rule.copy(ssids = rule.ssids - s) },
                                    label = { Text(s) }, trailingIcon = { Icon(Icons.Filled.Close, "移除", Modifier.size(16.dp)) },
                                )
                            }
                        }
                    }
                    if (!hasLoc) {
                        Text("要開定位權限才讀得到 Wi‑Fi 名字", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = { askLoc.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }) { Text("開定位權限") }
                    } else {
                        var connected by remember { mutableStateOf<String?>(null) }
                        var nearby by remember { mutableStateOf<Set<String>>(emptySet()) }
                        LaunchedEffect(scanTick) {
                            connected = Wifi.connected(context)
                            nearby = Wifi.nearby(context).orEmpty()
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("現在附近的 Wi‑Fi（點一下加入）", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            IconButton(onClick = { scanTick++ }) { Icon(Icons.Filled.Refresh, "重新掃描") }
                        }
                        val choices = (listOfNotNull(connected) + nearby.sorted()).distinct().filter { it !in rule.ssids }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            choices.take(12).forEach { s ->
                                FilterChip(false, { rule = rule.copy(ssids = rule.ssids + s) }, { Text(if (s == connected) "＋ $s（連著）" else "＋ $s") })
                            }
                        }
                        if (choices.isEmpty()) Text("掃不到，可以按重新掃描或者自己打", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    var manual by remember { mutableStateOf("") }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(manual, { manual = it }, label = { Text("自己打 Wi‑Fi 名") }, singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            val t = manual.trim()
                            if (t.isNotEmpty() && t !in rule.ssids) rule = rule.copy(ssids = rule.ssids + t)
                            manual = ""
                        }) { Text("加入") }
                    }
                    Text("清單裡任何一個符合就算。附近有／沒有靠掃描，Android 會限制次數，可能用上一次的結果；「連著」最準。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (rule.useTime && rule.useWifi) {
                SectionCard {
                    Text("兩個都開的時候", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Segmented(listOf(true, false), rule.needBoth, { if (it) "兩個都要符合" else "符合一個就行" }, { rule = rule.copy(needBoth = it) }, Modifier.fillMaxWidth())
                }
            }

            SectionCard {
                Row(Modifier.fillMaxWidth().clickable { save(); editLayout() }, verticalAlignment = Alignment.CenterVertically) {
                    Text("這個屏保的版面", fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text("去編輯 ›", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        save()
                        Store.update { s ->
                            val src = s.profile(id)!!
                            val l = s.profiles.toMutableList()
                            l.add(l.indexOfFirst { it.id == id } + 1, src.copy(id = Store.newId(), name = src.name + " 副本"))
                            s.copy(profiles = l)
                        }
                        onDone()
                    },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("複製一份") }
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    enabled = state.profiles.size > 1,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("刪除") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    timeFor?.let { which ->
        val cur = if (which == "start") rule.startMin else rule.endMin
        val tp = rememberTimePickerState(initialHour = cur / 60, initialMinute = cur % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { timeFor = null },
            confirmButton = {
                TextButton(onClick = {
                    val m = tp.hour * 60 + tp.minute
                    rule = if (which == "start") rule.copy(startMin = m) else rule.copy(endMin = m)
                    timeFor = null
                }) { Text("好") }
            },
            dismissButton = { TextButton(onClick = { timeFor = null }) { Text("取消") } },
            text = { TimePicker(tp) },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("刪除「${p.name}」？") },
            text = { Text("它的版面、摘錄這些設定都會一起刪掉。") },
            confirmButton = {
                TextButton(onClick = {
                    Store.update { s ->
                        var st = s
                        if (st.editId == id) st = st.editProfile(st.profiles.first { it.id != id }.id)
                        st.copy(
                            profiles = st.profiles.filterNot { it.id == id },
                            fallbackId = st.fallbackId.takeIf { it != id },
                        )
                    }
                    Store.cleanupImages()
                    confirmDelete = false
                    onDone()
                }) { Text("刪除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}
