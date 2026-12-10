package dev.kyvero.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import dev.kyvero.api.RegistryKind;
import dev.kyvero.core.KyveroRuntime;
import dev.kyvero.core.ui.KyveroMenu;
import dev.kyvero.core.ui.RegistryEntry;
import dev.kyvero.core.ui.UiCanvas;
import dev.kyvero.core.ui.UiRect;
import dev.kyvero.core.ui.Viewport;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

abstract class KyveroScreenBase extends Screen implements KyveroMenu.Host {
    final IconTextures icons = new IconTextures();
    final KyveroRuntime runtime;
    final KyveroMenu menu;
    final Screen previous;
    EditBox editor;
    ScreenRectangle editorClip = ScreenRectangle.empty();

    KyveroScreenBase(KyveroRuntime runtime, Screen previous) {
        super(Component.literal("KYVERO"));
        this.runtime = runtime;
        this.previous = previous;
        this.menu = new KyveroMenu(runtime, this);
    }

    final Viewport viewport() {
        Window window = minecraft.getWindow();
        return Viewport.fit(window.getWidth(), window.getHeight(), window.getGuiScale(), runtime.config().appearance().scale());
    }

    final void drawMenu(UiCanvas canvas) {
        Window window = minecraft.getWindow();
        menu.draw(canvas, minecraft.mouseHandler.getScaledXPos(window), minecraft.mouseHandler.getScaledYPos(window));
    }

    final boolean consumeRawKeys() { return menu.editorFocused() || menu.capturingKey(); }

    @Override public String keyName(dev.kyvero.api.Key key) { return runtime.keyName(key); }
    @Override public List<RegistryEntry> registryEntries(RegistryKind kind, boolean german) {
        return RegistryCatalog.entries(minecraft, kind, german);
    }
    @Override public String inventoryItem(int index) { return RegistryCatalog.inventoryItem(minecraft, index); }

    @Override
    public void focusEditor(UiRect bounds, String initial, int limit, Consumer<String> changed) {
        editor = new EditBox(font, 0, 0, 8, 8, Component.literal("KYVERO"));
        editor.setMaxLength(limit);
        editor.setBordered(false);
        editor.setCanLoseFocus(true);
        editor.setValue(initial);
        editor.moveCursorToEnd(false);
        editor.setResponder(changed);
        repositionEditor(bounds);
        setFocused(editor);
    }

    @Override
    public void repositionEditor(UiRect bounds) {
        if (editor == null) return;
        Viewport view = viewport();
        UiRect gui = view.gui(bounds);
        int left = (int) Math.ceil(gui.x());
        int top = (int) Math.ceil(gui.y());
        int right = (int) Math.floor(gui.right());
        int bottom = (int) Math.floor(gui.bottom());
        editorClip = new ScreenRectangle(left, top, Math.max(0, right - left), Math.max(0, bottom - top));
        double padding = 8 * view.scale();
        int x = (int) Math.round(gui.x() + padding);
        int y = (int) Math.round(gui.y() + (gui.height() - 9) / 2);
        editor.setX(x);
        editor.setY(y);
        editor.setWidth(Math.max(8, (int) (gui.right() - padding - x)));
        editor.setHeight(Math.max(9, (int) Math.ceil(gui.bottom() - y)));
        editor.setTextColor(runtime.config().appearance().text() | 0xff000000);
    }

    @Override
    public void clearEditor() {
        setFocused(null);
        editor = null;
        editorClip = ScreenRectangle.empty();
    }

    @Override public void openLink(String url) { NativeClient.openUri(URI.create(url)); }

    @Override
    public void openFolder(Path path) {
        try {
            Files.createDirectories(path);
            NativeClient.openUri(path.toUri());
        } catch (java.io.IOException error) {
            throw new IllegalStateException(error.getMessage(), error);
        }
    }

    @Override
    public String versions() {
        FabricLoader loader = FabricLoader.getInstance();
        return "Minecraft " + version(loader, "minecraft") + " · Fabric Loader " + version(loader, "fabricloader")
                + " · Fabric API " + version(loader, "fabric-api");
    }

    @Override
    public void copyText(String value) {
        minecraft.keyboardHandler.setClipboard(value);
    }

    private static String version(FabricLoader loader, String id) {
        return loader.getModContainer(id).map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("—");
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        boolean used = menu.key(KyveroClient.canonical(InputConstants.getKey(event).getName()), event.isEscape(),
                key == InputConstants.KEY_TAB, event.hasShiftDown(), event.isConfirmation(), KyveroClient.repeating());
        if (!used && editor != null) editor.keyPressed(event);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (editor != null) editor.charTyped(event);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int button = event.button();
        EditBox initial = editor;
        menu.click(event.x(), event.y(), button == InputConstants.MOUSE_BUTTON_LEFT ? 0 : 1,
                KyveroClient.canonical(KyveroClient.nativeMouse(button).getName()));
        if (editor != null && editor == initial) editor.mouseClicked(event, doubleClick);
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (editor != null && editor.isMouseOver(event.x(), event.y())) editor.mouseDragged(event, deltaX, deltaY);
        return menu.drag(event.x(), event.y());
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (editor != null) editor.mouseReleased(event);
        return menu.release();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return menu.scroll(x, y, vertical);
    }

    @Override public void onClose() { close(); }
    @Override public void close() { NativeClient.screen(minecraft, previous); }

    @Override
    public void removed() {
        menu.removed();
        icons.close(minecraft);
        super.removed();
    }
}
