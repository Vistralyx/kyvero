package dev.kyvero.api;

import java.util.List;

/** Metadata associated with a Fabric provider. */
public record ModuleInfo(ModuleDescriptor descriptor, List<Setting<?>> settings, String sourceMod) {
    public ModuleInfo {
        settings = List.copyOf(settings);
    }
}
