package dev.kyvero.api;

import java.util.List;

/** An empty include list allows any ID. An explicit exclusion takes precedence. */
public record RegistryFilter(List<String> include, List<String> exclude) {
    public RegistryFilter {
        if (!RegistryKind.validIds(include) || !RegistryKind.validIds(exclude)) {
            throw new IllegalArgumentException("Invalid registry filter IDs");
        }
        include = List.copyOf(include);
        exclude = List.copyOf(exclude);
    }

    public boolean accepts(String id) {
        return RegistryKind.isId(id) && !exclude.contains(id) && (include.isEmpty() || include.contains(id));
    }
}
