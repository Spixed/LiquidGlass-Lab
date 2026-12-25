package dev.spixed.atelier;

/** Unit-mass natural frequency in rad/s (0,1000] and damping ratio in (0,1]. */
public record MotionSpec(double omega, double zeta) {
    public MotionSpec {
        if (!(omega > 0 && omega <= 1000 && zeta > 0 && zeta <= 1)) {
            throw new IllegalArgumentException("Expected omega in (0,1000], zeta in (0,1]");
        }
    }
}
