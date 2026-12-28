package com.personalai.app.ui.components;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;

/**
 * Shared native button styles.
 *
 * The caller owns the final layout dimensions. In particular, compact filter chips must
 * not be silently expanded by TextView's minimum height and clipped by their parent.
 */
public final class AppButton {
    private AppButton() {}

    public static Button icon(Activity activity, String label, View.OnClickListener action,
                              int textColor, int accent, int surface, int border) {
        Button button = new Button(activity);
        button.setText("");
        button.setTextColor(textColor);
        button.setTextSize(0);
        button.setAllCaps(false);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setPadding(0, 0, 0, 0);
        button.setGravity(Gravity.CENTER);
        button.setIncludeFontPadding(false);
        button.setBackground(ripple(accent, Color.TRANSPARENT, 12, Color.TRANSPARENT, activity));
        button.setStateListAnimator(null);
        button.setFocusable(true);
        button.setClickable(true);
        button.setContentDescription(label);
        setIcon(button, iconName(label), textColor, activity);
        button.setOnClickListener(action);
        return button;
    }

    public static Button text(Activity activity, String label, View.OnClickListener action,
                              int textColor, int surface, int accent, int border) {
        Button button = new Button(activity);
        button.setText(label);
        button.setTextSize(14);
        button.setTextColor(textColor);
        button.setAllCaps(false);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        // LayoutParams define the control height (chips, compact actions, and full buttons
        // intentionally use different heights).
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setPadding(dp(activity, 12), 0, dp(activity, 12), 0);
        button.setGravity(Gravity.CENTER);
        button.setIncludeFontPadding(false);
        button.setBackground(ripple(accent, surface, 12, border, activity));
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setStateListAnimator(null);
        button.setFocusable(true);
        button.setOnClickListener(action);
        return button;
    }

    public static Button primary(Activity activity, String label, View.OnClickListener action,
                                 int background, int textColor, int accent) {
        Button button = text(activity, label, action, textColor, background, accent, background);
        button.setTextColor(textColor);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        button.setBackground(ripple(accent, background, 14, background, activity));
        return button;
    }

    public static void setIcon(Button button, String name, int color, Activity activity) {
        LineIconDrawable icon = new LineIconDrawable(name, color);
        int size = dp(activity, 21);
        icon.setBounds(0, 0, size, size);
        button.setCompoundDrawables(null, icon, null, null);
        button.setCompoundDrawablePadding(0);
        button.setText("");
        button.setGravity(Gravity.CENTER);
        button.setIncludeFontPadding(false);
    }

    private static String iconName(String label) {
        if ("Back".equalsIgnoreCase(label) || "‹".equals(label)) return "back";
        if ("☰".equals(label)) return "menu";
        if ("＋".equals(label) || "+".equals(label)) return "add";
        if ("⋯".equals(label) || "···".equals(label)) return "more";
        if ("↑".equals(label)) return "send";
        if ("■".equals(label)) return "stop";
        if ("…".equals(label)) return "pending";
        return "sparkles";
    }

    private static android.graphics.drawable.Drawable ripple(int accent, int fill, int radius,
                                                               int stroke, Activity activity) {
        int color = Color.argb(34, Color.red(accent), Color.green(accent), Color.blue(accent));
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(color),
                roundStroke(fill, radius, stroke, activity),
                round(fill, radius, activity));
    }

    private static GradientDrawable roundStroke(int color, int radius, int stroke, Activity activity) {
        GradientDrawable drawable = round(color, radius, activity);
        drawable.setStroke(dp(activity, 1), stroke);
        return drawable;
    }

    private static GradientDrawable round(int color, int radius, Activity activity) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(activity, radius));
        return drawable;
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
