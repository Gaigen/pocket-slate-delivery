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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.time.Duration;

import static com.gaigen.slatedelivery.PlayerOrders.*;

final class DeliveryBoard {
    private static final int CARRY_SLOTS = 36;
    private static final int BOARD_LIMIT = 80;
    private static final int PLAYER_LIMIT = 8;
    private static final int ARCHIVE_VIEW_LIMIT = 32;
    private static final long DELIVERY_GRACE_MILLIS = Duration.ofMinutes(30).toMillis();
    private static final ResourceLocation PHONE = ResourceLocation.parse("retroconsole_media:phone");

    private DeliveryBoard() {}

    static void onJoin(ServerPlayer player) {
        for (var entry : PlayerOrders.get(player.server).archive.values()) {
            if (entry.outcome() != Outcome.CANCELLED) continue;
            entry.order().assignment().filter(assignment -> assignment.courier().equals(player.getUUID()))
                    .ifPresent(assignment -> discardParcel(player, assignment));
        }
    }

    static void receive(ServerPlayer player, BoardPackets.Request packet) {
        if (!DeliveryPlatform.canSend(player, BoardPackets.View.TYPE) || !DeliveryMod.holdsPhone(player)) return;
        var store = PlayerOrders.get(player.server);
        var status = "";
        Integer sequence = null;
        int contact = 0;
        try {
            var request = JsonParser.parseString(packet.json()).getAsJsonObject();
            if (request.has("sequence")) sequence = request.get("sequence").getAsInt();
            var op = request.get("op").getAsString();
            if (op.equals("inspect")) {
                if (sequence != null && DeliveryPlatform.canSend(player, BoardPackets.Inspection.TYPE)) {
                    DeliveryPlatform.send(player, new BoardPackets.Inspection(sequence, inspect(store, player, request)));
                }
                return;
            }
            if (op.equals("offer_notices")) {
                sendOfferNotices(store, player);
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
        var view = snapshot(store, player, status);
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

    private static void sendOfferNotices(PlayerOrders store, ServerPlayer recipient) {
        if (recipient == null || !DeliveryPlatform.canSend(recipient, BoardPackets.View.TYPE)) return;
        var notices = new JsonObject();
        notices.addProperty("offerCount", countOffers(store, recipient.getUUID()));
        DeliveryPlatform.send(recipient, new BoardPackets.View(notices.toString()));
    }

    private static String handle(PlayerOrders store, ServerPlayer player, JsonObject request) {
        var op = request.get("op").getAsString();
        if (op.equals("view")) return "";
        var id = UUID.fromString(request.get("id").getAsString());
        if (op.equals("create")) return create(store, player, id, request);
        if (op.equals("claim")) return claim(store, player, id);
        if (op.equals("accept_offer") || op.equals("decline_offer") || op.equals("withdraw_offer")) return decide(store, player, id, op);
        var order = store.orders.get(id);
        require(order != null, "gone");
        var inventory = player.getInventory();
        boolean owner = player.getUUID().equals(order.owner());
        var assignment = order.assignment().orElse(null);
        boolean courier = assignment != null && assignment.courier().equals(player.getUUID());
        UUID offerNoticeRecipient = null;
        switch (op) {
            case "cancel" -> {
                require(owner, "not_yours");
                require(System.currentTimeMillis() >= cancellationUnlock(assignment), "cancel_locked");
                var counterpart = assignment == null ? null : assignment.courier();
                closeOrder(store, order, Outcome.CANCELLED, counterpart, assignment == null ? "" : assignment.courierName(), null);
                if (order.kind() != Kind.BUY) store.credit(order.owner(), order.goods());
                if (order.kind() != Kind.SELL) store.credit(order.owner(), order.payment());
                if (counterpart != null) {
                    var carrier = player.server.getPlayerList().getPlayer(counterpart);
                    if (carrier != null) discardParcel(carrier, assignment);
                }
            }
            case "accept" -> {
                require(!owner && assignment == null, "taken");
                if (order.kind() == Kind.DELIVERY) {
                    require(store.orders.values().stream().noneMatch(entry -> entry.assignment()
                            .filter(active -> active.courier().equals(player.getUUID())).isPresent()), "busy");
                    store.orders.put(id, order.withAssignment(new Assignment(player.getUUID(), Optional.empty(),
                            0, player.getGameProfile().getName())));
                } else {
                    var owed = order.kind() == Kind.SELL ? order.payment() : order.goods();
                    require(take(inventory, owed), "missing_items");
                    store.credit(order.owner(), owed);
                    store.credit(player.getUUID(), order.kind() == Kind.SELL ? order.goods() : order.payment());
                    closeOrder(store, order, Outcome.COMPLETED, player.getUUID(), player.getGameProfile().getName(), null);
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
                inventory.setItem(slot, ItemStack.EMPTY);
                store.credit(order.owner(), order.goods());
                store.credit(player.getUUID(), order.payment());
                closeOrder(store, order, Outcome.COMPLETED, player.getUUID(), player.getGameProfile().getName(), null);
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
            sendOfferNotices(store, player.server.getPlayerList().getPlayer(offerNoticeRecipient));
        }
        return op.equals("accept") && order.kind() != Kind.DELIVERY ? "traded" : op;
    }

    private static String decide(PlayerOrders store, ServerPlayer player, UUID id, String op) {
        var offer = store.offers.get(id);
        require(offer != null, "gone");
        var order = store.orders.get(offer.order());
        require(order != null, "gone");
        var who = player.getUUID();
        require(op.equals("withdraw_offer") ? offer.buyer().equals(who) : order.owner().equals(who), "not_yours");
        store.offers.remove(id);
        if (op.equals("accept_offer")) {
            store.credit(order.owner(), offer.payment());
            store.credit(offer.buyer(), order.goods());
            closeOrder(store, order, Outcome.COMPLETED, offer.buyer(), offer.bidder(), offer.payment());
        } else store.credit(offer.buyer(), offer.payment());
        store.setDirty();
        if (op.equals("withdraw_offer")) sendOfferNotices(store, player.server.getPlayerList().getPlayer(order.owner()));
        return op;
    }

    private static long cancellationUnlock(Assignment assignment) {
        return assignment != null && assignment.parcel().isPresent() ? assignment.pickedAt() + DELIVERY_GRACE_MILLIS : 0;
    }

    private static void discardParcel(ServerPlayer player, Assignment assignment) {
        var inventory = player.getInventory();
        int slot = assignment.parcel().map(token -> DeliveryMod.findParcel(inventory, token)).orElse(-1);
        if (slot >= 0) inventory.setItem(slot, ItemStack.EMPTY);
    }

    private static void closeOrder(PlayerOrders store, Order order, Outcome outcome, UUID counterpart,
                                   String counterpartName, ItemStack payment) {
        store.orders.remove(order.id());
        var outstanding = store.offers.values().iterator();
        while (outstanding.hasNext()) {
            var offer = outstanding.next();
            if (offer.order().equals(order.id())) {
                store.credit(offer.buyer(), offer.payment());
                outstanding.remove();
            }
        }
        store.archive(new Archive(order, outcome, System.currentTimeMillis(), Optional.ofNullable(counterpart),
                counterpartName, Optional.ofNullable(payment)));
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
        if (existing != null && existing.owner().equals(who)) return "create";
        require(!store.wasPublished(id), "gone");
        require(existing == null && store.orders.size() < BOARD_LIMIT, "board_full");
        require(store.orders.values().stream().filter(order -> order.owner().equals(who)).count() < PLAYER_LIMIT, "too_many");
        var kind = Kind.valueOf(request.get("kind").getAsString());
        var note = request.get("note").getAsString().strip();
        require(note.length() <= 100 && note.codePoints().noneMatch(Character::isISOControl), "invalid");
        var inventory = player.getInventory();
        var goodsTerm = request.getAsJsonObject("goods");
        var paymentTerm = request.getAsJsonObject("payment");
        int goodsSlot = kind == Kind.BUY ? -1 : goodsTerm.get("slot").getAsInt();
        int paymentSlot = kind == Kind.SELL ? -1 : paymentTerm.get("slot").getAsInt();
        var goods = kind == Kind.BUY ? wanted(goodsTerm) : held(inventory, goodsTerm, goodsSlot);
        var payment = kind == Kind.SELL ? wanted(paymentTerm) : held(inventory, paymentTerm, paymentSlot);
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
        if (goodsSlot >= 0) inventory.removeItem(goodsSlot, goods.getCount());
        if (paymentSlot >= 0) inventory.removeItem(paymentSlot, payment.getCount());
        store.publish(new Order(id, who, player.getGameProfile().getName(), note, kind, goods, payment, route, Optional.empty()));
        return "create";
    }

    private static ItemStack wanted(JsonObject term) {
        var id = ResourceLocation.tryParse(term.get("item").getAsString().trim());
        require(id != null && BuiltInRegistries.ITEM.containsKey(id), "invalid_item");
        var stack = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
        return counted(stack, term.get("count").getAsInt());
    }

    private static ItemStack held(Inventory inventory, JsonObject term, int slot) {
        require(slot >= 0 && slot < CARRY_SLOTS, "missing_items");
        var stack = inventory.getItem(slot);
        int count = term.get("count").getAsInt();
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

    private static boolean take(Inventory inventory, ItemStack wanted) {
        int available = 0;
        for (int slot = 0; slot < CARRY_SLOTS; slot++) {
            var stack = inventory.getItem(slot);
            if (ItemStack.isSameItemSameComponents(stack, wanted)) available += stack.getCount();
        }
        if (available < wanted.getCount()) return false;
        int remaining = wanted.getCount();
        for (int slot = 0; slot < CARRY_SLOTS && remaining > 0; slot++) {
            var stack = inventory.getItem(slot);
            if (ItemStack.isSameItemSameComponents(stack, wanted)) {
                remaining -= inventory.removeItem(slot, Math.min(remaining, stack.getCount())).getCount();
            }
        }
        return true;
    }

    private static String claim(PlayerOrders store, ServerPlayer player, UUID id) {
        var claim = store.claims.stream().filter(entry -> entry.id().equals(id) && entry.recipient().equals(player.getUUID()))
                .findFirst().orElse(null);
        require(claim != null, "gone");
        var inventory = player.getInventory();
        var item = claim.item();
        int remaining = item.getCount();
        for (int slot = 0; slot < CARRY_SLOTS && remaining > 0; slot++) {
            var stack = inventory.getItem(slot);
            if (stack.isEmpty()) remaining -= item.getMaxStackSize();
            else if (ItemStack.isSameItemSameComponents(stack, item)) remaining -= item.getMaxStackSize() - stack.getCount();
        }
        require(remaining <= 0, "inventory_full");
        inventory.add(item.copy());
        store.claims.remove(claim);
        store.setDirty();
        return "claim";
    }

    private static JsonObject snapshot(PlayerOrders store, ServerPlayer player, String status) {
        var result = new JsonObject();
        result.addProperty("status", status);
        var who = player.getUUID();
        result.addProperty("offerCount", countOffers(store, who));
        var inventory = player.getInventory();
        long now = System.currentTimeMillis();
        var orders = new JsonArray();
        for (var order : new ArrayList<>(store.orders.values()).reversed()) {
            var assignment = order.assignment().orElse(null);
            boolean owner = order.owner().equals(who);
            boolean courier = assignment != null && assignment.courier().equals(who);
            if (assignment != null && !owner && !courier) continue;
            var row = summarize(order, who, order.payment());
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
            available.add(entry);
        }
        result.add("inventory", available);
        var claims = new JsonArray();
        store.claims.stream().filter(entry -> entry.recipient().equals(who)).limit(40).forEach(entry -> {
            var row = describe(entry.item());
            row.addProperty("id", entry.id().toString());
            claims.add(row);
        });
        result.add("claims", claims);
        result.add("position", position(GlobalPos.of(player.level().dimension(), player.blockPosition())));
        var worlds = new JsonArray();
        player.server.levelKeys().forEach(key -> worlds.add(key.location().toString()));
        result.add("worlds", worlds);
        return result;
    }

    private static JsonObject summarize(Order order, UUID player, ItemStack payment) {
        var row = new JsonObject();
        row.addProperty("id", order.id().toString());
        row.addProperty("kind", order.kind().name().toLowerCase(Locale.ROOT));
        row.addProperty("author", order.author());
        row.addProperty("note", order.note());
        row.addProperty("mine", order.owner().equals(player));
        row.add("goods", describe(order.goods()));
        row.add("payment", describe(payment));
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

    private static void require(boolean valid, String reason) {
        if (!valid) throw new Rejected(reason);
    }

    private static final class Rejected extends RuntimeException {
        Rejected(String reason) { super(reason, null, false, false); }
    }
}
