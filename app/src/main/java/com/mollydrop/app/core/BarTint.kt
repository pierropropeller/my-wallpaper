package com.mollydrop.app.core

import android.graphics.BitmapFactory
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.mollydrop.app.data.BarColor
import com.mollydrop.app.data.CountdownCfg

/** Colours for the countdown bar. */
object BarTint {
    const val WHITE = 0xFFFFFFFF.toInt()
    const val PINK = 0xFFF2B8CB.toInt()
    val SWATCHES = listOf(0xFFFFD27A, 0xFFFFB38A, 0xFFF2B8CB, 0xFFD9C2F0, 0xFFB8D8F2, 0xFFB9E8D0, 0xFFE8E0C8, 0xFFFFFFFF)

    private val cache = HashMap<String, Int>()

    /**
     * A light, Material You-ish tone from the wallpaper: its main colour (vibrant first, else dominant),
     * kept in hue but lifted to a pale tone so it reads on a dimmed photo.
     */
    fun fromWallpaper(path: String): Int = synchronized(cache) { cache[path] } ?: run {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var sample = 1
        while (opts.outWidth / (sample * 2) >= 160 && opts.outHeight / (sample * 2) >= 160) sample *= 2
        val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return WHITE
        val p = Palette.from(bmp).maximumColorCount(16).generate()
        bmp.recycle()
        val sw = p.vibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch ?: return WHITE
        val hsl = sw.hsl.copyOf()
        hsl[1] = if (hsl[1] < 0.08f) hsl[1] else hsl[1].coerceIn(0.35f, 0.75f)
        hsl[2] = 0.85f
        ColorUtils.HSLToColor(hsl).also { synchronized(cache) { cache[path] = it } }
    }

    /** [wallpaper] = the screensaver background image, null when it's plain black. */
    fun resolve(cfg: CountdownCfg, wallpaper: String?): Int = when (cfg.barColor) {
        BarColor.PINK -> PINK
        BarColor.CUSTOM -> cfg.customColor.toInt()
        BarColor.AUTO -> if (wallpaper == null) WHITE else runCatching { fromWallpaper(wallpaper) }.getOrDefault(WHITE)
    }
}
