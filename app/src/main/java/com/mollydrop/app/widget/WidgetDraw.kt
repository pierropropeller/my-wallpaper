package com.mollydrop.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.mollydrop.app.core.DateText
import com.mollydrop.app.core.Track
import com.mollydrop.app.core.WorkDays
import com.mollydrop.app.data.AppState
import com.mollydrop.app.core.BarTint
import com.mollydrop.app.data.CountdownCfg
import com.mollydrop.app.data.FontChoice
import com.mollydrop.app.data.QuoteMode
import com.mollydrop.app.data.SaverItem
import com.mollydrop.app.data.StressLook
import com.mollydrop.app.data.WorkText
import java.time.LocalDateTime
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/** Draws one lock-screen widget's content into a transparent bitmap (white text with a soft shadow). */
object WidgetDraw {
    private const val PINK = 0xFFF2A9C4.toInt()

    private fun face(f: FontChoice): Typeface = Typeface.create(f.family, Typeface.NORMAL)

    private fun paint(sizePx: Float, tf: Typeface, alpha: Float = 1f, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sizePx
        typeface = if (bold) Typeface.create(tf, Typeface.BOLD) else tf
        color = Color.argb((alpha * 255).roundToInt(), 255, 255, 255)
        setShadowLayer(sizePx * 0.25f, 0f, sizePx * 0.06f, Color.argb(115, 0, 0, 0))
    }

    private fun layout(text: CharSequence, p: TextPaint, width: Int, align: Layout.Alignment, maxLines: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, p, max(1, width))
            .setAlignment(align)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(0f, 1.15f)
            .build()

    /** Largest text (up to [maxPx]) that fits the box; drawn centred. */
    private fun fitCentered(c: Canvas, text: String, tf: Typeface, maxPx: Float, w: Int, h: Int, maxLines: Int = 4, alpha: Float = 0.92f) {
        var size = maxPx
        var l: StaticLayout
        while (true) {
            l = layout(text, paint(size, tf, alpha), w, Layout.Alignment.ALIGN_CENTER, maxLines)
            if (l.height <= h || size < 9f) break
            size *= 0.9f
        }
        c.save()
        c.translate(0f, (h - l.height) / 2f)
        l.draw(c)
        c.restore()
    }

