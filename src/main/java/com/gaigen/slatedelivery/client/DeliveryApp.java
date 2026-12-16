package com.gaigen.slatedelivery.client;

import com.gaigen.slatedelivery.DeliveryMod;
import com.retroconsolemedia.api.client.PhoneApp;
import com.retroconsolemedia.api.client.PhoneAppRegistrar;
import com.retroconsolemedia.api.client.PhoneModule;

public final class DeliveryApp implements PhoneModule {
    @Override
    public void registerApps(PhoneAppRegistrar apps) {
        apps.register(new PhoneApp(DeliveryMod.id("delivery"), DeliveryMod.text("title"),
                DeliveryMod.id("textures/gui/delivery.png"), DeliveryScreen::new));
    }
}
