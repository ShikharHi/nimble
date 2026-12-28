package com.personalai.app.core;

import android.graphics.Color;
import android.view.View;
import android.view.Window;

/** Central source of the app's light and dark palettes and system-bar appearance. */
public final class ThemeManager {
    private ThemeManager() {}

    public static Palette palette(boolean light) {
        if (light) {
            return new Palette(
                    Color.rgb(255, 255, 255),
                    Color.rgb(247, 247, 248),
                    Color.rgb(244, 244, 245),
                    Color.rgb(226, 226, 228),
                    Color.rgb(244, 244, 245),
                    Color.rgb(20, 20, 20),
                    Color.rgb(105, 105, 105),
                    Color.rgb(25, 25, 25));
        }
        return new Palette(
                Color.rgb(33, 33, 33),
                Color.rgb(42, 42, 42),
                Color.rgb(48, 48, 48),
                Color.rgb(66, 66, 66),
                Color.rgb(48, 48, 48),
                Color.rgb(236, 236, 236),
                Color.rgb(171, 171, 171),
                Color.rgb(236, 236, 236));
    }

    public static void applySystemBars(Window window, boolean light, int background) {
        window.setStatusBarColor(background);
        window.setNavigationBarColor(background);
        window.getDecorView().setSystemUiVisibility(light
                ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
    }

    public static final class Palette {
        public final int background;
        public final int surface;
        public final int surfaceHigh;
        public final int border;
        public final int userBubble;
        public final int text;
        public final int muted;
        public final int accent;

        private Palette(int background, int surface, int surfaceHigh, int border,
                        int userBubble, int text, int muted, int accent) {
            this.background = background;
            this.surface = surface;
            this.surfaceHigh = surfaceHigh;
            this.border = border;
            this.userBubble = userBubble;
            this.text = text;
            this.muted = muted;
            this.accent = accent;
        }
    }
}
