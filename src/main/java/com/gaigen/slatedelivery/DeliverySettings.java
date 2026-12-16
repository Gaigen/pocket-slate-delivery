package com.gaigen.slatedelivery;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

final class DeliverySettings extends SavedData {
    private static final Factory<DeliverySettings> FACTORY =
            new Factory<>(DeliverySettings::new, DeliverySettings::load, null);

    private GlobalPos pickup;
    private GlobalPos dropoff;
    private ItemStack reward = new ItemStack(Items.EMERALD, 3);

    static DeliverySettings get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DeliveryMod.ID);
    }

    DeliveryRoute route() {
        return pickup == null || dropoff == null ? null : new DeliveryRoute(pickup, dropoff, reward.copy());
    }

    boolean setStop(boolean isPickup, GlobalPos stop) {
        if (stop.equals(isPickup ? dropoff : pickup)) return false;
        if (isPickup) pickup = stop;
        else dropoff = stop;
        setDirty();
        return true;
    }

    void setReward(ItemStack stack) {
        reward = stack.copy();
        setDirty();
    }

    private static DeliverySettings load(CompoundTag tag, HolderLookup.Provider registries) {
        var settings = new DeliverySettings();
        settings.pickup = GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.getCompound("pickup")).result().orElse(null);
        settings.dropoff = GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.getCompound("dropoff")).result().orElse(null);
        var savedReward = ItemStack.parseOptional(registries, tag.getCompound("reward"));
        if (!savedReward.isEmpty()) settings.reward = savedReward;
        return settings;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (pickup != null) tag.put("pickup", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, pickup).getOrThrow());
        if (dropoff != null) tag.put("dropoff", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, dropoff).getOrThrow());
        tag.put("reward", reward.save(registries));
        return tag;
    }
}
