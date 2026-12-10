package dev.kyvero.core.ui;

/** One path from menu design units through vanilla GUI coordinates to the framebuffer. */
public record Viewport(double x, double y, double scale, int width, int height, int guiScale) {
    public static Viewport fit(int framebufferWidth, int framebufferHeight, int guiScale, double preference) {
        int gui = Math.max(1, guiScale);
        double nominal = Math.min(framebufferWidth / 1920.0, framebufferHeight / 1080.0) * preference;
        double availableWidth = Math.max(1, framebufferWidth * .90);
        double availableHeight = Math.max(1, framebufferHeight * .90);
        double physicalScale = Math.min(Math.max(.78, nominal), Math.min(availableWidth / 355, availableHeight / 250));
        int width = (int) Math.min(1040, availableWidth / physicalScale);
        int height = (int) Math.min(720, availableHeight / physicalScale);
        double scale = physicalScale / gui;
        return new Viewport((framebufferWidth / (double) gui - width * scale) / 2,
                (framebufferHeight / (double) gui - height * scale) / 2, scale, width, height, gui);
    }

    public double guiX(double designX) { return x + designX * scale; }
    public double guiY(double designY) { return y + designY * scale; }
    public double designX(double guiX) { return (guiX - x) / scale; }
    public double designY(double guiY) { return (guiY - y) / scale; }

    public double readableTextSize(int designSize) { return Math.max(designSize, 12 / (scale * guiScale)); }

    public UiRect gui(UiRect rect) {
        return new UiRect(guiX(rect.x()), guiY(rect.y()), rect.width() * scale, rect.height() * scale);
    }
}
