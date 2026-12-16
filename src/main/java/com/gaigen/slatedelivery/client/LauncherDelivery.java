package com.gaigen.slatedelivery.client;

import com.gaigen.slatedelivery.BoardPackets;
import com.gaigen.slatedelivery.DeliveryPackets.Action;
import com.gaigen.slatedelivery.DeliveryPackets.Feedback;
import com.gaigen.slatedelivery.DeliveryPackets.Stage;
import com.gaigen.slatedelivery.DeliveryPackets.View;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import java.util.function.Predicate;

import static com.gaigen.slatedelivery.DeliveryMod.dimensionName;
import static com.gaigen.slatedelivery.DeliveryMod.text;

/** Supplies Delivery data to the app mounted in Pocket Slate's launcher. */
public final class LauncherDelivery {
    private static final String OPEN_MODULE = "changed(\"module.open\", { app: apps[view].addon }).catch(reportFailure);";
    private static final Gson JSON = new Gson();
    private static final View UNAVAILABLE = new View(Stage.UNAVAILABLE, null, false, Feedback.NONE);
    private static Session session;

    private LauncherDelivery() {}

    public interface Surface {
        void slateDelivery$send(String event, JsonElement value);
    }

    public static CharSequence extendPage(CharSequence original) {
        String html = original.toString();
        int body = html.lastIndexOf("</body>");
        if (body < 0 || !html.contains(OPEN_MODULE) || Markup.HTML.isEmpty()) return original;
        html = html.substring(0, body) + Markup.HTML + html.substring(body);
        return html.replace(OPEN_MODULE,
                "if (!window.dispatchEvent(new CustomEvent('slate-delivery-open', {cancelable:true, detail:apps[view].addon}))) return;\n      "
                        + OPEN_MODULE);
    }

    static void tick(Minecraft client) {
        if (session == null) return;
        if (client.screen != session.owner) session = null;
        else session.tick();
    }

    static boolean allowKey(Screen screen, int key) {
        if (key != GLFW.GLFW_KEY_ESCAPE || session == null || session.owner != screen || !session.open) return true;
        session.send("slate-delivery-close", new JsonObject());
        return false;
    }

    public static CompletionStage<String> query(String message, Predicate<Screen> ownsScreen) {
        var client = Minecraft.getInstance();
        return client.submit(() -> {
            var screen = client.screen;
            if (!(screen instanceof Surface) || !ownsScreen.test(screen)) return "{}";
            try {
                var request = JsonParser.parseString(message).getAsJsonObject();
                String op = request.get("op").getAsString();
                if (session == null || session.owner != screen) session = new Session(screen);
                return switch (op) {
                    case "prepare", "open" -> {
                        if (op.equals("open")) session.open = true;
                        session.refresh();
                        DeliveryClient.board("{\"op\":\"offer_notices\"}");
                        yield session.boot(client).toString();
                    }
                    case "close" -> {
                        session.close();
                        yield "{}";
                    }
                    case "perform" -> {
                        session.perform(request.get("stage").getAsString());
                        yield session.state().toString();
                    }
                    case "board" -> session.open && DeliveryClient.board(request.getAsJsonObject("request").toString())
                            ? "{\"sent\":true}" : "{}";
                    case "items" -> session.open ? session.catalog.browse(client, request, session.inventory).toString() : "{}";
                    default -> "{}";
                };
            } catch (RuntimeException invalid) {
                return "{}";
            }
        });
    }

