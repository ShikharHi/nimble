package com.personalai.app.ui.navigation;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.personalai.app.AppDb;
import com.personalai.app.ui.components.LineIconDrawable;

import java.util.List;

/** Owns the mobile navigation drawer presentation; navigation decisions stay in the host. */
public final class NavigationDrawer {
    public interface Listener {
        void onNewChat();
        void onSearch();
        void onShowConversations();
        void onSelectConversation(AppDb.Conversation conversation);
        void onConversationLongPress(AppDb.Conversation conversation);
        void onMemory();
        void onProviders();
        void onSettings();
        void onClosed();
    }

    private final Activity activity;
    private final int background, surface, surfaceHigh, border, textColor, mutedColor, accentColor;
    private final List<AppDb.Conversation> conversations;
    private final String activeConversationId;
    private final Listener listener;
    private FrameLayout overlay;
    private boolean closed;

    public NavigationDrawer(Activity activity, int background, int surface, int surfaceHigh,
                            int border, int textColor, int mutedColor, int accentColor,
                            List<AppDb.Conversation> conversations, String activeConversationId,
                            Listener listener) {
        this.activity = activity;
        this.background = background;
        this.surface = surface;
        this.surfaceHigh = surfaceHigh;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.conversations = conversations;
        this.activeConversationId = activeConversationId;
        this.listener = listener;
    }

    public NavigationDrawer show() {
        if (overlay != null || closed) return this;
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        overlay = new FrameLayout(activity);
        overlay.setFocusableInTouchMode(true);
        overlay.setBackgroundColor(Color.TRANSPARENT);

        View scrim = new View(activity);
        scrim.setBackgroundColor(Color.argb(158, 0, 0, 0));
        scrim.setOnClickListener(v -> dismiss());
        overlay.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout drawer = new LinearLayout(activity);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackgroundColor(surface);
        drawer.setElevation(dp(22));
        ViewCompat.setOnApplyWindowInsetsListener(drawer, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(dp(8) + bars.left, dp(8) + bars.top,
                    dp(8) + bars.right, dp(8) + bars.bottom);
            return windowInsets;
        });

