package dev.kyvero.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/** Icons are loaded only for visible cards, using texture IDs owned by the current menu. */
final class IconTextures {
    private static final int CAPACITY = 96;
    private final LinkedHashMap<String, Identifier> icons = new LinkedHashMap<>(128, .75f, true);
    private final LinkedHashMap<String, ItemStack> stacks = new LinkedHashMap<>(128, .75f, true);
    private ResourceManager resources;

    Identifier resolve(Minecraft client, String icon) {
        if (resources != client.getResourceManager()) {
            close(client);
            resources = client.getResourceManager();
        }
        Identifier previous = icons.get(icon);
        if (previous != null || icons.containsKey(icon)) return previous;
        Identifier resource = Identifier.tryParse(icon);
        Identifier loaded = null;
        if (resource != null && resources.getResource(resource).isPresent()) {
            Identifier location = Identifier.fromNamespaceAndPath("kyvero", "runtime/icon/"
                    + resource.getNamespace() + "/" + resource.getPath());
            try {
                client.getTextureManager().registerAndLoad(location, new SimpleTexture(resource));
                loaded = location;
            } catch (RuntimeException invalidTexture) {
                client.getTextureManager().release(location);
            }
        }
        icons.put(icon, loaded);
        if (icons.size() > CAPACITY) {
            Map.Entry<String, Identifier> eldest = icons.pollFirstEntry();
            if (eldest.getValue() != null) client.getTextureManager().release(eldest.getValue());
        }
        return loaded;
    }

    ItemStack item(String id) {
        ItemStack cached = stacks.get(id);
        if (cached != null) return cached;
        ItemStack loaded = resolveItem(id);
        if (stacks.size() >= CAPACITY) stacks.pollFirstEntry();
        stacks.put(id, loaded);
        return loaded;
    }

    private static ItemStack resolveItem(String id) {
        Identifier identifier = Identifier.tryParse(id);
        if (identifier == null || !BuiltInRegistries.ITEM.containsKey(identifier)) return ItemStack.EMPTY;
        try {
            return BuiltInRegistries.ITEM.getValue(identifier).getDefaultInstance();
        } catch (RuntimeException unavailable) {
            return ItemStack.EMPTY;
        }
    }

    void rememberUnavailable(String id) {
        stacks.put(id, ItemStack.EMPTY);
    }

    void close(Minecraft client) {
        for (Identifier name : icons.values()) if (name != null) client.getTextureManager().release(name);
        icons.clear();
        stacks.clear();
        resources = null;
    }
}
