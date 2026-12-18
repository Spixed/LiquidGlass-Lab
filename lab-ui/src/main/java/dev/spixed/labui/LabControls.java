package dev.spixed.labui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

import dev.spixed.labui.EditorConfig.Feature;

/**
 * Thin coordinator for the shared live theme editor.
 * Delegates persistence to LabState, row construction to ControlRows, previews to SamplePreviews,
 * and library-specific theme/widget operations to ThemeBinding.
 */
public class LabControls<T> {
    private final UiKit ui;
    private final Runnable update;
    private final ThemeBinding<T> binding;
    private final EditorConfig config;
    private final LabState state;
    private final ControlRows<T> rows;
    private final SamplePreviews<T> samples;
    private final SectionBuilder<T> sections;
    private final Map<String, Runnable> groups = new LinkedHashMap<>();
    private final Set<String> pageKeys = new HashSet<>();

    private T components;
    private LinearLayout panel, editor, fields, choices, categories;
    private TextView toggle, status, reset, presetHint;
    private View sampleControl, preview, summary, presetActions;
    private String group;
    private int text, detail, accent, face;
    private FrameLayout overlayHost;
    private boolean expanded, accessories, editingColors, editingNavigation;
    private LinearLayout navigationFields;
    private int[] navigationDefaults;
    private String navPrefix;
    private TextView navToggle, navReset;
    private int part;
    private String exampleKind;
    private Consumer<String> onExample;
    public Function<String, Drawable> menuIcon = label -> null;

    public LabControls(Activity activity, Bundle savedState, Runnable update,
                       ThemeBinding<T> binding, EditorConfig config) {
        this.ui = new UiKit(activity);
        this.update = update;
        this.binding = binding;
        this.config = config;
        this.state = new LabState(activity, savedState, config.presets.trackBaseline(), config.presets.preservePalette());
        state.discardUnknownPresets(config.presets);
        this.rows = new ControlRows<>(ui, state, binding, config.defaultRailHeight, new ControlRows.Callbacks() {
            @Override public void onValueChanged(boolean tracking) { publish(tracking); }
            @Override public void onFlush() { flush(); }
            @Override public void onRefresh() { refresh(); }
        });
        this.samples = new SamplePreviews<>(ui, binding);
        this.sections = new SectionBuilder<>(ui, state, config, binding, rows, samples);
        if (savedState != null) {
            expanded = savedState.getBoolean("editing");
            group = savedState.getString("labGroup");
            part = savedState.getInt("labPart");
            if ("弹簧".equals(group) && (part < 0 || part >= SpringRole.values().length)) part = 0;
            editingColors = savedState.getBoolean("editingColors");
            editingNavigation = savedState.getBoolean("editingNavigation");
        }
        rebuild();
    }

    public void saveState(Bundle out) {
        state.saveState(out);
        out.putBoolean("editing", expanded);
        out.putString("labGroup", group);
        out.putInt("labPart", part);
        out.putBoolean("editingColors", editingColors);
        out.putBoolean("editingNavigation", editingNavigation);
    }

    public void flush() {
        if (state.flush() && status != null) status.setText("已自动保存");
    }

    private void persist() {
        state.persist();
        if (status != null) status.setText("已自动保存");
    }

    public Bundle snapshot(boolean colors) { return state.snapshot(colors); }
    public String namedPreset(boolean colors) { return state.namedPreset(colors); }
    public T theme() { return components; }
    public boolean isBuiltinName(String name) { return name != null && config.presets.names().contains(name); }
    public boolean compactPreview() { return expanded; }
    public float get(String key, float initial) { return state.get(key, initial); }
    public int color(String key, int initial) { return state.color(key, initial); }
    public boolean changed(String key) { return state.changed(key); }
    protected void set(String key, float value) { state.set(key, value); }
    protected void setColor(String key, int argb) { state.setColor(key, argb); }

    public void forgetPreset(boolean colors) {
        state.clearBaseline(colors);
        persist();
        if (panel != null) refresh();
    }

    public void loadPreset(boolean colors, String name, Bundle settings) {
        Bundle previous = state.copyValues();
        Bundle next = state.snapshot(!colors);
        next.putAll(settings);
        if (!colors) next.remove("preset");
        state.replaceValues(next);
        try {
            validateMaterial();
            rebuild();
        } catch (IllegalArgumentException | ClassCastException e) {
            state.replaceValues(previous);
            throw e;
        }
        state.captureBaseline(colors, name);
        persist();
        update.run();
        if (panel != null) refresh();
    }

    /** Validate any demo-specific values before committing a saved preset. */
    protected void validateMaterial() { }

