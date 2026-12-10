package dev.kyvero.api;

import java.util.Objects;
import java.util.regex.Pattern;

/** A stable key identifier. Backends translate it to and from their native codes. */
public record Key(String id) {
    private static final Pattern ID = Pattern.compile("(?:none|(?:keyboard|mouse):[a-z0-9._-]{1,48})");
    public static final Key NONE = new Key("none");
    public static final Key RIGHT_SHIFT = new Key("keyboard:right_shift");

    public Key {
        Objects.requireNonNull(id, "Key identifier");
        if (!ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid key identifier: " + id);
        }
    }

    public static Key of(String id) {
        return new Key(id);
    }
}
