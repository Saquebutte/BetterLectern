package com.betterlectern.client.gui;

import com.betterlectern.client.config.BetterLecternConfig;
import com.betterlectern.client.config.BetterLecternConfig.BookPreset;
import com.betterlectern.client.config.BetterLecternConfig.TargetEnchant;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public class BetterLecternScreen extends Screen {
    private final Screen parent;
    private int currentTab = 0; // 0 = Catalogue, 1 = Ma Liste (Rouge/Vert)
    private int scrollOffset = 0;

    public BetterLecternScreen(Screen parent) {
        super(Component.literal("BetterLectern - Configuration"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int centerX = this.width / 2;

        // Onglets en haut
        this.addRenderableWidget(Button.builder(Component.literal("Catalogue & Favoris"), b -> {
            currentTab = 0;
            scrollOffset = 0;
            init();
        }).bounds(centerX - 155, 15, 150, 20).build());

        long redCount = BetterLecternConfig.INSTANCE.targets.stream().filter(t -> !t.obtained).count();
        this.addRenderableWidget(Button.builder(Component.literal("Ma Liste (" + redCount + " restants)"), b -> {
            currentTab = 1;
            scrollOffset = 0;
            init();
        }).bounds(centerX + 5, 15, 150, 20).build());

        if (currentTab == 0) {
            initCatalogTab(centerX);
        } else {
            initMyListTab(centerX);
        }

        // Bouton Fermer en bas
        this.addRenderableWidget(Button.builder(Component.literal("Fermer"), b -> onClose())
            .bounds(centerX - 50, this.height - 28, 100, 20).build());
    }

    private void initCatalogTab(int centerX) {
        // Ligne d'actions rapides : Tout ajouter + Tolérance de prix
        this.addRenderableWidget(Button.builder(Component.literal("§a+ Tout ajouter (Niv. Max)"), b -> {
            BetterLecternConfig.INSTANCE.addAllMaxLevel();
            currentTab = 1;
            init();
        }).bounds(centerX - 155, 42, 150, 20).build());

        int tol = BetterLecternConfig.INSTANCE.priceTolerancePercent;
        String tolLabel = "Prix: " + (tol == 0 ? "Min" : "+" + tol + "%");
        this.addRenderableWidget(Button.builder(Component.literal(tolLabel), b -> {
            int next = (tol == 0) ? 25 : (tol == 25 ? 50 : 0);
            BetterLecternConfig.INSTANCE.priceTolerancePercent = next;
            BetterLecternConfig.INSTANCE.save();
            init();
        }).bounds(centerX + 5, 42, 72, 20).build());

        int minDur = BetterLecternConfig.INSTANCE.minAxeDurability;
        this.addRenderableWidget(Button.builder(Component.literal("Hache>" + minDur), b -> {
            int next = (minDur == 10) ? 15 : (minDur == 15 ? 30 : 10);
            BetterLecternConfig.INSTANCE.minAxeDurability = next;
            BetterLecternConfig.INSTANCE.save();
            init();
        }).bounds(centerX + 82, 42, 73, 20).build());

        // Grille des livres (Favoris en premier)
        List<BookPreset> books = BetterLecternConfig.ALL_LIBRARIAN_BOOKS;
        int startY = 72;
        int cols = 2;
        int perPage = 10;

        for (int i = scrollOffset; i < Math.min(books.size(), scrollOffset + perPage); i++) {
            BookPreset book = books.get(i);
            int idx = i - scrollOffset;
            int col = idx % cols;
            int row = idx / cols;
            int x = centerX - 155 + (col * 160);
            int y = startY + (row * 24);

            int price = BetterLecternConfig.computeMaxPrice(book.maxLevel(), book.treasure(), tol);
            String prefix = book.featured() ? "§e★ " : "";
            String label = prefix + book.name() + " " + book.maxLevel() + " (§a≤" + price + "§r)";

            this.addRenderableWidget(Button.builder(Component.literal(label), b -> {
                BetterLecternConfig.INSTANCE.addOrUpdatePreset(book, book.featured());
                init();
            }).bounds(x, y, 150, 20).build());
        }

        // Pagination
        if (scrollOffset > 0) {
            this.addRenderableWidget(Button.builder(Component.literal("◀ Précédent"), b -> {
                scrollOffset = Math.max(0, scrollOffset - perPage);
                init();
            }).bounds(centerX - 155, this.height - 28, 90, 20).build());
        }
        if (scrollOffset + perPage < books.size()) {
            this.addRenderableWidget(Button.builder(Component.literal("Suivant ▶"), b -> {
                scrollOffset += perPage;
                init();
            }).bounds(centerX + 65, this.height - 28, 90, 20).build());
        }
    }

    private void initMyListTab(int centerX) {
        List<TargetEnchant> targets = BetterLecternConfig.INSTANCE.targets;
        int startY = 50;
        int perPage = 8;

        for (int i = scrollOffset; i < Math.min(targets.size(), scrollOffset + perPage); i++) {
            TargetEnchant t = targets.get(i);
            int y = startY + ((i - scrollOffset) * 24);

            String status = t.obtained ? "§a[OBTENU] " : "§c[RECHERCHÉ] ";
            String label = status + t.displayName + " " + t.minLevel + " (≤ " + t.maxPrice + " ém.)";

            // Clic sur la ligne : bascule Rouge <-> Vert
            this.addRenderableWidget(Button.builder(Component.literal(label), b -> {
                t.obtained = !t.obtained;
                BetterLecternConfig.INSTANCE.save();
                init();
            }).bounds(centerX - 155, y, 260, 20).build());

            // Bouton X pour supprimer de la liste
            this.addRenderableWidget(Button.builder(Component.literal("§cX"), b -> {
                targets.remove(t);
                BetterLecternConfig.INSTANCE.save();
                init();
            }).bounds(centerX + 110, y, 45, 20).build());
        }

        if (scrollOffset > 0) {
            this.addRenderableWidget(Button.builder(Component.literal("◀"), b -> {
                scrollOffset = Math.max(0, scrollOffset - perPage);
                init();
            }).bounds(centerX - 155, this.height - 28, 40, 20).build());
        }
        if (scrollOffset + perPage < targets.size()) {
            this.addRenderableWidget(Button.builder(Component.literal("▶"), b -> {
                scrollOffset += perPage;
                init();
            }).bounds(centerX + 115, this.height - 28, 40, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        // Fond rouge/vert derrière chaque ligne dans l'onglet Ma Liste
        if (currentTab == 1) {
            List<TargetEnchant> targets = BetterLecternConfig.INSTANCE.targets;
            int centerX = this.width / 2;
            int startY = 50;
            for (int i = scrollOffset; i < Math.min(targets.size(), scrollOffset + 8); i++) {
                TargetEnchant t = targets.get(i);
                int y = startY + ((i - scrollOffset) * 24);
                int color = t.obtained ? 0x6600AA00 : 0x66AA0000;
                graphics.fill(centerX - 157, y - 1, centerX + 107, y + 21, color);
            }
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(parent);
        }
    }
}
