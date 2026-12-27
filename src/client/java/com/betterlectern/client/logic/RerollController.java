package com.betterlectern.client.logic;

import com.betterlectern.client.config.BetterLecternConfig;
import com.betterlectern.client.config.BetterLecternConfig.TargetEnchant;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

public class RerollController {
    public enum State {
        IDLE,
        BREAKING_LECTERN,
        WAITING_PICKUP,
        PLACING_LECTERN,
        WAITING_PROFESSION,
        OPENING_TRADE
    }

    public static final RerollController INSTANCE = new RerollController();

    private State state = State.IDLE;
    private Villager targetVillager;
    private BlockPos lecternPos;
    private int ticksInState = 0;

    public boolean isRunning() {
        return state != State.IDLE;
    }

    public void start(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;

        // Cherche le villageois le plus proche (< 5 blocs)
        List<Villager> villagers = mc.level.getEntitiesOfClass(
            Villager.class,
            mc.player.getBoundingBox().inflate(5.0)
        );
        targetVillager = villagers.stream()
            .min(Comparator.comparingDouble(v -> v.distanceToSqr(mc.player)))
            .orElse(null);

        if (targetVillager == null) {
            sendMsg(mc, "§c[BetterLectern] Aucun villageois trouvé à proximité.");
            return;
        }

        // Cherche le pupitre le plus proche (< 5 blocs)
        lecternPos = findNearestLectern(mc, targetVillager.blockPosition());
        if (lecternPos == null) {
            sendMsg(mc, "§c[BetterLectern] Aucun pupitre trouvé autour du villageois.");
            return;
        }

        if (BetterLecternConfig.INSTANCE.targets.stream().noneMatch(t -> !t.obtained)) {
            sendMsg(mc, "§e[BetterLectern] Aucun livre actif (rouge) dans ta liste !");
            return;
        }

        state = State.BREAKING_LECTERN;
        ticksInState = 0;
        mc.setScreen(null);
        sendMsg(mc, "§a[BetterLectern] Reroll lancé !");
    }

    public void stop(Minecraft mc, String reason) {
        if (state != State.IDLE) {
            state = State.IDLE;
            ticksInState = 0;
            if (reason != null && mc.player != null) {
                sendMsg(mc, reason);
            }
        }
    }

    public void onTick(Minecraft mc) {
        if (state == State.IDLE || mc.player == null || mc.level == null || mc.gameMode == null) return;

        if (targetVillager == null || !targetVillager.isAlive() || mc.player.distanceTo(targetVillager) > 6.0) {
            stop(mc, "§c[BetterLectern] Arrêt : trop loin du villageois.");
            return;
        }

        ticksInState++;

        switch (state) {
            case BREAKING_LECTERN -> {
                if (!mc.level.getBlockState(lecternPos).is(Blocks.LECTERN)) {
                    state = State.WAITING_PICKUP;
                    ticksInState = 0;
                    return;
                }
                int axeSlot = findSafeAxeSlot(mc);
                if (axeSlot == -1) {
                    stop(mc, "§c[BetterLectern] Arrêt sécurité : aucune hache avec assez de durabilité (> "
                        + BetterLecternConfig.INSTANCE.minAxeDurability + ").");
                    return;
                }
                mc.player.getInventory().setSelectedSlot(axeSlot);
                mc.gameMode.continueDestroyBlock(lecternPos, Direction.UP);
                mc.player.swing(InteractionHand.MAIN_HAND);
            }
            case WAITING_PICKUP -> {
                if (findLecternSlot(mc) != -1 && ticksInState >= 6) {
                    state = State.PLACING_LECTERN;
                    ticksInState = 0;
                } else if (ticksInState > 40) {
                    stop(mc, "§c[BetterLectern] Arrêt : aucun pupitre trouvé dans la hotbar.");
                }
            }
            case PLACING_LECTERN -> {
                int lecternSlot = findLecternSlot(mc);
                if (lecternSlot == -1) {
                    stop(mc, "§c[BetterLectern] Arrêt : plus de pupitre dans la hotbar.");
                    return;
                }
                mc.player.getInventory().setSelectedSlot(lecternSlot);
                BlockHitResult hit = new BlockHitResult(
                    Vec3.atCenterOf(lecternPos.below()),
                    Direction.UP,
                    lecternPos.below(),
                    false
                );
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
                mc.player.swing(InteractionHand.MAIN_HAND);
                state = State.WAITING_PROFESSION;
                ticksInState = 0;
            }
            case WAITING_PROFESSION -> {
                if (ticksInState >= 15) {
                    state = State.OPENING_TRADE;
                    ticksInState = 0;
                }
            }
            case OPENING_TRADE -> {
                mc.gameMode.interact(mc.player, targetVillager, InteractionHand.MAIN_HAND);
                if (ticksInState > 25) {
                    // Réessaye si le villageois n'a pas encore pris le métier
                    state = State.WAITING_PROFESSION;
                    ticksInState = 0;
                }
            }
            default -> {}
        }
    }

    public void onOffersReceived(Minecraft mc, MerchantOffers offers) {
        if (state == State.IDLE || mc.player == null) return;

        for (MerchantOffer offer : offers) {
            ItemStack result = offer.getResult();
            if (!result.is(Items.ENCHANTED_BOOK)) continue;

            ItemEnchantments stored = result.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
            int emeraldCost = offer.getBaseCostA().is(Items.EMERALD) ? offer.getBaseCostA().getCount() : 64;

            for (var entry : stored.entrySet()) {
                Holder<Enchantment> holder = entry.getKey();
                int level = entry.getIntValue();
                String enchantId = holder.unwrapKey().map(k -> k.location().toString()).orElse("");

                for (TargetEnchant target : BetterLecternConfig.INSTANCE.targets) {
                    if (!target.obtained
                        && target.id.equals(enchantId)
                        && level >= target.minLevel
                        && emeraldCost <= target.maxPrice) {

                        target.obtained = true; // Passe en VERT !
                        BetterLecternConfig.INSTANCE.save();

                        mc.player.playSound(
                            target.priority ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.EXPERIENCE_ORB_PICKUP,
                            1.0f, 1.0f
                        );
                        stop(mc, "§a[BetterLectern] TROUVÉ : §b" + target.displayName + " " + level
                            + " §apour §e" + emeraldCost + " émeraudes §a!");
                        return;
                    }
                }
            }
        }

        // Pas de match -> on ferme l'interface et on recommence
        mc.setScreen(null);
        state = State.BREAKING_LECTERN;
        ticksInState = 0;
    }

    private int findSafeAxeSlot(Minecraft mc) {
        int minDur = BetterLecternConfig.INSTANCE.minAxeDurability;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.getItem() instanceof AxeItem) {
                int remaining = stack.getMaxDamage() - stack.getDamageValue();
                if (remaining > minDur) return i;
            }
        }
        return -1;
    }

    private int findLecternSlot(Minecraft mc) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getItem(i).is(Items.LECTERN)) return i;
        }
        return -1;
    }

    private BlockPos findNearestLectern(Minecraft mc, BlockPos center) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, -2, -4), center.offset(4, 2, 4))) {
            if (mc.level.getBlockState(pos).is(Blocks.LECTERN)) {
                double d = pos.distSqr(center);
                if (d < bestDist) {
                    bestDist = d;
                    best = pos.immutable();
                }
            }
        }
        return best;
    }

    private void sendMsg(Minecraft mc, String text) {
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal(text), false);
        }
    }
}
