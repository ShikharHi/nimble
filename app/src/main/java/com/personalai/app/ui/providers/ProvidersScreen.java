package com.personalai.app.ui.providers;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.personalai.app.ApiConfig;
import com.personalai.app.ui.components.AppButton;

import java.util.List;

/** Provider list presentation; provider persistence and editing stay in the host. */
public final class ProvidersScreen {
    public interface Listener {
        void onBack();
        void onAddProvider();
        void onUseProvider(ApiConfig config);
        void onEditProvider(ApiConfig config);
        void onMore(ApiConfig config);
    }

    private final Activity activity;
    private final int background, surface, border, textColor, mutedColor, accentColor;
    private final List<ApiConfig> providers;
    private final String activeProviderId;
    private final Listener listener;
    private final LinearLayout root;

    public ProvidersScreen(Activity activity, int background, int surface, int border,
                           int textColor, int mutedColor, int accentColor,
                           List<ApiConfig> providers, String activeProviderId, Listener listener) {
        this.activity = activity;
        this.background = background;
        this.surface = surface;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.providers = providers;
        this.activeProviderId = activeProviderId;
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
        back.setContentDescription("Back");
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        header.addView(text("Model providers", 19, textColor, true),
                new LinearLayout.LayoutParams(0, dp(48), 1));
        header.addView(AppButton.text(activity, "Add provider", v -> listener.onAddProvider(),
                textColor, surface, accentColor, border), new LinearLayout.LayoutParams(-2, dp(40)));
        page.addView(header);

        TextView intro = text("Connect an OpenAI-compatible API. Your API token is encrypted and kept on this device.",
                12, mutedColor, false);
        intro.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams introParams = new LinearLayout.LayoutParams(-1, -2);
        introParams.topMargin = dp(4);
        introParams.bottomMargin = dp(12);
        page.addView(intro, introParams);

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        if (providers.isEmpty()) {
            list.addView(text("No providers connected", 16, textColor, true));
            TextView empty = text("Add an API endpoint, model ID, and token to start chatting.",
                    12, mutedColor, false);
            LinearLayout.LayoutParams emptyParams = new LinearLayout.LayoutParams(-1, -2);
            emptyParams.topMargin = dp(6);
            emptyParams.bottomMargin = dp(12);
            list.addView(empty, emptyParams);
            list.addView(AppButton.primary(activity, "Add your first provider",
                    v -> listener.onAddProvider(), accentColor, background, accentColor),
                    new LinearLayout.LayoutParams(-1, dp(44)));
        }

        for (ApiConfig config : providers) {
            boolean active = config.id.equals(activeProviderId);
            LinearLayout item = new LinearLayout(activity);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(2), dp(12), dp(2), dp(10));
            LinearLayout titleRow = new LinearLayout(activity);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = text(config.name, 15, textColor, true);
            name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            titleRow.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            if (active) titleRow.addView(text("IN USE", 10, accentColor, true));
            item.addView(titleRow);

            TextView detail = text(config.model + "\n" + config.baseUrl, 11, mutedColor, false);
            detail.setLineSpacing(dp(2), 1f);
            LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
            detailParams.topMargin = dp(5);
            item.addView(detail, detailParams);

            LinearLayout actions = new LinearLayout(activity);
            actions.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, dp(44));
            actionsParams.topMargin = dp(6);
            if (!active) actions.addView(action("Use", () -> listener.onUseProvider(config)),
                    new LinearLayout.LayoutParams(-2, dp(44)));
            actions.addView(action("Edit", () -> listener.onEditProvider(config)),
                    new LinearLayout.LayoutParams(-2, dp(44)));
            actions.addView(action("More", () -> listener.onMore(config)),
                    new LinearLayout.LayoutParams(-2, dp(38)));
            item.addView(actions, actionsParams);
            list.addView(item);
            View divider = new View(activity);
            divider.setBackgroundColor(border);
            list.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        }
        scroll.addView(list);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        return page;
    }

    private TextView action(String label, Runnable action) {
        TextView view = text(label, 12, accentColor, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), 0, dp(12), 0);
        view.setMinHeight(0);
        view.setMinimumHeight(0);
        view.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(Color.argb(36, Color.red(accentColor),
                        Color.green(accentColor), Color.blue(accentColor))), null, null));
        view.setClickable(true);
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
        return view;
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
