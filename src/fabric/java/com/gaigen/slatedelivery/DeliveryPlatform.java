package com.gaigen.slatedelivery;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public final class DeliveryPlatform implements ModInitializer {
    private static AttachmentType<DeliveryProgress> progressType;

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.ITEM, DeliveryMod.id("parcel"), DeliveryMod.createParcelItem());
        progressType = AttachmentRegistry.<DeliveryProgress>builder().persistent(DeliveryProgress.CODEC)
                .copyOnDeath().buildAndRegister(DeliveryMod.id("progress"));

        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) ->
                DeliveryMod.registerCommands(dispatcher, context));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> DeliveryBoard.onJoin(handler.player));

        PayloadTypeRegistry.playC2S().register(DeliveryPackets.Request.TYPE, DeliveryPackets.Request.CODEC);
        PayloadTypeRegistry.playC2S().register(BoardPackets.Request.TYPE, BoardPackets.Request.CODEC);
        PayloadTypeRegistry.playS2C().register(DeliveryPackets.View.TYPE, DeliveryPackets.View.CODEC);
        PayloadTypeRegistry.playS2C().register(BoardPackets.View.TYPE, BoardPackets.View.CODEC);
        PayloadTypeRegistry.playS2C().register(BoardPackets.Inspection.TYPE, BoardPackets.Inspection.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DeliveryPackets.Request.TYPE, (packet, context) ->
                DeliveryMod.receive(context.player(), packet));
        ServerPlayNetworking.registerGlobalReceiver(BoardPackets.Request.TYPE, (packet, context) ->
                DeliveryBoard.receive(context.player(), packet));
    }

    static DeliveryProgress progress(ServerPlayer player) { return player.getAttached(progressType); }

    static void setProgress(ServerPlayer player, DeliveryProgress progress) { player.setAttached(progressType, progress); }

    static boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return ServerPlayNetworking.canSend(player, type);
    }

    static void send(ServerPlayer player, CustomPacketPayload packet) { ServerPlayNetworking.send(player, packet); }
}
