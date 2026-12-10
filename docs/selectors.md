# Minecraft selector settings

KYVERO 0.1.1 uses typed setting factories for game registries, slots and closed numeric intervals. Register them alongside your other settings and read the value with `context.get(setting)`. The setting dialog handles selection, search, validation and profile storage.

```java
import dev.kyvero.api.Label;
import dev.kyvero.api.NumericRange;
import dev.kyvero.api.RegistryFilter;
import dev.kyvero.api.RegistryKind;
import dev.kyvero.api.Setting;
import java.util.List;

final class ExampleSettings {
    static final Setting<String> TOOL = Setting.item(
            "tool", Label.of("Preferred tool", "Bevorzugtes Werkzeug"), "minecraft:diamond_pickaxe");

    static final Setting<List<String>> BLOCKS = Setting.blocks(
            "blocks", Label.of("Target blocks", "Zielblöcke"), List.of("minecraft:stone"));

    static final Setting<String> CREATURE = Setting.entity(
            "creature", Label.of("Creature", "Kreatur"), "minecraft:pig");

    static final Setting<Integer> HOTBAR = Setting.hotbarSlot(
            "hotbar", Label.of("Hotbar slot", "Schnellleistenplatz"), 0);

    static final Setting<RegistryFilter> RULES = Setting.registryFilter(
            "rules", Label.of("Block rules", "Blockregeln"), RegistryKind.BLOCK,
            new RegistryFilter(List.of(), List.of("minecraft:air")));

    static final Setting<NumericRange> DISTANCE = Setting.range(
            "distance", Label.of("Distance", "Entfernung"), new NumericRange(4, 16), 0, 64, 1);
}
```

| Setting | Stored value | Rules |
|---|---|---|
| `item`, `block`, `entity`, `registryId` | `String` | Full namespaced ID. An empty string represents no selection. |
| `items`, `blocks`, `entities`, `registryIds` | `List<String>` | Ordered unique IDs, up to 128 per selection. |
| `registryFilter` | `RegistryFilter` | Two ordered lists of up to 128 IDs each. An empty include list allows every ID. An explicit exclusion takes precedence. Call `accepts(id)` to check the rule. |
| `hotbarSlot`, `inventorySlot` | `Integer` | Zero-based indexes 0–8 and 0–35. The inventory includes the hotbar and excludes armor and offhand. The picker shows one-based labels. |
| `range` | `NumericRange` | Finite endpoints within the bounds declared by the factory. The step controls the picker buttons. Direct entry can use finer resolution. |

Use the full ID from the relevant registry even for vanilla items. Modded entries are discovered in the same registries. The picker searches names and IDs, loads item icons for visible rows and displays a placeholder if an icon cannot be rendered. Player inventory icons appear when a player is available. The selector still works at the title screen.

Registry availability can change because a mod is added or removed. Well-formed missing IDs stay in the setting and appear as missing entries when you reopen the picker. Add-ons can treat missing choices as unresolved and decide how their feature behaves. No registry lookup is performed by `Setting.valid`, so library code can also validate and read settings away from game startup.

In profile JSON, ID lists are arrays of strings. Filters use `{"include":[...],"exclude":[...]}` and ranges use `{"minimum":4,"maximum":16}`. Earlier primitive settings keep their format, and config files reject malformed structured values before adding the imported profile. The bundled Preset exposes all selector variants in its **Minecraft selectors** group.
