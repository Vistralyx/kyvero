package dev.kyvero.client;

import dev.kyvero.core.KyveroRuntime;
import dev.kyvero.core.hud.HudSurface;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.net.URI;

final class NativeClient {
    private NativeClient() {}

    static KeyMapping registerMenu(KeyMapping mapping) { return KeyMappingHelper.registerKeyMapping(mapping); }
    static Screen screen(Minecraft client) { return NativeScreenAccess.screen(client); }
    static void screen(Minecraft client, Screen screen) { NativeScreenAccess.screen(client, screen); }
    static void notify(Minecraft client, Component message) { NativeScreenAccess.notify(client, message); }
    static void addButton(Screen screen, Button button) { Screens.getWidgets(screen).add(button); }
    static void openUri(URI uri) { NativeScreenAccess.openUri(uri); }

    static void registerHud(KyveroRuntime runtime) {
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath("kyvero", "modules"), (graphics, delta) -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player == null) return;
                    runtime.renderHud(new HudSurface() {
                        @Override public int width() { return client.getWindow().getGuiScaledWidth(); }
                        @Override public int height() { return client.getWindow().getGuiScaledHeight(); }

                        @Override
                        public void text(int x, int y, String message, int color) {
                            graphics.text(client.font, message, x, y, color, true);
                        }

                        @Override
                        public void scaledText(double x, double y, String message, int color, double scale) {
                            graphics.pose().pushMatrix();
                            try {
                                graphics.pose().translate((float) x, (float) y).scale((float) scale);
                                graphics.text(client.font, message, 0, 0, color, true);
                            } finally {
                                graphics.pose().popMatrix();
                            }
                        }

                        @Override
                        public void clip(int left, int top, int right, int bottom, Runnable draw) {
                            graphics.enableScissor(left, top, right, bottom);
                            try { draw.run(); }
                            finally { graphics.disableScissor(); }
                        }
                    });
                });
    }
}
