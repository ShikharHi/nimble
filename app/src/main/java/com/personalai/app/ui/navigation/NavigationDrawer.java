package com.personalai.app.ui.navigation;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.personalai.app.AppDb;
import com.personalai.app.ui.components.LineIconDrawable;

import java.util.List;

/** Mobile navigation drawer with explicit navigation, recent chats, and account status sections. */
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
    private final String providerSummary;
    private final Listener listener;
    private FrameLayout overlay;
    private boolean closed;

    /** Backward-compatible constructor for existing callers without provider status. */
    public NavigationDrawer(Activity activity, int background, int surface, int surfaceHigh,
                            int border, int textColor, int mutedColor, int accentColor,
                            List<AppDb.Conversation> conversations, String activeConversationId,
                            Listener listener) {
        this(activity, background, surface, surfaceHigh, border, textColor, mutedColor, accentColor,
                conversations, activeConversationId, "No model connected · Open settings", listener);
    }

    public NavigationDrawer(Activity activity, int background, int surface, int surfaceHigh,
                            int border, int textColor, int mutedColor, int accentColor,
                            List<AppDb.Conversation> conversations, String activeConversationId,
                            String providerSummary, Listener listener) {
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
        this.providerSummary = providerSummary == null || providerSummary.trim().isEmpty()
                ? "No model connected · Open settings" : providerSummary;
        this.listener = listener;
    }

    public NavigationDrawer show() {
        if (overlay != null || closed) return this;
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();

        overlay = new FrameLayout(activity);
        overlay.setFocusableInTouchMode(true);
        overlay.setBackgroundColor(Color.TRANSPARENT);

        View scrim = new View(activity);
        scrim.setBackgroundColor(Color.argb(154, 0, 0, 0));
        scrim.setOnClickListener(v -> dismiss());
        overlay.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout drawer = new LinearLayout(activity);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackgroundColor(surface);
        drawer.setElevation(dp(18));
        drawer.setClipToPadding(false);
        ViewCompat.setOnApplyWindowInsetsListener(drawer, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(dp(16) + bars.left, dp(12) + bars.top,
                    dp(12) + bars.right, dp(12) + bars.bottom);
            return windowInsets;
        });

        LinearLayout brand = new LinearLayout(activity);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setPadding(0, dp(4), 0, dp(14));
        TextView brandMark = new TextView(activity);
        brandMark.setGravity(Gravity.CENTER);
        brandMark.setBackground(round(accentColor, 13));
        brandMark.setCompoundDrawables(null, icon("sparkles", background, 22), null, null);
        brand.addView(brandMark, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout brandCopy = new LinearLayout(activity);
        brandCopy.setOrientation(LinearLayout.VERTICAL);
        brandCopy.setPadding(dp(12), 0, 0, 0);
        brandCopy.addView(text("Personal AI", 17, textColor, true));
        TextView tagline = text("Your private assistant", 12, mutedColor, false);
        LinearLayout.LayoutParams taglineParams = new LinearLayout.LayoutParams(-1, -2);
        taglineParams.topMargin = dp(2);
        brandCopy.addView(tagline, taglineParams);
        brand.addView(brandCopy, new LinearLayout.LayoutParams(0, -2, 1));

        TextView close = new TextView(activity);
        close.setGravity(Gravity.CENTER);
        close.setBackground(ripple(Color.TRANSPARENT, 12));
        close.setCompoundDrawables(null, icon("close", mutedColor, 20), null, null);
        close.setContentDescription("Close navigation");
        close.setOnClickListener(v -> dismiss());
        brand.addView(close, new LinearLayout.LayoutParams(dp(42), dp(42)));
        drawer.addView(brand);
        drawer.addView(divider());

        LinearLayout primary = new LinearLayout(activity);
        primary.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams primaryParams = new LinearLayout.LayoutParams(-1, -2);
        primaryParams.topMargin = dp(12);
        drawer.addView(primary, primaryParams);
        primary.addView(navigationRow("edit", "New chat", true, listener::onNewChat, background));
        primary.addView(navigationRow("search", "Search", false, listener::onSearch, textColor));

        LinearLayout recentHeader = new LinearLayout(activity);
        recentHeader.setGravity(Gravity.CENTER_VERTICAL);
        recentHeader.setPadding(dp(3), dp(19), dp(3), dp(8));
        TextView recentTitle = text("RECENT CHATS", 11, mutedColor, true);
        recentTitle.setLetterSpacing(0.08f);
        recentHeader.addView(recentTitle, new LinearLayout.LayoutParams(0, -2, 1));
        TextView viewAll = text("View all", 12, textColor, true);
        viewAll.setPadding(dp(10), dp(7), dp(4), dp(7));
        viewAll.setBackground(ripple(Color.TRANSPARENT, 8));
        viewAll.setOnClickListener(v -> runNavigation(listener::onShowConversations));
        recentHeader.addView(viewAll);
        drawer.addView(recentHeader);

        ScrollView recentScroll = new ScrollView(activity);
        recentScroll.setFillViewport(false);
        recentScroll.setVerticalScrollBarEnabled(false);
        LinearLayout recentList = new LinearLayout(activity);
        recentList.setOrientation(LinearLayout.VERTICAL);
        recentList.setPadding(0, 0, 0, dp(8));

        int count = conversations == null ? 0 : Math.min(conversations.size(), 12);
        for (int i = 0; i < count; i++) {
            AppDb.Conversation item = conversations.get(i);
            String title = item.title == null || item.title.trim().isEmpty() ? "Untitled chat" : item.title.trim();
            boolean selected = item.id != null && item.id.equals(activeConversationId);
            LinearLayout row = new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), 0, dp(10), 0);
            row.setBackground(ripple(selected ? surfaceHigh : Color.TRANSPARENT, 10));

            ImageView chatIcon = imageIcon("chat", selected ? textColor : mutedColor, 18);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(22), dp(22));
            iconParams.rightMargin = dp(10);
            row.addView(chatIcon, iconParams);

            TextView label = text(title, 14, textColor, selected);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(label, new LinearLayout.LayoutParams(0, -1, 1));

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(44));
            rowParams.bottomMargin = dp(3);
            recentList.addView(row, rowParams);
            row.setOnClickListener(v -> runNavigation(() -> listener.onSelectConversation(item)));
            row.setOnLongClickListener(v -> {
                dismiss();
                listener.onConversationLongPress(item);
                return true;
            });
        }

        if (count == 0) {
            LinearLayout empty = new LinearLayout(activity);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setPadding(dp(12), dp(14), dp(12), dp(14));
            empty.setBackground(round(surfaceHigh, 12));
            empty.addView(text("Your chats will appear here", 14, textColor, true));
            TextView hint = text("Start a conversation to keep it in your recent list.", 12, mutedColor, false);
            hint.setLineSpacing(dp(2), 1f);
            LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-1, -2);
            hintParams.topMargin = dp(4);
            empty.addView(hint, hintParams);
            recentList.addView(empty);
        }
        recentScroll.addView(recentList);
        drawer.addView(recentScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        drawer.addView(divider());
        TextView personalTitle = text("PERSONAL", 11, mutedColor, true);
        personalTitle.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams personalTitleParams = new LinearLayout.LayoutParams(-1, -2);
        personalTitleParams.topMargin = dp(12);
        personalTitleParams.bottomMargin = dp(5);
        drawer.addView(personalTitle, personalTitleParams);

        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.addView(navigationRow("memory", "Memory", false, listener::onMemory, textColor));
        footer.addView(navigationRow("providers", "Model providers", false, listener::onProviders, textColor));
        footer.addView(navigationRow("settings", "Settings", false, listener::onSettings, textColor));
        drawer.addView(footer);

        LinearLayout provider = new LinearLayout(activity);
        provider.setGravity(Gravity.CENTER_VERTICAL);
        provider.setPadding(dp(12), dp(10), dp(12), dp(10));
        provider.setBackground(ripple(surfaceHigh, 12));
        ImageView providerIcon = imageIcon("providers", accentColor, 21);
        LinearLayout.LayoutParams providerIconParams = new LinearLayout.LayoutParams(dp(28), dp(28));
        providerIconParams.rightMargin = dp(10);
        provider.addView(providerIcon, providerIconParams);
        LinearLayout providerCopy = new LinearLayout(activity);
        providerCopy.setOrientation(LinearLayout.VERTICAL);
        providerCopy.addView(text("ACTIVE MODEL", 10, mutedColor, true));
        TextView providerName = text(providerSummary, 12, textColor, false);
        providerName.setMaxLines(2);
        providerName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams providerNameParams = new LinearLayout.LayoutParams(-1, -2);
        providerNameParams.topMargin = dp(3);
        providerCopy.addView(providerName, providerNameParams);
        provider.addView(providerCopy, new LinearLayout.LayoutParams(0, -2, 1));
        provider.setOnClickListener(v -> runNavigation(listener::onProviders));
        LinearLayout.LayoutParams providerParams = new LinearLayout.LayoutParams(-1, -2);
        providerParams.topMargin = dp(10);
        providerParams.bottomMargin = dp(4);
        drawer.addView(provider, providerParams);

        int screenWidth = activity.getResources().getDisplayMetrics().widthPixels;
        int drawerWidth = Math.min(dp(344), (int) (screenWidth * 0.88f));
        overlay.addView(drawer, new FrameLayout.LayoutParams(drawerWidth, -1, Gravity.START));
        decor.addView(overlay, new ViewGroup.LayoutParams(-1, -1));
        ViewCompat.requestApplyInsets(overlay);
        overlay.requestFocus();
        drawer.setTranslationX(-drawerWidth);
        drawer.post(() -> {
            if (!closed && overlay != null) drawer.animate().translationX(0).setDuration(190).start();
        });
        return this;
    }

    private void runNavigation(Runnable action) {
        dismiss();
        action.run();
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

    private LinearLayout navigationRow(String name, String label, boolean primary,
                                       Runnable action, int foreground) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(12), 0);
        row.setBackground(ripple(primary ? accentColor : Color.TRANSPARENT, 12));
        row.setMinimumHeight(dp(48));
        row.setClickable(true);
        row.setFocusable(true);
        ImageView graphic = imageIcon(name, foreground, 21);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(24), dp(24));
        iconParams.rightMargin = dp(14);
        row.addView(graphic, iconParams);
        TextView title = text(label, 14, primary ? background : textColor, primary);
        title.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(title, new LinearLayout.LayoutParams(0, -1, 1));
        row.setOnClickListener(v -> runNavigation(action));
        return row;
    }

    private ImageView imageIcon(String name, int color, int size) {
        ImageView view = new ImageView(activity);
        view.setImageDrawable(icon(name, color, size));
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setContentDescription(null);
        return view;
    }

    private Drawable icon(String name, int color, int size) {
        LineIconDrawable drawable = new LineIconDrawable(name, color);
        drawable.setBounds(0, 0, dp(size), dp(size));
        return drawable;
    }

    private View divider() {
        View line = new View(activity);
        line.setBackgroundColor(border);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.topMargin = dp(2);
        params.bottomMargin = dp(2);
        return line;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        if (bold) view.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                android.graphics.Typeface.BOLD));
        return view;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private android.graphics.drawable.Drawable ripple(int fill, int radius) {
        int rippleColor = Color.argb(34, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(rippleColor),
                round(fill, radius), round(fill, radius));
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
