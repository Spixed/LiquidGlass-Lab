package dev.spixed.prism;

import androidx.annotation.NonNull;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;

/** Immutable material adjustments. Supply pure, thread-safe functions. Progress is transparency/100. */
public final class GlassTuning {
    /** A group transform runs before the more specific curve transform. */
    public enum Group { RADIUS, ALPHA, BLUR, REFRACTION, THICKNESS, LIGHTING, SHADOW, SATURATION, PREVIEW }

    /**
     * Limits are inclusive, starting at zero. Radius and gradient blur use dp, rim and preview
     * use pixels, angle uses clockwise screen degrees, and alpha uses 8-bit steps. The remaining
     * channels are dimensionless. Group PREVIEW also covers the preview's three profile curves.
     */
    public enum Param {
        RADIUS(Group.RADIUS, 96), ALPHA(Group.ALPHA, 255), BLUR(Group.BLUR, 48),
        LIGHT_ANGLE(Group.LIGHTING, 360), RIM_PIXELS(Group.LIGHTING, 64), SPREAD(Group.LIGHTING, 1),
        DEPTH(Group.THICKNESS, 2), THICKNESS(Group.THICKNESS, 1), REFRACTION(Group.REFRACTION, 1),
        SATURATION(Group.SATURATION, 3), SHINE(Group.LIGHTING, 2), SHADOW(Group.SHADOW, 1),
        PREVIEW_PIXELS(Group.PREVIEW, 48);

        @NonNull public final Group group;
        /** Largest legal override, starting at zero. */
        public final float max;
        Param(Group group, float max) { this.group = group; this.max = max; }
    }

    /** Open means immersive. Radius endpoints are dp except for the pixel-based preview. */
    public enum CurveId {
        RADIUS_SMALL_LIQUID(Param.RADIUS, 5, 1.5f, .65f),
        RADIUS_SMALL_FROSTED_OPEN(Param.RADIUS, 10, 4, .5f),
        RADIUS_SMALL_FROSTED(Param.RADIUS, 28, 8, .35f),
        RADIUS_LARGE_LIQUID_OPEN(Param.RADIUS, 38, 22, .15f),
        RADIUS_LARGE_LIQUID(Param.RADIUS, 16, 8, .25f),
        RADIUS_LARGE_FROSTED_OPEN(Param.RADIUS, 96, 52, .1f),
        RADIUS_LARGE_FROSTED(Param.RADIUS, 48, 20, .2f),
        ALPHA_SMALL(Param.ALPHA, 212, 84, .15f), ALPHA_LARGE(Param.ALPHA, 200, 148, -.25f),
        ALPHA_SMALL_DARK_OPEN(Param.ALPHA, 82, 44, .4f), ALPHA_LARGE_DARK_OPEN(Param.ALPHA, 72, 50, .1f),
        ALPHA_SMALL_LIQUID_OPEN(Param.ALPHA, 96, 72, .25f), ALPHA_SMALL_FROSTED_OPEN(Param.ALPHA, 136, 116, .1f),
        ALPHA_LARGE_LIQUID_OPEN(Param.ALPHA, 120, 64, -.3f), ALPHA_LARGE_FROSTED_OPEN(Param.ALPHA, 164, 120, -.1f),
        PREVIEW_RADIUS(Param.PREVIEW_PIXELS, 30, 5, .2f), PREVIEW_THICKNESS(Param.THICKNESS, .86f, .62f, -.5f),
        PREVIEW_DEPTH(Param.DEPTH, .74f, .46f, -.25f), PREVIEW_REFRACTION(Param.REFRACTION, .34f, .18f, .3f);

        @NonNull public final Param param;
        /** Default endpoints and signed rate bias, before instance-specific adjustments. */
        public final float start, end, gain;
        CurveId(Param param, float start, float end, float gain) {
            this.param = param;
            this.start = start;
            this.end = end;
            this.gain = gain;
        }
    }

    /** RGB pigments retain curve-driven alpha. Glazes, raised and fog colors use ARGB. */
    public enum Color {
        PRIMARY(0xffe1f7fa), SURFACE(0xffd4edf4), ACCENT(0xff007f98),
        NIGHT(0xff071727), NIGHT_ACCENT(0xff3983ae), GLAZE(0x21cbf3fc), NIGHT_GLAZE(0x46405c78),
        RAISED(0x21bcecf8), FOG(0x54d7eff6), NIGHT_FOG(0x70071222), PREVIEW(0x36628e9d);
        public final int argb;
        Color(int argb) { this.argb = argb; }
    }

    /** Receives warped progress and the result of the preceding stage, in the channel's units. */
    @FunctionalInterface public interface ScaleFunction { float apply(float t, float base); }

    private record Shape(float start, float end, float gain) { }
    private final Map<CurveId, Shape> shapes;
    private final Map<Param, Float> overrides;
    private final Map<Color, Integer> colors;
    private final Map<Group, ScaleFunction> groups;
    private final Map<CurveId, ScaleFunction> curves;
    private final Map<Group, DoubleUnaryOperator> groupWarps;
    private final Map<CurveId, DoubleUnaryOperator> curveWarps;
    private final MaterialScale scale;
    private static final GlassTuning DEFAULT = builder().build();

    private GlassTuning(Builder b) {
        shapes = Map.copyOf(b.shapes);
        overrides = Map.copyOf(b.overrides);
        colors = Map.copyOf(b.colors);
        groups = Map.copyOf(b.groups);
        curves = Map.copyOf(b.curves);
        groupWarps = Map.copyOf(b.groupWarps);
        curveWarps = Map.copyOf(b.curveWarps);
        scale = MaterialScale.of(b.exponent);
    }

