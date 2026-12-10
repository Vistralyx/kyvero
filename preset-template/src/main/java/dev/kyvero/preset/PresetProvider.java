package dev.kyvero.preset;

import dev.kyvero.api.HudAnchor;
import dev.kyvero.api.HudPlacement;
import dev.kyvero.api.HudWidget;
import dev.kyvero.api.Key;
import dev.kyvero.api.Label;
import dev.kyvero.api.ModuleDescriptor;
import dev.kyvero.api.ModuleProvider;
import dev.kyvero.api.ModuleRegistry;
import dev.kyvero.api.NumericRange;
import dev.kyvero.api.RegistryFilter;
import dev.kyvero.api.RegistryKind;
import dev.kyvero.api.ServiceKey;
import dev.kyvero.api.Setting;
import java.util.List;
import java.util.function.IntSupplier;

public final class PresetProvider implements ModuleProvider {
    public static final ServiceKey<IntSupplier> HUD_OFFSET_SERVICE =
            new ServiceKey<>("kyvero_preset:hud_offset", 1, 0, IntSupplier.class);

    private static final Setting<String> HUD_TEXT = Setting.text(
            "hud_text", Label.of("HUD text", "HUD-Text"), "KYVERO Preset", 96);
    private static final Setting<Integer> HUD_COLOR = Setting.color(
            "hud_color", Label.of("HUD color", "HUD-Farbe"), 0xFFECF8FF);
    private static final Setting<Integer> HUD_OFFSET = Setting.integer(
            "hud_offset", Label.of("Vertical offset", "Vertikaler Abstand"), 12, 4, 120);
    private static final Setting<Key> TEST_KEY = Setting.key(
            "test_key", Label.of("Test notification", "Testbenachrichtigung"), Key.of("keyboard:h"));
    private static final Label SELECTIONS = Label.of("Minecraft selectors", "Minecraft-Auswahlfelder");
    private static final Setting<String> EXAMPLE_ITEM = Setting.item(
            "example_item", Label.of("Item", "Gegenstand"), "minecraft:compass")
            .presentation(SELECTIONS, Label.of("Search by item name or ID.", "Suche nach Gegenstandsname oder ID."));
    private static final Setting<String> EXAMPLE_BLOCK = Setting.block(
            "example_block", Label.of("Single block", "Einzelner Block"), "minecraft:stone")
            .presentation(SELECTIONS, Label.of("Choose one block.", "Wähle einen Block."));
    private static final Setting<List<String>> EXAMPLE_BLOCKS = Setting.blocks(
            "example_blocks", Label.of("Multiple blocks", "Mehrere Blöcke"), List.of("minecraft:stone", "minecraft:oak_planks"))
            .presentation(SELECTIONS, Label.of("Choose more than one block.", "Wähle mehrere Blöcke."));
    private static final Setting<String> EXAMPLE_ENTITY = Setting.entity(
            "example_entity", Label.of("Entity type", "Kreaturentyp"), "minecraft:pig")
            .presentation(SELECTIONS, Label.of("Choose a creature or another entity.", "Wähle eine Kreatur oder eine andere Entität."));
    private static final Setting<Integer> EXAMPLE_HOTBAR = Setting.hotbarSlot(
            "example_hotbar", Label.of("Hotbar slot", "Schnellleistenplatz"), 0)
            .presentation(SELECTIONS, Label.of("Choose a hotbar slot.", "Wähle einen Platz in der Schnellleiste."));
    private static final Setting<Integer> EXAMPLE_INVENTORY = Setting.inventorySlot(
            "example_inventory", Label.of("Inventory slot", "Inventarplatz"), 9)
            .presentation(SELECTIONS, Label.of("Choose a slot in the player inventory.", "Wähle einen Platz im Spielerinventar."));
    private static final Setting<RegistryFilter> EXAMPLE_FILTER = Setting.registryFilter(
            "example_filter", Label.of("Item rules", "Gegenstandsregeln"), RegistryKind.ITEM,
            new RegistryFilter(List.of(), List.of("minecraft:air")))
            .presentation(SELECTIONS, Label.of("Choose items to include and exclude.", "Wähle ein- und auszuschließende Gegenstände."));
    private static final Setting<NumericRange> EXAMPLE_RANGE = Setting.range(
            "example_range", Label.of("Number range", "Zahlenbereich"), new NumericRange(4, 16), 0, 64, 1)
            .presentation(SELECTIONS, Label.of("Enter a minimum and a maximum.", "Gib ein Minimum und ein Maximum ein."));
    private static final HudWidget HUD_WIDGET = new HudWidget("example_hud", Label.of("Preset HUD", "Preset-HUD"),
            236, 132, new HudPlacement(HudAnchor.TOP_LEFT, .024, 0, 1, true, false),
            List.of(new HudWidget.PreviewText(0, 12, Label.of("KYVERO Preset", "KYVERO Preset"), 0xFFECF8FF)));

    @Override
    public void registerModules(ModuleRegistry registry) {
        ModuleDescriptor descriptor = new ModuleDescriptor(
                "kyvero_preset:example",
                Label.of("Example module", "Beispielmodul"),
                Label.of("Displays a configurable HUD line and responds to a test shortcut.",
                        "Zeigt eine konfigurierbare HUD-Zeile und reagiert auf ein Testkürzel."),
                "KYVERO contributors",
                "0.1.2",
                "kyvero_preset:icon.png",
                "hud",
                List.of("hud", "example", "beispiel", "starter"));

        registry.register(descriptor, List.of(HUD_TEXT, HUD_COLOR, HUD_OFFSET, TEST_KEY, EXAMPLE_ITEM, EXAMPLE_BLOCK,
                EXAMPLE_BLOCKS, EXAMPLE_ENTITY, EXAMPLE_HOTBAR, EXAMPLE_INVENTORY, EXAMPLE_FILTER, EXAMPLE_RANGE), (context, scope) -> {
            scope.publishService(HUD_OFFSET_SERVICE, () -> context.get(HUD_OFFSET));
            scope.onHudWidget(HUD_WIDGET.id(),
                    hud -> hud.text(0, context.get(HUD_OFFSET), context.get(HUD_TEXT), context.get(HUD_COLOR)));
            scope.onFunctionKey(TEST_KEY, () -> context.notify(
                    Label.of("KYVERO Preset received the test key.", "KYVERO Preset hat das Testkürzel empfangen.")));
        });
        registry.registerHudWidget(descriptor.id(), HUD_WIDGET);
    }
}
