package dev.kyvero.core.ui;

import java.util.ArrayList;
import java.util.List;

/** GUI position/color quads with a coverage ramp one framebuffer pixel wide. */
public final class RoundedMesh {
    private record Point(float x, float y) {}

    @FunctionalInterface
    public interface Vertex {
        void add(float x, float y, int color);
    }

    private RoundedMesh() {}

    public static void emit(UiRect box, double radius, double stroke, double pixel, int color, Vertex vertices) {
        if (box.width() <= 0 || box.height() <= 0 || color >>> 24 == 0) return;
        double aa = Math.min(pixel * .5, Math.min(box.width(), box.height()) * .24);
        double r = radius(box, radius);
        int segments = Math.clamp((int) Math.ceil(Math.PI * r / (2 * pixel * 2.8)), 3, 32);
        List<Point> fillEdge = outline(box.inset(aa), r - aa, segments);
        List<Point> outside = outline(box.inset(-aa), r + aa, segments);
        ring(vertices, outside, fillEdge, color & 0x00ffffff, color);
        if (stroke <= 0 || Math.min(box.width(), box.height()) <= 2 * (stroke + aa)) {
            Point center = new Point((float) (box.x() + box.width() / 2), (float) (box.y() + box.height() / 2));
            for (int i = 0; i < fillEdge.size(); i++) {
                Point a = fillEdge.get(i);
                Point b = fillEdge.get((i + 1) % fillEdge.size());
                quad(vertices, center, a, b, b, color, color, color, color);
            }
        } else {
            double innerRadius = r - stroke;
            List<Point> fullInner = outline(box.inset(stroke - aa), innerRadius + aa, segments);
            List<Point> inner = outline(box.inset(stroke + aa), innerRadius - aa, segments);
            ring(vertices, fillEdge, fullInner, color, color);
            ring(vertices, fullInner, inner, color, color & 0x00ffffff);
        }
    }

    private static double radius(UiRect rect, double radius) {
        return Math.clamp(radius, 0, Math.min(rect.width(), rect.height()) / 2);
    }

    private static List<Point> outline(UiRect box, double radius, int segments) {
        double r = radius(box, radius);
        double[] x = {box.right() - r, box.x() + r, box.x() + r, box.right() - r};
        double[] y = {box.bottom() - r, box.bottom() - r, box.y() + r, box.y() + r};
        List<Point> points = new ArrayList<>(4 * (segments + 1));
        for (int corner = 0; corner < 4; corner++) {
            for (int step = 0; step <= segments; step++) {
                double angle = (corner + step / (double) segments) * Math.PI / 2;
                points.add(new Point((float) (x[corner] + r * Math.cos(angle)),
                        (float) (y[corner] + r * Math.sin(angle))));
            }
        }
        return points;
    }

    private static void ring(Vertex vertices, List<Point> outer, List<Point> inner, int outerColor, int innerColor) {
        for (int i = 0; i < outer.size(); i++) {
            int next = (i + 1) % outer.size();
            quad(vertices, outer.get(i), outer.get(next), inner.get(next), inner.get(i),
                    outerColor, outerColor, innerColor, innerColor);
        }
    }

    private static void quad(Vertex out, Point a, Point b, Point c, Point d, int ca, int cb, int cc, int cd) {
        // Match vanilla's GUI winding (top-left, bottom-left, bottom-right, top-right).
        out.add(a.x, a.y, ca);
        out.add(d.x, d.y, cd);
        out.add(c.x, c.y, cc);
        out.add(b.x, b.y, cb);
    }
}