    public void startWithPreset(int index) {
        if (!state.isEmpty() || namedPreset(false) != null || state.hasBaselineKey("preset")) return;
        state.setInt("preset", index);
        config.presets.applier().accept(index, state);
        if (config.presets.trackBaseline()) state.captureBaseline(false, null);
        rebuild();
        persist();
    }

    private void rebuild() {
        components = binding.buildTheme(state, config.defaultRailHeight);
    }

    /** Update the visible example in place. The editor keeps fixed geometry so its own sliders stay under the finger. */
    public void apply(View view) {
        binding.applyTheme(view, components, panel, preview);
    }

    public void detachPanel() {
        flush();
        navigationFields = null;
        navToggle = navReset = null;
        panel = editor = fields = choices = categories = null;
        toggle = status = reset = presetHint = null;
        sampleControl = preview = summary = presetActions = null;
        accessories = false;
        onExample = null;
        exampleKind = null;
        groups.clear();
    }

    public View motionPanel(boolean night, int foreground, int tint, View details,
                            View actions, Consumer<String> show) {
        summary = details;
        onExample = show;
        presetActions = actions;
        return panel(night, foreground, tint, null);
    }

    public View accessoryPanel(boolean night, int foreground, int tint) {
        accessories = true;
        return panel(night, foreground, tint, null);
    }

    public View navigationPanel(boolean dark, int[] defaults) {
        navPrefix = dark ? "nav.dark." : "nav.light.";
        navigationDefaults = defaults;
        LinearLayout card = ui.column();
        card.setPadding(ui.dp(14), ui.dp(8), ui.dp(14), ui.dp(10));
        card.setBackground(ui.shape(face, 20));
        LinearLayout title = ui.row();
        title.addView(ui.label("导航颜色", 16, text), ui.weight(48));
        navToggle = ui.link("", accent, () -> {
            editingNavigation = !editingNavigation;
            rebuildNavigation();
        });
        title.addView(navToggle, ui.dp(96), ui.dp(48));
        card.addView(title);
        navigationFields = ui.column();
        card.addView(navigationFields);
        navReset = ui.link("恢复本页默认", accent, () -> {
            for (int i = 0; i < navigationDefaults.length; i++) {
                String key = navPrefix + i;
                state.remove(key);
                Object base = state.baselineValue(key);
                if (base instanceof Integer v) state.setColor(key, v);
            }
            persist();
            update.run();
            rebuildNavigation();
        });
        rebuildNavigation();
        return card;
    }

    private void rebuildNavigation() {
        navigationFields.removeAllViews();
        navToggle.setText(editingNavigation ? "收起导航" : "编辑导航");
        if (!editingNavigation) return;
        String mode = navPrefix.equals("nav.dark.") ? "深色" : "浅色";
        navigationFields.addView(ui.label(mode + "模式 · 输入六位 RRGGBB，底栏和侧栏同步更新。", 13, detail));
        String[] labels = {"栏背景", "选中浮层", "按住浮层", "普通图文", "选中图文"};
        for (int i = 0; i < labels.length; i++) {
            rows.addColorInput(navigationFields, text, navPrefix + i, labels[i], navigationDefaults[i], true,
                    rgb -> publish(false));
        }
        navigationFields.addView(navReset, -1, ui.dp(48));
    }

    public void accessoryTint(int tint, int[] defaults) {
        navigationDefaults = defaults;
        navToggle.setTextColor(tint);
        navReset.setTextColor(tint);
        rebuildNavigation();
        accent = tint;
        toggle.setTextColor(tint);
        reset.setTextColor(tint);
    }

    /** The preview stays accessible even when the category strip has scrolled away. */
    public void chooseGroup(View anchor) {
        List<MenuEntry> entries = new ArrayList<>();
        for (String item : groups.keySet()) {
            entries.add(new MenuEntry(item, menuIcon.apply(item), expanded && item.equals(group), () -> selectGroup(item)));
        }
        binding.showMenu(overlayHost, theme(), face, text, accent, anchor, entries);
    }

    private void selectGroup(String item) {
        if (!item.equals(group)) part = 0;
        group = item;
        expanded = true;
        refresh();
        if (onExample != null && config.has(Feature.REVEAL_ON_EXPAND)) revealEditor();
    }

    private void revealEditor() {
        LinearLayout current = editor;
        current.post(() -> {
            if (current != editor || !current.isShown()) return;
            int height = Math.min(ui.dp(286), current.getHeight());
            current.requestRectangleOnScreen(new Rect(0, 0, current.getWidth(), height), true);
        });
    }

    private void selectPreset(int index) {
        Bundle next = config.presets.preservePalette() ? state.snapshot(true) : new Bundle();
        next.putInt("preset", index);
        state.replaceValues(next);
        config.presets.applier().accept(index, state);
        if (config.presets.trackBaseline()) state.captureBaseline(false, null);
        rebuild();
        persist();
        update.run();
        refresh();
    }

