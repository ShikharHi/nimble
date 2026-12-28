package com.personalai.app.ui.memory;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.personalai.app.AppDb;

import java.util.List;

/** Renders searchable memory records; all mutations and navigation are delegated to the host. */
public final class MemoryListView {
    public interface DataSource {
        List<AppDb.Memory> search(String query);
        String conversationTitle(String conversationId);
    }

    public interface Listener {
        void onTogglePin(AppDb.Memory memory);
        void onEdit(AppDb.Memory memory);
        void onDelete(AppDb.Memory memory);
        void onOpenSource(AppDb.Memory memory);
    }

    private final Activity activity;
    private final int surface, border, textColor, mutedColor, accentColor, dangerColor;
    private final DataSource dataSource;
    private final Listener listener;
    private final LinearLayout list;

    public MemoryListView(Activity activity, int surface, int border, int textColor,
                          int mutedColor, int accentColor, int dangerColor,
                          DataSource dataSource, Listener listener) {
        this.activity = activity;
        this.surface = surface;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.dangerColor = dangerColor;
        this.dataSource = dataSource;
        this.listener = listener;
        list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(10), 0, dp(18));
    }

    public View view() { return list; }

    public void refresh(String query, String categoryFilter) {
        list.removeAllViews();
        List<AppDb.Memory> memories = dataSource.search(query == null ? "" : query);
        int shown = 0;
        for (AppDb.Memory memory : memories) {
            if (!"All".equals(categoryFilter)
                    && !categoryFilter.equalsIgnoreCase(memory.category)) continue;
            shown++;

            LinearLayout item = new LinearLayout(activity);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(2), dp(12), dp(2), dp(10));
            TextView category = text(memory.category, 10, accentColor, true);
            item.addView(category);

            if (memory.pinned) {
                TextView pinned = text("PINNED", 9, mutedColor, true);
                pinned.setPadding(dp(6), dp(3), dp(6), dp(3));
                LinearLayout.LayoutParams pinnedParams = new LinearLayout.LayoutParams(-2, -2);
                pinnedParams.topMargin = dp(4);
                item.addView(pinned, pinnedParams);
            }

            TextView fact = text(memory.content, 14, textColor, false);
            fact.setPadding(0, dp(7), 0, dp(7));
            fact.setLineSpacing(dp(3), 1f);
            fact.setTextIsSelectable(true);
            item.addView(fact);

            if (memory.sourceId != null && !memory.sourceId.isEmpty()) {
                String sourceTitle = dataSource.conversationTitle(memory.sourceId);
                TextView source = text(sourceTitle == null || sourceTitle.isEmpty()
                        ? "Source conversation unavailable" : "Source: " + sourceTitle, 11, mutedColor, false);
                if (sourceTitle != null && !sourceTitle.isEmpty()) {
                    source.setClickable(true);
                    source.setFocusable(true);
                    source.setOnClickListener(v -> listener.onOpenSource(memory));
                }
                item.addView(source);
            }

            LinearLayout actions = new LinearLayout(activity);
            actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            actions.setPadding(0, dp(6), 0, 0);
            actions.addView(action(memory.pinned ? "Unpin" : "Pin", textColor,
                    () -> listener.onTogglePin(memory)));
            actions.addView(action("Edit", textColor, () -> listener.onEdit(memory)));
            actions.addView(action("Delete", dangerColor, () -> listener.onDelete(memory)));
            item.addView(actions);
            list.addView(item, new LinearLayout.LayoutParams(-1, -2));
            View divider = new View(activity);
            divider.setBackgroundColor(border);
            list.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        }

        if (shown == 0) {
            String emptyText = query == null || query.trim().isEmpty()
                    ? "No saved memories yet. Useful facts can be extracted after chats, or added manually."
                    : "No memories match this search.";
            TextView empty = text(emptyText, 13, mutedColor, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(38), dp(20), dp(38));
            list.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private TextView action(String label, int color, Runnable callback) {
        TextView view = text(label, 12, color, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(9), 0, dp(9), 0);
        view.setMinHeight(dp(44));
        int ripple = Color.argb(40, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
        view.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(ripple), round(Color.TRANSPARENT, 8), null));
        view.setClickable(true);
        view.setFocusable(true);
        view.setOnClickListener(v -> callback.run());
        return view;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value == null ? "" : value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return view;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
