package dev.spixed.atelier;

import static android.graphics.Color.blue;
import static android.graphics.Color.green;
import static android.graphics.Color.red;
import static android.graphics.Color.rgb;

import android.view.animation.PathInterpolator;
import androidx.annotation.NonNull;
import java.util.EnumMap;
import java.util.Objects;

/** Immutable, per-view component sizes, timings and colors. Parent layout constraints take priority. */
public final class ComponentTheme {
    /** Related controls. FADE and TONE apply to Prism only. */
    public enum Section {
        RAIL(false), SLIDER(false), DROPS(false), BUTTON(false), DOCK(false),
        FADE(true), TONE(true),
        MENU(false), FORM(false), OPTION(false), FIELD(false), FEEDBACK(false), CARD(false), GESTURE(false);

        private final boolean prismOnly;
        Section(boolean prismOnly) { this.prismOnly = prismOnly; }
        /** True for sections whose keys affect Prism rendering only and have no effect in Motion. */
        public boolean isPrismOnly() { return prismOnly; }
    }

    /** Numeric controls. Each declares its unit, inclusive range and suggested editor increment. */
    public enum Key {
        /** Preferred height and vertical touch area. dp, 36 to 96, default 52. */
        RAIL_HEIGHT(Section.RAIL, 52f, 36f, 96f, 1f, "dp"),
        /** Preferred item width before parent constraints. dp, 48 to 180, default 96. */
        ITEM_WIDTH(Section.RAIL, 96f, 48f, 180f, 1f, "dp"),
        /** Outer radius capped at half the shorter side. dp, 0 to 56, default 18 in Motion, 48 in Prism. */
        OUTER_CORNER(Section.RAIL, RailBase.OUTER_CORNER, 0f, 56f, 1f, "dp"),
        /** Indicator radius and label mask. dp, 0 to 56, default 14 in Motion, 48 in Prism. */
        LENS_CORNER(Section.RAIL, RailBase.LENS_CORNER, 0f, 56f, 1f, "dp"),
        /** Single-line segment text. sp, 9 to 22, default 13. */
        LABEL_SIZE(Section.RAIL, 13f, 9f, 22f, .5f, "sp"),
        /** Single-line navigation text. sp, 8 to 18, default 11. */
        NAV_SIZE(Section.RAIL, 11f, 8f, 18f, .5f, "sp"),
        /** Icon box limited by available text space. dp, 10 to 36, default 22. */
        ICON_SIZE(Section.RAIL, 22f, 10f, 36f, 1f, "dp"),
        /** Navigation inset used by layout and hit testing. dp, 0 to 10, default 3. */
        INSET(Section.RAIL, 3f, 0f, 10f, .5f, "dp"),
        /** Icon to label gap. dp, 0 to 10, default 3. */
        ICON_PADDING(Section.RAIL, 3f, 0f, 10f, .5f, "dp"),
        /** Segment indicator inset. dp, 0 to 10, default 3 in Motion, 0 in Prism. */
        SEGMENT_GAP(Section.RAIL, RailBase.SEGMENT_GAP, 0f, 10f, .5f, "dp"),
        /** Pressed indicator growth in each dimension. dp, 0 to 32, default 16. */
        SWELL(Section.RAIL, 16f, 0f, 32f, 1f, "dp"),
        /** Fraction of travel applied to the label. ratio, 0 to 1, default .24. */
        FOLLOW(Section.RAIL, .24f, 0f, 1f, .01f, "ratio"),
        /** Navigation label growth. ratio, 0 to .5, default .2. */
        NAV_ZOOM(Section.RAIL, .2f, 0f, .5f, .01f, "ratio"),
        /** Segment label growth. ratio, 0 to .5, default .1. */
        LABEL_ZOOM(Section.RAIL, .1f, 0f, .5f, .01f, "ratio"),
        /** Minimum measured touch area. dp, 32 to 96, default 48. */
        SLIDER_HEIGHT(Section.SLIDER, 48f, 32f, 96f, 1f, "dp"),
        /** Track ends and touch mapping. dp, 8 to 36, default 20. */
        TRACK_INSET(Section.SLIDER, 20f, 8f, 36f, 1f, "dp"),
        /** Total resting thickness. dp, 1 to 24, default 8. */
        TRACK_WIDTH(Section.SLIDER, 8f, 1f, 24f, .5f, "dp"),
        /** Total pressed thickness. dp, 1 to 32, default 16. */
        PRESSED_WIDTH(Section.SLIDER, 16f, 1f, 32f, .5f, "dp"),
        /** Resting handle radius. dp, 4 to 22, default 11. */
        THUMB_RADIUS(Section.SLIDER, 11f, 4f, 22f, .5f, "dp"),
        /** Pressed radius increment. dp, 0 to 6, default 1. */
        THUMB_GROWTH(Section.SLIDER, 1f, 0f, 6f, .25f, "dp"),
        /** Shadow radius. dp, 0 to 8, default 2. */
        THUMB_SHADOW(Section.SLIDER, 2f, 0f, 8f, .5f, "dp"),
        /** Maximum progress difference. steps, 0 to 20, default 3. */
        SNAP(Section.SLIDER, 3f, 0f, 20f, 1f, "steps"),
        /** Enable snap feedback. switch, 0 to 1, default 1. */
        HAPTIC(Section.SLIDER, 1f, 0f, 1f, 1f, "switch"),
        /** Detent marker radius. dp, 0 to 6, default 1.5. */
        MARK_RADIUS(Section.SLIDER, 1.5f, 0f, 6f, .25f, "dp"),
        /** Hide marker within this distance of thumb. dp, 0 to 40, default 13. */
        MARK_HIDE(Section.SLIDER, 13f, 0f, 40f, 1f, "dp"),
        /** Slider duration before motion speed scaling. ms, 0 to 800, default 200. */
        PRESS_MS(Section.SLIDER, 200f, 0f, 800f, 10f, "ms"),
        /** Preferred touch area. dp, 32 to 100, default 60. */
        DROP_HEIGHT(Section.DROPS, 60f, 32f, 100f, 1f, "dp"),
        /** Maximum radius subject to spacing and height. dp, 3 to 24, default 11. */
        DOT_RADIUS(Section.DROPS, 11f, 3f, 24f, .5f, "dp"),
        /** Distance between adjacent targets, also used by touch. dp, 20 to 90, default 46. */
        MAX_GAP(Section.DROPS, 46f, 20f, 90f, 1f, "dp"),
        /** Resting radius relative to moving radius. ratio, .25 to .85, default .55. */
        STOP_SCALE(Section.DROPS, .55f, .25f, .85f, .01f, "ratio"),
        /** Extra horizontal stretch per unit speed response. ratio, 0 to 2, default .3. */
        STRETCH(Section.DROPS, .3f, 0f, 2f, .05f, "ratio"),
        /** Growth along the longer side. dp, 0 to 32, default 16. */
        PRESS_GROWTH(Section.BUTTON, 16f, 0f, 32f, 1f, "dp"),
        /** Solid surface edge at rest (Motion only). dp, 0 to 6, default 1. */
        EDGE_WIDTH(Section.BUTTON, 1f, 0f, 6f, .25f, "dp"),
        /** Additional solid surface edge under pressure (Motion only). dp, 0 to 8, default 2. */
        EDGE_LIFT(Section.BUTTON, 2f, 0f, 8f, .25f, "dp"),
        /** Low stop without system inset. dp, 64 to 300, default 112. */
        LOW(Section.DOCK, 112f, 64f, 300f, 1f, "dp"),
        /** Middle stop without system inset. dp, 100 to 580, default 282. */
        MIDDLE(Section.DOCK, 282f, 100f, 580f, 1f, "dp"),
        /** Maximum height before bottom inset. dp, 160 to 900, default 460. */
        HIGH(Section.DOCK, 460f, 160f, 900f, 1f, "dp"),
        /** Preferred lower bound for full extension. dp, 60 to 400, default 160. */
        MIN_HEIGHT(Section.DOCK, 160f, 60f, 400f, 1f, "dp"),
        /** Minimum free space above sheet. dp, 0 to 120, default 12. */
        TOP_GAP(Section.DOCK, 12f, 0f, 120f, 1f, "dp"),
        /** Sheet surface radius. dp, 0 to 64, default 32. */
        DOCK_CORNER(Section.DOCK, 32f, 0f, 64f, 1f, "dp"),
        /** Content offset below handle. dp, 12 to 84, default 30. */
        TOP_PADDING(Section.DOCK, 30f, 12f, 84f, 1f, "dp"),
        /** Vertical drag target. dp, 24 to 80, default 37. */
        GRIP_HEIGHT(Section.DOCK, 37f, 24f, 80f, 1f, "dp"),
        /** Grip mark width. dp, 16 to 104, default 40. */
        GRIP_WIDTH(Section.DOCK, 40f, 16f, 104f, 1f, "dp"),
        /** Grip mark thickness. dp, 1 to 12, default 4. */
        BAR_HEIGHT(Section.DOCK, 4f, 1f, 12f, .5f, "dp"),
        /** Upward offset relative to grip center. dp, -10 to 10, default 4. */
        GRIP_OFFSET(Section.DOCK, 4f, -10f, 10f, .5f, "dp"),
        /** Project release velocity by this time. s, 0 to .4, default .12. */
        PROJECTION(Section.DOCK, .12f, 0f, .4f, .01f, "s"),
        /** Maximum projected release speed. dp/s, 300 to 6000, default 2400. */
        VELOCITY(Section.DOCK, 2400f, 300f, 6000f, 50f, "dp/s"),
        /** Opacity per fraction open. ratio, 1 to 4, default 2. */
        SHADE_GAIN(Section.DOCK, 2f, 1f, 4f, .1f, "ratio"),
        /** Top edge radius before half-size sampling (Prism). dp, 0 to 48, default 4. */
        TOP_BLUR(Section.FADE, 4f, 0f, 48f, .5f, "dp"),
        /** Top blur ramp fraction (Prism). ratio, .1 to 1, default .7. */
        TOP_RAMP(Section.FADE, .7f, .1f, 1f, .01f, "ratio"),
        /** Bottom edge radius before half-size sampling (Prism). dp, 0 to 48, default 3. */
        BOTTOM_BLUR(Section.FADE, 3f, 0f, 48f, .5f, "dp"),
        /** Immersive bottom ramp fraction (Prism). ratio, .1 to 1, default .65. */
        BOTTOM_RAMP(Section.FADE, .65f, .1f, 1f, .01f, "ratio"),
        /** Standard bottom ramp fraction (Prism). ratio, .1 to 1, default .38. */
        SOLID_RAMP(Section.FADE, .38f, .1f, 1f, .01f, "ratio"),
        /** Maximum reflection alpha (Prism). alpha, 0 to 255, default 54. */
        GLOW_MAX(Section.FADE, 54f, 0f, 255f, 1f, "alpha"),
        /** Scroll reflection hold (Prism). ms, 0 to 800, default 150. */
        GLOW_DELAY(Section.FADE, 150f, 0f, 800f, 10f, "ms"),
        /** Reflection fade in (Prism). ms, 0 to 1200, default 260. */
        GLOW_IN(Section.FADE, 260f, 0f, 1200f, 10f, "ms"),
        /** Reflection fade out (Prism). ms, 0 to 1200, default 440. */
        GLOW_OUT(Section.FADE, 440f, 0f, 1200f, 10f, "ms"),
        /** Enter dark wash at or below this brightness (Prism). %, 0 to 99, default 60. */
        SHADE_ENTER(Section.TONE, 60f, 0f, 99f, 1f, "%"),
        /** Enter light text at or below this brightness (Prism). %, 0 to 99, default 46. */
        INK_ENTER(Section.TONE, 46f, 0f, 99f, 1f, "%"),
        /** Restore both at or above this brightness (Prism). %, 1 to 100, default 76. */
        LIGHT_RETURN(Section.TONE, 76f, 1f, 100f, 1f, "%"),
        /** Palette transition duration (Prism). ms, 0 to 1200, default 420. */
        TRANSITION_MS(Section.TONE, 420f, 0f, 1200f, 10f, "ms"),
        /** Software probe width (Prism). count, 1 to 64, default 20. */
        COLUMNS(Section.TONE, 20f, 1f, 64f, 1f, "count"),
        /** Software probe height (Prism). count, 1 to 32, default 5. */
        ROWS(Section.TONE, 5f, 1f, 32f, 1f, "count"),
        /** Luma fraction in peak-luma mixture (Prism). ratio, 0 to 1, default .3. */
        LUMA_MIX(Section.TONE, .3f, 0f, 1f, .01f, "ratio"),
        /** Menu width cap. dp, 160 to 360, default 236. */
        FLYOUT_WIDTH(Section.MENU, 236f, 160f, 360f, 1f, "dp"),
        /** Combined safe margin on each axis. dp, 8 to 64, default 24. */
        FLYOUT_MARGIN(Section.MENU, 24f, 8f, 64f, 1f, "dp"),
        /** Menu content inset. dp, 0 to 24, default 8. */
        FLYOUT_PADDING(Section.MENU, 8f, 0f, 24f, 1f, "dp"),
        /** Menu elevation. dp, 0 to 32, default 12. */
        FLYOUT_ELEVATION(Section.MENU, 12f, 0f, 32f, 1f, "dp"),
        /** Expanded menu radius. dp, 0 to 48, default 22. */
        FLYOUT_CORNER(Section.MENU, 22f, 0f, 48f, 1f, "dp"),
        /** Overlap from the trigger center. dp, 0 to 56, default 24. */
        FLYOUT_ANCHOR(Section.MENU, 24f, 0f, 56f, 1f, "dp"),
        /** Form width cap for available widths of at least 600 dp. dp, 320 to 900, default 560. */
        FORM_MAX_WIDTH(Section.FORM, 560f, 320f, 900f, 1f, "dp"),
        /** Form height cap before bottom insets. dp, 320 to 1200, default 780. */
        FORM_MAX_HEIGHT(Section.FORM, 780f, 320f, 1200f, 1f, "dp"),
        /** Horizontal form inset. dp, 0 to 40, default 16. */
        FORM_PADDING(Section.FORM, 16f, 0f, 40f, 1f, "dp"),
        /** Inset above the form header. dp, 12 to 84, default 12. */
        FORM_TOP_PADDING(Section.FORM, 12f, 12f, 84f, 1f, "dp"),
        /** Inset below the form viewport. dp, 0 to 40, default 12. */
        FORM_BOTTOM_PADDING(Section.FORM, 12f, 0f, 40f, 1f, "dp"),
        /** Form title size. sp, 14 to 28, default 19. */
        FORM_TITLE(Section.FORM, 19f, 14f, 28f, 0.5f, "sp"),
        /** Group heading and action text size. sp, 10 to 22, default 14. */
        FORM_GROUP_TEXT(Section.FORM, 14f, 10f, 22f, 0.5f, "sp"),
        /** Vertical group label padding. dp, 0 to 24, default 10. */
        FORM_GROUP_GAP(Section.FORM, 10f, 0f, 24f, 1f, "dp"),
        /** Minimum row height. dp, 40 to 80, default 52. */
        OPTION_HEIGHT(Section.OPTION, 52f, 40f, 80f, 1f, "dp"),
        /** Option label size. sp, 11 to 22, default 16. */
        OPTION_TEXT(Section.OPTION, 16f, 11f, 22f, 0.5f, "sp"),
        /** Row highlight radius. dp, 0 to 32, default 14. */
        OPTION_CORNER(Section.OPTION, 14f, 0f, 32f, 1f, "dp"),
        /** Leading icon side. dp, 12 to 32, default 20. */
        OPTION_ICON(Section.OPTION, 20f, 12f, 32f, 1f, "dp"),
        /** Space between icon and label. dp, 0 to 28, default 12. */
        OPTION_ICON_GAP(Section.OPTION, 12f, 0f, 28f, 1f, "dp"),
        /** Leading inset and action end inset. dp, 0 to 32, default 14. */
        OPTION_PADDING(Section.OPTION, 14f, 0f, 32f, 1f, "dp"),
        /** Minimum field height. Heights below 48 dp also reduce the clear target. dp, 40 to 80, default 52. */
        FIELD_HEIGHT(Section.FIELD, 52f, 40f, 80f, 1f, "dp"),
        /** Field radius. dp, 0 to 32, default 15. */
        FIELD_CORNER(Section.FIELD, 15f, 0f, 32f, 1f, "dp"),
        /** Input and hint text size. sp, 11 to 22, default 16. */
        FIELD_TEXT(Section.FIELD, 16f, 11f, 22f, 0.5f, "sp"),
        /** Focus stroke width. dp, 0 to 6, default 2. */
        FIELD_STROKE(Section.FIELD, 2f, 0f, 6f, 0.5f, "dp"),
        /** Text start inset before search glyph space. dp, 8 to 36, default 16. */
        FIELD_PADDING(Section.FIELD, 16f, 8f, 36f, 1f, "dp"),
        /** Notice text size. sp, 10 to 22, default 14. */
        NOTICE_TEXT(Section.FEEDBACK, 14f, 10f, 22f, 0.5f, "sp"),
        /** Notice label width cap. dp, 200 to 720, default 400. */
        NOTICE_MAX_WIDTH(Section.FEEDBACK, 400f, 200f, 720f, 1f, "dp"),
        /** Notice radius. dp, 0 to 40, default 16. */
        NOTICE_CORNER(Section.FEEDBACK, 16f, 0f, 40f, 1f, "dp"),
        /** Base notice timeout. ms, 500 to 10000, default 2000. */
        NOTICE_TIMEOUT(Section.FEEDBACK, 2000f, 500f, 10000f, 100f, "ms"),
        /** Horizontal notice padding. dp, 0 to 40, default 18. */
        NOTICE_PADDING_X(Section.FEEDBACK, 18f, 0f, 40f, 1f, "dp"),
        /** Vertical notice padding. dp, 0 to 32, default 12. */
        NOTICE_PADDING_Y(Section.FEEDBACK, 12f, 0f, 32f, 1f, "dp"),
        /** Minimum notice side margin. dp, 0 to 48, default 16. */
        NOTICE_MARGIN(Section.FEEDBACK, 16f, 0f, 48f, 1f, "dp"),
        /** Space above reserved bottom area. dp, 0 to 64, default 12. */
        NOTICE_BOTTOM(Section.FEEDBACK, 12f, 0f, 64f, 1f, "dp"),
        /** Front card scale. ratio, 0.70 to 1, default 0.86. */
        CARD_SCALE(Section.CARD, 0.86f, 0.70f, 1f, 0.01f, "ratio"),
        /** Scale reduction per depth step. ratio, 0 to 0.25, default 0.12. */
        CARD_STEP(Section.CARD, 0.12f, 0f, 0.25f, 0.01f, "ratio"),
        /** Horizontal offset in stack widths. ratio, 0 to 0.35, default 0.13. */
        CARD_OFFSET(Section.CARD, 0.13f, 0f, 0.35f, 0.01f, "ratio"),
        /** Swipe distance in stack widths. ratio, 0.25 to 1, default 0.48. */
        CARD_SWIPE_RANGE(Section.CARD, 0.48f, 0.25f, 1f, 0.01f, "ratio"),
        /** Fraction of the page or drawer width to commit a slow swipe. */
        SWIPE_FRACTION(Section.GESTURE, .25f, .1f, .8f, .01f, "ratio"),
        /** Horizontal fling threshold, independent of screen density. */
        SWIPE_FLING(Section.GESTURE, 600, 100, 2400, 50, "dp/s"),
        HANDLE_WIDTH(Section.GESTURE, 6, 1, 16, 1, "dp"),
        HANDLE_HEIGHT(Section.GESTURE, 54, 16, 120, 1, "dp"),
        HANDLE_TOUCH_WIDTH(Section.GESTURE, 24, 16, 64, 1, "dp"),
        HANDLE_TOUCH_HEIGHT(Section.GESTURE, 72, 48, 160, 1, "dp"),
        RADIAL_RADIUS(Section.GESTURE, 144, 96, 240, 1, "dp"),
        RADIAL_HIGHLIGHT(Section.GESTURE, .24f, .1f, .6f, .01f, "ratio");

