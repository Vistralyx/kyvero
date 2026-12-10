package dev.kyvero.client;

import dev.kyvero.core.KyveroRuntime;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

final class KyveroScreen extends KyveroScreenBase {
    private GuiGraphics graphics;
    private float partialTick;
    private int mouseX;
    private int mouseY;

    KyveroScreen(KyveroRuntime runtime, Screen previous) { super(runtime, previous); }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (minecraft.level == null) renderPanorama(graphics, delta);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        this.graphics = graphics;
        this.partialTick = delta;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        try (NativeCanvas canvas = new NativeCanvas(graphics, minecraft, viewport(), icons)) {
            drawMenu(canvas);
        } finally {
            this.graphics = null;
        }
    }

    @Override
    public void drawEditor() {
        if (editor == null) return;
        graphics.enableScissor(editorClip.left(), editorClip.top(), editorClip.right(), editorClip.bottom());
        try {
            editor.render(graphics, mouseX, mouseY, partialTick);
        } finally {
            graphics.disableScissor();
        }
    }
}
