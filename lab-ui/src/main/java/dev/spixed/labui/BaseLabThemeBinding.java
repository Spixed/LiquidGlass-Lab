package dev.spixed.labui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

/** Shared editor semantics. Each demo supplies the concrete builders and final widget classes. */
public abstract class BaseLabThemeBinding<T, MotionBuilder, ThemeBuilder, Slider extends SeekBar>
        implements ThemeBinding<T> {
    protected abstract MotionBuilder newMotion(float strength, float speed);
    protected abstract void overrideSpring(MotionBuilder motion, SpringRole role, double omega, double zeta);
    protected abstract ThemeBuilder newTheme(MotionBuilder motion);
    protected abstract void setNumber(ThemeBuilder builder, ThemeKey key, float value);
    protected abstract void setColor(ThemeBuilder builder, ThemeColor color, int argb);
    protected abstract T finishTheme(ThemeBuilder builder, EaseSpec press, EaseSpec tone);

    @Override public final T buildTheme(LabState state, float defaultRailHeight) {
        float speed = state.get("speed", 1);
        MotionBuilder motion = newMotion(state.get("strength", 1), speed);
        for (SpringRole role : SpringRole.values()) {
            if (!state.changed(role.omegaKey) && !state.changed(role.zetaKey)) continue;
            double omega = state.get(role.omegaKey, (float) baseOmega(role));
            double zeta = state.get(role.zetaKey, (float) baseZeta(role));
            // Explicit overrides bypass the core's global speed multiplier.
            overrideSpring(motion, role, omega * speed, zeta);
        }
        ThemeBuilder builder = newTheme(motion);
        // Only the rail height has a demo-specific default. Let the core supply other unedited values.
        for (ThemeKey key : ThemeKey.values()) {
            if (key == ThemeKey.RAIL_HEIGHT || state.changed(key.name())) {
                setNumber(builder, key, state.number(key, this, defaultRailHeight));
            }
        }
        for (ThemeColor color : ThemeColor.values()) {
            if (state.changed(color.name())) {
                setColor(builder, color, state.color(color.name(), defaultColor(color)));
            }
        }
        return finishTheme(builder, state.ease("press", defaultPressEase()), state.ease("tone", defaultToneEase()));
    }

    /** Return false for widgets that manage their own children, such as choice rails. */
    protected abstract boolean applySingle(View view, T theme);

    @Override public final void applyTheme(View view, T theme, View skipRoot, View previewRoot) {
        if (view == skipRoot) {
            if (previewRoot != null) applyTheme(previewRoot, theme, null, null);
            return;
        }
        if (applySingle(view, theme) && view instanceof ViewGroup parent) {
            for (int i = 0; i < parent.getChildCount(); i++) {
                applyTheme(parent.getChildAt(i), theme, skipRoot, previewRoot);
            }
        }
    }

    protected final void setHeight(View view, T theme, ThemeKey key) {
        int height = Math.round(get(theme, key) * view.getResources().getDisplayMetrics().density);
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params != null && params.height != height) {
            params.height = height;
            view.setLayoutParams(params);
        }
    }

    protected abstract Slider newSlider(Activity host, int accent, int trough);
    protected abstract void prepareEditorSlider(Slider control);
    protected abstract View newDrops(Activity host, int count, int selected, int accent, int idle);
    protected abstract View newSwitchRow(Activity host, String label, Drawable icon, int text, int accent);
    protected abstract View newSearchField(Activity host, String hint);
    protected abstract void showNotice(Activity host, FrameLayout overlay, T theme, String message, int bottomMarginPx);

    private Slider slider(Activity host, int accent, int text) {
        return newSlider(host, accent, (text & 0xffffff) | 0x20000000);
    }

    @Override public final SeekBar createEditorSlider(Activity host, int accent, int text, String title) {
        Slider control = slider(host, accent, text);
        prepareEditorSlider(control);
        control.setContentDescription(title);
        return control;
    }

    @Override public final SeekBar createSampleSlider(Activity host, int accent, int text) {
        Slider sample = slider(host, accent, text);
        sample.setProgress(35);
        return sample;
    }

    @Override public final View createSampleDrops(Activity host, int accent, int text) {
        return newDrops(host, 5, 2, accent, (text & 0xffffff) | 0x50000000);
    }

    @Override public final View createSampleOptionRow(Activity host, int text, int accent) {
        return newSwitchRow(host, "显示相册", host.getDrawable(android.R.drawable.ic_menu_gallery), text, accent);
    }

    @Override public final View createSampleEntryField(Activity host) {
        return newSearchField(host, "搜索预设");
    }

    @Override public final void showSampleNotice(Activity host, FrameLayout overlay, T theme, int bottomMarginPx) {
        showNotice(host, overlay, theme, "已应用当前主题", bottomMarginPx);
    }

    @FunctionalInterface
    protected interface MenuItem {
        void add(String label, Drawable icon, boolean selected, Runnable action);
    }

    protected static void populateMenu(List<MenuEntry> entries, MenuItem item) {
        for (MenuEntry entry : entries) {
            item.add(entry.label(), entry.icon(), entry.selected(), entry.onSelect());
        }
    }

    @FunctionalInterface
    protected interface FormOption<K> {
        void add(String label, K kind, boolean checked, Runnable action);
    }

    protected static final String SAMPLE_FORM_TITLE = "显示选项";

    protected static <K> void populateDisplayOptions(Consumer<String> group, FormOption<K> option,
                                                     Consumer<Boolean> cards, K radio, K toggle) {
        group.accept("排列方式");
        cards.accept(true);
        option.add("按名称", radio, true, () -> { });
        option.add("按时间", radio, false, () -> { });
        cards.accept(false);
        group.accept("内容");
        option.add("显示说明", toggle, true, () -> { });
    }

    @FunctionalInterface
    protected interface CardSelection {
        void select(int index, boolean animate);
    }

    protected View cardSurface(TextView label, int color, UiKit ui) {
        label.setBackground(ui.shape(color | 0xff000000, 14));
        return label;
    }

    protected final View sampleCards(FrameLayout stack, IntSupplier selected, CardSelection selection,
                                     int face, int accent, int detail, UiKit ui) {
        int[] surfaces = {face, accent, detail};
        String[] titles = {"第一张", "第二张", "第三张"};
        for (int i = 0; i < titles.length; i++) {
            int ink = Color.luminance(surfaces[i]) > .18 ? Color.BLACK : Color.WHITE;
            TextView card = ui.label(titles[i], 16, ink);
            card.setGravity(Gravity.CENTER);
            card.setMinHeight(ui.dp(84));
            stack.addView(cardSurface(card, surfaces[i], ui), -1, -2);
        }
        selection.select(1, false);
        stack.setOnClickListener(v -> selection.select((selected.getAsInt() + 1) % stack.getChildCount(), true));
        return stack;
    }
}
