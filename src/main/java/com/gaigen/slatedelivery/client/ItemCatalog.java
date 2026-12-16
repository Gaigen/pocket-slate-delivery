package com.gaigen.slatedelivery.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Localized registry and inventory rows for the item chooser. */
final class ItemCatalog {
    private static final int PAGE_SIZE = 18;
    private static final int MAX_ICON_BYTES = 16_384;
    private final Map<ResourceLocation, String> icons = new HashMap<>();
    private final Map<String, String> modNames = new HashMap<>();

    JsonObject browse(Minecraft client, JsonObject request, JsonArray inventory) {
        String term = normalized(request.get("term").getAsString());
        if (term.length() > 80) term = term.substring(0, 80);
        boolean modded = request.get("modded").getAsBoolean();
        boolean owned = request.get("inventory").getAsBoolean();
        int page = Math.max(0, Math.min(1_000_000, request.get("page").getAsInt()));
        var matches = new ArrayList<Entry>();
        if (owned) {
            for (var value : inventory) {
                var row = value.getAsJsonObject();
                var id = ResourceLocation.parse(row.get("item").getAsString());
                collect(matches, id, row.get("name").getAsString(), row, term, modded);
            }
        } else {
            for (var item : BuiltInRegistries.ITEM) {
                var id = BuiltInRegistries.ITEM.getKey(item);
                var stack = item.getDefaultInstance();
                if (stack.isEmpty() || id.toString().equals("slate_delivery:parcel") || id.toString().equals("retroconsole_media:phone")) continue;
                if (client.level != null && !stack.isItemEnabled(client.level.enabledFeatures())) continue;
                collect(matches, id, Component.translatable(item.getDescriptionId()).getString(), null, term, modded);
            }
        }
        matches.sort(Comparator.comparingInt(Entry::rank).thenComparing(entry -> normalized(entry.label())).thenComparing(Entry::id));
        int start = Math.min(matches.size(), page * PAGE_SIZE);
        int end = Math.min(matches.size(), start + PAGE_SIZE);
        var rows = new JsonArray();
        for (var entry : matches.subList(start, end)) rows.add(describe(client, entry));
        var result = new JsonObject();
        result.add("rows", rows);
        result.addProperty("page", page);
        result.addProperty("pages", Math.max(1, (matches.size() + PAGE_SIZE - 1) / PAGE_SIZE));
        return result;
    }

    private void collect(ArrayList<Entry> matches, ResourceLocation id, String label, JsonObject inventory,
                         String term, boolean modded) {
        if (modded && id.getNamespace().equals("minecraft")) return;
        String mod = modNames.computeIfAbsent(id.getNamespace(), DeliveryClientPlatform::modName);
        String name = normalized(label);
        if (!term.isEmpty() && !name.contains(term) && !id.toString().contains(term) && !normalized(mod).contains(term)) return;
        int rank = name.equals(term) ? 0 : name.startsWith(term) ? 1 : 2;
        matches.add(new Entry(id, label, mod, inventory, rank));
    }

    private JsonObject describe(Minecraft client, Entry entry) {
        var row = entry.inventory == null ? new JsonObject() : entry.inventory.deepCopy();
        row.addProperty("item", entry.id.toString());
        row.addProperty("name", entry.label);
        row.addProperty("mod", entry.mod);
        row.addProperty("modded", !entry.id.getNamespace().equals("minecraft"));
        var stack = BuiltInRegistries.ITEM.get(entry.id).getDefaultInstance();
        if (entry.inventory != null && client.player != null) {
            var actual = client.player.getInventory().getItem(entry.inventory.get("slot").getAsInt());
            if (BuiltInRegistries.ITEM.getKey(actual.getItem()).equals(entry.id)) stack = actual;
        }
        row.addProperty("max", stack.getMaxStackSize());
        String icon = thumbnail(client, stack);
        if (!icon.isEmpty()) row.addProperty("icon", icon);
        return row;
    }

    String thumbnail(Minecraft client, ItemStack stack) {
        try {
            var model = client.getItemRenderer().getModel(stack, client.level, client.player, 0);
            var texture = model.getParticleIcon().contents().name();
            return icons.computeIfAbsent(texture, name -> icon(client, name));
        } catch (RuntimeException ignored) {
            // Some models have no usable icon. The item is still selectable by name.
            return "";
        }
    }

    private static String icon(Minecraft client, ResourceLocation sprite) {
        if (sprite.getPath().equals("missingno")) return "";
        var texture = sprite.withPath(path -> "textures/" + path + ".png");
        var resource = client.getResourceManager().getResource(texture);
        if (resource.isEmpty()) return "";
        try (var stream = resource.get().open()) {
            byte[] data = stream.readNBytes(MAX_ICON_BYTES + 1);
            return data.length <= MAX_ICON_BYTES ? "data:image/png;base64," + Base64.getEncoder().encodeToString(data) : "";
        } catch (IOException ignored) {
            return "";
        }
    }

    private static String normalized(String text) { return text.strip().toLowerCase(Locale.ROOT); }

    private record Entry(ResourceLocation id, String label, String mod, JsonObject inventory, int rank) {}
}
