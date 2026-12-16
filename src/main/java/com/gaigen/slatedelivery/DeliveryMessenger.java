package com.gaigen.slatedelivery;

import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.slf4j.LoggerFactory;

/** Optional server-side bridge to Messenger's account directory. */
final class DeliveryMessenger {
    private static final Method LOOKUP = lookup();

    private DeliveryMessenger() {}

    static int number(MinecraftServer server, UUID player) {
        if (LOOKUP == null) return 0;
        try {
            return (int) LOOKUP.invoke(null, server, player);
        } catch (ReflectiveOperationException failure) {
            LoggerFactory.getLogger(DeliveryMod.ID).debug("Could not look up the listing author's Messenger number", failure);
            return 0;
        }
    }

    private static Method lookup() {
        try {
            var directory = Class.forName("com.gaigen.slatemessenger.MessengerDirectory", false,
                    DeliveryMessenger.class.getClassLoader());
            return directory.getMethod("registeredNumber", MinecraftServer.class, UUID.class);
        } catch (ClassNotFoundException | NoSuchMethodException absent) {
            return null;
        }
    }
}
