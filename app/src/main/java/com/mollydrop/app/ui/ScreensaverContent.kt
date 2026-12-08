package com.mollydrop.app.ui

import com.mollydrop.app.core.BarTint
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.runtime.produceState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.mollydrop.app.core.NowPlaying
import com.mollydrop.app.core.Track
import com.mollydrop.app.data.MusicCfg
import com.mollydrop.app.data.MusicLook
import kotlin.random.Random
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mollydrop.app.core.DateText
import com.mollydrop.app.core.Fonts
import com.mollydrop.app.core.Today
import com.mollydrop.app.core.WorkDays
import com.mollydrop.app.core.WorkStats
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.CountdownCfg
import com.mollydrop.app.data.FitMode
import com.mollydrop.app.data.QuoteMode
import com.mollydrop.app.data.SaverItem
import com.mollydrop.app.data.Slot
import com.mollydrop.app.data.StressCfg
import com.mollydrop.app.data.StressLook
import com.mollydrop.app.data.TextSize
import com.mollydrop.app.data.WorkText
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDateTime
import kotlin.math.max
import kotlin.math.roundToInt

/** Hooks for the 屏保 tab: tap a slot to edit it, drag 上方 / 下方 up and down. */
class SaverEditor(
    val selected: Slot?,
    val onSelect: (Slot) -> Unit,
    /** New 0..1 position for 上方 / 下方, sent when the drag ends. */
    val onMove: (Slot, Float) -> Unit,
)

private val pink = Color(0xFFF2B8CB)

/** Countdown bar colour for this screensaver (from the wallpaper, or the chosen colour). */
private val LocalBarTint = compositionLocalOf { Color.White }

/**
 * The charging screensaver: five slots (頂部 / 上方 / 正中 / 下方 / 底部) stacked down the screen.
 * Used by the real DreamService, the full-screen preview and the small editor in the 屏保 tab
 * (scale < 1 shrinks everything to fit).
 */
@Composable
fun ScreensaverContent(
    state: AppState,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    onBackgroundTap: (() -> Unit)? = null,
    editor: SaverEditor? = null,
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L - (System.currentTimeMillis() % 1000L))
        }
    }
    val bgTap by rememberUpdatedState(onBackgroundTap)

    BoxWithConstraints(
        modifier
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { bgTap?.invoke() } },
    ) {
        val landscape = maxWidth > maxHeight
        val frameH = maxHeight
        val bg = Today.screensaverBackground(state)
        if (bg != null) {
            AsyncImage(
                model = File(bg.path),
                contentDescription = null,
                contentScale = if (bg.fit == FitMode.FILL) ContentScale.Crop else ContentScale.Fit,
                alignment = bg.align.toAlignment(),
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = state.saver.dim)))
        }

        // Tiny drift every minute so OLED pixels don't burn in (not while editing).
        val burn = state.toggles.burnInShift && editor == null
        // Glide slowly to the new spot instead of jumping, so it isn't noticeable.
        val shift: Dp by animateDpAsState(if (burn) (((now.minute * 7) % 17) - 8).dp * scale else 0.dp, tween(20_000, easing = LinearEasing), label = "bx")
        val shiftY: Dp by animateDpAsState(if (burn) (((now.minute * 11) % 13) - 6).dp * scale else 0.dp, tween(20_000, easing = LinearEasing), label = "by")

        val bgPath = bg?.path
        val tint by produceState(Color.White, bgPath, state.countdown.barColor, state.countdown.customColor) {
            value = Color(withContext(Dispatchers.IO) { BarTint.resolve(state.countdown, bgPath) })
        }

        val countdown = remember(state.countdown, state.hkHolidays, now.toLocalDate(), now.hour) {
            runCatching { WorkDays.compute(state.countdown, state, now) }.getOrNull()
        }

        val layout = state.saver.layout
        // Live drag position, committed to settings when the finger lifts.
        val live = remember { mutableStateMapOf<Slot, Float>() }
        val ranges = remember { FloatArray(2) }
        val density = LocalDensity.current
        val padTop = with(density) { (if (editor != null) 6.dp else (if (landscape) 20 else 56).dp * scale).toPx() }
        val padBottom = with(density) { (if (editor != null) 6.dp else (if (landscape) 24 else 64).dp * scale).toPx() }
        val gap = with(density) { (if (editor != null) 6.dp else 16.dp * scale).toPx() }
        val upperPos = live[Slot.UPPER] ?: layout.upperPos
        val lowerPos = live[Slot.LOWER] ?: layout.lowerPos

        Layout(
            modifier = Modifier.fillMaxSize().offset(shift, shiftY),
            content = {
                Slot.entries.forEach { slot ->
                    val item = layout.at(slot)
                    val content: @Composable () -> Unit = {
                        CompositionLocalProvider(LocalBarTint provides tint) {
                            SlotItem(item, slot, state, now, countdown, scale, landscape)
                        }
                    }
                    if (editor == null) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { content() }
                    } else {
                        EditorSlot(
                            slot = slot, item = item, editor = editor, frameH = frameH,
                            range = { ranges[if (slot == Slot.UPPER) 0 else 1] },
                            pos = { live[slot] ?: if (slot == Slot.UPPER) layout.upperPos else layout.lowerPos },
                            onDrag = { live[slot] = it },
                            onDragEnd = { live.remove(slot)?.let { p -> editor.onMove(slot, p) } },
                            content = content,
                        )
                    }
                }
            },
        ) { measurables, c ->
            val loose = c.copy(minWidth = 0, minHeight = 0)
            val p = measurables.map { it.measure(loose) }
            val w = c.maxWidth
            val h = c.maxHeight
            val (top, up, cen, low, bot) = p
            val yTop = padTop
            val yBot = h - padBottom - bot.height
            val yCen = (h - cen.height) / 2f
            fun between(min: Float, maxY: Float, f: Float, idx: Int): Float {
                ranges[idx] = max(0f, maxY - min)
                return if (maxY > min) min + (maxY - min) * f else (min + maxY) / 2f
            }
            val yUp = between(yTop + top.height + gap, yCen - gap - up.height, upperPos, 0)
            val yLow = between(yCen + cen.height + gap, yBot - gap - low.height, lowerPos, 1)
            layout(w, h) {
                listOf(top to yTop, up to yUp, cen to yCen, low to yLow, bot to yBot).forEach { (pl, y) ->
                    pl.place((w - pl.width) / 2, y.roundToInt())
                }
            }
        }
    }
}