        /** Editor group and target control. */
        @NonNull public final Section section;
        /** Default on a newly created control, inclusive limits and suggested UI increment. */
        public final float initial, min, max, step;
        /** Unit for limits and defaults, including integer counts and binary switches. */
        @NonNull public final String unit;
        Key(Section section, float initial, float min, float max, float step, String unit) {
            this.section = section;
            this.initial = initial;
            this.min = min;
            this.max = max;
            this.step = step;
            this.unit = unit;
        }
        /** True for keys that affect Prism only (FADE and TONE sections). */
        public boolean isPrismOnly() { return section.isPrismOnly(); }
        /** True for Atelier's solid edges and exclusive gesture controls. */
        public boolean isMotionOnly() { return this == EDGE_WIDTH || this == EDGE_LIFT || section == Section.GESTURE; }
    }

    /** ARGB, with alpha in the top byte. Colors affect paint only. Bottom colors include the
     * maximum immersive wash opacity. GLOW and the four edge colors are for Prism. */
    public enum Color {
        THUMB(0xfffcffff, false), THUMB_EDGE(0x33000000, false), MARK(0x99ffffff, false), GRIP(0x80798d91, false),
        GLOW(0xffdcfaff, true), TOP_DAY(0x54e1f7fa, true), TOP_NIGHT(0x72091325, true),
        BOTTOM_DAY(0x78d4edf4, true), BOTTOM_NIGHT(0x8a071727, true),
        /** Scrim behind the menu. */
        FLYOUT_VEIL(0x16081725, false),
        /** Input background, unless overridden by the field's palette. */
        FIELD_SURFACE(0xffedf1f5, false),
        /** Main text and the RGB components of the input affordances. */
        FIELD_TEXT_COLOR(0xff182431, false),
        /** Focus ring RGB. The focus animation determines alpha. */
        FIELD_ACCENT(0xff3262bc, false),
        /** Notice surface RGB. Each renderer supplies the surface opacity. */
        NOTICE_SURFACE(0xff1b2836, false),
        /** Notice label, unless overridden by Notice.palette. */
        NOTICE_TEXT_COLOR(0xffffffff, false),
        /** Destructive confirmation action in Atelier. */
        DESTRUCTIVE(0xffb3261e, false);
        public final int initial;
        private final boolean prismOnly;
        Color(int initial, boolean prismOnly) {
            this.initial = initial;
            this.prismOnly = prismOnly;
        }
        /** True for colors used exclusively by Prism (GLOW and edge fades). */
        public boolean isPrismOnly() { return prismOnly; }
    }

