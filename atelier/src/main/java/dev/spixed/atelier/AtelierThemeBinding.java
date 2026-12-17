package dev.spixed.atelier;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.List;

import dev.spixed.labui.EaseSpec;
import dev.spixed.labui.KeyMeta;
import dev.spixed.labui.LabState;
import dev.spixed.labui.MenuEntry;
import dev.spixed.labui.SpringRole;
import dev.spixed.labui.ThemeBinding;
import dev.spixed.labui.ThemeColor;
import dev.spixed.labui.ThemeKey;
import dev.spixed.labui.UiKit;
import dev.spixed.motion.CardStack;
import dev.spixed.motion.ChoiceRail;
import dev.spixed.motion.ComponentTheme;
import dev.spixed.motion.ComponentTheme.Key;
import dev.spixed.motion.Dock;
import dev.spixed.motion.DropRail;
import dev.spixed.motion.EntryField;
import dev.spixed.motion.Flyout;
import dev.spixed.motion.FormSheet;
import dev.spixed.motion.Level;
import dev.spixed.motion.MotionTheme;
import dev.spixed.motion.Notice;
import dev.spixed.motion.OptionRow;
import dev.spixed.motion.Pane;

/** Adapts Motion's ComponentTheme and widgets to the shared lab-ui editor. */
final class AtelierThemeBinding implements ThemeBinding<ComponentTheme> {
    private static final ComponentTheme EDITOR = ComponentTheme.builder().set(Key.TRACK_INSET, 13).build();

    @Override public KeyMeta meta(ThemeKey key) {
        Key nativeKey = toNative(key);
        return new KeyMeta(nativeKey.initial, nativeKey.min, nativeKey.max, nativeKey.step, nativeKey.unit);
    }

    @Override public int defaultColor(ThemeColor color) {
        return toNative(color).initial;
    }

    @Override public EaseSpec defaultPressEase() {
        ComponentTheme.Ease e = ComponentTheme.defaults().pressEase();
        return new EaseSpec(e.x1(), e.y1(), e.x2(), e.y2());
    }

    @Override public EaseSpec defaultToneEase() {
        ComponentTheme.Ease e = ComponentTheme.defaults().toneEase();
        return new EaseSpec(e.x1(), e.y1(), e.x2(), e.y2());
    }

    @Override public double baseOmega(SpringRole role) {
        return toNative(role).base.omega();
    }

    @Override public double baseZeta(SpringRole role) {
        return toNative(role).base.zeta();
    }

    @Override public ComponentTheme buildTheme(LabState state, float defaultRailHeight) {
        float speed = state.get("speed", 1);
        MotionTheme.Builder motion = MotionTheme.builder().strength(state.get("strength", 1)).scale(speed);
        for (MotionTheme.Role role : MotionTheme.Role.values()) {
            SpringRole labRole = toLab(role);
            if (!state.changed(labRole.name() + ".w") && !state.changed(labRole.name() + ".z")) continue;
            double omega = state.get(labRole.name() + ".w", (float) role.base.omega());
            double zeta = state.get(labRole.name() + ".z", (float) role.base.zeta());
            motion.override(role, omega * speed, zeta);
        }
        ComponentTheme.Builder builder = ComponentTheme.builder().motion(motion.build());
        for (Key key : Key.values()) {
            ThemeKey labKey = toLab(key);
            builder.set(key, state.number(labKey, this, defaultRailHeight));
        }
        for (ComponentTheme.Color token : ComponentTheme.Color.values()) {
            ThemeColor labColor = toLab(token);
            builder.color(token, state.color(labColor.name(), token.initial));
        }
        EaseSpec press = state.ease("press", defaultPressEase());
        EaseSpec tone = state.ease("tone", defaultToneEase());
        builder.pressEase(new ComponentTheme.Ease(press.x1(), press.y1(), press.x2(), press.y2()));
        builder.toneEase(new ComponentTheme.Ease(tone.x1(), tone.y1(), tone.x2(), tone.y2()));
        return builder.build();
    }