/** One slot in the editor: dashed box, tap to select, 上方 / 下方 drag up and down. */
@Composable
private fun EditorSlot(
    slot: Slot,
    item: SaverItem,
    editor: SaverEditor,
    frameH: Dp,
    range: () -> Float,
    pos: () -> Float,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    content: @Composable () -> Unit,
) {
    val on = editor.selected == slot
    val draggable = slot == Slot.UPPER || slot == Slot.LOWER
    val minH = when (slot) {
        Slot.TOP, Slot.BOTTOM -> frameH * 0.08f
        Slot.UPPER, Slot.LOWER -> frameH * 0.16f
        Slot.CENTER -> frameH * 0.27f
    }
    val select by rememberUpdatedState(editor.onSelect)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .heightIn(min = minH)
            .clip(RoundedCornerShape(10.dp))
            .background(if (on) pink.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f))
            .drawBehind {
                val sw = (if (on) 2.dp else 1.dp).toPx()
                drawRoundRect(
                    color = if (on) pink else Color.White.copy(alpha = 0.4f),
                    topLeft = Offset(sw / 2, sw / 2),
                    size = Size(size.width - sw, size.height - sw),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                    style = Stroke(sw, pathEffect = if (on) null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            }
            // Select on touch without stealing the tap from the stress button / countdown inside.
            .pointerInput(slot) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    select(slot)
                }
            }
            .pointerInput(slot) { detectTapGestures { } }
            .then(
                if (draggable) Modifier.pointerInput(slot) {
                    detectVerticalDragGestures(
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragEnd,
                    ) { change, dy ->
                        change.consume()
                        val r = range()
                        if (r > 0f) onDrag((pos() + dy / r).coerceIn(0f, 1f))
                    }
                } else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (item == SaverItem.NONE) {
            Text(slot.label, fontSize = 9.sp, color = Color.White.copy(alpha = 0.45f))
        } else {
            Box(Modifier.padding(horizontal = 14.dp, vertical = 2.dp), contentAlignment = Alignment.Center) { content() }
        }
        if (draggable) {
            Icon(
                Icons.Filled.DragIndicator, contentDescription = "上下拖動",
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp).size(12.dp),
            )
        }
    }
}

