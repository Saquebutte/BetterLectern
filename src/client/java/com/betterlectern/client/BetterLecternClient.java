package com.betterlectern.client;

import com.betterlectern.client.config.BetterLecternConfig;
import com.betterlectern.client.logic.RerollController;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class BetterLecternClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BetterLecternConfig.load();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> RerollController.INSTANCE.onTick(mc));
    }
}
