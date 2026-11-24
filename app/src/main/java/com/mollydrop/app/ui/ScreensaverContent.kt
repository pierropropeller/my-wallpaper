package com.mollydrop.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mollydrop.app.core.WorkDays
import com.mollydrop.app.core.WorkStats
import com.mollydrop.app.core.DateText
import com.mollydrop.app.core.Fonts
import com.mollydrop.app.core.Today
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.CountdownStyle
import com.mollydrop.app.data.WorkText
import com.mollydrop.app.data.FitMode
import com.mollydrop.app.data.QuoteMode
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * The charging screensaver. Used by the real DreamService and by the in-app preview
 * (scale < 1 shrinks every text size so it fits a small preview card).
 */
@Composable
fun ScreensaverContent(state: AppState, modifier: Modifier = Modifier, scale: Float = 1f) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000L - (System.currentTimeMillis() % 1000L))
        }
    }

    BoxWithConstraints(modifier.background(Color.Black)) {
        val landscape = maxWidth > maxHeight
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

        // Tiny drift every minute so OLED pixels don't burn in.
        val shift: Dp = if (state.toggles.burnInShift) (((now.minute * 7) % 17) - 8).dp * scale else 0.dp
        val shiftY: Dp = if (state.toggles.burnInShift) (((now.minute * 11) % 13) - 6).dp * scale else 0.dp

        val countdown = remember(state.countdown, state.hkHolidays, now.toLocalDate(), now.hour) {
            if (state.countdown.enabled) runCatching { WorkDays.compute(state.countdown, state, now) }.getOrNull() else null
        }
        val style = state.countdown.style

        Box(Modifier.fillMaxSize().offset(shift, shiftY)) {
            // Countdown pill: top centre (portrait) / top right (landscape)
            if (countdown != null && style == CountdownStyle.PILL) {
                Box(
                    Modifier
                        .align(if (landscape) Alignment.TopEnd else Alignment.TopCenter)
                        .padding(top = (if (landscape) 20 else 56).dp * scale, end = if (landscape) 24.dp * scale else 0.dp),
                ) { CountdownPill(countdown, state, scale) }
            }

            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp * scale),
            ) {
                if (state.clock.enabled) Clock(state, now, scale)
                if (countdown != null && style == CountdownStyle.BIG) {
                    Box(Modifier.padding(vertical = 10.dp * scale).width(80.dp * scale).height(1.dp).background(Color.White.copy(alpha = 0.35f)))
                    CountdownBig(countdown, state, scale)
                }
                if (countdown != null && style == CountdownStyle.PROGRESS) {
                    Spacer(Modifier.height(10.dp * scale))
                    CountdownProgress(countdown, state, scale)
                }
            }

            if (state.quote.enabled) {
                val quote = currentQuote(state, now)
                if (quote != null) {
                    Text(
                        "「$quote」",
                        style = shadowed(17.sp * scale, Fonts.family(state.quote.font)),
                        textAlign = TextAlign.Center,
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (if (landscape) 28 else 80).dp * scale)
                            .padding(horizontal = (if (landscape) 120 else 36).dp * scale)
                            .fillMaxWidth(),
                    )
                }
            }
        }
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
private fun Clock(state: AppState, now: LocalDateTime, scale: Float) {
    val cfg = state.clock
    val (main, sec) = DateText.time(now, cfg)
    val size = (cfg.size.textSp * scale).sp
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            if (!cfg.use24h) {
                Text(DateText.ampm(now), style = shadowed(size * 0.22f, Fonts.family(cfg.font)), modifier = Modifier.padding(end = 6.dp * scale, bottom = 8.dp * scale))
            }
            Text(main, style = shadowed(size, Fonts.family(cfg.font)), maxLines = 1)
            if (sec != null) {
                Text(
                    sec,
                    style = shadowed(size * 0.42f, Fonts.family(cfg.font)),
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 4.dp * scale, bottom = (cfg.size.textSp * 0.1f * scale).dp),
                )
            }
        }
        val date = DateText.date(now, cfg)
        if (date.isNotEmpty()) {
            Text(date, style = shadowed(15.sp * scale, Fonts.family(cfg.font)), color = Color.White.copy(alpha = 0.9f))
        }
    }
}

private fun texts(state: AppState, s: WorkStats, vararg skip: WorkText) =
    state.countdown.texts.filter { it !in skip }.sortedBy { it.ordinal }.map { WorkDays.text(it, s) }

@Composable
private fun CountdownPill(v: WorkStats, state: AppState, scale: Float) {
    val f = Fonts.family(state.countdown.font)
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp * scale, vertical = 6.dp * scale),
        horizontalArrangement = Arrangement.spacedBy(8.dp * scale),
    ) {
        Text(state.countdown.title, style = shadowed(13.sp * scale, f))
        Text(texts(state, v).joinToString(" · "), style = shadowed(13.sp * scale, f, FontWeight.SemiBold))
    }
}

@Composable
private fun CountdownBig(v: WorkStats, state: AppState, scale: Float) {
    val f = Fonts.family(state.countdown.font)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (v.finished) {
            Text("自由了！", style = shadowed(48.sp * scale, f, FontWeight.SemiBold))
        } else {
            Text("${state.countdown.title} · 還要上班", style = shadowed(13.sp * scale, f), color = Color.White.copy(alpha = 0.85f))
            Text(WorkDays.num(v.left), style = shadowed(72.sp * scale, f, FontWeight.SemiBold))
            val rest = texts(state, v, WorkText.LEFT)
            Text((listOf("天") + rest).joinToString(" · "), style = shadowed(13.sp * scale, f), color = Color.White.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun CountdownProgress(v: WorkStats, state: AppState, scale: Float) {
    val f = Fonts.family(state.countdown.font)
    val chosen = state.countdown.texts
    Column(Modifier.widthIn(min = 200.dp * scale, max = 280.dp * scale), verticalArrangement = Arrangement.spacedBy(6.dp * scale)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(state.countdown.title, style = shadowed(13.sp * scale, f))
            Spacer(Modifier.width(16.dp * scale))
            if (WorkText.PERCENT in chosen) Text(WorkDays.percent(v), style = shadowed(13.sp * scale, f, FontWeight.SemiBold))
        }
        Box(
            Modifier.fillMaxWidth().height(6.dp * scale).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.2f)),
        ) {
            Box(Modifier.fillMaxWidth(v.fraction).height(6.dp * scale).background(Color(0xFFF2B8CB)))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (WorkText.WORKED in chosen) WorkDays.text(WorkText.WORKED, v) else "", style = shadowed(11.sp * scale, f), color = Color.White.copy(alpha = 0.8f))
            Text(if (WorkText.LEFT in chosen) WorkDays.text(WorkText.LEFT, v) else "", style = shadowed(11.sp * scale, f), color = Color.White.copy(alpha = 0.8f))
        }
        if (WorkText.CALENDAR in chosen) {
            Text(WorkDays.text(WorkText.CALENDAR, v), style = shadowed(11.sp * scale, f), color = Color.White.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.CenterHorizontally))
        }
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
