package dev.kyvero.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.kyvero.api.Key;
import dev.kyvero.api.Label;
import dev.kyvero.core.KyveroRuntime;
import dev.kyvero.core.Platform;
import dev.kyvero.core.config.PlayContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class KyveroClient implements ClientModInitializer {
    private static KyveroRuntime runtime;
    private static KeyMapping menu;
    private static Key observedMenuKey;
    private static Object world;
    private static Object playConnection;
    private static boolean started;
    private static boolean repeating;

    @Override
    public void onInitializeClient() {
        menu = NativeClient.registerMenu(new KeyMapping("key.kyvero.menu", InputConstants.KEY_RSHIFT,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("kyvero", "core"))));
        runtime = new KyveroRuntime(FabricLoader.getInstance().getConfigDir().resolve("kyvero"), new ClientPlatform());
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            runtime.discover();
            runtime.start();
            started = true;
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            started = false;
            runtime.stop();
        });
        ClientTickEvents.END_CLIENT_TICK.register(KyveroClient::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (canOpenFrom(screen)) {
                NativeClient.addButton(screen, Button.builder(Component.literal("KYVERO"), button -> open(client, screen))
                        .bounds(7, 7, 77, 20).build());
            }
        });
        NativeClient.registerHud(runtime);
    }

    private static boolean canOpenFrom(Screen screen) {
        return screen instanceof TitleScreen || screen instanceof PauseScreen;
    }

    private static void open(Minecraft client, Screen from) {
        if (started) NativeClient.screen(client, new KyveroScreen(runtime, from));
    }

    private static void tick(Minecraft client) {
        if (!started) return;
        Key actual = canonical(menu.saveString());
        if (!actual.equals(observedMenuKey)) {
            observedMenuKey = actual;
            runtime.menuKeyChanged(actual);
        }
        Object currentWorld = client.player == null ? null : client.level;
        boolean changedWorld = world != currentWorld;
        if (changedWorld && world != null) runtime.worldChanged(false);
        Object connection = currentWorld == null ? null : client.player.connection;
        if (playConnection != connection) {
            playConnection = connection;
            runtime.setPlayContext(connection == null ? null : playContext(client));
        }
        world = currentWorld;
        if (changedWorld && world != null) runtime.worldChanged(true);
        runtime.tick();
    }

    private static PlayContext playContext(Minecraft client) {
        try {
            var integrated = client.getSingleplayerServer();
            if (integrated != null) {
                var name = integrated.getWorldPath(LevelResource.ROOT).normalize().getFileName();
                return name == null ? null : new PlayContext(PlayContext.Kind.WORLD, name.toString());
            }
            var server = client.getCurrentServer();
            return server == null ? null : new PlayContext(PlayContext.Kind.SERVER, server.ip);
        } catch (IllegalArgumentException error) {
            System.getLogger("KYVERO").log(System.Logger.Level.WARNING, "Could not identify the automatic profile target");
            return null;
        }
    }

    public static boolean key(long window, int action, KeyEvent event) {
        repeating = action == InputConstants.REPEAT;
        if (!started) return false;
        if (action == InputConstants.PRESS || repeating) {
            Minecraft client = Minecraft.getInstance();
            if (client.getWindow().handle() == window && NativeClient.screen(client) instanceof KyveroScreen screen
                    && screen.consumeRawKeys()) {
                screen.keyPressed(event);
                return true;
            }
        }
        if (action != InputConstants.PRESS) return false;
        return input(window, InputConstants.getKey(event));
    }

    public static boolean mouse(long window, MouseButtonInfo button, int action) {
        if (!started || action != InputConstants.PRESS) return false;
        return input(window, nativeMouse(button.button()));
    }

    private static boolean input(long window, InputConstants.Key key) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.getWindow().handle() != window) return false;
        Key canonical = canonical(key.getName());
        if (canonical.equals(Key.NONE)) return false;
        Screen active = NativeClient.screen(client);
        if (active == null || canOpenFrom(active)) {
            if (canonical.equals(runtime.menuKey())) {
                open(client, active);
                return true;
            }
            if (active == null && client.player != null) runtime.keyPressed(canonical);
        }
        return false;
    }

    static boolean repeating() { return repeating; }
    static InputConstants.Key nativeMouse(int button) { return InputConstants.Type.MOUSE.getOrCreate(button); }

    static Key canonical(String name) {
        try {
            if (name.startsWith("key.keyboard.") && !name.equals("key.keyboard.unknown")) {
                return Key.of("keyboard:" + name.substring(13).replaceFirst("^(left|right)\\.", "$1_"));
            }
            if (name.startsWith("key.mouse.")) return Key.of("mouse:" + name.substring(10));
        } catch (IllegalArgumentException ignored) {
            // Some platform text cannot be used as a stable binding identifier.
        }
        return Key.NONE;
    }

    private static InputConstants.Key nativeKey(Key key) {
        String id = key.id();
        try {
            if (id.startsWith("keyboard:")) {
                String symbol = id.substring(9).replaceFirst("^(left|right)_", "$1.");
                return InputConstants.getKey("key.keyboard." + symbol);
            }
            if (id.startsWith("mouse:")) return InputConstants.getKey("key.mouse." + id.substring(6));
        } catch (IllegalArgumentException ignored) {
            // Imported bindings may not exist on this backend.
        }
        return InputConstants.UNKNOWN;
    }

    private static String bindingLabel(Component label) {
        if (runtime.german() || !(label.getContents() instanceof TranslatableContents translated)) {
            return label.getString();
        }
        String english = EnglishBindings.NAMES.get(translated.getKey());
        if (english == null) {
            return Objects.requireNonNullElse(translated.getFallback(), translated.getKey());
        }
        Object[] args = translated.getArgs();
        return args.length == 0 ? english : String.format(Locale.ROOT, english, args);
    }

    private static final class EnglishBindings {
        private static final Map<String, String> NAMES = load();

        private static Map<String, String> load() {
            Map<String, String> names = new HashMap<>();
            try (var source = Language.class.getResourceAsStream("/assets/minecraft/lang/en_us.json")) {
                if (source != null) {
                    Language.loadFromJson(source, (id, label) -> {
                        if (id.startsWith("key.")) {
                            names.put(id, label);
                        }
                    });
                }
            } catch (IOException | RuntimeException error) {
                System.getLogger("KYVERO").log(System.Logger.Level.WARNING, "Could not load English binding names", error);
            }
            return Map.copyOf(names);
        }
    }

    private static final class ClientPlatform implements Platform {
        private Minecraft client() { return Minecraft.getInstance(); }

        @Override public boolean german() { return client().getLanguageManager().getSelected().startsWith("de"); }
        @Override public boolean hasWorld() { return client().player != null && client().level != null; }
        @Override public boolean onClientThread() { return client().isSameThread(); }
        @Override public void execute(Runnable task) { client().execute(task); }

        @Override
        public void notify(Label message) {
            NativeClient.notify(client(), Component.literal(message.get(runtime.german())));
        }

        @Override
        public String keyName(Key key) {
            if (key.equals(Key.NONE)) return runtime.german() ? "Unbelegt" : "Unbound";
            InputConstants.Key platform = nativeKey(key);
            return platform.equals(InputConstants.UNKNOWN) ? key.id() : bindingLabel(platform.getDisplayName());
        }

        @Override
        public Map<String, Key> externalBindings() {
            Map<String, Key> bindings = new LinkedHashMap<>();
            for (KeyMapping option : client().options.keyMappings) {
                if (option != menu) {
                    bindings.put(bindingLabel(Component.translatable(option.getName())), canonical(option.saveString()));
                }
            }
            return bindings;
        }

        @Override
        public void setMenuKey(Key key) {
            InputConstants.Key platform = nativeKey(key);
            boolean changed = !platform.getName().equals(menu.saveString());
            menu.setKey(platform);
            observedMenuKey = canonical(platform.getName());
            KeyMapping.resetMapping();
            if (changed) client().options.save();
        }
    }
}
