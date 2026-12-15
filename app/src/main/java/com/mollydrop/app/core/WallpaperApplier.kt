package com.mollydrop.app.core

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.view.Display
import com.mollydrop.app.data.FitMode
import com.mollydrop.app.data.ImageSpec
import com.mollydrop.app.data.Store
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Sets home / lock wallpapers for "today". The stored original image is only read, never changed:
 * we decode it, pick the visible region from the alignment, and hand the result to the system.
 */
object WallpaperApplier {

    sealed interface Result {
        data object Skipped : Result
        data class Applied(val setName: String) : Result
        data class NothingScheduled(val day: String) : Result
        data class Failed(val reason: String) : Result
    }

    /** One apply at a time: overlapping runs used to set the same picture twice and confuse the "replaced" check. */
    private val lock = Any()
    private val restores = ArrayDeque<Long>()

    fun applyIfNeeded(context: Context, force: Boolean = false): Result = synchronized(lock) { applyLocked(context, force) }

    private fun applyLocked(context: Context, force: Boolean): Result {
        Store.init(context)
        Specials.purgeExpired(Today.effectiveDate(Store.state.value))
        val state = Store.state.value
        if (!force && !state.toggles.autoRotate) return Result.Skipped
        if (!state.toggles.applyHome && !state.toggles.applyLock) return Result.Skipped

        val dark = Today.useDark(state)
        val day = Today.dayIndex(state)
        val set = Today.currentSet(state)
            ?: return Result.NothingScheduled("${Today.dayNames[day]}${if (dark) "（深色）" else "（淺色）"}")

        val home = set.home
        val lock = set.lockImage() ?: home
        val key = listOf(
            Today.effectiveDate(state), dark, set.id, home, lock,
            state.toggles.applyHome, state.toggles.applyLock,
        ).joinToString("|")
        val wm = WallpaperManager.getInstance(context)
        val toHome = if (state.toggles.applyHome) home else null
        val toLock = if (state.toggles.applyLock) lock else null
        val replaced = key == Store.lastAppliedKey && replacedBySomeoneElse(wm, toHome != null, toLock != null && toLock != toHome, toLock != null && toLock == toHome)
        if (!force && key == Store.lastAppliedKey && !replaced) return Result.Skipped
        if (replaced) {
            // Don't fight forever with something that keeps changing it (e.g. a rotating collection).
            val now = System.currentTimeMillis()
            restores.removeAll { now - it > 60 * 60_000L }
            if (restores.size >= 4) return Result.Skipped
            restores += now
            Store.log("壁紙被其他東西換走了，套回去")
        }

        return try {
            val (sw, sh) = screenSize(context)
            if (toHome != null && toHome == toLock) {
                setOne(wm, toHome, sw, sh, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                Store.lastHomeId = currentId(wm, WallpaperManager.FLAG_SYSTEM)
                Store.lastLockId = -1
            } else {
                // Lock first: setting home alone while the lock screen still shares it makes the
                // system copy the old picture over to the lock screen, which can race with us.
                toLock?.let { setOne(wm, it, sw, sh, WallpaperManager.FLAG_LOCK) }
                toHome?.let { setOne(wm, it, sw, sh, WallpaperManager.FLAG_SYSTEM) }
                // Read back what the system actually shows now, rather than trusting the return values.
                Store.lastHomeId = if (toHome != null) currentId(wm, WallpaperManager.FLAG_SYSTEM) else -1
                Store.lastLockId = if (toLock != null) currentId(wm, WallpaperManager.FLAG_LOCK) else -1
            }
            Store.lastAppliedKey = key
            Store.lastAppliedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM/dd HH:mm"))
            Store.log("已套用「${set.name}」${if (dark) "深色" else "淺色"} ${Today.dayNames[day]}")
            Result.Applied(set.name)
        } catch (t: Throwable) {
            val msg = "換壁紙失敗：${t.javaClass.simpleName} ${t.message ?: ""}"
            Store.log(msg)
            Result.Failed(msg)
        }
    }

    private fun currentId(wm: WallpaperManager, which: Int): Int = runCatching { wm.getWallpaperId(which) }.getOrDefault(-1)

    /** Returns the id the system gave the new wallpaper (0 if it didn't say). */
    private fun setOne(wm: WallpaperManager, spec: ImageSpec, sw: Int, sh: Int, which: Int): Int {
        val bmp = render(spec, sw, sh)
        val id = wm.setBitmap(bmp, null, true, which)
        bmp.recycle()
        return id
    }

    /**
     * True when the wallpaper we set earlier is no longer the one showing (another app, a Pixel
     * auto-rotating collection, a system reset…). Only trusts ids we actually recorded.
     */
    private fun replacedBySomeoneElse(wm: WallpaperManager, checkHome: Boolean, checkLockSeparately: Boolean, lockShared: Boolean): Boolean = try {
        val home = Store.lastHomeId
        val lock = Store.lastLockId
        val nowLock = wm.getWallpaperId(WallpaperManager.FLAG_LOCK)
        (checkHome && home > 0 && wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM) != home) ||
            (checkLockSeparately && lock > 0 && nowLock != lock) ||
            // Home and lock share our picture: the lock screen getting its own wallpaper means someone replaced it.
            (lockShared && home > 0 && nowLock > 0 && nowLock != home)
    } catch (_: Throwable) {
        false
    }

