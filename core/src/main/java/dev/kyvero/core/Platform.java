package dev.kyvero.core;

import dev.kyvero.api.Key;
import dev.kyvero.api.Label;

import java.util.Map;

/** Client integration implemented by each Minecraft target. */
public interface Platform {
    boolean german();

    boolean hasWorld();

    boolean onClientThread();

    void execute(Runnable task);

    void notify(Label message);

    String keyName(Key key);

    default Map<String, Key> externalBindings() {
        return Map.of();
    }

    default void setMenuKey(Key key) {
    }
}
