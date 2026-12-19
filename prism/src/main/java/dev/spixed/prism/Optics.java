package dev.spixed.prism;

import android.graphics.BlendMode;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Lengths on the base material are in dp. The tint is an ARGB overlay. */
public record Optics(int tint, float blur, float shoulder, float bend, float dispersion,
                     float saturation, float shine, float shadow, float focusRamp, @Nullable Profile profile) {
    /** Relative lens geometry and a second blend operation after the tint. Rim width is in pixels. */
    public record Profile(float sampling, float depth, float refraction, float thickness,
                          float angle, float rimPixels, float spread, @NonNull BlendMode base, int glaze,
                          @NonNull BlendMode blend, boolean continuous) {
        public Profile {
            if (!(sampling > 0 && sampling <= 1) || !Float.isFinite(angle)) throw new IllegalArgumentException();
            check(depth, 2);
            check(refraction, 1);
            check(thickness, 1);
            check(rimPixels, 64);
            check(spread, 1);
            java.util.Objects.requireNonNull(base);
            java.util.Objects.requireNonNull(blend);
        }
    }

    public Optics(int tint, float blur, float shoulder, float bend, float dispersion,
                  float saturation, float shine, float shadow, float focusRamp) {
        this(tint, blur, shoulder, bend, dispersion, saturation, shine, shadow, focusRamp, null);
    }

    public Optics {
        check(blur, 96);
        check(shoulder, 64);
        check(bend, 48);
        check(dispersion, 1);
        check(saturation, 3);
        check(shine, 2);
        check(shadow, 1);
        check(focusRamp, 48);
    }

    private static void check(float value, int limit) {
        if (!(value >= 0 && value <= limit)) {
            throw new IllegalArgumentException("Expected a finite value in [0, " + limit + "]");
        }
    }

    @NonNull public static Optics clear(int tint) {
        return new Optics(tint, 3, 8, 6, .085f, 1.17f, .84f, .14f, 0);
    }

    static Optics overlay(int color, int opacity, float blur, float sampling) {
        int tint = (color & 0xffffff) | (Math.round((color >>> 24) * opacity / 255f) << 24);
        Profile profile = new Profile(sampling, .38f, .32f, .58f, 235, 3.5f, .24f,
                BlendMode.SRC_OVER, 0, BlendMode.SRC_OVER, true);
        return new Optics(tint, blur, 0, 0, .035f, 1.12f, .84f, .12f, 0, profile);
    }

    // The parent panel already supplies the blur, color grading and exterior shadow.
    Optics onFilteredPanel() {
        return new Optics(tint, 0, shoulder, bend, dispersion, 1, shine, 0, 0, profile);
    }

    @NonNull public static Optics frost(int tint, float radius) {
        return new Optics(tint, radius, 4, 0, 0, 1.06f, .54f, .1f, 0);
    }

    @NonNull public static Optics graduated(float reach) {
        return new Optics(0, 0, 0, 0, 0, 1, 0, 0, reach);
    }
}
