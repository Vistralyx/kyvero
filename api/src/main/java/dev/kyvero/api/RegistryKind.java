package dev.kyvero.api;

import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

/** Minecraft registries supported by the built-in setting pickers. */
public enum RegistryKind {
    ITEM, BLOCK, ENTITY;

    public static final int MAX_SELECTION = 128;
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    /** Checks syntax independently of which mods or registries are loaded. */
    public static boolean isId(String value) {
        return value != null && value.length() <= 256 && ID.matcher(value).matches();
    }

    static boolean validIds(List<?> values) {
        return values.size() <= MAX_SELECTION && new HashSet<>(values).size() == values.size()
                && values.stream().allMatch(id -> id instanceof String text && isId(text));
    }
}