    @NonNull public static GlassTuning defaults() { return DEFAULT; }
    @NonNull public static Builder builder() { return new Builder(); }
    public int color(@NonNull Color key) { return colors.getOrDefault(Objects.requireNonNull(key), key.argb); }

    float curve(CurveId curve, int percent) {
        return evaluate(curve.param, curve, percent, 0);
    }

    float value(Param channel, int percent, float base) {
        return evaluate(channel, null, percent, base);
    }

    private float evaluate(Param channel, CurveId curve, int percent, float base) {
        Float fixed = overrides.get(channel);
        if (fixed != null) return fixed;
        Group group = channel.group;
        boolean previewProfile = curve == CurveId.PREVIEW_DEPTH || curve == CurveId.PREVIEW_THICKNESS
                || curve == CurveId.PREVIEW_REFRACTION;
        DoubleUnaryOperator general = groupWarps.get(group);
        DoubleUnaryOperator previewWarp = previewProfile ? groupWarps.get(Group.PREVIEW) : null;
        DoubleUnaryOperator specific = curve == null ? null : curveWarps.get(curve);
        double t = percent / 100.0;
        if (general != null) t = checked(general.applyAsDouble(t), 0, 1);
        if (previewWarp != null) t = checked(previewWarp.applyAsDouble(t), 0, 1);
        if (specific != null) t = checked(specific.applyAsDouble(t), 0, 1);
        if (curve != null) {
            Shape shape = shapes.get(curve);
            boolean warped = general != null || previewWarp != null || specific != null;
            base = shape == null
                    ? scale.at(curve.start, curve.end, curve.gain, percent, t, warped)
                    : scale.at(shape.start(), shape.end(), shape.gain(), percent, t, warped);
        }
        ScaleFunction multiplier = groups.get(group);
        ScaleFunction previewScale = previewProfile ? groups.get(Group.PREVIEW) : null;
        ScaleFunction adjustment = curve == null ? null : curves.get(curve);
        if (multiplier != null) base = finite(multiplier.apply((float) t, base));
        if (previewScale != null) base = finite(previewScale.apply((float) t, base));
        if (adjustment != null) base = finite(adjustment.apply((float) t, base));
        return Math.max(0, Math.min(channel.max, base));
    }

    private static float finite(float value) {
        if (!Float.isFinite(value)) throw new IllegalArgumentException("Non-finite result");
        return value;
    }

    private static double checked(double value, double min, double max) {
        if (!(value >= min && value <= max)) throw new IllegalArgumentException("Expected " + min + ".." + max);
        return value;
    }

    /** Replacing a rule for the same key uses the last supplied value. */
    public static final class Builder {
        private final EnumMap<CurveId, Shape> shapes = new EnumMap<>(CurveId.class);
        private final EnumMap<Param, Float> overrides = new EnumMap<>(Param.class);
        private final EnumMap<Color, Integer> colors = new EnumMap<>(Color.class);
        private final EnumMap<Group, ScaleFunction> groups = new EnumMap<>(Group.class);
        private final EnumMap<CurveId, ScaleFunction> curves = new EnumMap<>(CurveId.class);
        private final EnumMap<Group, DoubleUnaryOperator> groupWarps = new EnumMap<>(Group.class);
        private final EnumMap<CurveId, DoubleUnaryOperator> curveWarps = new EnumMap<>(CurveId.class);
        private double exponent = MaterialScale.DEFAULT_EXPONENT;

        /** Shape parameter in [0.25, 4]. */
        @NonNull public Builder exponent(double p) {
            exponent = checked(p, .25, 4);
            return this;
        }
        /**
         * Replace a base curve before scaling. Endpoints satisfy 0 <= end <= start <= id.param.max.
         * A gain in [-1,1] preserves monotonicity. Positive gains release earlier, negative later.
         */
        @NonNull public Builder curve(@NonNull CurveId id, float start, float end, float gain) {
            Objects.requireNonNull(id);
            checked(start, 0, id.param.max);
            checked(end, 0, start);
            checked(gain, -1, 1);
            shapes.put(id, new Shape(start, end, gain));
            return this;
        }
        @NonNull public Builder color(@NonNull Color key, int argb) {
            colors.put(Objects.requireNonNull(key), argb);
            return this;
        }
        @NonNull public Builder override(@NonNull Param key, float value) {
            Objects.requireNonNull(key);
            checked(value, 0, key.max);
            overrides.put(key, value);
            return this;
        }
        @NonNull public Builder scale(@NonNull Group key, float factor) {
            checked(factor, 0, Float.MAX_VALUE);
            return scale(key, (t, base) -> base * factor);
        }
        @NonNull public Builder scale(@NonNull Group key, @NonNull ScaleFunction rule) {
            groups.put(Objects.requireNonNull(key), Objects.requireNonNull(rule));
            return this;
        }
        @NonNull public Builder scale(@NonNull CurveId key, @NonNull ScaleFunction rule) {
            curves.put(Objects.requireNonNull(key), Objects.requireNonNull(rule));
            return this;
        }
        @NonNull public Builder warp(@NonNull Group key, @NonNull DoubleUnaryOperator rule) {
            groupWarps.put(Objects.requireNonNull(key), Objects.requireNonNull(rule));
            return this;
        }
        @NonNull public Builder warp(@NonNull CurveId key, @NonNull DoubleUnaryOperator rule) {
            curveWarps.put(Objects.requireNonNull(key), Objects.requireNonNull(rule));
            return this;
        }
        @NonNull public GlassTuning build() { return new GlassTuning(this); }
    }
}
