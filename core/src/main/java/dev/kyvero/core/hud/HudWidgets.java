package dev.kyvero.core.hud;

import dev.kyvero.api.Hud;
import dev.kyvero.api.HudPlacement;
import dev.kyvero.api.HudWidget;
import dev.kyvero.core.config.CoreConfig;
import dev.kyvero.core.ui.UiRect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Manages the static HUD catalog and the common preview/game placement transform. */
public final class HudWidgets {
    public record Entry(String moduleId, HudWidget widget) {
        public Entry {
            Objects.requireNonNull(moduleId);
            Objects.requireNonNull(widget);
        }

        public String key() { return moduleId + "/" + widget.id(); }
    }

    public record Position(UiRect bounds, double scale) {}

    private final CoreConfig config;
    private final List<Entry> declarations = new ArrayList<>();
    private List<Entry> snapshot;

    public HudWidgets(CoreConfig config) { this.config = config; }

    public void add(String moduleId, Collection<HudWidget> widgets) {
        if (widgets.isEmpty()) return;
        for (HudWidget widget : widgets) declarations.add(new Entry(moduleId, widget));
        snapshot = null;
    }

    public List<Entry> entries() {
        if (snapshot == null) snapshot = List.copyOf(declarations);
        return snapshot;
    }

    public static HudPlacement placement(Entry entry, HudLayout layout) {
        return layout.placements().getOrDefault(entry.key(), entry.widget().defaultPlacement());
    }

    public static Position position(Entry entry, HudPlacement placement, double width, double height, boolean compact) {
        double factor = compact ? Math.clamp(Math.min(width / 440, height / 270), .55, 1) : 1;
        double scale = Math.min(placement.scale() * factor, Math.min(width / entry.widget.width(), height / entry.widget.height()));
        double elementWidth = entry.widget.width() * scale;
        double elementHeight = entry.widget.height() * scale;
        double x = placement.anchor().x() * (width - elementWidth) + placement.offsetX() * width;
        double y = placement.anchor().y() * (height - elementHeight) + placement.offsetY() * height;
        return new Position(new UiRect(Math.clamp(x, 0, Math.max(0, width - elementWidth)),
                Math.clamp(y, 0, Math.max(0, height - elementHeight)), elementWidth, elementHeight), scale);
    }

    public static HudPlacement at(HudPlacement placement, UiRect bounds, double x, double y, double width, double height) {
        return placement.moved(Math.clamp((x - placement.anchor().x() * (width - bounds.width())) / width, -1, 1),
                Math.clamp((y - placement.anchor().y() * (height - bounds.height())) / height, -1, 1));
    }

    public Consumer<Hud> managed(String moduleId, HudWidget widget, Consumer<Hud> callback) {
        Entry entry = new Entry(moduleId, widget);
        Objects.requireNonNull(callback);
        return hud -> {
            HudLayout layout = config.hudLayout();
            HudPlacement placement = placement(entry, layout);
            if (!placement.visible() || hud.width() <= 0 || hud.height() <= 0) return;
            Position positioned = position(entry, placement, hud.width(), hud.height(), layout.compact());
            UiRect bounds = positioned.bounds;
            Hud local = new Hud() {
                @Override public int width() { return widget.width(); }
                @Override public int height() { return widget.height(); }

                @Override
                public void text(int x, int y, String text, int color) {
                    if (x < 0 || y < 0 || x >= width() || y >= height()) return;
                    double actualX = bounds.x() + x * positioned.scale;
                    double actualY = bounds.y() + y * positioned.scale;
                    if (hud instanceof HudSurface surface) surface.scaledText(actualX, actualY, text, color, positioned.scale);
                    else hud.text((int) Math.round(actualX), (int) Math.round(actualY), text, color);
                }
            };
            if (hud instanceof HudSurface surface) {
                surface.clip((int) Math.floor(bounds.x()), (int) Math.floor(bounds.y()), (int) Math.ceil(bounds.right()),
                        (int) Math.ceil(bounds.bottom()), () -> callback.accept(local));
            } else callback.accept(local);
        };
    }
}
