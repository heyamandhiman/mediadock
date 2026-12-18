package com.mediadock.app

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.dreams.DreamService
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

class MediaDreamService : DreamService() {
    private val audio by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val handler = Handler(Looper.getMainLooper())
    private var slider: SeekBar? = null
    private var volumeLabel: TextView? = null
    private var muteButton: ImageButton? = null
    private var dragging = false
    private var lastAudibleVolume = 1
    private val panelBackground = Color.rgb(12, 13, 16)
    private val foregroundColor = Color.rgb(232, 234, 240)
    private val mutedText = Color.rgb(160, 165, 176)
    private val accent = Color.rgb(221, 230, 244)
    private val update = object : Runnable {
        override fun run() {
            refreshVolume()
            handler.postDelayed(this, 500L)
        }
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        setInteractive(true)
        setFullscreen(true)
        setScreenBright(false)
        setContentView(createPanel())
        refreshVolume()
    }
    override fun onDreamingStarted() {
        super.onDreamingStarted()
        handler.removeCallbacks(update)
        handler.post(update)
    }
    override fun onDreamingStopped() {
        handler.removeCallbacks(update)
        super.onDreamingStopped()
    }
    override fun onDetachedFromWindow() {
        handler.removeCallbacks(update)
        slider = null
        volumeLabel = null
        muteButton = null
        dragging = false
        super.onDetachedFromWindow()
    }
    private fun createPanel(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(panelBackground)
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        root.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        root.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            val available = (right - left - dp(24)).coerceAtLeast(1)
            val width = minOf(available, dp(560))
            if (panel.layoutParams.width != width) {
                panel.layoutParams = FrameLayout.LayoutParams(width, -2, Gravity.CENTER)
            }
        }
        panel.addView(TextClock(this).apply {
            textSize = 46f
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setTextColor(foregroundColor)
            gravity = Gravity.CENTER
            format12Hour = "h:mm a"
            format24Hour = "HH:mm"
        })
        panel.addView(TextView(this).apply {
            text = getString(R.string.media_controls)
            textSize = 12f
            letterSpacing = 0.18f
            setTextColor(mutedText)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(24) })
        val playback = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        panel.addView(playback, LinearLayout.LayoutParams(-1, -2))
        playback.addView(iconButton(R.drawable.ic_previous, R.string.previous, 68, false) {
            mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }, LinearLayout.LayoutParams(dp(68), dp(68)))
        playback.addView(iconButton(R.drawable.ic_toggle, R.string.toggle_playback, 84, true) {
            mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }, LinearLayout.LayoutParams(dp(84), dp(84)).apply {
            marginStart = dp(12)
            marginEnd = dp(12)
        })
        playback.addView(iconButton(R.drawable.ic_next, R.string.next, 68, false) {
            mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }, LinearLayout.LayoutParams(dp(68), dp(68)))
        val volumeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        panel.addView(volumeRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22) })
        muteButton = iconButton(R.drawable.ic_volume, R.string.mute, 48, false) { toggleMute() }
        volumeRow.addView(muteButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        slider = SeekBar(this).apply {
            max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            min = audio.getStreamMinVolume(AudioManager.STREAM_MUSIC)
            contentDescription = getString(R.string.volume)
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            progressBackgroundTintList = ColorStateList.valueOf(Color.rgb(55, 59, 67))
            isEnabled = !audio.isVolumeFixed
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(seekBar: SeekBar) { dragging = true }
                override fun onStopTrackingTouch(seekBar: SeekBar) {
                    dragging = false
                    refreshVolume()
                }
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        changeVolume(progress)
                        displayVolume(progress, seekBar.max)
                    }
                }
            })
        }
        volumeRow.addView(slider, LinearLayout.LayoutParams(0, dp(48), 1f))
        volumeLabel = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setTextColor(mutedText)
        }
        volumeRow.addView(volumeLabel, LinearLayout.LayoutParams(dp(58), dp(48)))
        panel.addView(TextView(this).apply {
            text = getString(R.string.exit)
            textSize = 14f
            setTextColor(mutedText)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(12), dp(16), dp(12))
            minimumHeight = dp(48)
            isFocusable = true
            background = ripple(Color.TRANSPARENT, 24)
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) })
        return root
    }
    private fun iconButton(icon: Int, label: Int, size: Int, primary: Boolean, action: () -> Unit): ImageButton {
        return ImageButton(this).apply {
            setImageResource(icon)
            contentDescription = getString(label)
            background = ripple(if (primary) accent else Color.rgb(30, 32, 38), size / 2)
            val inset = dp(if (size > 50) 19 else 12)
            setPadding(inset, inset, inset, inset)
            scaleType = ImageView.ScaleType.FIT_CENTER
            isFocusable = true
            setOnClickListener { action() }
        }
    }
    private fun ripple(fill: Int, corner: Int): RippleDrawable {
        val shape = GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(corner).toFloat()
        }
        val mask = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = dp(corner).toFloat()
        }
        return RippleDrawable(ColorStateList.valueOf(0x33888888), shape, mask)
    }
    private fun mediaKey(code: Int) {
        try {
            val now = SystemClock.uptimeMillis()
            audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0))
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.media_error, Toast.LENGTH_SHORT).show()
        }
    }
    private fun changeVolume(value: Int) {
        if (audio.isVolumeFixed) return
        try {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.volume_error, Toast.LENGTH_SHORT).show()
        }
    }
    private fun toggleMute() {
        if (audio.isVolumeFixed) {
            Toast.makeText(this, R.string.volume_error, Toast.LENGTH_SHORT).show()
            return
        }
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        try {
            if (audio.isStreamMute(AudioManager.STREAM_MUSIC) || current == 0) {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
                if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                    changeVolume(lastAudibleVolume.coerceIn(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)))
                }
            } else {
                lastAudibleVolume = current
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            }
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.volume_error, Toast.LENGTH_SHORT).show()
        }
        refreshVolume()
    }
    private fun refreshVolume() {
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val isMuted = audio.isStreamMute(AudioManager.STREAM_MUSIC) || current == 0
        if (!isMuted && current > 0) lastAudibleVolume = current
        if (!dragging) {
            slider?.max = max
            slider?.progress = if (isMuted) 0 else current
            displayVolume(if (isMuted) 0 else current, max)
        }
        muteButton?.setImageResource(if (isMuted) R.drawable.ic_muted else R.drawable.ic_volume)
        muteButton?.isEnabled = !audio.isVolumeFixed
        slider?.isEnabled = !audio.isVolumeFixed
    }
    private fun displayVolume(current: Int, max: Int) {
        val percent = if (max > 0) (current * 100.0 / max).roundToInt() else 0
        volumeLabel?.text = getString(R.string.volume_percent, percent)
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
}
