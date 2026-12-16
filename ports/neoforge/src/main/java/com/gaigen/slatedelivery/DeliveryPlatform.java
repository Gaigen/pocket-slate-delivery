package com.gaigen.slatedelivery;

import com.gaigen.slatedelivery.client.DeliveryClientPlatform;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(DeliveryMod.ID)
public final class DeliveryPlatform {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, DeliveryMod.ID);
    private static final Supplier<AttachmentType<Optional<DeliveryProgress>>> PROGRESS = ATTACHMENTS.register("progress",
            () -> AttachmentType.<Optional<DeliveryProgress>>builder(Optional::empty)
                    .serialize(DeliveryProgress.CODEC.xmap(Optional::of, Optional::orElseThrow), Optional::isPresent)
                    .copyOnDeath().build());
    private static Consumer<CustomPacketPayload> clientReceiver = packet -> {};

    public DeliveryPlatform(IEventBus modBus) {
        var items = DeferredRegister.create(Registries.ITEM, DeliveryMod.ID);
        items.register("parcel", DeliveryMod::createParcelItem);
        items.register(modBus);
        ATTACHMENTS.register(modBus);

        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                DeliveryMod.registerCommands(event.getDispatcher(), event.getBuildContext()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) DeliveryBoard.onJoin(player);
        });
        modBus.addListener(DeliveryPlatform::registerPayloads);
        if (FMLEnvironment.dist == Dist.CLIENT) DeliveryClientPlatform.init(modBus);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(DeliveryPackets.Request.TYPE, DeliveryPackets.Request.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) DeliveryMod.receive(player, packet);
        });
        registrar.playToServer(BoardPackets.Request.TYPE, BoardPackets.Request.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) DeliveryBoard.receive(player, packet);
        });
        registrar.playToClient(DeliveryPackets.View.TYPE, DeliveryPackets.View.CODEC,
                (packet, context) -> clientReceiver.accept(packet));
        registrar.playToClient(BoardPackets.View.TYPE, BoardPackets.View.CODEC,
                (packet, context) -> clientReceiver.accept(packet));
        registrar.playToClient(BoardPackets.Inspection.TYPE, BoardPackets.Inspection.CODEC,
                (packet, context) -> clientReceiver.accept(packet));
    }

    public static void receiveOnClient(Consumer<CustomPacketPayload> receiver) { clientReceiver = receiver; }

    static DeliveryProgress progress(ServerPlayer player) {
        var progress = player.getExistingDataOrNull(PROGRESS);
        return progress == null ? null : progress.orElse(null);
    }

    static void setProgress(ServerPlayer player, DeliveryProgress progress) { player.setData(PROGRESS, Optional.of(progress)); }

    static boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return NetworkRegistry.hasChannel(player.connection, type.id());
    }

    static void send(ServerPlayer player, CustomPacketPayload packet) { player.connection.send(packet); }
}
