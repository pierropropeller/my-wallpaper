@file:OptIn(ExperimentalMaterial3Api::class)

package com.mollydrop.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.core.RotateWorker
import com.mollydrop.app.core.Specials
import com.mollydrop.app.core.Today
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.SpecialDay
import com.mollydrop.app.data.SpecialLook
import com.mollydrop.app.data.SpecialSource
import com.mollydrop.app.data.Store
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private fun SpecialLook.isUsable(state: AppState): Boolean = when (source) {
    SpecialSource.SET -> state.set(setId) != null
    SpecialSource.UPLOAD -> home != null || lock != null
    SpecialSource.SAME_AS_LIGHT -> true
}

@Composable
fun SpecialEditor(state: AppState, specialId: String?, onDone: () -> Unit) {
    val context = LocalContext.current
    val existing = state.specials.firstOrNull { it.id == specialId }
    val today = Today.effectiveDate(state)
    var draft by remember {
        mutableStateOf(
            existing ?: SpecialDay(
                id = Store.newId(), name = "", month = today.monthValue, day = today.dayOfMonth,
                light = SpecialLook(setId = state.sets.firstOrNull()?.id),
            ),
        )
    }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val pick = rememberImagePicker { tag, path ->
        val dark = tag.startsWith("d")
        val look = if (dark) draft.dark else draft.light
        val updated = if (tag.endsWith(HOME)) look.copy(home = look.home.withPath(path)) else look.copy(lock = look.lock.withPath(path))
        draft = if (dark) draft.copy(dark = updated) else draft.copy(light = updated)
    }

    // The date the picker / "到 …" label work with: this year's (or the one-time year's) start date.
    val startYear = draft.year ?: Specials.nextStart(draft.copy(year = null), today)?.year ?: today.year
    val start = runCatching { LocalDate.of(startYear, draft.month, draft.day) }.getOrNull()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("特別日子") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    TextButton(
                        onClick = {
                    val saved = draft.copy(name = draft.name.trim().ifEmpty { "特別日子" })
                    Store.update { s ->
                        val list = if (s.specials.any { it.id == saved.id }) s.specials.map { if (it.id == saved.id) saved else it } else s.specials + saved
                        s.copy(specials = list)
                    }
                    Store.cleanupImages()
                    RotateWorker.kick(context)
                    onDone()
                        },
                        enabled = draft.light.isUsable(state) && draft.dark.isUsable(state),
                    ) { Text("儲存", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                },
            )
        },
        bottomBar = {
            if (existing != null) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp).imePadding(),
                ) { Text("刪除", fontSize = 15.sp) }
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard {
                OutlinedTextField(
                    value = draft.name, onValueChange = { draft = draft.copy(name = it) },
                    label = { Text("名稱") }, placeholder = { Text("例如：生日") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LabeledRow("重複") {
                    Segmented(
                        options = listOf("Y", "M", "O"),
                        selected = when { draft.monthly -> "M"; draft.year == null -> "Y"; else -> "O" },
                        label = { mapOf("Y" to "每年", "M" to "每月", "O" to "只有一次")[it]!! },
                        onSelect = { r ->
                            draft = when (r) {
                                "M" -> draft.copy(monthly = true, year = null, days = draft.days.coerceAtMost(28))
                                "Y" -> draft.copy(monthly = false, year = null, day = if (draft.day <= 0) 1 else draft.day)
                                else -> draft.copy(monthly = false, year = startYear, day = if (draft.day <= 0) 1 else draft.day)
                            }
                        },
                        modifier = Modifier.width(220.dp),
                    )
                }
                if (draft.monthly) {
                    LabeledRow("每月幾號") {
                        Picker((1..31).toList() + 0, draft.day, { monthDayLabel(it) }) { d -> draft = draft.copy(day = d) }
                    }
                    if (draft.day in 29..31) {
                        Text("沒有 ${draft.day} 號的月份會用那個月最後一日", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else LabeledRow("日期") {
                    OutlinedButton(onClick = { pickDate = true }, shape = RoundedCornerShape(10.dp)) {
                        Text((if (draft.year != null) "${draft.year}年" else "") + "${draft.month}月${draft.day}日", fontSize = 14.sp)
                    }
                }
                LabeledRow("連續幾天") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (start != null && draft.days > 1 && !draft.monthly) {
                            val end = Specials.endDate(draft, start)
                            Text("到 ${end.monthValue}/${end.dayOfMonth}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                        }
                        Stepper(draft.days, onChange = { draft = draft.copy(days = it.coerceIn(1, if (draft.monthly) 28 else 31)) })
                    }
                }
            }

            LookCard(
                title = "淺色模式", look = draft.light, state = state,
                options = listOf(SpecialSource.SET, SpecialSource.UPLOAD),
                onChange = { draft = draft.copy(light = it) },
                onUpload = { which -> pick("l$which") },
            )
            LookCard(
                title = "深色模式", look = draft.dark, state = state,
                options = SpecialSource.entries.toList(),
                onChange = { draft = draft.copy(dark = it) },
                onUpload = { which -> pick("d$which") },
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (pickDate) {
        val initial = start ?: today
        val dp = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    dp.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        draft = draft.copy(month = d.monthValue, day = d.dayOfMonth, year = if (draft.yearly) null else d.year)
                    }
                    pickDate = false
                }) { Text("確定") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("取消") } },
        ) { DatePicker(state = dp) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("刪除「${draft.name}」？") },
            text = { Text("那天會回到每週排程的壁紙。") },
            confirmButton = {
                TextButton(onClick = {
                    val id = draft.id
                    Store.update { s -> s.copy(specials = s.specials.filterNot { it.id == id }) }
                    Store.cleanupImages()
                    RotateWorker.kick(context)
                    onDone()
                }) { Text("刪除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun Stepper(value: Int, onChange: (Int) -> Unit) {
    Surface(shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), color = Color.Transparent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(value - 1) }, enabled = value > 1, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.Remove, "少一天") }
            Text("$value 天", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp))
            IconButton(onClick = { onChange(value + 1) }, enabled = value < 31, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.Add, "多一天") }
        }
    }
}