@Composable
private fun SlotItem(
    item: SaverItem,
    slot: Slot,
    state: AppState,
    now: LocalDateTime,
    countdown: WorkStats?,
    scale: Float,
    landscape: Boolean,
) {
    val small = slot.textOnly
    when (item) {
        SaverItem.CLOCK -> Clock(state, now, scale, small)
        SaverItem.DATE -> {
            val text = DateText.date(now, state.clock)
            if (text.isNotEmpty()) {
                val size = if (small) 17 * state.saver.date.size.k else state.saver.date.size.sp.toFloat()
                Text(text, style = shadowed((size * scale).sp, Fonts.family(state.saver.date.font)), color = Color.White.copy(alpha = 0.92f))
            }
        }
        SaverItem.QUOTE -> {
            val quote = currentQuote(state, now)
            if (quote != null) {
                Text(
                    "「$quote」",
                    style = shadowed((17 * state.quote.size.k * scale).sp, Fonts.family(state.quote.font)),
                    textAlign = TextAlign.Center,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = if (small) 1 else Int.MAX_VALUE,
                    modifier = Modifier.padding(horizontal = (if (landscape) 120 else 36).dp * scale),
                )
            }
        }
        SaverItem.COUNTDOWN -> Countdown(countdown, state, now, scale, small)
        SaverItem.STRESS -> StressButton(state.saver.stress, small, slot == Slot.CENTER, scale)
        SaverItem.MUSIC -> {
            val track = rememberTrack()
            if (track != null) {
                MusicView(track, state.saver.music, small, slot == Slot.CENTER, scale)
            } else {
                // Nothing playing: show the chosen fallback, unless it's already shown in another slot.
                val fb = state.saver.music.fallback
                val usedElsewhere = Slot.entries.any { it != slot && state.saver.layout.at(it) == fb }
                if (fb != SaverItem.MUSIC && fb != SaverItem.NONE && !usedElsewhere) {
                    SlotItem(fb, slot, state, now, countdown, scale, landscape)
                }
            }
        }
        SaverItem.NONE -> Unit
    }
}

private fun shadowed(size: TextUnit, family: FontFamily, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontSize = size,
    fontFamily = family,
    fontWeight = weight,
    color = Color.White,
    shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 8f),
)

@Composable
private fun Clock(state: AppState, now: LocalDateTime, scale: Float, small: Boolean) {
    val cfg = state.clock
    val (main, sec) = DateText.time(now, cfg)
    val base = if (small) 22f * cfg.size.textSp / 96f else cfg.size.textSp.toFloat()
    val size = (base * scale).sp
    Row(verticalAlignment = Alignment.Bottom) {
        if (!cfg.use24h) {
            Text(DateText.ampm(now), style = shadowed(size * 0.22f, Fonts.family(cfg.font)), modifier = Modifier.padding(end = 6.dp * scale, bottom = (base * 0.08f * scale).dp))
        }
        FixedDigits(main, shadowed(size, Fonts.family(cfg.font)))
        if (sec != null) {
            FixedDigits(
                sec,
                shadowed(size * 0.42f, Fonts.family(cfg.font)).copy(color = Color.White.copy(alpha = 0.7f)),
                Modifier.padding(start = 4.dp * scale, bottom = (base * 0.1f * scale).dp),
            )
        }
    }
}

/**
 * Draws a time string with every digit in a box as wide as the widest digit,
 * so the clock never changes width (and never wobbles) when the minute ticks.
 */