        LinearLayout brand = new LinearLayout(activity);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setPadding(0, dp(2), 0, dp(12));
        TextView brandIcon = text("", 18, background, true);
        brandIcon.setGravity(Gravity.CENTER);
        brandIcon.setBackground(round(accentColor, 14));
        Drawable brandMark = new LineIconDrawable("sparkles", background);
        brandMark.setBounds(0, 0, dp(21), dp(21));
        brandIcon.setCompoundDrawables(null, brandMark, null, null);
        brand.addView(brandIcon, new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout brandCopy = new LinearLayout(activity);
        brandCopy.setOrientation(LinearLayout.VERTICAL);
        brandCopy.setPadding(dp(12), 0, 0, 0);
        brandCopy.addView(text("Personal AI", 16, textColor, true));
        TextView tagline = text("Your private assistant", 11, mutedColor, false);
        LinearLayout.LayoutParams taglineParams = new LinearLayout.LayoutParams(-1, -2);
        taglineParams.topMargin = dp(2);
        brandCopy.addView(tagline, taglineParams);
        brand.addView(brandCopy, new LinearLayout.LayoutParams(0, -2, 1));
        drawer.addView(brand);
        drawer.addView(divider());

        LinearLayout newChat = navigationRow("edit", "New chat", true, v -> {
            dismiss();
            listener.onNewChat();
        });
        LinearLayout.LayoutParams newChatParams = new LinearLayout.LayoutParams(-1, dp(48));
        newChatParams.topMargin = dp(12);
        drawer.addView(newChat, newChatParams);
        drawer.addView(navigationRow("search", "Search", false, v -> {
            dismiss();
            listener.onSearch();
        }), new LinearLayout.LayoutParams(-1, dp(46)));

        LinearLayout recentHeader = new LinearLayout(activity);
        recentHeader.setGravity(Gravity.CENTER_VERTICAL);
        recentHeader.setPadding(dp(4), dp(16), dp(4), dp(7));
        recentHeader.addView(text("Recent", 12, mutedColor, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView allChats = text("See all", 12, textColor, true);
        allChats.setPadding(dp(8), dp(6), dp(8), dp(6));
        allChats.setBackground(ripple(Color.TRANSPARENT, 10));
        allChats.setOnClickListener(v -> {
            dismiss();
            listener.onShowConversations();
        });
        recentHeader.addView(allChats);
        drawer.addView(recentHeader);

        ScrollView recentScroll = new ScrollView(activity);
        recentScroll.setFillViewport(false);
        recentScroll.setVerticalScrollBarEnabled(false);
        LinearLayout recentList = new LinearLayout(activity);
        recentList.setOrientation(LinearLayout.VERTICAL);
        recentList.setPadding(0, 0, 0, dp(8));
        int count = Math.min(conversations.size(), 12);
        for (int i = 0; i < count; i++) {
            AppDb.Conversation item = conversations.get(i);
            TextView row = text(item.title, 14, textColor, false);
            row.setSingleLine(true);
            row.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), 0, dp(10), 0);
            row.setBackground(ripple(item.id.equals(activeConversationId)
                    ? surfaceHigh : Color.TRANSPARENT, 10));
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(42));
            rowParams.bottomMargin = dp(2);
            recentList.addView(row, rowParams);
            row.setOnClickListener(v -> {
                dismiss();
                listener.onSelectConversation(item);
            });
            row.setOnLongClickListener(v -> {
                dismiss();
                listener.onConversationLongPress(item);
                return true;
            });
        }
        if (count == 0) {
            TextView empty = text("Your recent chats will appear here.", 13, mutedColor, false);
            empty.setPadding(dp(12), dp(12), dp(12), dp(12));
            recentList.addView(empty);
        }
        recentScroll.addView(recentList);
        drawer.addView(recentScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        drawer.addView(divider());
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(0, dp(6), 0, dp(2));
        footer.addView(navigationRow("memory", "Memory", false, v -> {
            dismiss();
            listener.onMemory();
        }), new LinearLayout.LayoutParams(-1, dp(46)));
        footer.addView(navigationRow("providers", "Model providers", false, v -> {
            dismiss();
            listener.onProviders();
        }), new LinearLayout.LayoutParams(-1, dp(46)));
        footer.addView(navigationRow("settings", "Settings", false, v -> {
            dismiss();
            listener.onSettings();
        }), new LinearLayout.LayoutParams(-1, dp(46)));
        drawer.addView(footer);

        int drawerWidth = Math.min(dp(360),
                (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.88f));
        overlay.addView(drawer, new FrameLayout.LayoutParams(drawerWidth, -1, Gravity.START));
        decor.addView(overlay, new ViewGroup.LayoutParams(-1, -1));
        overlay.requestFocus();
        drawer.setTranslationX(-drawerWidth);
        drawer.post(() -> {
            if (!closed && overlay != null) drawer.animate().translationX(0).setDuration(200).start();
        });
        return this;
    }

    public void close() {
        if (closed) return;
        closed = true;
        FrameLayout current = overlay;
        overlay = null;
        if (current != null && current.getParent() instanceof ViewGroup) {
            ((ViewGroup) current.getParent()).removeView(current);
        }
    }

    private void dismiss() {
        close();
        listener.onClosed();
    }

    private LinearLayout navigationRow(String icon, String label, boolean primary,
                                       View.OnClickListener action) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(12), 0);
        row.setBackground(ripple(primary ? surfaceHigh : Color.TRANSPARENT, 12));
        row.setClickable(true);
        row.setFocusable(true);
        TextView title = text(label, 14, textColor, primary);
        title.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        Drawable graphic = new LineIconDrawable(icon, primary ? accentColor : mutedColor);
        int iconSize = dp(19);
        graphic.setBounds(0, 0, iconSize, iconSize);
        title.setCompoundDrawables(graphic, null, null, null);
        title.setCompoundDrawablePadding(dp(14));
        row.addView(title, new LinearLayout.LayoutParams(-1, -1));
        row.setOnClickListener(action);
        return row;
    }

    private View divider() {
        View line = new View(activity);
        line.setBackgroundColor(border);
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

    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private android.graphics.drawable.Drawable ripple(int fill, int radius) {
        int rippleColor = Color.argb(44, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(rippleColor), round(fill, radius), round(fill, radius));
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
