package com.mediadock.app

import android.content.Context
import android.graphics.Color

internal data class Palette(val title: String, val bg: Int, val end: Int, val card: Int, val text: Int, val secondary: Int, val accent: Int, val track: Int) {
    companion object {
        private fun c(hex: String) = Color.parseColor(hex)
        val all = listOf(
            Palette("Midnight Glass", c("#0A0C13"), c("#171C2A"), c("#202634"), c("#F3F5FA"), c("#AAB4C5"), c("#E3EBFF"), c("#495164")),
            Palette("Champagne", c("#16110E"), c("#32251D"), c("#3A2E26"), c("#FFF1D9"), c("#CEB99D"), c("#EBCBA0"), c("#695440")),
            Palette("Deep Ocean", c("#07151E"), c("#103343"), c("#173847"), c("#E3F6FF"), c("#9FBDCB"), c("#B8E5F5"), c("#3D6170")),
            Palette("Pure Night", c("#050505"), c("#101010"), c("#161616"), c("#C9C9C9"), c("#929292"), c("#B5B5B5"), c("#383838"))
        )
    }
}

internal class DashboardSettings(context: Context) {
    private val prefs = context.getSharedPreferences("dashboard", Context.MODE_PRIVATE)
    fun enabled(key: String, default: Boolean = true) = prefs.getBoolean(key, default)
    fun set(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    var theme: Int
        get() = prefs.getInt("theme", 0).coerceIn(0, Palette.all.lastIndex)
        set(value) { prefs.edit().putInt("theme", value).apply() }
    var brightness: Int
        get() = prefs.getInt("brightness", 35).coerceIn(5, 100)
        set(value) { prefs.edit().putInt("brightness", value.coerceIn(5, 100)).apply() }
    var nightBrightness: Int
        get() = prefs.getInt("nightBrightness", 12).coerceIn(5, 100)
        set(value) { prefs.edit().putInt("nightBrightness", value.coerceIn(5, 100)).apply() }
}
