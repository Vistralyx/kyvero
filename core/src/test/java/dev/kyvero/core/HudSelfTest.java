package dev.kyvero.core;

import dev.kyvero.api.HudAnchor;
import dev.kyvero.api.HudPlacement;
import dev.kyvero.api.HudWidget;
import dev.kyvero.api.Key;
import dev.kyvero.api.Label;
import dev.kyvero.api.ModuleDescriptor;
import dev.kyvero.core.hud.HudLayout;
import dev.kyvero.core.hud.HudSnap;
import dev.kyvero.core.hud.HudSurface;
import dev.kyvero.core.hud.HudWidgets;
import dev.kyvero.core.ui.UiRect;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

final class HudSelfTest {
    private static final String MODULE = "hud_fixture:example";
    private static final String PLACEMENT = MODULE + "/sample";
    private static final HudPlacement HOME = new HudPlacement(HudAnchor.TOP_LEFT, .05, .1, 1, true, false);

    private HudSelfTest() {}

    static void run(Path directory) throws Exception {
        var platform = new MemoryPlatform();
        var runtime = new KyveroRuntime(directory, platform);
        var activated = new AtomicInteger();
        var invoked = new AtomicInteger();
        HudWidget widget = new HudWidget("sample", Label.of("Sample", "Beispiel"), 100, 40, HOME,
                List.of(new HudWidget.PreviewText(4, 6, Label.of("Static preview", "Statische Vorschau"), 0xffeef0ff)));
        runtime.loadProvider("hud_fixture", () -> registry -> {
            var descriptor = new ModuleDescriptor(MODULE, Label.of("HUD fixture", "HUD-Test"),
                    Label.of("HUD lifecycle fixture", "HUD-Lebenszyklustest"), "KYVERO", "0.1.0", "", "hud", List.of());
            registry.register(descriptor, List.of(), (context, scope) -> {
                activated.incrementAndGet();
                scope.onHud(hud -> hud.text(2, 3, "Legacy", 0xffffffff));
                scope.onHudWidget(widget.id(), hud -> {
                    invoked.incrementAndGet();
                    require(hud.width() == 100 && hud.height() == 40, "Widget local units");
                    hud.text(4, 6, "Active", 0xffeef0ff);
                    hud.text(200, 6, "Outside", 0xffffffff);
                });
            });
            registry.registerHudWidget(MODULE, widget);
        });

        var output = new MemoryHud(640, 360);
        runtime.start();
        HudWidgets.Entry entry = runtime.hudWidgets().entries().getFirst();
        require(entry.key().equals(PLACEMENT) && entry.widget().preview().getFirst().text().english().equals("Static preview"),
                "Disabled modules expose inert preview descriptors");
        runtime.renderHud(output);
        require(output.calls.isEmpty() && activated.get() == 0 && invoked.get() == 0, "Preview stays inactive without a world");

        require(runtime.setEnabled(MODULE, true), "Activate managed and legacy HUD callbacks");
        runtime.renderHud(output);
        require(output.calls.isEmpty() && invoked.get() == 0, "No world prevents live HUD rendering");
        platform.world = true;
        runtime.renderHud(output);
        require(output.calls.equals(List.of(new Draw(2, 3, 1, "Legacy"), new Draw(36, 42, 1, "Active"))),
                "Legacy screen units and managed widget translation");
        require(output.clip.equals(new UiRect(32, 36, 100, 40)) && output.clipDepth == 0, "Native clipping is paired");

        HudPlacement moved = new HudPlacement(HudAnchor.BOTTOM_RIGHT, -.1, -.2, 1.5, true, true);
        HudLayout layout = HudLayout.defaults().options(true, true, 16, true)
                .withPlacements(Map.of(PLACEMENT, moved, "removed_fixture:display/pending", HOME));
        runtime.config().setHudLayout(layout);
        require(HudLayout.decode(layout.encode()).equals(layout), "HUD profile data round trips");

        var small = new MemoryHud(240, 150);
        runtime.renderHud(small);
        HudWidgets.Position compact = HudWidgets.position(entry, moved, 240, 150, true);
        require(compact.scale() < moved.scale() && compact.bounds().right() <= 240 && compact.bounds().bottom() <= 150,
                "Small-window layout fits without changing saved scale");
        Draw transformed = small.calls.getLast();
        near(transformed.x, compact.bounds().x() + 4 * compact.scale(), "Preview and native HUD x use the same transform");
        near(transformed.y, compact.bounds().y() + 6 * compact.scale(), "Preview and native HUD y use the same transform");
        near(transformed.scale, compact.scale(), "Native facade receives the effective scale");

        runtime.config().setHudLayout(layout.withPlacements(Map.of(PLACEMENT, moved.visibility(false))));
        output.calls.clear();
        runtime.renderHud(output);
        require(output.calls.equals(List.of(new Draw(2, 3, 1, "Legacy"))) && invoked.get() == 2,
                "Hidden widget contributes no callback while legacy HUD remains active");
        runtime.setEnabled(MODULE, false);
        output.calls.clear();
        runtime.renderHud(output);
        require(output.calls.isEmpty(), "Deactivate detaches both HUD callbacks");
        runtime.config().setHudLayout(layout);
        runtime.setEnabled(MODULE, true);
        runtime.renderHud(output);
        require(output.calls.size() == 2 && invoked.get() == 3, "Reactivation attaches callbacks once");

        GuiSnapping.check();
        runtime.stop();
        KyveroRuntime reopened = new KyveroRuntime(directory, new MemoryPlatform());
        require(reopened.config().hudLayout().equals(layout), "HUD and absent widget placements persist after restart");
    }

