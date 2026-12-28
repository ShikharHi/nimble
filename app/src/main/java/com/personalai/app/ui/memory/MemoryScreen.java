package com.personalai.app.ui.memory;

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
import android.widget.Switch;
import android.widget.TextView;

import com.personalai.app.ui.components.AppButton;
import com.personalai.app.ui.components.AppTextField;

/** Memory screen layout and controls; persistence, downloads, and dialogs are host-owned. */
public final class MemoryScreen {
    public interface Listener {
        void onBack();
        void onAddMemory();
        void onSearchChanged(String query);
        void onCategoryChanged(String category);
        void onMemoryRecallChanged(boolean enabled);
        void onAutomaticSaveChanged(boolean enabled);
        void onSemanticRetrievalChanged(boolean enabled);
        void onEmbeddingModelAction();
        void onExport();
        void onImport();
        void onClearAll();
    }

    private final Activity activity;
    private final int background, surface, surfaceHigh, border, textColor, mutedColor, accentColor, dangerColor;
    private final Listener listener;
    private final EditText search;
    private final TextView status;
    private final Button modelButton;
    private final Switch semanticSwitch;
    private final MemoryListView memoryList;
    private String categoryFilter = "All";
    private boolean suppressSemanticCallback;

    public MemoryScreen(Activity activity, int background, int surface, int surfaceHigh,
                        int border, int textColor, int mutedColor, int accentColor, int dangerColor,
                        boolean recallEnabled, boolean automaticEnabled, boolean semanticEnabled,
                        boolean modelInstalled, String statusText, String initialCategory, MemoryListView memoryList,
                        Listener listener) {
        this.activity = activity;
        this.background = background;
        this.surface = surface;
        this.surfaceHigh = surfaceHigh;
        this.border = border;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.accentColor = accentColor;
        this.dangerColor = dangerColor;
        this.memoryList = memoryList;
        this.listener = listener;
        this.categoryFilter = initialCategory == null ? "All" : initialCategory;

        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(background);

        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Button back = AppButton.icon(activity, "Back", v -> listener.onBack(),
                textColor, accentColor, surface, border);
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        header.addView(text("Memory", 19, textColor, true),
                new LinearLayout.LayoutParams(0, dp(48), 1));
        header.addView(AppButton.primary(activity, "Add memory", v -> listener.onAddMemory(),
                accentColor, background, accentColor), new LinearLayout.LayoutParams(-2, dp(40)));
        page.addView(header);

        TextView intro = text("Your personal context, kept on this device.", 12, mutedColor, false);
        LinearLayout.LayoutParams introParams = new LinearLayout.LayoutParams(-1, dp(24));
        introParams.topMargin = dp(2);
        page.addView(intro, introParams);

        status = text(statusText == null ? "Memory is ready." : statusText, 11, mutedColor, false);
        status.setPadding(dp(8), dp(6), dp(8), dp(6));
        page.addView(status, new LinearLayout.LayoutParams(-1, -2));

        search = AppTextField.create(activity, "", false, textColor, mutedColor, surfaceHigh, border);
        search.setHint("Search saved memories");
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(46));
        searchParams.topMargin = dp(8);
        page.addView(search, searchParams);

        HorizontalScrollView categoriesScroll = new HorizontalScrollView(activity);
        categoriesScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout categories = new LinearLayout(activity);
        categories.setGravity(Gravity.CENTER_VERTICAL);
        String[] names = {"All", "Personal", "Preferences", "Projects", "Goals", "Work", "Education", "Other"};
        for (String category : names) {
            Button chip = AppButton.text(activity, category, v -> {
                categoryFilter = category;
                updateCategoryChips(categories);
                listener.onCategoryChanged(category);
            }, textColor, surface, accentColor, border);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(-2, dp(34));
            chipParams.rightMargin = dp(7);
            categories.addView(chip, chipParams);
        }
        categoriesScroll.addView(categories);
        LinearLayout.LayoutParams categoriesParams = new LinearLayout.LayoutParams(-1, dp(40));
        categoriesParams.topMargin = dp(5);
        page.addView(categoriesScroll, categoriesParams);
        updateCategoryChips(categories);

        LinearLayout controls = new LinearLayout(activity);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setPadding(0, dp(8), 0, dp(8));
        controls.addView(text("Memory settings", 13, textColor, true));
        TextView description = text("Choose what is saved and how it is recalled.", 11, mutedColor, false);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(-1, -2);
        descriptionParams.topMargin = dp(3);
        controls.addView(description, descriptionParams);

        Switch recall = settingSwitch(controls, "Use saved memories in chat",
                "Retrieve relevant saved facts when responding.", recallEnabled);
        recall.setOnCheckedChangeListener((button, checked) -> listener.onMemoryRecallChanged(checked));
        divider(controls);

