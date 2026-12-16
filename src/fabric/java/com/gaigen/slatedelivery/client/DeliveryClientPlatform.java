package com.gaigen.slatedelivery.client;

import com.gaigen.slatedelivery.BoardPackets;
import com.gaigen.slatedelivery.DeliveryPackets;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class DeliveryClientPlatform implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(DeliveryPackets.View.TYPE, (packet, context) -> DeliveryClient.receive(packet));
        ClientPlayNetworking.registerGlobalReceiver(BoardPackets.View.TYPE, (packet, context) -> DeliveryClient.receive(packet));
        ClientPlayNetworking.registerGlobalReceiver(BoardPackets.Inspection.TYPE, (packet, context) -> DeliveryClient.receive(packet));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof LauncherDelivery.Surface) {
                ScreenKeyboardEvents.allowKeyPress(screen).register((current, key, scan, mods) ->
                        LauncherDelivery.allowKey(current, key));
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(LauncherDelivery::tick);
    }

    static boolean canSend(CustomPacketPayload.Type<?> type) { return ClientPlayNetworking.canSend(type); }

    static void send(CustomPacketPayload packet) { ClientPlayNetworking.send(packet); }

    static String modName(String namespace) {
        return FabricLoader.getInstance().getModContainer(namespace).map(container -> container.getMetadata().getName())
                .orElse(namespace.equals("minecraft") ? "Minecraft" : namespace);
    }
}
