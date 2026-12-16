package com.gaigen.slatedelivery;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.time.Duration;

import static com.gaigen.slatedelivery.PlayerOrders.*;

final class DeliveryBoard {
    static final int CARRY_SLOTS = 36;
    private static final long MAX_PRICE_UNITS = 100_000_000L;
    private static final int BOARD_LIMIT = 80;
    private static final int PLAYER_LIMIT = 8;
    private static final int ARCHIVE_VIEW_LIMIT = 32;
    private static final int ACTIVITY_PAGE_SIZE = 24;
    private static final long DELIVERY_GRACE_MILLIS = Duration.ofMinutes(30).toMillis();
    private static final ResourceLocation PHONE = ResourceLocation.parse("retroconsole_media:phone");

    private DeliveryBoard() {}

    static void onJoin(ServerPlayer player) {
        var store = PlayerOrders.get(player.server);
        DeliveryPickups.recover(store, player.server);
        DeliveryCoinOrders.recover(store, player.server);
        for (var entry : store.archive.values()) {
            entry.order().assignment().filter(assignment -> assignment.courier().equals(player.getUUID()))
                    .ifPresent(assignment -> discardParcel(player, assignment));
        }
        sendNotices(store, player);
    }

    static void receive(ServerPlayer player, BoardPackets.Request packet) {
        if (!DeliveryPlatform.canSend(player, BoardPackets.View.TYPE) || !DeliveryMod.holdsPhone(player)) return;
        var store = PlayerOrders.get(player.server);
        DeliveryPickups.recover(store, player.server);
        DeliveryCoinOrders.recover(store, player.server);
        var status = "";
        Integer sequence = null;
        int contact = 0;
        long before = 0;
        try {
            var request = JsonParser.parseString(packet.json()).getAsJsonObject();
            if (request.has("sequence")) sequence = request.get("sequence").getAsInt();
            if (request.has("beforeActivity")) before = Math.max(0, request.get("beforeActivity").getAsLong());
            var op = request.get("op").getAsString();
            if (op.equals("inspect")) {
                if (sequence != null && DeliveryPlatform.canSend(player, BoardPackets.Inspection.TYPE)) {
                    DeliveryPlatform.send(player, new BoardPackets.Inspection(sequence, inspect(store, player, request)));
                }
                return;
            }
            if (op.equals("offer_notices")) {
                sendNotices(store, player);
                return;
            }
            if (op.equals("contact")) {
                contact = contact(store, player, UUID.fromString(request.get("id").getAsString()));
                if (contact == 0) status = "chat_unavailable";
            } else {
                status = handle(store, player, request);
            }
        } catch (Rejected denied) {
            status = denied.getMessage();
        } catch (JsonParseException | IllegalArgumentException | IllegalStateException | ClassCastException | NullPointerException malformed) {
            status = "invalid";
        }
        var view = snapshot(store, player, status, before);
        if (sequence != null) view.addProperty("sequence", sequence);
        if (contact != 0) view.addProperty("contact", contact);
        DeliveryPlatform.send(player, new BoardPackets.View(view.toString()));
    }

    private static int contact(PlayerOrders store, ServerPlayer player, UUID listing) {
        var who = player.getUUID();
        var order = store.orders.get(listing);
        if (order == null) {
            var archive = store.archive.get(listing);
            require(archive != null && archive.visibleTo(who), "gone");
            order = archive.order();
        }
        require(!order.owner().equals(who), "not_yours");
        require(order.assignment().isEmpty() || order.assignment().get().courier().equals(who), "gone");
        return DeliveryMessenger.number(player.server, order.owner());
    }

    private static int countOffers(PlayerOrders store, UUID recipient) {
        int count = 0;
        for (var entry : store.offers.values()) {
            var order = store.orders.get(entry.order());
            if (order != null && order.owner().equals(recipient)) ++count;
        }
        return count;
    }

    private static void sendNotices(PlayerOrders store, ServerPlayer recipient) {
        if (recipient == null || !DeliveryPlatform.canSend(recipient, BoardPackets.View.TYPE)) return;
        var notices = new JsonObject();
        notices.addProperty("offerCount", countOffers(store, recipient.getUUID()));
        notices.addProperty("activityCount", store.unreadActivity(recipient.getUUID()));
        DeliveryPlatform.send(recipient, new BoardPackets.View(notices.toString()));
    }

