package example.status;

import dev.kyvero.api.HudAnchor;
import dev.kyvero.api.HudPlacement;
import dev.kyvero.api.HudWidget;
import dev.kyvero.api.Key;
import dev.kyvero.api.Label;
import dev.kyvero.api.ModuleDescriptor;
import dev.kyvero.api.ModuleProvider;
import dev.kyvero.api.ModuleRegistry;
import dev.kyvero.api.Setting;
import java.util.List;

public final class StatusProvider implements ModuleProvider {
    private static final Label HUD = Label.of("HUD", "HUD");
    private static final HudWidget WIDGET = new HudWidget("status", Label.of("Status line", "Statuszeile"),
            200, 30, new HudPlacement(HudAnchor.TOP_LEFT, 0.02, 0.02, 1, true, false),
            List.of(new HudWidget.PreviewText(3, 5, Label.of("Example status", "Beispielstatus"), 0xFFE7DEFF)));
    private static final Setting<Boolean> SHOW = Setting.bool("show", Label.of("Show line", "Zeile anzeigen"), true);
    private static final Setting<String> TEXT = Setting.text("text", Label.of("Status text", "Status-Text"), "Example status", 72)
            .presentation(HUD, Label.of("Shown in the movable HUD widget.", "Erscheint in der verschiebbaren HUD-Anzeige."))
            .visibleWhen(values -> values.get(SHOW));
    private static final Setting<Integer> COLOR = Setting.color("color", Label.of("Text color", "Textfarbe"), 0xFFE7DEFF)
            .visibleWhen(values -> values.get(SHOW));
    private static final Setting<String> ITEM = Setting.item("item", Label.of("Example item", "Beispielgegenstand"), "minecraft:compass");
    private static final Setting<Key> SHORTCUT = Setting.key("shortcut", Label.of("Test notification", "Testbenachrichtigung"), Key.of("keyboard:j"));

    @Override
    public void registerModules(ModuleRegistry registry) {
        var descriptor = new ModuleDescriptor(
                "example_status:status_line",
                Label.of("Status line", "Statuszeile"),
                Label.of("Draw a configurable line in the game HUD.", "Zeigt eine konfigurierbare Zeile im Spiel-HUD."),
                "Example author",
                "0.1.1",
                "example_status:icon.png",
                "hud",
                List.of("hud", "status", "statuszeile"));

        registry.register(descriptor, List.of(SHOW, TEXT, COLOR, ITEM, SHORTCUT), (context, scope) -> {
            scope.onHudWidget(WIDGET.id(), hud -> {
                if (context.get(SHOW)) {
                    hud.text(3, 5, context.get(TEXT), context.get(COLOR));
                }
            });
            scope.onFunctionKey(SHORTCUT, () -> context.notify(
                    Label.of("Selected item: " + context.get(ITEM), "Gewählter Gegenstand: " + context.get(ITEM))));
        });
        registry.registerHudWidget(descriptor.id(), WIDGET);
    }
}
