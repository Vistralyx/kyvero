package dev.kyvero.core;

import dev.kyvero.api.Key;
import dev.kyvero.api.ServiceKey;
import dev.kyvero.api.ServiceRequirement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

/** Activation-owned services and cooperative claims. Access is confined to the client thread. */
final class ModuleCollaboration {
    enum Availability { AVAILABLE, MISSING, INCOMPATIBLE }

    record Dependency(ServiceRequirement requirement, ServiceKey<?> offered, String provider, Availability availability) {}
    record Conflict(String resource, String owner) {}
    private record Published(Lease owner, ServiceKey<?> key, Object service) {}

    private static final Pattern ACTION_ID = Pattern.compile("[a-z][a-z0-9_-]{1,63}:[a-z][a-z0-9_-]{0,63}");
    private static final int LIMIT = 64;
    private final Map<String, Published> services = new HashMap<>();
    private final Map<String, Lease> claims = new HashMap<>();
    private boolean changed;

    Lease bind(String module, String namespace, BooleanSupplier active) {
        return new Lease(module, namespace, active);
    }

    boolean takeChanged() {
        boolean result = changed;
        changed = false;
        return result;
    }

    Optional<String> inputOwner(Key key) {
        Lease owner = claims.get("input/" + key.id());
        return owner == null || !owner.active.getAsBoolean() ? Optional.empty() : Optional.of(owner.module);
    }

    <T> Optional<T> service(ServiceKey<T> key) {
        Published published = live(Objects.requireNonNull(key, "Service key").id());
        return published == null || !key.accepts(published.key)
                ? Optional.empty() : Optional.of(key.contract().cast(published.service));
    }

    boolean satisfies(ServiceKey<?> key) {
        Published published = live(key.id());
        return published != null && key.accepts(published.key);
    }

    Dependency dependency(ServiceRequirement requirement) {
        ServiceKey<?> key = requirement.key();
        Published published = live(key.id());
        if (published == null) return new Dependency(requirement, null, null, Availability.MISSING);
        return new Dependency(requirement, published.key, published.owner.module,
                key.accepts(published.key) ? Availability.AVAILABLE : Availability.INCOMPATIBLE);
    }

    private Published live(String id) {
        Published published = services.get(id);
        return published != null && published.owner.active.getAsBoolean() ? published : null;
    }

    final class Lease {
        private final String module;
        private final String namespace;
        private final BooleanSupplier active;
        private final List<ServiceKey<?>> publications = new ArrayList<>();
        private final List<String> ownedClaims = new ArrayList<>();
        private final Set<String> failedClaims = new LinkedHashSet<>();

        private Lease(String module, String namespace, BooleanSupplier active) {
            this.module = module;
            this.namespace = namespace;
            this.active = active;
        }

        <T> void publish(ServiceKey<T> key, T service) {
            Objects.requireNonNull(key, "Service key");
            if (!key.id().startsWith(namespace + ":")) {
                throw new IllegalArgumentException("Service ID must start with " + namespace + ":");
            }
            if (publications.size() >= LIMIT) throw new IllegalArgumentException("Too many services for " + module);
            Published previous = services.putIfAbsent(key.id(), new Published(this, key,
                    key.contract().cast(Objects.requireNonNull(service, "Service implementation"))));
            if (previous != null) {
                throw new IllegalArgumentException("Service " + key.id() + " is already owned by " + previous.owner.module);
            }
            publications.add(key);
            changed = true;
        }

        boolean claimInput(Key key) {
            Objects.requireNonNull(key, "Input key");
            if (Key.NONE.equals(key)) throw new IllegalArgumentException("An unbound input cannot be claimed");
            return claim("input/" + key.id());
        }

        boolean claimAction(String actionId) {
            if (actionId == null || !ACTION_ID.matcher(actionId).matches()) {
                throw new IllegalArgumentException("Expected a namespaced action ID");
            }
            return claim("action/" + actionId);
        }

        private boolean claim(String resource) {
            Lease current = claims.get(resource);
            if (current == this) return true;
            if (current != null) {
                if (failedClaims.size() < LIMIT) failedClaims.add(resource);
                return false;
            }
            if (ownedClaims.size() >= LIMIT) throw new IllegalArgumentException("Too many claims for " + module);
            claims.put(resource, this);
            ownedClaims.add(resource);
            failedClaims.remove(resource);
            return true;
        }

        List<ServiceKey<?>> publications() { return List.copyOf(publications); }

        List<Conflict> conflicts() {
            return failedClaims.stream().filter(claims::containsKey)
                    .map(resource -> new Conflict(resource, claims.get(resource).module)).toList();
        }

        void close() {
            if (!publications.isEmpty()) changed = true;
            publications.forEach(key -> services.remove(key.id()));
            ownedClaims.forEach(key -> claims.remove(key, this));
            publications.clear();
            ownedClaims.clear();
            failedClaims.clear();
        }
    }
}
