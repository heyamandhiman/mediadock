package com.mediadock.app

import android.content.res.Configuration
import android.service.dreams.DreamService

class MediaDreamService : DreamService() {
    private var dashboard: DashboardView? = null
    private var dreaming = false
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        setInteractive(true)
        setFullscreen(true)
        setScreenBright(false)
        createDashboard()
    }
    private fun createDashboard() {
        dashboard?.stop()
        dashboard = DashboardView(this, { finish() }) { value ->
            window?.let { w -> val attrs = w.attributes; if (attrs.screenBrightness != value) { attrs.screenBrightness = value; w.attributes = attrs } }
        }.also { setContentView(it) }
        if (dreaming) dashboard?.start()
    }
    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig); if (dashboard != null) createDashboard() }
    override fun onDreamingStarted() { super.onDreamingStarted(); dreaming = true; dashboard?.start() }
    override fun onDreamingStopped() { dreaming = false; dashboard?.stop(); super.onDreamingStopped() }
    override fun onDetachedFromWindow() { dreaming = false; dashboard?.stop(); dashboard = null; super.onDetachedFromWindow() }
}
