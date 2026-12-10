package dev.kyvero.core.hud;

import dev.kyvero.api.Hud;

/** Native HUD facade with scoped clipping and text scaling inside the game pipeline. */
public interface HudSurface extends Hud {
    void scaledText(double x, double y, String text, int argb, double scale);

    void clip(int left, int top, int right, int bottom, Runnable draw);
}
