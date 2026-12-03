package com.mollydrop.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.data.Store
import com.mollydrop.app.ui.MainActivity
import com.mollydrop.app.ui.ThemeRevealHost
import com.mollydrop.app.ui.lockItemHint

/** Opens when a MollyDrop widget is added: "這格放什麼？" — only the things ticked in the app. */
class LockWidgetConfigure : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        val id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out still keeps the widget; it then shows the next unused tick.
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        val state = Store.state.value
        val picks = state.lockPicks.mapNotNull { p -> state.profile(p.profileId)?.let { prof -> Triple(p, prof, state.profiles.indexOfFirst { it.id == prof.id }) } }
        val current = LockWidget.pickFor(this, state, id)?.key

        setContent {
            ThemeRevealHost(state.appDark) {
                var chosen by remember { mutableStateOf(current ?: picks.firstOrNull()?.first?.key) }
                Column(
                    Modifier.systemBarsPadding().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "M", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                        Column {
                            Text("這格放什麼？", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("只列出你在 app 勾了的（最多 3 樣）", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (picks.isEmpty()) {
                        Text("還沒有勾任何東西。去 MollyDrop → 設定 → 鎖屏小工具勾一樣，這格就會自動顯示它。", fontSize = 14.sp)
                        Button(onClick = {
                            startActivity(Intent(this@LockWidgetConfigure, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            finish()
                        }, modifier = Modifier.fillMaxWidth()) { Text("打開 MollyDrop") }
                    } else {
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            picks.forEachIndexed { i, (pick, prof, idx) ->
                                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    Modifier.fillMaxWidth().clickable { chosen = pick.key }.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected = chosen == pick.key, onClick = { chosen = pick.key })
                                    Column(Modifier.weight(1f)) {
                                        Text("${idx + 1} ${prof.name} · ${pick.item.label}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                        val hint = lockItemHint(prof, pick.item)
                                        if (hint.isNotBlank()) Text(hint, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                }
                            }
                        }
                        Button(onClick = {
                            picks.firstOrNull { it.first.key == chosen }?.let { LockWidget.setPick(this@LockWidgetConfigure, id, it.first) }
                            LockWidget.render(this@LockWidgetConfigure, AppWidgetManager.getInstance(this@LockWidgetConfigure), id)
                            finish()
                        }, modifier = Modifier.fillMaxWidth()) { Text("放上去") }
                    }
                }
            }
        }
    }
}
