package com.mediadock.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(40), dp(28), dp(32))
        }
        layout.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 18f
        })
        layout.addView(TextView(this).apply {
            text = getString(R.string.setup_title)
            textSize = 32f
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(18))
        })
        layout.addView(TextView(this).apply {
            text = getString(R.string.setup_body)
            textSize = 17f
            setLineSpacing(dp(5).toFloat(), 1f)
        })
        layout.addView(Button(this).apply {
            text = getString(R.string.settings)
            setOnClickListener {
                try {
                    startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this@MainActivity, R.string.settings_error, Toast.LENGTH_LONG).show()
                }
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) })
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(layout)
        })
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
}