@Composable
private fun FixedDigits(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val st = style.copy(fontFeatureSettings = "tnum")
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val cell = remember(st, density) {
        with(density) { (0..9).maxOf { measurer.measure(it.toString(), st, maxLines = 1).size.width }.toDp() }
    }
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        text.forEach { ch ->
            if (ch.isDigit()) {
                Box(Modifier.width(cell), contentAlignment = Alignment.BottomCenter) { Text(ch.toString(), style = st, maxLines = 1, softWrap = false) }
            } else {
                Text(ch.toString(), style = st, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** How far through today's hours we are (0..1). */
private fun dayFraction(c: CountdownCfg, now: LocalDateTime): Float {
    val span = c.dayEndMin - c.dayStartMin
    if (span <= 0) return 0f
    val m = now.hour * 60 + now.minute + now.second / 60f
    return ((m - c.dayStartMin) / span).coerceIn(0f, 1f)
}

/** "還有 4 小時 20 分" until the end of today's hours. */
private fun dayLeftText(c: CountdownCfg, now: LocalDateTime): String {
    val m = now.hour * 60 + now.minute
    if (m < c.dayStartMin) return "還沒開始"
    val left = c.dayEndMin - m
    if (left <= 0) return "收工啦"
    return if (left >= 60) "還有 ${left / 60} 小時${if (left % 60 > 0) " ${left % 60} 分" else ""}" else "還有 $left 分"
}

/**
 * One bar, two layers: 全年 (faint) behind, 本日 (solid) in front. Percent reads "今日/全年".
 * Without contract dates, or with 顯示全年 off, only 本日 is shown.
 */
@Composable
private fun Countdown(stats: WorkStats?, state: AppState, now: LocalDateTime, scale: Float, small: Boolean) {
    val c = state.countdown
    val f = Fonts.family(c.font)
    val tk = c.textSize.k
    val tint = LocalBarTint.current
    val v = stats?.takeIf { c.showYear }
    val day = dayFraction(c, now)
    val dayPct = "${(day * 100).roundToInt()}%"
    val yearPct = v?.let { "/${(it.fraction * 100).roundToInt()}%" }
    val chosen = c.texts
    val pctText = buildAnnotatedString {
        withStyle(SpanStyle(color = tint)) { append(dayPct) }
        if (yearPct != null) withStyle(SpanStyle(color = tint.copy(alpha = 0.6f))) { append(yearPct) }
    }

    if (small) {
        val rest = if (v != null) chosen.sortedBy { it.ordinal }.filter { it != WorkText.PERCENT }.map { WorkDays.text(it, v) } else listOf(dayLeftText(c, now))
        Text(
            buildAnnotatedString {
                append(c.title)
                if (WorkText.PERCENT in chosen) { append(" · "); append(pctText) }
                rest.forEach { append(" · "); append(it) }
            },
            style = shadowed((17 * tk * scale).sp, f),
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
        )
        return
    }
    Column(
        Modifier
            .fillMaxWidth(c.barWidth.coerceIn(0.4f, 1f))
            .widthIn(max = 520.dp * scale)
            .padding(horizontal = 24.dp * scale),
        verticalArrangement = Arrangement.spacedBy(6.dp * scale),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(c.title, style = shadowed((17 * tk * scale).sp, f))
            Spacer(Modifier.width(16.dp * scale))
            if (WorkText.PERCENT in chosen) Text(pctText, style = shadowed((17 * tk * scale).sp, f, FontWeight.SemiBold))
        }
        Box(Modifier.fillMaxWidth().height(6.dp * scale).clip(RoundedCornerShape(50)).background(tint.copy(alpha = 0.18f))) {
            if (v != null) Box(Modifier.fillMaxWidth(v.fraction).height(6.dp * scale).clip(RoundedCornerShape(50)).background(tint.copy(alpha = 0.45f)))
            Box(Modifier.fillMaxWidth(day).height(6.dp * scale).clip(RoundedCornerShape(50)).background(tint))
        }
        if (v != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (WorkText.WORKED in chosen) WorkDays.text(WorkText.WORKED, v) else "", style = shadowed((14 * tk * scale).sp, f), color = Color.White.copy(alpha = 0.8f))
                Text(if (WorkText.LEFT in chosen) WorkDays.text(WorkText.LEFT, v) else "", style = shadowed((14 * tk * scale).sp, f), color = Color.White.copy(alpha = 0.8f))
            }
            if (WorkText.CALENDAR in chosen) {
                Text(WorkDays.text(WorkText.CALENDAR, v), style = shadowed((14 * tk * scale).sp, f), color = Color.White.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        } else {
            Text(dayLeftText(c, now), style = shadowed((14 * tk * scale).sp, f), color = Color.White.copy(alpha = 0.8f), modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

/** One floating heart; each gets its own size, sideways drift, height, speed and start delay. */
private class Heart(val id: Long, val at: Offset, val size: Float, val dx: Float, val rise: Float, val durMs: Int, val delayMs: Long)

/** Tap to cheer it up (3 taps → smile, 8 → big smile); it slowly goes back. White hearts float up from the finger. */
@Composable
private fun StressButton(cfg: StressCfg, small: Boolean, center: Boolean, scale: Float) {
    var taps by remember { mutableIntStateOf(0) }
    LaunchedEffect(taps, cfg.decay) {
        if (taps > 0) {
            delay(cfg.decay.stepMs)
            taps -= 1
        }
    }
    val mood = when {
        taps >= 8 -> 2
        taps >= 3 -> 1
        else -> 0
    }
    val hearts = remember { mutableStateListOf<Heart>() }
    var nextId by remember { mutableStateOf(0L) }
    val k = when (cfg.size) {
        TextSize.S -> 0.55f
        TextSize.M -> 0.75f
        TextSize.L -> 1f
    }
    val density = LocalDensity.current
    val spread = with(density) { (9.dp * max(scale, 0.5f)).toPx() }

    Box(
        Modifier.pointerInput(Unit) {
            detectTapGestures { o ->
                taps = (taps + 1).coerceAtMost(12)
                // 2–5 hearts, scattered around the finger.
                repeat(Random.nextInt(2, 6)) {
                    hearts += Heart(
                        nextId++,
                        Offset(o.x + Random.nextFloat() * 4.4f * spread - 2.2f * spread, o.y + Random.nextFloat() * 2f * spread - spread),
                        size = 0.65f + Random.nextFloat() * 0.6f,
                        dx = Random.nextFloat() * 2f - 1f,
                        rise = 0.85f + Random.nextFloat() * 0.75f,
                        durMs = 900 + Random.nextInt(600),
                        delayMs = Random.nextLong(0, 180),
                    )
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        if (!small && cfg.look == StressLook.FACE) {
            Face(mood, Modifier.size(((if (center) 140 else 96) * k).dp * scale))
        } else {
            val text = cfg.kaos.getOrNull(mood)?.takeIf { it.isNotBlank() } ?: listOf("(´・ω・`)", "(・ω・)", "(*≧艸≦)")[mood]
            Text(text, style = shadowed(((if (small) 17f * cfg.size.k else 30f * k) * scale).sp, FontFamily.Default), maxLines = 1)
        }
        hearts.toList().forEach { h ->
            key(h.id) { FloatingHeart(h, scale) { hearts.remove(h) } }
        }
    }
}

@Composable
private fun BoxScope.FloatingHeart(h: Heart, scale: Float, onDone: () -> Unit) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(h.delayMs)
        p.animateTo(1f, tween(h.durMs, easing = FastOutSlowInEasing))
        onDone()
    }
    val density = LocalDensity.current
    val sizeDp = 14.dp * h.size * max(scale, 0.6f)
    val half = with(density) { sizeDp.toPx() / 2 }
    val rise = with(density) { (52.dp * h.rise * max(scale, 0.5f)).toPx() }
    val drift = with(density) { (14.dp * h.dx * max(scale, 0.5f)).toPx() }
    Icon(
        Icons.Filled.Favorite, contentDescription = null, tint = Color.White,
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset { IntOffset((h.at.x - half + drift * p.value).roundToInt(), (h.at.y - half - rise * p.value).roundToInt()) }
            .graphicsLayer {
                alpha = if (p.value == 0f) 0f else 1f - p.value
                val s = 0.6f + 0.5f * p.value
                scaleX = s
                scaleY = s
            }
            .size(sizeDp),
    )
}

/** Half-transparent white round face: sad → smile → big smile. */
@Composable
private fun Face(mood: Int, modifier: Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val c = Offset(12 * u, 12 * u)
        drawCircle(Color.White.copy(alpha = 0.22f), radius = 10.5f * u, center = c)
        drawCircle(Color.White.copy(alpha = 0.75f), radius = 10.5f * u, center = c, style = Stroke(1f * u))
        drawCircle(Color.White, radius = 1.3f * u, center = Offset(9 * u, 10 * u))
        drawCircle(Color.White, radius = 1.3f * u, center = Offset(15 * u, 10 * u))
        val mouth = Path()
        when (mood) {
            0 -> { mouth.moveTo(8.5f * u, 16.5f * u); mouth.quadraticTo(12 * u, 13.5f * u, 15.5f * u, 16.5f * u) }
            1 -> { mouth.moveTo(8.5f * u, 14.5f * u); mouth.quadraticTo(12 * u, 17.5f * u, 15.5f * u, 14.5f * u) }
            else -> { mouth.moveTo(7.5f * u, 13.5f * u); mouth.quadraticTo(12 * u, 19f * u, 16.5f * u, 13.5f * u); mouth.close() }
        }
        if (mood == 2) drawPath(mouth, Color.White, style = Fill)
        else drawPath(mouth, Color.White, style = Stroke(1.3f * u, cap = StrokeCap.Round))
    }
}

/** Random per start (interval 0), or a stable random pick per time slot so restarts don't reshuffle. */
private val startPick = Random.nextInt(1_000_000)

private fun currentQuote(state: AppState, now: LocalDateTime): String? {
    val q = state.quote
    if (q.quotes.isEmpty()) return null
    if (q.mode == QuoteMode.PINNED) return q.quotes[q.pinnedIndex.coerceIn(0, q.quotes.lastIndex)]
    if (q.intervalMinutes <= 0) return q.quotes[startPick % q.quotes.size]
    val minutes = now.toLocalDate().toEpochDay() * 1440 + now.hour * 60 + now.minute
    val slot = minutes / q.intervalMinutes
    return q.quotes[Random(slot).nextInt(q.quotes.size)]
}

/**
 * The track to show, or null. A paused track stays for a minute so the play button can bring it back.
 */
@Composable
private fun rememberTrack(): Track? {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        while (true) {
            NowPlaying.refresh(context)
            delay(5_000)
        }
    }
    val track by NowPlaying.track.collectAsState()
    var lastPlaying by remember { mutableLongStateOf(0L) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(track?.playing) {
        if (track?.playing == true) lastPlaying = System.currentTimeMillis()
        else if (track != null) { delay(61_000); tick++ }
    }
    val t = track ?: return null
    @Suppress("UNUSED_EXPRESSION") tick
    return if (t.playing || System.currentTimeMillis() - lastPlaying < 60_000) t else null
}

/** 正在播: one line of text, or a cover + title + artist (+ controls in the centre). */
@Composable
private fun MusicView(t: Track, cfg: MusicCfg, small: Boolean, center: Boolean, scale: Float) {
    val k = cfg.size.k
    val fam = Fonts.family(cfg.font)
    if (small || cfg.look == MusicLook.LINE) {
        Text(
            if (t.artist.isBlank()) "♬ ${t.title}" else "♬ ${t.title} – ${t.artist}",
            style = shadowed((17 * k * scale).sp, fam),
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp * scale),
        )
        return
    }
    val art = ((if (center) 76 else 56) * cfg.artSize.k).dp * scale
    Row(
        Modifier.padding(horizontal = 28.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp * scale),
    ) {
        if (cfg.showArt) {
            val shape = RoundedCornerShape(art * (cfg.artRadius.coerceIn(0, 50) / 100f))
            val bmp = t.art
            if (bmp != null) {
                Image(bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(art).clip(shape))
            } else {
                Box(Modifier.size(art).clip(shape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Text("♬", style = shadowed((art.value * 0.4f).sp, FontFamily.Default))
                }
            }
        }
        Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp * scale)) {
            Text(t.title, style = shadowed((17 * k * scale).sp, fam, FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (t.artist.isNotBlank()) {
                Text(t.artist, style = shadowed((13 * k * scale).sp, fam), color = Color.White.copy(alpha = 0.72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (cfg.controls) {
                val icon = (if (center) 20.dp else 15.dp) * k * scale
                Row(
                    Modifier.padding(top = (if (center) 6 else 3).dp * scale),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((if (center) 22 else 16).dp * scale),
                ) {
                    Icon(Icons.Filled.SkipPrevious, "上一首", tint = Color.White, modifier = Modifier.size(icon).clickable { NowPlaying.previous() })
                    Box(
                        Modifier.size(icon * 1.9f).border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape).clip(CircleShape).clickable { NowPlaying.playPause() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (t.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (t.playing) "暫停" else "播放", tint = Color.White, modifier = Modifier.size(icon))
                    }
                    Icon(Icons.Filled.SkipNext, "下一首", tint = Color.White, modifier = Modifier.size(icon).clickable { NowPlaying.next() })
                }
            }
        }
    }
}
