package com.personalai.app.ui.components;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.EditText;

/** Consistent, compact text-field styling shared by app forms. */
public final class AppTextField {
    private AppTextField() {}

    public static EditText create(Activity activity, String value, boolean multiline,
                                  int textColor, int hintColor, int surface, int border) {
        EditText field = new EditText(activity);
        field.setTextColor(textColor);
        field.setHintTextColor(hintColor);
        field.setTextSize(15);
        field.setSingleLine(!multiline);
        field.setText(value == null ? "" : value);
        int horizontal = dp(activity, 13);
        int vertical = dp(activity, 11);
        field.setPadding(horizontal, vertical, horizontal, vertical);
        GradientDrawable background = new GradientDrawable();
        background.setColor(surface);
        background.setCornerRadius(dp(activity, 9));
        background.setStroke(dp(activity, 1), border);
        field.setBackground(background);
        field.setHighlightColor(textColor);
        if (multiline) {
            field.setMinLines(3);
            field.setMaxLines(6);
            field.setGravity(Gravity.TOP | Gravity.START);
            field.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        } else {
            field.setMinHeight(dp(activity, 48));
            field.setGravity(Gravity.CENTER_VERTICAL);
        }
        return field;
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