    private static String handle(PlayerOrders store, ServerPlayer player, JsonObject request) {
        var op = request.get("op").getAsString();
        if (op.equals("view")) return "";
        if (op.equals("read_activity")) {
            store.readActivity(player.getUUID(), request.get("through").getAsLong());
            return "";
        }
        var id = UUID.fromString(request.get("id").getAsString());
        if (op.equals("create")) return create(store, player, id, request);
        if (op.equals("claim")) return DeliveryPickups.collect(store, player, id);
        if (op.equals("accept_offer") || op.equals("decline_offer") || op.equals("withdraw_offer")) return decide(store, player, id, op);
        var order = store.orders.get(id);
        require(order != null && !store.coinMoves.containsKey(id), "gone");
        if (order.usesCoins()) require(DeliveryBank.available(), "bank_unavailable");
        var inventory = player.getInventory();
        boolean owner = player.getUUID().equals(order.owner());
        var assignment = order.assignment().orElse(null);
        boolean courier = assignment != null && assignment.courier().equals(player.getUUID());
        UUID offerNoticeRecipient = null;
        switch (op) {
            case "cancel" -> {
                require(owner, "not_yours");
                require(System.currentTimeMillis() >= cancellationUnlock(assignment), "cancel_locked");
                if (order.usesReserve()) DeliveryCoinOrders.refund(store, order, player.server);
                cancelOrder(store, order, player.server);
            }
            case "accept" -> {
                require(!owner && assignment == null, "taken");
                if (order.kind() == Kind.DELIVERY) {
                    if (order.usesReserve()) DeliveryCoinOrders.checkPayout(order, player);
                    require(store.orders.values().stream().noneMatch(entry -> entry.assignment()
                            .filter(active -> active.courier().equals(player.getUUID())).isPresent()), "busy");
                    store.orders.put(id, order.withAssignment(new Assignment(player.getUUID(), Optional.empty(),
                            0, player.getGameProfile().getName())));
                } else if (order.bulk().isPresent()) {
                    var quantity = positiveInteger(request, "quantity");
                    require(quantity <= order.bulk().orElseThrow().remaining(), "bulk_quantity");
                    var operation = UUID.fromString(request.get("fillId").getAsString());
                    if (order.kind() == Kind.SELL) {
                        DeliveryCoinOrders.buyBulk(store, order, player, quantity, operation);
                        offerNoticeRecipient = order.owner();
                    } else DeliveryCoinOrders.fulfillBulk(store, order, player, quantity, operation);
                } else if (order.usesReserve()) {
                    DeliveryCoinOrders.fulfillBuy(store, order, player);
                } else if (order.coinPrice() > 0) {
                    require(store.saveCoinOrders(player.server), "bank_unavailable");
                    var status = DeliveryBank.settle(player.server, id, player.getUUID(), order.owner(), order.coinPrice(), order.note());
                    require(status.isEmpty(), status);
                    completeCoinSale(store, order, player.server, player.getUUID(), player.getGameProfile().getName());
                    offerNoticeRecipient = order.owner();
                } else {
                    var owed = order.kind() == Kind.SELL ? order.payment() : order.goods();
                    require(take(inventory, owed), "missing_items");
                    var ownerPickup = store.credit(order.owner(), owed);
                    var playerPickup = store.credit(player.getUUID(), order.kind() == Kind.SELL ? order.goods() : order.payment());
                    closeOrder(store, order, Outcome.COMPLETED, player.getUUID(), player.getGameProfile().getName(), null);
                    activity(store, player.server, order.id(), order, player.getUUID(), player.getGameProfile().getName(),
                            order.goods().getCount(), 0, order.payment(), true, false, ownerPickup, playerPickup);
                    offerNoticeRecipient = order.owner();
                }
            }
            case "offer" -> {
                require(!owner && order.kind() == Kind.SELL, "not_yours");
                var buyer = player.getUUID();
                long onOrder = 0;
                long byBuyer = 0;
                for (var entry : store.offers.values()) {
                    if (entry.order().equals(id)) {
                        require(!entry.buyer().equals(buyer), "offer_exists");
                        ++onOrder;
                    }
                    if (entry.buyer().equals(buyer)) ++byBuyer;
                }
                require(onOrder < 6 && byBuyer < 8, "offer_limit");
                var term = request.getAsJsonObject("payment");
                int slot = term.get("slot").getAsInt();
                var payment = held(inventory, term, slot);
                var newId = UUID.randomUUID();
                inventory.removeItem(slot, payment.getCount());
                store.offers.put(newId, new Offer(newId, id, buyer, player.getGameProfile().getName(), payment));
                offerNoticeRecipient = order.owner();
            }
            case "pickup" -> {
                require(courier, "not_yours");
                require(DeliveryMod.nearby(player, order.route().orElseThrow().from()), "too_far");
                require(assignment.parcel().isEmpty() || DeliveryMod.findParcel(inventory, assignment.parcel().get()) < 0, "carrying");
                int slot = inventory.getFreeSlot();
                require(slot >= 0, "inventory_full");
                var token = UUID.randomUUID();
                inventory.setItem(slot, DeliveryMod.parcel(token));
                store.orders.put(id, order.withAssignment(assignment.withParcel(token, System.currentTimeMillis())));
            }
            case "deliver" -> {
                require(courier, "not_yours");
                require(DeliveryMod.nearby(player, order.route().orElseThrow().to()), "too_far");
                int slot = assignment.parcel().map(token -> DeliveryMod.findParcel(inventory, token)).orElse(-1);
                require(slot >= 0, "no_parcel");
                if (order.usesReserve()) DeliveryCoinOrders.deliver(store, order, player);
                else {
                    inventory.setItem(slot, ItemStack.EMPTY);
                    var cargo = store.credit(order.owner(), order.goods());
                    var reward = store.credit(player.getUUID(), order.payment());
                    closeOrder(store, order, Outcome.COMPLETED, player.getUUID(), player.getGameProfile().getName(), null);
                    activity(store, player.server, order.id(), order, player.getUUID(), player.getGameProfile().getName(),
                            order.goods().getCount(), 0, order.payment(), true, false, cargo, reward);
                }
            }
            case "abandon" -> {
                require(courier, "not_yours");
                discardParcel(player, assignment);
                store.orders.put(id, order.withAssignment(null));
            }
            default -> throw new Rejected("invalid");
        }
        store.setDirty();
        if (offerNoticeRecipient != null) {
            sendNotices(store, player.server.getPlayerList().getPlayer(offerNoticeRecipient));
        }
        if (order.usesReserve()) {
            if (op.equals("deliver")) return "deliver_coins";
            if (op.equals("cancel")) return "cancel_coins";
            if (op.equals("accept") && order.bulk().isPresent()) return "bulk_filled";
            if (op.equals("accept") && order.kind() == Kind.BUY) return "sold_coins";
        }
        if (op.equals("accept") && order.bulk().isPresent()) return "bulk_bought";
        return op.equals("accept") && order.kind() != Kind.DELIVERY ? "traded" : op;
    }

