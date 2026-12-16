package com.gaigen.slatedelivery;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class DeliveryPackets {
    private DeliveryPackets() {}

    public enum Action { VIEW, ACCEPT, PICK_UP, DELIVER }
    public enum Stage { UNAVAILABLE, AVAILABLE, PICKUP, DROPOFF, RECOVER, COMPLETE }
    public enum Feedback { NONE, STALE, TOO_FAR, INVENTORY_FULL, HOLD_PHONE }

    public record Request(Action action) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(DeliveryMod.id("request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (buf, request) -> buf.writeEnum(request.action), buf -> new Request(buf.readEnum(Action.class))
        );

        @Override public Type<Request> type() { return TYPE; }
    }

    public record View(Stage stage, DeliveryRoute route, boolean ready, Feedback feedback) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(DeliveryMod.id("view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.ofMember(View::write, View::read);

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeEnum(stage);
            buf.writeBoolean(route != null);
            if (route != null) DeliveryRoute.STREAM_CODEC.encode(buf, route);
            buf.writeBoolean(ready);
            buf.writeEnum(feedback);
        }

        private static View read(RegistryFriendlyByteBuf buf) {
            Stage stage = buf.readEnum(Stage.class);
            DeliveryRoute route = buf.readBoolean() ? DeliveryRoute.STREAM_CODEC.decode(buf) : null;
            return new View(stage, route, buf.readBoolean(), buf.readEnum(Feedback.class));
        }

        @Override public Type<View> type() { return TYPE; }
    }
}
