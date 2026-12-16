package com.gaigen.slatedelivery;

import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.slf4j.LoggerFactory;

/** Optional server-side bridge to Bank. */
final class DeliveryBank {
    private static final Api BANK = findBank();
    private static final Method RECEIPT = findReceipt();

    private DeliveryBank() {}

    static boolean available() { return BANK != null; }

    static boolean hasAccount(MinecraftServer server, UUID player) {
        return BANK != null && Boolean.TRUE.equals(invoke(BANK.hasAccount(), server, player));
    }

    static UUID buyer(MinecraftServer server, UUID listing) {
        return BANK == null ? null : (UUID) invoke(BANK.buyer(), server, listing);
    }

    static String name(MinecraftServer server, UUID player) {
        return BANK == null ? "" : (String) invoke(BANK.name(), server, player);
    }

    static UUID receipt(MinecraftServer server, UUID event) {
        return RECEIPT == null ? null : (UUID) invoke(RECEIPT, server, event);
    }

    private static Method findReceipt() {
        if (BANK == null) return null;
        try {
            return BANK.hasAccount().getDeclaringClass().getMethod("receipt", MinecraftServer.class, UUID.class);
        } catch (NoSuchMethodException absent) {
            return null;
        }
    }

    static String settle(MinecraftServer server, UUID listing, UUID buyer, UUID seller, long price, String note) {
        if (BANK == null) return "bank_unavailable";
        return status(BANK.settle(), server, listing, buyer, seller, price, note);
    }

    static boolean canReceive(MinecraftServer server, UUID player, long amount) {
        return BANK != null && Boolean.TRUE.equals(invoke(BANK.canReceive(), server, player, amount));
    }

    static String escrowState(MinecraftServer server, UUID listing) {
        return BANK == null ? "bank_unavailable" : status(BANK.escrowState(), server, listing);
    }

    static UUID escrowRecipient(MinecraftServer server, UUID listing) {
        return BANK == null ? null : (UUID) invoke(BANK.escrowRecipient(), server, listing);
    }

    static String reserve(MinecraftServer server, UUID listing, UUID payer, long price, String note) {
        return BANK == null ? "bank_unavailable" : status(BANK.reserve(), server, listing, payer, price, note);
    }

    static String reserveUnits(MinecraftServer server, UUID listing, UUID payer, long price, String note) {
        return BANK == null ? "bank_unavailable" : status(BANK.reserveUnits(), server, listing, payer, price, note);
    }

    static boolean canReceiveUnits(MinecraftServer server, UUID player, long amount) {
        return BANK != null && Boolean.TRUE.equals(invoke(BANK.canReceiveUnits(), server, player, amount));
    }

    static String payPart(MinecraftServer server, UUID listing, UUID operation, UUID recipient, long amount) {
        return BANK == null ? "bank_unavailable" : status(BANK.payPart(), server, listing, operation, recipient, amount);
    }

    static String buyPart(MinecraftServer server, UUID listing, UUID operation, UUID buyer, UUID seller, long amount, String note) {
        return BANK == null ? "bank_unavailable" : status(BANK.buyPart(), server, listing, operation, buyer, seller, amount, note);
    }

    static boolean partPaid(MinecraftServer server, UUID listing, UUID operation, UUID recipient, long amount) {
        return BANK != null && Boolean.TRUE.equals(invoke(BANK.partPaid(), server, listing, operation, recipient, amount));
    }

    static boolean partSeen(MinecraftServer server, UUID operation) {
        return BANK != null && Boolean.TRUE.equals(invoke(BANK.partSeen(), server, operation));
    }

    static String finish(MinecraftServer server, UUID listing, UUID recipient) {
        return BANK == null ? "bank_unavailable" : status(BANK.finish(), server, listing, recipient);
    }

    private static String status(Method method, Object... args) {
        var result = invoke(method, args);
        return result instanceof String status ? status : "bank_unavailable";
    }

    private static Object invoke(Method method, Object... args) {
        try {
            return method.invoke(null, args);
        } catch (ReflectiveOperationException failure) {
            LoggerFactory.getLogger(DeliveryMod.ID).warn("Bank marketplace call failed", failure);
            return null;
        }
    }

    private static Api findBank() {
        try {
            var bank = Class.forName("com.gaigen.slatebank.BankMarketplace", false, DeliveryBank.class.getClassLoader());
            return new Api(bank.getMethod("hasAccount", MinecraftServer.class, UUID.class),
                    bank.getMethod("buyer", MinecraftServer.class, UUID.class),
                    bank.getMethod("playerName", MinecraftServer.class, UUID.class),
                    bank.getMethod("settle", MinecraftServer.class, UUID.class, UUID.class, UUID.class, long.class, String.class),
                    bank.getMethod("canReceive", MinecraftServer.class, UUID.class, long.class),
                    bank.getMethod("escrowState", MinecraftServer.class, UUID.class),
                    bank.getMethod("escrowRecipient", MinecraftServer.class, UUID.class),
                    bank.getMethod("reserve", MinecraftServer.class, UUID.class, UUID.class, long.class, String.class),
                    bank.getMethod("finish", MinecraftServer.class, UUID.class, UUID.class),
                    bank.getMethod("reserveUnits", MinecraftServer.class, UUID.class, UUID.class, long.class, String.class),
                    bank.getMethod("canReceiveUnits", MinecraftServer.class, UUID.class, long.class),
                    bank.getMethod("payPart", MinecraftServer.class, UUID.class, UUID.class, UUID.class, long.class),
                    bank.getMethod("partPaid", MinecraftServer.class, UUID.class, UUID.class, UUID.class, long.class),
                    bank.getMethod("partSeen", MinecraftServer.class, UUID.class),
                    bank.getMethod("buyPart", MinecraftServer.class, UUID.class, UUID.class, UUID.class, UUID.class, long.class, String.class));
        } catch (ClassNotFoundException | NoSuchMethodException absent) {
            return null;
        }
    }

    private record Api(Method hasAccount, Method buyer, Method name, Method settle, Method canReceive, Method escrowState,
                       Method escrowRecipient, Method reserve, Method finish, Method reserveUnits, Method canReceiveUnits,
                       Method payPart, Method partPaid, Method partSeen, Method buyPart) {}
}
