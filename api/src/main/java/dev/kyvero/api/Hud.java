package dev.kyvero.api;

/** The visible HUD in Minecraft GUI units. Only use this object during a HUD callback. */
public interface Hud {
    int width();

    int height();

    void text(int x, int y, String text, int argb);
}
