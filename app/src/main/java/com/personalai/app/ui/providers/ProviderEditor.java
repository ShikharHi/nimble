package com.personalai.app.ui.providers;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.personalai.app.ApiConfig;
import com.personalai.app.ProviderUrlPolicy;

public final class ProviderEditor {
    public interface Listener {
        void onSave(ApiConfig config) throws Exception;
        void onTest(ApiConfig config);
    }

    private final Activity activity;
    private final ApiConfig original;
    private final boolean create;
    private final int background;
    private final int surface;
    private final int border;
    private final int textColor;
    private final int mutedColor;
    private final int accentColor;
    private final Listener listener;
    private EditText name;
    private EditText baseUrl;
    private EditText model;
    private EditText token;
    private EditText temperature;
    private EditText maxTokens;
    private EditText contextWindow;
    private EditText timeout;
    private EditText headers;
    private EditText systemPrompt;
    private Switch streaming;
    private ScrollView formScroll;
    private Dialog dialog;

    public ProviderEditor(Activity activity, ApiConfig config, boolean create,
                          int background, int surface, int border, int textColor,
                          int mutedColor, int accentColor, Listener listener) {
        this.activity = activity;
        this.original = copy(config);
        this.create = create;
        this.background = background;
        this.surface = surface;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.listener = listener;
    }

