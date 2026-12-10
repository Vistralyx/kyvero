package dev.kyvero.core.ui;

import dev.kyvero.api.HudAnchor;
import dev.kyvero.api.HudPlacement;
import dev.kyvero.api.HudWidget;
import dev.kyvero.core.KyveroRuntime;
import dev.kyvero.core.config.Appearance;
import dev.kyvero.core.hud.HudLayout;
import dev.kyvero.core.hud.HudSnap;
import dev.kyvero.core.hud.HudWidgets;
import dev.kyvero.core.hud.HudWidgets.Entry;
import dev.kyvero.core.hud.HudWidgets.Position;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/** Paints only inert descriptors and manipulates profile placement data. */
public final class HudEditor {
    private record Scene(UiRect rectangle, double width, double height, double zoom) {
        UiRect toDesign(UiRect local) {
            return new UiRect(rectangle.x() + local.x() * zoom, rectangle.y() + local.y() * zoom,
                    local.width() * zoom, local.height() * zoom);
        }
    }

    private record Element(Entry entry, HudPlacement placement, Position position) {
        String key() { return entry.key(); }
        UiRect bounds() { return position.bounds(); }
    }

    private record Drag(Scene scene, double startX, double startY, UiRect group,
                        List<Element> movable, List<UiRect> neighbors, String toggleAfterClick) {}

    private final KyveroRuntime runtime;
    private final LinkedHashSet<String> selected = new LinkedHashSet<>();
    private List<Element> elements = List.of();
    private Scene scene;
    private Drag drag;
    private boolean multi;
    private boolean moved;
    private double widgetRadius;

    public HudEditor(KyveroRuntime runtime) { this.runtime = runtime; }

    public void draw(KyveroMenu menu, UiRect body) {
        UiCanvas canvas = menu.canvas();
        HudLayout layout = runtime.config().hudLayout();
        Appearance appearance = runtime.config().appearance();
        List<Entry> entries = runtime.hudWidgets().entries();
        widgetRadius = menu.widgetRadius(6);
        drawOptions(menu, body, layout, entries);

        double reserved = entries.isEmpty() ? 30 : 101;
        UiRect sample = new UiRect(body.x(), body.y() + 30, body.width(), Math.max(12, body.height() - reserved));
        canvas.rounded(sample, menu.widgetRadius(13), appearance.background());
        canvas.stroke(sample, menu.widgetRadius(13), 1, appearance.border());
        scene = scene(canvas.viewport(), sample.inset(6));
        UiRect screen = scene.rectangle;
        elements = entries.stream().map(entry -> {
            HudPlacement placement = HudWidgets.placement(entry, layout);
            return new Element(entry, placement, HudWidgets.position(entry, placement, scene.width, scene.height, layout.compact()));
        }).toList();
        if (entries.isEmpty()) {
            drawEmpty(menu, sample, appearance);
            return;
        }

        canvas.rounded(screen, menu.widgetRadius(6), appearance.surface());
        canvas.stroke(screen, menu.widgetRadius(6), 1, appearance.border());
        canvas.pushClip(screen.inset(1));
        try {
            if (layout.grid()) drawGrid(canvas, appearance.border(), layout.gridSize());
            for (Element element : elements) if (!selected.contains(element.key())) drawElement(menu, element, appearance, false);
            for (Element element : elements) if (selected.contains(element.key())) drawElement(menu, element, appearance, true);
        } finally {
            canvas.popClip();
        }
        drawSelection(menu, new UiRect(body.x(), sample.bottom() + 3, body.width(), 65), appearance);
    }