    private static final class GuiSnapping {
        private static void check() {
            UiRect group = new UiRect(10, 12, 120, 40);
            HudSnap.Move neighbor = HudSnap.move(group, 48, 69, 320, 200,
                    List.of(new UiRect(180, 120, 30, 30)), HudLayout.defaults(), 4);
            near(neighbor.x(), 50, "Group's right edge snaps to neighbor");
            near(neighbor.y(), 68, "Group's bottom edge snaps to neighbor");
            HudSnap.Move clamped = HudSnap.move(group, -99, 900, 320, 200, List.of(), HudLayout.defaults(), 4);
            near(clamped.x(), -10, "Group remains inside screen horizontally");
            near(clamped.y(), 148, "Group remains inside screen vertically");
        }
    }

    private record Draw(double x, double y, double scale, String text) {}

    private static final class MemoryHud implements HudSurface {
        private final int width;
        private final int height;
        private final List<Draw> calls = new ArrayList<>();
        private int clipDepth;
        private UiRect clip;

        private MemoryHud(int width, int height) { this.width = width; this.height = height; }
        public int width() { return width; }
        public int height() { return height; }
        public void text(int x, int y, String text, int color) { calls.add(new Draw(x, y, 1, text)); }
        public void scaledText(double x, double y, String text, int color, double scale) {
            require(clipDepth == 1, "Widget text is clipped");
            calls.add(new Draw(x, y, scale, text));
        }
        public void clip(int left, int top, int right, int bottom, Runnable call) {
            clip = new UiRect(left, top, right - left, bottom - top);
            clipDepth++;
            try { call.run(); }
            finally { clipDepth--; }
        }
    }

    private static final class MemoryPlatform implements Platform {
        private boolean world;
        public boolean german() { return false; }
        public boolean hasWorld() { return world; }
        public boolean onClientThread() { return true; }
        public void execute(Runnable task) { task.run(); }
        public void notify(Label label) {}
        public String keyName(Key key) { return key.id(); }
    }

    private static void near(double actual, double expected, String message) {
        require(Math.abs(actual - expected) < .00001, message + ": " + actual);
    }

    private static void require(boolean valid, String explanation) {
        if (!valid) throw new AssertionError(explanation);
    }
}
