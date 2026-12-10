package dev.kyvero.core.ui;

public interface UiCanvas {
    Viewport viewport();
    void shade(int color);
    void rounded(UiRect rect, double radius, int color);
    void stroke(UiRect rect, double radius, double thickness, int color);
    void text(String value, double x, double y, int size, int color);
    double textWidth(String value, int size);
    void pushClip(UiRect rect);
    void popClip();

    /** Returns false for an absent resource or an icon outside the bounded cache. */
    boolean texture(String id, UiRect rect);

    /** Draws a game item icon when a live native canvas can resolve it. */
    default boolean registryItem(String itemId, UiRect rect) { return false; }
}
