package dev.spixed.atelier.lab;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.FrameLayout;

import java.util.List;

import dev.spixed.labui.BaseLabThemeBinding;
import dev.spixed.labui.EaseSpec;
import dev.spixed.labui.KeyMeta;
import dev.spixed.labui.MenuEntry;
import dev.spixed.labui.SpringRole;
import dev.spixed.labui.ThemeColor;
import dev.spixed.labui.ThemeKey;
import dev.spixed.labui.UiKit;
import dev.spixed.atelier.CardStack;
import dev.spixed.atelier.ChoiceRail;
import dev.spixed.atelier.CodeField;
import dev.spixed.atelier.ComponentTheme;
import dev.spixed.atelier.ComponentTheme.Ease;
import dev.spixed.atelier.ComponentTheme.Key;
import dev.spixed.atelier.Dock;
import dev.spixed.atelier.DropRail;
import dev.spixed.atelier.EntryField;
import dev.spixed.atelier.Flyout;
import dev.spixed.atelier.FormSheet;
import dev.spixed.atelier.InputPrompt;
import dev.spixed.atelier.Level;
import dev.spixed.atelier.MotionTheme;
import dev.spixed.atelier.Notice;
import dev.spixed.atelier.OptionRow;
import dev.spixed.atelier.OptionRow.Kind;
import dev.spixed.atelier.Pane;
import dev.spixed.atelier.SwipePager;

/** The two AARs expose distinct concrete types. The shared mirror tests check the enum names. */
final class AtelierThemeBinding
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
        else if (view instanceof SwipePager pager) pager.applyTheme(theme);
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
        FormSheet sheet = new FormSheet(overlay, theme, SAMPLE_FORM_TITLE, AtelierUi.formBackground(face), text, accent);
        sheet.fitContent(true);
        populateDisplayOptions(sheet::group, sheet::option, sheet::optionCards, Kind.RADIO, Kind.SWITCH);
        CodeField code = new CodeField(overlay.getContext());
        code.applyTheme(theme);
        code.setHint("控制码");
        int error = Ink.legible(0xffbf3445, face);
        code.palette(face, Ink.mix(face, text, .26f), accent, error, text);
        code.onComplete(value -> {
            if (!"123456".equals(value)) code.setError("控制码有误，请重试");
        });
        sheet.group("控制码 · 123 456", "清空", code::clear);
        sheet.content().addView(code, -1, -2);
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
        return row.card(true).icon(icon);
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

    @Override public View createSampleCardStack(Activity host, int face, int accent, int detail, UiKit ui) {
        CardStack stack = new CardStack(host);
        return sampleCards(stack, stack::selected, stack::select, face, accent, detail, ui);
    }
}
