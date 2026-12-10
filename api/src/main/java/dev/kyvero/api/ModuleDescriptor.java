package dev.kyvero.api;

import java.util.List;

/** Stable module identity. Icon is a namespaced texture identifier, or an empty string. */
public record ModuleDescriptor(String id, Label name, Label description, String author,
                               String version, String icon, String category, List<String> tags) {
    public ModuleDescriptor {
        tags = List.copyOf(tags);
    }
}
