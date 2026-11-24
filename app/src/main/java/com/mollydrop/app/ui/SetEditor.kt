@file:OptIn(ExperimentalMaterial3Api::class)

package com.mollydrop.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.core.RotateWorker
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.FitMode
import com.mollydrop.app.data.ImageSpec
import com.mollydrop.app.data.Schedule
import com.mollydrop.app.data.Store
import com.mollydrop.app.data.WallSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SetEditor(state: AppState, setId: String?, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val existing = state.set(setId)
    var draft by remember { mutableStateOf(existing ?: WallSet(id = Store.newId(), name = "套組 ${state.sets.size + 1}")) }
    var picking by remember { mutableStateOf("home") }
    var confirmDelete by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val target = picking
        scope.launch {
            val path = runCatching { withContext(Dispatchers.IO) { Store.importImage(uri) } }
                .onFailure { Toast.makeText(context, "讀不到這張圖：${it.message}", Toast.LENGTH_LONG).show() }
                .getOrNull() ?: return@launch
            draft = if (target == "home") {
                draft.copy(home = ImageSpec(path, draft.home?.align ?: com.mollydrop.app.data.Align.CENTER, draft.home?.fit ?: FitMode.FILL))
            } else {
                draft.copy(lock = ImageSpec(path, draft.lock?.align ?: com.mollydrop.app.data.Align.CENTER, draft.lock?.fit ?: FitMode.FILL))
            }
        }
    }
    fun pick(which: String) {
        picking = which
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "新增套組" else "編輯套組") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    if (existing != null) TextButton(onClick = { confirmDelete = true }) { Text("刪除", color = MaterialTheme.colorScheme.error) }
                },
            )
        },
        bottomBar = {
            Button(
                onClick = {
                    val saved = draft.copy(name = draft.name.trim().ifEmpty { "未命名" })
                    Store.update { s ->
                        val list = if (s.sets.any { it.id == saved.id }) s.sets.map { if (it.id == saved.id) saved else it } else s.sets + saved
                        s.copy(sets = list)
                    }
                    Store.cleanupImages()
                    RotateWorker.kick(context)
                    onDone()
                },
                enabled = draft.home != null || draft.lock != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp).imePadding(),
            ) { Text("儲存套組", fontSize = 15.sp) }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = draft.name, onValueChange = { draft = draft.copy(name = it) },
                label = { Text("套組名稱") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            )

            // Same order as the system "Wallpaper & style" screen: lock screen left, home screen right.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ImageColumn(
                    title = "鎖定畫面", spec = draft.lockImage(), modifier = Modifier.weight(1f),
                    locked = draft.lockSameAsHome,
                    onPick = { pick("lock") },
                    onAlign = { a -> draft = draft.copy(lock = draft.lock?.copy(align = a)) },
                )
                IconButton(
                    onClick = { draft = draft.copy(home = draft.lock, lock = draft.home) },
                    enabled = !draft.lockSameAsHome && (draft.home != null || draft.lock != null),
                ) { Icon(Icons.Filled.SwapHoriz, contentDescription = "鎖屏和主畫面對調") }
                ImageColumn(
                    title = "主畫面", spec = draft.home, modifier = Modifier.weight(1f),
                    onPick = { pick("home") },
                    onAlign = { a -> draft = draft.copy(home = draft.home?.copy(align = a)) },
                )
            }

            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = draft.lockSameAsHome, onCheckedChange = { draft = draft.copy(lockSameAsHome = it) })
                    Text("鎖屏跟主畫面用同一張", fontSize = 14.sp)
                }
                val fit = draft.home?.fit ?: FitMode.FILL
                LabeledRow("顯示方式") {
                    Segmented(
                        options = FitMode.entries.toList(), selected = fit, label = { it.label },
                        onSelect = { f -> draft = draft.copy(home = draft.home?.copy(fit = f), lock = draft.lock?.copy(fit = f)) },
                        modifier = Modifier.width(200.dp),
                    )
                }
                Text(
                    "原圖不會被裁切或改檔，對齊只決定螢幕上露出哪一塊。「完整顯示」會整張放進去不裁切，空白處用同一張圖的模糊版補滿。",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("刪除「${draft.name}」？") },
            text = { Text("排程裡用到它的日子會變成「未指定」。") },
            confirmButton = {
                TextButton(onClick = {
                    val id = draft.id
                    Store.update { s ->
                        val clean = { l: List<String?> -> l.map { if (it == id) null else it } }
                        s.copy(sets = s.sets.filterNot { it.id == id }, schedule = Schedule(clean(s.schedule.light), clean(s.schedule.dark)))
                    }
                    Store.cleanupImages()
                    onDone()
                }) { Text("刪除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun ImageColumn(
    title: String,
    spec: ImageSpec?,
    modifier: Modifier,
    locked: Boolean = false,
    onPick: () -> Unit,
    onAlign: (com.mollydrop.app.data.Align) -> Unit,
) {
    SectionCardInline(modifier) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
        ImagePreview(spec, Modifier.width(110.dp).aspectRatio(9f / 19.5f))
        if (locked) {
            Text("跟主畫面同一張", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            if (spec != null) {
                AlignGrid(spec.align, onAlign, cell = 34.dp)
                Text(spec.align.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(onClick = onPick, shape = RoundedCornerShape(10.dp)) { Text(if (spec == null) "選圖片" else "更換圖片", fontSize = 13.sp) }
        }
    }
}

@Composable
private fun SectionCardInline(modifier: Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.material3.OutlinedCard(modifier, shape = RoundedCornerShape(18.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}
