package dev.kyvero.core.config;

import dev.kyvero.api.ThemeTokens;

import java.util.Map;
import java.util.Set;

public record Appearance(String theme, int accent, int background, int surface, int text, int border,
                         String shape, int radius, double scale, boolean compact, boolean list,
                         boolean animations, boolean reducedMotion, double speed, double dim,
                         double opacity, double shadow, String language) {
    private static final ThemeTokens GRAPHITE = new ThemeTokens(0xFF39C9F5, 0xFF07121D, 0xFF0D2030, 0xFFECF8FF, 0xFF325870);
    private static final ThemeTokens MIDNIGHT = new ThemeTokens(0xFF5BD6FF, 0xFF040A15, 0xFF0B192B, 0xFFE7F5FF, 0xFF2D5276);
    private static final ThemeTokens LIGHT = new ThemeTokens(0xFF006C99, 0xFFDBEDF8, 0xFFF4FAFF, 0xFF132B3A, 0xFF83AAC1);

    public Appearance {
        // Earlier profiles saved "auto" even when no language was chosen.
        if ("auto".equals(language)) {
            language = "en";
        }
        require(Set.of("graphite", "midnight", "light", "custom").contains(theme), "theme");
        require(Set.of("square", "subtle", "soft").contains(shape), "shape");
        require(Set.of("en", "de", "game").contains(language), "language");
        require(radius >= 0 && radius <= 32, "radius");
        require(scale >= 0.75 && scale <= 1.6, "scale");
        require(speed >= 0.5 && speed <= 2.0, "speed");
        require(dim >= 0 && dim <= 0.9, "dim");
        require(opacity >= 0.45 && opacity <= 1, "opacity");
        require(shadow >= 0 && shadow <= 1, "shadow");
    }

    private static void require(boolean valid, String field) {
        if (!valid) {
            throw new IllegalArgumentException("Invalid " + field);
        }
    }

    public static Appearance defaults() {
        return new Appearance("graphite", GRAPHITE.accent(), GRAPHITE.background(), GRAPHITE.surface(),
                GRAPHITE.text(), GRAPHITE.border(), "soft", 22, 1, false, false,
                true, false, 1, 0.60, 1, 0.50, "en");
    }

    public Appearance preset(String next) {
        return palette(next, "custom".equals(next) ? palette() : stockPalette(next));
    }

    Appearance restorePalette(String savedTheme, Map<String, Integer> colors) {
        if (savedTheme == null && colors.isEmpty()) return this;
        if (savedTheme == null || savedTheme.equals("custom")) {
            return palette("custom", overlay(GRAPHITE, colors));
        }
        ThemeTokens stock = stockPalette(savedTheme);
        ThemeTokens legacy = legacyPalette(savedTheme);
        ThemeTokens restored = overlay(stock, colors);
        // Stock palettes were serialized in full. An explicit color that diverges from both
        // generations belongs to the user even if a manually edited file still says "graphite".
        return restored.equals(stock) || overlay(legacy, colors).equals(legacy)
                ? palette(savedTheme, stock) : palette("custom", restored);
    }

    private static ThemeTokens stockPalette(String theme) {
        return switch (theme) {
            case "graphite" -> GRAPHITE;
            case "midnight" -> MIDNIGHT;
            case "light" -> LIGHT;
            default -> throw new IllegalArgumentException("Unknown theme " + theme);
        };
    }

    private static ThemeTokens legacyPalette(String next) {
        return switch (next) {
            case "graphite" -> new ThemeTokens(0xFF8B7CFF, 0xFF0B0D12, 0xFF141821, 0xFFF3F5FA, 0xFF373D4F);
            case "midnight" -> new ThemeTokens(0xFF9D8EFF, 0xFF08091A, 0xFF111327, 0xFFF2F2FF, 0xFF414669);
            case "light" -> new ThemeTokens(0xFF5543C9, 0xFFE7E9F2, 0xFFF5F6FA, 0xFF161A2A, 0xFFACB3C9);
            default -> throw new IllegalArgumentException("Unknown theme " + next);
        };
    }

    private static ThemeTokens overlay(ThemeTokens base, Map<String, Integer> colors) {
        return new ThemeTokens(colors.getOrDefault("accent", base.accent()), colors.getOrDefault("background", base.background()),
                colors.getOrDefault("surface", base.surface()), colors.getOrDefault("text", base.text()),
                colors.getOrDefault("border", base.border()));
    }

    public ThemeTokens palette() {
        return new ThemeTokens(accent, background, surface, text, border);
    }

    private Appearance palette(String theme, ThemeTokens colors) {
        return palette(theme, colors.accent(), colors.background(), colors.surface(), colors.text(), colors.border());
    }

    private Appearance palette(String theme, int accent, int background, int surface, int text, int border) {
        return new Appearance(theme, accent, background, surface, text, border, shape, radius, scale,
                compact, list, animations, reducedMotion, speed, dim, opacity, shadow, language);
    }

    public Appearance with(String field, Object value) {
        return switch (field) {
            case "theme" -> preset((String) value);
            case "accent" -> palette("custom", integer(value), background, surface, text, border);
            case "background" -> palette("custom", accent, integer(value), surface, text, border);
            case "surface" -> palette("custom", accent, background, integer(value), text, border);
            case "text" -> palette("custom", accent, background, surface, integer(value), border);
            case "border" -> palette("custom", accent, background, surface, text, integer(value));
            case "shape", "radius", "scale", "compact", "list", "animations", "reducedMotion",
                 "speed", "dim", "opacity", "shadow", "language" -> new Appearance(theme, accent,
                    background, surface, text, border,
                    field.equals("shape") ? (String) value : shape,
                    field.equals("radius") ? integer(value) : radius,
                    field.equals("scale") ? decimal(value) : scale,
                    field.equals("compact") ? (Boolean) value : compact,
                    field.equals("list") ? (Boolean) value : list,
                    field.equals("animations") ? (Boolean) value : animations,
                    field.equals("reducedMotion") ? (Boolean) value : reducedMotion,
                    field.equals("speed") ? decimal(value) : speed,
                    field.equals("dim") ? decimal(value) : dim,
                    field.equals("opacity") ? decimal(value) : opacity,
                    field.equals("shadow") ? decimal(value) : shadow,
                    field.equals("language") ? (String) value : language);
            default -> throw new IllegalArgumentException("Unknown appearance field: " + field);
        };
    }

    private static double decimal(Object value) {
        return ((Number) value).doubleValue();
    }

    private static int integer(Object value) {
        return ((Number) value).intValue();
    }
}
