package dev.kyvero.api;

import java.util.Objects;

/** A service dependency declared with the provider's registration. */
public record ServiceRequirement(ServiceKey<?> key, boolean required) {
    public ServiceRequirement {
        Objects.requireNonNull(key, "Service key");
    }

    public static ServiceRequirement required(ServiceKey<?> key) { return new ServiceRequirement(key, true); }

    public static ServiceRequirement optional(ServiceKey<?> key) { return new ServiceRequirement(key, false); }
}
