package dev.kyvero.api;

import java.util.Objects;
import java.util.regex.Pattern;

/** A namespaced service contract with a compatible major line and minimum minor version. */
public record ServiceKey<T>(String id, int major, int minor, Class<T> contract) {
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_-]{1,63}:[a-z][a-z0-9_-]{0,63}");

    public ServiceKey {
        requireId(id);
        if (major < 0 || minor < 0) throw new IllegalArgumentException("Negative service version");
        Objects.requireNonNull(contract, "Service contract");
    }

    /** Checks whether a published key implements this requested contract and version. */
    public boolean accepts(ServiceKey<?> published) {
        return id.equals(published.id()) && contract.equals(published.contract())
                && major == published.major() && minor <= published.minor();
    }

    static void requireId(String id) {
        if (id == null || !ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Expected a namespaced service or action ID");
        }
    }
}
