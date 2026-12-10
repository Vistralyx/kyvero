package dev.kyvero.core.ui;

import com.google.gson.JsonParser;
import dev.kyvero.api.Label;
import dev.kyvero.api.NumericRange;
import dev.kyvero.api.RegistryFilter;
import dev.kyvero.api.RegistryKind;
import dev.kyvero.api.Setting;
import dev.kyvero.core.config.CoreConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class SelectorSelfTest {
    private static final Label LABEL = Label.of("Selection", "Auswahl");
    private static final String MODULE = "fixture_test:selectors";
    private static final String MISSING = "not_installed:old_item";
    private static final Setting<String> ITEM = Setting.item("item", LABEL, "minecraft:compass");
    private static final Setting<List<String>> BLOCKS = Setting.blocks("blocks", LABEL, List.of());
    private static final Setting<RegistryFilter> FILTER = Setting.registryFilter("filter", LABEL, RegistryKind.ITEM,
            new RegistryFilter(List.of(), List.of()));
    private static final Setting<NumericRange> RANGE = Setting.range("range", LABEL, new NumericRange(1, 5), 0, 10, .25);
    private static final Setting<Integer> HOTBAR = Setting.hotbarSlot("hotbar", LABEL, 0);
    private static final Setting<Integer> INVENTORY = Setting.inventorySlot("inventory", LABEL, 9);

    private SelectorSelfTest() {}

    public static void run(Path directory) throws IOException {
        check(ITEM.valid("") && ITEM.valid(MISSING) && !ITEM.valid("No namespace"), "canonical optional item ID");
        check(HOTBAR.valid(8) && !HOTBAR.valid(9) && INVENTORY.valid(35) && !INVENTORY.valid(36), "slot boundaries");
        check(!RANGE.valid(new NumericRange(-1, 6)) && !RANGE.valid(new NumericRange(5, 11)), "range bounds");
        rejected(() -> new NumericRange(3, 2));
        rejected(() -> new NumericRange(0, Double.NaN));
        check(BLOCKS.presentation(LABEL, LABEL).visibleWhen(ignored -> true).registryKind() == RegistryKind.BLOCK,
                "selector metadata survives presentation and visibility decoration");
        check(!BLOCKS.valid(List.of("minecraft:stone", "minecraft:stone")), "duplicate registry selection");
        check(!BLOCKS.valid(List.of("minecraft:ground?", "minecraft:stone")), "invalid registry selection");
        check(!BLOCKS.valid(java.util.stream.IntStream.rangeClosed(0, RegistryKind.MAX_SELECTION)
                .mapToObj(index -> "modded:block_" + index).toList()), "selection limit");

        ArrayList<String> initial = new ArrayList<>(List.of("modded:amethyst_pickaxe"));
        RegistryFilter filter = new RegistryFilter(initial, List.of("modded:amethyst_pickaxe", MISSING));
        initial.clear();
        check(filter.include().size() == 1 && !filter.accepts("modded:amethyst_pickaxe")
                && new RegistryFilter(List.of(), List.of(MISSING)).accepts("minecraft:diamond"),
                "filter immutability and precedence");

        SettingPicker draft = new SettingPicker(BLOCKS, List.of(MISSING), List.of(
                new RegistryEntry("minecraft:oak_planks", "Oak Planks", "minecraft:oak_planks"),
                new RegistryEntry("modded:colored_stone", "Blue Stone", "modded:colored_stone")));
        check(draft.results().getFirst().missing() && draft.selected(MISSING), "missing entry visible and selected");
        draft.search("OAK PLA");
        check(draft.results().size() == 1 && draft.results().getFirst().id().equals("minecraft:oak_planks"), "name search");
        draft.search("modded:");
        check(draft.results().size() == 1 && draft.toggle(draft.results().getFirst()), "modded ID search and toggle");
        check(draft.value().equals(List.of(MISSING, "modded:colored_stone")), "draft retains missing ID");

        List<String> diagnostics = new ArrayList<>();
        CoreConfig config = new CoreConfig(directory, diagnostics::add);
        persist(config, ITEM, MISSING);
        persist(config, BLOCKS, draft.value());
        persist(config, FILTER, filter);
        persist(config, RANGE, new NumericRange(2.5, 9.75));
        persist(config, HOTBAR, 8);
        persist(config, INVENTORY, 34);
        config.flush();

        CoreConfig loaded = new CoreConfig(directory, diagnostics::add);
        check(diagnostics.isEmpty(), "stored selector profile loads cleanly");
        check(read(loaded, ITEM).equals(MISSING) && read(loaded, BLOCKS).equals(draft.value()),
                "single and multiselect round-trip without substituting removed registry entries");
        check(read(loaded, FILTER).equals(filter) && read(loaded, RANGE).equals(new NumericRange(2.5, 9.75)),
                "structured settings round-trip");
        check(read(loaded, HOTBAR).equals(8) && read(loaded, INVENTORY).equals(34), "slot round-trip");
        rejected(() -> CoreConfig.decodeSetting(BLOCKS, JsonParser.parseString("[\"minecraft:stone\",\"minecraft:stone\"]")));
        rejected(() -> CoreConfig.decodeSetting(FILTER, JsonParser.parseString("{\"include\":[],\"exclude\":[[]]}")));

        Path invalid = directory.resolve("invalid.json");
        Files.writeString(invalid, """
                {"schema":1,"profile":{"modules":{"fixture_test:selectors":{"values":{
                  "blocks":["minecraft:stone",{"unauthorized":"nested"}]
                }}}}}
                """);
        rejected(() -> loaded.importProfile(invalid, "Invalid selector data"));
        check(read(loaded, BLOCKS).equals(draft.value()), "failed import preserves existing selections");
        System.out.println("KYVERO registry selectors, ranges, slots and persistence checks passed");
    }

    private static void persist(CoreConfig config, Setting<?> setting, Object value) {
        config.setSetting(MODULE, setting.id(), CoreConfig.encodeSetting(setting, value));
    }

    private static Object read(CoreConfig config, Setting<?> setting) {
        return CoreConfig.decodeSetting(setting, config.setting(MODULE, setting.id()));
    }

    private static void check(boolean passed, String description) {
        if (!passed) throw new AssertionError(description);
    }

    private static void rejected(Checked action) throws IOException {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Invalid selector data was accepted");
    }

    @FunctionalInterface
    private interface Checked {
        void run() throws IOException;
    }
}
