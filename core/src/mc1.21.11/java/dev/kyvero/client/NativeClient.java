package dev.kyvero.client;

import dev.kyvero.core.KyveroRuntime;
import dev.kyvero.core.hud.HudSurface;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.net.URI;

final class NativeClient {
    private NativeClient() {}

    static KeyMapping registerMenu(KeyMapping mapping) { return KeyBindingHelper.registerKeyBinding(mapping); }
    static Screen screen(Minecraft client) { return client.screen; }
    static void screen(Minecraft client, Screen screen) { client.setScreen(screen); }
    static void notify(Minecraft client, Component message) { client.gui.setOverlayMessage(message, false); }
    static void addButton(Screen screen, Button button) { Screens.getButtons(screen).add(button); }
    static void openUri(URI uri) { Util.getPlatform().openUri(uri); }

    static void registerHud(KyveroRuntime runtime) {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("kyvero", "modules"), (graphics, delta) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || client.options.hideGui) return;
            runtime.renderHud(new HudSurface() {
                @Override public int width() { return client.getWindow().getGuiScaledWidth(); }
                @Override public int height() { return client.getWindow().getGuiScaledHeight(); }

                @Override
                public void text(int x, int y, String message, int color) {
                    graphics.drawString(client.font, message, x, y, color, true);
                }

                @Override
                public void scaledText(double x, double y, String message, int color, double scale) {
                    graphics.pose().pushMatrix();
                    try {
                        graphics.pose().translate((float) x, (float) y).scale((float) scale);
                        graphics.drawString(client.font, message, 0, 0, color, true);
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
