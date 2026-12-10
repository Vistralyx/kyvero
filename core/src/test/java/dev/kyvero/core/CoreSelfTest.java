package dev.kyvero.core;

import dev.kyvero.api.FeatureModule;
import dev.kyvero.api.EventKey;
import dev.kyvero.api.Hud;
import dev.kyvero.api.Key;
import dev.kyvero.api.Label;
import dev.kyvero.api.ModuleDescriptor;
import dev.kyvero.api.ModuleProvider;
import dev.kyvero.api.ModuleRegistry;
import dev.kyvero.api.ModuleScope;
import dev.kyvero.api.ModuleState;
import dev.kyvero.api.Setting;
import dev.kyvero.core.config.PlayContext;
import dev.kyvero.core.config.ProfileAssignment;
import dev.kyvero.core.hud.HudLayout;
import dev.kyvero.core.ui.KyveroMenu;
import dev.kyvero.core.ui.UiCanvas;
import dev.kyvero.core.ui.UiRect;
import dev.kyvero.core.ui.Viewport;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.IntStream;

public final class CoreSelfTest {
    private static final Label NAME = Label.of("Modular test", "Modultest");
    private static final Key FUNCTION = Key.of("keyboard:h");
    private static final Key TOGGLE = Key.of("keyboard:j");
    private static final Setting<Integer> Y = Setting.integer("y", NAME, 15, 4, 100);
    private static final Setting<Key> HOTKEY = Setting.key("function_key", NAME, FUNCTION);

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("kyvero-check-");
        try {
            lifecycle(directory.resolve("lifecycle"));
            automaticProfiles(directory.resolve("automatic-profiles"));
            HudSelfTest.run(directory.resolve("hud"));
            dev.kyvero.core.ui.SelectorSelfTest.run(directory.resolve("selector"));
            CollaborationSelfTest.run(directory.resolve("collaboration"));
            language(directory.resolve("language"));
            themeMigration(directory.resolve("themes"));
            invalidConfig(directory.resolve("invalid"));
            catalog(directory.resolve("catalog"));
            viewport();
            System.out.println("KYVERO core checks passed");
        } finally {
            try (var files = Files.walk(directory)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
    }

    private static void automaticProfiles(Path directory) throws Exception {
        TestPlatform platform = new TestPlatform();
        var scopes = new ArrayList<ModuleScope>();
        var ticks = new AtomicInteger();
        var cleanups = new AtomicInteger();
        String keeper = "profile_test:keeper";
        String optIn = "profile_test:opt_in";
        String optOut = "profile_test:opt_out";
        FeatureModule keeperFeature = (context, scope) -> {
            scopes.add(scope);
            scope.onTick(ticks::incrementAndGet);
            scope.onClose(cleanups::incrementAndGet);
            scope.schedule(Duration.ofDays(1), () -> { throw new AssertionError("task ran early"); });
        };
        KyveroRuntime runtime = new KyveroRuntime(directory, platform);
        runtime.loadProvider("profile_test", () -> new ModuleProvider() {
            @Override
            public String apiVersion() { return "0.1.0"; }

            @Override
            public void registerModules(ModuleRegistry registry) {
                register(keeper, keeperFeature).registerModules(registry);
                register(optIn, (context, scope) -> {}).registerModules(registry);
                register(optOut, (context, scope) -> {}).registerModules(registry);
            }
        });
        runtime.start();
        check(runtime.setEnabled(keeper, true), "old API provider still works");
        runtime.setEnabled(optOut, true);
        runtime.set(keeper, Y, 20);
        runtime.createProfile("Online");
        runtime.setEnabled(optIn, true);
        runtime.set(keeper, Y, 70);
        runtime.config().setAppearance(runtime.config().appearance().preset("midnight"));
        HudLayout onlineHud = HudLayout.defaults().options(true, false, 24, true);
        runtime.config().setHudLayout(onlineHud);
        runtime.selectProfile("Default");

        PlayContext server = new PlayContext(PlayContext.Kind.SERVER, "Play.Example.test:25565");
        check(server.equals(new PlayContext(PlayContext.Kind.SERVER, "play.example.test")), "canonical server identity");
        runtime.saveProfileAssignment(new ProfileAssignment(server, "Online", false, true, true, Set.of(optIn), Set.of(optOut)));
        ModuleScope oldScope = scopes.getLast();
        runtime.setPlayContext(server);
        check(runtime.state(keeper) == ModuleState.ACTIVE && runtime.state(optIn) == ModuleState.ACTIVE
                && runtime.state(optOut) == ModuleState.DISABLED, "only permitted automatic state changes");
        check(runtime.get(keeper, Y) == 70 && runtime.config().hudLayout().equals(onlineHud)
                && runtime.config().appearance().theme().equals("graphite"), "choose profile sections independently");
        check(!oldScope.active(), "old activation stops when applying new module settings");
        int cleanCount = cleanups.get();
        runtime.setPlayContext(server);
        runtime.tick();
        check(ticks.get() == 1 && cleanups.get() == cleanCount, "same connection does not duplicate scopes or events");

        runtime.selectProfile("Default");
        check(runtime.manualProfileOverride() && runtime.automaticProfile() == null && runtime.get(keeper, Y) == 20
                && !runtime.config().hudLayout().compact() && runtime.state(optOut) == ModuleState.ACTIVE,
                "selecting the base profile overrides automation until reconnect");
        runtime.setPlayContext(server);
        check(runtime.automaticProfile() == null, "same connection keeps the override");
        runtime.resumeAutomaticProfile();
        check(runtime.automaticProfile() != null && runtime.get(keeper, Y) == 70, "automation can be resumed");
        runtime.setPlayContext(null);
        check(runtime.get(keeper, Y) == 20 && runtime.state(optIn) == ModuleState.DISABLED, "leave restores base profile");

        PlayContext world = new PlayContext(PlayContext.Kind.WORLD, "Build world");
        runtime.saveProfileAssignment(new ProfileAssignment(world, "Online", true, false, false, Set.of(), Set.of()));
        oldScope = scopes.getLast();
        runtime.setPlayContext(world);
        check(runtime.config().appearance().theme().equals("midnight") && runtime.get(keeper, Y) == 20
                && oldScope.active(), "world assignment can change appearance without replacing active scopes");
        runtime.setPlayContext(null);
        runtime.selectProfile("Online");
        runtime.renameProfile("Routed");
        runtime.selectProfile("Default");
        runtime.stop();
        KyveroRuntime reopened = new KyveroRuntime(directory, new TestPlatform());
        check(reopened.config().assignments().size() == 2 && reopened.config().assignment(server).profile().equals("Routed"),
                "renamed assignments are preserved after restart");
        reopened.setPlayContext(server);
        check(reopened.config().hudLayout().equals(onlineHud), "assigned HUD layout survives restart");
        reopened.deleteProfile("Routed");
        check(reopened.config().assignments().isEmpty() && !reopened.config().hudLayout().compact(),
                "removing a profile clears its assignments");
        reopened.config().flush();
    }

    private static void language(Path directory) throws Exception {
        TestPlatform platform = new TestPlatform();
        platform.german = true;
        var defaults = new KyveroRuntime(directory, platform);
        check(defaults.config().appearance().language().equals("en") && !defaults.german(),
                "English is the default even when the game is German");
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("config.json"), """
                {"schema":1,"activeProfile":"Legacy","profiles":{
                  "Legacy":{"appearance":{"language":"auto"}},
                  "German":{"appearance":{"language":"de"}},
                  "English":{"appearance":{"language":"en"}}
                }}
                """);
        var runtime = new KyveroRuntime(directory, platform);
        check(runtime.config().appearance().language().equals("en") && !runtime.german(),
                "legacy automatic language migrates to English");
        runtime.start();
        runtime.selectProfile("German");
        check(runtime.german(), "explicit German selection is preserved");
        runtime.selectProfile("English");
        check(!runtime.german(), "explicit English selection is preserved");
        runtime.config().setAppearance(runtime.config().appearance().with("language", "game"));
        check(runtime.german(), "game language follows a German client");
        platform.german = false;
        check(!runtime.german(), "game language tracks a language change");
        runtime.stop();
        var reopened = new KyveroRuntime(directory, platform);
        check(reopened.config().appearance().language().equals("game"), "explicit game language persists");
    }

