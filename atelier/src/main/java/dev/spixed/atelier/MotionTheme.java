package dev.spixed.atelier;

import androidx.annotation.NonNull;
import java.util.EnumMap;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;

/** Immutable per-instance motion. All transformations are evaluated once at build time. */
public final class MotionTheme {
    /** Press, direct movement, drop, rail travel, navigation, visibility, strain and panel springs. */
    public enum Role {
        PRESS(20, .62), DIRECT(23, .78), DROP(24, .68), SELECT(16, .72),
        DRAG(28, .63), NAV_DRAG(30, .58), NAV_WIDTH(19, .56), NAV_HEIGHT(18, .5),
        REVEAL(24, 1), STRETCH(16, .38), SQUEEZE(16, .32), EXPAND(16, .86), COLLAPSE(21, .92);

        /** Default angular frequency in rad/s and dimensionless damping for this interaction. */
        @NonNull public final MotionSpec base;
        Role(double omega, double zeta) { base = new MotionSpec(omega, zeta); }
    }

    private static final MotionTheme DEFAULT = builder().build();
    private final EnumMap<Role, MotionSpec> specs = new EnumMap<>(Role.class);
    private final double strength;

    private MotionTheme(Builder b) {
        strength = b.strength;
        for (Role role : Role.values()) {
            MotionSpec spec = b.overrides.get(role);
            if (spec == null) {
                double speed = b.scale.applyAsDouble(role.base.omega());
                DoubleUnaryOperator adjust = b.transforms.get(role);
                if (adjust != null) speed = adjust.applyAsDouble(speed);
                spec = new MotionSpec(speed, role.base.zeta());
            }
            specs.put(role, spec);
        }
    }

    @NonNull public static MotionTheme defaults() { return DEFAULT; }
    @NonNull public static Builder builder() { return new Builder(); }
    @NonNull public MotionSpec spec(@NonNull Role role) { return specs.get(Objects.requireNonNull(role)); }
    /** Initial and injected velocity multiplier, default 1. */
    public double strength() { return strength; }

    /** Global frequency map, then role map. Explicit overrides win over both. */
    public static final class Builder {
        private final EnumMap<Role, MotionSpec> overrides = new EnumMap<>(Role.class);
        private final EnumMap<Role, DoubleUnaryOperator> transforms = new EnumMap<>(Role.class);
        private DoubleUnaryOperator scale = DoubleUnaryOperator.identity();
        private double strength = 1;

        @NonNull public Builder override(@NonNull Role role, @NonNull MotionSpec spec) {
            overrides.put(Objects.requireNonNull(role), Objects.requireNonNull(spec));
            return this;
        }
        @NonNull public Builder override(@NonNull Role role, double omega, double zeta) {
            return override(role, new MotionSpec(omega, zeta));
        }
        /** Positive global multiplier for all non-overridden angular frequencies. */
        @NonNull public Builder scale(double factor) {
            if (!(factor > 0 && Double.isFinite(factor))) throw new IllegalArgumentException("Invalid speed");
            return scale(speed -> speed * factor);
        }
        /** Global transform, rad/s to rad/s. Evaluated at build time. */
        @NonNull public Builder scale(@NonNull DoubleUnaryOperator fn) {
            scale = Objects.requireNonNull(fn);
            return this;
        }
        /** Maps a single role's angular frequency after global scaling. */
        @NonNull public Builder scale(@NonNull Role role, @NonNull DoubleUnaryOperator fn) {
            transforms.put(Objects.requireNonNull(role), Objects.requireNonNull(fn));
            return this;
        }
        /** Impulse multiplier in [0,2]. */
        @NonNull public Builder strength(double value) {
            if (!(value >= 0 && value <= 2)) throw new IllegalArgumentException("Invalid strength");
            strength = value;
            return this;
        }
        @NonNull public MotionTheme build() { return new MotionTheme(this); }
    }
}