    /** Opaque surface interpolation. The caller clamps spring overshoot before mixing. */
    static int mix(int from, int to, float amount) {
        int r = Math.round(red(from) + amount * (red(to) - red(from)));
        int g = Math.round(green(from) + amount * (green(to) - green(from)));
        int b = Math.round(blue(from) + amount * (blue(to) - blue(from)));
        return rgb(r, g, b);
    }

    /** Unit-square cubic control points. x is normalized time, y is progress. */
    public record Ease(float x1, float y1, float x2, float y2) {
        public Ease {
            if (!(x1 >= 0 && x1 <= 1 && x2 >= 0 && x2 <= 1 && y1 >= 0 && y1 <= 1 && y2 >= 0 && y2 <= 1)) {
                throw new IllegalArgumentException("Control points must be inside the unit square");
            }
        }
        PathInterpolator interpolator() { return new PathInterpolator(x1, y1, x2, y2); }
    }

    private static final ComponentTheme DEFAULT = builder().build();
    private final EnumMap<Key, Float> values;
    private final EnumMap<Color, Integer> colors;
    private final Ease press, tone;
    private final MotionTheme motion;

    private ComponentTheme(Builder b) {
        values = new EnumMap<>(b.values);
        colors = new EnumMap<>(b.colors);
        press = b.press;
        tone = b.tone;
        motion = b.motion;
        if (get(Key.LOW) >= get(Key.MIDDLE) || get(Key.MIDDLE) >= get(Key.HIGH)
                || get(Key.MIN_HEIGHT) > get(Key.HIGH)) throw new IllegalArgumentException("Invalid dock stops");
        if (get(Key.INK_ENTER) > get(Key.SHADE_ENTER) || get(Key.SHADE_ENTER) >= get(Key.LIGHT_RETURN)) {
            throw new IllegalArgumentException("Invalid tone thresholds");
        }
        if (get(Key.CARD_SCALE) - get(Key.CARD_STEP) <= 0) {
            throw new IllegalArgumentException("Card scale must exceed step");
        }
        float formTop = get(Key.FORM_TOP_PADDING);
        if (formTop < Key.TOP_PADDING.min || formTop > Key.TOP_PADDING.max) {
            throw new IllegalArgumentException("Form top padding out of dock bounds");
        }
    }