    /** Builds a screen-sized bitmap showing the chosen part of the image. */
    fun render(spec: ImageSpec, sw: Int, sh: Int): Bitmap {
        val file = File(spec.path)
        require(file.exists()) { "圖片檔不見了" }
        val src = decodeSampled(file, sw, sh)
        val out = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val bw = src.width.toFloat()
        val bh = src.height.toFloat()
        when (spec.fit) {
            FitMode.FILL -> {
                // Largest region with the screen's aspect ratio, positioned by the alignment.
                val screenRatio = sw.toFloat() / sh
                val (cw, ch) = if (bw / bh > screenRatio) (bh * screenRatio) to bh else bw to (bw / screenRatio)
                val left = position(bw - cw, spec.align.hx)
                val top = position(bh - ch, spec.align.vy)
                val srcRect = Rect(left.roundToInt(), top.roundToInt(), (left + cw).roundToInt(), (top + ch).roundToInt())
                canvas.drawBitmap(src, srcRect, Rect(0, 0, sw, sh), paint)
            }
            FitMode.FIT -> {
                // Empty space is filled with a soft, blurred, darker copy of the same picture.
                drawBlurredCover(canvas, src, sw, sh, paint)
                val scale = min(sw / bw, sh / bh)
                val dw = bw * scale
                val dh = bh * scale
                val left = position(sw - dw, spec.align.hx)
                val top = position(sh - dh, spec.align.vy)
                canvas.drawBitmap(src, null, RectF(left, top, left + dw, top + dh), paint)
            }
        }
        src.recycle()
        return out
    }

    /** bias -1 = start, 0 = center, 1 = end */
    private fun position(free: Float, bias: Float): Float = max(0f, free) * (bias + 1f) / 2f

    /** Cheap blur: shrink a lot, then stretch back up with filtering, centred and covering the screen. */
    private fun drawBlurredCover(canvas: Canvas, src: Bitmap, sw: Int, sh: Int, paint: Paint) {
        val tw = max(1, src.width / 24)
        val th = max(1, src.height / 24)
        val tiny = Bitmap.createScaledBitmap(src, tw, th, true)
        val scale = max(sw.toFloat() / tw, sh.toFloat() / th)
        val dw = tw * scale
        val dh = th * scale
        val left = (sw - dw) / 2f
        val top = (sh - dh) / 2f
        canvas.drawBitmap(tiny, null, RectF(left, top, left + dw, top + dh), paint)
        canvas.drawColor(0x40000000)
        if (tiny !== src) tiny.recycle()
    }

    private fun decodeSampled(file: File, sw: Int, sh: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        // Keep at least screen resolution on the shorter side.
        while (bounds.outWidth / (sample * 2) >= sw && bounds.outHeight / (sample * 2) >= sh) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.path, opts) ?: error("無法讀取圖片")
    }

    @Suppress("DEPRECATION")
    fun screenSize(context: Context): Pair<Int, Int> {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = DisplayMetrics()
        display.getRealMetrics(metrics)
        // Always portrait.
        return min(metrics.widthPixels, metrics.heightPixels) to max(metrics.widthPixels, metrics.heightPixels)
    }
}