    private static void themeMigration(Path directory) throws Exception {
        Files.createDirectories(directory);
        Path configFile = directory.resolve("config.json");
        Files.writeString(configFile, """
                {"schema":2,"activeProfile":"Old Graphite","profiles":{
                  "Old Graphite":{"appearance":{"theme":"graphite","accent":%d,"background":%d,
                    "surface":%d,"text":%d,"border":%d,"radius":27,"scale":1.25,"compact":true,"language":"de"}},
                  "Old Midnight":{"appearance":{"theme":"midnight","accent":%d}},
                  "Old Light":{"appearance":{"theme":"light","accent":%d}},
                  "Custom":{"appearance":{"theme":"custom","accent":%d,"background":%d,
                    "surface":%d,"text":%d,"border":%d,"reducedMotion":true}},
                  "Edited Stock":{"appearance":{"theme":"light","accent":%d,"opacity":0.6}},
                  "Legacy Custom":{"appearance":{"accent":%d}}
                }}
                """.formatted(0xFF8B7CFF, 0xFF0B0D12, 0xFF141821, 0xFFF3F5FA, 0xFF373D4F,
                0xFF9D8EFF, 0xFF5543C9,
                0xFF8B7CFF, 0xAA142536, 0xFF203040, 0xFFB2C3D4, 0xFF2C3946,
                0xFFDF4762, 0xFF9050D0));
        String oldFile = Files.readString(configFile);
        var config = new dev.kyvero.core.config.CoreConfig(directory, message -> { throw new AssertionError(message); });
        var defaults = dev.kyvero.core.config.Appearance.defaults();
        check(config.appearance().palette().equals(defaults.palette()) && config.appearance().accent() == 0xFF39C9F5,
                "old stock Graphite uses the current palette");
        check(config.appearance().radius() == 27 && config.appearance().scale() == 1.25 && config.appearance().compact()
                && config.appearance().language().equals("de"), "stock palette refresh preserves appearance preferences");
        check(Files.readString(configFile).equals(oldFile), "palette refresh does not rewrite legacy config on load");
        check(config.profiles().size() == 6, "palette refresh leaves profiles in place");

        config.selectProfile("Old Midnight");
        check(config.appearance().theme().equals("midnight") && config.appearance().accent() == 0xFF5BD6FF,
                "partial Midnight stock data refreshes");
        config.selectProfile("Old Light");
        check(config.appearance().theme().equals("light") && config.appearance().accent() == 0xFF006C99,
                "partial Light stock data refreshes");
        config.selectProfile("Custom");
        var custom = config.appearance();
        check(custom.theme().equals("custom") && custom.accent() == 0xFF8B7CFF && custom.background() == 0xAA142536
                && custom.surface() == 0xFF203040 && custom.text() == 0xFFB2C3D4 && custom.border() == 0xFF2C3946
                && custom.reducedMotion(), "literal custom ARGB and preferences are preserved");
        config.exportProfile(directory.resolve("profile.json"));
        config.importProfile(directory.resolve("profile.json"), "Imported Custom");
        config.selectProfile("Imported Custom");
        check(config.appearance().equals(custom), "custom colors survive profile export and import");
        config.selectProfile("Edited Stock");
        check(config.appearance().theme().equals("custom") && config.appearance().accent() == 0xFFDF4762
                && config.appearance().surface() == defaults.preset("light").surface() && config.appearance().opacity() == 0.6,
                "explicit non-stock colors are kept even with a stock ID");
        config.selectProfile("Legacy Custom");
        check(config.appearance().theme().equals("custom") && config.appearance().accent() == 0xFF9050D0,
                "custom colors without a theme ID survive");
        config.selectProfile("Old Graphite");
        config.flush();
        check(Files.readString(configFile).contains("\"schema\": 2"), "theme update retains rollback-compatible schema");
        var reopened = new dev.kyvero.core.config.CoreConfig(directory, message -> { throw new AssertionError(message); });
        check(reopened.appearance().equals(config.appearance()), "newly saved stock palette survives restart");
    }