    @Override public float get(ComponentTheme theme, ThemeKey key) {
        return theme.get(toNative(key));
    }

    @Override public void applyTheme(View view, ComponentTheme theme, View skipRoot, View previewRoot) {
        if (view == skipRoot) {
            if (previewRoot != null) applyTheme(previewRoot, theme, null, null);
            return;
        }
        if (view instanceof ChoiceRail rail) {
            rail.applyTheme(theme);
            if (!rail.isVertical()) setHeight(view, theme, Key.RAIL_HEIGHT);
            return;
        }
        if (view instanceof Level level) {
            level.applyTheme(theme);
            setHeight(view, theme, Key.SLIDER_HEIGHT);
        } else if (view instanceof DropRail drops) {
            drops.applyTheme(theme);
            setHeight(view, theme, Key.DROP_HEIGHT);
        } else if (view instanceof Dock dock) dock.applyTheme(theme);
        else if (view instanceof CardStack cards) cards.applyTheme(theme);
        else if (view instanceof EntryField entry) entry.applyTheme(theme);
        else if (view instanceof OptionRow option) option.applyTheme(theme);
        else if (view instanceof Pane pane) pane.applyTheme(theme);
        if (view instanceof ViewGroup parent) {
            for (int i = 0; i < parent.getChildCount(); i++) {
                applyTheme(parent.getChildAt(i), theme, skipRoot, previewRoot);
            }
        }
    }

