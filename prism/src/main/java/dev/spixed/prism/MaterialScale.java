package dev.spixed.prism;

/** Integral of a mirrored pair of rates. Unwarped progress has exactly 101 possible inputs. */
final class MaterialScale {
    static final double DEFAULT_EXPONENT = 1.5;
    private static final MaterialScale STANDARD = new MaterialScale(DEFAULT_EXPONENT);
    private final double[] table = new double[101];
    private final double power;

    static MaterialScale of(double exponent) {
        return exponent == DEFAULT_EXPONENT ? STANDARD : new MaterialScale(exponent);
    }

    private MaterialScale(double exponent) {
        power = 1 + exponent;
        for (int i = 0; i < table.length; i++) table[i] = bias(i / 100.0);
    }

    private double bias(double t) {
        return (1 - Math.pow(1 - t, power) - Math.pow(t, power)) / power;
    }

    float at(float start, float end, float gain, int percent, double t, boolean warped) {
        double weight = 1 - t - gain * (warped ? bias(t) : table[percent]);
        return (float) (end + (start - end) * weight);
    }
}
