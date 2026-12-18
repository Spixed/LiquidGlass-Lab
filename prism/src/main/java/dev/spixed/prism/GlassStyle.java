package dev.spixed.prism;

import android.graphics.BlendMode;
import androidx.annotation.NonNull;
import static dev.spixed.prism.GlassTuning.Color.*;
import static dev.spixed.prism.GlassTuning.CurveId.*;
import static dev.spixed.prism.GlassTuning.Param.*;

/** Resolves transparency and the environment into a role-specific optical material. */
public record GlassStyle(int percent, boolean dark, boolean immersive, boolean frosted) {
    static final float LIGHT_ANGLE = 315;
    public enum Role { BUTTON, CIRCLE, ACCENT, SEGMENTS, NAVIGATION, CARD, SHEET }

    public GlassStyle {
        if (percent < 0 || percent > 100) throw new IllegalArgumentException("Expected 0 to 100");
    }

    @NonNull public Optics forRole(@NonNull Role role) { return forRole(role, GlassTuning.defaults()); }

    private GlassTuning.CurveId radius(boolean large, boolean open) {
        if (!large && !frosted) return RADIUS_SMALL_LIQUID;
        if (!large) return open ? RADIUS_SMALL_FROSTED_OPEN : RADIUS_SMALL_FROSTED;
        if (frosted) return open ? RADIUS_LARGE_FROSTED_OPEN : RADIUS_LARGE_FROSTED;
        return open ? RADIUS_LARGE_LIQUID_OPEN : RADIUS_LARGE_LIQUID;
    }

    private GlassTuning.CurveId pigment(boolean large, boolean open) {
        if (!open) return large ? ALPHA_LARGE : ALPHA_SMALL;
        if (dark) return large ? ALPHA_LARGE_DARK_OPEN : ALPHA_SMALL_DARK_OPEN;
        if (large) return frosted ? ALPHA_LARGE_FROSTED_OPEN : ALPHA_LARGE_LIQUID_OPEN;
        return frosted ? ALPHA_SMALL_FROSTED_OPEN : ALPHA_SMALL_LIQUID_OPEN;
    }

    @NonNull public Optics forRole(@NonNull Role role, @NonNull GlassTuning tuning) {
        java.util.Objects.requireNonNull(role);
        java.util.Objects.requireNonNull(tuning);
        boolean large = role == Role.CARD || role == Role.SHEET;
        boolean open = immersive || role == Role.SHEET;
        float sample = large ? (open ? .125f : .25f) : .5f;
        int color = tuning.color(dark ? NIGHT : large ? SURFACE : PRIMARY);
        if (role == Role.ACCENT) color = tuning.color(dark ? NIGHT_ACCENT : ACCENT);
        int tint = (color & 0xffffff) | Math.round(tuning.curve(pigment(large, open), percent)) << 24;
        float saturation = dark ? 1.25f : frosted ? 1.02f : 1.32f;
        Optics.Profile profile = new Optics.Profile(sample,
                tuning.value(DEPTH, percent, large ? .66f : .45f),
                tuning.value(REFRACTION, percent, frosted ? 0 : .24f),
                tuning.value(THICKNESS, percent, large ? .72f : .64f),
                tuning.value(GlassTuning.Param.LIGHT_ANGLE, percent, LIGHT_ANGLE),
                tuning.value(RIM_PIXELS, percent, frosted ? 3.5f : 4.25f),
                tuning.value(SPREAD, percent, .3f), BlendMode.SRC_OVER,
                tuning.color(dark ? NIGHT_GLAZE : GLAZE), dark ? BlendMode.SOFT_LIGHT : BlendMode.SRC_OVER,
                role == Role.NAVIGATION || role == Role.SHEET);
        return finish(tuning, tint, tuning.curve(radius(large, open), percent), saturation,
                dark ? .56f : .76f, large ? .18f : .11f, profile);
    }

    private Optics finish(GlassTuning tuning, int tint, float blur, float saturation,
                          float shine, float shadow, Optics.Profile profile) {
        return new Optics(tint, blur, 0, 0, 0, tuning.value(SATURATION, percent, saturation),
                tuning.value(SHINE, percent, shine), tuning.value(SHADOW, percent, shadow), 0, profile);
    }

    @NonNull public Optics forRole(@NonNull Role role, float nightAmount) {
        return forRole(role, nightAmount, GlassTuning.defaults());
    }

