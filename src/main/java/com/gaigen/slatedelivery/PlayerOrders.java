package com.gaigen.slatedelivery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.UUID;

final class PlayerOrders extends SavedData {
    private static final Factory<PlayerOrders> FACTORY = new Factory<>(PlayerOrders::new, PlayerOrders::load, null);
    private static final int ARCHIVE_LIMIT = 512;
    final LinkedHashMap<UUID, Order> orders = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Archive> archive = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Offer> offers = new LinkedHashMap<>();
    final ArrayList<Claim> claims = new ArrayList<>();
    private final LinkedHashSet<UUID> published = new LinkedHashSet<>();

    static PlayerOrders get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "slate_delivery_board");
    }

    enum Kind { DELIVERY, BUY, SELL }
    enum Outcome { COMPLETED, CANCELLED }

    record Route(GlobalPos from, GlobalPos to) {
        static final Codec<Route> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GlobalPos.CODEC.fieldOf("from").forGetter(Route::from),
                GlobalPos.CODEC.fieldOf("to").forGetter(Route::to)
        ).apply(instance, Route::new));
    }

    record Assignment(UUID courier, Optional<UUID> parcel, long pickedAt, String courierName) {
        static final Codec<Assignment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("courier").forGetter(Assignment::courier),
                UUIDUtil.CODEC.optionalFieldOf("parcel").forGetter(Assignment::parcel),
                Codec.LONG.optionalFieldOf("picked_at", 0L).forGetter(Assignment::pickedAt),
                Codec.STRING.optionalFieldOf("courier_name", "").forGetter(Assignment::courierName)
        ).apply(instance, Assignment::new));

        Assignment withParcel(UUID token, long now) {
            return new Assignment(courier, Optional.of(token), pickedAt == 0 ? now : pickedAt, courierName);
        }
    }

    record Archive(Order order, Outcome outcome, long closedAt, Optional<UUID> counterpart, String counterpartName,
                   Optional<ItemStack> agreedPayment) {
        static final Codec<Archive> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Order.CODEC.fieldOf("order").forGetter(Archive::order),
                Codec.STRING.fieldOf("outcome").xmap(Outcome::valueOf, Outcome::name).forGetter(Archive::outcome),
                Codec.LONG.fieldOf("closed_at").forGetter(Archive::closedAt),
                UUIDUtil.CODEC.optionalFieldOf("counterpart").forGetter(Archive::counterpart),
                Codec.STRING.optionalFieldOf("counterpart_name", "").forGetter(Archive::counterpartName),
                ItemStack.STRICT_CODEC.optionalFieldOf("agreed_payment").forGetter(Archive::agreedPayment)
        ).apply(instance, Archive::new));

        boolean visibleTo(UUID player) { return order.owner().equals(player) || counterpart.filter(player::equals).isPresent(); }
        ItemStack payment() { return agreedPayment.orElse(order.payment()); }
    }

    record Order(UUID id, UUID owner, String author, String note, Kind kind, ItemStack goods, ItemStack payment,
                 Optional<Route> route, Optional<Assignment> assignment) {
        static final Codec<Order> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Order::id),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Order::owner),
                Codec.STRING.fieldOf("author").forGetter(Order::author),
                Codec.STRING.fieldOf("note").forGetter(Order::note),
                Codec.STRING.fieldOf("kind").xmap(Kind::valueOf, Kind::name).forGetter(Order::kind),
                ItemStack.STRICT_CODEC.fieldOf("goods").forGetter(Order::goods),
                ItemStack.STRICT_CODEC.fieldOf("payment").forGetter(Order::payment),
                Route.CODEC.optionalFieldOf("route").forGetter(Order::route),
                Assignment.CODEC.optionalFieldOf("assignment").forGetter(Order::assignment)
        ).apply(instance, Order::new));

        Order withAssignment(Assignment value) {
            return new Order(id, owner, author, note, kind, goods, payment, route, Optional.ofNullable(value));
        }
    }

    record Claim(UUID id, UUID recipient, ItemStack item) {
        static final Codec<Claim> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Claim::id),
                UUIDUtil.CODEC.fieldOf("recipient").forGetter(Claim::recipient),
                ItemStack.STRICT_CODEC.fieldOf("item").forGetter(Claim::item)
        ).apply(instance, Claim::new));
    }

    record Offer(UUID id, UUID order, UUID buyer, String bidder, ItemStack payment) {
        static final Codec<Offer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Offer::id),
                UUIDUtil.CODEC.fieldOf("order").forGetter(Offer::order),
                UUIDUtil.CODEC.fieldOf("buyer").forGetter(Offer::buyer),
                Codec.STRING.fieldOf("bidder").forGetter(Offer::bidder),
                ItemStack.STRICT_CODEC.fieldOf("payment").forGetter(Offer::payment)
        ).apply(instance, Offer::new));
    }

    void credit(UUID player, ItemStack item) {
        claims.add(new Claim(UUID.randomUUID(), player, item.copy()));
    }

    boolean wasPublished(UUID id) { return published.contains(id); }

    void publish(Order order) {
        orders.put(order.id(), order);
        published.add(order.id());
        if (published.size() > 4096) published.removeFirst();
        setDirty();
    }

    void archive(Archive entry) {
        archive.put(entry.order().id(), entry);
        if (archive.size() > ARCHIVE_LIMIT) archive.pollFirstEntry();
        setDirty();
    }

    private static PlayerOrders load(CompoundTag tag, HolderLookup.Provider registries) {
        var store = new PlayerOrders();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        var logger = LoggerFactory.getLogger(DeliveryMod.ID);
        if (tag.contains("orders")) {
            Order.CODEC.listOf().parse(ops, tag.get("orders")).resultOrPartial(logger::error)
                    .ifPresent(list -> list.forEach(order -> store.loadActive(order)));
        }
        if (tag.contains("archive")) {
            Archive.CODEC.listOf().parse(ops, tag.get("archive")).resultOrPartial(logger::error)
                    .ifPresent(list -> list.forEach(entry -> store.archive.put(entry.order().id(), entry)));
        }
        if (tag.contains("claims")) {
            Claim.CODEC.listOf().parse(ops, tag.get("claims")).resultOrPartial(logger::error).ifPresent(store.claims::addAll);
        }
        if (tag.contains("offers")) {
            Offer.CODEC.listOf().parse(ops, tag.get("offers")).resultOrPartial(logger::error)
                    .ifPresent(list -> list.forEach(offer -> store.offers.put(offer.id(), offer)));
        }
        if (tag.contains("published")) {
            UUIDUtil.CODEC.listOf().parse(ops, tag.get("published")).resultOrPartial(logger::error).ifPresent(store.published::addAll);
        }
        return store;
    }

    private void loadActive(Order order) {
        var assignment = order.assignment().orElse(null);
        // Existing worlds may contain a parcel that was issued before the grace period existed.
        if (assignment != null && assignment.parcel().isPresent() && assignment.pickedAt() == 0) {
            order = order.withAssignment(assignment.withParcel(assignment.parcel().get(), System.currentTimeMillis()));
            setDirty();
        }
        orders.put(order.id(), order);
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        tag.put("orders", Order.CODEC.listOf().encodeStart(ops, new ArrayList<>(orders.values())).getOrThrow());
        tag.put("archive", Archive.CODEC.listOf().encodeStart(ops, new ArrayList<>(archive.values())).getOrThrow());
        tag.put("claims", Claim.CODEC.listOf().encodeStart(ops, claims).getOrThrow());
        tag.put("offers", Offer.CODEC.listOf().encodeStart(ops, new ArrayList<>(offers.values())).getOrThrow());
        tag.put("published", UUIDUtil.CODEC.listOf().encodeStart(ops, new ArrayList<>(published)).getOrThrow());
        return tag;
    }
}
