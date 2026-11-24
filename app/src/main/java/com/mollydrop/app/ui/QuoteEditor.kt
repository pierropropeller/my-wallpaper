@file:OptIn(ExperimentalMaterial3Api::class)

package com.mollydrop.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.Store

/** One quote per line: easy to paste a whole list, easy to edit. */
@Composable
fun QuoteEditor(state: AppState, onDone: () -> Unit) {
    var text by remember { mutableStateOf(state.quote.quotes.joinToString("\n")) }
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val incoming = runCatching { Store.readText(uri) }.getOrDefault("")
            text = (text.trimEnd() + "\n" + incoming).trim()
        }
    }

    fun save() {
        Store.update { s ->
            val pinned = s.quote.quotes.getOrNull(s.quote.pinnedIndex)
            val newIdx = pinned?.let { lines.indexOf(it) }?.takeIf { it >= 0 } ?: 0
            s.copy(quote = s.quote.copy(quotes = lines, pinnedIndex = newIdx))
        }
        onDone()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("摘錄清單") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回不儲存") } },
                actions = { TextButton(onClick = ::save) { Text("儲存") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("一行一句，空白行會被忽略。目前 ${lines.size} 句。", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { importer.launch(arrayOf("text/*")) }) { Text("從 .txt 匯入（加在後面）") }
                OutlinedButton(onClick = { text = lines.distinct().joinToString("\n") }) { Text("刪除重複") }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().weight(1f),
                placeholder = { Text("慢慢來，比較快。\n今天也辛苦了。") },
            )
        }
    }
}
