@file:OptIn(ExperimentalMaterial3Api::class)

package com.mollydrop.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.LockPick
import com.mollydrop.app.data.SaverItem
import com.mollydrop.app.data.SaverProfile
import com.mollydrop.app.data.Slot
import com.mollydrop.app.data.Store

/** What a profile can put on the lock screen: the things in its layout, minus the clock. */
fun SaverProfile.lockItems(): List<SaverItem> =
    Slot.entries.map { saver.layout.at(it) }.filter { it != SaverItem.CLOCK && it != SaverItem.NONE }.distinct()

/** One line describing [item] of [p], so the list says which quote / style it is. */
fun lockItemHint(p: SaverProfile, item: SaverItem): String = when (item) {
    SaverItem.QUOTE -> p.quote.quotes.firstOrNull()?.let { "「$it」" + if (p.quote.quotes.size > 1) " 等 ${p.quote.quotes.size} 句" else "" } ?: "還沒有摘錄"
    SaverItem.COUNTDOWN -> "${p.countdown.title} · ${p.countdown.bar.label}"
    SaverItem.DATE -> "日期"
    SaverItem.STRESS -> p.saver.stress.kaos.firstOrNull().orEmpty() + " 點一下換表情"
    SaverItem.MUSIC -> "${p.saver.music.font.label} · 圓角 ${p.saver.music.artRadius}%"
    else -> ""
}

@Composable
fun LockWidgetsScreen(state: AppState, onDone: () -> Unit) {
    val picks = state.lockPicks
    val full = picks.size >= LockPick.MAX
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("鎖屏小工具") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    Text(
                        "${picks.size}/${LockPick.MAX}",
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = if (full) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 16.dp).clip(RoundedCornerShape(50))
                            .background(if (full) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "勾最多 ${LockPick.MAX} 樣。勾了的會出現在鎖屏加小工具時的清單（鎖屏往右滑那頁 → 長按 → 加小工具 → MollyDrop），位置和大小在那邊拖。內容跟屏保同步。",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
            state.syncedProfiles().forEachIndexed { i, p ->
                val items = p.lockItems()
                OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text(
                        "${i + 1}  ${p.name}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                    )
                    if (items.isEmpty()) {
                        Text("這個屏保版面裡沒有可以放的東西", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                    }
                    items.forEach { item ->
                        val on = picks.any { it.profileId == p.id && it.item == item }
                        val enabled = on || !full
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable(enabled = enabled) { Store.update { it.toggleLock(p.id, item) } }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = on, enabled = enabled, onCheckedChange = { Store.update { it.toggleLock(p.id, item) } })
                            Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.label, fontSize = 15.sp, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline)
                                val hint = lockItemHint(p, item)
                                if (hint.isNotBlank()) Text(hint, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
            }
            Text(
                "鎖屏小工具不能做動畫：顏文字點了只換表情，沒有飄心心。倒數和日子大約每 15 分鐘更新一次。",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