    private static void lifecycle(Path directory) throws Exception {
        TestPlatform platform = new TestPlatform();
        KyveroRuntime runtime = new KyveroRuntime(directory, platform);
        check(runtime.modules().isEmpty(), "empty installation");
        AtomicInteger ticks = new AtomicInteger();
        AtomicInteger functions = new AtomicInteger();
        AtomicInteger cleanup = new AtomicInteger();
        AtomicInteger deferred = new AtomicInteger();
        AtomicInteger world = new AtomicInteger();
        AtomicInteger hud = new AtomicInteger();
        AtomicInteger events = new AtomicInteger();
        EventKey<String> event = new EventKey<>("example_a:demo_event", String.class);
        ModuleScope[] previous = new ModuleScope[1];
        FeatureModule normal = (context, scope) -> {
            previous[0] = scope;
            scope.onTick(ticks::incrementAndGet);
            scope.onHud(target -> target.text(4, context.get(Y), "HUD", context.theme().text()));
            scope.publishService(String.class, "demo");
            scope.onFunctionKey(HOTKEY, () -> {
                functions.incrementAndGet();
                check(context.service(String.class).orElseThrow().equals("demo"), "active service available");
                context.emit(event, "demo");
            });
            scope.onClose(cleanup::incrementAndGet);
            scope.onWorldChange(present -> world.incrementAndGet());
            scope.schedule(Duration.ZERO, deferred::incrementAndGet).close();
        };
        runtime.loadProvider("example_a", () -> register("example_a:demo", normal));
        runtime.loadProvider("example_b", () -> register("example_b:demo", (context, scope) -> {
            scope.onEvent(event, payload -> {
                check(payload.equals("demo"), "typed event payload");
                events.incrementAndGet();
            });
        }));
        runtime.loadProvider("example_a", () -> register("example_a:demo", normal));
        runtime.loadProvider("bad_api", () -> new ModuleProvider() {
            @Override
            public String apiVersion() { return "2.0.0"; }

            @Override
            public void registerModules(ModuleRegistry registry) { throw new AssertionError("incompatible provider called"); }
        });
        runtime.loadProvider("fail_test", () -> register("fail_test:demo", (context, scope) -> {
            scope.onTick(() -> { throw new IllegalStateException("expected test callback failure"); });
            scope.onClose(cleanup::incrementAndGet);
        }));
        runtime.loadProvider("fail_test", () -> register("fail_test:activation", (context, scope) -> {
            scope.onHud(target -> { throw new AssertionError("unsuccessful activation rendered"); });
            scope.onClose(cleanup::incrementAndGet);
            throw new IllegalStateException("expected test activation failure");
        }));
        check(runtime.modules().size() == 4, "two add-on namespaces and isolated registration failures");
        check(runtime.diagnostics().stream().anyMatch(message -> message.contains("example_a") && message.contains("Duplicate")),
                "duplicate diagnostic includes provider");
        check(runtime.diagnostics().stream().anyMatch(message -> message.contains("bad_api") && message.contains("incompatible")),
                "API diagnostic includes provider");
        runtime.start();
        runtime.setEnabled("example_b:demo", true);
        String id = "example_a:demo";
        runtime.setManagementKey(id, TOGGLE);
        runtime.keyPressed(FUNCTION);
        check(functions.get() == 0, "inactive function key");
        runtime.keyPressed(TOGGLE);
        check(runtime.state(id) == ModuleState.ACTIVE, "managed key activates disabled module");
        runtime.setEnabled(id, true);
        runtime.tick();
        runtime.worldChanged(false);
        runtime.renderHud(new Hud() {
            public int width() { return 800; }
            public int height() { return 600; }
            public void text(int x, int y, String text, int color) { check(y == 15, "HUD setting"); hud.incrementAndGet(); }
        });
        runtime.keyPressed(FUNCTION);
        check(ticks.get() == 1 && functions.get() == 1 && hud.get() == 1 && world.get() == 1
                && events.get() == 1, "active callbacks once");
        previous[0].execute(deferred::incrementAndGet);
        previous[0].schedule(Duration.ZERO, deferred::incrementAndGet);
        runtime.keyPressed(TOGGLE);
        platform.drain();
        runtime.tick();
        runtime.keyPressed(FUNCTION);
        runtime.worldChanged(true);
        check(functions.get() == 1 && world.get() == 1 && deferred.get() == 0 && cleanup.get() == 1,
                "cancel both queued and scheduled work on disable");
        for (int i = 0; i < 10; i++) {
            runtime.setEnabled(id, true);
            runtime.setEnabled(id, false);
        }
        check(cleanup.get() == 11, "repeat activation cleanup once per scope");
        check(!runtime.setEnabled("fail_test:activation", true) && cleanup.get() == 12, "activation rollback");
        runtime.setEnabled("fail_test:demo", true);
        runtime.tick();
        check(runtime.state("fail_test:demo") == ModuleState.ERROR && cleanup.get() == 13, "callback error disables only owner");
        runtime.setEnabled(id, true);
        runtime.set(id, Y, 44);
        Path badValue = directory.resolve("bad-value.json");
        Files.createDirectories(directory);
        Files.writeString(badValue, "{\"schema\":1,\"profile\":{\"modules\":{\"example_a:demo\":{\"values\":{\"y\":400}}}}}");
        try {
            runtime.importProfile(badValue, "Out of range");
            throw new AssertionError("out of range setting imported");
        } catch (IllegalArgumentException expected) {
            check(!runtime.config().profiles().contains("Out of range") && runtime.get(id, Y) == 44, "numeric range validation");
        }
        runtime.setFavorite(id, true);
        runtime.config().setAppearance(runtime.config().appearance().preset("light").with("radius", 27));
        runtime.duplicateProfile("Copy");
        check(runtime.get(id, Y) == 44 && runtime.state(id) == ModuleState.ACTIVE, "duplicate preserves state");
        runtime.createProfile("Empty");
        check(runtime.get(id, Y) == 15 && runtime.state(id) == ModuleState.DISABLED, "new profile uses defaults");
        runtime.selectProfile("Copy");
        Path exported = directory.resolve("profile.json");
        runtime.config().exportProfile(exported);
        runtime.importProfile(exported, "Imported");
        check(runtime.config().activeProfile().equals("Imported"), "import selects new profile");
        runtime.stop();

        KyveroRuntime reopened = new KyveroRuntime(directory, platform);
        // Only one of the persisted modules is available in this launch.
        reopened.loadProvider("example_a", () -> register(id, normal));
        reopened.start();
        check(reopened.state(id) == ModuleState.ACTIVE && reopened.favorite(id)
                        && reopened.get(id, Y) == 44 && reopened.config().appearance().radius() == 27
                        && reopened.config().appearance().theme().equals("light"), "round trip");
        reopened.resetSetting(id, Y);
        check(reopened.get(id, Y) == 15, "reset one value");
        reopened.resetModule(id);
        check(!reopened.favorite(id) && reopened.state(id) == ModuleState.DISABLED, "reset suite");
        reopened.stop();
    }

