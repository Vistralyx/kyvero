package dev.kyvero.core.ui;

/** Snapshot of one selectable game registry entry. The icon ID belongs to the item registry. */
public record RegistryEntry(String id, String name, String iconItemId, boolean missing) {
    public RegistryEntry(String id, String name, String iconItemId) {
        this(id, name, iconItemId, false);
    }

    static RegistryEntry missing(String id) {
        return new RegistryEntry(id, "", "", true);
    }
}