    public Dialog show() {
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(background);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return windowInsets;
        });

        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(12), dp(4), dp(12), dp(4));
        toolbar.addView(actionButton("Cancel", mutedColor, v -> dialog.dismiss()),
                new LinearLayout.LayoutParams(-2, dp(48)));
        TextView title = label(create ? "Add provider" : "Edit provider", 16, textColor, true);
        title.setGravity(Gravity.CENTER);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1));
        toolbar.addView(actionButton("Save", accentColor, v -> save()),
                new LinearLayout.LayoutParams(-2, dp(48)));
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));

        formScroll = new ScrollView(activity);
        formScroll.setFillViewport(true);
        formScroll.setClipToPadding(false);
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(20));

        addSection(form, "CONNECTION");
        name = addField(form, "Provider name", "A name to identify this connection",
                original.name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, false);
        baseUrl = addField(form, "API base URL", "For example, https://host/v1",
                original.baseUrl, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, false);
        model = addField(form, "Model ID", "The exact model identifier from your provider",
                original.model, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, false);
        token = addField(form, "API token", original.token == null || original.token.isEmpty()
                        ? "Paste your API token" : "Leave blank to keep the saved token",
                "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, false);

        addSection(form, "GENERATION");
        temperature = addField(form, "Temperature", "0 to 2",
                Double.toString(original.temperature),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED, false);
        maxTokens = addField(form, "Maximum output tokens", "At least 1",
                Integer.toString(original.maxTokens), InputType.TYPE_CLASS_NUMBER, false);
        contextWindow = addField(form, "Context window", "At least 512 tokens",
                Integer.toString(original.contextWindow), InputType.TYPE_CLASS_NUMBER, false);
        timeout = addField(form, "Request timeout", "5 to 300 seconds",
                Integer.toString(original.timeoutSeconds), InputType.TYPE_CLASS_NUMBER, false);

        addSection(form, "ADVANCED");
        headers = addField(form, "Custom headers", "One Name: value pair per line",
                original.headers, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, true);
        systemPrompt = addField(form, "Custom system prompt", "Additional instructions sent to this model",
                original.systemPrompt, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, true);
        streaming = new Switch(activity);
        streaming.setText("Streaming responses");
        streaming.setTextColor(textColor);
        streaming.setTextSize(14);
        streaming.setChecked(original.streaming);
        streaming.setButtonTintList(android.content.res.ColorStateList.valueOf(accentColor));
        streaming.setThumbTintList(android.content.res.ColorStateList.valueOf(accentColor));
        streaming.setTrackTintList(new android.content.res.ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{accentColor, mutedColor}));
        form.addView(streaming, new LinearLayout.LayoutParams(-1, dp(52)));

        formScroll.addView(form);
        root.addView(formScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView test = actionButton("Test connection", textColor, v -> test());
        test.setGravity(Gravity.CENTER);
        test.setBackground(ripple(surface));
        LinearLayout.LayoutParams testParams = new LinearLayout.LayoutParams(-1, dp(48));
        testParams.setMargins(dp(18), dp(6), dp(18), dp(8));
        root.addView(test, testParams);

        dialog.setContentView(root);
        dialog.setCancelable(true);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            WindowCompat.setDecorFitsSystemWindows(window, false);
        }
        dialog.show();
        if (window != null) {
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        }
        ViewCompat.requestApplyInsets(root);
        return dialog;
    }

    private void save() {
        ApiConfig config = readForm();
        if (config == null) return;
        try {
            listener.onSave(config);
            dialog.dismiss();
        } catch (Exception error) {
            toast(error.getMessage() == null ? "Could not save provider." : error.getMessage());
        }
    }

    private void test() {
        ApiConfig config = readForm();
        if (config != null) listener.onTest(config);
    }

    private ApiConfig readForm() {
        clearErrors();
        ApiConfig config = copy(original);
        config.name = name.getText().toString().trim();
        if (config.name.isEmpty()) return invalid(name, "Provider name is required.");

        config.baseUrl = baseUrl.getText().toString().trim();
        try {
            ProviderUrlPolicy.validate(config.baseUrl);
        } catch (IllegalArgumentException error) {
            return invalid(baseUrl, error.getMessage());
        }

        config.model = model.getText().toString().trim();
        if (config.model.isEmpty()) return invalid(model, "Model ID is required.");
        String enteredToken = token.getText().toString().trim();
        if (!enteredToken.isEmpty()) config.token = enteredToken;
        if (config.token == null || config.token.trim().isEmpty()) {
            return invalid(token, "Add an API token.");
        }
        config.headers = headers.getText().toString();
        config.systemPrompt = systemPrompt.getText().toString();
        config.streaming = streaming.isChecked();

        try {
            config.temperature = Double.parseDouble(temperature.getText().toString().trim());
        } catch (NumberFormatException error) {
            return invalid(temperature, "Enter a number from 0 to 2.");
        }
        if (Double.isNaN(config.temperature) || Double.isInfinite(config.temperature)
                || config.temperature < 0 || config.temperature > 2) {
            return invalid(temperature, "Temperature must be between 0 and 2.");
        }
        try {
            config.maxTokens = Integer.parseInt(maxTokens.getText().toString().trim());
        } catch (NumberFormatException error) {
            return invalid(maxTokens, "Enter a whole number of at least 1.");
        }
        if (config.maxTokens < 1) return invalid(maxTokens, "Output tokens must be at least 1.");
        try {
            config.contextWindow = Integer.parseInt(contextWindow.getText().toString().trim());
        } catch (NumberFormatException error) {
            return invalid(contextWindow, "Enter a whole number of at least 512.");
        }
        if (config.contextWindow < 512) return invalid(contextWindow, "Context window must be at least 512.");
        try {
            config.timeoutSeconds = Integer.parseInt(timeout.getText().toString().trim());
        } catch (NumberFormatException error) {
            return invalid(timeout, "Enter a timeout from 5 to 300 seconds.");
        }
        if (config.timeoutSeconds < 5 || config.timeoutSeconds > 300) {
            return invalid(timeout, "Timeout must be between 5 and 300 seconds.");
        }
        return config;
    }

    private ApiConfig invalid(EditText field, String message) {
        field.setError(message);
        field.requestFocus();
        formScroll.post(() -> formScroll.smoothScrollTo(0, field.getTop()));
        return null;
    }

    private void clearErrors() {
        name.setError(null);
        baseUrl.setError(null);
        model.setError(null);
        token.setError(null);
        temperature.setError(null);
        maxTokens.setError(null);
        contextWindow.setError(null);
        timeout.setError(null);
    }

    private EditText addField(LinearLayout parent, String title, String hint, String value,
                              int inputType, boolean multiline) {
        TextView heading = label(title, 13, textColor, true);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(-1, -2);
        headingParams.topMargin = dp(12);
        parent.addView(heading, headingParams);
        EditText field = new EditText(activity);
        field.setText(value == null ? "" : value);
        field.setHint(hint);
        field.setTextColor(textColor);
        field.setHintTextColor(mutedColor);
        field.setTextSize(14);
        field.setInputType(inputType);
        field.setSingleLine(!multiline);
        field.setSelectAllOnFocus(false);
        field.setPadding(dp(12), dp(10), dp(12), dp(10));
        field.setBackground(roundStroke(surface, 10, border));
        if (multiline) {
            field.setMinLines(3);
            field.setMaxLines(6);
            field.setGravity(Gravity.TOP | Gravity.START);
        } else {
            field.setMinHeight(dp(48));
            field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        }
        LinearLayout.LayoutParams fieldParams = new LinearLayout.LayoutParams(-1, -2);
        fieldParams.topMargin = dp(5);
        parent.addView(field, fieldParams);
        return field;
    }

    private void addSection(LinearLayout parent, String title) {
        TextView heading = label(title, 11, mutedColor, true);
        heading.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(18);
        parent.addView(heading, params);
    }

    private TextView actionButton(String title, int color, View.OnClickListener action) {
        TextView button = label(title, 14, color, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(10), 0, dp(10), 0);
        button.setMinWidth(dp(48));
        button.setMinHeight(dp(48));
        button.setFocusable(true);
        button.setClickable(true);
        button.setOnClickListener(action);
        return button;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        return view;
    }

    private GradientDrawable roundStroke(int fill, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private android.graphics.drawable.Drawable ripple(int fill) {
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(Color.argb(36, 255, 255, 255)),
                roundStroke(fill, 10, border), null);
    }

    private ApiConfig copy(ApiConfig source) {
        ApiConfig config = new ApiConfig();
        config.id = source.id;
        config.name = source.name;
        config.baseUrl = source.baseUrl;
        config.model = source.model;
        config.token = source.token;
        config.systemPrompt = source.systemPrompt;
        config.headers = source.headers;
        config.temperature = source.temperature;
        config.maxTokens = source.maxTokens;
        config.contextWindow = source.contextWindow;
        config.timeoutSeconds = source.timeoutSeconds;
        config.streaming = source.streaming;
        return config;
    }

    private void toast(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
