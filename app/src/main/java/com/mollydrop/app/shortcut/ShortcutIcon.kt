package com.mollydrop.app.shortcut

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.PathParser
import com.caverock.androidsvg.SVG

/** Built-in line icons, drawn on a 24×24 grid. */
enum class LineIcon(val label: String, val d: String) {
    CHAT("聊天", "M4 5h16v11H9l-5 4z"),
    BOT("機械人", "M7 8h10a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2zM12 4v4M9 13h.01M15 13h.01M10 16h4"),
    STAR("星星", "M12 3l2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1-4.4-4.3 6.1-.9z"),
    HEART("心心", "M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z"),
    MUSIC("音樂", "M9 18V6l10-2v12M9 18a2 2 0 1 1-4 0 2 2 0 0 1 4 0zM19 16a2 2 0 1 1-4 0 2 2 0 0 1 4 0z"),
    BOOK("書", "M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2zM4 5v16"),
    BOLT("閃電", "M13 3L5 14h6l-1 7 8-11h-6z"),
    HOME("屋", "M4 11l8-7 8 7v9H4zM10 20v-5h4v5"),
    CAMERA("相機", "M4 8h4l2-3h4l2 3h4v11H4zM12 16a3 3 0 1 0 0-6 3 3 0 0 0 0 6z"),
    GLOBE("地球", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18"),
}

/** Background swatch and the line colour that sits well on it. */
enum class IconBg(val label: String, val bg: Int, val fg: Int) {
    WHITE("白", 0xFFFFFFFF.toInt(), 0xFF1F1A1C.toInt()),
    PINK("粉", 0xFFF6E3EA.toInt(), 0xFFA8466B.toInt()),
    BLACK("黑", 0xFF1F1A1C.toInt(), 0xFFFFFFFF.toInt()),
    PURPLE("紫", 0xFFE6DDF3.toInt(), 0xFF6B4FA0.toInt()),
    NONE("透明", Color.TRANSPARENT, 0xFFFFFFFF.toInt()),
}

object ShortcutIcon {
    /** Recolours an uploaded SVG's strokes and fills (not "none") to [color], so it follows the background. */
    fun recolor(svg: String, color: Int): String {
        val hex = "#%06X".format(color and 0xFFFFFF)
        var s = svg.replace("currentColor", hex)
        s = Regex("""(stroke|fill)\s*=\s*"(?!none)[^"]*"""").replace(s) { "${it.groupValues[1]}=\"$hex\"" }
        s = Regex("""(stroke|fill)\s*:\s*(?!none)[^;"]+""").replace(s) { "${it.groupValues[1]}:$hex" }
        // Shapes with no fill attribute default to black: make the root default to our colour.
        val root = Regex("""<svg\b[^>]*>""").find(s)
        if (root != null && !Regex("""\sfill\s*=""").containsMatchIn(root.value)) {
            s = s.replaceRange(root.range, root.value.replaceFirst("<svg", "<svg fill=\"$hex\""))
        }
        return s
    }

    /**
     * Draws the icon. [adaptive] = 108-unit canvas with the glyph inside the 72-unit safe zone,
     * the background filling everything (the launcher masks it to its own shape).
     */
    fun render(icon: LineIcon?, svg: String?, bg: IconBg, size: Int, adaptive: Boolean): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        if (bg != IconBg.NONE) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg.bg }
            if (adaptive) c.drawColor(bg.bg) else c.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), size * 0.3f, size * 0.3f, p)
        }
        // Glyph box: half the adaptive canvas (well inside the safe zone), or 60% of a plain icon.
        val glyph = if (adaptive) size * 0.5f else size * 0.6f
        val left = (size - glyph) / 2f
        if (svg != null) {
            runCatching {
                val doc = SVG.getFromString(recolor(svg, bg.fg))
                doc.setDocumentWidth("100%"); doc.setDocumentHeight("100%")
                c.save(); c.translate(left, left)
                doc.renderToCanvas(c, RectF(0f, 0f, glyph, glyph))
                c.restore()
            }
        } else if (icon != null) {
            val path = PathParser.createPathFromPathData(icon.d)
            path.transform(Matrix().apply { setScale(glyph / 24f, glyph / 24f); postTranslate(left, left) })
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bg.fg; style = Paint.Style.STROKE; strokeWidth = glyph / 24f * 1.8f
                strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            }
            c.drawPath(path, p)
        }
        return b
    }
}
