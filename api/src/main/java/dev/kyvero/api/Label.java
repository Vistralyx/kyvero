package dev.kyvero.api;

import java.util.Objects;

/** A label available even when a mod selects a language different from Minecraft's. */
public record Label(String english, String german) {
    public Label {
        Objects.requireNonNull(english, "English label");
        Objects.requireNonNull(german, "German label");
    }

    public static Label of(String english, String german) {
        return new Label(english, german);
    }

    public String get(boolean inGerman) {
        return inGerman ? german : english;
    }
}