    private static void invalidConfig(Path directory) throws Exception {
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("config.json"), "{bad");
        KyveroRuntime runtime = new KyveroRuntime(directory, new TestPlatform());
        check(runtime.config().appearance().theme().equals("graphite"), "recover default theme");
        try (var files = Files.list(directory)) {
            check(files.anyMatch(path -> path.getFileName().toString().startsWith("config.invalid-")), "original config preserved");
        }
        Path imports = directory.resolve("imports.json");
        Files.writeString(imports, "{\"schema\":1,\"profile\":{\"extra\":" + "[".repeat(15) + "0" + "]".repeat(15) + "}}");
        try {
            runtime.importProfile(imports, "Invalid");
            throw new AssertionError("nested import accepted");
        } catch (IllegalArgumentException expected) {
            check(runtime.config().profiles().size() == 1, "invalid import is transactional");
        }
        Files.writeString(imports, "{\"schema\":1,\"profile\":{\"modules\":{\"absent_mod:demo\":{\"enabled\":true,\"values\":{\"y\":37}}}}}");
        runtime.start();
        runtime.importProfile(imports, "Absent");
        check(runtime.modules().isEmpty(), "unknown imported module is inert");
        runtime.stop();
        KyveroRuntime reopened = new KyveroRuntime(directory, new TestPlatform());
        reopened.loadProvider("absent_mod", () -> register("absent_mod:demo", (context, scope) -> {}));
        reopened.start();
        check(reopened.get("absent_mod:demo", Y) == 37 && reopened.state("absent_mod:demo") == ModuleState.ACTIVE,
                "settings for missing addon survive until reinstallation");
        reopened.stop();
        Files.writeString(imports, " ".repeat(4 * 1024 * 1024 + 1), StandardCharsets.UTF_8);
        try {
            reopened.importProfile(imports, "Oversized");
            throw new AssertionError("oversized import accepted");
        } catch (java.io.IOException expected) {
            check(!reopened.config().profiles().contains("Oversized"), "oversized import is transactional");
        }
    }

    private static void catalog(Path directory) {
        KyveroRuntime runtime = new KyveroRuntime(directory, new TestPlatform());
        long start = System.nanoTime();
        runtime.loadProvider("fixture", () -> registry -> IntStream.range(0, 10_000).forEach(i ->
                registry.register(new ModuleDescriptor("fixture:m" + i, Label.of("Module " + i, "Modul " + i),
                        Label.of("Synthetic description", "Synthetische Beschreibung"), "KYVERO", "1.0.0", "",
                        i % 2 == 0 ? "tools" : "hud", List.of(i % 10 == 0 ? "needle" : "sample")),
                        List.of(), (context, scope) -> {})));
        long registrationMs = elapsed(start);
        runtime.start();
        long open = System.nanoTime();
        check(runtime.catalog().query("", "all", "all", false, false, "name").size() == 10_000, "all indexed");
        long openMs = elapsed(open);
        long search = System.nanoTime();
        check(runtime.catalog().query("needle", "tools", "inactive", false, false, "name").size() == 1000, "query by tag/category/status");
        long searchMicros = TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - search);
        runtime.setFavorite("fixture:m0", true);
        check(runtime.catalog().query("needle", "tools", "inactive", true, false, "name").size() == 1, "favorites are live");
        runtime.setEnabled("fixture:m0", true);
        check(runtime.catalog().query("needle", "tools", "active", true, false, "name").size() == 1, "states are live");
        System.out.printf("10,000 entries. Registry: %d ms, first catalog query: %d ms, filtered search: %d us.%n",
                registrationMs, openMs, searchMicros);
        drawCatalog(runtime);
        runtime.stop();
    }

    private static void drawCatalog(KyveroRuntime runtime) {
        KyveroMenu menu = new KyveroMenu(runtime, new QuietHost());
        var viewport = Viewport.fit(1920, 1080, 3, 1);
        RecordingCanvas canvas = new RecordingCanvas(viewport);
        menu.draw(canvas, 0, 0);
        List<String> first = List.copyOf(canvas.cards);
        check(!first.isEmpty() && first.size() < 60 && canvas.clipDepth == 0, "visible cards only");
        long start = System.nanoTime();
        int maxCards = first.size();
        for (int i = 0; i < 100; i++) {
            menu.scroll(viewport.guiX(350), viewport.guiY(420), -2);
            canvas.cards.clear();
            menu.draw(canvas, 0, 0);
            maxCards = Math.max(maxCards, canvas.cards.size());
            check(canvas.clipDepth == 0, "balanced clips after scrolling");
        }
        check(maxCards < 60 && !canvas.cards.isEmpty() && !canvas.cards.equals(first), "virtual scroll advances cards");
        System.out.printf("100 UI scroll and draw-model passes: %d ms, at most %d card titles per pass.%n",
                elapsed(start), maxCards);
    }

    private static long elapsed(long start) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }

    private static void viewport() {
        for (int[] size : List.of(new int[] {1366, 768}, new int[] {1920, 1080},
                new int[] {2560, 1440}, new int[] {640, 360}, new int[] {320, 200})) {
            for (int scale = 1; scale <= 4; scale++) {
                for (double preference : new double[] {0.75, 1, 1.6}) {
                    Viewport view = Viewport.fit(size[0], size[1], scale, preference);
                    check(view.width() * view.scale() * scale <= size[0] * 0.9 + 1e-8, "width capped");
                    check(view.height() * view.scale() * scale <= size[1] * 0.9 + 1e-8, "height capped");
                    check(Math.abs(view.designX(view.guiX(130.5)) - 130.5) < 1e-8, "X hitbox inverse");
                    check(Math.abs(view.designY(view.guiY(64.5)) - 64.5) < 1e-8, "Y hitbox inverse");
                }
            }
        }
    }

    private static ModuleProvider register(String id, FeatureModule feature) {
        return registry -> registry.register(new ModuleDescriptor(id, NAME, Label.of("Description", "Beschreibung"),
                "KYVERO", "1.0.0", "", "hud", List.of("test")), List.of(Y, HOTKEY), feature);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static final class TestPlatform implements Platform {
        private final Deque<Runnable> queue = new ArrayDeque<>();
        private final Thread current = Thread.currentThread();
        private boolean german;

        public boolean german() { return german; }
        public boolean hasWorld() { return true; }
        public boolean onClientThread() { return Thread.currentThread() == current; }
        public void execute(Runnable task) { queue.add(task); }
        public void notify(Label label) {}
        public String keyName(Key key) { return key.id(); }
        private void drain() { while (!queue.isEmpty()) queue.removeFirst().run(); }
    }

    private static final class QuietHost implements KyveroMenu.Host {
        public String keyName(Key key) { return key.id(); }
        public void focusEditor(UiRect bounds, String initial, int limit, Consumer<String> changed) {}
        public void repositionEditor(UiRect bounds) {}
        public void clearEditor() {}
        public void drawEditor() {}
        public void close() {}
        public void openLink(String url) {}
        public void openFolder(Path path) {}
        public String versions() { return "test"; }
    }

    private static final class RecordingCanvas implements UiCanvas {
        private final Viewport viewport;
        private final List<String> cards = new ArrayList<>();
        private int clipDepth;

        private RecordingCanvas(Viewport viewport) { this.viewport = viewport; }

        public Viewport viewport() { return viewport; }
        public void shade(int color) {}
        public void rounded(UiRect rect, double radius, int color) {}
        public void stroke(UiRect rect, double radius, double thickness, int color) {}
        public void text(String value, double x, double y, int size, int color) {
            if (value.startsWith("Module ")) cards.add(value);
        }
        public double textWidth(String value, int size) { return value.length() * size * 0.53; }
        public void pushClip(UiRect rect) { clipDepth++; }
        public void popClip() { check(clipDepth-- > 0, "clipping stack underflow"); }
        public boolean texture(String id, UiRect rect) { return false; }
    }
}
