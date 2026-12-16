package com.gaigen.slatedelivery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

public record DeliveryRoute(GlobalPos pickup, GlobalPos dropoff, ItemStack reward) {
    static final Codec<DeliveryRoute> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.fieldOf("pickup").forGetter(DeliveryRoute::pickup),
            GlobalPos.CODEC.fieldOf("dropoff").forGetter(DeliveryRoute::dropoff),
            ItemStack.STRICT_CODEC.fieldOf("reward").forGetter(DeliveryRoute::reward)
    ).apply(instance, DeliveryRoute::new));

    static final StreamCodec<RegistryFriendlyByteBuf, DeliveryRoute> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, DeliveryRoute::pickup,
            GlobalPos.STREAM_CODEC, DeliveryRoute::dropoff,
            ItemStack.STREAM_CODEC, DeliveryRoute::reward,
            DeliveryRoute::new
    );
}
