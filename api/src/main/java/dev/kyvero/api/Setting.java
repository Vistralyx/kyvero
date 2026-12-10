package dev.kyvero.api;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/** A typed setting. Configure its presentation while constructing the provider's definition. */
public final class Setting<T> {
    public enum Type {
        BOOLEAN, INTEGER, DECIMAL, CHOICE, TEXT, COLOR, KEY,
        REGISTRY_ID, REGISTRY_LIST, REGISTRY_FILTER, SLOT, RANGE
    }

    private final String id;
    private final Label label;
    private final Label group;
    private final Label help;
    private final T defaultValue;
    private final Type type;
    private final double min;
    private final double max;
    private final int maxLength;
    private final List<String> choices;
    private final RegistryKind registryKind;
    private final double step;
    private final Predicate<SettingValues> visible;
    private final Predicate<T> extraValidation;

    private Setting(String id, Label label, Label group, Label help, T defaultValue, Type type,
                    double min, double max, int maxLength, List<String> choices,
                    Predicate<SettingValues> visible, Predicate<T> extraValidation,
                    RegistryKind registryKind, double step) {
        if (!id.matches("[a-z][a-z0-9_-]{0,47}")) {
            throw new IllegalArgumentException("Invalid setting identifier: " + id);
        }
        this.id = id;
        this.label = Objects.requireNonNull(label);
        this.group = Objects.requireNonNull(group);
        this.help = Objects.requireNonNull(help);
        this.defaultValue = Objects.requireNonNull(defaultValue);
        this.type = type;
        this.min = min;
        this.max = max;
        this.maxLength = maxLength;
        this.choices = List.copyOf(choices);
        this.registryKind = registryKind;
        this.step = step;
        this.visible = visible;
        this.extraValidation = extraValidation;
        if (!valid(defaultValue)) {
            throw new IllegalArgumentException("Invalid default for " + id);
        }
    }

    private static <T> Setting<T> base(String id, Label label, T value, Type type,
                                       double min, double max, int length, List<String> choices) {
        return new Setting<>(id, label, Label.of("General", "Allgemein"), Label.of("", ""),
                value, type, min, max, length, choices, values -> true, candidate -> true, null, 0);
    }

    public static Setting<Boolean> bool(String id, Label label, boolean value) {
        return base(id, label, value, Type.BOOLEAN, 0, 0, 0, List.of());
    }

    public static Setting<Integer> integer(String id, Label label, int value, int min, int max) {
        return base(id, label, value, Type.INTEGER, min, max, 0, List.of());
    }

    public static Setting<Double> decimal(String id, Label label, double value, double min, double max) {
        if (!Double.isFinite(min) || !Double.isFinite(max)) {
            throw new IllegalArgumentException("Non-finite range");
        }
        return base(id, label, value, Type.DECIMAL, min, max, 0, List.of());
    }

    public static Setting<String> choice(String id, Label label, String value, List<String> options) {
        if (options.size() > 128 || new HashSet<>(options).size() != options.size()
                || options.stream().anyMatch(option -> option == null || option.isBlank() || option.length() > 128)) {
            throw new IllegalArgumentException("Invalid choices for " + id);
        }
        return base(id, label, value, Type.CHOICE, 0, 0, 0, options);
    }

    public static Setting<String> text(String id, Label label, String value, int maxLength) {
        if (maxLength < 1 || maxLength > 4096) {
            throw new IllegalArgumentException("Invalid text length");
        }
        return base(id, label, value, Type.TEXT, 0, 0, maxLength, List.of());
    }

    public static Setting<Integer> color(String id, Label label, int argb) {
        return base(id, label, argb, Type.COLOR, 0, 0, 0, List.of());
    }

    public static Setting<Key> key(String id, Label label, Key value) {
        return base(id, label, value, Type.KEY, 0, 0, 0, List.of());
    }

    /** The empty string represents no selection. Other values are full namespaced IDs. */
    public static Setting<String> registryId(String id, Label label, RegistryKind kind, String value) {
        return registry(id, label, kind, value, Type.REGISTRY_ID);
    }

    public static Setting<List<String>> registryIds(String id, Label label, RegistryKind kind, List<String> value) {
        return registry(id, label, kind, List.copyOf(value), Type.REGISTRY_LIST);
    }

    public static Setting<RegistryFilter> registryFilter(String id, Label label, RegistryKind kind, RegistryFilter value) {
        return registry(id, label, kind, value, Type.REGISTRY_FILTER);
    }

