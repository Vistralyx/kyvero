package dev.kyvero.core.hud;

import dev.kyvero.core.ui.UiRect;

import java.util.ArrayList;
import java.util.List;

/** Computes one translation for every movable widget in a group. */
public final class HudSnap {
    public record Move(double x, double y) {}

    private HudSnap() {}

    public static Move move(UiRect group, double desiredX, double desiredY, double width, double height,
                            List<UiRect> neighbors, HudLayout layout, double proximity) {
        double x = desiredX;
        double y = desiredY;
        if (layout.snap()) {
            List<Double> xs = new ArrayList<>(List.of(0d, width / 2, width));
            List<Double> ys = new ArrayList<>(List.of(0d, height / 2, height));
            for (UiRect neighbor : neighbors) {
                xs.addAll(List.of(neighbor.x(), neighbor.x() + neighbor.width() / 2, neighbor.right()));
                ys.addAll(List.of(neighbor.y(), neighbor.y() + neighbor.height() / 2, neighbor.bottom()));
            }
            int grid = layout.grid() ? layout.gridSize() : 0;
            x += adjustment(group.x() + x, group.width(), xs, grid, proximity);
            y += adjustment(group.y() + y, group.height(), ys, grid, proximity);
        }
        return new Move(Math.clamp(x, -group.x(), Math.max(-group.x(), width - group.right())),
                Math.clamp(y, -group.y(), Math.max(-group.y(), height - group.bottom())));
    }

    private static double adjustment(double start, double size, List<Double> stops, int grid, double proximity) {
        double closest = Double.POSITIVE_INFINITY;
        for (double from : new double[]{start, start + size / 2, start + size}) {
            for (double stop : stops) {
                double candidate = stop - from;
                if (Math.abs(candidate) < Math.abs(closest)) closest = candidate;
            }
        }
        if (grid > 0) {
            double candidate = Math.round(start / grid) * grid - start;
            if (Math.abs(candidate) < Math.abs(closest)) closest = candidate;
        }
        return Math.abs(closest) <= proximity ? closest : 0;
    }
}
