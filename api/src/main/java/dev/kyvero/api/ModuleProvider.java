package dev.kyvero.api;

/** Declare one or more modules at the kyvero:module_provider Fabric entrypoint. */
public interface ModuleProvider {
    String API_VERSION = "0.1.1";

    default String apiVersion() {
        return API_VERSION;
    }

    void registerModules(ModuleRegistry registry);
}