    private static String decide(PlayerOrders store, ServerPlayer player, UUID id, String op) {
        var offer = store.offers.get(id);
        require(offer != null, "gone");
        var order = store.orders.get(offer.order());
        require(order != null && !store.coinMoves.containsKey(order.id()), "gone");
        if (order.usesCoins()) require(DeliveryBank.available(), "bank_unavailable");
        var who = player.getUUID();
        require(op.equals("withdraw_offer") ? offer.buyer().equals(who) : order.owner().equals(who), "not_yours");
        store.offers.remove(id);
        if (op.equals("accept_offer")) {
            var sellerPickup = store.credit(order.owner(), offer.payment());
            var bulk = order.bulk().orElse(null);
            var buyerPickup = bulk == null ? store.credit(offer.buyer(), order.goods()) : store.credit(offer.buyer(), order.goods(), bulk.remaining());
            closeOrder(store, bulk == null ? order : order.withFill(bulk.remaining()), Outcome.COMPLETED,
                    offer.buyer(), offer.bidder(), offer.payment());
            activity(store, player.server, order.id(), order, offer.buyer(), offer.bidder(),
                    bulk == null ? order.goods().getCount() : bulk.remaining(), 0, offer.payment(), true, false, sellerPickup, buyerPickup);
        } else store.credit(offer.buyer(), offer.payment());
        store.setDirty();
        if (op.equals("withdraw_offer")) sendNotices(store, player.server.getPlayerList().getPlayer(order.owner()));
        return op;
    }

