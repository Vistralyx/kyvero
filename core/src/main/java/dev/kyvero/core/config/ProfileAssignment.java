package dev.kyvero.core.config;

import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** Settings to take from one profile while connected to the specified target. */
public record ProfileAssignment(PlayContext target, String profile, boolean appearance, boolean settings, boolean hud,
                                Set<String> enable, Set<String> disable) {
    private static final Pattern MODULE_ID = Pattern.compile("[a-z][a-z0-9_-]{1,63}:[a-z][a-z0-9_-]{0,63}");

    public ProfileAssignment {
        Objects.requireNonNull(target);
        Objects.requireNonNull(profile);
        enable = checkedIds(enable);
        disable = checkedIds(disable);
    }

    private static Set<String> checkedIds(Set<String> ids) {
        if (ids.size() > 10_000 || ids.stream().anyMatch(id -> !id.equals("*") && !MODULE_ID.matcher(id).matches())) {
            throw new IllegalArgumentException("Invalid module ID in automatic profile permissions");
        }
        return Set.copyOf(ids);
    }

    public static ProfileAssignment defaults(PlayContext target, String profile) {
        return new ProfileAssignment(target, profile, true, true, true, Set.of(), Set.of());
    }

    public ProfileAssignment withProfile(String name) {
        return new ProfileAssignment(target, name, appearance, settings, hud, enable, disable);
    }

    public ProfileAssignment withSections(boolean appearance, boolean settings, boolean hud) {
        return new ProfileAssignment(target, profile, appearance, settings, hud, enable, disable);
    }

    public ProfileAssignment withPermissions(boolean enabling, Set<String> ids) {
        return enabling ? new ProfileAssignment(target, profile, appearance, settings, hud, ids, disable)
                : new ProfileAssignment(target, profile, appearance, settings, hud, enable, ids);
    }

    public boolean permits(String id, boolean enabled) {
        Set<String> allowed = enabled ? enable : disable;
        return allowed.contains("*") || allowed.contains(id);
    }
}
