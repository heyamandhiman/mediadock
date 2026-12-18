package com.mediadock.app

import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private lateinit var settings: DashboardSettings
    private lateinit var status: TextView
    private lateinit var palette: Palette
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = DashboardSettings(this)
        build()
    }
    override fun onResume() { super.onResume(); if (::status.isInitialized) refreshAccess() }
    private fun build() {
        palette = Palette.all[settings.theme]
        val scroll = ScrollView(this).apply { isFillViewport = true; setBackgroundColor(palette.bg); clipToPadding = false }
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(20), dp(32), dp(20), dp(32)) }
        scroll.addView(layout)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        layout.addView(body, LinearLayout.LayoutParams(-1, -2))
        layout.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ -> val width = minOf((right - left - dp(40)).coerceAtLeast(1), dp(640)); if (body.layoutParams.width != width) body.layoutParams = LinearLayout.LayoutParams(width, -2) }
        body.addView(label("M E D I A D O C K", 12f, palette.secondary))
        body.addView(label("Your music, within reach.", 32f, palette.text).apply { typeface = Typeface.create("sans-serif-light", Typeface.NORMAL); setPadding(0, dp(8), 0, dp(8)) })
        body.addView(label("A music and clock dashboard for Android phones and tablets. Use it as a charging screensaver or open it directly.", 15f, palette.secondary))
        body.addView(action("Open dashboard") { startActivity(Intent(this, DashboardActivity::class.java)) }, itemParams(16))
        body.addView(action("Open Android screensaver settings") { open(Settings.ACTION_DREAM_SETTINGS, R.string.settings_error) }, itemParams(6))
        body.addView(label("Select MediaDock and choose While charging, if supported. Let the display time out naturally. If your device has no screensaver option, use Open dashboard instead.", 14f, palette.secondary), itemParams(8))
        section(body, "Playback access")
        status = label("", 15f, palette.text)
        body.addView(status)
        body.addView(action("Manage notification access") { open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, R.string.settings_error) }, itemParams(6))
        body.addView(label("Optional. Android grants notification access to allow MediaDock to read active media sessions. MediaDock uses only media metadata and playback state, does not read notification contents or save song history, and has no internet permission. Basic media buttons and volume work without access. Some sideloaded apps need Allow restricted settings in Android App info first.", 14f, palette.secondary), itemParams(6))
        section(body, "Appearance")
        val themes = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        Palette.all.forEachIndexed { index, theme -> themes.addView(RadioButton(this).apply { id = View.generateViewId(); text = theme.title; setTextColor(palette.text); buttonTintList = ColorStateList.valueOf(palette.accent); isChecked = index == settings.theme; minimumHeight = dp(48); setOnClickListener { settings.theme = index; recreate() } }) }
        body.addView(themes)
        section(body, "Dashboard elements")
        listOf("clock" to "Clock", "date" to "Date", "battery" to "Battery and charging status", "metadata" to "Track and artist", "artwork" to "Album artwork (when available)", "progress" to "Playback progress and seeking", "volume" to "Volume controls", "brightnessControl" to "Brightness control", "shift" to "Image retention protection (subtle movement)").forEach { (key, title) -> addSwitch(body, key, title) }
        section(body, "Brightness and night mode")
        addSwitch(body, "night", "Automatic night mode · 10 PM – 7 AM")
        addBrightness(body, "Daytime brightness", settings.brightness) { settings.brightness = it }
        addBrightness(body, "Night brightness", settings.nightBrightness) { settings.nightBrightness = it }
        body.addView(label("Brightness applies to the dashboard window only; device restrictions may affect dimming. Settings take effect the next time the dashboard opens.", 14f, palette.secondary), itemParams(8))
        body.addView(label("MediaDock v0.2.0 · Offline · Android 10+", 12f, palette.secondary), itemParams(24))
        setContentView(scroll)
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            scroll.setOnApplyWindowInsetsListener { view, insets -> val safe = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout()); view.setPadding(safe.left, safe.top, safe.right, safe.bottom); insets }
            scroll.requestApplyInsets()
        }
        refreshAccess()
    }
    private fun refreshAccess() { val granted = getSystemService(NotificationManager::class.java)?.isNotificationListenerAccessGranted(ComponentName(this, MediaAccessService::class.java)) == true; status.text = if (granted) "Enabled · Rich media controls available" else "Not enabled · Basic controls available" }
    private fun label(value: String, size: Float, color: Int) = TextView(this).apply { text = value; textSize = size; setTextColor(color); setLineSpacing(dp(2).toFloat(), 1f) }
    private fun action(value: String, callback: () -> Unit) = Button(this).apply { text = value; isAllCaps = false; textSize = 15f; setTextColor(palette.text); minimumHeight = dp(48); background = GradientDrawable().apply { setColor(palette.card); cornerRadius = dp(16).toFloat() }; setOnClickListener { callback() } }
    private fun section(body: LinearLayout, value: String) { body.addView(label(value, 20f, palette.text).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }, itemParams(24)) }
    private fun itemParams(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun addSwitch(body: LinearLayout, key: String, value: String) { body.addView(Switch(this).apply { text = value; textSize = 15f; setTextColor(palette.text); minHeight = dp(48); isChecked = settings.enabled(key); setOnCheckedChangeListener { _, enabled -> settings.set(key, enabled) } }, itemParams(2)) }
    private fun addBrightness(body: LinearLayout, name: String, initial: Int, onChange: (Int) -> Unit) { val text = label("$name · $initial%", 14f, palette.secondary); body.addView(text, itemParams(12)); body.addView(SeekBar(this).apply { contentDescription = name; max = 100; min = 5; progress = initial; progressTintList = ColorStateList.valueOf(palette.accent); thumbTintList = ColorStateList.valueOf(palette.accent); setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onStartTrackingTouch(bar: SeekBar) {}; override fun onStopTrackingTouch(bar: SeekBar) {}; override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) { if (fromUser) { onChange(progress); text.text = "$name · $progress%" } } }) }, LinearLayout.LayoutParams(-1, dp(48))) }
    private fun open(action: String, error: Int) { try { startActivity(Intent(action)) } catch (_: ActivityNotFoundException) { Toast.makeText(this, error, Toast.LENGTH_LONG).show() } catch (_: SecurityException) { Toast.makeText(this, error, Toast.LENGTH_LONG).show() } }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
