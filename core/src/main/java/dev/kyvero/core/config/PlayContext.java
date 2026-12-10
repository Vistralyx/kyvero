package dev.kyvero.core.config;

import java.util.Locale;
import java.util.Objects;

/** A server address as entered in Minecraft, or an integrated world's save-folder name. */
public record PlayContext(Kind kind, String identity) {
    public enum Kind { SERVER, WORLD }

    public PlayContext {
        Objects.requireNonNull(kind);
        identity = Objects.requireNonNull(identity).strip();
        if (identity.isEmpty() || identity.length() > 255 || identity.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid world or server identifier");
        }
        if (kind == Kind.SERVER) {
            if (identity.codePoints().anyMatch(Character::isWhitespace)
                    || identity.indexOf('/') >= 0 || identity.indexOf('\\') >= 0 || identity.indexOf('@') >= 0) {
                throw new IllegalArgumentException("Enter a Minecraft server address, with port if required");
            }
            identity = identity.toLowerCase(Locale.ROOT);
            int separator = identity.lastIndexOf(':');
            boolean explicitPort = separator == identity.indexOf(':') || identity.indexOf(']') == separator - 1;
            if (separator > 0 && explicitPort && identity.substring(separator).equals(":25565")) {
                identity = identity.substring(0, separator);
            }
        } else if (identity.equals(".") || identity.equals("..") || identity.indexOf('/') >= 0 || identity.indexOf('\\') >= 0) {
            throw new IllegalArgumentException("Enter the world save-folder name");
        }
    }
}