    public View panel(boolean night, int foreground, int tint, View example) {
        preview = example;
        overlayHost = (FrameLayout) ((ViewGroup) ui.host().findViewById(android.R.id.content)).getChildAt(0);
        text = foreground;
        accent = tint;
        detail = night ? 0xffbdcad4 : 0xff49606c;
        face = night ? config.faceColors.dark() : config.faceColors.light();
        panel = ui.column();
        panel.setPadding(ui.dp(12), ui.dp(config.panel.topPaddingDp()), ui.dp(12), ui.dp(config.panel.bottomPaddingDp()));
        panel.setBackground(ui.shape(face, config.panel.cornerDp()));
        LinearLayout top = ui.row();
        String heading = accessories ? "配件颜色" : config.heading;
        top.addView(ui.label(heading, 16, text), ui.weight(48));
        toggle = ui.link("自定义", accent, () -> {
            if (accessories) editingColors = !editingColors;
            else expanded = !expanded;
            refresh();
            if (editor.isShown() && config.has(Feature.REVEAL_ON_EXPAND)) revealEditor();
        });
        top.addView(toggle, ui.dp(96), ui.dp(48));
        panel.addView(top);
        editor = ui.column();
        groups.clear();
        if (!accessories) {
            choices = rows.presetChoices(config.presets, config.presetMargins, accent, this::selectPreset);
            panel.addView(choices);
            if (presetActions != null) panel.addView(presetActions);
            presetHint = ui.label("选择预设会替换所有分类的参数。", 12, detail);
            panel.addView(presetHint);
            addSections();
            if (!groups.containsKey(group)) {
                group = groups.keySet().iterator().next();
                part = 0;
            }
            buildCategoryStrip();
        }
        LinearLayout actions = ui.row();
        status = ui.label("修改后自动保存", 13, detail);
        actions.addView(status, ui.weight(48));
        reset = ui.link("恢复本页默认", accent, this::resetPage);
        actions.addView(reset, ui.dp(124), ui.dp(48));
        editor.addView(actions);
        if (example != null) editor.addView(example, -1, ui.dp(108));
        fields = ui.column();
        fields.setPadding(0, ui.dp(8), 0, 0);
        editor.addView(fields);
        panel.addView(editor);
        refresh();
        return panel;
    }

    private void buildCategoryStrip() {
        HorizontalScrollView strip = new HorizontalScrollView(ui.host());
        strip.setHorizontalScrollBarEnabled(false);
        strip.setHorizontalFadingEdgeEnabled(true);
        strip.setFadingEdgeLength(ui.dp(12));
        categories = ui.row();
        for (String item : groups.keySet()) {
            int width = config.has(Feature.WIDE_CATEGORY_TABS) || item.length() > 2 ? 72 : 58;
            categories.addView(ui.link(item, detail, () -> selectGroup(item)), ui.dp(width), ui.dp(48));
        }
        strip.addView(categories);
        editor.addView(strip, -1, ui.dp(52));
    }

    protected void addSections() {
        section("选择栏", () -> sectionKeys(ThemeSection.RAIL));
        section("滑杆", () -> sectionKeys(ThemeSection.SLIDER));
        section("液滴", () -> sectionKeys(ThemeSection.DROPS));
        section("按钮", () -> sectionKeys(ThemeSection.BUTTON));
        section("面板", () -> sectionKeys(ThemeSection.DOCK));
        section("弹簧", () -> sections.buildMotionSection(part, this::selectPart, fields, pageKeys,
                overlayHost, this::theme, face, text, detail, accent, menuIcon));
        section("曲线", () -> {
            rows.addCurveFields(fields, pageKeys, text, detail, accent, "press", "滑杆按压", binding.defaultPressEase());
            if (config.has(Feature.TONE_EASE)) {
                rows.addCurveFields(fields, pageKeys, text, detail, accent, "tone", "明暗过渡", binding.defaultToneEase());
            }
        });
        if (config.has(Feature.ACCESSORY_SECTION)) {
            section("配件色", () -> sections.buildAccessoryFields(fields, pageKeys, text, detail));
        }
        section("菜单", () -> sectionKeys(ThemeSection.MENU));
        section("表单", () -> sectionKeys(ThemeSection.FORM));
        section("选项行", () -> sectionKeys(ThemeSection.OPTION));
        section("输入框", () -> sectionKeys(ThemeSection.FIELD));
        section("提示", () -> sectionKeys(ThemeSection.FEEDBACK));
        section("卡片", () -> sectionKeys(ThemeSection.CARD));
    }

    private void selectPart(int index) {
        part = index;
        refresh();
    }

    protected void section(String title, Runnable bind) {
        groups.put(title, bind);
    }

