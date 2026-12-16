package com.gaigen.slatedelivery;

import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import static com.gaigen.slatedelivery.DeliveryBoard.require;
import static com.gaigen.slatedelivery.PlayerOrders.*;

final class DeliveryCoinOrders {
    private DeliveryCoinOrders() {}

    static void publish(PlayerOrders store, Order order, ServerPlayer player, int cargoSlot) {
        var id = order.id();
        CoinMove move = cargoSlot < 0 ? null : newMove(store, order, player, 0, UUID.randomUUID());
        store.orders.put(id, order);
        store.setDirty();
        if (!store.saveCoinOrders(player.server)) {
            discardDraft(store, id);
            require(false, "bank_unavailable");
        }
        var memo = order.note().isBlank() ? order.kind() == Kind.BUY ? "Buying listing" : "Courier reward" : order.note();
        var status = order.bulk().map(bulk -> DeliveryBank.reserveUnits(player.server, id, order.owner(), bulk.total() * bulk.unitPrice(), memo))
                .orElseGet(() -> DeliveryBank.reserve(player.server, id, order.owner(), order.coinPrice(), memo));
        if (!status.isEmpty()) {
            discardDraft(store, id);
            require(false, status);
        }
        if (move != null) {
            var result = CoinInventory.commit(player, move.id(),
                    () -> player.getInventory().removeItem(cargoSlot, order.goods().getCount()).getCount() == order.goods().getCount());
            if (!result.isEmpty()) {
                if (DeliveryBank.finish(player.server, id, null).isEmpty()) discardDraft(store, id);
                require(false, result);
            }
            clearMove(store, id);
        }
        store.publish(order);
    }

    static void publishSale(PlayerOrders store, Order order, ServerPlayer player) {
        int quantity = order.bulk().orElseThrow().total();
        require(DeliveryBoard.available(player.getInventory(), order.goods()) >= quantity, "missing_items");
        var move = newMove(store, order, player, quantity, UUID.randomUUID());
        store.orders.put(order.id(), order);
        if (!store.saveCoinOrders(player.server)) {
            discardDraft(store, order.id());
            require(false, "bank_unavailable");
        }
        var result = CoinInventory.commit(player, move.id(), () -> DeliveryBoard.take(player.getInventory(), order.goods(), quantity));
        if (!result.isEmpty()) {
            discardDraft(store, order.id());
            require(false, result);
        }
        clearMove(store, order.id());
        store.publish(order);
    }

    static void fulfillBuy(PlayerOrders store, Order order, ServerPlayer player) {
        checkPayout(order, player);
        fulfill(store, order, player, order.goods().getCount(), UUID.randomUUID());
    }

    static void fulfillBulk(PlayerOrders store, Order order, ServerPlayer player, int quantity, UUID operation) {
        var server = player.server;
        var seller = player.getUUID();
        var amount = order.bulk().orElseThrow().unitPrice() * quantity;
        if (DeliveryBank.partPaid(server, order.id(), operation, seller, amount)) return;
        require(!DeliveryBank.partSeen(server, operation), "taken");
        require(DeliveryBank.hasAccount(server, seller), "bank_account");
        require(DeliveryBank.canReceiveUnits(server, seller, amount), "bank_limit");
        require(DeliveryBank.escrowState(server, order.id()).equals("held"), "bank_unavailable");
        fulfill(store, order, player, quantity, operation);
    }

    static void buyBulk(PlayerOrders store, Order order, ServerPlayer player, int quantity, UUID operation) {
        var server = player.server;
        var buyer = player.getUUID();
        var amount = order.bulk().orElseThrow().unitPrice() * quantity;
        if (DeliveryBank.partPaid(server, order.id(), operation, buyer, amount)) return;
        require(!DeliveryBank.partSeen(server, operation), "taken");
        var move = newMove(store, order, player, quantity, operation);
        if (!store.saveCoinOrders(server)) {
            clearMove(store, order.id());
            require(false, "bank_unavailable");
        }
        var status = DeliveryBank.buyPart(server, order.id(), operation, buyer, order.owner(), amount, order.note());
        if (status.isEmpty()) completeBulk(store, order, server, move);
        else clearMove(store, order.id());
        require(status.isEmpty(), status);
    }