    private void drawOptions(KyveroMenu menu, UiRect body, HudLayout layout, List<Entry> entries) {
        UiRect row = new UiRect(body.x(), body.y(), body.width(), 25);
        menu.button("hud/grid", slot(row, 0, 5), menu.tr("Grid", "Raster"),
                menu.tr("Display the layout grid", "Layoutraster anzeigen"), () -> {
                    HudLayout current = runtime.config().hudLayout();
                    runtime.config().setHudLayout(current.options(!current.grid(), current.snap(), current.gridSize(), current.compact()));
                }, layout.grid());
        menu.button("hud/snap", slot(row, 1, 5), menu.tr("Snap", "Einrasten"),
                menu.tr("Snap to screen edges, other widgets and the visible grid", "An Bildschirmkanten, Widgets und sichtbarem Raster einrasten"), () -> {
                    HudLayout current = runtime.config().hudLayout();
                    runtime.config().setHudLayout(current.options(current.grid(), !current.snap(), current.gridSize(), current.compact()));
                }, layout.snap());
        menu.button("hud/compact", slot(row, 2, 5), menu.tr("Compact", "Kompakt"),
                menu.tr("Reduce widget size in small windows", "Widgets in kleinen Fenstern verkleinern"), () -> {
                    HudLayout current = runtime.config().hudLayout();
                    runtime.config().setHudLayout(current.options(current.grid(), current.snap(), current.gridSize(), !current.compact()));
                }, layout.compact());
        menu.button("hud/multi", slot(row, 3, 5), menu.tr("Multi-select", "Mehrfachwahl"),
                menu.tr("Select several widgets to move together", "Mehrere Widgets gemeinsam verschieben"), () -> {
                    multi = !multi;
                    if (!multi && selected.size() > 1) {
                        String keep = selected.getLast();
                        selected.clear();
                        selected.add(keep);
                    }
                }, multi);
        if (!entries.isEmpty()) menu.button("hud/next", slot(row, 4, 5), menu.tr("Next widget", "Nächstes Widget"),
                menu.tr("Select the next widget even if it is covered or hidden", "Nächstes Widget auswählen, auch wenn es verdeckt oder unsichtbar ist"),
                () -> next(entries), false);
    }

    private void drawEmpty(KyveroMenu menu, UiRect sample, Appearance appearance) {
        menu.clippedText(menu.tr("No editable HUD widgets", "Keine bearbeitbaren HUD-Widgets"),
                sample.x() + 18, sample.y() + 24, 18, appearance.text(), sample.width() - 36);
        menu.clippedText(menu.tr("Compatible add-ons can declare their HUD to appear here.",
                        "Kompatible Add-ons können ihr HUD hier zur Bearbeitung anmelden."),
                sample.x() + 18, sample.y() + 55, 13, appearance.text(), sample.width() - 36);
    }

    private void drawGrid(UiCanvas canvas, int color, int grid) {
        int tint = color & 0x00ffffff | 0x4a000000;
        UiRect area = scene.rectangle;
        for (int x = grid; x < scene.width; x += grid) {
            canvas.rounded(new UiRect(area.x() + x * scene.zoom, area.y(), .65, area.height()), 0, tint);
        }
        for (int y = grid; y < scene.height; y += grid) {
            canvas.rounded(new UiRect(area.x(), area.y() + y * scene.zoom, area.width(), .65), 0, tint);
        }
    }

    private void drawElement(KyveroMenu menu, Element element, Appearance appearance, boolean active) {
        UiCanvas canvas = menu.canvas();
        UiRect box = scene.toDesign(element.bounds());
        int accent = appearance.accent();
        int face = active ? (accent & 0x00ffffff | 0x31000000) : appearance.background();
        int edge = active ? accent : appearance.border();
        if (!element.placement.visible()) {
            face &= 0x52ffffff;
            edge = edge & 0x00ffffff | 0x75000000;
        }
        canvas.rounded(box, widgetRadius, face);
        canvas.stroke(box, widgetRadius, active ? 2 : 1, edge);
        if (box.width() < 12 || box.height() < 12) return;

        canvas.pushClip(box.inset(2));
        try {
            if (element.entry.widget().preview().isEmpty()) {
                menu.clippedText(element.entry.widget().name().get(runtime.german()), box.x() + 3, box.y() + 3,
                        11, appearance.text(), box.width() - 6);
            }
            for (HudWidget.PreviewText line : element.entry.widget().preview()) {
                double zoom = scene.zoom * element.position.scale();
                double x = box.x() + line.x() * zoom + 3;
                double y = box.y() + line.y() * zoom + 2;
                int size = Math.clamp((int) Math.round(9 * zoom), 9, 28);
                int argb = element.placement.visible() ? line.argb() : line.argb() & 0x67ffffff;
                menu.clippedText(line.text().get(runtime.german()), x, y, size, argb, box.right() - x - 3);
            }
        } finally {
            canvas.popClip();
        }
    }

