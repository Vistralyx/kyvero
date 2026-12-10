package dev.kyvero.api;

import java.time.Duration;
import java.util.function.Consumer;

/** All callbacks run on the client thread. Submissions via execute may come from any thread. */
public interface ModuleScope {
    void onTick(Runnable callback);

    void onHud(Consumer<Hud> callback);

    /** Draw a declared widget in local units while this activation is open and the widget is visible. */
    default void onHudWidget(String widgetId, Consumer<Hud> callback) {
        throw new UnsupportedOperationException("This KYVERO runtime does not support HUD widgets");
    }

    void onWorldChange(Consumer<Boolean> callback);

    void onFunctionKey(Setting<Key> binding, Runnable callback);

    <T> void onEvent(EventKey<T> event, Consumer<T> callback);

    /** A service remains discoverable while this activation is open. */
    <T> void publishService(Class<T> type, T service);

    /** Publishes one contract per service ID while this activation is open. */
    default <T> void publishService(ServiceKey<T> key, T service) {
        throw new UnsupportedOperationException("Versioned services are unavailable");
    }

    /** Attempts to claim a cooperative input. The first active claimant keeps ownership until close. */
    default boolean claimInput(Key key) { return false; }

    /** Attempts to claim a shared, namespaced action while this activation is open. */
    default boolean claimAction(String actionId) { return false; }

    /** Cleanup runs in reverse order after callbacks have been detached. */
    void onClose(Runnable cleanup);

    /** Run after the delay during a client tick. Closing the scope cancels it. */
    Subscription schedule(Duration delay, Runnable task);

    /** Post a result from background work, conditional on this activation still being current. */
    void execute(Runnable task);

    boolean active();
}