    private static void fulfill(PlayerOrders store, Order order, ServerPlayer player, int quantity, UUID operation) {
        var move = newMove(store, order, player, quantity, operation);
        if (!store.saveCoinOrders(player.server)) {
            clearMove(store, order.id());
            require(false, "bank_unavailable");
        }
        var removed = CoinInventory.commit(player, move.id(), () -> DeliveryBoard.take(player.getInventory(), order.goods(), quantity));
        if (!removed.isEmpty()) {
            clearMove(store, order.id());
            require(false, removed);
        }
        var status = payBuyerFulfillment(store, order, player.server, move);
        require(status.isEmpty(), status);
    }

    static void checkPayout(Order order, ServerPlayer recipient) {
        var server = recipient.server;
        require(DeliveryBank.hasAccount(server, recipient.getUUID()), "bank_account");
        require(DeliveryBank.canReceive(server, recipient.getUUID(), order.coinPrice()), "bank_limit");
        var state = DeliveryBank.escrowState(server, order.id());
        require(state.equals("held"), "bank_unavailable");
    }

    static void deliver(PlayerOrders store, Order order, ServerPlayer player) {
        checkPayout(order, player);
        require(store.saveCoinOrders(player.server), "bank_unavailable");
        var status = DeliveryBank.finish(player.server, order.id(), player.getUUID());
        require(status.isEmpty(), status);
        completeReserved(store, order, player.server, player.getUUID());
    }

    static void refund(PlayerOrders store, Order order, MinecraftServer server) {
        require(store.saveCoinOrders(server), "bank_unavailable");
        var status = DeliveryBank.finish(server, order.id(), null);
        require(status.isEmpty(), status);
    }

    static void recover(PlayerOrders store, MinecraftServer server) {
        if (!DeliveryBank.available()) return;
        for (var order : new ArrayList<>(store.orders.values())) {
            if (!order.usesCoins()) continue;
            var id = order.id();
            if (!order.usesReserve()) {
                if (order.bulk().isPresent()) recoverSale(store, order, server);
                else {
                    var buyer = DeliveryBank.buyer(server, id);
                    if (buyer != null) DeliveryBoard.completeCoinSale(store, order, server, buyer, DeliveryBank.name(server, buyer));
                }
                continue;
            }
            var state = DeliveryBank.escrowState(server, id);
            if (state.equals("bank_unavailable")) continue;
            var move = store.coinMoves.get(id);
            if (move != null && order.bulk().isPresent()) {
                var amount = order.bulk().orElseThrow().unitPrice() * move.quantity();
                if (DeliveryBank.partPaid(server, id, move.id(), move.player(), amount)) completeBulk(store, order, server, move);
                else recoverItemMove(store, order, move, server, state);
                continue;
            }
            if (state.equals("paid")) {
                var recipient = DeliveryBank.escrowRecipient(server, id);
                if (recipient != null && order.bulk().isEmpty()) completeReserved(store, order, server, recipient);
                continue;
            }
            if (move != null) recoverItemMove(store, order, move, server, state);
            else if (state.equals("refunded")) DeliveryBoard.cancelOrder(store, order, server);
            else if (!store.wasPublished(id)) {
                if (state.equals("held")) store.publish(order);
                else if (state.equals("none")) discardDraft(store, id);
            }
        }
    }

    private static void recoverSale(PlayerOrders store, Order order, MinecraftServer server) {
        var move = store.coinMoves.get(order.id());
        if (move == null) return;
        if (move.player().equals(order.owner())) {
            var committed = CoinInventory.committed(server, move);
            if (Boolean.TRUE.equals(committed)) {
                clearMove(store, order.id());
                store.publish(order);
            } else if (Boolean.FALSE.equals(committed)) discardDraft(store, order.id());
        } else {
            var amount = order.bulk().orElseThrow().unitPrice() * move.quantity();
            if (DeliveryBank.partPaid(server, order.id(), move.id(), move.player(), amount)) completeBulk(store, order, server, move);
            else clearMove(store, order.id());
        }
    }

