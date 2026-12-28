package com.personalai.app.ui.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.personalai.app.ChatMessage;
import com.personalai.app.ui.components.LineIconDrawable;

import java.util.List;
import java.util.HashMap;
import java.util.Map;

import io.noties.markwon.Markwon;

/** Binds persisted chat messages to the native message list and empty state. */
public final class MessageAdapter {
    public interface Listener {
        void onCopy(String content);
        void onRegenerate(long messageId);
        void onEditUserMessage(String content, long messageId);
    }

    private final Activity activity;
    private final LinearLayout container;
    private final EditText composer;
    private final Markwon markdown;
    private final int background, surfaceHigh, userBubble, textColor, mutedColor, accentColor;
    private final Listener listener;
    private final Map<Long, View> rowsByMessageId = new HashMap<>();

    public MessageAdapter(Activity activity, LinearLayout container, EditText composer,
                          Markwon markdown, int background, int surfaceHigh, int userBubble,
                          int textColor, int mutedColor, int accentColor, Listener listener) {
        this.activity = activity;
        this.container = container;
        this.composer = composer;
        this.markdown = markdown;
        this.background = background;
        this.surfaceHigh = surfaceHigh;
        this.userBubble = userBubble;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.listener = listener;
    }

    public void render(List<ChatMessage> messages) {
        container.removeAllViews();
        rowsByMessageId.clear();
        if (messages == null || messages.isEmpty()) {
            showEmptyState();
            return;
        }
        container.setGravity(Gravity.TOP);
        for (ChatMessage item : messages) {
            TextView bubble = addMessageBubble(item.role, item.content, item.createdAt, false);
            View wrap = (View) bubble.getParent();
            View row = (View) wrap.getParent();
            rowsByMessageId.put(item.id, row);
            attachMessageActions(bubble, item.role, item.content, item.id);
        }
    }

    public View rowForMessage(long messageId) { return rowsByMessageId.get(messageId); }

