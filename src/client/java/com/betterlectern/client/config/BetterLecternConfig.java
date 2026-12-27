package com.betterlectern.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class BetterLecternConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("betterlectern.json");

    public static BetterLecternConfig INSTANCE = new BetterLecternConfig();

    public int minAxeDurability = 15;
    public int priceTolerancePercent = 0; // 0 = prix min, 25 = +25%, 50 = +50%
    public List<TargetEnchant> targets = new ArrayList<>();

    public static class TargetEnchant {
        public String id;          // ex: "minecraft:mending"
        public String displayName; // ex: "Mending"
        public int minLevel;
        public int maxPrice;
        public boolean obtained;   // false = Rouge (recherché), true = Vert (obtenu)
        public boolean priority;

        public TargetEnchant(String id, String displayName, int minLevel, int maxPrice, boolean priority) {
            this.id = id;
            this.displayName = displayName;
            this.minLevel = minLevel;
            this.maxPrice = maxPrice;
            this.obtained = false;
            this.priority = priority;
        }
    }

    public record BookPreset(String id, String name, int maxLevel, boolean treasure, boolean featured) {}

    public static final List<BookPreset> ALL_LIBRARIAN_BOOKS = List.of(
        // Favoris (mis en avant)
        new BookPreset("minecraft:mending", "Mending", 1, true, true),
        new BookPreset("minecraft:protection", "Protection", 4, false, true),
        new BookPreset("minecraft:unbreaking", "Unbreaking", 3, false, true),
        new BookPreset("minecraft:efficiency", "Efficiency", 5, false, true),
        new BookPreset("minecraft:fortune", "Fortune", 3, false, true),
        new BookPreset("minecraft:silk_touch", "Silk Touch", 1, false, true),
        new BookPreset("minecraft:looting", "Looting", 3, false, true),
        new BookPreset("minecraft:sharpness", "Sharpness", 5, false, true),
        // Autres livres de bibliothécaire
        new BookPreset("minecraft:feather_falling", "Feather Falling", 4, false, false),
        new BookPreset("minecraft:fire_protection", "Fire Protection", 4, false, false),
        new BookPreset("minecraft:blast_protection", "Blast Protection", 4, false, false),
        new BookPreset("minecraft:projectile_protection", "Projectile Protection", 4, false, false),
        new BookPreset("minecraft:respiration", "Respiration", 3, false, false),
        new BookPreset("minecraft:aqua_affinity", "Aqua Affinity", 1, false, false),
        new BookPreset("minecraft:thorns", "Thorns", 3, false, false),
        new BookPreset("minecraft:depth_strider", "Depth Strider", 3, false, false),
        new BookPreset("minecraft:frost_walker", "Frost Walker", 2, true, false),
        new BookPreset("minecraft:smite", "Smite", 5, false, false),
        new BookPreset("minecraft:bane_of_arthropods", "Bane of Arthropods", 5, false, false),
        new BookPreset("minecraft:knockback", "Knockback", 2, false, false),
        new BookPreset("minecraft:fire_aspect", "Fire Aspect", 2, false, false),
        new BookPreset("minecraft:sweeping_edge", "Sweeping Edge", 3, false, false),
        new BookPreset("minecraft:power", "Power", 5, false, false),
        new BookPreset("minecraft:punch", "Punch", 2, false, false),
        new BookPreset("minecraft:flame", "Flame", 1, false, false),
        new BookPreset("minecraft:infinity", "Infinity", 1, false, false),
        new BookPreset("minecraft:luck_of_the_sea", "Luck of the Sea", 3, false, false),
        new BookPreset("minecraft:lure", "Lure", 3, false, false),
        new BookPreset("minecraft:loyalty", "Loyalty", 3, false, false),
        new BookPreset("minecraft:impaling", "Impaling", 5, false, false),
        new BookPreset("minecraft:riptide", "Riptide", 3, false, false),
        new BookPreset("minecraft:channeling", "Channeling", 1, false, false),
        new BookPreset("minecraft:multishot", "Multishot", 1, false, false),
        new BookPreset("minecraft:quick_charge", "Quick Charge", 3, false, false),
        new BookPreset("minecraft:piercing", "Piercing", 4, false, false),
        new BookPreset("minecraft:density", "Density", 5, false, false),
        new BookPreset("minecraft:breach", "Breach", 4, false, false)
    );

    public static int computeMaxPrice(int level, boolean treasure, int tolerancePercent) {
        int baseMin = 2 + (3 * level);
        if (treasure) baseMin *= 2;
        int adjusted = (int) Math.ceil(baseMin * (1.0 + tolerancePercent / 100.0));
        return Math.min(64, adjusted);
    }

    public void addOrUpdatePreset(BookPreset preset, boolean priority) {
        int maxPrice = computeMaxPrice(preset.maxLevel(), preset.treasure(), this.priceTolerancePercent);
        for (TargetEnchant t : targets) {
            if (t.id.equals(preset.id())) {
                t.minLevel = preset.maxLevel();
                t.maxPrice = maxPrice;
                t.obtained = false;
                save();
                return;
            }
        }
        targets.add(new TargetEnchant(preset.id(), preset.name(), preset.maxLevel(), maxPrice, priority));
        save();
    }

    public void addAllMaxLevel() {
        for (BookPreset preset : ALL_LIBRARIAN_BOOKS) {
            boolean exists = targets.stream().anyMatch(t -> t.id.equals(preset.id()));
            if (!exists) {
                int maxPrice = computeMaxPrice(preset.maxLevel(), preset.treasure(), this.priceTolerancePercent);
                targets.add(new TargetEnchant(preset.id(), preset.name(), preset.maxLevel(), maxPrice, preset.featured()));
            }
        }
        save();
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH);
                BetterLecternConfig loaded = GSON.fromJson(json, BetterLecternConfig.class);
                if (loaded != null) {
                    INSTANCE = loaded;
                    if (INSTANCE.targets == null) INSTANCE.targets = new ArrayList<>();
                }
            } catch (IOException ignored) {}
        }
    }

    public void save() {
        try {
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (IOException ignored) {}
    }
}
