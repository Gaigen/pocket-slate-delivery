package com.gaigen.slatedelivery.client;

import com.gaigen.slatedelivery.DeliveryMod;
import com.gaigen.slatedelivery.DeliveryPlatform;
import com.retroconsolemedia.api.neoforge.RegisterPhoneModulesEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

public final class DeliveryClientPlatform {
    private DeliveryClientPlatform() {}

    public static void init(IEventBus modBus) {
        DeliveryPlatform.receiveOnClient(DeliveryClient::receive);
        modBus.addListener((RegisterPhoneModulesEvent event) -> event.register(DeliveryMod.ID, DeliveryApp::new));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> LauncherDelivery.tick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre event) -> {
            if (!LauncherDelivery.allowKey(event.getScreen(), event.getKeyCode())) event.setCanceled(true);
        });
    }

    static boolean canSend(CustomPacketPayload.Type<?> type) {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && NetworkRegistry.hasChannel(connection, type.id());
    }

    static void send(CustomPacketPayload packet) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) connection.send(packet);
    }

    static String modName(String namespace) {
        return ModList.get().getModContainerById(namespace).map(container -> container.getModInfo().getDisplayName())
                .orElse(namespace.equals("minecraft") ? "Minecraft" : namespace);
    }
}