    @NonNull public Optics forRole(@NonNull Role role, float nightAmount, @NonNull GlassTuning tuning) {
        checkNight(nightAmount);
        if (nightAmount == (dark ? 1 : 0)) return forRole(role, tuning);
        GlassStyle opposite = new GlassStyle(percent, !dark, immersive, frosted);
        if (nightAmount == 0 || nightAmount == 1) return opposite.forRole(role, tuning);
        Optics day = (dark ? opposite : this).forRole(role, tuning);
        Optics night = (dark ? this : opposite).forRole(role, tuning);
        Optics.Profile a = day.profile();
        Optics.Profile b = night.profile();
        Optics.Profile active = nightAmount < .5f ? a : b;
        int tint = transition(day.tint(), night.tint(), a.base() == b.base(), nightAmount);
        int glaze = transition(a.glaze(), b.glaze(), a.blend() == b.blend(), nightAmount);
        Optics.Profile profile = new Optics.Profile(a.sampling(), a.depth(), a.refraction(), a.thickness(),
                a.angle(), a.rimPixels(), a.spread(), active.base(), glaze, active.blend(), a.continuous());
        float saturation = day.saturation() + nightAmount * (night.saturation() - day.saturation());
        float shine = day.shine() + nightAmount * (night.shine() - day.shine());
        return new Optics(tint, day.blur(), day.shoulder(), day.bend(), day.dispersion(), saturation,
                shine, day.shadow(), day.focusRamp(), profile);
    }

    private static int transition(int from, int to, boolean sameOperation, float amount) {
        if (sameOperation) return BarTone.mix(from, to, amount);
        // Switch blend operations only while their contribution is zero.
        int color = amount < .5f ? from : to;
        int alpha = Math.round((color >>> 24) * Math.abs(2 * amount - 1));
        return (color & 0xffffff) | (alpha << 24);
    }

    private static void checkNight(float value) {
        if (!(value >= 0 && value <= 1)) throw new IllegalArgumentException("Expected 0 to 1");
    }

    @NonNull public Optics raised(boolean navigation) { return raised(navigation, GlassTuning.defaults()); }
    @NonNull public Optics raised(boolean navigation, float nightAmount) {
        return raised(navigation, nightAmount, GlassTuning.defaults());
    }
    @NonNull public Optics raised(boolean navigation, @NonNull GlassTuning tuning) {
        return raised(navigation, dark ? 1 : 0, tuning);
    }
    @NonNull public Optics raised(boolean navigation, float nightAmount, @NonNull GlassTuning tuning) {
        checkNight(nightAmount);
        Optics.Profile profile = new Optics.Profile(1, tuning.value(DEPTH, percent, .42f),
                tuning.value(REFRACTION, percent, frosted ? 0 : navigation ? .20f : .18f),
                tuning.value(THICKNESS, percent, navigation ? .20f : .34f),
                tuning.value(GlassTuning.Param.LIGHT_ANGLE, percent, LIGHT_ANGLE),
                tuning.value(RIM_PIXELS, percent, 4), tuning.value(SPREAD, percent, .32f),
                BlendMode.SRC_OVER, 0, BlendMode.SRC_OVER, false);
        return finish(tuning, wash(tuning, RAISED), 0, 1.06f, .78f - .16f * nightAmount, .1f, profile);
    }

    private int wash(GlassTuning tuning, GlassTuning.Color key) {
        int color = tuning.color(key);
        return color & 0xffffff | Math.round(tuning.value(ALPHA, percent, color >>> 24)) << 24;
    }

    @NonNull public Optics swatch(float density) { return swatch(density, GlassTuning.defaults()); }
    /** Keep at least six samples per wide radius, retaining full detail below 12 pixels. */
    @NonNull public Optics swatch(float density, @NonNull GlassTuning tuning) {
        if (!(density > 0) || !Float.isFinite(density)) throw new IllegalArgumentException("Invalid display density");
        float radius = tuning.curve(PREVIEW_RADIUS, percent);
        float sample = radius >= 18 ? 1f / 3 : radius >= 12 ? .5f : 1;
        float blur = Math.min(96, Math.round(radius * sample) / (density * sample));
        Optics.Profile profile = new Optics.Profile(sample, tuning.curve(PREVIEW_DEPTH, percent),
                frosted ? tuning.value(REFRACTION, percent, 0) : tuning.curve(PREVIEW_REFRACTION, percent),
                frosted ? tuning.value(THICKNESS, percent, 0) : tuning.curve(PREVIEW_THICKNESS, percent),
                tuning.value(GlassTuning.Param.LIGHT_ANGLE, percent, LIGHT_ANGLE),
                tuning.value(RIM_PIXELS, percent, 3), tuning.value(SPREAD, percent, .45f),
                BlendMode.SRC_OVER, tuning.color(PREVIEW), BlendMode.SOFT_LIGHT, true);
        return finish(tuning, 0, blur, 1.3f, .72f, 0, profile);
    }

    @NonNull public Optics graduated() { return graduated(GlassTuning.defaults()); }
    @NonNull public Optics graduated(@NonNull GlassTuning tuning) {
        return new Optics(wash(tuning, dark ? NIGHT_FOG : FOG), 0, 0, 0, 0,
                tuning.value(SATURATION, percent, 1), 0, 0, tuning.value(BLUR, percent, 5));
    }
}