    private static long cancellationUnlock(Assignment assignment) {
        return assignment != null && assignment.parcel().isPresent() ? assignment.pickedAt() + DELIVERY_GRACE_MILLIS : 0;
    }

    static void discardParcel(ServerPlayer player, Assignment assignment) {
        var inventory = player.getInventory();
        int slot = assignment.parcel().map(token -> DeliveryMod.findParcel(inventory, token)).orElse(-1);
        if (slot >= 0) inventory.setItem(slot, ItemStack.EMPTY);
    }

    static void closeOrder(PlayerOrders store, Order order, Outcome outcome, UUID counterpart,
                                   String counterpartName, ItemStack payment) {
        store.orders.remove(order.id());
        store.coinMoves.remove(order.id());
        returnOffers(store, order.id());
        store.archive(new Archive(order, outcome, System.currentTimeMillis(), Optional.ofNullable(counterpart),
                counterpartName, Optional.ofNullable(payment)));
    }

    static void returnOffers(PlayerOrders store, UUID listing) {
        var outstanding = store.offers.values().iterator();
        while (outstanding.hasNext()) {
            var offer = outstanding.next();
            if (offer.order().equals(listing)) {
                store.credit(offer.buyer(), offer.payment());
                outstanding.remove();
            }
        }
    }

    static void cancelOrder(PlayerOrders store, Order order, MinecraftServer server) {
        var assignment = order.assignment().orElse(null);
        var counterpart = assignment == null ? null : assignment.courier();
        var bulk = order.bulk().orElse(null);
        int quantity = bulk == null ? order.goods().getCount() : bulk.remaining();
        long refund = !order.usesReserve() ? 0 : bulk == null ? order.coinPrice() * 100 : bulk.unitPrice() * quantity;
        closeOrder(store, order, Outcome.CANCELLED, counterpart, assignment == null ? "" : assignment.courierName(), null);
        var goods = order.kind() == Kind.BUY ? null : bulk == null ? store.credit(order.owner(), order.goods()) : store.credit(order.owner(), order.goods(), quantity);
        var payment = order.kind() == Kind.SELL || order.payment().isEmpty() ? null : store.credit(order.owner(), order.payment());
        activity(store, server, order.id(), order, counterpart, assignment == null ? "" : assignment.courierName(),
                quantity, refund, order.kind() == Kind.SELL ? null : order.payment(), true, true, goods, payment);
        if (counterpart != null) {
            var carrier = server.getPlayerList().getPlayer(counterpart);
            if (carrier != null) discardParcel(carrier, assignment);
        }
    }

    static void completeCoinSale(PlayerOrders store, Order listing, MinecraftServer server, UUID buyer, String name) {
        var pickup = store.credit(buyer, listing.goods());
        closeOrder(store, listing, Outcome.COMPLETED, buyer, name == null ? "" : name, null);
        activity(store, server, listing.id(), listing, buyer, name, listing.goods().getCount(),
                listing.coinPrice() * 100, null, true, false, pickup);
    }

    static void activity(PlayerOrders store, MinecraftServer server, UUID eventId, Order order, UUID other, String name,
                         int quantity, long coinUnits, ItemStack payment, boolean closed, boolean cancelled, UUID... pickups) {
        var party = other == null ? null : new Party(other, name == null ? "" : name);
        var entry = store.recordActivity(eventId, order, party, quantity, coinUnits, payment, closed, cancelled,
                Arrays.stream(pickups).filter(Objects::nonNull).toList(), coinUnits > 0 ? DeliveryBank.receipt(server, eventId) : null);
        if (entry == null) return;
        sendNotices(store, server.getPlayerList().getPlayer(order.owner()));
        if (other != null) sendNotices(store, server.getPlayerList().getPlayer(other));
    }

