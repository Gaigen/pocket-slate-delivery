package com.gaigen.slatedelivery.client;

import com.gaigen.slatedelivery.DeliveryPackets.Action;
import com.gaigen.slatedelivery.DeliveryPackets.Feedback;
import com.gaigen.slatedelivery.DeliveryPackets.Stage;
import com.gaigen.slatedelivery.DeliveryPackets.View;
import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneAppView;
import com.retroconsolemedia.api.client.PhoneAppWindow.Bounds;
import com.retroconsolemedia.api.client.PhoneOrientation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

import java.util.Locale;

import static com.gaigen.slatedelivery.DeliveryMod.text;
import static com.gaigen.slatedelivery.DeliveryMod.dimensionName;

final class DeliveryScreen extends Screen implements PhoneAppView, PhoneAppView.Glass, DeliveryClient.Receiver {
    private static final int PAD = 8;
    private final PhoneAppContext phone;
    private final boolean landscape;
    private View view;
    private Bounds bounds;
    private Button actionButton;
    private float scale;
    private int originX;
    private int originY;
    private int panelWidth;
    private int panelHeight;
    private int ticks;
    private int waiting;
    private int feedbackTicks;
    private Component feedback = Component.empty();

    DeliveryScreen(PhoneAppContext phone) {
        super(text("title"));
        this.phone = phone;
        landscape = phone.orientation() == PhoneOrientation.LANDSCAPE;
    }

    @Override
    protected void init() {
        panelWidth = landscape ? 275 : 194;
        panelHeight = landscape ? 144 : 202;
        int fallbackWidth = Math.max(1, Math.min(width - 12, panelWidth));
        int fallbackHeight = Math.max(1, Math.min(height - 12, panelHeight));
        bounds = phone.window() == null
                ? new Bounds((width - fallbackWidth) / 2, (height - fallbackHeight) / 2, fallbackWidth, fallbackHeight)
                : phone.window().viewport(width, height);
        scale = Math.max(.01f, Math.min((float) bounds.width() / panelWidth, (float) bounds.height() / panelHeight));
        originX = bounds.x() + (bounds.width() - px(panelWidth)) / 2;
        originY = bounds.y();
        addRenderableWidget(new PhoneButton(PAD, 3, 21, 17, Component.literal("‹"), this::onClose, false));
        int bottom = Math.round(bounds.height() / scale);
        actionButton = addRenderableWidget(new PhoneButton(PAD, bottom - 25, panelWidth - 2 * PAD,
                19, text("loading"), this::perform, true));
        updateButton();
        if (view == null) DeliveryClient.request(Action.VIEW);
    }

    private int px(int coordinate) {
        return Math.round(coordinate * scale);
    }

    @Override
    public void tick() {
        if (waiting > 0 && --waiting == 0) updateButton();
        if (feedbackTicks > 0 && --feedbackTicks == 0) feedback = Component.empty();
        if (++ticks % 20 == 0 && waiting == 0) DeliveryClient.request(Action.VIEW);
    }

    @Override
    public void update(View update) {
        view = update;
        waiting = 0;
        if (update.feedback() != Feedback.NONE) {
            feedbackTicks = 60;
            feedback = text("feedback." + key(update.feedback()));
        }
        updateButton();
    }

    private void updateButton() {
        if (actionButton == null) return;
        if (view == null || view.stage() == Stage.UNAVAILABLE || view.stage() == Stage.COMPLETE) {
            actionButton.visible = false;
            return;
        }
        actionButton.visible = true;
        actionButton.active = view.ready() && waiting == 0;
        actionButton.setMessage(text(waiting > 0 ? "working" : "action." + key(view.stage())));
    }