    private static void setHeight(View view, ComponentTheme theme, Key key) {
        int h = Math.round(theme.get(key) * view.getResources().getDisplayMetrics().density);
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params != null && params.height != h) {
            params.height = h;
            view.setLayoutParams(params);
        }
    }

    @Override public SeekBar createEditorSlider(Activity host, int accent, int text, String title) {
        Level control = new Level(host);
        control.applyTheme(EDITOR);
        control.deferToScroll(true);
        control.clearDetent();
        control.setContentDescription(title);
        control.palette(accent, (text & 0xffffff) | 0x20000000);
        return control;
    }

    @Override public SeekBar createSampleSlider(Activity host, int accent, int text) {
        Level sample = new Level(host);
        sample.deferToScroll(true);
        sample.setProgress(35);
        sample.palette(accent, (text & 0xffffff) | 0x20000000);
        return sample;
    }

    @Override public View createSampleDrops(Activity host, int accent, int text) {
        DropRail sample = new DropRail(host, 5);
        sample.select(2, false);
        sample.palette(accent, (text & 0xffffff) | 0x50000000);
        return sample;
    }

    @Override public void showMenu(FrameLayout overlayHost, ComponentTheme theme, int face, int text, int accent,
                                   View anchor, List<MenuEntry> entries) {
        Flyout menu = new Flyout(overlayHost, theme, face, text, accent);
        for (MenuEntry entry : entries) {
            menu.item(entry.label(), entry.icon(), entry.selected(), entry.onSelect());
        }
        menu.show(anchor);
    }

    @Override public void showSampleForm(FrameLayout overlayHost, ComponentTheme theme, int face, int text, int accent) {
        FormSheet sheet = new FormSheet(overlayHost, theme, "显示选项", face, text, accent);
        sheet.group("排列方式");
        sheet.option("按名称", OptionRow.Kind.RADIO, true, () -> { });
        sheet.option("按时间", OptionRow.Kind.RADIO, false, () -> { });
        sheet.group("内容");
        sheet.option("显示说明", OptionRow.Kind.SWITCH, true, () -> { });
        sheet.option("完成", OptionRow.Kind.ACTION, false, sheet::dismiss);
        sheet.show();
    }

    @Override public View createSampleOptionRow(Activity host, int text, int accent) {
        OptionRow row = new OptionRow(host, "显示相册", OptionRow.Kind.SWITCH);
        row.palette(text, accent);
        row.icon(host.getDrawable(android.R.drawable.ic_menu_gallery));
        return row;
    }

    @Override public View createSampleEntryField(Activity host) {
        EntryField field = new EntryField(host);
        field.search(true);
        field.input().setHint("搜索预设");
        return field;
    }

    @Override public void showSampleNotice(Activity host, FrameLayout overlayHost, ComponentTheme theme, int bottomMarginPx) {
        Notice notice = new Notice(host);
        notice.applyTheme(theme);
        notice.show(overlayHost, "已应用当前主题", bottomMarginPx);
    }

    @Override public View createSampleCardStack(Activity host, int face, int accent, int detail, UiKit ui) {
        CardStack stack = new CardStack(host);
        int[] surfaces = {face, accent, detail};
        String[] titles = {"第一张", "第二张", "第三张"};
        for (int i = 0; i < titles.length; i++) {
            int ink = Color.luminance(surfaces[i]) > .18 ? Color.BLACK : Color.WHITE;
            TextView card = ui.label(titles[i], 16, ink);
            card.setBackground(ui.shape(surfaces[i], 14));
            card.setGravity(Gravity.CENTER);
            card.setMinHeight(ui.dp(84));
            stack.addView(card, -1, -2);
        }
        stack.select(1, false);
        stack.setOnClickListener(v -> stack.select((stack.selected() + 1) % stack.getChildCount(), true));
        return stack;
    }

    private static Key toNative(ThemeKey key) {
        return Key.valueOf(key.name());
    }

    private static ComponentTheme.Color toNative(ThemeColor color) {
        return ComponentTheme.Color.valueOf(color.name());
    }

    private static MotionTheme.Role toNative(SpringRole role) {
        return MotionTheme.Role.valueOf(role.name());
    }

    /** Exhaustive compile-time check ensuring every Motion key has a lab-ui counterpart. */
    private static ThemeKey toLab(Key key) {
        return switch (key) {
            case RAIL_HEIGHT -> ThemeKey.RAIL_HEIGHT;
            case ITEM_WIDTH -> ThemeKey.ITEM_WIDTH;
            case OUTER_CORNER -> ThemeKey.OUTER_CORNER;
            case LENS_CORNER -> ThemeKey.LENS_CORNER;
            case LABEL_SIZE -> ThemeKey.LABEL_SIZE;
            case NAV_SIZE -> ThemeKey.NAV_SIZE;
            case ICON_SIZE -> ThemeKey.ICON_SIZE;
            case INSET -> ThemeKey.INSET;
            case ICON_PADDING -> ThemeKey.ICON_PADDING;
            case SEGMENT_GAP -> ThemeKey.SEGMENT_GAP;
            case SWELL -> ThemeKey.SWELL;
            case FOLLOW -> ThemeKey.FOLLOW;
            case NAV_ZOOM -> ThemeKey.NAV_ZOOM;
            case LABEL_ZOOM -> ThemeKey.LABEL_ZOOM;
            case SLIDER_HEIGHT -> ThemeKey.SLIDER_HEIGHT;
            case TRACK_INSET -> ThemeKey.TRACK_INSET;
            case TRACK_WIDTH -> ThemeKey.TRACK_WIDTH;
            case PRESSED_WIDTH -> ThemeKey.PRESSED_WIDTH;
            case THUMB_RADIUS -> ThemeKey.THUMB_RADIUS;
            case THUMB_GROWTH -> ThemeKey.THUMB_GROWTH;
            case THUMB_SHADOW -> ThemeKey.THUMB_SHADOW;
            case SNAP -> ThemeKey.SNAP;
            case HAPTIC -> ThemeKey.HAPTIC;
            case MARK_RADIUS -> ThemeKey.MARK_RADIUS;
            case MARK_HIDE -> ThemeKey.MARK_HIDE;
            case PRESS_MS -> ThemeKey.PRESS_MS;
            case DROP_HEIGHT -> ThemeKey.DROP_HEIGHT;
            case DOT_RADIUS -> ThemeKey.DOT_RADIUS;
            case MAX_GAP -> ThemeKey.MAX_GAP;
            case STOP_SCALE -> ThemeKey.STOP_SCALE;
            case STRETCH -> ThemeKey.STRETCH;
            case PRESS_GROWTH -> ThemeKey.PRESS_GROWTH;
            case EDGE_WIDTH -> ThemeKey.EDGE_WIDTH;
            case EDGE_LIFT -> ThemeKey.EDGE_LIFT;
            case LOW -> ThemeKey.LOW;
            case MIDDLE -> ThemeKey.MIDDLE;
            case HIGH -> ThemeKey.HIGH;
            case MIN_HEIGHT -> ThemeKey.MIN_HEIGHT;
            case TOP_GAP -> ThemeKey.TOP_GAP;
            case DOCK_CORNER -> ThemeKey.DOCK_CORNER;
            case TOP_PADDING -> ThemeKey.TOP_PADDING;
            case GRIP_HEIGHT -> ThemeKey.GRIP_HEIGHT;
            case GRIP_WIDTH -> ThemeKey.GRIP_WIDTH;
            case BAR_HEIGHT -> ThemeKey.BAR_HEIGHT;
            case GRIP_OFFSET -> ThemeKey.GRIP_OFFSET;
            case PROJECTION -> ThemeKey.PROJECTION;
            case VELOCITY -> ThemeKey.VELOCITY;
            case SHADE_GAIN -> ThemeKey.SHADE_GAIN;
            case TOP_BLUR -> ThemeKey.TOP_BLUR;
            case TOP_RAMP -> ThemeKey.TOP_RAMP;
            case BOTTOM_BLUR -> ThemeKey.BOTTOM_BLUR;
            case BOTTOM_RAMP -> ThemeKey.BOTTOM_RAMP;
            case SOLID_RAMP -> ThemeKey.SOLID_RAMP;
            case GLOW_MAX -> ThemeKey.GLOW_MAX;
            case GLOW_DELAY -> ThemeKey.GLOW_DELAY;
            case GLOW_IN -> ThemeKey.GLOW_IN;
            case GLOW_OUT -> ThemeKey.GLOW_OUT;
            case SHADE_ENTER -> ThemeKey.SHADE_ENTER;
            case INK_ENTER -> ThemeKey.INK_ENTER;
            case LIGHT_RETURN -> ThemeKey.LIGHT_RETURN;
            case TRANSITION_MS -> ThemeKey.TRANSITION_MS;
            case COLUMNS -> ThemeKey.COLUMNS;
            case ROWS -> ThemeKey.ROWS;
            case LUMA_MIX -> ThemeKey.LUMA_MIX;
            case FLYOUT_WIDTH -> ThemeKey.FLYOUT_WIDTH;
            case FLYOUT_MARGIN -> ThemeKey.FLYOUT_MARGIN;
            case FLYOUT_PADDING -> ThemeKey.FLYOUT_PADDING;
            case FLYOUT_ELEVATION -> ThemeKey.FLYOUT_ELEVATION;
            case FLYOUT_CORNER -> ThemeKey.FLYOUT_CORNER;
            case FLYOUT_ANCHOR -> ThemeKey.FLYOUT_ANCHOR;
            case FORM_MAX_WIDTH -> ThemeKey.FORM_MAX_WIDTH;
            case FORM_MAX_HEIGHT -> ThemeKey.FORM_MAX_HEIGHT;
            case FORM_PADDING -> ThemeKey.FORM_PADDING;
            case FORM_TOP_PADDING -> ThemeKey.FORM_TOP_PADDING;
            case FORM_BOTTOM_PADDING -> ThemeKey.FORM_BOTTOM_PADDING;
            case FORM_TITLE -> ThemeKey.FORM_TITLE;
            case FORM_GROUP_TEXT -> ThemeKey.FORM_GROUP_TEXT;
            case FORM_GROUP_GAP -> ThemeKey.FORM_GROUP_GAP;
            case OPTION_HEIGHT -> ThemeKey.OPTION_HEIGHT;
            case OPTION_TEXT -> ThemeKey.OPTION_TEXT;
            case OPTION_CORNER -> ThemeKey.OPTION_CORNER;
            case OPTION_ICON -> ThemeKey.OPTION_ICON;
            case OPTION_ICON_GAP -> ThemeKey.OPTION_ICON_GAP;
            case OPTION_PADDING -> ThemeKey.OPTION_PADDING;
            case FIELD_HEIGHT -> ThemeKey.FIELD_HEIGHT;
            case FIELD_CORNER -> ThemeKey.FIELD_CORNER;
            case FIELD_TEXT -> ThemeKey.FIELD_TEXT;
            case FIELD_STROKE -> ThemeKey.FIELD_STROKE;
            case FIELD_PADDING -> ThemeKey.FIELD_PADDING;
            case NOTICE_TEXT -> ThemeKey.NOTICE_TEXT;
            case NOTICE_MAX_WIDTH -> ThemeKey.NOTICE_MAX_WIDTH;
            case NOTICE_CORNER -> ThemeKey.NOTICE_CORNER;
            case NOTICE_TIMEOUT -> ThemeKey.NOTICE_TIMEOUT;
            case NOTICE_PADDING_X -> ThemeKey.NOTICE_PADDING_X;
            case NOTICE_PADDING_Y -> ThemeKey.NOTICE_PADDING_Y;
            case NOTICE_MARGIN -> ThemeKey.NOTICE_MARGIN;
            case NOTICE_BOTTOM -> ThemeKey.NOTICE_BOTTOM;
            case CARD_SCALE -> ThemeKey.CARD_SCALE;
            case CARD_STEP -> ThemeKey.CARD_STEP;
            case CARD_OFFSET -> ThemeKey.CARD_OFFSET;
            case CARD_SWIPE_RANGE -> ThemeKey.CARD_SWIPE_RANGE;
        };
    }

    /** Exhaustive compile-time check ensuring every Motion color has a lab-ui counterpart. */
    private static ThemeColor toLab(ComponentTheme.Color color) {
        return switch (color) {
            case THUMB -> ThemeColor.THUMB;
            case THUMB_EDGE -> ThemeColor.THUMB_EDGE;
            case MARK -> ThemeColor.MARK;
            case GRIP -> ThemeColor.GRIP;
            case GLOW -> ThemeColor.GLOW;
            case TOP_DAY -> ThemeColor.TOP_DAY;
            case TOP_NIGHT -> ThemeColor.TOP_NIGHT;
            case BOTTOM_DAY -> ThemeColor.BOTTOM_DAY;
            case BOTTOM_NIGHT -> ThemeColor.BOTTOM_NIGHT;
            case FLYOUT_VEIL -> ThemeColor.FLYOUT_VEIL;
            case FIELD_SURFACE -> ThemeColor.FIELD_SURFACE;
            case FIELD_TEXT_COLOR -> ThemeColor.FIELD_TEXT_COLOR;
            case FIELD_ACCENT -> ThemeColor.FIELD_ACCENT;
            case NOTICE_SURFACE -> ThemeColor.NOTICE_SURFACE;
            case NOTICE_TEXT_COLOR -> ThemeColor.NOTICE_TEXT_COLOR;
        };
    }

    /** Exhaustive compile-time check ensuring every Motion spring role has a lab-ui counterpart. */
    private static SpringRole toLab(MotionTheme.Role role) {
        return switch (role) {
            case PRESS -> SpringRole.PRESS;
            case DIRECT -> SpringRole.DIRECT;
            case DROP -> SpringRole.DROP;
            case SELECT -> SpringRole.SELECT;
            case DRAG -> SpringRole.DRAG;
            case NAV_DRAG -> SpringRole.NAV_DRAG;
            case NAV_WIDTH -> SpringRole.NAV_WIDTH;
            case NAV_HEIGHT -> SpringRole.NAV_HEIGHT;
            case REVEAL -> SpringRole.REVEAL;
            case STRETCH -> SpringRole.STRETCH;
            case SQUEEZE -> SpringRole.SQUEEZE;
            case EXPAND -> SpringRole.EXPAND;
            case COLLAPSE -> SpringRole.COLLAPSE;
        };
    }
}
