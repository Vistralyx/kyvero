package dev.kyvero.fixture;

import dev.kyvero.api.Label;
import dev.kyvero.api.ModuleDescriptor;
import dev.kyvero.api.ModuleProvider;
import dev.kyvero.api.ModuleRegistry;

import java.util.List;

/** Packaged separately by build_stress_fixture.py. */
public final class StressProvider implements ModuleProvider {
    @Override
    public void registerModules(ModuleRegistry registry) {
        if (!Boolean.getBoolean("kyvero.dev.modules")) return;
        for (int i = 0; i < 10_000; i++) {
            Label name = Label.of("Diagnostic module " + i, "Diagnosemodul " + i);
            var description = Label.of("Synthetic module for UI testing.", "Synthetisches Modul für Oberflächentests.");
            var descriptor = new ModuleDescriptor("kyvero_stress:module_" + i, name, description,
                    "KYVERO contributors", "0.1.0", "", i % 2 == 0 ? "tools" : "hud",
                    List.of(i % 10 == 0 ? "needle" : "sample"));
            registry.register(descriptor, List.of(), (context, scope) -> {});
        }
    }
}
