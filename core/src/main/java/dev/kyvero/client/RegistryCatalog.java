package dev.kyvero.client;

import dev.kyvero.api.RegistryKind;
import dev.kyvero.core.ui.RegistryEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Builds immutable client-thread snapshots of the real, including modded, registries. */
final class RegistryCatalog {
    private RegistryCatalog() {}

    static List<RegistryEntry> entries(Minecraft client, RegistryKind kind, boolean german) {
        String locale = german ? "de_de" : "en_us";
        Map<String, String> translations = locale.equals(client.getLanguageManager().getSelected())
                ? Map.of() : translations(client, locale);
        return switch (kind) {
            case ITEM -> BuiltInRegistries.ITEM.keySet().stream().map(id -> {
                Item item = BuiltInRegistries.ITEM.getValue(id);
                return entry(id, item.getDescriptionId(), itemId(item), translations);
            }).toList();
            case BLOCK -> BuiltInRegistries.BLOCK.keySet().stream().map(id -> {
                var block = BuiltInRegistries.BLOCK.getValue(id);
                return entry(id, block.getDescriptionId(), itemId(block.asItem()), translations);
            }).toList();
            case ENTITY -> BuiltInRegistries.ENTITY_TYPE.keySet().stream().map(id -> {
                var entity = BuiltInRegistries.ENTITY_TYPE.getValue(id);
                return entry(id, entity.getDescriptionId(), "", translations);
            }).toList();
        };
    }

    static String inventoryItem(Minecraft client, int index) {
        if (client.player == null) return "";
        var stack = client.player.getInventory().getItem(index);
        return stack.isEmpty() ? "" : itemId(stack.getItem());
    }

    private static String itemId(Item item) {
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        return item == Items.AIR || key == null ? "" : key.toString();
    }

    private static RegistryEntry entry(Identifier id, String translation, String icon, Map<String, String> translations) {
        String label = translations.get(translation);
        if (label == null) label = I18n.get(translation);
        if (label.equals(translation)) {
            String path = id.getPath().replace('_', ' ').replace('/', ' ');
            label = path.isEmpty() ? id.toString() : Character.toUpperCase(path.charAt(0)) + path.substring(1);
        }
        return new RegistryEntry(id.toString(), label, icon);
    }

    private static Map<String, String> translations(Minecraft client, String locale) {
        Map<String, String> values = new HashMap<>();
        var resources = client.getResourceManager();
        addLanguageStack(client, "minecraft", locale, values);
        resources.getNamespaces().stream().filter(namespace -> !namespace.equals("minecraft")).sorted()
                .forEach(namespace -> addLanguageStack(client, namespace, locale, values));
        return values;
    }

    private static void addLanguageStack(Minecraft client, String namespace, String locale, Map<String, String> values) {
        var location = Identifier.fromNamespaceAndPath(namespace, "lang/" + locale + ".json");
        for (var resource : client.getResourceManager().getResourceStack(location)) {
            try (var source = resource.open()) {
                Language.loadFromJson(source, values::put);
            } catch (IOException | RuntimeException ignored) {
                // Other resource packs and the live language remain usable when one translation file is invalid.
            }
        }
    }
}
