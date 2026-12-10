package dev.kyvero.core.ui;

import dev.kyvero.api.NumericRange;
import dev.kyvero.api.RegistryFilter;
import dev.kyvero.api.RegistryKind;
import dev.kyvero.api.Setting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A dialog draft. Nothing mutates module configuration until the user applies it. */
final class SettingPicker {
    private record Searchable(RegistryEntry entry, String term) {}

    final Setting<?> setting;
    private final Map<String, RegistryEntry> registry = new LinkedHashMap<>();
    private final LinkedHashSet<String> include = new LinkedHashSet<>();
    private final LinkedHashSet<String> exclude = new LinkedHashSet<>();
    private List<Searchable> searchable = List.of();
    private List<RegistryEntry> results = List.of();
    private boolean excluding;
    private String query = "";
    int slot;
    String lower = "";
    String upper = "";

    SettingPicker(Setting<?> setting, Object value, List<RegistryEntry> entries) {
        this.setting = setting;
        switch (setting.type()) {
            case REGISTRY_ID -> {
                if (!((String) value).isEmpty()) include.add((String) value);
            }
            case REGISTRY_LIST -> ((List<?>) value).forEach(id -> include.add((String) id));
            case REGISTRY_FILTER -> {
                RegistryFilter filter = (RegistryFilter) value;
                include.addAll(filter.include());
                exclude.addAll(filter.exclude());
            }
            case SLOT -> slot = (Integer) value;
            case RANGE -> {
                NumericRange range = (NumericRange) value;
                lower = number(range.minimum());
                upper = number(range.maximum());
            }
            default -> throw new IllegalArgumentException("Setting has no picker: " + setting.type());
        }
        entries.forEach(entry -> registry.put(entry.id(), entry));
        if (setting.registryKind() != null) index();
    }

    private void index() {
        List<RegistryEntry> entries = new ArrayList<>();
        LinkedHashSet<String> missing = new LinkedHashSet<>(include);
        missing.addAll(exclude);
        missing.removeAll(registry.keySet());
        missing.forEach(id -> entries.add(RegistryEntry.missing(id)));
        entries.addAll(registry.values().stream()
                .sorted(Comparator.comparing(RegistryEntry::name, String.CASE_INSENSITIVE_ORDER).thenComparing(RegistryEntry::id))
                .toList());
        searchable = entries.stream().map(entry -> new Searchable(entry,
                (entry.id() + ' ' + entry.name()).toLowerCase(Locale.ROOT))).toList();
        searchResults();
    }

    String query() { return query; }
    List<RegistryEntry> results() { return results; }
    boolean excluding() { return excluding; }
    void chooseExclusion(boolean value) { excluding = value; }
    int includeCount() { return include.size(); }
    int excludeCount() { return exclude.size(); }
    boolean selected(String id) { return current().contains(id); }

    void search(String value) {
        query = value;
        searchResults();
    }

    private void searchResults() {
        String[] parts = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
        results = searchable.stream().filter(entry -> {
            for (String part : parts) {
                if (!entry.term.contains(part)) return false;
            }
            return true;
        }).map(Searchable::entry).toList();
    }

    private LinkedHashSet<String> current() {
        return excluding ? exclude : include;
    }

    boolean toggle(RegistryEntry entry) {
        LinkedHashSet<String> selected = current();
        if (selected.remove(entry.id())) return true;
        if (entry.missing() || selected.size() >= RegistryKind.MAX_SELECTION) return false;
        if (setting.type() == Setting.Type.REGISTRY_ID) selected.clear();
        selected.add(entry.id());
        return true;
    }

    void clear() {
        current().clear();
        index();
    }

    Object value() {
        return switch (setting.type()) {
            case REGISTRY_ID -> include.isEmpty() ? "" : include.iterator().next();
            case REGISTRY_LIST -> List.copyOf(include);
            case REGISTRY_FILTER -> new RegistryFilter(List.copyOf(include), List.copyOf(exclude));
            case SLOT -> slot;
            case RANGE -> new NumericRange(parse(lower), parse(upper));
            default -> throw new IllegalStateException("Setting has no picker: " + setting.type());
        };
    }

    void adjust(boolean minimum, int direction) {
        String source = minimum ? lower : upper;
        double base;
        try {
            base = parse(source);
            if (!Double.isFinite(base)) base = minimum ? setting.min() : setting.max();
        } catch (NumberFormatException ignored) {
            base = minimum ? setting.min() : setting.max();
        }
        double next = Math.clamp(base + setting.step() * direction, setting.min(), setting.max());
        if (minimum) lower = number(next);
        else upper = number(next);
    }

    static String number(double value) {
        var exact = java.math.BigDecimal.valueOf(value).stripTrailingZeros();
        return exact.scale() > 9 || Math.abs(value) >= 1e9 ? exact.toString() : exact.toPlainString();
    }

    private static double parse(String value) {
        return Double.parseDouble(value.strip().replace(',', '.'));
    }
}
