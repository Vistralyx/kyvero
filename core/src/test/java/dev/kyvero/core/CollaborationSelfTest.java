package dev.kyvero.core;

import dev.kyvero.api.EventKey;
import dev.kyvero.api.FeatureModule;
import dev.kyvero.api.Key;
import dev.kyvero.api.Label;
import dev.kyvero.api.ModuleDescriptor;
import dev.kyvero.api.ModuleProvider;
import dev.kyvero.api.ModuleState;
import dev.kyvero.api.ServiceKey;
import dev.kyvero.api.ServiceRequirement;
import dev.kyvero.core.ui.KyveroMenu;
import dev.kyvero.core.ui.UiCanvas;
import dev.kyvero.core.ui.UiRect;
import dev.kyvero.core.ui.Viewport;

import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

final class CollaborationSelfTest {
    private static final String PROVIDER = "service_provider:offers";
    private static final String REQUIRED = "service_required:needs";
    private static final String OPTIONAL = "service_optional:might_use";
    private static final String INCOMPATIBLE = "service_newer:needs";
    private static final ServiceKey<String> PUBLISHED = new ServiceKey<>("service_provider:status", 1, 2, String.class);
    private static final ServiceKey<String> EXPECTED = new ServiceKey<>(PUBLISHED.id(), 1, 1, String.class);
    private static final ServiceKey<String> SECOND = new ServiceKey<>("service_provider:second", 1, 0, String.class);
    private static final ServiceKey<String> TOO_NEW = new ServiceKey<>(PUBLISHED.id(), 2, 0, String.class);
    private static final Key INPUT = Key.of("keyboard:k");
    private static final String ACTION = "example_action:select";

    private CollaborationSelfTest() {}

    static void run(Path directory) {
        var runtime = new KyveroRuntime(directory, new TestPlatform());
        var requiredStarts = new AtomicInteger();
        var requiredStops = new AtomicInteger();
        var optionalResult = new AtomicReference<>("");

        add(runtime, REQUIRED, ServiceRequirement.required(EXPECTED), (context, scope) -> {
            check(context.service(EXPECTED).orElseThrow().equals("available"), "compatible minimum service version");
            check(context.service(SECOND).orElseThrow().equals("second"), "distinct service with same Java contract");
            requiredStarts.incrementAndGet();
            scope.onClose(requiredStops::incrementAndGet);
        });
        add(runtime, OPTIONAL, ServiceRequirement.optional(EXPECTED), (context, scope) -> {
            check(!scope.claimInput(INPUT) && !scope.claimAction(ACTION), "cooperative conflicts do not steal existing claims");
            scope.onTick(() -> optionalResult.set(context.service(EXPECTED).orElse("fallback")));
        });
        add(runtime, INCOMPATIBLE, ServiceRequirement.required(TOO_NEW), (context, scope) -> {
            throw new AssertionError("incompatible consumer activated");
        });
        add(runtime, PROVIDER, null, (context, scope) -> {
            check(scope.claimInput(INPUT) && scope.claimAction(ACTION), "first claims acquire resources");
            scope.publishService(PUBLISHED, "available");
            scope.publishService(SECOND, "second");
            scope.onHud(hud -> {});
            scope.onEvent(new EventKey<>("service_provider:test_event", String.class), payload -> {});
            scope.schedule(Duration.ofHours(1), () -> { throw new AssertionError("stale scheduled task"); });
        });
        add(runtime, "service_fault:example", null, (context, scope) -> scope.onTick(() -> {
            throw new IllegalStateException("synthetic secret token=sample-secret C:\\Users\\TestPerson\\game.log");
        }));

        runtime.start();
        runtime.setEnabled(REQUIRED, true);
        runtime.setEnabled(INCOMPATIBLE, true);
        check(runtime.state(REQUIRED) == ModuleState.DISABLED && runtime.developerSnapshot(REQUIRED).wanted(),
                "unsatisfied required service blocks activation and preserves intent");
        check(runtime.developerSnapshot(REQUIRED).requirements().getFirst().status().equals("MISSING"), "missing service reason");
        runtime.setEnabled(PROVIDER, true);
        runtime.setEnabled(OPTIONAL, true);
        runtime.measureCallbacks(true);
        runtime.tick();
        check(requiredStarts.get() == 1 && runtime.state(REQUIRED) == ModuleState.ACTIVE, "new provider activates waiting consumer");
        check(runtime.developerSnapshot(INCOMPATIBLE).requirements().getFirst().status().equals("INCOMPATIBLE"),
                "incompatible service version distinguished from missing provider");
        check(optionalResult.get().equals("available"), "optional consumer finds active implementation");
        var provider = runtime.developerSnapshot(PROVIDER);
        check(provider.active().tasks() == 1 && provider.active().events() == 1 && provider.active().huds() == 1
                && provider.published().size() == 2, "developer view counts activation-owned contributions");
        check(runtime.developerSnapshot(OPTIONAL).conflicts().size() == 2, "both claim conflicts are diagnosed");
        check(runtime.developerSnapshot(OPTIONAL).timings().samples() > 0, "timings are recorded when requested");

        runtime.setEnabled(PROVIDER, false);
        runtime.tick();
        check(requiredStops.get() == 1 && runtime.state(REQUIRED) == ModuleState.DISABLED, "required consumer stops on provider loss");
        check(runtime.developerSnapshot(PROVIDER).active().tasks() == 0, "provider tasks are removed");
        check(optionalResult.get().equals("fallback") && runtime.state(OPTIONAL) == ModuleState.ACTIVE,
                "optional consumer falls back without deactivation");
        check(runtime.developerSnapshot(OPTIONAL).conflicts().isEmpty(), "closed activation releases claims");
        runtime.setEnabled(PROVIDER, true);
        runtime.tick();
        check(requiredStarts.get() == 2 && optionalResult.get().equals("available"), "provider can recover and reacquire claims");

        runtime.setEnabled("service_fault:example", true);
        runtime.tick();
        String report = DeveloperDiagnostics.export("0.1.1", ModuleProvider.API_VERSION,
                "Minecraft 1.21.11 · Fabric Loader 0.18.6 · Fabric API 0.141.7+1.21.11",
                runtime.developerSnapshot("service_fault:example"), runtime.registrationFaults());
        check(report.contains("IllegalStateException") && report.contains("Minecraft: 1.21.11")
                && !report.contains("sample-secret") && !report.contains("TestPerson") && !report.contains("game.log"),
                "export includes structured error details without raw sensitive text");
        verifyPreview(runtime);
        runtime.stop();
        System.out.println("KYVERO collaboration and diagnostic export checks passed");
    }

