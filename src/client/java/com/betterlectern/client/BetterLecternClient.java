package com.betterlectern.client;

import com.betterlectern.client.config.BetterLecternConfig;
import com.betterlectern.client.gui.BetterLecternScreen;
import com.betterlectern.client.logic.RerollController;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MerchantMenu;

public class BetterLecternClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BetterLecternConfig.load();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> RerollController.INSTANCE.onTick(mc));

        ScreenEvents.AFTER_INIT.register((mc, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof MerchantScreen) {
                boolean running = RerollController.INSTANCE.isRunning();

                Screens.getWidgets(screen).add(Button.builder(
                    Component.literal(running ? "§cStop Reroll" : "§aAuto-Reroll"),
                    btn -> {
                        if (RerollController.INSTANCE.isRunning()) {
                            RerollController.INSTANCE.stop(mc, "§e[BetterLectern] Arrêté manuellement.");
                        } else {
                            RerollController.INSTANCE.start(mc);
                        }
                    }
                ).bounds(10, 10, 95, 20).build());

                Screens.getWidgets(screen).add(Button.builder(
                    Component.literal("Config Livres"),
                    btn -> mc.gui.setScreen(new BetterLecternScreen(screen))
                ).bounds(10, 34, 95, 20).build());

                if (running && mc.player != null && mc.player.containerMenu instanceof MerchantMenu menu) {
                    if (!menu.getOffers().isEmpty()) {
                        RerollController.INSTANCE.onOffersReceived(mc, menu.getOffers());
                    }
                }
            }
        });
    }
}