    protected void sectionKeys(ThemeSection section) {
        sampleControl = sections.buildSectionKeys(section, group, part, this::selectPart,
                fields, pageKeys, overlayHost, this::theme, face, text, detail, accent, menuIcon);
    }

    protected int subTabs(String... titles) {
        return sections.addTabs(fields, titles, part, this::selectPart, detail, accent);
    }

    public View detailPreview(String name) {
        return samples.build(name, overlayHost, this::theme, face, text, accent, detail, menuIcon);
    }

    protected void slider(String key, String title, float initial, float min, float max, float step,
                          String unit, String help) {
        rows.addSlider(fields, pageKeys, text, detail, accent, key, title, initial, min, max, step, unit, help, false);
    }

    protected void fixedSlider(String key, String title, float initial, float max, float step,
                               String unit, String help) {
        rows.addSlider(fields, pageKeys, text, detail, accent, key, title, initial, 0, max, step, unit, help, true);
    }

    protected void colorField(String key, String name, int initial, String help) {
        rows.addColorField(fields, pageKeys, text, detail, key, name, initial, help);
    }

    protected void explain(String copy) {
        ui.explain(fields, copy, detail);
    }

    private void resetPage() {
        if (state.resetKeys(pageKeys, accessories)) {
            rebuild();
            persist();
            update.run();
        }
        refresh();
    }

    private void refresh() {
        boolean visibleEditor = accessories ? editingColors : expanded;
        if (summary != null) summary.setVisibility(expanded ? View.GONE : View.VISIBLE);
        toggle.setText(accessories ? editingColors ? "收起" : "展开" : expanded ? "收起参数" : "自定义");
        editor.setVisibility(visibleEditor ? View.VISIBLE : View.GONE);
        flush();
        pageKeys.clear();
        sampleControl = null;
        fields.removeAllViews();
        if (accessories) {
            if (editingColors) sections.buildAccessoryFields(fields, pageKeys, text, detail);
            return;
        }
        for (int i = 0; i < choices.getChildCount(); i++) {
            TextView choice = (TextView) choices.getChildAt(i);
            stylePresetChip(choice, (int) choice.getTag() == color("preset", -1));
        }
        if (onExample != null) {
            String name = namedPreset(false);
            if (state.hasBaselineKey("preset")) name = config.presets.nameAt(state.baselineInt("preset"));
            presetHint.setText(name == null ? "恢复本页时使用组件默认值。" : "恢复本页时使用「" + name + "」的参数。");
            String kind = expanded ? previewKind(group, part) : "全部";
            if (!kind.equals(exampleKind)) onExample.accept(kind);
            exampleKind = kind;
        }
        if (!expanded) return;
        for (int i = 0; i < categories.getChildCount(); i++) {
            TextView item = (TextView) categories.getChildAt(i);
            boolean visible = group.contentEquals(item.getText());
            item.setTextColor(visible ? accent : detail);
            item.setTypeface(visible ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            item.setSelected(visible);
            item.setPaintFlags(visible ? item.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG
                    : item.getPaintFlags() & ~Paint.UNDERLINE_TEXT_FLAG);
            if (visible) {
                HorizontalScrollView strip = (HorizontalScrollView) categories.getParent();
                strip.post(() -> strip.scrollTo(item.getLeft() - (strip.getWidth() - item.getWidth()) / 2, 0));
            }
        }
        if (preview != null) {
            preview.setVisibility(group != null && config.previewVisibleSections.contains(group) ? View.VISIBLE : View.GONE);
        }
        groups.get(group).run();
    }

    protected String previewKind(String group, int part) {
        if (group.equals("选择栏") && part == 1) return "导航";
        if (group.equals("弹簧")) {
            return switch (SpringRole.values()[part]) {
                case DROP -> "液滴";
                case DIRECT, PRESS -> "按钮";
                case EXPAND, COLLAPSE -> "面板";
                case NAV_DRAG, NAV_WIDTH, NAV_HEIGHT -> "导航";
                default -> "选择栏";
            };
        }
        return group;
    }

    private void stylePresetChip(TextView item, boolean on) {
        item.setSelected(on);
        item.setBackground(ui.shape(on ? accent : (text & 0xffffff) | 0x0e000000, 12));
        item.setTextColor(on ? Color.luminance(accent) > .18 ? 0xff111820 : Color.WHITE : text);
    }

    private void publish(boolean tracking) {
        if (!accessories && changed("preset")) {
            TextView active = choices.findViewWithTag(color("preset", 0));
            if (active != null) stylePresetChip(active, false);
            state.remove("preset");
        }
        if (group == null || !config.externalMaterialSections.contains(group)) rebuild();
        if (sampleControl != null) apply(sampleControl);
        if (tracking) {
            if (!state.isDirty()) status.setText("松手后自动保存");
            state.markDirty();
        } else {
            persist();
        }
        update.run();
    }
}