    private void drawSelection(KyveroMenu menu, UiRect area, Appearance appearance) {
        List<Element> chosen = selection();
        String summary = menu.tr("Select a widget to move or edit it.", "Widget zum Verschieben oder Bearbeiten auswählen.");
        if (chosen.size() == 1) {
            Element element = chosen.getFirst();
            summary = element.entry.widget().name().get(runtime.german()) + " · " + Math.round(element.placement.scale() * 100) + "%"
                    + (element.placement.locked() ? menu.tr(" · Locked", " · Gesperrt") : "")
                    + (element.placement.visible() ? "" : menu.tr(" · Hidden", " · Ausgeblendet"));
        } else if (chosen.size() > 1) summary = chosen.size() + menu.tr(" widgets selected", " Widgets ausgewählt");
        menu.clippedText(summary, area.x(), area.y() + 1, 12, appearance.text(), area.width());
        if (chosen.isEmpty()) return;

        UiRect row = new UiRect(area.x(), area.y() + 16, area.width(), 22);
        control(menu, row, 0, 5, "smaller", menu.tr("Scale −", "Skala −"), menu.tr("Decrease scale", "Skala verkleinern"),
                () -> scale(-.1), false);
        control(menu, row, 1, 5, "larger", menu.tr("Scale +", "Skala +"), menu.tr("Increase scale", "Skala vergrößern"),
                () -> scale(.1), false);
        boolean allLocked = chosen.stream().allMatch(element -> element.placement.locked());
        control(menu, row, 2, 5, "lock", allLocked ? menu.tr("Unlock", "Entsperren") : menu.tr("Lock", "Sperren"),
                menu.tr("Lock or unlock the position", "Position sperren oder entsperren"),
                () -> editSelected((entry, placement) -> placement.lock(!allLocked), false), allLocked);
        boolean allHidden = chosen.stream().noneMatch(element -> element.placement.visible());
        control(menu, row, 3, 5, "visibility", allHidden ? menu.tr("Show", "Anzeigen") : menu.tr("Hide", "Ausblenden"),
                menu.tr("Toggle visibility in play", "Sichtbarkeit im Spiel umschalten"),
                () -> editSelected((entry, placement) -> placement.visibility(allHidden), false), allHidden);
        control(menu, row, 4, 5, "reset", menu.tr("Reset", "Reset"), menu.tr("Restore the default position", "Standardposition wiederherstellen"),
                () -> editSelected((entry, placement) -> {
                    HudPlacement original = entry.widget().defaultPlacement();
                    return placement.aligned(original.anchor(), original.offsetX(), original.offsetY());
                }, true), false);

        UiRect align = new UiRect(row.x(), row.bottom() + 3, row.width(), 21);
        String[] english = {"Align left", "Center horizontally", "Align right", "Align top", "Center vertically", "Align bottom"};
        String[] german = {"Links ausrichten", "Horizontal zentrieren", "Rechts ausrichten", "Oben ausrichten", "Vertikal zentrieren", "Unten ausrichten"};
        String[] symbols = {"←", "↔", "→", "↑", "↕", "↓"};
        for (int i = 0; i < symbols.length; i++) {
            int direction = i;
            control(menu, align, i, 6, "align/" + i, symbols[i], menu.tr(english[i], german[i]),
                    () -> align(direction < 3, direction % 3), false);
        }
    }

    private static void control(KyveroMenu menu, UiRect row, int slot, int count, String id, String label, String hint,
                                Runnable action, boolean active) {
        menu.button("hud/" + id, slot(row, slot, count), label, hint, action, active);
    }

    private static UiRect slot(UiRect row, int index, int count) {
        double width = (row.width() + 4) / count;
        return new UiRect(row.x() + index * width, row.y(), width - 4, row.height());
    }

    private static Scene scene(Viewport viewport, UiRect bounds) {
        double width = Math.max(1, Math.ceil(viewport.x() * 2 + viewport.width() * viewport.scale()));
        double height = Math.max(1, Math.ceil(viewport.y() * 2 + viewport.height() * viewport.scale()));
        double scale = Math.max(.001, Math.min(bounds.width() / width, bounds.height() / height));
        double w = width * scale;
        double h = height * scale;
        return new Scene(new UiRect(bounds.x() + (bounds.width() - w) / 2, bounds.y() + (bounds.height() - h) / 2, w, h),
                width, height, scale);
    }

    private List<Element> selection() { return elements.stream().filter(element -> selected.contains(element.key())).toList(); }

