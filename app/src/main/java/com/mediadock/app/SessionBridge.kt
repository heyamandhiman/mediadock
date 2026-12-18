package com.mediadock.app

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.SystemClock
import android.view.KeyEvent

internal class SessionBridge(private val context: Context, private val handler: Handler, private val changed: () -> Unit) {
    private val manager = requireNotNull(context.getSystemService(MediaSessionManager::class.java))
    private val component = ComponentName(context, MediaAccessService::class.java)
    private var controller: MediaController? = null
    private var listening = false
    private var sessions: List<MediaController> = emptyList()
    var metadata: MediaMetadata? = null
        private set
    var state: PlaybackState? = null
        private set
    val hasAccess: Boolean get() = context.getSystemService(NotificationManager::class.java)?.isNotificationListenerAccessGranted(component) == true
    val hasSession: Boolean get() = controller != null
    val isPlaying: Boolean get() = state?.state in listOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_FAST_FORWARDING, PlaybackState.STATE_REWINDING, PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING)
    val duration: Long get() = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
    val canSeek: Boolean get() = duration > 0L && state?.let { it.actions and PlaybackState.ACTION_SEEK_TO != 0L } == true
    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(value: MediaMetadata?) { metadata = value; changed() }
        override fun onPlaybackStateChanged(value: PlaybackState?) { state = value; changed() }
        override fun onSessionDestroyed() { detach(); refresh(); changed() }
    }
    private val listener = MediaSessionManager.OnActiveSessionsChangedListener { items ->
        sessions = items.orEmpty()
        select()
    }
    fun refresh() {
        if (!hasAccess) { stop(); return }
        try {
            if (!listening) {
                manager.addOnActiveSessionsChangedListener(listener, component, handler)
                listening = true
            }
            sessions = manager.getActiveSessions(component)
            select()
        } catch (_: SecurityException) { stop() }
    }
    private fun rank(item: MediaController): Int = when (item.playbackState?.state) {
        PlaybackState.STATE_PLAYING, PlaybackState.STATE_FAST_FORWARDING, PlaybackState.STATE_REWINDING -> 3
        PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING -> 2
        PlaybackState.STATE_PAUSED -> 1
        else -> 0
    }
    private fun select() {
        val best = sessions.maxByOrNull { rank(it) * 2 + if (it.sessionToken == controller?.sessionToken) 1 else 0 }
        if (best?.sessionToken == controller?.sessionToken) {
            if (best != null) {
                val latest = best.playbackState
                if (latest != state) { state = latest; changed() }
            }
            return
        }
        detach()
        controller = best
        metadata = best?.metadata
        state = best?.playbackState
        best?.registerCallback(callback, handler)
        changed()
    }
    private fun detach() {
        controller?.unregisterCallback(callback)
        controller = null
        metadata = null
        state = null
    }
    fun stop() {
        val notify = controller != null || listening
        if (listening) manager.removeOnActiveSessionsChangedListener(listener)
        listening = false
        sessions = emptyList()
        detach()
        if (notify) changed()
    }
    fun position(): Long {
        val current = state ?: return 0L
        val base = current.position.coerceAtLeast(0L)
        val moving = current.state in listOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_FAST_FORWARDING, PlaybackState.STATE_REWINDING)
        val elapsed = if (moving && current.lastPositionUpdateTime > 0) (SystemClock.elapsedRealtime() - current.lastPositionUpdateTime).coerceAtLeast(0L) else 0L
        val result = (base + elapsed * current.playbackSpeed).toLong().coerceAtLeast(0L)
        return if (duration > 0) result.coerceAtMost(duration) else result
    }
    fun seek(position: Long) {
        if (canSeek) controller?.transportControls?.seekTo(position.coerceIn(0L, duration))
    }
    fun command(key: Int): Boolean {
        val target = controller ?: return false
        val actions = state?.actions ?: 0L
        val controls = target.transportControls
        when {
            key == KeyEvent.KEYCODE_MEDIA_PREVIOUS && actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L -> controls.skipToPrevious()
            key == KeyEvent.KEYCODE_MEDIA_NEXT && actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L -> controls.skipToNext()
            key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && isPlaying && actions and PlaybackState.ACTION_PAUSE != 0L -> controls.pause()
            key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && !isPlaying && actions and PlaybackState.ACTION_PLAY != 0L -> controls.play()
            else -> {
                val now = SystemClock.uptimeMillis()
                val down = target.dispatchMediaButtonEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, key, 0))
                val up = target.dispatchMediaButtonEvent(KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, key, 0))
                return down || up
            }
        }
        return true
    }
    fun artwork(): Bitmap? {
        val data = metadata ?: return null
        val bitmap = data.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: data.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: data.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON) ?: return null
        val max = maxOf(bitmap.width, bitmap.height)
        return if (max > 320) Bitmap.createScaledBitmap(bitmap, (bitmap.width * 320L / max).toInt().coerceAtLeast(1), (bitmap.height * 320L / max).toInt().coerceAtLeast(1), true) else bitmap
    }
}