    private static void add(KyveroRuntime runtime, String id, ServiceRequirement requirement, FeatureModule feature) {
        String namespace = id.substring(0, id.indexOf(':'));
        runtime.loadProvider(namespace, () -> registry -> {
            Label label = Label.of("Service fixture", "Dienst-Testmodul");
            registry.register(new ModuleDescriptor(id, label, label, "Fixture", "1.0.0", "", "test", List.of()),
                    List.of(), feature);
            if (requirement != null) registry.addServiceRequirement(id, requirement);
        });
    }

    private static void check(boolean value, String test) {
        if (!value) throw new AssertionError(test);
    }

    private static void verifyPreview(KyveroRuntime runtime) {
        var host = new PreviewHost();
        var menu = new KyveroMenu(runtime, host);
        var canvas = new PreviewCanvas();
        canvas.click(menu, "Developer");
        canvas.click(menu, "Copy diagnostics for coding AI");
        check(host.clipboard == null, "preview does not write clipboard");
        canvas.click(menu, "Copy preview");
        check(host.clipboard != null && host.clipboard.startsWith("KYVERO local diagnostic\n"),
                "explicit confirmation copies the local report");
    }

    private static final class PreviewHost implements KyveroMenu.Host {
        private String clipboard;
        @Override public String keyName(Key key) { return key.id(); }
        @Override public void focusEditor(UiRect bounds, String initial, int limit, Consumer<String> changed) {}
        @Override public void repositionEditor(UiRect bounds) {}
        @Override public void clearEditor() {}
        @Override public void drawEditor() {}
        @Override public void close() {}
        @Override public void openLink(String url) {}
        @Override public void openFolder(Path path) {}
        @Override public String versions() { return "Minecraft 1.21.11 · Fabric Loader 0.18.6 · Fabric API 0.141.7+1.21.11"; }
        @Override public void copyText(String value) { clipboard = value; }
    }

    private static final class PreviewCanvas implements UiCanvas {
        private final Viewport view = Viewport.fit(1920, 1080, 2, 1);
        private final Map<String, UiRect> drawn = new HashMap<>();

        private void click(KyveroMenu menu, String label) {
            drawn.clear();
            menu.draw(this, 0, 0);
            UiRect text = drawn.get(label);
            check(text != null, "rendered label " + label);
            check(menu.click(view.guiX(text.x() + text.width() / 2), view.guiY(text.y() + text.height() / 2),
                    0, Key.of("mouse:left")), "clicked label " + label);
        }

        @Override public Viewport viewport() { return view; }
        @Override public void shade(int color) {}
        @Override public void rounded(UiRect rect, double radius, int color) {}
        @Override public void stroke(UiRect rect, double radius, double thickness, int color) {}
        @Override public void text(String value, double x, double y, int size, int color) {
            drawn.put(value, new UiRect(x, y, textWidth(value, size), size));
        }
        @Override public double textWidth(String value, int size) { return value.length() * size * .5; }
        @Override public void pushClip(UiRect rect) {}
        @Override public void popClip() {}
        @Override public boolean texture(String id, UiRect rect) { return false; }
    }

    private static final class TestPlatform implements Platform {
        @Override public boolean german() { return false; }
        @Override public boolean hasWorld() { return true; }
        @Override public boolean onClientThread() { return true; }
        @Override public void execute(Runnable task) { task.run(); }
        @Override public void notify(Label message) {}
        @Override public String keyName(Key key) { return key.id(); }
    }
}
