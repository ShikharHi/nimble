package com.personalai.app.ui.conversations;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.personalai.app.AppDb;
import com.personalai.app.ui.components.AppButton;
import com.personalai.app.ui.components.AppTextField;

import java.util.List;
import java.util.Locale;

/** Self-contained conversation list screen. Data access and navigation remain host-owned. */
public final class ConversationsScreen {
    public interface DataSource {
        List<AppDb.Conversation> loadConversations();
    }

    public interface Listener {
        void onBack();
        void onNewChat();
        void onMemory();
        void onSettings();
        void onSearchAllMessages();
        void onFilterChanged(String filter);
        void onSelectConversation(AppDb.Conversation conversation);
        void onConversationLongPress(AppDb.Conversation conversation);
    }

    private final Activity activity;
    private final int background, surface, surfaceHigh, border, textColor, mutedColor, accentColor;
    private final DataSource dataSource;
    private final Listener listener;
    private final LinearLayout list;
    private final EditText search;
    private final LinearLayout filters;
    private String filter;
    private final View root;

    public ConversationsScreen(Activity activity, int background, int surface, int surfaceHigh,
                               int border, int textColor, int mutedColor, int accentColor,
                               String initialFilter, DataSource dataSource, Listener listener) {
        this.activity = activity;
        this.background = background;
        this.surface = surface;
        this.surfaceHigh = surfaceHigh;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.filter = initialFilter == null ? "All" : initialFilter;
        this.dataSource = dataSource;
        this.listener = listener;

        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(background);

        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Button back = AppButton.icon(activity, "Back", v -> listener.onBack(),
                textColor, accentColor, surface, border);
        back.setContentDescription("Back to chat");
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView heading = text("Chats", 19, textColor, true);
        header.addView(heading, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button create = AppButton.primary(activity, "New chat", v -> listener.onNewChat(),
                accentColor, background, accentColor);
        header.addView(create, new LinearLayout.LayoutParams(-2, dp(40)));
        page.addView(header);

        LinearLayout shortcuts = new LinearLayout(activity);
        shortcuts.setOrientation(LinearLayout.HORIZONTAL);
        Button memory = AppButton.text(activity, "Memory", v -> listener.onMemory(),
                textColor, surface, accentColor, border);
        Button settings = AppButton.text(activity, "Settings", v -> listener.onSettings(),
                textColor, surface, accentColor, border);
        shortcuts.addView(memory, new LinearLayout.LayoutParams(0, dp(40), 1));
        LinearLayout.LayoutParams settingsParams = new LinearLayout.LayoutParams(0, dp(40), 1);
        settingsParams.leftMargin = dp(8);
        shortcuts.addView(settings, settingsParams);
        LinearLayout.LayoutParams shortcutParams = new LinearLayout.LayoutParams(-1, -2);
        shortcutParams.topMargin = dp(6);
        page.addView(shortcuts, shortcutParams);

        search = AppTextField.create(activity, "", false, textColor, mutedColor, surfaceHigh, border);
        search.setHint("Search conversations");
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(48));
        searchParams.topMargin = dp(12);
        page.addView(search, searchParams);

        HorizontalScrollView filterScroll = new HorizontalScrollView(activity);
        filterScroll.setHorizontalScrollBarEnabled(false);
        filters = new LinearLayout(activity);
        filters.setGravity(Gravity.CENTER_VERTICAL);
        for (String option : new String[]{"All", "Pinned", "Archived"}) {
            Button chip = AppButton.text(activity, option, v -> {
                filter = option;
                updateFilters();
                render();
                listener.onFilterChanged(filter);
            }, textColor, surface, accentColor, border);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(-2, dp(36));
            chipParams.rightMargin = dp(8);
            filters.addView(chip, chipParams);
        }
        filterScroll.addView(filters);
        LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(-1, dp(42));
        filterParams.topMargin = dp(6);
        page.addView(filterScroll, filterParams);

        Button searchAll = AppButton.text(activity, "Search all messages", v -> listener.onSearchAllMessages(),
                textColor, surface, accentColor, border);
        page.addView(searchAll, new LinearLayout.LayoutParams(-1, dp(40)));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(10), 0, dp(18));
        scroll.addView(list, new ScrollView.LayoutParams(-1, -2));
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { render(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        root = page;
        updateFilters();
        render();
    }

    public View view() { return root; }

    public void refresh() { render(); }

    public String filter() { return filter; }

    private void render() {
        list.removeAllViews();
        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        List<AppDb.Conversation> conversations = dataSource.loadConversations();
        int shown = 0;
        for (AppDb.Conversation item : conversations) {
            if ("Archived".equals(filter) && !item.archived) continue;
            if ("Pinned".equals(filter) && (!item.pinned || item.archived)) continue;
            if ("All".equals(filter) && item.archived) continue;
            String titleText = item.title == null ? "" : item.title;
            if (!query.isEmpty() && !titleText.toLowerCase(Locale.ROOT).contains(query)) continue;
            shown++;

            LinearLayout row = new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(11), dp(8), dp(11));
            row.setMinimumHeight(dp(56));
            row.setBackground(ripple(Color.TRANSPARENT, 8));
            LinearLayout details = new LinearLayout(activity);
            details.setOrientation(LinearLayout.VERTICAL);
            TextView title = text((item.pinned ? "★  " : "") + titleText, 14, textColor, true);
            title.setMaxLines(1);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            TextView subtitle = text(item.archived ? "Archived conversation" : "Tap to continue",
                    11, mutedColor, false);
            LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
            subtitleParams.topMargin = dp(4);
            details.addView(title);
            details.addView(subtitle, subtitleParams);
            row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
            row.setOnClickListener(v -> listener.onSelectConversation(item));
            row.setOnLongClickListener(v -> {
                listener.onConversationLongPress(item);
                return true;
            });
            list.addView(row, new LinearLayout.LayoutParams(-1, -2));
            list.addView(divider());
        }
        if (shown == 0) {
            TextView empty = text(query.isEmpty()
                    ? "No conversations here yet.\nStart a new chat to see it here."
                    : "No conversations match this search.", 13, mutedColor, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(44), dp(20), dp(44));
            list.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void updateFilters() {
        for (int i = 0; i < filters.getChildCount(); i++) {
            Button chip = (Button) filters.getChildAt(i);
            boolean selected = filter.equals(chip.getText().toString());
            chip.setTextColor(selected ? background : textColor);
            chip.setBackground(selected ? round(accentColor, 18) : roundStroke(surface, 18, border));
        }
    }

    private View divider() {
        View line = new View(activity);
        line.setBackgroundColor(border);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.leftMargin = dp(8);
        params.rightMargin = dp(8);
        return line;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return view;
    }

    private android.graphics.drawable.Drawable ripple(int fill, int radius) {
        int ripple = Color.argb(40, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(ripple), round(fill, radius), round(fill, radius));
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private GradientDrawable roundStroke(int color, int radius, int stroke) {
        GradientDrawable drawable = round(color, radius);
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
