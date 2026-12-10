package dev.kyvero.api;

/** A closed interval with two finite endpoints. */
public record NumericRange(double minimum, double maximum) {
    public NumericRange {
        if (!Double.isFinite(minimum) || !Double.isFinite(maximum) || minimum > maximum) {
            throw new IllegalArgumentException("Invalid range endpoints");
        }
    }

    public boolean contains(double value) {
        return value >= minimum && value <= maximum;
    }
}
