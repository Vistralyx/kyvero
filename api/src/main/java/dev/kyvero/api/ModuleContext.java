package dev.kyvero.api;

import java.util.Optional;

public interface ModuleContext extends SettingValues {
    String moduleId();

    boolean hasWorld();

    boolean german();

    ThemeTokens theme();

    ModuleRegistry registry();

    void notify(Label message);

    void log(String message);

    <T> void emit(EventKey<T> event, T value);

    <T> Optional<T> service(Class<T> type);

    /** Looks up a currently active service. Resolve it immediately before use on the client thread. */
    default <T> Optional<T> service(ServiceKey<T> key) { return Optional.empty(); }
}
