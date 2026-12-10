package dev.kyvero.api;

import java.util.Objects;
import java.util.function.Consumer;

/** An optional application-specific settings action laid out by the Core. */
public record SettingsWidget(String id, Label label, Label description, Label action,
                             Consumer<ModuleContext> onAction) {
    public SettingsWidget {
        if (!id.matches("[a-z][a-z0-9_-]{0,47}")) {
            throw new IllegalArgumentException("Invalid widget identifier: " + id);
        }
        Objects.requireNonNull(label);
        Objects.requireNonNull(description);
        Objects.requireNonNull(action);
        Objects.requireNonNull(onAction);
    }
}