    private void next(List<Entry> entries) {
        String current = selected.isEmpty() ? "" : selected.getLast();
        int next = 0;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).key().equals(current)) {
                next = (i + 1) % entries.size();
                break;
            }
        }
        if (!multi) selected.clear();
        selected.add(entries.get(next).key());
    }

    public boolean click(double designX, double designY) {
        if (scene == null || !scene.rectangle.inset(1).contains(designX, designY)) return false;
        Element hit = hit(designX, designY, true);
        if (hit == null) hit = hit(designX, designY, false);
        if (hit == null) {
            selected.clear();
            return true;
        }
        String toggle = multi && selected.contains(hit.key()) ? hit.key() : null;
        if (!multi) selected.clear();
        selected.add(hit.key());
        List<Element> movable = new ArrayList<>();
        List<UiRect> neighbors = new ArrayList<>();
        HudLayout current = runtime.config().hudLayout();
        for (Element element : elements) {
            HudPlacement placement = HudWidgets.placement(element.entry, current);
            if (selected.contains(element.key()) && !placement.locked()) {
                movable.add(new Element(element.entry, placement,
                        HudWidgets.position(element.entry, placement, scene.width, scene.height, current.compact())));
            } else if (placement.visible()) neighbors.add(element.bounds());
        }
        UiRect bounds = group(movable);
        moved = false;
        drag = new Drag(scene, designX, designY, bounds, List.copyOf(movable), List.copyOf(neighbors), toggle);
        return true;
    }

    private Element hit(double designX, double designY, boolean selectedOnly) {
        for (int i = elements.size() - 1; i >= 0; i--) {
            Element element = elements.get(i);
            if (selected.contains(element.key()) == selectedOnly
                    && scene.toDesign(element.bounds()).contains(designX, designY, widgetRadius)) return element;
        }
        return null;
    }

    public boolean drag(double designX, double designY) {
        if (drag == null) return false;
        if (drag.movable.isEmpty()) return true;
        double x = (designX - drag.startX) / drag.scene.zoom;
        double y = (designY - drag.startY) / drag.scene.zoom;
        if (!moved && Math.abs(designX - drag.startX) + Math.abs(designY - drag.startY) < 2) return true;
        moved = true;
        HudLayout layout = runtime.config().hudLayout();
        HudSnap.Move offset = HudSnap.move(drag.group, x, y, drag.scene.width, drag.scene.height,
                drag.neighbors, layout, Math.min(12, 4 / drag.scene.zoom));
        Map<String, HudPlacement> changes = new HashMap<>();
        for (Element element : drag.movable) {
            UiRect bounds = element.bounds();
            changes.put(element.key(), HudWidgets.at(element.placement, bounds, bounds.x() + offset.x(),
                    bounds.y() + offset.y(), drag.scene.width, drag.scene.height));
        }
        runtime.config().setHudLayout(layout.withPlacements(changes));
        return true;
    }

    public boolean release() {
        if (drag == null) return false;
        if (!moved && drag.toggleAfterClick != null) selected.remove(drag.toggleAfterClick);
        drag = null;
        return true;
    }

    public void clear() {
        drag = null;
        scene = null;
        selected.clear();
        elements = List.of();
    }

    private void scale(double delta) {
        editSelected((entry, placement) -> placement.scaled(Math.clamp(Math.round((placement.scale() + delta) * 100) / 100d,
                HudPlacement.MIN_SCALE, HudPlacement.MAX_SCALE)), true);
    }

    private void align(boolean horizontal, int edge) {
        editSelected((entry, placement) -> {
            HudAnchor original = placement.anchor();
            int index = horizontal ? (int) (original.y() * 2) * 3 + edge : edge * 3 + (int) (original.x() * 2);
            return placement.aligned(HudAnchor.values()[index], horizontal ? 0 : placement.offsetX(), horizontal ? placement.offsetY() : 0);
        }, true);
    }

    private void editSelected(BiFunction<Entry, HudPlacement, HudPlacement> edit, boolean moving) {
        HudLayout layout = runtime.config().hudLayout();
        Map<String, HudPlacement> changes = new HashMap<>();
        for (Element element : selection()) {
            HudPlacement current = HudWidgets.placement(element.entry, layout);
            if (moving && current.locked()) continue;
            HudPlacement updated = edit.apply(element.entry, current);
            if (!current.equals(updated)) changes.put(element.key(), updated);
        }
        runtime.config().setHudLayout(layout.withPlacements(changes));
    }

    private static UiRect group(List<Element> elements) {
        if (elements.isEmpty()) return new UiRect(0, 0, 0, 0);
        UiRect first = elements.getFirst().bounds();
        double x = first.x(), y = first.y(), right = first.right(), bottom = first.bottom();
        for (Element element : elements) {
            UiRect bounds = element.bounds();
            x = Math.min(x, bounds.x());
            y = Math.min(y, bounds.y());
            right = Math.max(right, bounds.right());
            bottom = Math.max(bottom, bounds.bottom());
        }
        return new UiRect(x, y, right - x, bottom - y);
    }
}
