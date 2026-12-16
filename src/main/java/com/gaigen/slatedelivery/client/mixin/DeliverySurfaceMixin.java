package com.gaigen.slatedelivery.client.mixin;

import com.gaigen.slatedelivery.client.LauncherDelivery;
import com.google.gson.JsonElement;
import com.retroconsoleweb.BrowserSurface;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "com.retroconsolemedia.client.PhoneBrowserScreen", remap = false)
abstract class DeliverySurfaceMixin implements LauncherDelivery.Surface {
    @Shadow @Final private BrowserSurface surface;

    @Override
    public void slateDelivery$send(String event, JsonElement value) {
        surface.sendLocalEvent(event, value);
    }
}
