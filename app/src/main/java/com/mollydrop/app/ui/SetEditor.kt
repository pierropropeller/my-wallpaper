@file:OptIn(ExperimentalMaterial3Api::class)

package com.mollydrop.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.core.RotateWorker
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.Schedule
import com.mollydrop.app.data.SpecialLook
import com.mollydrop.app.data.Store
import com.mollydrop.app.data.WallSet

@Composable
fun SetEditor(state: AppState, setId: String?, onDone: () -> Unit) {
    val context = LocalContext.current
    val existing = state.set(setId)
    var draft by remember {
        // Old "same as home" sets become a normal pair so both frames can be edited.
        val base = existing ?: WallSet(id = Store.newId(), name = "套組 ${state.sets.size + 1}")
        mutableStateOf(if (base.lockSameAsHome) base.copy(lock = base.home, lockSameAsHome = false) else base)
    }
    var confirmDelete by remember { mutableStateOf(false) }
    val pick = rememberImagePicker { which, path ->
        draft = if (which == HOME) draft.copy(home = draft.home.withPath(path)) else draft.copy(lock = draft.lock.withPath(path))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "新增套組" else "編輯套組") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    TextButton(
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
                ) { Text("刪除套組", fontSize = 15.sp) }
            }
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

            Column(Modifier.padding(horizontal = 20.dp)) {
                PhoneFrames(
                    lock = draft.lock, home = draft.home,
                    onChange = { l, h -> draft = draft.copy(lock = l, home = h) },
                    onUpload = pick,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("刪除「${draft.name}」？") },
            text = { Text("排程和特別日子裡用到它的地方會變成「未指定」。") },
            confirmButton = {
                TextButton(onClick = {
                    val id = draft.id
                    Store.update { s ->
                        val clean = { l: List<String?> -> l.map { if (it == id) null else it } }
                        val cleanLook = { l: SpecialLook -> if (l.setId == id) l.copy(setId = null) else l }
                        s.copy(
                            sets = s.sets.filterNot { it.id == id },
                            schedule = Schedule(clean(s.schedule.light), clean(s.schedule.dark)),
                            specials = s.specials.map { it.copy(light = cleanLook(it.light), dark = cleanLook(it.dark)) },
                        )
                    }
                    Store.cleanupImages()
                    onDone()
                }) { Text("刪除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}
