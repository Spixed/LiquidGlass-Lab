package dev.spixed.lakestudio;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.List;

import dev.spixed.labui.BaseLabThemeBinding;
import dev.spixed.labui.EaseSpec;
import dev.spixed.labui.KeyMeta;
import dev.spixed.labui.MenuEntry;
import dev.spixed.labui.SpringRole;
import dev.spixed.labui.ThemeColor;
import dev.spixed.labui.ThemeKey;
import dev.spixed.labui.UiKit;
import dev.spixed.prism.CardStack;
import dev.spixed.prism.ChoiceRail;
import dev.spixed.prism.ComponentTheme;
import dev.spixed.prism.ComponentTheme.Ease;
import dev.spixed.prism.ComponentTheme.Key;
import dev.spixed.prism.Dock;
import dev.spixed.prism.DropRail;
import dev.spixed.prism.EntryField;
import dev.spixed.prism.Flyout;
import dev.spixed.prism.FormSheet;
import dev.spixed.prism.InputPrompt;
import dev.spixed.prism.Level;
import dev.spixed.prism.MotionTheme;
import dev.spixed.prism.Notice;
import dev.spixed.prism.Optics;
import dev.spixed.prism.OptionRow;
import dev.spixed.prism.OptionRow.Kind;
import dev.spixed.prism.Pane;

