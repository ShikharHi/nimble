package com.personalai.app.core

import android.graphics.Color
import android.view.View
import android.view.Window

object ThemeManager {
    @JvmStatic fun palette(light: Boolean): Palette = if (light) Palette(
        Color.rgb(255,255,255), Color.rgb(247,247,248), Color.rgb(244,244,245),
        Color.rgb(226,226,228), Color.rgb(244,244,245), Color.rgb(20,20,20),
        Color.rgb(105,105,105), Color.rgb(25,25,25)
    ) else Palette(
        Color.rgb(33,33,33), Color.rgb(42,42,42), Color.rgb(48,48,48),
        Color.rgb(66,66,66), Color.rgb(48,48,48), Color.rgb(236,236,236),
        Color.rgb(171,171,171), Color.rgb(236,236,236)
    )

    @JvmStatic fun applySystemBars(window: Window, light: Boolean, background: Int) {
        window.statusBarColor = background
        window.navigationBarColor = background
        window.decorView.systemUiVisibility = if (light)
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0
    }

    class Palette(
        @JvmField val background: Int,
        @JvmField val surface: Int,
        @JvmField val surfaceHigh: Int,
        @JvmField val border: Int,
        @JvmField val userBubble: Int,
        @JvmField val text: Int,
        @JvmField val muted: Int,
        @JvmField val accent: Int
    )
}
