package com.mollydrop.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.mollydrop.app.R
import com.mollydrop.app.core.NowPlaying
import com.mollydrop.app.data.AppState
import com.mollydrop.app.data.BarMode
import com.mollydrop.app.data.LockPick
import com.mollydrop.app.data.SaverItem
import com.mollydrop.app.data.Store
import com.mollydrop.app.ui.MainActivity
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 鎖屏小工具. One provider; each placed widget shows one of the things ticked in the app
 * (the user picks which when adding it). Everything is drawn into a bitmap so fonts match the screensaver.
 */
class LockWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        render(context, manager, id)
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val e = prefs(context).edit()
        ids.forEach { e.remove("pick_$it").remove("mood_$it").remove("day_$it") }
        e.apply()
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        when (intent.action) {
            ACTION_TAP -> {
                val p = prefs(context)
                // Kaomoji: next mood. Countdown (點擊切換): 全年 ⇄ 本日. Harmless for the others.
                p.edit()
                    .putInt("mood_$id", (p.getInt("mood_$id", 0) + 1) % 3)
                    .putBoolean("day_$id", !p.getBoolean("day_$id", false))
                    .apply()
                render(context, AppWidgetManager.getInstance(context), id)
            }
            ACTION_PREV, ACTION_PLAY, ACTION_NEXT -> {
                NowPlaying.refresh(context)
                when (intent.action) {
                    ACTION_PREV -> NowPlaying.previous()
                    ACTION_PLAY -> NowPlaying.playPause()
                    else -> NowPlaying.next()
                }
            }
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        private const val ACTION_TAP = "com.mollydrop.app.widget.TAP"
        private const val ACTION_PREV = "com.mollydrop.app.widget.PREV"
        private const val ACTION_PLAY = "com.mollydrop.app.widget.PLAY"
        private const val ACTION_NEXT = "com.mollydrop.app.widget.NEXT"

        fun prefs(context: Context) = context.getSharedPreferences("lock_widgets", Context.MODE_PRIVATE)

        fun ids(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, LockWidget::class.java))

        /** Redraw every placed widget (settings changed, new day, …). */
        fun updateAll(context: Context) {
            runCatching {
                val m = AppWidgetManager.getInstance(context)
                ids(context).forEach { render(context, m, it) }
            }
        }

        private var lastTrackKey: String? = null

        /** Called when the playing song changes; only redraws when something visible changed. */
        fun onTrackChanged(context: Context) {
            val t = NowPlaying.track.value
            val key = t?.let { "${it.title}|${it.artist}|${it.playing}|${System.identityHashCode(it.art)}" }
            if (key == lastTrackKey) return
            lastTrackKey = key
            Store.init(context)
            if (Store.state.value.lockPicks.any { it.item == SaverItem.MUSIC }) updateAll(context)
        }

        fun setPick(context: Context, id: Int, pick: LockPick) {
            prefs(context).edit().putString("pick_$id", pick.key).apply()
        }

        /** The chosen pick if it's still ticked; otherwise the widgets share out the ticked ones in order. */
        fun pickFor(context: Context, state: AppState, id: Int): LockPick? {
            val picks = state.lockPicks.filter { p -> state.profiles.any { it.id == p.profileId } }
            if (picks.isEmpty()) return null
            val saved = prefs(context).getString("pick_$id", null)
            picks.firstOrNull { it.key == saved }?.let { return it }
            val i = ids(context).sorted().indexOf(id).coerceAtLeast(0)
            return picks[i % picks.size]
        }

        private fun pending(context: Context, action: String, id: Int): PendingIntent {
            val i = Intent(context, LockWidget::class.java).setAction(action).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            return PendingIntent.getBroadcast(context, id * 10 + action.hashCode() % 10, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        fun render(context: Context, manager: AppWidgetManager, id: Int) {
            Store.init(context)
            val state = Store.state.value
            val pick = pickFor(context, state, id)
            val views = RemoteViews(context.packageName, R.layout.widget_lock)

            // Size in px from what the launcher / lock screen reports (dp), capped to keep the bitmap small.
            val o = manager.getAppWidgetOptions(id)
            val dens = context.resources.displayMetrics.density
            val wDp = max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)).takeIf { it > 0 } ?: 320
            val hDp = max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)).takeIf { it > 0 } ?: 110
            val scale = min(dens, 900f / max(wDp, hDp))
            val p = prefs(context)

            val profile = pick?.let { state.profile(it.profileId) }
            var showControls = false
            val music = pick?.item == SaverItem.MUSIC
            val track = if (music) { NowPlaying.refresh(context); NowPlaying.track.value } else null
            if (music && track != null && profile?.saver?.music?.controls == true) showControls = true

            val controlsDp = if (showControls) 52 else 0
            val wPx = ((wDp - 16) * scale).roundToInt().coerceAtLeast(60)
            val hPx = ((hDp - 16 - controlsDp) * scale).roundToInt().coerceAtLeast(30)

            val bmp = if (pick == null || profile == null) {
                WidgetDraw.message(wPx, hPx, scale, "在 MollyDrop 的「鎖屏小工具」勾一樣")
            } else {
                val shown = state.showing(profile.id)
                WidgetDraw.item(
                    context, shown, pick.item, wPx, hPx, scale,
                    mood = p.getInt("mood_$id", 0),
                    showDay = if (shown.countdown.bar == BarMode.TOGGLE) p.getBoolean("day_$id", false) else null,
                    track = track,
                )
            }
            views.setImageViewBitmap(R.id.w_content, bmp)
            views.setViewVisibility(R.id.w_controls, if (showControls) View.VISIBLE else View.GONE)
            if (showControls) {
                views.setImageViewResource(R.id.w_play, if (track?.playing == true) R.drawable.ic_w_pause else R.drawable.ic_w_play)
                views.setOnClickPendingIntent(R.id.w_prev, pending(context, ACTION_PREV, id))
                views.setOnClickPendingIntent(R.id.w_play, pending(context, ACTION_PLAY, id))
                views.setOnClickPendingIntent(R.id.w_next, pending(context, ACTION_NEXT, id))
            }
            val tap = when (pick?.item) {
                SaverItem.STRESS, SaverItem.COUNTDOWN -> pending(context, ACTION_TAP, id)
                null -> PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                else -> null
            }
            if (tap != null) views.setOnClickPendingIntent(R.id.w_content, tap)
            manager.updateAppWidget(id, views)
        }
    }
}