        Switch automatic = settingSwitch(controls, "Automatically save useful memories",
                "Extract relevant facts after conversations finish.", automaticEnabled);
        automatic.setOnCheckedChangeListener((button, checked) -> listener.onAutomaticSaveChanged(checked));
        divider(controls);

        semanticSwitch = settingSwitch(controls, "Semantic retrieval",
                "Find related memories by meaning using a small local model.", semanticEnabled);
        semanticSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (!suppressSemanticCallback) listener.onSemanticRetrievalChanged(checked);
        });

        modelButton = AppButton.text(activity,
                modelInstalled ? "Remove downloaded local model" : "Download local embedding model · ~23 MB",
                v -> listener.onEmbeddingModelAction(), textColor, surface, accentColor, border);
        LinearLayout.LayoutParams modelParams = new LinearLayout.LayoutParams(-1, dp(40));
        modelParams.topMargin = dp(6);
        controls.addView(modelButton, modelParams);

        LinearLayout dataActions = new LinearLayout(activity);
        dataActions.setGravity(Gravity.CENTER_VERTICAL);
        dataActions.addView(action("Export", listener::onExport, textColor),
                new LinearLayout.LayoutParams(0, dp(44), 1));
        dataActions.addView(action("Import", listener::onImport, textColor),
                new LinearLayout.LayoutParams(0, dp(44), 1));
        dataActions.addView(action("Clear all", listener::onClearAll, dangerColor),
                new LinearLayout.LayoutParams(0, dp(38), 1));
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, dp(44));
        actionsParams.topMargin = dp(6);
        controls.addView(dataActions, actionsParams);

        TextView toggle = text("Memory settings  ▾", 12, textColor, true);
        toggle.setGravity(Gravity.CENTER_VERTICAL);
        toggle.setPadding(0, dp(6), 0, dp(6));
        toggle.setBackground(ripple());
        toggle.setOnClickListener(v -> {
            boolean visible = controls.getVisibility() != View.VISIBLE;
            controls.setVisibility(visible ? View.VISIBLE : View.GONE);
            toggle.setText(visible ? "Memory settings  ▴" : "Memory settings  ▾");
        });
        controls.setVisibility(View.GONE);
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(-1, dp(38));
        toggleParams.topMargin = dp(6);
        page.addView(toggle, toggleParams);
        page.addView(controls, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(memoryList.view());
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                listener.onSearchChanged(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        root = page;
    }

    private final View root;
    public View view() { return root; }
    public EditText searchField() { return search; }
    public String categoryFilter() { return categoryFilter; }
    public void setStatus(String value) { status.setText(value == null ? "" : value); }
    public void setEmbeddingModelInstalled(boolean installed) {
        modelButton.setText(installed ? "Remove downloaded local model" : "Download local embedding model · ~23 MB");
    }
    public void setSemanticChecked(boolean checked) {
        suppressSemanticCallback = true;
        semanticSwitch.setChecked(checked);
        suppressSemanticCallback = false;
    }

    private void updateCategoryChips(LinearLayout categories) {
        for (int i = 0; i < categories.getChildCount(); i++) {
            Button chip = (Button) categories.getChildAt(i);
            boolean selected = categoryFilter.equals(chip.getText().toString());
            chip.setTextColor(selected ? background : textColor);
            chip.setBackground(selected ? round(accentColor, 18) : roundStroke(surface, 18, border));
        }
    }

    private Switch settingSwitch(LinearLayout parent, String title, String description, boolean checked) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        LinearLayout copy = new LinearLayout(activity);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.addView(text(title, 12, textColor, true));
        TextView detail = text(description, 10, mutedColor, false);
        detail.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(2);
        copy.addView(detail, detailParams);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        Switch toggle = new Switch(activity);
        toggle.setContentDescription(title);
        toggle.setChecked(checked);
        toggle.setThumbTintList(android.content.res.ColorStateList.valueOf(accentColor));
        toggle.setTrackTintList(new android.content.res.ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{accentColor, mutedColor}));
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(-2, -2);
        toggleParams.leftMargin = dp(8);
        row.addView(toggle, toggleParams);
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return toggle;
    }

    private TextView action(String label, Runnable callback, int color) {
        TextView view = text(label, 11, color, true);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(0);
        view.setMinimumHeight(0);
        view.setBackground(ripple());
        view.setOnClickListener(v -> callback.run());
        return view;
    }

    private void divider(LinearLayout parent) {
        View line = new View(activity);
        line.setBackgroundColor(border);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.topMargin = dp(2);
        params.bottomMargin = dp(2);
        parent.addView(line, params);
    }

    private android.graphics.drawable.Drawable ripple() {
        int ripple = Color.argb(40, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
        return new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(ripple), round(Color.TRANSPARENT, 8), null);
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
