package dev.kyvero.smoke;

import dev.kyvero.api.Key;
import dev.kyvero.api.ModuleState;
import dev.kyvero.core.KyveroRuntime;
import dev.kyvero.core.hud.HudLayout;
import dev.kyvero.core.config.PlayContext;
import dev.kyvero.core.config.ProfileAssignment;
import dev.kyvero.core.ui.KyveroMenu;
import dev.kyvero.core.ui.UiRect;
import dev.kyvero.core.ui.Viewport;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public final class ClientSmoke implements ClientModInitializer {
    private static final FabricLoader LOADER = FabricLoader.getInstance();
    private static final String VERSION = LOADER.getModContainer("minecraft").orElseThrow().getMetadata()
            .getVersion().getFriendlyString();
    private static final boolean LEGACY = VERSION.equals("1.21.11");
    private static final ClassLoader LOADER_CLASSES = ClientSmoke.class.getClassLoader();
    private static final String PRESET = "kyvero_preset:example";
    private static final String PRESET_HUD = PRESET + "/example_hud";
    private static final boolean EDITABLE_PRESET = LOADER.getModContainer("kyvero_preset")
            .map(mod -> !mod.getMetadata().getVersion().getFriendlyString().equals("0.1.0")).orElse(false);
    private static final String SMOKE_WORLD = "KYVERO smoke";
    private static final String SMOKE_PROFILE = "Automatic smoke";
    private static final boolean STRESS = LOADER.isModLoaded("kyvero_stress");
    private int tick;
    private boolean failed;
    private boolean enteringWorld;
    private boolean startedWorld;
    private int worldTick;
    private int waitingTicks;
    private int waitingForControl;
    private Object themeFrame;
    private Object hudScaleFrame;
    private String baseProfile;

    @Override public void onInitializeClient() {
        try {
            if (STRESS) System.setProperty("kyvero.dev.modules", "true");
            Class<?> events = Class.forName("net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents");
            Class<?> listener = Class.forName(events.getName() + "$EndTick");
            Object dispatcher = events.getField("END_CLIENT_TICK").get(null);
            Object callback = Proxy.newProxyInstance(LOADER_CLASSES, new Class<?>[] {listener}, (object, method, args) -> {
                if (method.getDeclaringClass() == Object.class) {
                    return switch (method.getName()) {
                        case "hashCode" -> System.identityHashCode(object);
                        case "equals" -> object == args[0];
                        default -> "KYVERO smoke callback";
                    };
                }
                checkTick(args[0]);
                return null;
            });
            Class.forName("net.fabricmc.fabric.api.event.Event").getMethod("register", Object.class).invoke(dispatcher, callback);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Smoke registration failed", error);
        }
    }

    private void checkTick(Object client) {
        try {
            if (tick == 0) {
                if (++waitingTicks > 1800) {
                    System.err.println("KYVERO_SMOKE FAIL did not reach a ready title screen");
                    method(client.getClass(), "stop", "method_1592").invoke(client);
                    return;
                }
                Object current = screen(client);
                String title = LEGACY ? "net.minecraft.class_442" : "net.minecraft.client.gui.screens.TitleScreen";
                if (current == null || !current.getClass().getName().equals(title)) return;
                if (overlay(client) != null) return;
            }
            tick++;
            if (enteringWorld && !failed) {
                testWorld(client);
                return;
            }
            if (tick >= 128 && (tick == 128 || failed)) {
                method(client.getClass(), "stop", "method_1592").invoke(client);
                return;
            }
            if (failed || tick < 4) return;
            KyveroRuntime runtime = (KyveroRuntime) field(Class.forName("dev.kyvero.client.KyveroClient"), "runtime").get(null);
            boolean preset = LOADER.isModLoaded("kyvero_preset");
            switch (tick) {
                case 4 -> {
                    Path size = LOADER.getGameDir().resolve("kyvero-smoke-size.txt");
                    if (Files.exists(size)) {
                        String[] desired = Files.readString(size).strip().split("x");
                        Object window = method(client.getClass(), "getWindow", "method_22683").invoke(client);
                        method(window.getClass(), "setWindowed", "method_36813", int.class, int.class).invoke(window,
                                Integer.parseInt(desired[0]), Integer.parseInt(desired[1]));
                    }
                }
                case 16 -> {
                    require(runtime.moduleCount() == (STRESS ? 10_000 : preset ? 1 : 0), "installed module count");
                    require(runtime.state(PRESET) == ModuleState.DISABLED, "preset default disabled");
                    verifyLanguage(client, runtime, preset);
                    tap(client, "KEY_RSHIFT", 344, 0);
                    require(screen(client).getClass().getName().equals("dev.kyvero.client.KyveroScreen"),
                            "right shift opens KYVERO from title");
                    require(pageName(client).equals(runtime.german() ? "Module" : "Modules"), "localized Modules heading");
                    System.out.println("KYVERO_SMOKE TITLE_AND_MODULE_COUNT_PASS " + runtime.moduleCount());
                }
                case 28 -> {
                    if (preset) {
                        click(client, PRESET + "/enable");
                        require(runtime.state(PRESET) == ModuleState.ACTIVE, "module switch activation");
                    }
                    if (STRESS) {
                        KyveroMenu view = menu(client);
                        Viewport viewport = viewport(client);
                        view.scroll(viewport.guiX(viewport.width() * 0.6), viewport.guiY(viewport.height() * 0.75), -12);
                        require((double) field(KyveroMenu.class, "scroll").get(view) > 0, "10,000-entry scrolling");
                        click(client, "category-filter");
                        require(!field(KyveroMenu.class, "category").get(view).equals("all"), "category filtering");
                        require(runtime.catalog().query("needle", "tools", "inactive", false, false, "name").size() == 1000,
                                "10,000-entry search and filter");
                        System.out.println("KYVERO_SMOKE STRESS_CATALOG_PASS");
                    }
                }
                case 34 -> capture(client, STRESS ? "menu-stress.png" : preset ? "menu-preset.png" : "menu-empty.png");
                case 36 -> {
                    if (preset) {
                        String name = runtime.find(PRESET).orElseThrow().descriptor().name().get(runtime.german());
                        click(client, "status-filter");
                        require(activity(client).equals("active") && runtime.catalog().query(name, "hud", "active", false,
                                runtime.german(), "name").size() == 1, "active filter includes the switched-on Preset");
                        click(client, "status-filter");
                        require(activity(client).equals("inactive") && runtime.catalog().query(name, "hud", "inactive", false,
                                runtime.german(), "name").isEmpty(), "inactive filter hides the switched-on Preset");
                        click(client, "status-filter");
                    }
                }
                case 39 -> {
                    if (preset) {
                        click(client, PRESET + "/enable");
                        require(runtime.state(PRESET) == ModuleState.DISABLED, "module switch deactivation");
                    }
                    click(client, "search");
                    String query = runtime.german() ? "Be" : "Ex";
                    type(client, query.charAt(0));
                    type(client, query.charAt(1));
                    require(field(KyveroMenu.class, "search").get(menu(client)).equals(query), "native text field accepts typing");
                    if (preset) {
                        require(runtime.catalog().query(query, "hud", "inactive", false, runtime.german(), "name")
                                .stream().anyMatch(module -> module.descriptor().id().equals(PRESET)), "search matches the localized Preset");
                        require(runtime.catalog().query(query + "zzz", "hud", "inactive", false, runtime.german(), "name")
                                .isEmpty(), "search excludes mismatched text");
                        System.out.println("KYVERO_SMOKE SEARCH_AND_FILTER_PASS");
                    }
                    tap(client, "KEY_ESCAPE", 256, 0);
                    require(screen(client).getClass().getName().equals("dev.kyvero.client.KyveroScreen"), "escape clears editor");
                    tap(client, "KEY_TAB", 258, 0);
                    tap(client, "KEY_TAB", 258, 0);
                    tap(client, "KEY_TAB", 258, 1);
                    tap(client, "KEY_TAB", 258, 0);
                    tap(client, "KEY_RETURN", 257, 0);
                    require(field(KyveroMenu.class, "page").get(menu(client)).toString().equals("APPEARANCE"), "Tab/Shift+Tab/Enter navigate");
                    require(pageName(client).equals(runtime.german() ? "Darstellung" : "Appearance"), "localized Appearance heading");
                    System.out.println("KYVERO_SMOKE TEXT_INPUT_AND_KEYBOARD_NAVIGATION_PASS");
                }
                case 52 -> {
                    capture(client, "menu-appearance.png");
                    click(client, "appearance-theme");
                    require(runtime.config().appearance().theme().equals("midnight"), "live Midnight theme");
                    themeFrame = targets(client).getFirst();
                }
                case 56 -> {
                    if (targets(client).getFirst() == themeFrame) {
                        awaitAnotherTick("repaint the Midnight theme");
                        return;
                    }
                    waitingForControl = 0;
                    click(client, "appearance-theme");
                    require(runtime.config().appearance().theme().equals("light"), "live Light theme");
                    System.out.println("KYVERO_SMOKE THEMES_PASS");
                }
                case 59 -> click(client, "nav-SHORTCUTS");
                case 63 -> {
                    click(client, "menu-key");
                    tap(client, "KEY_F8", 297, 0);
                    require(!runtime.menuKey().equals(Key.RIGHT_SHIFT), "remap from shortcuts");
                    tap(client, "KEY_ESCAPE", 256, 0);
                    require(!screen(client).getClass().getName().equals("dev.kyvero.client.KyveroScreen"), "escape closes menu");
                    tap(client, "KEY_F8", 297, 0);
                    require(screen(client).getClass().getName().equals("dev.kyvero.client.KyveroScreen"), "remapped key opens title menu");
                    System.out.println("KYVERO_SMOKE REBIND_PASS " + runtime.menuKey().id());
                }
                case 65 -> {
                    if (EDITABLE_PRESET) {
                        runtime.config().setAppearance(runtime.config().appearance().with("theme", "graphite"));
                        click(client, "nav-HUD_EDITOR");
                    }
                }
                case 67 -> {
                    if (EDITABLE_PRESET && awaitControl(client, "hud/grid")) {
                        require(runtime.state(PRESET) == ModuleState.DISABLED, "HUD preview makes no activation");
                        require(runtime.hudWidgets().entries().stream().anyMatch(widget -> widget.key().equals(PRESET_HUD)
                                && !widget.widget().preview().isEmpty()), "Preset declares a static preview");
                        click(client, "hud/grid");
                        moveHudFromCanvas(client);
                        require(runtime.config().hudLayout().placements().containsKey(PRESET_HUD), "Dragging stores the HUD placement");
                    }
                }
                case 69 -> {
                    if (EDITABLE_PRESET && awaitControl(client, "hud/larger")) {
                        click(client, "hud/larger");
                        require(runtime.config().hudLayout().placements().get(PRESET_HUD).scale() > 1, "HUD scale control");
                        hudScaleFrame = targets(client).getFirst();
                    }
                }
                case 70 -> {
                    if (EDITABLE_PRESET) {
                        if (targets(client).getFirst() == hudScaleFrame) awaitAnotherTick("repaint the scaled HUD");
                        else {
                            waitingForControl = 0;
                            capture(client, "hud-editor.png");
                        }
                    }
                }
                case 71 -> {
                    if (EDITABLE_PRESET) click(client, "hud/lock");
                }
                case 72 -> {
                    if (EDITABLE_PRESET) {
                        var locked = runtime.config().hudLayout().placements().get(PRESET_HUD);
                        require(locked.locked(), "HUD position is locked");
                        moveHudFromCanvas(client);
                        require(runtime.config().hudLayout().placements().get(PRESET_HUD).equals(locked), "Locked HUD stays in place");
                        click(client, "hud/visibility");
                        require(!runtime.config().hudLayout().placements().get(PRESET_HUD).visible(), "HUD visibility control");
                        Path export = LOADER.getGameDir().resolve("kyvero-smoke-hud-profile.json");
                        runtime.config().exportProfile(export);
                        require(Files.readString(export).contains(PRESET_HUD), "Profile export includes the HUD widget");
                        runtime.config().setHudLayout(HudLayout.defaults());
                        System.out.println("KYVERO_SMOKE HUD_EDITOR_PASS");
                    }
                }
                case 73 -> {
                    if (EDITABLE_PRESET) click(client, "nav-MODULES");
                }
                case 74 -> {
                    if (EDITABLE_PRESET && awaitControl(client, PRESET + "/menu")) click(client, PRESET + "/menu");
                }
                case 76 -> {
                    if (EDITABLE_PRESET && awaitControl(client, PRESET + "/settings")) click(client, PRESET + "/settings");
                }
                case 77 -> {
                    if (EDITABLE_PRESET && awaitControl(client, PRESET + "/setting/example_item")) {
                        click(client, PRESET + "/setting/example_item");
                    }
                }
                case 78 -> {
                    if (EDITABLE_PRESET && awaitControl(client, "selector-search")) {
                        click(client, "selector-search");
                        for (char letter : "minecraft:diamond".toCharArray()) type(client, letter);
                    }
                }
                case 80 -> {
                    if (EDITABLE_PRESET && awaitControl(client, "selector-entry/minecraft:diamond")) {
                        capture(client, "menu-item-picker.png");
                        click(client, "selector-entry/minecraft:diamond");
                        click(client, "dialog-accept");
                        var item = runtime.find(PRESET).orElseThrow().settings().stream()
                                .filter(setting -> setting.id().equals("example_item")).findFirst().orElseThrow();
                        require(runtime.get(PRESET, item).equals("minecraft:diamond"), "Item picker stores the stable registry ID");
                        System.out.println("KYVERO_SMOKE ITEM_PICKER_PASS");
                    }
                }
                case 81 -> {
                    if (EDITABLE_PRESET) tap(client, "KEY_ESCAPE", 256, 0);
                }
                case 84 -> {
                    if (LEGACY && preset) {
                        baseProfile = runtime.config().activeProfile();
                        runtime.createProfile(SMOKE_PROFILE);
                        require(runtime.setEnabled(PRESET, true), "configure the Preset in the assigned profile");
                        runtime.selectProfile(baseProfile);
                        require(runtime.state(PRESET) == ModuleState.DISABLED, "base profile leaves Preset disabled");
                        var target = new PlayContext(PlayContext.Kind.WORLD, SMOKE_WORLD);
                        runtime.saveProfileAssignment(ProfileAssignment.defaults(target, SMOKE_PROFILE)
                                .withPermissions(true, Set.of(PRESET)));
                        tap(client, "KEY_ESCAPE", 256, 0);
                        Class<?> create = Class.forName("net.minecraft.class_525");
                        method(create, "openFresh", "method_31130", client.getClass(), Runnable.class)
                                .invoke(null, client, (Runnable) () -> {});
                        enteringWorld = true;
                        System.out.println("KYVERO_SMOKE CREATING_LOCAL_WORLD");
                    } else {
                        System.out.println("KYVERO_SMOKE PASS " + VERSION);
                    }
                }
            }
        } catch (Throwable error) {
            failed = true;
            System.err.println("KYVERO_SMOKE FAIL tick " + tick + " " + VERSION);
            error.printStackTrace();
        }
    }

    private static void verifyLanguage(Object client, KyveroRuntime runtime, boolean preset) throws Exception {
        Object manager = method(client.getClass(), "getLanguageManager", "method_1526").invoke(client);
        String gameLanguage = (String) method(manager.getClass(), "getSelected", "method_4669").invoke(manager);
        Path expectedGame = LOADER.getGameDir().resolve("kyvero-smoke-game-language.txt");
        if (Files.exists(expectedGame)) {
            require(gameLanguage.equals(Files.readString(expectedGame).strip()), "Minecraft loaded the requested game language");
        }
        Path selection = LOADER.getGameDir().resolve("kyvero-smoke-language.txt");
        String expected = "en";
        if (Files.exists(selection)) {
            expected = Files.readString(selection).strip();
            runtime.config().setAppearance(runtime.config().appearance().with("language", expected));
        }
        boolean german = expected.equals("de") || (expected.equals("game") && gameLanguage.startsWith("de"));
        require(runtime.config().appearance().language().equals(expected), "expected KYVERO language setting");
        require(runtime.german() == german, "KYVERO resolves the expected language");
        if (!german) require(runtime.keyName(Key.RIGHT_SHIFT).equalsIgnoreCase("Right Shift"),
                "KYVERO displays the English Right Shift name despite the game language");
        if (preset) {
            require(runtime.find(PRESET).orElseThrow().descriptor().name().get(runtime.german())
                    .equals(german ? "Beispielmodul" : "Example module"), "Preset name uses the KYVERO language");
        }
        System.out.println("KYVERO_SMOKE LANGUAGE_PASS game=" + gameLanguage + " kyvero=" + expected);
    }

    private void testWorld(Object client) throws Exception {
        require(tick < 3600, "local test world did not finish loading");
        Object current = screen(client);
        Class<?> creator = Class.forName("net.minecraft.class_525");
        if (!startedWorld && creator.isInstance(current)) {
            startedWorld = true;
            Object state = method(creator, "getUiState", "method_48657").invoke(current);
            method(state.getClass(), "setName", "method_48710", String.class).invoke(state, SMOKE_WORLD);
            method(creator, "onCreate", "method_2736").invoke(current);
        }
        if (field(client.getClass(), "field_1687").get(client) == null
                || field(client.getClass(), "field_1724").get(client) == null || current != null) return;
        worldTick++;
        KyveroRuntime runtime = (KyveroRuntime) field(Class.forName("dev.kyvero.client.KyveroClient"), "runtime").get(null);
        Object gui = field(client.getClass(), "field_1705").get(client);
        Field messageTime = field(gui.getClass(), "field_2041");
        switch (worldTick) {
            case 5 -> {
                require(runtime.playContext().equals(new PlayContext(PlayContext.Kind.WORLD, SMOKE_WORLD))
                        && runtime.automaticProfile() != null && runtime.automaticProfile().profile().equals(SMOKE_PROFILE),
                        "the actual save-folder identifier selects the configured profile");
                require(runtime.state(PRESET) == ModuleState.ACTIVE, "assigned profile activates the permitted Preset");
                System.out.println("KYVERO_SMOKE AUTOMATIC_WORLD_PROFILE_PASS");
                tap(client, "KEY_H", 72, 0);
                Object overlay = field(gui.getClass(), "field_2018").get(gui);
                String expected = runtime.german() ? "KYVERO Preset hat das Testkürzel empfangen."
                        : "KYVERO Preset received the test key.";
                require(overlay != null && overlay.toString().contains(expected) && messageTime.getInt(gui) > 0,
                        "Preset hotkey publishes a notification in the KYVERO language");
                System.out.println("KYVERO_SMOKE LOCALIZED_FUNCTION_NOTIFICATION_PASS");
            }
            // A client frame can advance several ticks while initial chunks load.
            case 28 -> capture(client, "preset-hud.png");
            case 45 -> {
                runtime.selectProfile(baseProfile);
                require(runtime.manualProfileOverride() && runtime.automaticProfile() == null
                        && runtime.state(PRESET) == ModuleState.DISABLED, "manual selection overrides automation");
                messageTime.setInt(gui, 0);
                tap(client, "KEY_H", 72, 0);
                require(messageTime.getInt(gui) == 0, "disabled Preset hotkey cannot publish notification");
            }
            case 59 -> capture(client, "preset-hud-disabled.png");
            case 76 -> {
                System.out.println("KYVERO_SMOKE WORLD_HUD_AND_FUNCTION_KEY_PASS");
                System.out.println("KYVERO_SMOKE PASS " + VERSION);
                method(client.getClass(), "stop", "method_1592").invoke(client);
            }
        }
    }

    private static Object screen(Object client) throws Exception {
        if (LEGACY || VERSION.equals("26.1")) {
            return field(client.getClass(), LEGACY ? "field_1755" : "screen").get(client);
        }
        Object gui = field(client.getClass(), "gui").get(client);
        return method(gui.getClass(), "screen", "screen").invoke(gui);
    }

    private static Object overlay(Object client) throws Exception {
        if (LEGACY || VERSION.equals("26.1")) {
            return method(client.getClass(), "getOverlay", "method_18506").invoke(client);
        }
        Object gui = field(client.getClass(), "gui").get(client);
        return method(gui.getClass(), "overlay", "overlay").invoke(gui);
    }

    private static KyveroMenu menu(Object client) throws Exception {
        Object screen = screen(client);
        return (KyveroMenu) field(screen.getClass().getSuperclass(), "menu").get(screen);
    }

    private static String pageName(Object client) throws Exception {
        KyveroMenu current = menu(client);
        Object page = field(KyveroMenu.class, "page").get(current);
        return (String) method(KyveroMenu.class, "pageName", "pageName", page.getClass()).invoke(current, page);
    }

    private static String activity(Object client) throws Exception {
        return (String) field(KyveroMenu.class, "activity").get(menu(client));
    }

    private static void moveHudFromCanvas(Object client) throws Exception {
        KyveroMenu current = menu(client);
        Viewport view = viewport(client);
        Object editor = field(KyveroMenu.class, "hudEditor").get(current);
        Object scene = field(editor.getClass(), "scene").get(editor);
        List<?> elements = (List<?>) field(editor.getClass(), "elements").get(editor);
        for (Object element : elements) {
            if (!method(element.getClass(), "key", "key").invoke(element).equals(PRESET_HUD)) continue;
            UiRect local = (UiRect) method(element.getClass(), "bounds", "bounds").invoke(element);
            UiRect visible = (UiRect) method(scene.getClass(), "toDesign", "toDesign", UiRect.class).invoke(scene, local);
            double x = visible.x() + visible.width() / 2;
            double y = visible.y() + visible.height() / 2;
            current.click(view.guiX(x), view.guiY(y), 0, Key.of("mouse:left"));
            current.drag(view.guiX(x + 36), view.guiY(y + 24));
            current.release();
            return;
        }
        throw new AssertionError("Missing Preset HUD preview bounds");
    }

    private static Viewport viewport(Object client) throws Exception {
        Object screen = screen(client);
        return (Viewport) method(screen.getClass().getSuperclass(), "viewport", "viewport").invoke(screen);
    }

    private static void click(Object client, String target) throws Exception {
        KyveroMenu menu = menu(client);
        Viewport view = viewport(client);
        for (Object candidate : targets(client)) {
            Object id = method(candidate.getClass(), "id", "id").invoke(candidate);
            if (!target.equals(id)) continue;
            UiRect square = (UiRect) method(candidate.getClass(), "box", "box").invoke(candidate);
            require(menu.click(view.guiX(square.x() + square.width() / 2),
                    view.guiY(square.y() + square.height() / 2), 0, Key.of("mouse:left")), "click " + target);
            return;
        }
        throw new AssertionError("Missing hit target " + target);
    }

    private static List<?> targets(Object client) throws Exception {
        return (List<?>) field(KyveroMenu.class, "targets").get(menu(client));
    }

    private boolean awaitControl(Object client, String target) throws Exception {
        for (Object candidate : targets(client)) {
            if (method(candidate.getClass(), "id", "id").invoke(candidate).equals(target)) {
                waitingForControl = 0;
                return true;
            }
        }
        awaitAnotherTick(target);
        return false;
    }

    private void awaitAnotherTick(String target) {
        require(++waitingForControl <= 240, "Timed out waiting for " + target);
        tick--;
    }

    private static void tap(Object client, String constant, int oldCode, int modifiers) throws Exception {
        Object keyboard = field(client.getClass(), LEGACY ? "field_1774" : "keyboardHandler").get(client);
        Class<?> event = type("net.minecraft.client.input.KeyEvent", "net.minecraft.class_11908");
        int code = LEGACY ? oldCode : Class.forName("com.mojang.blaze3d.platform.InputConstants").getField(constant).getInt(null);
        int layout = 0;
        if (VERSION.equals("26.3")) {
            Class<?> sdl = Class.forName("org.lwjgl.sdl.SDLKeyboard");
            layout = (int) sdl.getMethod("SDL_GetKeyFromScancode", int.class, short.class, boolean.class)
                    .invoke(null, code, (short) modifiers, true);
        }
        Object key = event.getConstructor(int.class, int.class, int.class)
                .newInstance(code, LEGACY ? 0 : layout, modifiers);
        Method press = method(keyboard.getClass(), "keyPress", "method_1466", long.class, int.class, event);
        press.invoke(keyboard, windowHandle(client), 1, key);
        press.invoke(keyboard, windowHandle(client), 0, key);
    }

    private static void type(Object client, int codePoint) throws Exception {
        Object keyboard = field(client.getClass(), LEGACY ? "field_1774" : "keyboardHandler").get(client);
        if (VERSION.equals("26.3")) {
            method(keyboard.getClass(), "textInput", "textInput", long.class, String.class)
                    .invoke(keyboard, windowHandle(client), Character.toString(codePoint));
            return;
        }
        Class<?> event = type("net.minecraft.client.input.CharacterEvent", "net.minecraft.class_11905");
        Object character = event.getConstructors()[0].getParameterCount() == 1
                ? event.getConstructor(int.class).newInstance(codePoint)
                : event.getConstructor(int.class, int.class).newInstance(codePoint, 0);
        method(keyboard.getClass(), "charTyped", "method_1457", long.class, event)
                .invoke(keyboard, windowHandle(client), character);
    }

    private static long windowHandle(Object client) throws Exception {
        Object window = method(client.getClass(), "getWindow", "method_22683").invoke(client);
        return (long) method(window.getClass(), "handle", "method_4490").invoke(window);
    }

    private static void capture(Object client, String name) throws Exception {
        Object target;
        if (VERSION.equals("26.2") || VERSION.equals("26.3")) {
            Object renderer = field(client.getClass(), "gameRenderer").get(client);
            target = method(renderer.getClass(), "mainRenderTarget", "mainRenderTarget").invoke(renderer);
        } else {
            target = method(client.getClass(), "getMainRenderTarget", "method_1522").invoke(client);
        }
        Class<?> type = type("net.minecraft.client.Screenshot", "net.minecraft.class_318");
        for (Method method : type.getDeclaredMethods()) {
            Class<?>[] parameters = method.getParameterTypes();
            if (parameters.length != 5 || parameters[0] != File.class || parameters[1] != String.class
                    || !parameters[2].isInstance(target)) continue;
            Consumer<Object> result = text -> System.out.println("KYVERO_SMOKE FRAME " + name + " " + text);
            method.invoke(null, LOADER.getGameDir().toFile(), name, target, 1, result);
            return;
        }
        throw new AssertionError("Minecraft screenshot method not found");
    }

    private static Class<?> type(String named, String intermediary) throws Exception {
        return Class.forName(LEGACY ? intermediary : named);
    }

    private static Method method(Class<?> type, String named, String intermediary, Class<?>... parameters)
            throws ReflectiveOperationException {
        Method method = type.getDeclaredMethod(LEGACY ? intermediary : named, parameters);
        method.setAccessible(true);
        return method;
    }

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}