    public static boolean isPrismOnly(@NonNull Section section) { return Objects.requireNonNull(section).isPrismOnly(); }
    @NonNull public static ComponentTheme defaults() { return DEFAULT; }
    @NonNull public static Builder builder() { return new Builder(); }
    public float get(@NonNull Key key) { return values.getOrDefault(Objects.requireNonNull(key), key.initial); }
    public int color(@NonNull Color key) { return colors.getOrDefault(Objects.requireNonNull(key), key.initial); }
    @NonNull public Ease pressEase() { return press; }
    @NonNull public Ease toneEase() { return tone; }
    @NonNull public MotionTheme motion() { return motion; }

    @NonNull public Builder toBuilder() {
        Builder b = builder().motion(motion).pressEase(press).toneEase(tone);
        b.values.putAll(values);
        b.colors.putAll(colors);
        return b;
    }

    /** Values are copied on build. Invalid ranges and inconsistent stop orders are rejected. */
    public static final class Builder {
        private final EnumMap<Key, Float> values = new EnumMap<>(Key.class);
        private final EnumMap<Color, Integer> colors = new EnumMap<>(Color.class);
        private Ease press = new Ease(.4f, 0, .2f, 1);
        private Ease tone = new Ease(.25f, .5f, .6f, 1);
        private MotionTheme motion = MotionTheme.defaults();

