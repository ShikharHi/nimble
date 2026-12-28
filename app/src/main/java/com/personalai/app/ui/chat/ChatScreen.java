package com.personalai.app.ui.chat;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.personalai.app.ui.components.AppButton;

/** Chat screen view hierarchy. Chat state, rendering, and generation remain in the host. */
public final class ChatScreen {
    public interface Listener {
        void onOpenNavigation();
        void onSendOrStop();
    }

    private final Activity activity;
    private final int background, surfaceHigh, border, textColor, mutedColor, accentColor;
    private final Listener listener;
    private final LinearLayout root;
    private final LinearLayout messages;
    private final ScrollView messageScroll;
    private final EditText composer;
    private final Button sendButton;
    private final TextView title;
    private final TextView subtitle;
    private final TextView status;

    public ChatScreen(Activity activity, int background, int surfaceHigh, int border,
                      int textColor, int mutedColor, int accentColor, Listener listener) {
        this.activity = activity;
        this.background = background;
        this.surfaceHigh = surfaceHigh;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.listener = listener;

        root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(background);

        LinearLayout top = new LinearLayout(activity);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(0, 0, 0, dp(5));

        Button menu = AppButton.icon(activity, "☰", v -> listener.onOpenNavigation(),
                textColor, accentColor, surfaceHigh, border);
        menu.setContentDescription("Open navigation");
        top.addView(menu, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout heading = new LinearLayout(activity);
        heading.setOrientation(LinearLayout.VERTICAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setPadding(dp(8), 0, dp(4), 0);
        title = text("New chat", 15, textColor, true);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        subtitle = text("", 11, mutedColor, false);
        subtitle.setMaxLines(1);
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.addView(title);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(2);
        heading.addView(subtitle, subtitleParams);
        top.addView(heading, new LinearLayout.LayoutParams(0, dp(48), 1));
        root.addView(top);

        status = text("", 11, mutedColor, false);
        status.setPadding(dp(4), dp(1), dp(4), dp(1));
        status.setMinHeight(0);
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

        messageScroll = new ScrollView(activity);
        messageScroll.setFillViewport(true);
        messageScroll.setClipToPadding(false);
        messageScroll.setVerticalScrollBarEnabled(false);
        messages = new LinearLayout(activity);
        messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(dp(2), dp(12), dp(2), dp(20));
        messages.setClipToPadding(false);
        messageScroll.addView(messages, new ScrollView.LayoutParams(-1, -2));
        root.addView(messageScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout composerShell = new LinearLayout(activity);
        composerShell.setGravity(Gravity.BOTTOM | Gravity.CENTER_VERTICAL);
        composerShell.setOrientation(LinearLayout.HORIZONTAL);
        composerShell.setPadding(dp(12), dp(6), dp(6), dp(6));
        composerShell.setBackground(roundStroke(surfaceHigh, 25, border));

        composer = new EditText(activity);
        composer.setTextColor(textColor);
        composer.setHintTextColor(mutedColor);
        composer.setHint("Message Personal AI");
        composer.setTextSize(15);
        composer.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        composer.setMinLines(1);
        composer.setMaxLines(7);
        composer.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        composer.setBackgroundColor(Color.TRANSPARENT);
        composer.setPadding(dp(5), dp(8), dp(7), dp(8));
        composer.setOverScrollMode(View.OVER_SCROLL_NEVER);
        composerShell.addView(composer, new LinearLayout.LayoutParams(0, -2, 1));

        sendButton = AppButton.icon(activity, "↑", v -> listener.onSendOrStop(),
                background, accentColor, surfaceHigh, border);
        sendButton.setTextSize(22);
        sendButton.setTextColor(background);
        sendButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sendButton.setBackground(round(accentColor, 22));
        sendButton.setContentDescription("Send message");
        composerShell.addView(sendButton, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout.LayoutParams composerParams = new LinearLayout.LayoutParams(-1, -2);
        composerParams.topMargin = dp(7);
        root.addView(composerShell, composerParams);
    }

    public View view() { return root; }
    public LinearLayout messageContainer() { return messages; }
    public ScrollView messageScroll() { return messageScroll; }
    public EditText composer() { return composer; }
    public Button sendButton() { return sendButton; }
    public TextView titleView() { return title; }
    public TextView subtitleView() { return subtitle; }
    public TextView statusView() { return status; }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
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
