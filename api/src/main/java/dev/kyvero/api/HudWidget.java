package dev.kyvero.api;

import java.util.List;
import java.util.Objects;

/** Stable editor metadata declared once, independently of the live module callback. */
public record HudWidget(String id, Label name, int width, int height, HudPlacement defaultPlacement,
                        List<PreviewText> preview) {
    public HudWidget {
        if (!Objects.requireNonNull(id).matches("[a-z][a-z0-9_-]{0,47}")) {
            throw new IllegalArgumentException("Invalid HUD widget ID: " + id);
        }
        validateLabel(name, 100);
        if (width < 8 || width > 1024 || height < 8 || height > 512) {
            throw new IllegalArgumentException("HUD widget outside supported dimensions");
        }
        Objects.requireNonNull(defaultPlacement, "defaultPlacement");
        preview = List.copyOf(preview);
        if (preview.size() > 16 || preview.stream().anyMatch(line -> line.x >= width || line.y >= height)) {
            throw new IllegalArgumentException("HUD preview exceeds widget bounds");
        }
    }

    /** One inert sample line in local widget GUI units. Preview metadata never invokes add-on code. */
    public record PreviewText(int x, int y, Label text, int argb) {
        public PreviewText {
            validateLabel(text, 240);
            if (x < 0 || y < 0) throw new IllegalArgumentException("Invalid HUD preview position");
        }
    }

    private static void validateLabel(Label label, int limit) {
        Objects.requireNonNull(label, "label");
        if (!valid(label.english(), limit) || !valid(label.german(), limit)) {
            throw new IllegalArgumentException("Invalid HUD label");
        }
    }

    private static boolean valid(String text, int limit) {
        return !text.isBlank() && text.length() <= limit && text.codePoints().noneMatch(Character::isISOControl);
    }
}