        /** Set a value in the key's unit. Counts, percentages, alpha, milliseconds, switches
         * and progress steps must be integers. Use fractional dp/sp for precise layout. */
        @NonNull public Builder set(@NonNull Key key, float value) {
            Objects.requireNonNull(key);
            boolean integer = switch (key.unit) {
                case "count", "switch", "steps", "%", "alpha", "ms" -> true;
                default -> false;
            };
            if (!(value >= key.min && value <= key.max) || (integer && value != Math.round(value))) {
                throw new IllegalArgumentException(key + " expected " + key.min + ".." + key.max + " " + key.unit);
            }
            values.put(key, value);
            return this;
        }
        @NonNull public Builder color(@NonNull Color key, int argb) {
            colors.put(Objects.requireNonNull(key), argb);
            return this;
        }
        /** Slider contact timing. Default control points (0.4,0) and (0.2,1). */
        @NonNull public Builder pressEase(@NonNull Ease curve) {
            press = Objects.requireNonNull(curve);
            return this;
        }
        /** Prism surface and text transitions. Default control points (0.25,0.5) and (0.6,1). */
        @NonNull public Builder toneEase(@NonNull Ease curve) {
            tone = Objects.requireNonNull(curve);
            return this;
        }
        @NonNull public Builder motion(@NonNull MotionTheme theme) {
            motion = Objects.requireNonNull(theme);
            return this;
        }
        @NonNull public ComponentTheme build() { return new ComponentTheme(this); }
    }
}