/** The two AARs expose distinct concrete types. The shared mirror tests check the enum names. */
final class StudioThemeBinding
        extends BaseLabThemeBinding<ComponentTheme, MotionTheme.Builder, ComponentTheme.Builder, Level> {
    private static final ComponentTheme EDITOR = ComponentTheme.builder().set(Key.TRACK_INSET, 13).build();

    @Override public KeyMeta meta(ThemeKey key) {
        Key nativeKey = Key.valueOf(key.name());
        return new KeyMeta(nativeKey.initial, nativeKey.min, nativeKey.max, nativeKey.step, nativeKey.unit);
    }

    @Override public float get(ComponentTheme theme, ThemeKey key) {
        return theme.get(Key.valueOf(key.name()));
    }

    @Override public int defaultColor(ThemeColor color) {
        return ComponentTheme.Color.valueOf(color.name()).initial;
    }

    private static EaseSpec toLab(Ease ease) {
        return new EaseSpec(ease.x1(), ease.y1(), ease.x2(), ease.y2());
    }

    private static Ease toNative(EaseSpec ease) {
        return new Ease(ease.x1(), ease.y1(), ease.x2(), ease.y2());
    }

    @Override public EaseSpec defaultPressEase() { return toLab(ComponentTheme.defaults().pressEase()); }
    @Override public EaseSpec defaultToneEase() { return toLab(ComponentTheme.defaults().toneEase()); }

    @Override public double baseOmega(SpringRole role) {
        return MotionTheme.Role.valueOf(role.name()).base.omega();
    }

    @Override public double baseZeta(SpringRole role) {
        return MotionTheme.Role.valueOf(role.name()).base.zeta();
    }

    @Override protected MotionTheme.Builder newMotion(float strength, float speed) {
        return MotionTheme.builder().strength(strength).scale(speed);
    }

    @Override protected void overrideSpring(MotionTheme.Builder motion, SpringRole role, double omega, double zeta) {
        motion.override(MotionTheme.Role.valueOf(role.name()), omega, zeta);
    }

    @Override protected ComponentTheme.Builder newTheme(MotionTheme.Builder motion) {
        return ComponentTheme.builder().motion(motion.build());
    }

    @Override protected void setNumber(ComponentTheme.Builder builder, ThemeKey key, float value) {
        builder.set(Key.valueOf(key.name()), value);
    }

    @Override protected void setColor(ComponentTheme.Builder builder, ThemeColor color, int argb) {
        builder.color(ComponentTheme.Color.valueOf(color.name()), argb);
    }

    @Override protected ComponentTheme finishTheme(ComponentTheme.Builder builder, EaseSpec press, EaseSpec tone) {
        return builder.pressEase(toNative(press)).toneEase(toNative(tone)).build();
    }

    @Override protected boolean applySingle(View view, ComponentTheme theme) {
        if (view instanceof ChoiceRail rail) {
            rail.applyTheme(theme);
            if (!rail.isVertical()) setHeight(view, theme, ThemeKey.RAIL_HEIGHT);
            return false;
        }
        if (view instanceof Level level) {
            level.applyTheme(theme);
            setHeight(view, theme, ThemeKey.SLIDER_HEIGHT);
        } else if (view instanceof DropRail drops) {
            drops.applyTheme(theme);
            setHeight(view, theme, ThemeKey.DROP_HEIGHT);
        } else if (view instanceof Dock dock) dock.applyTheme(theme);
        else if (view instanceof CardStack cards) cards.applyTheme(theme);
        else if (view instanceof EntryField entry) entry.applyTheme(theme);
        else if (view instanceof OptionRow option) option.applyTheme(theme);
        else if (view instanceof Pane pane) pane.applyTheme(theme);
        return true;
    }

    @Override protected Level newSlider(Activity host, int accent, int trough) {
        Level level = new Level(host);
        level.deferToScroll(true);
        level.palette(accent, trough);
        return level;
    }

    @Override protected void prepareEditorSlider(Level control) {
        control.applyTheme(EDITOR);
        control.clearDetent();
    }

    @Override protected View newDrops(Activity host, int count, int selected, int accent, int idle) {
        DropRail drops = new DropRail(host, count);
        drops.select(selected, false);
        drops.palette(accent, idle);
        return drops;
    }

    @Override public void showMenu(FrameLayout overlay, ComponentTheme theme, int face, int text, int accent,
                                   View anchor, List<MenuEntry> entries) {
        Flyout menu = new Flyout(overlay, theme, face, text, accent);
        populateMenu(entries, menu::item);
        menu.show(anchor);
    }

    @Override public Runnable prepareSampleForm(FrameLayout overlay, ComponentTheme theme, int face, int text,
                                                int accent, Runnable closed) {
        FormSheet sheet = new FormSheet(overlay, theme, SAMPLE_FORM_TITLE, face, text, accent);
        sheet.fitContent(true);
        populateDisplayOptions(sheet::group, sheet::option, sheet::optionCards, Kind.RADIO, Kind.SWITCH);
        sheet.option("完成", Kind.ACTION, false, sheet::dismiss);
        sheet.onClosed(closed);
        return sheet::show;
    }

    @Override public Runnable prepareSamplePrompt(FrameLayout overlay, ComponentTheme theme, int face, int text,
            int accent, java.util.function.BiConsumer<String, Boolean> onConfirm, Runnable closed) {
        InputPrompt prompt = new InputPrompt(overlay, theme, SAMPLE_PROMPT_TITLE, face, text, accent);
        prompt.input().setText(SAMPLE_PROMPT_TITLE);
        prompt.option("添加到常用相册", false);
        prompt.onConfirm(onConfirm);
        prompt.onClosed(closed);
        return prompt::show;
    }

    @Override protected View newSwitchRow(Activity host, String label, Drawable icon, int text, int accent) {
        OptionRow row = new OptionRow(host, label, Kind.SWITCH);
        row.palette(text, accent);
        return row.icon(icon);
    }

    @Override protected View newSearchField(Activity host, String hint) {
        EntryField field = new EntryField(host);
        field.search(true);
        field.input().setHint(hint);
        return field;
    }

    @Override protected void showNotice(Activity host, FrameLayout overlay, ComponentTheme theme,
                                        String message, int bottomMarginPx) {
        Notice notice = new Notice(host);
        notice.applyTheme(theme);
        notice.show(overlay, message, bottomMarginPx);
    }

    @Override protected View cardSurface(TextView label, int color, UiKit ui) {
        Pane glass = new Pane(label.getContext());
        glass.corners(18);
        glass.material(Optics.clear((color & 0xffffff) | 0x80000000));
        glass.addView(label, -1, -2);
        return glass;
    }

    @Override public View createSampleCardStack(Activity host, int face, int accent, int detail, UiKit ui) {
        CardStack stack = new CardStack(host);
        return sampleCards(stack, stack::selected, stack::select, face, accent, detail, ui);
    }
}