    private void perform() {
        if (view == null || !view.ready() || waiting != 0) return;
        Action action = switch (view.stage()) {
            case AVAILABLE -> Action.ACCEPT;
            case PICKUP, RECOVER -> Action.PICK_UP;
            case DROPOFF -> Action.DELIVER;
            default -> Action.VIEW;
        };
        if (action != Action.VIEW && DeliveryClient.request(action)) {
            waiting = 60;
            feedback = Component.empty();
            updateButton();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        var window = phone.window();
        if (window == null) super.renderBackground(graphics, mouseX, mouseY, delta);
        else if (!window.drawAppLayout(graphics, width, height)) {
            if (window.drawLauncher(graphics, width, height)) return;
            window.draw(graphics, width, height);
        }
        var theme = phone.theme().content();
        graphics.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(), phone.theme().display().background());
        graphics.pose().pushPose();
        graphics.pose().translate(originX, originY, 0);
        graphics.pose().scale(scale, scale, 1);
        line(graphics, getTitle(), 36, 8, panelWidth - 45, theme.text());
        graphics.fill(PAD, 24, panelWidth - PAD, 25, theme.subdued());
        if (view == null || view.route() == null) {
            Component message = view == null
                    ? text(ticks >= 60 ? "unavailable" : "loading") : text("step.unavailable");
            graphics.drawWordWrap(font, message, PAD, 35, panelWidth - 2 * PAD, theme.mutedText());
        } else {
            drawRoute(graphics);
        }
        graphics.pose().popPose();
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // Screen.render calls this before drawing widgets. The background is already drawn above.
    }

    private void drawRoute(GuiGraphics graphics) {
        var theme = phone.theme().content();
        var reward = view.route().reward();
        int usable = panelWidth - 2 * PAD;
        line(graphics, text("step." + key(view.stage())), PAD, 31, usable, theme.text());
        if (landscape) {
            int cardWidth = (usable - 4) / 2;
            stop(graphics, "pickup", view.route().pickup(), PAD, 44, cardWidth);
            stop(graphics, "dropoff", view.route().dropoff(), PAD + cardWidth + 4, 44, cardWidth);
        } else {
            stop(graphics, "pickup", view.route().pickup(), PAD, 44, usable);
            stop(graphics, "dropoff", view.route().dropoff(), PAD, 84, usable);
        }
        int y = landscape ? 84 : 126;
        graphics.renderItem(reward, PAD, y);
        line(graphics, text("reward", reward.getCount(), reward.getHoverName()), PAD + 20, y + 4,
                usable - 20, theme.text());
        Component status = feedback;
        if (status.getString().isEmpty() && !view.ready()
                && view.stage() != Stage.COMPLETE) status = text("near_stop");
        line(graphics, status, PAD, y + 19, usable, theme.mutedText());
    }

    private void stop(GuiGraphics graphics, String label, GlobalPos point, int x, int y, int w) {
        var theme = phone.theme().content();
        graphics.fill(x, y, x + w, y + 36, theme.card());
        line(graphics, text(label), x + 5, y + 3, w - 10, theme.text());
        var pos = point.pos();
        line(graphics, text("coordinates", pos.getX(), pos.getY(), pos.getZ()),
                x + 5, y + 14, w - 10, theme.text());
        line(graphics, dimensionName(point), x + 5, y + 25, w - 10, theme.mutedText());
    }

    private void line(GuiGraphics graphics, Component value, int x, int y, int width, int color) {
        if (font.width(value) <= width) graphics.drawString(font, value, x, y, color, false);
        else graphics.drawString(font, font.plainSubstrByWidth(value.getString(), width - font.width("…")) + "…",
                x, y, color, false);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && phone.window() != null && phone.window().homeGesture(width, height, x, y)) {
            onClose();
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public InteractionHand sharedHand() { return phone.hand(); }
    @Override public Bounds sharedGlass() { return null; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(phone.home()); }

    private static String key(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private final class PhoneButton extends Button {
        private final boolean primary;

        PhoneButton(int x, int y, int w, int h, Component label, Runnable action, boolean primary) {
            super(originX + px(x), originY + px(y), Math.max(1, px(w)), Math.max(1, px(h)),
                    label, button -> action.run(), DEFAULT_NARRATION);
            this.primary = primary;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            var theme = phone.theme();
            if (primary || isHoveredOrFocused()) {
                int fill = !primary || !active ? theme.content().card()
                        : isHoveredOrFocused() ? theme.primary().hover() : theme.primary().fill();
                graphics.fill(getX(), getY(), getRight(), getBottom(), fill);
            }
            int color = primary && active ? theme.primary().text() : theme.content().text();
            graphics.pose().pushPose();
            graphics.pose().translate(getX(), getY(), 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawCenteredString(font, getMessage(), Math.round(getWidth() / scale / 2),
                    Math.round((getHeight() / scale - font.lineHeight) / 2), color);
            graphics.pose().popPose();
        }
    }
}
