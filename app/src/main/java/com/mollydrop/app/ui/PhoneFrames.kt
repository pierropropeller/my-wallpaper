package com.mollydrop.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mollydrop.app.data.Align
import com.mollydrop.app.data.FitMode
import com.mollydrop.app.data.ImageSpec
import com.mollydrop.app.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val LOCK = "lock"
const val HOME = "home"

/**
 * Opens the photo picker and copies the chosen image into app storage.
 * Call the returned function with a tag; [onPicked] gets the same tag back with the stored path.
 */
@Composable
fun rememberImagePicker(onPicked: (tag: String, path: String) -> Unit): (String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tag by rememberSaveable { mutableStateOf("") }
    val callback by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val t = tag
        scope.launch {
            val path = runCatching { withContext(Dispatchers.IO) { Store.importImage(uri) } }
                .onFailure { Toast.makeText(context, "讀不到這張圖：${it.message}", Toast.LENGTH_LONG).show() }
                .getOrNull() ?: return@launch
            callback(t, path)
        }
    }
    return { t ->
        tag = t
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}

/** Keeps alignment / fit of the old image when a new one is picked. */
fun ImageSpec?.withPath(path: String) = ImageSpec(path, this?.align ?: Align.CENTER, this?.fit ?: FitMode.FILL)

/**
 * Lock screen (left) ⇄ home screen (right) as two phone frames.
 * Tapping a frame selects it; the card below edits only the selected one.
 */
@Composable
fun PhoneFrames(
    lock: ImageSpec?,
    home: ImageSpec?,
    onChange: (lock: ImageSpec?, home: ImageSpec?) -> Unit,
    onUpload: (which: String) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(LOCK) }
    val primary = MaterialTheme.colorScheme.primary

    @Composable
    fun Frame(which: String, label: String, spec: ImageSpec?, modifier: Modifier) {
        val on = selected == which && spec != null
        Column(
            modifier.clip(RoundedCornerShape(16.dp)).clickable {
                // An empty frame goes straight to the photo picker.
                selected = which
                if (spec == null) onUpload(which)
            }.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                label, fontSize = 12.sp,
                color = if (on) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
            )
            Box(Modifier.fillMaxWidth().aspectRatio(9f / 19.5f)) {
                ImagePreview(
                    spec, Modifier.matchParentSize(),
                    placeholder = "上載圖片", borderColor = if (on) primary else null,
                    emptyIcon = Icons.Outlined.AddPhotoAlternate,
                )
                // 更換圖片 sits on every picture, selected or not.
                if (spec != null) Surface(
                    onClick = { selected = which; onUpload(which) },
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.6f),
                    contentColor = Color.White,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp),
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("更換圖片", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Each frame has 4dp padding, so the visible gap between pictures is 12dp.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Frame(LOCK, "鎖屏", lock, Modifier.weight(1f))
            Frame(HOME, "主畫面", home, Modifier.weight(1f))
        }
        // Nothing to swap until at least one picture is in.
        if (lock != null || home != null) OutlinedButton(
            onClick = { onChange(home, lock) },
            shape = RoundedCornerShape(50),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("對調", fontSize = 13.sp)
        }

        val spec = if (selected == LOCK) lock else home
        val set = { s: ImageSpec? -> if (selected == LOCK) onChange(s, home) else onChange(lock, s) }
        // The edit card only appears once the selected frame has a picture.
        if (spec != null) Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(2.dp, primary),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (selected == LOCK) "鎖屏" else "主畫面", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                run {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        AlignGrid(spec.align, { set(spec.copy(align = it)) }, cell = 34.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(spec.align.label, fontSize = 13.sp, color = primary, fontWeight = FontWeight.SemiBold)
                            Segmented(
                                options = FitMode.entries.toList(), selected = spec.fit, label = { it.label },
                                onSelect = { set(spec.copy(fit = it)) }, modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