    private static ItemStack inspect(PlayerOrders store, ServerPlayer player, JsonObject request) {
        var id = UUID.fromString(request.get("id").getAsString());
        var who = player.getUUID();
        String what = request.get("item").getAsString();
        if (what.equals("offer")) {
            var offer = store.offers.get(id);
            if (offer == null) return ItemStack.EMPTY;
            var order = store.orders.get(offer.order());
            return order != null && (order.owner().equals(who) || offer.buyer().equals(who)) ? offer.payment() : ItemStack.EMPTY;
        }
        if (what.equals("claim")) {
            return store.claims.stream().filter(entry -> entry.id().equals(id) && entry.recipient().equals(who))
                    .map(Claim::item).findFirst().orElse(ItemStack.EMPTY);
        }
        var order = store.orders.get(id);
        if (order == null) {
            var archive = store.archive.get(id);
            if (archive == null || !archive.visibleTo(who)) return ItemStack.EMPTY;
            return switch (what) {
                case "goods" -> archive.order().goods();
                case "payment" -> archive.payment();
                default -> ItemStack.EMPTY;
            };
        }
        if (!visible(order, who)) return ItemStack.EMPTY;
        return switch (what) {
            case "goods" -> order.goods();
            case "payment" -> order.payment();
            default -> ItemStack.EMPTY;
        };
    }

    private static boolean visible(Order order, UUID player) {
        return order.assignment().isEmpty() || order.owner().equals(player)
                || order.assignment().get().courier().equals(player);
    }

    private static String create(PlayerOrders store, ServerPlayer player, UUID id, JsonObject request) {
        var who = player.getUUID();
        var existing = store.orders.get(id);
        if (existing != null && existing.owner().equals(who)) {
            require(!store.coinMoves.containsKey(id) && (!(existing.usesReserve() || existing.bulk().isPresent()) || store.wasPublished(id)), "bank_unavailable");
            return "create";
        }
        require(!store.wasPublished(id), "gone");
        require(existing == null && store.orders.size() < BOARD_LIMIT, "board_full");
        require(store.orders.values().stream().filter(order -> order.owner().equals(who)).count() < PLAYER_LIMIT, "too_many");
        var kind = Kind.valueOf(request.get("kind").getAsString());
        long coinPrice = 0;
        Optional<BulkTrade> bulk = Optional.empty();
        if (request.has("unitPriceUnits") || request.has("bulkQuantity")) {
            require(kind != Kind.DELIVERY && !request.has("coinPrice"), "invalid");
            long unitPrice = positiveInteger(request, "unitPriceUnits");
            int total = positiveInteger(request, "bulkQuantity");
            require(unitPrice * total <= MAX_PRICE_UNITS, "bulk_price_limit");
            bulk = Optional.of(new BulkTrade(total, 0, unitPrice));
        }
        if (request.has("coinPrice")) {
            String price = request.get("coinPrice").getAsString();
            require(price.matches("[1-9][0-9]{0,6}"), "invalid");
            coinPrice = Long.parseLong(price);
            require(coinPrice <= 1_000_000, "invalid");
        }
        boolean usesCoins = coinPrice > 0 || bulk.isPresent();
        if (usesCoins) {
            require(DeliveryBank.available(), "bank_unavailable");
            require(DeliveryBank.hasAccount(player.server, who), "bank_account");
            var escrowState = DeliveryBank.escrowState(player.server, id);
            require(escrowState.equals("none"), escrowState.equals("bank_unavailable") ? escrowState : "gone");
        }
        var note = request.get("note").getAsString().strip();
        require(note.length() <= 100 && note.codePoints().noneMatch(Character::isISOControl), "invalid");
        var inventory = player.getInventory();
        var goodsTerm = request.getAsJsonObject("goods");
        var paymentTerm = request.getAsJsonObject("payment");
        int goodsSlot = kind == Kind.BUY ? -1 : goodsTerm.get("slot").getAsInt();
        int paymentSlot = kind == Kind.SELL || usesCoins ? -1 : paymentTerm.get("slot").getAsInt();
        int goodsCount = bulk.isPresent() ? 1 : goodsTerm.get("count").getAsInt();
        var goods = kind == Kind.BUY ? wanted(goodsTerm, goodsCount) : held(inventory, goodsTerm, goodsSlot, goodsCount);
        var payment = usesCoins ? ItemStack.EMPTY : kind == Kind.SELL ? wanted(paymentTerm, paymentTerm.get("count").getAsInt()) : held(inventory, paymentTerm, paymentSlot);
        var route = Optional.<Route>empty();
        if (kind == Kind.DELIVERY) {
            var from = point(player, request.getAsJsonObject("from"));
            var to = point(player, request.getAsJsonObject("to"));
            require(!from.equals(to), "same_stop");
            route = Optional.of(new Route(from, to));
            if (goodsSlot == paymentSlot) {
                require(inventory.getItem(goodsSlot).getCount() >= goods.getCount() + payment.getCount(), "missing_items");
            }
        }
        var order = new Order(id, who, player.getGameProfile().getName(), note, kind, goods, payment, route, Optional.empty(), coinPrice, bulk);
        if (kind == Kind.SELL && bulk.isPresent()) DeliveryCoinOrders.publishSale(store, order, player);
        else if (order.usesReserve()) DeliveryCoinOrders.publish(store, order, player, goodsSlot);
        else {
            if (goodsSlot >= 0) inventory.removeItem(goodsSlot, goods.getCount());
            if (paymentSlot >= 0) inventory.removeItem(paymentSlot, payment.getCount());
            store.publish(order);
        }
        return "create";
    }