    private static void recoverItemMove(PlayerOrders store, Order order, CoinMove move, MinecraftServer server, String state) {
        var committed = CoinInventory.committed(server, move);
        if (committed == null) return;
        if (order.kind() == Kind.DELIVERY) {
            if (committed && state.equals("held")) {
                clearMove(store, order.id());
                store.publish(order);
            } else if (!committed) {
                if (!state.equals("held") || DeliveryBank.finish(server, order.id(), null).isEmpty()) discardDraft(store, order.id());
            } else if (state.equals("refunded")) DeliveryBoard.cancelOrder(store, order, server);
        } else if (!committed) clearMove(store, order.id());
        else if (state.equals("held")) payBuyerFulfillment(store, order, server, move);
    }

    private static String payBuyerFulfillment(PlayerOrders store, Order order, MinecraftServer server, CoinMove move) {
        var bulk = order.bulk().orElse(null);
        var status = bulk == null ? DeliveryBank.finish(server, order.id(), move.player()) :
                DeliveryBank.payPart(server, order.id(), move.id(), move.player(), bulk.unitPrice() * move.quantity());
        if (status.isEmpty()) {
            if (bulk == null) completeReserved(store, order, server, move.player());
            else completeBulk(store, order, server, move);
        }
        else if (status.equals("bank_limit") || status.equals("bank_account")) {
            if (bulk == null) store.credit(move.player(), order.goods());
            else store.credit(move.player(), order.goods(), move.quantity());
            clearMove(store, order.id());
            return "bank_item_returned";
        }
        return status;
    }

    private static void completeBulk(PlayerOrders store, Order order, MinecraftServer server, CoinMove move) {
        var updated = order.withFill(move.quantity());
        boolean sale = order.kind() == Kind.SELL;
        var pickup = store.credit(sale ? move.player() : order.owner(), order.goods(), move.quantity());
        clearMove(store, order.id());
        boolean closed = updated.bulk().orElseThrow().remaining() == 0;
        var name = DeliveryBank.name(server, move.player());
        if (closed) {
            DeliveryBoard.closeOrder(store, updated, Outcome.COMPLETED, move.player(), name == null ? "" : name, null);
        } else {
            if (sale) DeliveryBoard.returnOffers(store, order.id());
            store.orders.put(order.id(), updated);
        }
        DeliveryBoard.activity(store, server, move.id(), order, move.player(), name, move.quantity(),
                order.bulk().orElseThrow().unitPrice() * move.quantity(), null, closed, false, pickup);
    }

    private static void completeReserved(PlayerOrders store, Order order, MinecraftServer server, UUID recipient) {
        var pickup = store.credit(order.owner(), order.goods());
        var name = DeliveryBank.name(server, recipient);
        DeliveryBoard.closeOrder(store, order, Outcome.COMPLETED, recipient, name == null ? "" : name, null);
        DeliveryBoard.activity(store, server, order.id(), order, recipient, name, order.goods().getCount(),
                order.coinPrice() * 100, null, true, false, pickup);
        order.assignment().ifPresent(assignment -> {
            var carrier = server.getPlayerList().getPlayer(assignment.courier());
            if (carrier != null) DeliveryBoard.discardParcel(carrier, assignment);
        });
    }

    private static CoinMove newMove(PlayerOrders store, Order order, ServerPlayer player, int quantity, UUID operation) {
        var who = player.getUUID();
        require(!store.movingItems(who) && store.coinMoves.values().stream().noneMatch(entry -> entry.id().equals(operation)), "bank_unavailable");
        var move = new CoinMove(order.id(), operation, who, quantity);
        store.coinMoves.put(order.id(), move);
        store.setDirty();
        return move;
    }

    private static void clearMove(PlayerOrders store, UUID id) {
        store.coinMoves.remove(id);
        store.setDirty();
    }

    private static void discardDraft(PlayerOrders store, UUID id) {
        store.orders.remove(id);
        clearMove(store, id);
    }
}
