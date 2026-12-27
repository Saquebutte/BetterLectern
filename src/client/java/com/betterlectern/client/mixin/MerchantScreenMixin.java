package com.betterlectern.client.mixin;

import com.betterlectern.client.gui.BetterLecternScreen;
import com.betterlectern.client.logic.RerollController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin extends Screen {
    protected MerchantScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void betterlectern$addButtons(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        boolean running = RerollController.INSTANCE.isRunning();

        this.addRenderableWidget(Button.builder(
            Component.literal(running ? "§cStop Reroll" : "§aAuto-Reroll"),
            btn -> {
                if (RerollController.INSTANCE.isRunning()) {
                    RerollController.INSTANCE.stop(mc, "§e[BetterLectern] Arrêté manuellement.");
                } else {
                    RerollController.INSTANCE.start(mc);
                }
            }
        ).bounds(10, 10, 95, 20).build());

        this.addRenderableWidget(Button.builder(
            Component.literal("Config Livres"),
            btn -> mc.setScreen(new BetterLecternScreen(this))
        ).bounds(10, 34, 95, 20).build());

        // Si le reroll est actif, on vérifie les offres dès que l'écran s'ouvre
        if (running && mc.player != null && mc.player.containerMenu instanceof MerchantMenu menu) {
            if (!menu.getOffers().isEmpty()) {
                RerollController.INSTANCE.onOffersReceived(mc, menu.getOffers());
            }
        }
    }
}
