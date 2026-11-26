@file:OptIn(ExperimentalMaterial3Api::class)

package com.mollydrop.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.core.HkHolidays
import com.mollydrop.app.core.WorkDays
import com.mollydrop.app.core.WorkStats
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.CountdownCfg
import com.mollydrop.app.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val dowNames = listOf("一", "二", "三", "四", "五", "六", "日")
private fun LocalDate.label() = "$year/$monthValue/$dayOfMonth（${dowNames[dayOfWeek.value - 1]}）"

/** Progress bar + the numbers, used in the screensaver tab and the editor. */
@Composable
fun WorkSummary(s: WorkStats) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(if (s.finished) "自由了！" else "還要上班 ${WorkDays.num(s.left)} 天", fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(WorkDays.percent(s), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(s.fraction).height(8.dp).background(MaterialTheme.colorScheme.primary))
        }
        Row(Modifier.fillMaxWidth()) {
            Text("已上班 ${WorkDays.num(s.worked)}/${WorkDays.num(s.total)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("日曆上還有 ${s.calendarLeft} 天", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CountdownEditor(state: AppState, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = state.countdown
    fun upd(f: (CountdownCfg) -> CountdownCfg) = Store.update { it.copy(countdown = f(it.countdown)) }
    var timeFor by remember { mutableStateOf<String?>(null) }
    timeFor?.let { which ->
        val cur = if (which == "start") state.countdown.dayStartMin else state.countdown.dayEndMin
        val tp = rememberTimePickerState(initialHour = cur / 60, initialMinute = cur % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { timeFor = null },
            confirmButton = {
                TextButton(onClick = {
                    val m = tp.hour * 60 + tp.minute
                    upd { if (which == "start") it.copy(dayStartMin = m) else it.copy(dayEndMin = m) }
                    timeFor = null
                }) { Text("好") }
            },
            dismissButton = { TextButton(onClick = { timeFor = null }) { Text("取消") } },
            text = { TimePicker(tp) },
        )
    }

    var pickFor by remember { mutableStateOf<String?>(null) } // "start" | "end" | "extra"
    var showHolidays by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    val now = rememberNow()
    val stats = remember(c, state.hkHolidays, now) { runCatching { WorkDays.compute(c, state, now) }.getOrNull() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("辭職倒數設定") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (stats != null) {
                SectionCard {
                    WorkSummary(stats)
                    Text(
                        buildString {
                            append("合約期間的工作天 ${stats.workdaysInContract} 天（已扣六日、公眾假期")
                            if (c.extraOff.isNotEmpty()) append("、其他假日")
                            append("）\n")
                            append("已上班 = 已過的工作天 ${stats.passedRaw} − AL ${WorkDays.num(c.alTaken)} − MC ${WorkDays.num(c.mcTaken)} = ${WorkDays.num(stats.worked)}\n")
                            append("還要上 = 之後的工作天 ${stats.aheadRaw}")
                            if (stats.remainingAl > 0) append(" − 剩下 AL ${WorkDays.num(stats.remainingAl)}")
                            if (stats.remainingMc > 0) append(" − 剩下 MC ${WorkDays.num(stats.remainingMc)}")
                            append(" = ${WorkDays.num(stats.left)}")
                        },
                        fontSize = 12.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SectionCard {
                OutlinedTextField(c.title, { v -> upd { it.copy(title = v) } }, label = { Text("名稱") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LabeledRow("第一天上班") {
                    OutlinedButton(onClick = { pickFor = "start" }) { Text(c.startDate?.let { LocalDate.parse(it).label() } ?: "選日期") }
                }
                LabeledRow("合約最後一天") {
                    OutlinedButton(onClick = { pickFor = "end" }) { Text(c.endDate?.let { LocalDate.parse(it).label() } ?: "選日期") }
                }
                LabeledRow("今天幾點後算已上班") {
                    Picker(listOf(0, 9, 12, 13, 17, 18, 19), c.countTodayFromHour, { if (it == 0) "一開始就算" else "$it:00" }) { v -> upd { it.copy(countTodayFromHour = v) } }
                }
                LabeledRow("每日開始時間") {
                    OutlinedButton(onClick = { timeFor = "start" }) { Text(hm(c.dayStartMin)) }
                }
                LabeledRow("每日結束時間") {
                    OutlinedButton(onClick = { timeFor = "end" }) { Text(hm(c.dayEndMin)) }
                }
            }

            SectionCard {
                Text("假期", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Text("總共", fontSize = 12.sp, modifier = Modifier.width(96.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    Text("已放", fontSize = 12.sp, modifier = Modifier.width(96.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LeaveRow("年假 AL", c.alTotal, c.alTaken, { v -> upd { it.copy(alTotal = v) } }, { v -> upd { it.copy(alTaken = v) } })
                LeaveRow("病假 MC", c.mcTotal, c.mcTaken, { v -> upd { it.copy(mcTotal = v) } }, { v -> upd { it.copy(mcTaken = v) } })
                Text("可以填半天，例如 0.5。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SwitchRow("剩下的 AL 當作會放完", "會從「還要上」扣掉", c.assumeAlUsed) { v -> upd { it.copy(assumeAlUsed = v) } }
                SwitchRow("剩下的 MC 也當作會放完", null, c.assumeMcUsed) { v -> upd { it.copy(assumeMcUsed = v) } }
            }

            SectionCard {
                Text("香港公眾假期", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                val years = listOfNotNull(c.startDate, c.endDate).map { LocalDate.parse(it).year }.let { if (it.isEmpty()) emptyList() else (it.min()..it.max()).toList() }
                Text(
                    if (years.isEmpty()) "設定日期後會顯示合約期間的假期。"
                    else years.joinToString("、") { y -> "$y 年" + if (HkHolidays.isDownloaded(y, state)) "（政府網站）" else "（內建）" } +
                        (stats?.let { "\n合約期間落在平日的公眾假期：${it.holidaysOnWeekdays.size} 天" } ?: ""),
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !downloading,
                        onClick = {
                            downloading = true
                            scope.launch {
                                val r = runCatching { withContext(Dispatchers.IO) { HkHolidays.download() } }
                                downloading = false
                                Toast.makeText(
                                    context,
                                    r.fold({ "已更新：${it.joinToString("、")} 年" }, { "更新失敗：${it.message}" }),
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        },
                    ) { Text(if (downloading) "更新中…" else "從政府網站更新") }
                    TextButton(onClick = { showHolidays = !showHolidays }) { Text(if (showHolidays) "收起" else "看清單") }
                }
                if (showHolidays && stats != null) {
                    stats.holidaysOnWeekdays.forEach { h ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(h.date.label(), fontSize = 13.sp, modifier = Modifier.width(150.dp))
                            Text(h.name, fontSize = 13.sp)
                        }
                    }
                }
            }

            SectionCard {
                Text("其他不用上班的日子", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("例如公司假、補假。週末和公眾假期不用加。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                c.extraOff.sorted().forEach { d ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(LocalDate.parse(d).label(), fontSize = 14.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { upd { it.copy(extraOff = it.extraOff - d) } }) { Icon(Icons.Filled.Close, "移除") }
                    }
                }
                OutlinedButton(onClick = { pickFor = "extra" }) { Text("新增一天") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    pickFor?.let { which ->
        val initial = when (which) {
            "start" -> c.startDate
            "end" -> c.endDate
            else -> null
        }?.let { LocalDate.parse(it) } ?: LocalDate.now()
        val dp = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickFor = null },
            confirmButton = {
                TextButton(onClick = {
                    dp.selectedDateMillis?.let { ms ->
                        val date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        when (which) {
                            "start" -> upd { it.copy(startDate = date) }
                            "end" -> upd { it.copy(endDate = date) }
                            else -> upd { if (date in it.extraOff) it else it.copy(extraOff = it.extraOff + date) }
                        }
                    }
                    pickFor = null
                }) { Text("確定") }
            },
            dismissButton = { TextButton(onClick = { pickFor = null }) { Text("取消") } },
        ) { DatePicker(state = dp) }
    }
}

@Composable
private fun LeaveRow(label: String, total: Float, taken: Float, onTotal: (Float) -> Unit, onTaken: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, modifier = Modifier.weight(1f))
        NumberField(total, onTotal, Modifier.width(96.dp))
        Spacer(Modifier.width(8.dp))
        NumberField(taken, onTaken, Modifier.width(96.dp))
    }
}

@Composable
private fun NumberField(value: Float, onChange: (Float) -> Unit, modifier: Modifier) {
    var text by remember { mutableStateOf(if (value == 0f) "" else WorkDays.num(value)) }
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            val clean = t.filter { it.isDigit() || it == '.' }.take(5)
            text = clean
            onChange(clean.toFloatOrNull() ?: 0f)
        },
        placeholder = { Text("0") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

private fun hm(min: Int) = "%02d:%02d".format(min / 60, min % 60)