    private static <T> Setting<T> registry(String id, Label label, RegistryKind kind, T value, Type type) {
        return new Setting<>(id, label, Label.of("General", "Allgemein"), Label.of("", ""),
                value, type, 0, 0, 0, List.of(), values -> true, candidate -> true, Objects.requireNonNull(kind), 0);
    }

    public static Setting<String> item(String id, Label label, String value) {
        return registryId(id, label, RegistryKind.ITEM, value);
    }

    public static Setting<List<String>> items(String id, Label label, List<String> value) {
        return registryIds(id, label, RegistryKind.ITEM, value);
    }

    public static Setting<String> block(String id, Label label, String value) {
        return registryId(id, label, RegistryKind.BLOCK, value);
    }

    public static Setting<List<String>> blocks(String id, Label label, List<String> value) {
        return registryIds(id, label, RegistryKind.BLOCK, value);
    }

    public static Setting<String> entity(String id, Label label, String value) {
        return registryId(id, label, RegistryKind.ENTITY, value);
    }

    public static Setting<List<String>> entities(String id, Label label, List<String> value) {
        return registryIds(id, label, RegistryKind.ENTITY, value);
    }

    /** Uses Minecraft's zero-based hotbar indexes. */
    public static Setting<Integer> hotbarSlot(String id, Label label, int value) {
        return base(id, label, value, Type.SLOT, 0, 8, 0, List.of());
    }

    /** Uses zero-based player inventory indexes, including the hotbar and excluding armor/offhand. */
    public static Setting<Integer> inventorySlot(String id, Label label, int value) {
        return base(id, label, value, Type.SLOT, 0, 35, 0, List.of());
    }

    /** The step controls the picker's increment. Direct values may use finer precision. */
    public static Setting<NumericRange> range(String id, Label label, NumericRange value,
                                               double min, double max, double step) {
        if (!Double.isFinite(min) || !Double.isFinite(max) || min > max || !Double.isFinite(step) || step <= 0) {
            throw new IllegalArgumentException("Invalid range bounds or increment");
        }
        return new Setting<>(id, label, Label.of("General", "Allgemein"), Label.of("", ""),
                value, Type.RANGE, min, max, 0, List.of(), values -> true, candidate -> true, null, step);
    }

    public Setting<T> presentation(Label group, Label help) {
        return new Setting<>(id, label, group, help, defaultValue, type, min, max,
                maxLength, choices, visible, extraValidation, registryKind, step);
    }

    public Setting<T> visibleWhen(Predicate<SettingValues> condition) {
        return new Setting<>(id, label, group, help, defaultValue, type, min, max,
                maxLength, choices, Objects.requireNonNull(condition), extraValidation, registryKind, step);
    }

    public Setting<T> validateWith(Predicate<T> validator) {
        return new Setting<>(id, label, group, help, defaultValue, type, min, max,
                maxLength, choices, visible, Objects.requireNonNull(validator), registryKind, step);
    }

    public boolean visible(SettingValues values) {
        return visible.test(values);
    }

    @SuppressWarnings("unchecked")
    public boolean valid(Object value) {
        boolean matches = switch (type) {
            case BOOLEAN -> value instanceof Boolean;
            case INTEGER, SLOT -> value instanceof Integer n && n >= min && n <= max;
            case DECIMAL -> value instanceof Double n && Double.isFinite(n) && n >= min && n <= max;
            case CHOICE -> value instanceof String option && choices.contains(option);
            case TEXT -> value instanceof String string && string.length() <= maxLength
                    && string.chars().noneMatch(Character::isISOControl);
            case COLOR -> value instanceof Integer;
            case KEY -> value instanceof Key;
            case REGISTRY_ID -> value instanceof String name && (name.isEmpty() || RegistryKind.isId(name));
            case REGISTRY_LIST -> value instanceof List<?> list && RegistryKind.validIds(list);
            case REGISTRY_FILTER -> value instanceof RegistryFilter;
            case RANGE -> value instanceof NumericRange range && range.minimum() >= min && range.maximum() <= max;
        };
        return matches && extraValidation.test((T) value);
    }

    public String id() { return id; }
    public Label label() { return label; }
    public Label group() { return group; }
    public Label help() { return help; }
    public T defaultValue() { return defaultValue; }
    public Type type() { return type; }
    public double min() { return min; }
    public double max() { return max; }
    public int maxLength() { return maxLength; }
    public List<String> choices() { return choices; }
    public RegistryKind registryKind() { return registryKind; }
    public double step() { return step; }
}