    static void updateBoard(Screen screen, String message) {
        if (session == null || session.owner != screen) return;
        try {
            var board = JsonParser.parseString(message).getAsJsonObject();
            if (board.has("offerCount")) session.send("slate-delivery-offers", board.get("offerCount"));
            if (board.has("activityCount")) session.send("slate-delivery-activity-count", board.get("activityCount"));
            if (!session.open || !board.has("orders")) return;
            for (String section : new String[]{"orders", "archive"}) {
                if (!board.has(section)) continue;
                for (var order : board.getAsJsonArray(section)) {
                    var row = order.getAsJsonObject();
                    localizeItem(row.getAsJsonObject("goods"));
                    if (row.has("payment")) localizeItem(row.getAsJsonObject("payment"));
                    if (row.has("offers")) {
                        for (var offer : row.getAsJsonArray("offers")) localizeItem(offer.getAsJsonObject().getAsJsonObject("payment"));
                    }
                }
            }
            for (var entry : board.getAsJsonArray("inventory")) localizeItem(entry.getAsJsonObject());
            for (var entry : board.getAsJsonArray("claims")) localizeItem(entry.getAsJsonObject());
            if (board.has("activity")) {
                for (var entry : board.getAsJsonArray("activity")) {
                    var row = entry.getAsJsonObject();
                    localizeItem(row.getAsJsonObject("item"));
                    if (row.has("payment")) localizeItem(row.getAsJsonObject("payment"));
                    for (var pickup : row.getAsJsonArray("pickups")) localizeItem(pickup.getAsJsonObject());
                }
            }
            session.inventory = board.getAsJsonArray("inventory");
            session.send("slate-delivery-board", board);
        } catch (RuntimeException invalid) {
            LoggerFactory.getLogger("slate-delivery").debug("Invalid order board snapshot", invalid);
        }
    }

