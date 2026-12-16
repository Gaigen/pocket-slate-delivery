package com.gaigen.slatedelivery;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

public final class BoardPackets {
    private BoardPackets() {}

    public record Request(String json) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(DeliveryMod.id("board_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (buf, message) -> buf.writeUtf(message.json, 4096), buf -> new Request(buf.readUtf(4096)));
        @Override public Type<Request> type() { return TYPE; }
    }

    public record View(String json) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(DeliveryMod.id("board_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of(
                (buf, message) -> buf.writeUtf(message.json, 130000), buf -> new View(buf.readUtf(130000)));
        @Override public Type<View> type() { return TYPE; }
    }

    public record Inspection(int sequence, ItemStack item) implements CustomPacketPayload {
        public static final Type<Inspection> TYPE = new Type<>(DeliveryMod.id("board_inspection"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Inspection> CODEC = StreamCodec.of(
                (buf, message) -> {
                    buf.writeVarInt(message.sequence);
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, message.item);
                }, buf -> new Inspection(buf.readVarInt(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)));
        @Override public Type<Inspection> type() { return TYPE; }
    }
}