    public TextView addMessageBubble(String role, String content, long timestamp, boolean ignored) {
        boolean userMessage = "user".equals(role);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(userMessage ? Gravity.END : Gravity.START);
        row.setPadding(0, dp(userMessage ? 9 : 14), 0, dp(userMessage ? 9 : 14));

        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);
        TextView body = text(content, 15, textColor, false);
        body.setTextIsSelectable(true);
        body.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        body.setLineSpacing(dp(4), 1.02f);
        body.setIncludeFontPadding(true);
        body.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY);
        body.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NORMAL);

        if (userMessage) {
            body.setBackground(round(userBubble, 17));
            body.setPadding(dp(14), dp(10), dp(14), dp(10));
            body.setMaxWidth(Math.max(dp(180), activity.getResources().getDisplayMetrics().widthPixels - dp(92)));
        } else {
            body.setBackgroundColor(Color.TRANSPARENT);
            body.setPadding(0, dp(1), 0, dp(1));
            if (content.isEmpty()) body.setText("Thinking…");
        }

        if (!content.isEmpty() && !userMessage && markdown != null) markdown.setMarkdown(body, content);
        else if (!content.isEmpty()) body.setText(content);

        wrap.addView(body, userMessage
                ? new LinearLayout.LayoutParams(-2, -2)
                : new LinearLayout.LayoutParams(-1, -2));
        row.addView(wrap, userMessage
                ? new LinearLayout.LayoutParams(-2, -2)
                : new LinearLayout.LayoutParams(-1, -2));
        container.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return body;
    }

    public void attachMessageActions(TextView anchor, String role, String content, long messageId) {
        if ("assistant".equals(role) && messageId > 0 && anchor.getParent() instanceof LinearLayout) {
            LinearLayout parent = (LinearLayout) anchor.getParent();
            LinearLayout actions = new LinearLayout(activity);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setGravity(Gravity.CENTER_VERTICAL);
            actions.setPadding(0, dp(4), 0, 0);
            actions.addView(action("Copy", () -> listener.onCopy(content)),
                    new LinearLayout.LayoutParams(-2, dp(32)));
            TextView regenerate = action("Regenerate", () -> listener.onRegenerate(messageId));
            LinearLayout.LayoutParams regenerateParams = new LinearLayout.LayoutParams(-2, dp(32));
            regenerateParams.leftMargin = dp(6);
            actions.addView(regenerate, regenerateParams);
            parent.addView(actions);
        }

        anchor.setOnLongClickListener(v -> {
            java.util.ArrayList<String> choices = new java.util.ArrayList<>();
            choices.add("Copy");
            if ("assistant".equals(role) && messageId > 0) choices.add("Regenerate");
            else if ("user".equals(role) && messageId > 0) choices.add("Edit and resend");
            new AlertDialog.Builder(activity).setItems(choices.toArray(new String[0]), (dialog, index) -> {
                String selected = choices.get(index);
                if ("Copy".equals(selected)) listener.onCopy(content);
                else if ("Regenerate".equals(selected)) listener.onRegenerate(messageId);
                else if ("Edit and resend".equals(selected)) listener.onEditUserMessage(content, messageId);
            }).show();
            return true;
        });
    }

    private void showEmptyState() {
        container.setGravity(Gravity.CENTER);
        LinearLayout welcome = new LinearLayout(activity);
        welcome.setOrientation(LinearLayout.VERTICAL);
        welcome.setGravity(Gravity.CENTER_HORIZONTAL);
        welcome.setPadding(dp(8), dp(18), dp(8), dp(24));

        TextView mark = text("", 20, background, true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(round(accentColor, 15));
        LineIconDrawable sparkles = new LineIconDrawable("sparkles", background);
        sparkles.setBounds(0, 0, dp(22), dp(22));
        mark.setCompoundDrawables(null, sparkles, null, null);
        welcome.addView(mark, new LinearLayout.LayoutParams(dp(42), dp(42)));

        TextView heading = text("What can I help with?", 23, textColor, true);
        heading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(-1, -2);
        headingParams.topMargin = dp(18);
        welcome.addView(heading, headingParams);

        TextView subtitle = text("Ask anything, explore an idea, or get something done.",
                13, mutedColor, false);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(7);
        subtitleParams.bottomMargin = dp(18);
        welcome.addView(subtitle, subtitleParams);

        addSuggestionRow(welcome, "Learn something", "Explain a topic clearly, with examples.",
                "Write something", "Help me draft or improve a piece of writing.");
        addSuggestionRow(welcome, "Build a plan", "Turn an idea into practical next steps.",
                "Think it through", "Help me reason about a difficult problem.");
        container.addView(welcome, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addSuggestionRow(LinearLayout parent, String firstTitle, String firstText,
                                  String secondTitle, String secondText) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.bottomMargin = dp(8);
        parent.addView(row, rowParams);
        row.addView(suggestionCard(firstTitle, firstText), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(new View(activity), new LinearLayout.LayoutParams(dp(8), 1));
        row.addView(suggestionCard(secondTitle, secondText), new LinearLayout.LayoutParams(0, -2, 1));
    }

    private View suggestionCard(String title, String description) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(11), dp(10), dp(11), dp(10));
        card.setBackground(rippleBackground(surfaceHigh, 11));
        card.addView(text(title, 13, textColor, true));
        TextView detail = text(description, 11, mutedColor, false);
        detail.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(5);
        card.addView(detail, detailParams);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> {
            if (composer != null) {
                composer.setText(title + ": ");
                composer.setSelection(composer.getText().length());
                composer.requestFocus();
                ((InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE))
                        .showSoftInput(composer, InputMethodManager.SHOW_IMPLICIT);
            }
        });
        return card;
    }

    private TextView action(String label, Runnable callback) {
        TextView view = text(label, 11, mutedColor, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(7), 0, dp(7), 0);
        view.setBackground(rippleBackground(Color.TRANSPARENT, 8));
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

    private android.graphics.drawable.Drawable rippleBackground(int fill, int radius) {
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

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
