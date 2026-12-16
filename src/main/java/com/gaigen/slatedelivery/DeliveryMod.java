package com.gaigen.slatedelivery;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.UUID;

import static com.gaigen.slatedelivery.DeliveryPackets.*;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class DeliveryMod {
    public static final String ID = "slate_delivery";
    private static final ResourceLocation PHONE_ID = ResourceLocation.parse("retroconsole_media:phone");
    private static final String PARCEL_TOKEN = "DeliveryToken";
    private static final SimpleCommandExceptionType SAME_STOP =
            new SimpleCommandExceptionType(text("command.same_stop"));
    private static final SimpleCommandExceptionType INVALID_REWARD =
            new SimpleCommandExceptionType(text("command.invalid_reward"));
    private static Item parcelItem;

    private DeliveryMod() {}

    static Item createParcelItem() {
        return parcelItem = new Item(new Item.Properties().stacksTo(1));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    public static Component text(String key, Object... args) {
        return Component.translatable(ID + "." + key, args);
    }

    public static Component dimensionName(GlobalPos point) {
        var dimension = point.dimension().location();
        return switch (dimension.toString()) {
            case "minecraft:overworld", "minecraft:the_nether", "minecraft:the_end" ->
                    text("dimension." + dimension.getPath());
            default -> Component.translatableWithFallback("dimension." + dimension.toLanguageKey(), dimension.toString());
        };
    }

    static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registryAccess) {
        var count = argument("count", IntegerArgumentType.integer(1, 99)).executes(context -> {
            var item = ItemArgument.getItem(context, "item");
            var stack = item.createItemStack(IntegerArgumentType.getInteger(context, "count"), true);
            return setReward(context.getSource(), stack);
        });
        var reward = literal("reward").then(argument("item", ItemArgument.item(registryAccess)).then(count));
        dispatcher.register(literal("slatedelivery").requires(source -> source.hasPermission(2))
                .then(literal("pickup").executes(context -> setStop(context.getSource(), true)))
                .then(literal("dropoff").executes(context -> setStop(context.getSource(), false)))
                .then(reward));
    }

    static void receive(ServerPlayer player, Request request) {
        if (DeliveryPlatform.canSend(player, View.TYPE)) {
            DeliveryPlatform.send(player, handle(player, request.action()));
        }
    }

    private static int setStop(CommandSourceStack source, boolean pickup) throws CommandSyntaxException {
        var pos = BlockPos.containing(source.getPosition());
        var stop = GlobalPos.of(source.getLevel().dimension(), pos);
        if (!DeliverySettings.get(source.getServer()).setStop(pickup, stop)) throw SAME_STOP.create();
        source.sendSuccess(() -> text(pickup ? "command.pickup" : "command.dropoff",
                pos.getX(), pos.getY(), pos.getZ()), true);
        return 1;
    }

    private static int setReward(CommandSourceStack source, ItemStack stack) throws CommandSyntaxException {
        if (stack.isEmpty() || stack.is(parcelItem)) throw INVALID_REWARD.create();
        DeliverySettings.get(source.getServer()).setReward(stack);
        source.sendSuccess(() -> text("command.reward", stack.getCount(), stack.getHoverName()), true);
        return 1;
    }

    static View handle(ServerPlayer player, Action action) {
        var progress = DeliveryPlatform.progress(player);
        var route = progress == null ? DeliverySettings.get(player.server).route() : progress.route();
        var before = view(player, progress, route, Feedback.NONE);
        if (action == Action.VIEW) return before;
        if (!holdsPhone(player)) return view(player, progress, route, Feedback.HOLD_PHONE);
        boolean matches = switch (action) {
            case ACCEPT -> before.stage() == Stage.AVAILABLE;
            case PICK_UP -> before.stage() == Stage.PICKUP || before.stage() == Stage.RECOVER;
            case DELIVER -> before.stage() == Stage.DROPOFF;
            default -> false;
        };
        if (!matches) return view(player, progress, route, Feedback.STALE);
        if (!before.ready()) return view(player, progress, route, Feedback.TOO_FAR);

        var inventory = player.getInventory();
        switch (action) {
            case ACCEPT -> progress = DeliveryProgress.accepted(route);
            case PICK_UP -> {
                int slot = inventory.getFreeSlot();
                if (slot < 0) return view(player, progress, route, Feedback.INVENTORY_FULL);
                var token = UUID.randomUUID();
                inventory.setItem(slot, parcel(token));
                progress = progress.carrying(token);
            }
            case DELIVER -> {
                int slot = findParcel(inventory, progress.parcel().orElseThrow());
                // Replacing the parcel with the reward also works with a full inventory.
                inventory.setItem(slot, route.reward().copy());
                progress = progress.finish();
            }
            default -> throw new IllegalStateException("Unexpected delivery action " + action);
        }
        DeliveryPlatform.setProgress(player, progress);
        return view(player, progress, route, Feedback.NONE);
    }

    private static View view(ServerPlayer player, DeliveryProgress progress, DeliveryRoute route, Feedback feedback) {
        if (route == null) return new View(Stage.UNAVAILABLE, null, false, feedback);
        if (progress == null) return new View(Stage.AVAILABLE, route, true, feedback);
        if (progress.completed()) return new View(Stage.COMPLETE, route, false, feedback);
        if (progress.parcel().isEmpty()) return new View(Stage.PICKUP, route, nearby(player, route.pickup()), feedback);
        if (findParcel(player.getInventory(), progress.parcel().get()) < 0) {
            return new View(Stage.RECOVER, route, nearby(player, route.pickup()), feedback);
        }
        return new View(Stage.DROPOFF, route, nearby(player, route.dropoff()), feedback);
    }

    static boolean nearby(ServerPlayer player, GlobalPos point) {
        return player.level().dimension().equals(point.dimension())
                && point.pos().distToCenterSqr(player.position()) <= 16;
    }

    static boolean holdsPhone(ServerPlayer player) {
        return BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).equals(PHONE_ID)
                || BuiltInRegistries.ITEM.getKey(player.getOffhandItem().getItem()).equals(PHONE_ID);
    }

    static boolean isParcel(ItemStack stack) { return stack.is(parcelItem); }

    static ItemStack parcel(UUID token) {
        var stack = new ItemStack(parcelItem);
        var data = new CompoundTag();
        data.putUUID(PARCEL_TOKEN, token);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }

    static int findParcel(Inventory inventory, UUID token) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (!stack.is(parcelItem)) continue;
            var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            if (data.hasUUID(PARCEL_TOKEN) && data.getUUID(PARCEL_TOKEN).equals(token)) return slot;
        }
        return -1;
    }
}
