package com.gaigen.slatedelivery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.Optional;
import java.util.UUID;

record DeliveryProgress(DeliveryRoute route, Optional<UUID> parcel, boolean completed) {
    static final Codec<DeliveryProgress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            DeliveryRoute.CODEC.fieldOf("route").forGetter(DeliveryProgress::route),
            UUIDUtil.CODEC.optionalFieldOf("parcel").forGetter(DeliveryProgress::parcel),
            Codec.BOOL.optionalFieldOf("completed", false).forGetter(DeliveryProgress::completed)
    ).apply(instance, DeliveryProgress::new));

    static DeliveryProgress accepted(DeliveryRoute route) {
        return new DeliveryProgress(route, Optional.empty(), false);
    }

    DeliveryProgress carrying(UUID token) {
        return new DeliveryProgress(route, Optional.of(token), false);
    }

    DeliveryProgress finish() {
        return new DeliveryProgress(route, Optional.empty(), true);
    }
}
