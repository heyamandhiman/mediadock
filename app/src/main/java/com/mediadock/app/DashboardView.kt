package com.mediadock.app

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.media.MediaMetadata
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.text.format.DateFormat
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextClock
import android.widget.TextView
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

internal class DashboardView(context: Context, private val exit: () -> Unit, private val setBrightness: (Float) -> Unit) : FrameLayout(context) {
    private val settings = DashboardSettings(context)
    private val palette = Palette.all[settings.theme]
    private val audio = requireNotNull(context.getSystemService(AudioManager::class.java))
    private val handler = Handler(Looper.getMainLooper())
    private val session = SessionBridge(context, handler) { renderSession() }
    private lateinit var content: LinearLayout
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var artwork: ImageView
    private lateinit var metadataRow: LinearLayout
    private lateinit var timeline: LinearLayout
    private lateinit var progress: SeekBar
    private lateinit var elapsed: TextView
    private lateinit var remaining: TextView
    private lateinit var play: ImageButton
    private lateinit var volume: SeekBar
    private lateinit var volumeText: TextView
    private lateinit var mute: ImageButton
    private lateinit var brightness: SeekBar
    private lateinit var brightnessText: TextView
    private lateinit var battery: TextView
    private var seeking = false
    private var adjustingVolume = false
    private var adjustingBrightness = false
    private var lastVolume = 1
    private var running = false
    private var ticks = 0
    private var shownMetadata: MediaMetadata? = null
    private var shownSession = false
    private var seekPreviewUntil = 0L
    private var seekPreviewPosition = 0L
    private var night = false
    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            if (ticks % 10 == 0) session.refresh()
            if (ticks % 10 == 0) refreshBattery()
            refreshProgress()
            refreshVolume()
            if (ticks % 10 == 0) refreshBrightness()
            if (ticks % 150 == 0 && settings.enabled("shift")) shift(ticks / 150)
            ticks++
            handler.postDelayed(this, 400L)
        }
    }
    init {
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(palette.bg, palette.end))
        val wide = resources.configuration.screenWidthDp >= 680 || (resources.configuration.screenWidthDp >= 560 && resources.configuration.screenWidthDp > resources.configuration.screenHeightDp)
        val scroll = ScrollView(context).apply {
            isFillViewport = true
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        addView(scroll, LayoutParams(-1, -1))
        val outer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        scroll.addView(outer, FrameLayout.LayoutParams(-1, -2))
        content = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; clipChildren = false; clipToPadding = false }
        outer.addView(content, LinearLayout.LayoutParams(-1, -2))
        outer.addOnLayoutChangeListener { _, l, _, r, _, _, _, _, _ ->
            val w = minOf((r - l - dp(16)).coerceAtLeast(1), dp(if (wide) 960 else 480))
            if (content.layoutParams.width != w) content.layoutParams = LinearLayout.LayoutParams(w, -2)
        }
        val status = horizontal()
        val brand = text("M E D I A D O C K", 11f, palette.secondary).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
        status.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        battery = text("", 13f, palette.secondary).apply { gravity = Gravity.END; visibility = if (settings.enabled("battery")) VISIBLE else GONE }
        status.addView(battery)
        content.addView(status, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        val body = LinearLayout(context).apply { orientation = if (wide && settings.enabled("clock")) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; isBaselineAligned = false }
        content.addView(body, LinearLayout.LayoutParams(-1, -2))
        val clockPanel = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(4), dp(8), dp(4), dp(8)) }
        if (settings.enabled("clock")) {
            body.addView(clockPanel, if (wide) LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(16) } else LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            clockPanel.addView(TextClock(context).apply {
                textSize = if (wide) 64f else 62f
                typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
                setTextColor(palette.text)
                gravity = Gravity.CENTER
                format12Hour = "h:mm a"
                format24Hour = "HH:mm"
                maxLines = 1
                setAutoSizeTextTypeUniformWithConfiguration(24, if (wide) 68 else 62, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            }, LinearLayout.LayoutParams(-1, dp(if (wide) 92 else 80)))
            if (settings.enabled("date")) clockPanel.addView(TextClock(context).apply {
                val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEE MMM d")
                format12Hour = pattern
                format24Hour = pattern
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(palette.secondary)
            })
        } else if (settings.enabled("date")) {
            body.addView(TextClock(context).apply { val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEE MMM d"); format12Hour = pattern; format24Hour = pattern; setTextColor(palette.secondary); textSize = 15f; gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }
        val card = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; background = rounded(palette.card, 28, 0x22FFFFFF); setPadding(dp(16), dp(14), dp(16), dp(10)); elevation = dp(3).toFloat() }
        body.addView(card, if (wide && settings.enabled("clock")) LinearLayout.LayoutParams(0, -2, 1.35f) else LinearLayout.LayoutParams(-1, -2))
        metadataRow = horizontal()
        card.addView(metadataRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        artwork = ImageView(context).apply { background = rounded(palette.track, 12); clipToOutline = true; scaleType = ImageView.ScaleType.CENTER_CROP; contentDescription = "Album artwork"; setImageResource(R.drawable.ic_music) }
        metadataRow.addView(artwork, LinearLayout.LayoutParams(dp(56), dp(56)).apply { marginEnd = dp(12) })
        val names = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        metadataRow.addView(names, LinearLayout.LayoutParams(0, -2, 1f))
        title = text("Media controls", 20f, palette.text).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        artist = text("", 13f, palette.secondary).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
        names.addView(title)
        names.addView(artist)
        timeline = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        card.addView(timeline, LinearLayout.LayoutParams(-1, -2))
        progress = slider("Playback position", 1000, 0)
        timeline.addView(progress, LinearLayout.LayoutParams(-1, dp(36)))
        val times = horizontal()
        elapsed = text("0:00", 12f, palette.secondary)
        remaining = text("−0:00", 12f, palette.secondary).apply { gravity = Gravity.END }
        times.addView(elapsed, LinearLayout.LayoutParams(0, -2, 1f))
        times.addView(remaining)
        timeline.addView(times)
        progress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(bar: SeekBar) { seeking = true }
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) { if (fromUser && session.canSeek) { val p = session.duration * value / 1000L; displayTime(p); if (!seeking) submitSeek(p) } }
            override fun onStopTrackingTouch(bar: SeekBar) { if (session.canSeek) submitSeek(session.duration * bar.progress / 1000L); seeking = false }
        })
        val buttons = horizontal().apply { gravity = Gravity.CENTER }
        card.addView(buttons, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        buttons.addView(button(R.drawable.ic_previous, "Previous track", 52, false) { command(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }, LinearLayout.LayoutParams(dp(52), dp(52)))
        play = button(R.drawable.ic_toggle, "Play or pause", 68, true) { command(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        buttons.addView(play, LinearLayout.LayoutParams(dp(68), dp(68)).apply { marginStart = dp(12); marginEnd = dp(12) })
        buttons.addView(button(R.drawable.ic_next, "Next track", 52, false) { command(KeyEvent.KEYCODE_MEDIA_NEXT) }, LinearLayout.LayoutParams(dp(52), dp(52)))
        val audioRow = horizontal().apply { visibility = if (settings.enabled("volume")) VISIBLE else GONE }
        card.addView(audioRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        mute = button(R.drawable.ic_volume, "Mute or unmute", 44, false) { toggleMute() }
        audioRow.addView(mute, LinearLayout.LayoutParams(dp(44), dp(44)))
        volume = slider("Media volume", audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), 0).apply { min = audio.getStreamMinVolume(AudioManager.STREAM_MUSIC) }
        audioRow.addView(volume, LinearLayout.LayoutParams(0, dp(48), 1f))
        volumeText = text("", 12f, palette.secondary).apply { gravity = Gravity.END }
        audioRow.addView(volumeText, LinearLayout.LayoutParams(dp(44), -2))
        volume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(bar: SeekBar) { adjustingVolume = true }
            override fun onStopTrackingTouch(bar: SeekBar) { adjustingVolume = false; refreshVolume() }
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) { if (fromUser) { changeVolume(value); volumeText.text = percent(value, bar.max) } }
        })
        val footer = horizontal().apply { gravity = Gravity.CENTER_VERTICAL }
        content.addView(footer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        val brightnessRow = horizontal().apply { visibility = if (settings.enabled("brightnessControl")) VISIBLE else GONE }
        footer.addView(brightnessRow, LinearLayout.LayoutParams(0, -2, 1f))
        val sun = ImageView(context).apply { setImageResource(R.drawable.ic_sun); setColorFilter(palette.secondary); contentDescription = "Brightness" }
        brightnessRow.addView(sun, LinearLayout.LayoutParams(dp(20), dp(20)))
        brightness = slider("Screen brightness", 100, settings.brightness).apply { min = 5 }
        brightnessRow.addView(brightness, LinearLayout.LayoutParams(0, dp(48), 1f))
        brightnessText = text("", 12f, palette.secondary).apply { gravity = Gravity.END }
        brightnessRow.addView(brightnessText, LinearLayout.LayoutParams(dp(42), -2))
        brightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(bar: SeekBar) { adjustingBrightness = true }
            override fun onStopTrackingTouch(bar: SeekBar) { adjustingBrightness = false; refreshBrightness() }
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) { if (fromUser) { if (night) settings.nightBrightness = value else settings.brightness = value; setBrightness(value / 100f); brightnessText.text = "$value%" } }
        })
        footer.addView(View(context), LinearLayout.LayoutParams(dp(8), 1))
        footer.addView(button(R.drawable.ic_exit, "Exit dashboard", 48, false, exit), LinearLayout.LayoutParams(dp(48), dp(48)))
        renderSession()
        refreshVolume()
        refreshBattery()
        refreshBrightness()
    }
    fun start() { if (running) return; running = true; ticks = 0; session.refresh(); handler.post(tick) }
    fun stop() { running = false; handler.removeCallbacks(tick); session.stop() }
    private fun horizontal() = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun text(value: String, size: Float, color: Int) = TextView(context).apply { text = value; textSize = size; setTextColor(color) }
    private fun rounded(color: Int, radius: Int, stroke: Int = Color.TRANSPARENT) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke) }
    private fun button(icon: Int, label: String, size: Int, primary: Boolean, action: () -> Unit) = ImageButton(context).apply {
        setImageResource(icon)
        contentDescription = label
        setColorFilter(if (primary) palette.bg else palette.text)
        background = RippleDrawable(ColorStateList.valueOf(0x33888888), rounded(if (primary) palette.accent else Color.TRANSPARENT, size / 2), rounded(Color.WHITE, size / 2))
        val inset = dp(if (primary) 20 else 12)
        setPadding(inset, inset, inset, inset)
        scaleType = ImageView.ScaleType.FIT_CENTER
        isFocusable = true
        setOnClickListener { action() }
    }
    private fun slider(label: String, maximum: Int, value: Int) = SeekBar(context).apply { contentDescription = label; max = maximum; progress = value; progressTintList = ColorStateList.valueOf(palette.accent); thumbTintList = ColorStateList.valueOf(palette.accent); progressBackgroundTintList = ColorStateList.valueOf(palette.track); splitTrack = false }
    private fun renderSession() {
        if (!::title.isInitialized || !::play.isInitialized) return
        val data = session.metadata
        val showInfo = settings.enabled("metadata")
        metadataRow.visibility = if (showInfo) VISIBLE else GONE
        val track = data?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: data?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val performer = data?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: data?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: data?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
        title.text = track?.takeIf { it.isNotBlank() } ?: if (session.hasSession) "Now playing" else "Media controls"
        artist.text = performer?.takeIf { it.isNotBlank() } ?: if (!session.hasAccess) "Enable notification access for track details" else if (!session.hasSession) "Start music in your preferred app" else ""
        artist.visibility = if (artist.text.isEmpty()) GONE else VISIBLE
        artwork.visibility = if (settings.enabled("artwork") && showInfo) VISIBLE else GONE
        if (data !== shownMetadata || session.hasSession != shownSession) {
            seekPreviewUntil = 0L
            shownMetadata = data
            shownSession = session.hasSession
            val art = if (settings.enabled("artwork") && showInfo) session.artwork() else null
            if (art != null) { artwork.clearColorFilter(); artwork.setImageBitmap(art); artwork.scaleType = ImageView.ScaleType.CENTER_CROP } else { artwork.setImageResource(R.drawable.ic_music); artwork.setColorFilter(palette.secondary); artwork.scaleType = ImageView.ScaleType.CENTER_INSIDE }
        }
        val known = session.state != null && session.hasSession
        play.setImageResource(if (!known) R.drawable.ic_toggle else if (session.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        play.contentDescription = if (!known) "Play or pause" else if (session.isPlaying) "Pause" else "Play"
        timeline.visibility = if (settings.enabled("progress") && session.hasSession && session.duration > 0L) VISIBLE else GONE
        progress.isEnabled = session.canSeek
        refreshProgress()
    }
    private fun submitSeek(position: Long) { seekPreviewPosition = position; seekPreviewUntil = SystemClock.elapsedRealtime() + 1000L; session.seek(position); displayTime(position) }
    private fun refreshProgress() { if (seeking || timeline.visibility != VISIBLE) return; val pos = if (SystemClock.elapsedRealtime() < seekPreviewUntil) seekPreviewPosition else session.position(); progress.progress = if (session.duration > 0) (pos.toDouble() / session.duration * 1000).toInt().coerceIn(0, 1000) else 0; displayTime(pos) }
    private fun displayTime(pos: Long) { elapsed.text = time(pos); remaining.text = "−${time((session.duration - pos).coerceAtLeast(0L))}" }
    private fun time(ms: Long): String { val s = ms.coerceAtLeast(0) / 1000; return if (s >= 3600) String.format(Locale.getDefault(), "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format(Locale.getDefault(), "%d:%02d", s / 60, s % 60) }
    private fun command(code: Int) { try { if (!session.command(code)) { val now = SystemClock.uptimeMillis(); audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0)); audio.dispatchMediaKeyEvent(KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0)) } } catch (_: SecurityException) { android.widget.Toast.makeText(context, R.string.media_error, android.widget.Toast.LENGTH_SHORT).show() } }
    private fun changeVolume(value: Int) { if (!audio.isVolumeFixed) try { audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0) } catch (_: SecurityException) {} }
    private fun toggleMute() { if (audio.isVolumeFixed) return; val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC); try { if (audio.isStreamMute(AudioManager.STREAM_MUSIC) || current == 0) { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0); if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) changeVolume(lastVolume.coerceIn(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1))) } else { lastVolume = current; audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0) } } catch (_: SecurityException) {}; refreshVolume() }
    private fun refreshVolume() { val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC); val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC); val muted = audio.isStreamMute(AudioManager.STREAM_MUSIC) || current == 0; if (!muted) lastVolume = current; if (!adjustingVolume) { volume.max = max; volume.progress = if (muted) 0 else current; volumeText.text = percent(if (muted) 0 else current, max) }; mute.setImageResource(if (muted) R.drawable.ic_muted else R.drawable.ic_volume); mute.isEnabled = !audio.isVolumeFixed; volume.isEnabled = !audio.isVolumeFixed }
    private fun percent(value: Int, max: Int) = "${if (max > 0) (value * 100.0 / max).roundToInt() else 0}%"
    private fun refreshBattery() { if (battery.visibility != VISIBLE) return; val data = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return; val level = data.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val scale = data.getIntExtra(BatteryManager.EXTRA_SCALE, -1); val status = data.getIntExtra(BatteryManager.EXTRA_STATUS, -1); if (level >= 0 && scale > 0) battery.text = "${if (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL) "⚡ " else ""}${percent(level, scale)}" }
    private fun refreshBrightness() { if (adjustingBrightness) return; val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); night = settings.enabled("night") && (hour >= 22 || hour < 7); val value = if (night) settings.nightBrightness else settings.brightness; brightness.progress = value; brightnessText.text = "$value%"; setBrightness(value / 100f) }
    private fun shift(step: Int) { val points = arrayOf(0 to 0, 5 to -5, -5 to 4, 4 to 5, -4 to -5); val point = points[step % points.size]; content.translationX = dp(point.first).toFloat(); content.translationY = dp(point.second).toFloat() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
}
