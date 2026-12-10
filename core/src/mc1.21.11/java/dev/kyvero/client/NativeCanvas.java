package dev.kyvero.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kyvero.client.mixin.GuiGraphicsAccess;
import dev.kyvero.core.ui.RoundedMesh;
import dev.kyvero.core.ui.UiCanvas;
import dev.kyvero.core.ui.UiRect;
import dev.kyvero.core.ui.Viewport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.ArrayDeque;
import java.util.Deque;

final class NativeCanvas implements UiCanvas, AutoCloseable {
    private final Deque<ScreenRectangle> clips = new ArrayDeque<>();
    private final GuiGraphics graphics;
    private final GuiRenderState state;
    private final Minecraft client;
    private final IconTextures icons;
    private final Viewport view;
    private final NativeTypography typography;

    NativeCanvas(GuiGraphics graphics, Minecraft client, Viewport view, IconTextures icons) {
        this.graphics = graphics;
        this.state = ((GuiGraphicsAccess) graphics).kyvero$state();
        this.client = client;
        this.icons = icons;
        this.view = view;
        this.typography = new NativeTypography(client.font, view);
    }

    @Override public Viewport viewport() { return view; }

    @Override
    public void shade(int color) {
        graphics.fill(0, 0, client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight(), color);
    }

    @Override public void rounded(UiRect rect, double radius, int color) { shape(rect, radius, 0, color); }
    @Override public void stroke(UiRect rect, double radius, double thickness, int color) { shape(rect, radius, thickness, color); }

    private void shape(UiRect rect, double radius, double thickness, int color) {
        if (rect.height() <= 0 || rect.width() <= 0 || color >>> 24 == 0) return;
        UiRect gui = view.gui(rect);
        ScreenRectangle bounds = area(gui.inset(-1));
        ScreenRectangle clip = clips.peek();
        if (clip != null) bounds = bounds.intersection(clip);
        if (bounds != null) state.submitGuiElement(new Shape(gui, radius * view.scale(), thickness * view.scale(),
                1d / view.guiScale(), color, clip, bounds));
    }

    @Override
    public void text(String value, double x, double y, int size, int color) {
        if (value.isEmpty() || color >>> 24 == 0) return;
        NativeTypography.Draw draw = typography.at(value, x, y, size);
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(draw.x(), draw.y()).scale(draw.scale());
            graphics.drawString(client.font, draw.component(), 0, 0, color, false);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    @Override public double textWidth(String value, int size) { return typography.width(value, size); }

    @Override
    public boolean texture(String id, UiRect rect) {
        Identifier resource = icons.resolve(client, id);
        if (resource == null) return false;
        UiRect gui = view.gui(rect);
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate((float) gui.x(), (float) gui.y()).scale((float) (gui.width() / 64), (float) (gui.height() / 64));
            graphics.blit(RenderPipelines.GUI_TEXTURED, resource, 0, 0, 0, 0, 64, 64, 64, 64);
        } finally {
            graphics.pose().popMatrix();
        }
        return true;
    }

    @Override
    public boolean registryItem(String itemId, UiRect rect) {
        if (itemId.isEmpty()) return false;
        var stack = icons.item(itemId);
        if (!stack.isEmpty()) {
            UiRect gui = view.gui(rect);
            graphics.pose().pushMatrix();
            try {
                graphics.pose().translate((float) gui.x(), (float) gui.y())
                        .scale((float) (gui.width() / 16), (float) (gui.height() / 16));
                graphics.renderFakeItem(stack, 0, 0);
                return true;
            } catch (RuntimeException unavailable) {
                icons.rememberUnavailable(itemId);
            } finally {
                graphics.pose().popMatrix();
            }
        }
        Identifier resource = Identifier.tryParse(itemId);
        return resource != null && (texture(resource.getNamespace() + ":textures/item/" + resource.getPath() + ".png", rect)
                || texture(resource.getNamespace() + ":textures/block/" + resource.getPath() + ".png", rect));
    }

    @Override
    public void pushClip(UiRect rect) {
        ScreenRectangle next = area(view.gui(rect));
        if (!clips.isEmpty()) next = clips.peek().intersection(next);
        if (next == null) next = ScreenRectangle.empty();
        clips.push(next);
        graphics.enableScissor(next.left(), next.top(), next.right(), next.bottom());
    }

    @Override
    public void popClip() {
        if (!clips.isEmpty()) {
            clips.pop();
            graphics.disableScissor();
        }
    }

    @Override public void close() { while (!clips.isEmpty()) popClip(); }

    private static ScreenRectangle area(UiRect rect) {
        int left = (int) Math.floor(rect.x());
        int top = (int) Math.floor(rect.y());
        return new ScreenRectangle(left, top, (int) Math.ceil(rect.right()) - left, (int) Math.ceil(rect.bottom()) - top);
    }

    private record Shape(UiRect rect, double radius, double thickness, double pixel, int color,
                         ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
        @Override public RenderPipeline pipeline() { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }

        @Override
        public void buildVertices(VertexConsumer out) {
            RoundedMesh.emit(rect, radius, thickness, pixel, color, (x, y, rgba) -> out.addVertex(x, y, 0).setColor(rgba));
        }
    }
}
