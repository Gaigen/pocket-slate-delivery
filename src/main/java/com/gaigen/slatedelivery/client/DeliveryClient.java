package com.gaigen.slatedelivery.client;

import com.gaigen.slatedelivery.BoardPackets;
import com.gaigen.slatedelivery.DeliveryPackets.Action;
import com.gaigen.slatedelivery.DeliveryPackets.Request;
import com.gaigen.slatedelivery.DeliveryPackets.View;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class DeliveryClient {
    interface Receiver {
        void update(View view);
    }

    private DeliveryClient() {}

    static void receive(CustomPacketPayload packet) {
        var client = Minecraft.getInstance();
        switch (packet) {
            case View view -> {
                if (client.screen instanceof Receiver screen) screen.update(view);
                else LauncherDelivery.update(client.screen, view);
            }
            case BoardPackets.View view -> LauncherDelivery.updateBoard(client.screen, view.json());
            case BoardPackets.Inspection inspection -> LauncherDelivery.updateInspection(client, inspection);
            default -> {}
        }
    }

    static boolean boardAvailable() { return DeliveryClientPlatform.canSend(BoardPackets.Request.TYPE); }

    static boolean board(String json) {
        if (!boardAvailable() || json.length() > 4096) return false;
        DeliveryClientPlatform.send(new BoardPackets.Request(json));
        return true;
    }

    static boolean request(Action action) {
        if (!DeliveryClientPlatform.canSend(Request.TYPE)) return false;
        DeliveryClientPlatform.send(new Request(action));
        return true;
    }
}
