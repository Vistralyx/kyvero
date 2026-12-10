package dev.kyvero.api;

import java.util.Objects;

/** The shared identifier and payload type of a client-thread notification. */
public record EventKey<T>(String id, Class<T> payloadType) {
    public EventKey {
        Objects.requireNonNull(payloadType);
        if (!id.matches("[a-z][a-z0-9_-]{1,63}:[a-z][a-z0-9_-]{0,63}")) {
            throw new IllegalArgumentException("Invalid event identifier: " + id);
        }
    }
}
