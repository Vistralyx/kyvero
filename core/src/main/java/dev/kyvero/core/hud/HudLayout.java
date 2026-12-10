package dev.kyvero.core.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.kyvero.api.HudAnchor;
import dev.kyvero.api.HudPlacement;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** Immutable profile data. Unknown add-on IDs are retained for removed or disabled add-ons. */
public record HudLayout(Map<String, HudPlacement> placements, boolean grid, boolean snap, int gridSize, boolean compact) {
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_-]{1,63}:[a-z][a-z0-9_-]{0,63}/[a-z][a-z0-9_-]{0,47}");
    private static final int LIMIT = 4096;
    private static final HudLayout DEFAULT = new HudLayout(Map.of(), false, true, 12, false);

    public HudLayout {
        placements = Map.copyOf(placements);
        if (placements.size() > LIMIT || gridSize < 4 || gridSize > 96
                || placements.keySet().stream().anyMatch(key -> !ID.matcher(key).matches())) {
            throw new IllegalArgumentException("Invalid HUD layout");
        }
    }

    public static HudLayout defaults() { return DEFAULT; }

    public HudLayout withPlacements(Map<String, HudPlacement> changes) {
        if (changes.isEmpty()) return this;
        Map<String, HudPlacement> updated = new TreeMap<>(placements);
        updated.putAll(changes);
        return new HudLayout(updated, grid, snap, gridSize, compact);
    }

    public HudLayout reset(Collection<String> keys) {
        Map<String, HudPlacement> updated = new TreeMap<>(placements);
        if (!updated.keySet().removeAll(keys)) return this;
        return new HudLayout(updated, grid, snap, gridSize, compact);
    }

    public HudLayout options(boolean grid, boolean snap, int gridSize, boolean compact) {
        return new HudLayout(placements, grid, snap, gridSize, compact);
    }

    public JsonObject encode() {
        JsonObject root = new JsonObject();
        root.addProperty("grid", grid);
        root.addProperty("snap", snap);
        root.addProperty("gridSize", gridSize);
        root.addProperty("compact", compact);
        JsonObject items = new JsonObject();
        new TreeMap<>(placements).forEach((key, placement) -> {
            JsonObject item = new JsonObject();
            item.addProperty("anchor", placement.anchor().name());
            item.addProperty("x", placement.offsetX());
            item.addProperty("y", placement.offsetY());
            item.addProperty("scale", placement.scale());
            item.addProperty("visible", placement.visible());
            item.addProperty("locked", placement.locked());
            items.add(key, item);
        });
        root.add("placements", items);
        return root;
    }

    public static HudLayout decode(JsonObject root) {
        Map<String, HudPlacement> placements = new TreeMap<>();
        if (root.has("placements")) {
            JsonObject items = object(root.get("placements"), "HUD placements");
            if (items.size() > LIMIT) throw new IllegalArgumentException("Too many HUD placements");
            items.entrySet().forEach(entry -> {
                JsonObject item = object(entry.getValue(), "HUD placement");
                JsonElement anchor = item.get("anchor");
                if (anchor == null || !anchor.isJsonPrimitive() || !anchor.getAsJsonPrimitive().isString()) {
                    throw new IllegalArgumentException("Invalid HUD anchor");
                }
                HudPlacement parsed = new HudPlacement(HudAnchor.valueOf(anchor.getAsString()),
                        number(item, "x"), number(item, "y"), number(item, "scale"),
                        bool(item, "visible", true), bool(item, "locked", false));
                placements.put(entry.getKey(), parsed);
            });
        }
        double step = root.has("gridSize") ? number(root, "gridSize") : DEFAULT.gridSize;
        if (step < 4 || step > 96 || step != Math.rint(step)) throw new IllegalArgumentException("Invalid HUD grid size");
        return new HudLayout(placements, bool(root, "grid", DEFAULT.grid), bool(root, "snap", DEFAULT.snap), (int) step,
                bool(root, "compact", DEFAULT.compact));
    }

    private static JsonObject object(JsonElement value, String name) {
        if (value == null || !value.isJsonObject()) throw new IllegalArgumentException("Invalid " + name);
        return value.getAsJsonObject();
    }

    private static double number(JsonObject item, String name) {
        JsonElement value = item.get(name);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Invalid HUD number: " + name);
        }
        return value.getAsDouble();
    }

    private static boolean bool(JsonObject item, String name, boolean fallback) {
        JsonElement value = item.get(name);
        if (value == null) return fallback;
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException("Invalid HUD flag: " + name);
        }
        return value.getAsBoolean();
    }
}
