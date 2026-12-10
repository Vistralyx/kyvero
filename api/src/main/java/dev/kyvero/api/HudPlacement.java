package dev.kyvero.api;

import java.util.Objects;

/** User-editable widget placement. Offsets are fractions of the visible screen's width and height. */
public record HudPlacement(HudAnchor anchor, double offsetX, double offsetY, double scale,
                           boolean visible, boolean locked) {
    public static final double MIN_SCALE = .40;
    public static final double MAX_SCALE = 3;

    public HudPlacement {
        Objects.requireNonNull(anchor, "anchor");
        if (!Double.isFinite(offsetX) || !Double.isFinite(offsetY) || Math.abs(offsetX) > 1 || Math.abs(offsetY) > 1
                || !Double.isFinite(scale) || scale < MIN_SCALE || scale > MAX_SCALE) {
            throw new IllegalArgumentException("Invalid HUD placement");
        }
    }

    public HudPlacement moved(double x, double y) {
        return new HudPlacement(anchor, x, y, scale, visible, locked);
    }

    public HudPlacement scaled(double value) {
        return new HudPlacement(anchor, offsetX, offsetY, value, visible, locked);
    }

    public HudPlacement aligned(HudAnchor value, double x, double y) {
        return new HudPlacement(value, x, y, scale, visible, locked);
    }

    public HudPlacement visibility(boolean value) {
        return new HudPlacement(anchor, offsetX, offsetY, scale, value, locked);
    }

    public HudPlacement lock(boolean value) {
        return new HudPlacement(anchor, offsetX, offsetY, scale, visible, value);
    }
}
