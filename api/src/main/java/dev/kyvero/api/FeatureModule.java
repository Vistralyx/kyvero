package dev.kyvero.api;

/** A loaded feature with a new scope for each activation. */
@FunctionalInterface
public interface FeatureModule {
    void activate(ModuleContext context, ModuleScope scope) throws Exception;

    default void deactivate(ModuleContext context) throws Exception {
    }
}
