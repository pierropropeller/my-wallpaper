package com.mollydrop.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.core.Specials
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.SpecialDay
import java.time.LocalDate

private fun SpecialDay.subtitle() = (if (monthly) "每月" else if (yearly) "每年" else "只有一次") + " · $days 天"

/** The 特別日子 page inside the wallpaper tab. Thumbnails follow the light/dark theme button. */
@Composable
fun SpecialList(state: AppState, dark: Boolean, today: LocalDate, onEdit: (String?) -> Unit) {
    if (state.specials.isEmpty()) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 72.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(96.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Celebration, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary) }
            Text("還沒有特別日子", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                "生日、聖誕、演唱會⋯⋯\n那天會換上專屬的鎖屏和主畫面",
                fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = { onEdit(null) }, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Filled.Add, null)
                Spacer(Modifier.width(4.dp))
                Text("新增特別日子")
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The one coming up next (or running today).
        val next = state.specials
            .mapNotNull { sp -> Specials.daysUntil(sp, today)?.let { sp to it } }
            .minByOrNull { it.second }
        if (next != null) {
            val (sp, days) = next
            val set = Specials.asSet(state, sp, dark)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .clickable { onEdit(sp.id) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Thumb(set?.lockImage() ?: set?.home, 20.dp, 36.dp)
                    Thumb(set?.home, 20.dp, 36.dp)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (days <= 0L) "就是今天" else "下一個 · 還有 $days 天",
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary,
                    )
                    Text(if (sp.monthly) "${sp.name} 每月${monthDayLabel(sp.day)}" else "${sp.name} ${sp.month}/${sp.day}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("全部特別日子", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = { onEdit(null) }) {
                Icon(Icons.Filled.Add, null)
                Text("新增")
            }
        }

        OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            state.specials.forEachIndexed { i, sp ->
                val set = Specials.asSet(state, sp, dark)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onEdit(sp.id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (sp.monthly) Column(
                        Modifier.width(52.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)).padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("每月", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            if (sp.day <= 0) "最後" else "${sp.day}",
                            fontSize = if (sp.day <= 0) 16.sp else 22.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (sp.yearly) "${sp.month}月" else "${sp.year}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (sp.yearly) "${sp.day}" else "${sp.month}/${sp.day}",
                            fontSize = if (sp.yearly) 22.sp else 18.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(sp.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(sp.subtitle(), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Thumb(set?.lockImage() ?: set?.home, 18.dp, 32.dp)
                        Thumb(set?.home, 18.dp, 32.dp)
                    }
                }
                if (i < state.specials.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
