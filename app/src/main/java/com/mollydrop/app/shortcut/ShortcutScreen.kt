@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.mollydrop.app.shortcut

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import com.mollydrop.app.ui.Segmented
import java.util.UUID

private data class AppEntry(val label: String, val pkg: String, val activity: String, val icon: Drawable?)

private fun launchableApps(context: Context): List<AppEntry> {
    val pm = context.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(i, 0)
        .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.activityInfo.name, runCatching { it.loadIcon(pm) }.getOrNull()) }
        .filter { it.pkg != context.packageName }
        .sortedBy { it.label.lowercase() }
}

/** Apps that say they can open [url]; found by the phone, nothing hard-coded. */
private fun linkHandlers(context: Context, url: String): List<AppEntry> {
    val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return emptyList()
    if (uri.scheme.isNullOrBlank()) return emptyList()
    val pm = context.packageManager
    return pm.queryIntentActivities(Intent(Intent.ACTION_VIEW, uri), PackageManager.MATCH_ALL)
        .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.activityInfo.name, runCatching { it.loadIcon(pm) }.getOrNull()) }
        .distinctBy { it.pkg }
}

@Composable
fun ShortcutScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var icon by rememberSaveable { mutableStateOf(LineIcon.CHAT) }
    var svg by rememberSaveable { mutableStateOf<String?>(null) }
    var bg by rememberSaveable { mutableStateOf(IconBg.WHITE) }
    var name by rememberSaveable { mutableStateOf("") }
    var linkMode by rememberSaveable { mutableStateOf(true) }
    var url by rememberSaveable { mutableStateOf("") }
    var pickOpener by rememberSaveable { mutableStateOf(false) }
    var opener by rememberSaveable { mutableStateOf<String?>(null) } // package
    var appPkg by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }

    val apps = remember { launchableApps(context) }
    val handlers = remember(url) { linkHandlers(context, url) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (text != null && "<svg" in text) svg = text
            else Toast.makeText(context, "讀不到這個 SVG", Toast.LENGTH_SHORT).show()
        }
    }
    val preview = remember(icon, svg, bg) { ShortcutIcon.render(icon, svg, bg, 168, adaptive = false).asImageBitmap() }
    val chosenApp = apps.firstOrNull { it.pkg == appPkg }
    val shownName = name.ifBlank { if (linkMode) "捷徑" else chosenApp?.label ?: "捷徑" }

    fun pin() {
        val intent = if (linkMode) {
            val uri = runCatching { Uri.parse(url.trim()) }.getOrNull()
            if (uri == null || uri.scheme.isNullOrBlank()) { Toast.makeText(context, "先貼一個連結", Toast.LENGTH_SHORT).show(); return }
            // CLEAR_TASK: if the app is already open, start it fresh with the link instead of
            // just bringing its old screen forward (many apps ignore a link handed to a running task).
            Intent(Intent.ACTION_VIEW, uri).apply {
                if (pickOpener && opener != null) setPackage(opener)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
        } else {
            val a = chosenApp ?: run { Toast.makeText(context, "先揀一個 app", Toast.LENGTH_SHORT).show(); return }
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(a.pkg, a.activity)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            Toast.makeText(context, "這個桌面不支援加捷徑", Toast.LENGTH_LONG).show(); return
        }
        val bmp = ShortcutIcon.render(icon, svg, bg, 432, adaptive = bg != IconBg.NONE)
        val iconCompat = if (bg != IconBg.NONE) IconCompat.createWithAdaptiveBitmap(bmp) else IconCompat.createWithBitmap(bmp)
        val info = ShortcutInfoCompat.Builder(context, "mollydrop-" + UUID.randomUUID().toString().take(8))
            .setShortLabel(shownName)
            .setIcon(iconCompat)
            .setIntent(intent)
            .build()
        val ok = runCatching { ShortcutManagerCompat.requestPinShortcut(context, info, null) }.getOrDefault(false)
        Toast.makeText(context, if (ok) "確認一下就會放到桌面" else "放不到桌面", Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("桌面捷徑") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Preview on a wallpaper-ish gradient.
            Box(
                Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFF28CA6), Color(0xFF8A5FB0), Color(0xFF2D7BE0)))),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Image(preview, null, Modifier.size(56.dp))
                    Text(shownName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("圖示", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LineIcon.entries.forEach { li ->
                            val on = svg == null && li == icon
                            val bmp = remember(li) { ShortcutIcon.render(li, null, IconBg.WHITE, 96, adaptive = false).asImageBitmap() }
                            Box(
                                Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                                    .border(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                    .clickable { icon = li; svg = null },
                                contentAlignment = Alignment.Center,
                            ) { Image(bmp, li.label, Modifier.size(40.dp)) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { picker.launch(arrayOf("image/svg+xml", "text/xml", "application/xml", "*/*")) }) {
                            Text(if (svg == null) "＋ 上載 SVG 圖示" else "換另一個 SVG")
                        }
                        if (svg != null) Text("用緊上載的 SVG", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("底色", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        IconBg.entries.forEach { b ->
                            val on = b == bg
                            Box(
                                Modifier.padding(start = 8.dp).size(28.dp).clip(CircleShape)
                                    .background(if (b == IconBg.NONE) Color(0xFFEFE7EA) else Color(b.bg))
                                    .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable { bg = b },
                                contentAlignment = Alignment.Center,
                            ) { if (b == IconBg.NONE) Text("無", fontSize = 10.sp) }
                        }
                    }
                }
            }

            OutlinedTextField(name, { name = it }, label = { Text("名字") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("點了打開", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Segmented(listOf(true, false), linkMode, { if (it) "連結 / deeplink" else "揀 App" }, { linkMode = it }, Modifier.fillMaxWidth())
                    if (linkMode) {
                        OutlinedTextField(url, { url = it }, label = { Text("網址或 deeplink") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Text("用哪個 app 打開", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().clickable { pickOpener = false }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(!pickOpener, { pickOpener = false }); Text("自動（跟系統預設）")
                        }
                        Row(Modifier.fillMaxWidth().clickable { pickOpener = true }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(pickOpener, { pickOpener = true }); Text("指定 app")
                        }
                        if (pickOpener) {
                            if (handlers.isEmpty()) {
                                Text("先貼連結，就會列出可以開它的 app", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp))
                            }
                            handlers.forEach { h -> AppRow(h, opener == h.pkg) { opener = h.pkg } }
                        }
                    } else {
                        OutlinedTextField(search, { search = it }, label = { Text("搜尋 app") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        apps.filter { search.isBlank() || it.label.contains(search, ignoreCase = true) }.take(60).forEach { a ->
                            AppRow(a, appPkg == a.pkg) { appPkg = a.pkg }
                        }
                    }
                }
            }

            Button(onClick = { pin() }, modifier = Modifier.fillMaxWidth()) { Text("放到桌面") }
            Text(
                "系統會跳出「新增至主畫面」確認一下，加完就完成。之後想改，刪掉再做一個就好。",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AppRow(a: AppEntry, selected: Boolean, onPick: () -> Unit) {
    val bmp = remember(a.pkg, a.activity) { a.icon?.let { runCatching { it.toBitmap(72, 72).asImageBitmap() }.getOrNull() } }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onPick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (bmp != null) Image(bmp, null, Modifier.size(28.dp)) else Spacer(Modifier.size(28.dp))
        Text(a.label, modifier = Modifier.weight(1f))
        if (selected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    }
}
