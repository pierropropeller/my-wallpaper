package com.mollydrop.app.shortcut

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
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
    /** An uploaded SVG split for drawing: [ink] in one colour, [holes] = shapes to punch out of it. */
    class Prepared(val ink: String, val holes: String?)

    private val ATTR = Regex("""(?<![\w-])(stroke|fill)(\s*=\s*)"([^"]*)"""")
    private val CSS = Regex("""(?<![\w-])(stroke|fill)(\s*:\s*)([^;"}<]+)""")
    private val ROOT = Regex("""<svg\b[^>]*>""")
    private val BARE_SHAPE = Regex("""<(path|circle|rect|ellipse|polygon|polyline)\b(?![^>]*\b(fill|class|style)\s*=)[^>]*>""")

    private fun rgbOf(v: String): Int? {
        val t = v.trim().lowercase()
        if (t == "white") return 0xFFFFFF
        if (t == "black") return 0
        Regex("""^#([0-9a-f]{3})$""").find(t)?.let { val h = it.groupValues[1]; return "${h[0]}${h[0]}${h[1]}${h[1]}${h[2]}${h[2]}".toInt(16) }
        Regex("""^#([0-9a-f]{6})([0-9a-f]{2})?$""").find(t)?.let { return it.groupValues[1].toInt(16) }
        Regex("""^rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)""").find(t)?.let {
            val (r, g, b) = it.destructured; return (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
        }
        return null
    }

    private fun isLight(rgb: Int): Boolean {
        val r = rgb shr 16 and 0xFF; val g = rgb shr 8 and 0xFF; val b = rgb and 0xFF
        return 0.2126 * r + 0.7152 * g + 0.0722 * b > 0.9 * 255
    }

    private fun invisible(v: String) = v.trim().lowercase().let { it == "none" || it == "transparent" || it.startsWith("url(") }

    /**
     * Turns an uploaded SVG into one-colour ink plus a "holes" layer:
     * - CSS custom properties (`var(--fg)`) are resolved, since the renderer can't read them.
     * - `<mask>` contents are left alone, so a real cutout mask keeps working.
     * - Shapes painted white / near-white (or with a `--bg` variable) next to darker shapes
     *   are the icon's "background bits" (eyes, gaps): they get punched out, so the tile shows through.
     */
    fun prepare(svg: String, color: Int): Prepared {
        val hex = "#%06X".format(color and 0xFFFFFF)
        var s = svg.replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")

        val vars = LinkedHashMap<String, String>()
        Regex("""(--[\w-]+)\s*:\s*([^;"}]+)""").findAll(s).forEach { vars.putIfAbsent(it.groupValues[1], it.groupValues[2].trim()) }
        val bgVals = vars.filterKeys { Regex("bg|background", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            .values.map { it.lowercase() }.toSet()
        s = Regex("""var\(\s*(--[\w-]+)\s*(?:,\s*([^)]*))?\)""").replace(s) { m ->
            vars[m.groupValues[1]] ?: m.groupValues[2].trim().ifEmpty { "currentColor" }
        }
        s = Regex("""--[\w-]+\s*:\s*[^;"}]+;?""").replace(s, "")
        s = s.replace("currentColor", hex)

        val masks = ArrayList<String>()
        s = Regex("""<mask\b.*?</mask>""", RegexOption.DOT_MATCHES_ALL).replace(s) { m ->
            masks += m.value; "\u0000MASK${masks.size - 1}\u0000"
        }

        val used = (ATTR.findAll(s) + CSS.findAll(s)).map { it.groupValues[3].trim() }.filterNot(::invisible).toList()
        fun hole(v: String) = v.lowercase() in bgVals || rgbOf(v)?.let(::isLight) == true
        val hasInk = used.any { !hole(it) } || BARE_SHAPE.containsMatchIn(s)
        val anyHole = hasInk && used.any(::hole)

        fun paint(holeLayer: Boolean): String {
            fun map(v: String): String = when {
                invisible(v) -> v
                !holeLayer -> hex
                anyHole && hole(v) -> "#000000"
                else -> "none"
            }
            var out = ATTR.replace(s) { "${it.groupValues[1]}${it.groupValues[2]}\"${map(it.groupValues[3])}\"" }
            out = CSS.replace(out) { "${it.groupValues[1]}${it.groupValues[2]}${map(it.groupValues[3])}" }
            // Shapes with no fill default to black: make the root default to our colour (or nothing, for holes).
            val root = ROOT.find(out)
            if (root != null && !Regex("""\sfill\s*=""").containsMatchIn(root.value)) {
                out = out.replaceRange(root.range, root.value.replaceFirst("<svg", "<svg fill=\"${if (holeLayer) "none" else hex}\""))
            }
            masks.forEachIndexed { i, m -> out = out.replace("\u0000MASK$i\u0000", m) }
            return out
        }
        return Prepared(paint(false), if (anyHole) paint(true) else null)
    }

    private fun drawSvg(src: String, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val doc = SVG.getFromString(src)
        doc.setDocumentWidth("100%"); doc.setDocumentHeight("100%")
        doc.renderToCanvas(Canvas(bmp), RectF(0f, 0f, size.toFloat(), size.toFloat()))
        return bmp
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
                val prep = prepare(svg, bg.fg)
                val g = glyph.toInt().coerceAtLeast(1)
                val layer = drawSvg(prep.ink, g)
                prep.holes?.let { h ->
                    runCatching { drawSvg(h, g) }.getOrNull()?.let { holes ->
                        Canvas(layer).drawBitmap(holes, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
                    }
                }
                c.drawBitmap(layer, left, left, Paint(Paint.FILTER_BITMAP_FLAG))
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
