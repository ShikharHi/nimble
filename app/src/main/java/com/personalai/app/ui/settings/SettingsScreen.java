package com.personalai.app.ui.settings;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.personalai.app.ui.components.AppButton;
import com.personalai.app.ui.components.AppTextField;

/** Settings presentation. The host owns persistence and applies the selected theme. */
public final class SettingsScreen {
    public static final class Values {
        public String assistantName;
        public String preferredName;
        public String personality;
        public boolean detailedResponses;
        public boolean lightTheme;
    }

    public interface Listener {
        void onBack();
        void onOpenProviders();
        void onOpenMemory();
        void onSave(Values values);
    }

    private final Activity activity;
    private final int background, surface, surfaceHigh, border, textColor, mutedColor, accentColor;
    private final Values initial;
    private final String providerSummary;
    private final Listener listener;
    private final LinearLayout root;

    public SettingsScreen(Activity activity, int background, int surface, int surfaceHigh,
                          int border, int textColor, int mutedColor, int accentColor,
                          Values initial, String providerSummary, Listener listener) {
        this.activity = activity;
        this.background = background;
        this.surface = surface;
        this.surfaceHigh = surfaceHigh;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.initial = initial;
        this.providerSummary = providerSummary;
        this.listener = listener;
        root = build();
    }

    public View view() { return root; }

    private LinearLayout build() {
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(background);

        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Button back = AppButton.icon(activity, "Back", v -> listener.onBack(),
                textColor, accentColor, surface, border);
        back.setContentDescription("Back to chat");
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        header.addView(text("Settings", 19, textColor, true),
                new LinearLayout.LayoutParams(0, dp(48), 1));
        page.addView(header);

        ScrollView scroll = new ScrollView(activity);
        scroll.setClipToPadding(false);
        scroll.setFillViewport(false);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(2), dp(10), dp(2), dp(20));

        TextView intro = text("Make Personal AI work the way you prefer.", 13, mutedColor, false);
        LinearLayout.LayoutParams introParams = new LinearLayout.LayoutParams(-1, -2);
        introParams.bottomMargin = dp(16);
        content.addView(intro, introParams);

        heading(content, "PERSONALIZATION");
        EditText assistantName = field(content, "Assistant name",
                "The name shown for your assistant", initial.assistantName, false);
        EditText preferredName = field(content, "Your name",
                "How the assistant should address you", initial.preferredName, false);
        EditText personality = field(content, "Custom instructions",
                "Preferences, tone, and things the assistant should keep in mind",
                initial.personality, true);

        divider(content);
        heading(content, "RESPONSE");
        Switch detailed = settingSwitch(content, "Detailed responses",
                "Prefer step-by-step explanations when useful.", initial.detailedResponses);

        divider(content);
        heading(content, "APPEARANCE");
        Switch light = settingSwitch(content, "Light appearance",
                "Use a light background instead of the dark theme.", initial.lightTheme);

        divider(content);
        heading(content, "YOUR DATA");
        actionRow(content, "Model providers", providerSummary, listener::onOpenProviders);
        actionRow(content, "Memory", "Saved facts and context from your conversations.",
                listener::onOpenMemory);

        TextView privacy = text("Conversations and saved memory are stored on this device. Messages are sent to the provider you configure.",
                12, mutedColor, false);
        privacy.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams privacyParams = new LinearLayout.LayoutParams(-1, -2);
        privacyParams.topMargin = dp(10);
        privacyParams.bottomMargin = dp(14);
        content.addView(privacy, privacyParams);

        Button save = AppButton.primary(activity, "Save changes", v -> {
            Values values = new Values();
            values.assistantName = assistantName.getText().toString().trim();
            if (values.assistantName.isEmpty()) values.assistantName = "Personal AI";
            values.preferredName = preferredName.getText().toString().trim();
            values.personality = personality.getText().toString().trim();
            values.detailedResponses = detailed.isChecked();
            values.lightTheme = light.isChecked();
            listener.onSave(values);
        }, accentColor, background, accentColor);
        content.addView(save, new LinearLayout.LayoutParams(-1, dp(46)));

        scroll.addView(content);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        return page;
    }

    private EditText field(LinearLayout parent, String label, String hint, String value, boolean multiline) {
        LinearLayout block = new LinearLayout(activity);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(0, dp(6), 0, dp(10));
        block.addView(text(label, 13, textColor, true));
        EditText input = AppTextField.create(activity, value, multiline,
                textColor, mutedColor, surfaceHigh, border);
        input.setHint(hint);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(6);
        block.addView(input, params);
        parent.addView(block, new LinearLayout.LayoutParams(-1, -2));
        return input;
    }

    private Switch settingSwitch(LinearLayout parent, String title, String description, boolean checked) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(9), 0, dp(9));
        LinearLayout copy = new LinearLayout(activity);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.addView(text(title, 13, textColor, true));
        TextView detail = text(description, 11, mutedColor, false);
        detail.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(3);
        copy.addView(detail, detailParams);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        Switch toggle = new Switch(activity);
        toggle.setContentDescription(title);
        toggle.setChecked(checked);
        toggle.setButtonTintList(android.content.res.ColorStateList.valueOf(accentColor));
        toggle.setThumbTintList(android.content.res.ColorStateList.valueOf(accentColor));
        toggle.setTrackTintList(new android.content.res.ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{accentColor, mutedColor}));
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(-2, -2);
        toggleParams.leftMargin = dp(10);
        row.addView(toggle, toggleParams);
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return toggle;
    }

    private void actionRow(LinearLayout parent, String title, String description, Runnable action) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(11), 0, dp(11));
        row.setBackground(ripple());
        LinearLayout copy = new LinearLayout(activity);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.addView(text(title, 13, textColor, true));
        TextView detail = text(description, 11, mutedColor, false);
        detail.setMaxLines(2);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(3);
        copy.addView(detail, detailParams);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView chevron = text("›", 22, mutedColor, false);
        chevron.setGravity(Gravity.CENTER);
        row.addView(chevron, new LinearLayout.LayoutParams(dp(26), dp(40)));
        row.setOnClickListener(v -> action.run());
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        divider(parent);
    }

    private void heading(LinearLayout parent, String label) {
        TextView view = text(label, 10, mutedColor, true);
        view.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(9);
        params.bottomMargin = dp(5);
        parent.addView(view, params);
    }

    private void divider(LinearLayout parent) {
        View line = new View(activity);
        line.setBackgroundColor(border);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.topMargin = dp(3);
        params.bottomMargin = dp(3);
        parent.addView(line, params);
    }

    private android.graphics.drawable.Drawable ripple() {
        int ripple = Color.argb(40, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(ripple), round(Color.TRANSPARENT, 8), round(Color.TRANSPARENT, 8));
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