    private static int positiveInteger(JsonObject input, String key) {
        var value = input.get(key);
        require(value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()
                && value.getAsString().matches("[1-9][0-9]{0,8}"), "invalid");
        return value.getAsInt();
    }

    private static ItemStack wanted(JsonObject term, int count) {
        var id = ResourceLocation.tryParse(term.get("item").getAsString().trim());
        require(id != null && BuiltInRegistries.ITEM.containsKey(id), "invalid_item");
        var stack = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
        return counted(stack, count);
    }

    private static ItemStack held(Inventory inventory, JsonObject term, int slot) {
        return held(inventory, term, slot, term.get("count").getAsInt());
    }

    private static ItemStack held(Inventory inventory, JsonObject term, int slot, int count) {
        require(slot >= 0 && slot < CARRY_SLOTS, "missing_items");
        var stack = inventory.getItem(slot);
        require(stack.getCount() >= count && fingerprint(stack).equals(term.get("fingerprint").getAsString()), "missing_items");
        return counted(stack, count);
    }

    private static ItemStack counted(ItemStack stack, int count) {
        require(tradable(stack) && count > 0 && count <= stack.getMaxStackSize(), "invalid_item");
        return stack.copyWithCount(count);
    }

    private static boolean tradable(ItemStack stack) {
        return !stack.isEmpty() && !DeliveryMod.isParcel(stack) && !BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(PHONE);
    }

