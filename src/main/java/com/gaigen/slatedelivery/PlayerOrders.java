package com.gaigen.slatedelivery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

final class PlayerOrders extends SavedData {
    private static final Factory<PlayerOrders> FACTORY = new Factory<>(PlayerOrders::new, PlayerOrders::load, null);
    private static final int ARCHIVE_LIMIT = 512;
    final LinkedHashMap<UUID, Order> orders = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Archive> archive = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Offer> offers = new LinkedHashMap<>();
    final LinkedHashMap<UUID, CoinMove> coinMoves = new LinkedHashMap<>();
    final ArrayList<Claim> claims = new ArrayList<>();
    private final LinkedHashSet<UUID> published = new LinkedHashSet<>();
    private final LinkedHashMap<UUID, Activity> activities = new LinkedHashMap<>();
    private final HashMap<UUID, ArrayList<Activity>> activityByPlayer = new HashMap<>();
    private final HashMap<UUID, Long> activityReadThrough = new HashMap<>();
    private long activitySequence;

    static PlayerOrders get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "slate_delivery_board");
    }

    enum Kind { DELIVERY, BUY, SELL }
    enum Outcome { COMPLETED, CANCELLED }

    record Party(UUID player, String name) {
        static final Codec<Party> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Party::player), Codec.STRING.fieldOf("name").forGetter(Party::name)
        ).apply(instance, Party::new));
    }

    record Activity(UUID id, long sequence, long time, UUID listing, Kind kind, String title, Party author, Optional<Party> other,
                    ItemStack item, int quantity, long coinUnits, Optional<ItemStack> payment, boolean closed, boolean cancelled,
                    List<UUID> pickups, Optional<UUID> receipt) {
        static final Codec<Activity> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Activity::id),
                Codec.LONG.fieldOf("sequence").forGetter(Activity::sequence),
                Codec.LONG.fieldOf("time").forGetter(Activity::time),
                UUIDUtil.CODEC.fieldOf("listing").forGetter(Activity::listing),
                Codec.STRING.xmap(Kind::valueOf, Kind::name).fieldOf("kind").forGetter(Activity::kind),
                Codec.STRING.fieldOf("title").forGetter(Activity::title),
                Party.CODEC.fieldOf("author").forGetter(Activity::author),
                Party.CODEC.optionalFieldOf("other").forGetter(Activity::other),
                ItemStack.STRICT_CODEC.fieldOf("item").forGetter(Activity::item),
                Codec.INT.fieldOf("quantity").forGetter(Activity::quantity),
                Codec.LONG.fieldOf("coin_units").forGetter(Activity::coinUnits),
                ItemStack.STRICT_CODEC.optionalFieldOf("payment").forGetter(Activity::payment),
                Codec.BOOL.fieldOf("closed").forGetter(Activity::closed),
                Codec.BOOL.fieldOf("cancelled").forGetter(Activity::cancelled),
                UUIDUtil.CODEC.listOf().fieldOf("pickups").forGetter(Activity::pickups),
                UUIDUtil.CODEC.optionalFieldOf("receipt").forGetter(Activity::receipt)
        ).apply(instance, Activity::new));
    }

    private record ActivityRead(UUID player, long sequence) {
        static final Codec<ActivityRead> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("player").forGetter(ActivityRead::player),
                Codec.LONG.fieldOf("sequence").forGetter(ActivityRead::sequence)
        ).apply(instance, ActivityRead::new));
    }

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

    record BulkTrade(int total, int filled, long unitPrice) {
        static final Codec<BulkTrade> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("total").forGetter(BulkTrade::total),
                Codec.INT.fieldOf("filled").forGetter(BulkTrade::filled),
                Codec.LONG.fieldOf("unit_price").forGetter(BulkTrade::unitPrice)
        ).apply(instance, BulkTrade::new));

        int remaining() { return total - filled; }
    }

    record Order(UUID id, UUID owner, String author, String note, Kind kind, ItemStack goods, ItemStack payment,
                 Optional<Route> route, Optional<Assignment> assignment, long coinPrice, Optional<BulkTrade> bulk) {
        static final Codec<Order> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Order::id),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Order::owner),
                Codec.STRING.fieldOf("author").forGetter(Order::author),
                Codec.STRING.fieldOf("note").forGetter(Order::note),
                Codec.STRING.fieldOf("kind").xmap(Kind::valueOf, Kind::name).forGetter(Order::kind),
                ItemStack.STRICT_CODEC.fieldOf("goods").forGetter(Order::goods),
                ItemStack.STRICT_CODEC.optionalFieldOf("payment", ItemStack.EMPTY).forGetter(Order::payment),
                Route.CODEC.optionalFieldOf("route").forGetter(Order::route),
                Assignment.CODEC.optionalFieldOf("assignment").forGetter(Order::assignment),
                Codec.LONG.optionalFieldOf("coin_price", 0L).forGetter(Order::coinPrice),
                BulkTrade.CODEC.optionalFieldOf("bulk").forGetter(Order::bulk),
                BulkTrade.CODEC.optionalFieldOf("bulk_buy").forGetter((Order order) -> Optional.empty())
        ).apply(instance, (id, owner, author, note, kind, goods, payment, route, assignment, price, bulk, oldBulk) ->
                new Order(id, owner, author, note, kind, goods, payment, route, assignment, price, bulk.or(() -> oldBulk))));

        Order withAssignment(Assignment value) {
            return new Order(id, owner, author, note, kind, goods, payment, route, Optional.ofNullable(value), coinPrice, bulk);
        }

        Order withFill(int quantity) {
            var trade = bulk.orElseThrow();
            return new Order(id, owner, author, note, kind, goods, payment, route, assignment, coinPrice,
                    Optional.of(new BulkTrade(trade.total, trade.filled + quantity, trade.unitPrice)));
        }

        boolean usesCoins() { return coinPrice > 0 || bulk.isPresent(); }
        boolean usesReserve() { return usesCoins() && kind != Kind.SELL; }
    }

    // Paired with a receipt in the same player save as the removed inventory stack.
    record CoinMove(UUID listing, UUID id, UUID player, int quantity) {
        static final Codec<CoinMove> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("listing").forGetter(CoinMove::listing),
                UUIDUtil.CODEC.fieldOf("id").forGetter(CoinMove::id),
                UUIDUtil.CODEC.fieldOf("player").forGetter(CoinMove::player),
                Codec.INT.optionalFieldOf("quantity", 0).forGetter(CoinMove::quantity)
        ).apply(instance, CoinMove::new));
    }

    record Pickup(UUID receipt, int quantity) {
        static final Codec<Pickup> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("receipt").forGetter(Pickup::receipt),
                Codec.INT.fieldOf("quantity").forGetter(Pickup::quantity)
        ).apply(instance, Pickup::new));
    }

    record Claim(UUID id, UUID recipient, ItemStack item, int quantity, Optional<Pickup> pickup) {
        static final Codec<Claim> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Claim::id),
                UUIDUtil.CODEC.fieldOf("recipient").forGetter(Claim::recipient),
                ItemStack.STRICT_CODEC.fieldOf("item").forGetter(Claim::item),
                Codec.INT.optionalFieldOf("quantity", 0).forGetter(Claim::quantity),
                Pickup.CODEC.optionalFieldOf("pickup").forGetter(Claim::pickup)
        ).apply(instance, Claim::new));

        int amount() { return quantity == 0 ? item.getCount() : quantity; }
        Claim withPickup(Pickup value) { return new Claim(id, recipient, item, quantity, Optional.ofNullable(value)); }
        Claim withRemaining(int amount) { return new Claim(id, recipient, item.copyWithCount(1), amount, Optional.empty()); }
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

    UUID credit(UUID player, ItemStack item) {
        var id = UUID.randomUUID();
        claims.add(new Claim(id, player, item.copy(), 0, Optional.empty()));
        return id;
    }

    UUID credit(UUID player, ItemStack item, int quantity) {
        if (quantity <= 0) return null;
        var id = UUID.randomUUID();
        claims.add(new Claim(id, player, item.copyWithCount(1), quantity, Optional.empty()));
        return id;
    }

    Activity recordActivity(UUID id, Order order, Party other, int quantity, long coinUnits, ItemStack payment,
                            boolean closed, boolean cancelled, List<UUID> pickups, UUID receipt) {
        var entry = new Activity(id, ++activitySequence, System.currentTimeMillis(), order.id(), order.kind(), order.note(),
                new Party(order.owner(), order.author()), Optional.ofNullable(other), order.goods().copyWithCount(1), quantity,
                coinUnits, Optional.ofNullable(payment).filter(item -> !item.isEmpty()).map(ItemStack::copy), closed, cancelled,
                List.copyOf(pickups), Optional.ofNullable(receipt));
        if (!indexActivity(entry)) return null;
        setDirty();
        return entry;
    }

    private boolean indexActivity(Activity entry) {
        if (activities.putIfAbsent(entry.id(), entry) != null) return false;
        activitySequence = Math.max(activitySequence, entry.sequence());
        activityByPlayer.computeIfAbsent(entry.author().player(), ignored -> new ArrayList<>()).add(entry);
        entry.other().filter(other -> !other.player().equals(entry.author().player()))
                .ifPresent(other -> activityByPlayer.computeIfAbsent(other.player(), ignored -> new ArrayList<>()).add(entry));
        return true;
    }

    List<Activity> activity(UUID player) {
        var entries = activityByPlayer.get(player);
        return entries == null ? List.of() : entries;
    }

    long readThrough(UUID player) { return activityReadThrough.getOrDefault(player, 0L); }

    int unreadActivity(UUID player) {
        var entries = activity(player);
        return entries.size() - activityEnd(entries, readThrough(player));
    }

    void readActivity(UUID player, long through) {
        var entries = activity(player);
        if (entries.isEmpty()) return;
        var next = Math.min(through, entries.getLast().sequence());
        if (next > readThrough(player)) {
            activityReadThrough.put(player, next);
            setDirty();
        }
    }

    static int activityEnd(List<Activity> entries, long through) {
        int first = 0;
        int end = entries.size();
        while (first < end) {
            int middle = (first + end) / 2;
            if (entries.get(middle).sequence() <= through) first = middle + 1;
            else end = middle;
        }
        return first;
    }

    boolean movingItems(UUID player) {
        return coinMoves.values().stream().anyMatch(move -> move.player().equals(player)) ||
                claims.stream().anyMatch(claim -> claim.recipient().equals(player) && claim.pickup().isPresent());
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

    boolean saveCoinOrders(MinecraftServer server) {
        if (!isDirty()) return true;
        try {
            var folder = Files.createDirectories(server.getWorldPath(LevelResource.ROOT).resolve("data"));
            var tag = new CompoundTag();
            tag.put("data", save(new CompoundTag(), server.registryAccess()));
            NbtUtils.addCurrentDataVersion(tag);
            var temporary = Files.createTempFile(folder, "slate-delivery-sale-", ".tmp");
            try {
                NbtIo.writeCompressed(tag, temporary);
                Files.move(temporary, folder.resolve("slate_delivery_board.dat"), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException | RuntimeException failure) {
                try { Files.deleteIfExists(temporary); }
                catch (IOException cleanup) { failure.addSuppressed(cleanup); }
                throw failure;
            }
            setDirty(false);
            return true;
        } catch (IOException | RuntimeException failure) {
            LoggerFactory.getLogger(DeliveryMod.ID).warn("Could not save the marketplace before payment", failure);
            return false;
        }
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
        if (tag.contains("coin_moves")) {
            CoinMove.CODEC.listOf().parse(ops, tag.get("coin_moves")).resultOrPartial(logger::error)
                    .ifPresent(list -> list.forEach(move -> store.coinMoves.put(move.listing(), move)));
        }
        if (tag.contains("activity")) {
            Activity.CODEC.listOf().parse(ops, tag.get("activity")).resultOrPartial(logger::error)
                    .ifPresent(list -> list.forEach(store::indexActivity));
        }
        if (tag.contains("activity_read")) {
            ActivityRead.CODEC.listOf().parse(ops, tag.get("activity_read")).resultOrPartial(logger::error)
                    .ifPresent(list -> list.forEach(read -> store.readActivity(read.player(), read.sequence())));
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
        tag.put("coin_moves", CoinMove.CODEC.listOf().encodeStart(ops, new ArrayList<>(coinMoves.values())).getOrThrow());
        tag.put("activity", Activity.CODEC.listOf().encodeStart(ops, new ArrayList<>(activities.values())).getOrThrow());
        var reads = activityReadThrough.entrySet().stream().map(entry -> new ActivityRead(entry.getKey(), entry.getValue())).toList();
        tag.put("activity_read", ActivityRead.CODEC.listOf().encodeStart(ops, reads).getOrThrow());
        tag.put("published", UUIDUtil.CODEC.listOf().encodeStart(ops, new ArrayList<>(published)).getOrThrow());
        return tag;
    }
}
