package dev.kyvero.core.ui;

/** A rectangle expressed in menu design units, including its half-open hit area. */
public record UiRect(double x, double y, double width, double height) {
    public double right() { return x + width; }
    public double bottom() { return y + height; }

    public UiRect inset(double amount) {
        return new UiRect(x + amount, y + amount, Math.max(0, width - 2 * amount), Math.max(0, height - 2 * amount));
    }

    public boolean contains(double px, double py) {
        return width > 0 && height > 0 && px >= x && py >= y && px < right() && py < bottom();
    }

    public boolean contains(double px, double py, double radius) {
        if (!contains(px, py)) return false;
        double r = Math.min(Math.max(0, radius), Math.min(width, height) / 2);
        double dx = px - Math.clamp(px, x + r, right() - r);
        double dy = py - Math.clamp(py, y + r, bottom() - r);
        return dx * dx + dy * dy <= r * r;
    }

    public UiRect intersection(UiRect other) {
        double left = Math.max(x, other.x);
        double top = Math.max(y, other.y);
        return new UiRect(left, top, Math.max(0, Math.min(right(), other.right()) - left),
                Math.max(0, Math.min(bottom(), other.bottom()) - top));
    }
}
