package com.gaigen.slatedelivery;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

public final class CoinInventory {
    public static final String RECEIPT_TAG = "SlateDeliveryCoinMove";

    public interface Receipt {
        UUID slateDelivery$coinMove();
        void slateDelivery$setCoinMove(UUID value);
    }

    private CoinInventory() {}

    static String commit(ServerPlayer player, UUID move, BooleanSupplier mutate) {
        var inventory = player.getInventory();
        var previous = new ArrayList<ItemStack>(inventory.getContainerSize());
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) previous.add(inventory.getItem(slot).copy());
        var receipt = (Receipt) player;
        var oldReceipt = receipt.slateDelivery$coinMove();
        try {
            if (!mutate.getAsBoolean()) {
                restore(inventory, previous);
                return "missing_items";
            }
            receipt.slateDelivery$setCoinMove(move);
            savePlayer(player);
            return "";
        } catch (IOException | RuntimeException failure) {
            restore(inventory, previous);
            receipt.slateDelivery$setCoinMove(oldReceipt);
            LoggerFactory.getLogger(DeliveryMod.ID).warn("Could not save an inventory for marketplace operation {}", move, failure);
            return "bank_unavailable";
        }
    }

    private static void restore(net.minecraft.world.entity.player.Inventory inventory, ArrayList<ItemStack> previous) {
        for (int slot = 0; slot < previous.size(); slot++) inventory.setItem(slot, previous.get(slot));
    }

    static Boolean committed(MinecraftServer server, PlayerOrders.CoinMove move) {
        return committed(server, move.player(), move.id());
    }

    static Boolean committed(MinecraftServer server, UUID player, UUID receipt) {
        try {
            var file = dataFile(server, player);
            if (Files.notExists(file)) return false;
            var data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            return data.hasUUID(RECEIPT_TAG) && receipt.equals(data.getUUID(RECEIPT_TAG));
        } catch (IOException | RuntimeException failure) {
            LoggerFactory.getLogger(DeliveryMod.ID).warn("Could not read the receipt for marketplace operation {}", receipt, failure);
            return null;
        }
    }

    private static Path dataFile(MinecraftServer server, UUID player) {
        return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player + ".dat");
    }

    private static void savePlayer(ServerPlayer player) throws IOException {
        var path = dataFile(player.server, player.getUUID());
        var data = player.saveWithoutId(new CompoundTag());
        var folder = Files.createDirectories(path.getParent());
        var temporary = Files.createTempFile(folder, "slate-delivery-inventory-", ".tmp");
        try {
            NbtIo.writeCompressed(data, temporary);
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException failure) {
            try { Files.deleteIfExists(temporary); }
            catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }
}