    static void updateInspection(Minecraft client, BoardPackets.Inspection inspected) {
        if (session == null || session.owner != client.screen || !session.open) return;
        var result = new JsonObject();
        result.addProperty("sequence", inspected.sequence());
        var stack = inspected.item();
        if (!stack.isEmpty()) {
            result.addProperty("count", stack.getCount());
            result.addProperty("name", stack.getHoverName().getString());
            var icon = session.catalog.thumbnail(client, stack);
            if (!icon.isEmpty()) result.addProperty("icon", icon);
            try {
                var tooltip = new ArrayList<>(stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.Default.NORMAL));
                // The item name is displayed alongside the icon at the head of the inspection.
                if (!tooltip.isEmpty() && tooltip.getFirst().getString().equals(stack.getHoverName().getString())) tooltip.removeFirst();
                if (stack.isDamageableItem()) {
                    tooltip.add(Component.translatable("item.durability", stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage()));
                }
                var lines = new JsonArray();
                for (var component : tooltip.stream().limit(60).toList()) {
                    var segments = new JsonArray();
                    component.visit((style, contents) -> {
                        if (segments.size() >= 40) return Optional.of(false);
                        var segment = new JsonObject();
                        segment.addProperty("text", contents.substring(0, Math.min(256, contents.length())));
                        if (style.getColor() != null) segment.addProperty("color", style.getColor().getValue());
                        if (style.isBold()) segment.addProperty("bold", true);
                        if (style.isItalic()) segment.addProperty("italic", true);
                        if (style.isUnderlined()) segment.addProperty("underlined", true);
                        segments.add(segment);
                        return Optional.empty();
                    }, Style.EMPTY);
                    lines.add(segments);
                }
                result.add("lines", lines);
            } catch (RuntimeException incompatibleTooltip) {
                LoggerFactory.getLogger("slate-delivery").debug("Could not display a modded item tooltip", incompatibleTooltip);
            }
        }
        session.send("slate-delivery-inspection", result);
    }

    private static void localizeItem(JsonObject item) {
        if (!item.has("name")) item.addProperty("name", Component.translatable(item.get("key").getAsString()).getString());
    }

    static void update(Screen screen, View view) {
        if (session == null || session.owner != screen) return;
        session.view = view;
        session.waiting = 0;
        if (view.feedback() != Feedback.NONE) {
            session.feedback = view.feedback();
            session.feedbackTicks = 60;
        }
        session.publish();
    }

    private static final class Session {
        final Screen owner;
        final ItemCatalog catalog = new ItemCatalog();
        JsonArray inventory = new JsonArray();
        boolean open;
        View view;
        JsonObject lastState;
        Feedback feedback = Feedback.NONE;
        int feedbackTicks;
        int waiting;
        int ticks;
        int initialWait;

        Session(Screen owner) { this.owner = owner; }

        void close() {
            open = false;
            feedback = Feedback.NONE;
            feedbackTicks = 0;
        }

        void refresh() {
            if (waiting != 0) return;
            if (!DeliveryClient.request(Action.VIEW)) view = UNAVAILABLE;
            else if (view == null && initialWait == 0) initialWait = 60;
        }

        void tick() {
            if (initialWait > 0 && --initialWait == 0 && view == null) {
                view = UNAVAILABLE;
                publish();
            }
            if (feedbackTicks > 0 && --feedbackTicks == 0) {
                feedback = Feedback.NONE;
                publish();
            }
            if (waiting > 0 && --waiting == 0) publish();
            if (open && ++ticks % 20 == 0) refresh();
        }

        void perform(String expected) {
            if (!open || view == null || !view.ready() || waiting != 0 || !key(view.stage()).equals(expected)) return;
            Action action = switch (view.stage()) {
                case AVAILABLE -> Action.ACCEPT;
                case PICKUP, RECOVER -> Action.PICK_UP;
                case DROPOFF -> Action.DELIVER;
                default -> Action.VIEW;
            };
            if (action != Action.VIEW && DeliveryClient.request(action)) {
                waiting = 60;
                feedback = Feedback.NONE;
            }
        }

        void publish() {
            var state = state();
            if (state.equals(lastState)) return;
            lastState = state;
            send("slate-delivery-state", state);
        }

        void send(String event, JsonElement state) { ((Surface) owner).slateDelivery$send(event, state); }

        JsonObject boot(Minecraft client) {
            var boot = new JsonObject();
            boot.addProperty("lang", client.options.languageCode.replace('_', '-'));
            boot.addProperty("title", text("title").getString());
            boot.addProperty("back", Component.translatable("gui.back").getString());
            boot.addProperty("pickup", text("pickup").getString());
            boot.addProperty("dropoff", text("dropoff").getString());
            boot.addProperty("reward", text("web.reward").getString());
            boot.addProperty("boardAvailable", DeliveryClient.boardAvailable());
            boot.add("state", state());
            return boot;
        }

        JsonObject state() {
            var result = new JsonObject();
            if (view == null) return result;
            var stage = view.stage();
            result.addProperty("stage", key(stage));
            result.addProperty("headline", text("web.step." + key(stage)).getString());
            if (view.route() == null) return result;
            result.add("pickup", stop(view.route().pickup()));
            result.add("dropoff", stop(view.route().dropoff()));
            var reward = view.route().reward();
            result.addProperty("reward", text("reward", reward.getCount(), reward.getHoverName()).getString());
            if (stage == Stage.COMPLETE) return result;
            result.addProperty("ready", view.ready());
            result.addProperty("action", text("action." + key(stage)).getString());
            if (feedback != Feedback.NONE) result.addProperty("hint", text("feedback." + key(feedback)).getString());
            else if (!view.ready()) result.addProperty("hint", text("near_stop").getString());
            return result;
        }
    }

    private static JsonObject stop(GlobalPos stop) {
        var result = new JsonObject();
        var pos = stop.pos();
        result.addProperty("coords", pos.getX() + " · " + pos.getY() + " · " + pos.getZ());
        result.addProperty("world", dimensionName(stop).getString());
        return result;
    }

    private static String key(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }

    private static final class Markup {
        static final String HTML = load();

        private static String load() {
            try {
                String document = read("index.html").replace("/*STYLE*/", read("delivery.css"))
                        .replace("/*SCRIPT*/", read("delivery.js") + "\n" + read("board.js"));
                return read("launcher.html").replace("/*DELIVERY_FRAME*/null", JSON.toJson(document));
            } catch (IOException failure) {
                LoggerFactory.getLogger("slate-delivery").warn("Could not load the Delivery interface", failure);
                return "";
            }
        }

        private static String read(String name) throws IOException {
            String path = "/assets/slate_delivery/web/" + name;
            try (var input = LauncherDelivery.class.getResourceAsStream(path)) {
                if (input == null) throw new IOException("Missing " + path);
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
    }
}