    fun message(w: Int, h: Int, scale: Float, text: String): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        fitCentered(Canvas(b), text, Typeface.DEFAULT, 15 * scale, w, h, alpha = 0.8f)
        return b
    }

    fun item(
        context: Context, state: AppState, item: SaverItem, w: Int, h: Int, scale: Float,
        mood: Int, showDay: Boolean?, track: Track?,
    ): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val now = LocalDateTime.now()
        when (item) {
            SaverItem.QUOTE -> {
                val q = quote(state, now)
                if (q == null) fitCentered(c, "還沒有摘錄", Typeface.DEFAULT, 14 * scale, w, h, alpha = 0.7f)
                else fitCentered(c, "「$q」", face(state.quote.font), 18 * state.quote.size.k * 1.1f * scale, w, h, maxLines = 12)
            }
            SaverItem.DATE -> fitCentered(c, DateText.date(now, state.clock), face(state.saver.date.font), 20 * state.saver.date.size.k * scale, w, h, maxLines = 2)
            SaverItem.COUNTDOWN -> countdown(c, state, now, w, h, scale, showDay)
            SaverItem.STRESS -> stress(c, state, mood.coerceIn(0, 2), w, h, scale)
            SaverItem.MUSIC -> {
                val m = state.saver.music
                if (track != null) music(c, state, track, w, h, scale)
                else if (m.fallback != SaverItem.MUSIC && m.fallback != SaverItem.NONE && m.fallback != SaverItem.CLOCK) {
                    return item(context, state, m.fallback, w, h, scale, mood, showDay, null)
                } else fitCentered(c, "♬ 沒在播", face(m.font), 15 * scale, w, h, alpha = 0.7f)
            }
            SaverItem.CLOCK, SaverItem.NONE -> Unit
        }
        return b
    }

    /** Same picking rule as the screensaver; "new quote every start" becomes one per day here. */
    private fun quote(state: AppState, now: LocalDateTime): String? {
        val q = state.quote
        if (q.quotes.isEmpty()) return null
        if (q.mode == QuoteMode.PINNED) return q.quotes[q.pinnedIndex.coerceIn(0, q.quotes.lastIndex)]
        val interval = if (q.intervalMinutes <= 0) 1440 else q.intervalMinutes
        val minutes = now.toLocalDate().toEpochDay() * 1440 + now.hour * 60 + now.minute
        return q.quotes[Random(minutes / interval).nextInt(q.quotes.size)]
    }

    private fun dayFraction(c: CountdownCfg, now: LocalDateTime): Float {
        val span = c.dayEndMin - c.dayStartMin
        if (span <= 0) return 0f
        val m = now.hour * 60 + now.minute
        return ((m - c.dayStartMin).toFloat() / span).coerceIn(0f, 1f)
    }

    private fun countdown(c: Canvas, state: AppState, now: LocalDateTime, fullW: Int, h: Int, scale: Float, showDay: Boolean?) {
        val cfg = state.countdown
        // Same 進度條寬度 as the screensaver, centred.
        val w = (fullW * cfg.barWidth.coerceIn(0.4f, 1f)).roundToInt()
        c.save()
        c.translate((fullW - w) / 2f, 0f)
        try { drawCountdown(c, cfg, state, now, w, h, scale, showDay) } finally { c.restore() }
    }

    private fun drawCountdown(c: Canvas, cfg: CountdownCfg, state: AppState, now: LocalDateTime, w: Int, h: Int, scale: Float, @Suppress("UNUSED_PARAMETER") showDay: Boolean?) {
        // Same look as the screensaver: one bar, 全年 faint behind, 本日 solid in front.
        val v = WorkDays.compute(cfg, state, now)?.takeIf { cfg.showYear }
        val tf = face(cfg.font)
        val day = dayFraction(cfg, now)
        // Lock screen has no screensaver background to sample: 跟牆紙 = white here.
        val tint = BarTint.resolve(cfg, null)
        val k = cfg.textSize.k
        val big = paint(17 * k * scale, tf)
        val small = paint(13 * k * scale, tf, 0.8f)
        val barH = 6 * scale
        val gap = 7 * scale
        val lineH = big.fontSpacing
        val smallH = small.fontSpacing
        val hasBottom = v == null || WorkText.WORKED in cfg.texts || WorkText.LEFT in cfg.texts
        val total = lineH + gap + barH + if (hasBottom) gap + smallH else 0f
        var y = max(0f, (h - total) / 2f)
        c.drawText(cfg.title, 0f, y - big.ascent(), big)
        if (WorkText.PERCENT in cfg.texts) {
            val pb = paint(17 * k * scale, tf, bold = true)
            val dayT = "${(day * 100).roundToInt()}%"
            val yearT = v?.let { "/${(it.fraction * 100).roundToInt()}%" } ?: ""
            var x = w - pb.measureText(dayT + yearT)
            pb.color = tint
            c.drawText(dayT, x, y - pb.ascent(), pb)
            x += pb.measureText(dayT)
            if (yearT.isNotEmpty()) {
                pb.color = Color.argb(153, Color.red(tint), Color.green(tint), Color.blue(tint))
                c.drawText(yearT, x, y - pb.ascent(), pb)
            }
        }
        y += lineH + gap
        fun layer(alpha: Int, f: Float) {
            if (f <= 0f) return
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(alpha, Color.red(tint), Color.green(tint), Color.blue(tint)) }
            c.drawRoundRect(RectF(0f, y, w * f.coerceIn(0f, 1f), y + barH), barH / 2, barH / 2, p)
        }
        layer(46, 1f)
        if (v != null) layer(115, v.fraction)
        layer(255, day)
        y += barH + gap
        if (v == null) {
            val t = dayLeft(cfg, now)
            c.drawText(t, (w - small.measureText(t)) / 2f, y - small.ascent(), small)
        } else if (hasBottom) {
            if (WorkText.WORKED in cfg.texts) c.drawText(WorkDays.text(WorkText.WORKED, v), 0f, y - small.ascent(), small)
            if (WorkText.LEFT in cfg.texts) {
                val t = WorkDays.text(WorkText.LEFT, v)
                c.drawText(t, w - small.measureText(t), y - small.ascent(), small)
            }
        }
    }

    private fun dayLeft(c: CountdownCfg, now: LocalDateTime): String {
        val m = now.hour * 60 + now.minute
        if (m < c.dayStartMin) return "還沒開始"
        val left = c.dayEndMin - m
        if (left <= 0) return "收工啦"
        return if (left >= 60) "還有 ${left / 60} 小時${if (left % 60 > 0) " ${left % 60} 分" else ""}" else "還有 $left 分"
    }

    private fun stress(c: Canvas, state: AppState, mood: Int, w: Int, h: Int, scale: Float) {
        val s = state.saver.stress
        if (s.look == StressLook.FACE) {
            val side = min(w, h) * 0.9f
            val u = side / 24f
            c.save()
            c.translate((w - side) / 2f, (h - side) / 2f)
            val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(56, 255, 255, 255) }
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(191, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = u }
            val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            c.drawCircle(12 * u, 12 * u, 10.5f * u, fillP)
            c.drawCircle(12 * u, 12 * u, 10.5f * u, stroke)
            c.drawCircle(9 * u, 10 * u, 1.3f * u, white)
            c.drawCircle(15 * u, 10 * u, 1.3f * u, white)
            val mouth = Path()
            when (mood) {
                0 -> { mouth.moveTo(8.5f * u, 16.5f * u); mouth.quadTo(12 * u, 13.5f * u, 15.5f * u, 16.5f * u) }
                1 -> { mouth.moveTo(8.5f * u, 14.5f * u); mouth.quadTo(12 * u, 17.5f * u, 15.5f * u, 14.5f * u) }
                else -> { mouth.moveTo(7.5f * u, 13.5f * u); mouth.quadTo(12 * u, 19f * u, 16.5f * u, 13.5f * u); mouth.close() }
            }
            if (mood == 2) c.drawPath(mouth, white)
            else c.drawPath(mouth, Paint(stroke).apply { color = Color.WHITE; strokeWidth = 1.3f * u; strokeCap = Paint.Cap.ROUND })
            c.restore()
        } else {
            val text = s.kaos.getOrNull(mood)?.takeIf { it.isNotBlank() } ?: listOf("(´・ω・`)", "(・ω・)", "(*≧艸≦)")[mood]
            fitCentered(c, text, Typeface.DEFAULT, 30 * s.size.k * scale, w, h, maxLines = 1, alpha = 1f)
        }
    }

    private fun music(c: Canvas, state: AppState, t: Track, w: Int, h: Int, scale: Float) {
        val m = state.saver.music
        val k = m.size.k
        val tf = face(m.font)
        if (m.look == com.mollydrop.app.data.MusicLook.LINE) {
            fitCentered(c, if (t.artist.isBlank()) "♬ ${t.title}" else "♬ ${t.title} – ${t.artist}", tf, 17 * k * scale, w, h, maxLines = 1)
            return
        }
        val tall = h > w * 0.6f
        val artWanted = (if (tall) 150f else 64f) * m.artSize.k * scale
        val art = if (m.showArt) min(artWanted, if (tall) h * 0.62f else h.toFloat()) else 0f
        val title = paint(17 * k * scale, tf, bold = true)
        val sub = paint(13 * k * scale, tf, 0.72f)
        val r = art * m.artRadius.coerceIn(0, 50) / 100f
        if (tall) {
            val total = art + (if (art > 0) 10 * scale else 0f) + title.fontSpacing + sub.fontSpacing
            var y = max(0f, (h - total) / 2f)
            if (art > 0) { drawArt(c, t.art, (w - art) / 2f, y, art, r); y += art + 10 * scale }
            val tl = layout(t.title, title, w, Layout.Alignment.ALIGN_CENTER, 1)
            c.save(); c.translate(0f, y); tl.draw(c); c.restore()
            y += title.fontSpacing
            if (t.artist.isNotBlank()) { val al = layout(t.artist, sub, w, Layout.Alignment.ALIGN_CENTER, 1); c.save(); c.translate(0f, y); al.draw(c); c.restore() }
        } else {
            val gap = if (art > 0) 14 * scale else 0f
            if (art > 0) drawArt(c, t.art, 0f, (h - art) / 2f, art, r)
            val tw = (w - art - gap).roundToInt()
            val textH = title.fontSpacing + if (t.artist.isNotBlank()) sub.fontSpacing else 0f
            var y = (h - textH) / 2f
            val x = art + gap
            val tl = layout(t.title, title, tw, Layout.Alignment.ALIGN_NORMAL, 1)
            c.save(); c.translate(x, y); tl.draw(c); c.restore()
            y += title.fontSpacing
            if (t.artist.isNotBlank()) { val al = layout(t.artist, sub, tw, Layout.Alignment.ALIGN_NORMAL, 1); c.save(); c.translate(x, y); al.draw(c); c.restore() }
        }
    }

    private fun drawArt(c: Canvas, src: Bitmap?, x: Float, y: Float, side: Float, r: Float) {
        val rect = RectF(x, y, x + side, y + side)
        if (src == null || src.isRecycled) {
            c.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 255, 255, 255) })
            val p = paint(side * 0.4f, Typeface.DEFAULT)
            c.drawText("♬", x + (side - p.measureText("♬")) / 2f, y + side / 2f - (p.ascent() + p.descent()) / 2f, p)
            return
        }
        // Centre-crop into a rounded square.
        val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val s = side / min(src.width, src.height).toFloat()
        val mtx = Matrix().apply {
            setScale(s, s)
            postTranslate(x + (side - src.width * s) / 2f, y + (side - src.height * s) / 2f)
        }
        shader.setLocalMatrix(mtx)
        c.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader })
    }
}
