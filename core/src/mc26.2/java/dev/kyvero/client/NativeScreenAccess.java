package dev.kyvero.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.net.URI;

final class NativeScreenAccess {
    private NativeScreenAccess() {}

    static Screen screen(Minecraft client) { return client.gui.screen(); }
    static void screen(Minecraft client, Screen screen) { client.gui.setScreen(screen); }
    static void notify(Minecraft client, Component message) { client.gui.hud.setOverlayMessage(message, false); }
    static void openUri(URI uri) { Util.getPlatform().openUri(uri); }
}
