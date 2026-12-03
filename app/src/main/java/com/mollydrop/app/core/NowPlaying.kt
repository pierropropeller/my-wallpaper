package com.mollydrop.app.core

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Only here so Android lets us read the phone's media sessions (通知存取權). We ignore the notifications themselves. */
class MusicListener : NotificationListenerService() {
    override fun onListenerConnected() { NowPlaying.refresh(this) }
}

data class Track(val title: String, val artist: String, val art: Bitmap?, val playing: Boolean)

/** What the phone is playing right now, read from other apps' media sessions. */
object NowPlaying {
    private val _track = MutableStateFlow<Track?>(null)
    val track: StateFlow<Track?> = _track.asStateFlow()

    private var manager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private var appContext: Context? = null
    private val main = Handler(Looper.getMainLooper())

    fun hasAccess(context: Context): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list.orEmpty()) }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            // Another app may have started playing: re-pick the playing session.
            manager?.let { m -> runCatching { pick(m.getActiveSessions(component())) } } ?: publish()
        }
        override fun onSessionDestroyed() { controller = null; refreshNow() }
    }

    private fun component() = ComponentName(appContext!!, MusicListener::class.java)

    /** Starts listening (safe to call often). Does nothing until 通知存取權 is on. */
    fun refresh(context: Context) {
        appContext = context.applicationContext
        if (!hasAccess(context)) { _track.value = null; return }
        val m = manager ?: (context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager).also { mgr ->
            runCatching { mgr.addOnActiveSessionsChangedListener(sessionsChanged, component(), main) }.onFailure { return }
            manager = mgr
        }
        refreshNow(m)
    }

    private fun refreshNow(m: MediaSessionManager? = manager) {
        m ?: return
        runCatching { pick(m.getActiveSessions(component())) }.onFailure { _track.value = null }
    }

    private fun isPlaying(c: MediaController) = c.playbackState?.state == PlaybackState.STATE_PLAYING

    private fun pick(list: List<MediaController>) {
        val best = list.firstOrNull { isPlaying(it) } ?: list.firstOrNull()
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = best
            best?.registerCallback(callback, main)
        }
        publish()
    }

    private fun publish() {
        val c = controller
        val md = c?.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
        _track.value = if (c == null || title == null) null else Track(
            title = title,
            artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART),
            playing = isPlaying(c),
        )
        appContext?.let { com.mollydrop.app.widget.LockWidget.onTrackChanged(it) }
    }

    fun playPause() {
        val c = controller ?: return
        if (isPlaying(c)) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }
}
