package com.gaigen.slatedelivery.client.mixin;

import com.gaigen.slatedelivery.client.LauncherDelivery;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "com.retroconsolemedia.client.PhoneBrowserSession", remap = false)
abstract class DeliveryPageMixin {
    @ModifyArg(method = "preparePage",
            at = @At(value = "INVOKE", target = "Ljava/nio/file/Files;writeString(Ljava/nio/file/Path;Ljava/lang/CharSequence;[Ljava/nio/file/OpenOption;)Ljava/nio/file/Path;"),
            index = 1)
    private static CharSequence slateDelivery$appendApp(CharSequence original) {
        return LauncherDelivery.extendPage(original);
    }
}
