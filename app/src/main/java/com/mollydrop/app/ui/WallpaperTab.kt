package com.mollydrop.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.core.RotateWorker
import com.mollydrop.app.core.Today
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.Store

@Composable
fun WallpaperTab(state: AppState, onEditSet: (String?) -> Unit) {
    val context = LocalContext.current
    val systemDark = Today.useDark(state)
    var dark by rememberSaveable { mutableStateOf(systemDark) }
    var pickDay by rememberSaveable { mutableStateOf(-1) }
    var dragFrom by remember { mutableStateOf(-1) }
    var dragDy by remember { mutableStateOf(0f) }
    var rowH by remember { mutableStateOf(1) }
    val haptic = LocalHapticFeedback.current
    val todayIdx = Today.dayIndex(state)
    val todaySet = Today.currentSet(state)

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            ScreenTitle(
                "壁紙",
                "今天是${Today.dayNames[todayIdx]} · 系統目前是${if (systemDark) "深色" else "淺色"}" +
                    (todaySet?.let { "，套用「${it.name}」" } ?: "，今天沒有指定套組"),
            )
        }
        item {
            Segmented(
                options = listOf(false, true), selected = dark,
                label = { if (it) "深色模式" else "淺色模式" }, onSelect = { dark = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.Bottom) {
                Text("本週排程", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("點一下換套組 · 長按拖動對調", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                val week = state.schedule.forMode(dark)
                fun targetOf(from: Int) = (from + (dragDy / rowH.coerceAtLeast(1)).roundToInt()).coerceIn(0, 6)
                val target = if (dragFrom >= 0) targetOf(dragFrom) else -1
                Today.dayNames.forEachIndexed { i, name ->
                    val set = state.set(week[i])
                    val isToday = i == todayIdx && dark == systemDark
                    val dragging = i == dragFrom
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .zIndex(if (dragging) 1f else 0f)
                            .background(
                                when {
                                    i == target && !dragging -> MaterialTheme.colorScheme.primaryContainer
                                    isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                },
                            )
                            .onSizeChanged { rowH = it.height }
                            .clickable { pickDay = i }
                            .pointerInput(i, dark) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        dragFrom = i
                                        dragDy = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragDy += amount.y
                                    },
                                    onDragEnd = {
                                        val from = dragFrom
                                        val to = targetOf(from)
                                        if (from >= 0 && to != from) {
                                            Store.update { st ->
                                                val w = st.schedule.forMode(dark)
                                                st.copy(schedule = st.schedule.with(dark, from, w[to]).with(dark, to, w[from]))
                                            }
                                            RotateWorker.kick(context)
                                        }
                                        dragFrom = -1
                                        dragDy = 0f
                                    },
                                    onDragCancel = { dragFrom = -1; dragDy = 0f },
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // The weekday label stays put; only the set part moves while dragging.
                        Text(name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(40.dp))
                        Row(
                            Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    if (dragging) {
                                        translationY = dragDy
                                        shadowElevation = 16f
                                        shape = RoundedCornerShape(10.dp)
                                        clip = true
                                    }
                                }
                                .background(if (dragging) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Thumb(set?.lockImage() ?: set?.home, 20.dp, 36.dp)
                                Thumb(set?.home, 20.dp, 36.dp)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(set?.name ?: "未指定", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    when {
                                        dragging -> "放到想要的那天"
                                        isToday -> "今天"
                                        set == null -> "維持前一天的壁紙"
                                        else -> "鎖屏 + 主畫面"
                                    },
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Filled.DragHandle, "長按拖動", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (i < 6) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("我的套組（${state.sets.size}）", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { onEditSet(null) }) {
                    Icon(Icons.Filled.Add, null)
                    Text("新增套組")
                }
            }
        }
        item {
            if (state.sets.isEmpty()) {
                Text(
                    "還沒有套組。先新增一個（鎖屏 + 主畫面），再回來排到週一~週日。",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            } else {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.sets, key = { it.id }) { s ->
                        Column(Modifier.width(76.dp).clickable { onEditSet(s.id) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Thumb(s.lockImage() ?: s.home, 36.dp, 64.dp)
                                Thumb(s.home, 36.dp, 64.dp)
                            }
                            Text(s.name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (pickDay >= 0) {
        val current = state.schedule.forMode(dark)[pickDay]
        AlertDialog(
            onDismissRequest = { pickDay = -1 },
            title = { Text("${Today.dayNames[pickDay]}（${if (dark) "深色" else "淺色"}）用哪個套組？") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val choose = { id: String? ->
                        val day = pickDay
                        Store.update { it.copy(schedule = it.schedule.with(dark, day, id)) }
                        RotateWorker.kick(context)
                        pickDay = -1
                    }
                    Row(Modifier.fillMaxWidth().clickable { choose(null) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = current == null, onClick = { choose(null) })
                        Text("不指定（維持前一天的壁紙）")
                    }
                    state.sets.forEach { s ->
                        Row(Modifier.fillMaxWidth().clickable { choose(s.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = current == s.id, onClick = { choose(s.id) })
                            Thumb(s.lockImage() ?: s.home, 20.dp, 36.dp)
                            Spacer(Modifier.width(4.dp))
                            Thumb(s.home, 20.dp, 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(s.name)
                        }
                    }
                    if (state.sets.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("還沒有套組，先到下面新增一個～", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickDay = -1 }) { Text("關閉") } },
        )
    }
}
