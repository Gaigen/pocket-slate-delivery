package com.gaigen.slatedelivery.client.mixin;

import com.gaigen.slatedelivery.client.LauncherDelivery;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletionStage;
import java.util.function.Predicate;

@Mixin(targets = "com.retroconsolemedia.client.PhoneWebApps", remap = false)
abstract class DeliveryQueryMixin {
    @Shadow @Final private Predicate<Screen> ownsScreen;

    @Inject(method = "query", at = @At("HEAD"), cancellable = true)
    private void slateDelivery$query(String message, CallbackInfoReturnable<CompletionStage<String>> result) {
        if (message.length() <= 4500 && message.startsWith("{\"action\":\"slate_delivery.app\",")) {
            result.setReturnValue(LauncherDelivery.query(message, ownsScreen));
        }
    }
}
