package com.mollydrop.app.ui

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.mollydrop.app.data.Store
import com.mollydrop.app.ui.theme.MollyTheme
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

class ThemeToggle(val dark: Boolean, val toggle: (Offset) -> Unit)

val LocalThemeToggle = staticCompositionLocalOf { ThemeToggle(false) {} }

/**
 * App theme with a Telegram-style switch: the screen is snapshotted, the theme flips underneath,
 * and the old snapshot is cut away by a growing circle that starts at the button.
 */
@Composable
fun ThemeRevealHost(appDark: Boolean?, content: @Composable () -> Unit) {
    val dark = appDark ?: isSystemInDarkTheme()
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val reveal = remember { Animatable(0f) }

    val toggle: (Offset) -> Unit = { center ->
        if (snapshot == null) {
            scope.launch {
                snapshot = runCatching { layer.toImageBitmap() }.getOrNull()
                origin = center
                reveal.snapTo(0f)
                Store.update { it.copy(appDark = !dark) }
                if (snapshot != null) reveal.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
                snapshot = null
            }
        }
    }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            },
        ) {
            MollyTheme(dark) {
                CompositionLocalProvider(LocalThemeToggle provides ThemeToggle(dark, toggle)) { content() }
            }
        }
        snapshot?.let { img ->
            Canvas(Modifier.fillMaxSize()) {
                val maxR = hypot(max(origin.x, size.width - origin.x), max(origin.y, size.height - origin.y))
                val hole = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    addOval(Rect(origin, maxR * reveal.value))
                }
                clipPath(hole) { drawImage(img) }
            }
        }
    }
}

/** The round button in the top-right corner. */
@Composable
fun ThemeButton() {
    val t = LocalThemeToggle.current
    var center by remember { mutableStateOf(Offset.Zero) }
    IconButton(
        onClick = { t.toggle(center) },
        modifier = Modifier
            .size(44.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .onGloballyPositioned { center = it.boundsInRoot().center },
    ) {
        Icon(if (t.dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, contentDescription = "切換深淺色")
    }
}
