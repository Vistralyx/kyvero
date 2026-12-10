package dev.kyvero.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.kyvero.core.ui.RoundedMesh;
import dev.kyvero.core.ui.UiRect;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

record NativeShape(UiRect rect, double radius, double thickness, double pixel, int color,
                   ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
    @Override public RenderPipeline pipeline() { return RenderPipelines.GUI; }
    @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }

    @Override
    public void buildVertices(VertexConsumer out) {
        RoundedMesh.emit(rect, radius, thickness, pixel, color, (x, y, rgba) -> out.addVertex(x, y, 0).setColor(rgba));
    }
}