@Composable
private fun LookCard(
    title: String,
    look: SpecialLook,
    state: AppState,
    options: List<SpecialSource>,
    onChange: (SpecialLook) -> Unit,
    onUpload: (String) -> Unit,
) {
    SectionCard {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Segmented(
            options = options, selected = look.source, label = { it.label },
            onSelect = { onChange(look.copy(source = it)) }, modifier = Modifier.fillMaxWidth(),
        )
        when (look.source) {
            SpecialSource.SET -> SetChooser(state, look.setId) { onChange(look.copy(setId = it)) }
            SpecialSource.UPLOAD -> PhoneFrames(
                lock = look.lock, home = look.home,
                onChange = { l, h -> onChange(look.copy(lock = l, home = h)) },
                onUpload = onUpload,
            )
            SpecialSource.SAME_AS_LIGHT -> Unit
        }
    }
}

@Composable
private fun SetChooser(state: AppState, selected: String?, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val set = state.set(selected)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (set != null) {
            SetTile(set, on = true, modifier = Modifier.width(108.dp)) { open = true }
        }
        OutlinedButton(onClick = { open = true }, shape = RoundedCornerShape(10.dp)) {
            Text(if (set == null) "選擇套組" else "換一個", fontSize = 13.sp)
        }
    }
    if (open) {
        SetPickerSheet(
            state = state, selected = selected, allowNone = false,
            onPick = { id -> if (id != null) onSelect(id); open = false },
            onDismiss = { open = false },
        )
    }
}

fun monthDayLabel(d: Int) = if (d <= 0) "最後一日" else "$d 號"
