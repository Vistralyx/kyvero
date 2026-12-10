package dev.kyvero.client;

import dev.kyvero.core.ui.Viewport;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.Arrays;

/** Minecraft's glyph atlas samples the baked bitmap at one texel per framebuffer pixel. */
final class NativeTypography {
    private static final int[] SIZES = {12, 14, 16, 18, 20, 22, 24, 26, 28, 30, 32, 36, 40, 44, 48, 56, 64};
    private static final Style[] STYLES = Arrays.stream(SIZES).mapToObj(pixels -> Style.EMPTY.withFont(
            new FontDescription.Resource(Identifier.fromNamespaceAndPath("kyvero", "raster_" + pixels))))
            .toArray(Style[]::new);
    // Minecraft's baked glyph painter places the baseline seven units below its text origin.
    private static final int VANILLA_BASELINE = 7;

    private final Font font;
    private final Viewport view;
    private final double pixelsPerDesignUnit;

    NativeTypography(Font font, Viewport view) {
        this.font = font;
        this.view = view;
        this.pixelsPerDesignUnit = view.scale() * view.guiScale();
    }

    record Draw(Component component, float x, float y, float scale) {}

    Draw at(String value, double x, double y, int size) {
        int index = raster(size);
        int pixels = SIZES[index];
        float guiPerPixel = 1f / view.guiScale();
        long left = Math.round(view.guiX(x) * view.guiScale());
        double center = view.guiY(y + size / 2d) * view.guiScale();
        long top = Math.round(center - pixels / 2d);
        long baseline = top + Math.round(pixels * .875);
        return new Draw(styled(value, index), left * guiPerPixel, (baseline - VANILLA_BASELINE) * guiPerPixel, guiPerPixel);
    }

    double width(String value, int size) {
        return font.width(styled(value, raster(size))) / pixelsPerDesignUnit;
    }

    private int raster(int designSize) {
        double desired = Math.min(view.readableTextSize(designSize) * pixelsPerDesignUnit, SIZES[SIZES.length - 1]);
        for (int i = 1; i < SIZES.length; i++) {
            if (desired < (SIZES[i - 1] + SIZES[i]) / 2d) return i - 1;
        }
        return SIZES.length - 1;
    }

    private static Component styled(String value, int index) { return Component.literal(value).setStyle(STYLES[index]); }
}
