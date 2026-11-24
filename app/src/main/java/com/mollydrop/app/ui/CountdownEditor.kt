@file:OptIn(ExperimentalMaterial3Api::class)

package com.mollydrop.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.core.Countdowns
import com.mollydrop.app.data.AfterMode
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.CountUnits
import com.mollydrop.app.data.Countdown
import com.mollydrop.app.data.Repeat
import com.mollydrop.app.data.Store
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

@Composable
fun CountdownEditor(state: AppState, onDone: () -> Unit) {
    var editing by remember { mutableStateOf<Countdown?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("倒數") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editing = Countdown(
                        id = Store.newId(), name = "",
                        target = LocalDate.now().plusDays(7).atStartOfDay().toString(),
                    )
                },
                icon = { Icon(Icons.Filled.Add, null) }, text = { Text("新增倒數") },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())) {
            if (state.countdown.items.isEmpty()) {
                Text("還沒有倒數，按右下角新增一個～", modifier = Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.countdown.items.forEach { c ->
                val v = runCatching { Countdowns.view(c) }.getOrNull()
                Column(Modifier.fillMaxWidth().clickable { editing = c }.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Text(c.name, fontSize = 16.sp)
                    Text(
                        "${v?.targetLabel ?: c.target.take(10)} · ${c.repeat.label} · ${v?.sentence ?: "目前隱藏"}",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }

    editing?.let { c ->
        CountdownDialog(
            initial = c,
            isNew = state.countdown.items.none { it.id == c.id },
            onSave = { saved ->
                Store.update { s ->
                    val items = if (s.countdown.items.any { it.id == saved.id }) s.countdown.items.map { if (it.id == saved.id) saved else it } else s.countdown.items + saved
                    s.copy(countdown = s.countdown.copy(items = items))
                }
                editing = null
            },
            onDelete = {
                Store.update { s -> s.copy(countdown = s.countdown.copy(items = s.countdown.items.filterNot { it.id == c.id })) }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun CountdownDialog(
    initial: Countdown,
    isNew: Boolean,
    onSave: (Countdown) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var d by remember { mutableStateOf(initial) }
    var pickTarget by remember { mutableStateOf(false) }
    var pickStart by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val target = Countdowns.parse(d.target)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "新增倒數" else "編輯倒數") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(d.name, { d = d.copy(name = it) }, label = { Text("名稱") }, singleLine = true)
                LabeledRow("目標日期") { OutlinedButton(onClick = { pickTarget = true }) { Text(target.toLocalDate().toString()) } }
                SwitchRow("指定時間", checked = d.hasTime) { on ->
                    d = d.copy(hasTime = on, target = if (on) d.target else target.toLocalDate().atStartOfDay().toString())
                }
                if (d.hasTime) {
                    LabeledRow("時間") { OutlinedButton(onClick = { pickTime = true }) { Text("%02d:%02d".format(target.hour, target.minute)) } }
                }
                LabeledRow("重複") { Picker(Repeat.entries.toList(), d.repeat, { it.label }) { d = d.copy(repeat = it) } }
                LabeledRow("顯示單位") { Picker(CountUnits.entries.toList(), d.units, { it.label }) { d = d.copy(units = it) } }
                LabeledRow("到了之後") { Picker(AfterMode.entries.toList(), d.after, { it.label }) { d = d.copy(after = it) } }
                LabeledRow("進度條開始日") {
                    OutlinedButton(onClick = { pickStart = true }) { Text(d.start?.take(10) ?: "不設定") }
                }
                if (d.start != null) TextButton(onClick = { d = d.copy(start = null) }) { Text("清除開始日") }
                Text("開始日只有 C 進度條樣式會用到。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(d.copy(name = d.name.trim().ifEmpty { "倒數" })) }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onDelete) { Text("刪除", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )

    if (pickTarget || pickStart) {
        val initialDate = if (pickTarget) target.toLocalDate() else d.start?.let { Countdowns.parse(it).toLocalDate() } ?: LocalDate.now()
        val dp = rememberDatePickerState(initialSelectedDateMillis = initialDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        val close = { pickTarget = false; pickStart = false }
        DatePickerDialog(
            onDismissRequest = close,
            confirmButton = {
                TextButton(onClick = {
                    dp.selectedDateMillis?.let { ms ->
                        val date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        d = if (pickTarget) {
                            d.copy(target = LocalDateTime.of(date, target.toLocalTime()).toString())
                        } else {
                            d.copy(start = date.atStartOfDay().toString())
                        }
                    }
                    close()
                }) { Text("確定") }
            },
            dismissButton = { TextButton(onClick = close) { Text("取消") } },
        ) { DatePicker(state = dp) }
    }

    if (pickTime) {
        val tp = rememberTimePickerState(initialHour = target.hour, initialMinute = target.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimePicker(state = tp) },
            confirmButton = {
                TextButton(onClick = {
                    d = d.copy(target = LocalDateTime.of(target.toLocalDate(), LocalTime.of(tp.hour, tp.minute)).toString())
                    pickTime = false
                }) { Text("確定") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("取消") } },
        )
    }
}
