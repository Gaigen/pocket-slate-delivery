package com.gaigen.slatedelivery;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static com.gaigen.slatedelivery.DeliveryBoard.require;
import static com.gaigen.slatedelivery.PlayerOrders.*;

final class DeliveryPickups {
    private DeliveryPickups() {}

    static String collect(PlayerOrders store, ServerPlayer player, UUID id) {
        var claim = store.claims.stream().filter(entry -> entry.id().equals(id) && entry.recipient().equals(player.getUUID()))
                .findFirst().orElse(null);
        require(claim != null, "gone");
        require(!store.movingItems(player.getUUID()), "pickup_unavailable");
        var inventory = player.getInventory();
        int quantity = fits(inventory, claim);
        require(quantity > 0, "inventory_full");
        var pickup = new Pickup(UUID.randomUUID(), quantity);
        var pending = claim.withPickup(pickup);
        update(store, claim, pending);
        if (!store.saveCoinOrders(player.server)) {
            update(store, pending, claim);
            return "pickup_unavailable";
        }
        var status = CoinInventory.commit(player, pickup.receipt(), () -> give(inventory, claim.item(), quantity));
        if (!status.isEmpty()) {
            update(store, pending, claim);
            return "pickup_unavailable";
        }
        complete(store, pending, quantity);
        return quantity == claim.amount() ? "claim" : "claim_partial";
    }

    static int fits(Inventory inventory, Claim claim) {
        var item = claim.item();
        int limit = stackLimit(inventory, item);
        int space = 0;
        for (int slot = 0; slot < DeliveryBoard.CARRY_SLOTS && space < claim.amount(); slot++) {
            var stack = inventory.getItem(slot);
            if (stack.isEmpty()) space += limit;
            else if (limit > 1 && ItemStack.isSameItemSameComponents(stack, item)) space += Math.max(0, limit - stack.getCount());
        }
        return Math.min(space, claim.amount());
    }

    private static boolean give(Inventory inventory, ItemStack item, int quantity) {
        int limit = stackLimit(inventory, item);
        for (int left = quantity; left > 0;) {
            int amount = Math.min(left, limit);
            var transfer = item.copyWithCount(amount);
            inventory.add(transfer);
            if (!transfer.isEmpty()) return false;
            left -= amount;
        }
        return true;
    }

    private static int stackLimit(Inventory inventory, ItemStack item) {
        return item.isStackable() ? Math.min(item.getMaxStackSize(), inventory.getMaxStackSize()) : 1;
    }

    static void recover(PlayerOrders store, MinecraftServer server) {
        for (int index = store.claims.size() - 1; index >= 0; index--) {
            var claim = store.claims.get(index);
            var pickup = claim.pickup().orElse(null);
            if (pickup == null) continue;
            var committed = CoinInventory.committed(server, claim.recipient(), pickup.receipt());
            if (Boolean.TRUE.equals(committed)) complete(store, claim, pickup.quantity());
            else if (Boolean.FALSE.equals(committed)) update(store, claim, claim.withPickup(null));
        }
    }

    private static void complete(PlayerOrders store, Claim pending, int quantity) {
        int remaining = pending.amount() - quantity;
        if (remaining > 0) update(store, pending, pending.withRemaining(remaining));
        else {
            store.claims.remove(pending);
            store.setDirty();
        }
    }

    private static void update(PlayerOrders store, Claim old, Claim updated) {
        store.claims.set(store.claims.indexOf(old), updated);
        store.setDirty();
    }
}