    private static String fingerprint(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()) + "@" + ItemStack.hashItemAndComponents(stack);
    }

    private static GlobalPos point(ServerPlayer player, JsonObject input) {
        var id = ResourceLocation.tryParse(input.get("dimension").getAsString());
        require(id != null, "invalid_stop");
        var key = ResourceKey.create(Registries.DIMENSION, id);
        var world = player.server.getLevel(key);
        var pos = new BlockPos(input.get("x").getAsInt(), input.get("y").getAsInt(), input.get("z").getAsInt());
        require(world != null && Level.isInSpawnableBounds(pos) && !world.isOutsideBuildHeight(pos)
                && world.getWorldBorder().isWithinBounds(pos), "invalid_stop");
        return GlobalPos.of(key, pos);
    }

    static boolean take(Inventory inventory, ItemStack wanted) {
        return take(inventory, wanted, wanted.getCount());
    }

    static int available(Inventory inventory, ItemStack wanted) {
        int available = 0;
        for (int slot = 0; slot < CARRY_SLOTS; slot++) {
            var stack = inventory.getItem(slot);
            if (ItemStack.isSameItemSameComponents(stack, wanted)) available += stack.getCount();
        }
        return available;
    }

    static boolean take(Inventory inventory, ItemStack wanted, int quantity) {
        if (available(inventory, wanted) < quantity) return false;
        int remaining = quantity;
        for (int slot = 0; slot < CARRY_SLOTS && remaining > 0; slot++) {
            var stack = inventory.getItem(slot);
            if (ItemStack.isSameItemSameComponents(stack, wanted)) {
                remaining -= inventory.removeItem(slot, Math.min(remaining, stack.getCount())).getCount();
            }
        }
        return true;
    }

    private static JsonObject snapshot(PlayerOrders store, ServerPlayer player, String status, long before) {
        var result = new JsonObject();
        result.addProperty("status", status);
        var who = player.getUUID();
        result.addProperty("offerCount", countOffers(store, who));
        result.addProperty("activityCount", store.unreadActivity(who));
        result.addProperty("bankAvailable", DeliveryBank.available());
        result.addProperty("bankAccount", DeliveryBank.hasAccount(player.server, who));
        var inventory = player.getInventory();
        long now = System.currentTimeMillis();
        var orders = new JsonArray();
        for (var order : new ArrayList<>(store.orders.values()).reversed()) {
            if (store.coinMoves.containsKey(order.id()) || ((order.usesReserve() || order.bulk().isPresent()) && !store.wasPublished(order.id()))) continue;
            var assignment = order.assignment().orElse(null);
            boolean owner = order.owner().equals(who);
            boolean courier = assignment != null && assignment.courier().equals(who);
            if (assignment != null && !owner && !courier) continue;
            var row = summarize(order, who, order.payment());
            order.bulk().ifPresent(bulk -> row.addProperty("available", order.kind() == Kind.SELL ? bulk.remaining() :
                    Math.min(bulk.remaining(), available(inventory, order.goods()))));
            row.addProperty("courier", courier);
            row.addProperty("assigned", assignment != null);
            if (owner && cancellationUnlock(assignment) > now) row.addProperty("cancelAfter", cancellationUnlock(assignment));
            if (order.kind() == Kind.SELL) {
                var offers = new JsonArray();
                for (var entry : store.offers.values()) {
                    if (!entry.order().equals(order.id()) || !owner && !entry.buyer().equals(who)) continue;
                    var offer = new JsonObject();
                    offer.addProperty("id", entry.id().toString());
                    offer.addProperty("bidder", entry.bidder());
                    offer.add("payment", describe(entry.payment()));
                    offers.add(offer);
                }
                row.add("offers", offers);
            }
            order.route().ifPresent(route -> {
                if (courier) {
                    boolean carrying = assignment.parcel().filter(token -> DeliveryMod.findParcel(inventory, token) >= 0).isPresent();
                    var next = carrying ? route.to() : route.from();
                    row.addProperty("next", carrying ? "deliver" : "pickup");
                    row.addProperty("ready", DeliveryMod.nearby(player, next));
                }
            });
            orders.add(row);
        }
        result.add("orders", orders);
        var archived = new JsonArray();
        for (var entry : new ArrayList<>(store.archive.values()).reversed()) {
            if (!entry.visibleTo(who)) continue;
            var row = summarize(entry.order(), who, entry.payment());
            row.addProperty("outcome", entry.outcome().name().toLowerCase(Locale.ROOT));
            row.addProperty("closedAt", entry.closedAt());
            row.addProperty("counterpart", entry.counterpartName());
            archived.add(row);
            if (archived.size() >= ARCHIVE_VIEW_LIMIT) break;
        }
        result.add("archive", archived);
        var available = new JsonArray();
        for (int slot = 0; slot < CARRY_SLOTS; slot++) {
            var stack = inventory.getItem(slot);
            if (!tradable(stack)) continue;
            var entry = describe(stack);
            entry.addProperty("slot", slot);
            entry.addProperty("fingerprint", fingerprint(stack));
            entry.addProperty("matchingCount", available(inventory, stack));
            available.add(entry);
        }
        result.add("inventory", available);
        var ownedClaims = store.claims.stream().filter(entry -> entry.recipient().equals(who)).toList();
        var claims = new JsonArray();
        ownedClaims.stream().limit(40).forEach(entry -> claims.add(claimJson(entry, inventory)));
        result.add("claims", claims);
        activityPage(result, store, who, before, inventory, ownedClaims);
        result.add("position", position(GlobalPos.of(player.level().dimension(), player.blockPosition())));
        var worlds = new JsonArray();
        player.server.levelKeys().forEach(key -> worlds.add(key.location().toString()));
        result.add("worlds", worlds);
        return result;
    }

    private static void activityPage(JsonObject result, PlayerOrders store, UUID player, long before, Inventory inventory,
                                     java.util.List<Claim> claims) {
        var entries = store.activity(player);
        int end = before == 0 ? entries.size() : PlayerOrders.activityEnd(entries, before - 1);
        int start = Math.max(0, end - ACTIVITY_PAGE_SIZE);
        var rows = new JsonArray();
        for (int index = end - 1; index >= start; index--) {
            var entry = entries.get(index);
            var row = new JsonObject();
            row.addProperty("id", entry.id().toString());
            row.addProperty("kind", entry.kind().name().toLowerCase(Locale.ROOT));
            row.addProperty("time", entry.time());
            row.addProperty("title", entry.title());
            row.addProperty("mine", entry.author().player().equals(player));
            row.addProperty("author", entry.author().name());
            entry.other().ifPresent(other -> row.addProperty("other", other.name()));
            row.add("item", describe(entry.item()));
            row.addProperty("quantity", entry.quantity());
            row.addProperty("coinUnits", entry.coinUnits());
            row.addProperty("closed", entry.closed());
            row.addProperty("cancelled", entry.cancelled());
            row.addProperty("unread", entry.sequence() > store.readThrough(player));
            entry.payment().ifPresent(payment -> row.add("payment", describe(payment)));
            entry.receipt().ifPresent(receipt -> row.addProperty("receipt", receipt.toString()));
            var related = new JsonArray();
            for (var claim : claims) if (entry.pickups().contains(claim.id())) related.add(claimJson(claim, inventory));
            row.add("pickups", related);
            rows.add(row);
        }
        result.add("activity", rows);
        result.addProperty("activityNewest", entries.isEmpty() ? 0 : entries.getLast().sequence());
        result.addProperty("activityBeforeNext", start > 0 ? entries.get(start).sequence() : 0);
    }

    private static JsonObject claimJson(Claim entry, Inventory inventory) {
        var row = describe(entry.item());
        row.addProperty("id", entry.id().toString());
        row.addProperty("count", entry.amount());
        row.addProperty("fits", entry.pickup().isEmpty() ? DeliveryPickups.fits(inventory, entry) : 0);
        return row;
    }

    private static JsonObject summarize(Order order, UUID player, ItemStack payment) {
        var row = new JsonObject();
        row.addProperty("id", order.id().toString());
        row.addProperty("kind", order.kind().name().toLowerCase(Locale.ROOT));
        row.addProperty("author", order.author());
        row.addProperty("note", order.note());
        row.addProperty("mine", order.owner().equals(player));
        row.add("goods", describe(order.goods()));
        if (order.bulk().isPresent()) {
            var bulk = order.bulk().orElseThrow();
            row.addProperty("bulkQuantity", bulk.total());
            row.addProperty("remaining", bulk.remaining());
            row.addProperty("unitPriceUnits", bulk.unitPrice());
            if (!payment.isEmpty()) row.add("payment", describe(payment));
        } else if (order.coinPrice() > 0 && payment.isEmpty()) row.addProperty("coinPrice", order.coinPrice());
        else row.add("payment", describe(payment));
        order.route().ifPresent(route -> {
            row.add("from", position(route.from()));
            row.add("to", position(route.to()));
        });
        return row;
    }

    private static JsonObject describe(ItemStack stack) {
        var result = new JsonObject();
        result.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        result.addProperty("key", stack.getDescriptionId());
        result.addProperty("count", stack.getCount());
        if (stack.isEnchanted()) result.addProperty("enchanted", true);
        if (stack.has(DataComponents.CUSTOM_NAME) || stack.has(DataComponents.ITEM_NAME)) {
            var name = stack.getHoverName().getString();
            result.addProperty("name", name.substring(0, Math.min(96, name.length())));
        }
        return result;
    }

    private static JsonObject position(GlobalPos point) {
        var result = new JsonObject();
        result.addProperty("dimension", point.dimension().location().toString());
        result.addProperty("x", point.pos().getX());
        result.addProperty("y", point.pos().getY());
        result.addProperty("z", point.pos().getZ());
        return result;
    }

    static void require(boolean valid, String reason) {
        if (!valid) throw new Rejected(reason);
    }

    private static final class Rejected extends RuntimeException {
        Rejected(String reason) { super(reason, null, false, false); }
    }
}
