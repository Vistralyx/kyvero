package dev.kyvero.api;

import java.util.List;
import java.util.Optional;

public interface ModuleRegistry {
    /** Registration is only open during the provider call. */
    void register(ModuleDescriptor descriptor, List<Setting<?>> settings, FeatureModule feature);

    void addSettingsWidget(String moduleId, SettingsWidget widget);

    /** Declare an editable HUD widget after registering its owning module in this provider call. */
    default void registerHudWidget(String moduleId, HudWidget widget) {
        throw new UnsupportedOperationException("This KYVERO runtime does not support HUD widgets");
    }

    /** Declare a service dependency during registerModules, after registering its consumer. */
    default void addServiceRequirement(String moduleId, ServiceRequirement requirement) {
        throw new UnsupportedOperationException("Service requirements are unavailable");
    }

    Optional<ModuleInfo> find(String id);

    List<ModuleInfo> modules();

    ModuleState state(String id);

    default boolean isActive(String id) {
        return state(id) == ModuleState.ACTIVE;
    }
}
