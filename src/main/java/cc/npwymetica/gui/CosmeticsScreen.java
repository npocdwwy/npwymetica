package cc.npwymetica.gui;

import cc.npwymetica.background.BackgroundManager;
import cc.npwymetica.cosmetic.Cosmetic;
import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.cosmetic.CosmeticType;
import cc.npwymetica.cosmetic.EquippedCosmetic;
import cc.npwymetica.cosmetic.Transform;
import cc.npwymetica.pack.PackManager;
import cc.npwymetica.sync.CosmeticSyncManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class CosmeticsScreen extends Screen {
    private final CosmeticManager manager = CosmeticManager.getInstance();
    private final PackManager packs = PackManager.getInstance();

    private int scrollOffset = 0;
    private String previewId = null;
    private TextFieldWidget searchBox;
    private String filterType = "ALL";
    private String statusMsg = "";
    private long statusUntil = 0;

    private int contentTop;
    private int listX = 20;
    private int listWidth;
    private int rowHeight;
    private boolean compactLayout;
    private boolean showPreview;

    /** Clipboard for transform copy/paste. */
    public static Transform clipboardTransform = null;

    public CosmeticsScreen() {
        super(Text.literal("Npwymetica Cosmetics"));
    }

    @Override
    protected void init() {
        // Keep the live 3D player preview visible at every GUI scale.
        // Compact layouts reserve a narrow right-hand preview rail.
        compactLayout = this.width < 1000;
        showPreview = this.width >= 520;
        int previewRailWidth = showPreview ? (compactLayout ? 112 : 260) : 0;
        int previewGap = showPreview ? (compactLayout ? 24 : 50) : 20;
        listWidth = Math.max(80, this.width - 40 - previewRailWidth - previewGap);
        rowHeight = compactLayout ? (listWidth < 390 ? 82 : 60) : 66;

        int searchWidth = Math.min(compactLayout ? 140 : 160, Math.max(72, listWidth / 2 - 8));
        searchBox = new TextFieldWidget(this.textRenderer, 20, 34,
                searchWidth, 18, Text.literal("Search"));
        searchBox.setPlaceholder(Text.literal("Search..."));
        this.addDrawableChild(searchBox);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Type: " + filterType), btn -> {
            String[] categories = new String[CosmeticType.values().length + 1];
            categories[0] = "ALL";
            for (int i = 0; i < CosmeticType.values().length; i++) {
                categories[i + 1] = CosmeticType.values()[i].name();
            }
            int current = java.util.Arrays.asList(categories).indexOf(filterType);
            filterType = categories[(current + 1) % categories.length];
            scrollOffset = 0;
            this.clearAndInit();
        }).dimensions(24 + searchWidth, 34,
                Math.max(64, Math.min(compactLayout ? 112 : 90, listWidth - searchWidth - 8)), 18).build());

        if (compactLayout) {
            int actionY = 56;
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), btn -> {
                manager.reload();
                status("Reloaded (+ backup)");
                this.clearAndInit();
            }).dimensions(20, actionY, 80, 18).build());

            this.addDrawableChild(ButtonWidget.builder(Text.literal("Backup"), btn -> {
                var p = packs.backupEquipped();
                status(p != null ? "Backup: " + p.getFileName() : "Nothing to backup");
            }).dimensions(108, actionY, 80, 18).build());

            this.addDrawableChild(ButtonWidget.builder(Text.literal("Packs"), btn -> {
                if (this.client != null) this.client.setScreen(new PacksScreen(this));
            }).dimensions(196, actionY, 80, 18).build());
            contentTop = 84;
        } else {
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), btn -> {
                manager.reload();
                status("Reloaded (+ backup)");
                this.clearAndInit();
            }).dimensions(this.width - 235, 34, 70, 18).build());

            this.addDrawableChild(ButtonWidget.builder(Text.literal("Backup"), btn -> {
                var p = packs.backupEquipped();
                status(p != null ? "Backup: " + p.getFileName() : "Nothing to backup");
            }).dimensions(this.width - 158, 34, 70, 18).build());

            this.addDrawableChild(ButtonWidget.builder(Text.literal("Packs"), btn -> {
                if (this.client != null) this.client.setScreen(new PacksScreen(this));
            }).dimensions(this.width - 81, 34, 70, 18).build());
            contentTop = 62;
        }

        int navGap = 4;
        int navWidth = Math.max(48, Math.min(76, (this.width - 32 - navGap * 2) / 3));
        int navStart = this.width - 16 - navWidth * 3 - navGap * 2;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Music"), btn -> {
            if (this.client != null) this.client.setScreen(new MusicScreen(this));
        }).dimensions(navStart, 8, navWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Emotes"), btn -> {
            if (this.client != null) this.client.setScreen(new EmoteScreen(this));
        }).dimensions(navStart + navWidth + navGap, 8, navWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Background"), btn -> {
            if (this.client != null) this.client.setScreen(new BackgroundScreen(this));
        }).dimensions(navStart + (navWidth + navGap) * 2, 8, navWidth, 20).build());

        int footerY = this.height - 28;
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("LAN: " + (CosmeticSyncManager.isSharingEnabled() ? "ON" : "OFF")), btn -> {
            CosmeticSyncManager.setSharingEnabled(!CosmeticSyncManager.isSharingEnabled());
            status("LAN cosmetic sharing " + (CosmeticSyncManager.isSharingEnabled() ? "enabled" : "disabled"));
            this.clearAndInit();
        }).dimensions(this.width / 2 - 133, footerY, 82, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Open Models"), btn -> {
            try {
                java.nio.file.Files.createDirectories(manager.getCosmeticsDir());
                Util.getOperatingSystem().open(manager.getCosmeticsDir().toFile());
            } catch (Exception e) {
                status("Could not open model folder");
            }
        }).dimensions(this.width / 2 - 45, footerY, 94, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), btn -> this.close())
                .dimensions(this.width / 2 + 55, footerY, 74, 20).build());

        List<Cosmetic> list = filtered();
        int row = 0;
        for (Cosmetic cos : list) {
            final String id = cos.id;
            int rowY = contentTop + row * rowHeight - scrollOffset;
            if (rowY + rowHeight < contentTop || rowY > this.height - 48) {
                row++;
                continue;
            }

            boolean equipped = manager.isEquipped(id);
            String label = (equipped ? "[E] " : "") + cos.getDisplayName();

            if (compactLayout) {
                addCompactRow(id, label, equipped, rowY);
            } else {
                addWideRow(id, label, equipped, rowY);
            }
            row++;
        }

        int maxScroll = Math.max(0, list.size() * rowHeight - Math.max(0, this.height - contentTop - 42));
        scrollOffset = Math.min(scrollOffset, maxScroll);
    }

    private void addWideRow(String id, String label, boolean equipped, int y) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> toggleEquip(id))
                .dimensions(listX + 44, y + 3, 105, 20).build());

        if (equipped) {
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Pos"), btn -> openTransform(id))
                    .dimensions(175, y + 28, 36, 20).build());

            EquippedCosmetic eq = manager.getEquipped(id);
            String animLabel = eq != null ? eq.getAnimationLabel() : "-";
            if (animLabel.length() > 10) animLabel = animLabel.substring(0, 9) + ".";
            this.addDrawableChild(ButtonWidget.builder(Text.literal(animLabel), btn -> {
                manager.cycleAnimation(id);
                this.clearAndInit();
            }).dimensions(215, y + 28, 72, 20).build());

            this.addDrawableChild(ButtonWidget.builder(Text.literal("Copy"), btn -> {
                if (eq != null) {
                    clipboardTransform = eq.transform.copy();
                    status("Copied transform");
                }
            }).dimensions(291, y + 28, 40, 20).build());

            this.addDrawableChild(ButtonWidget.builder(Text.literal("Paste"), btn -> {
                if (clipboardTransform != null) {
                    manager.updateTransform(id, clipboardTransform);
                    status("Pasted transform");
                    this.clearAndInit();
                } else {
                    status("Clipboard empty");
                }
            }).dimensions(335, y + 28, 44, 20).build());
        }

        this.addDrawableChild(ButtonWidget.builder(Text.literal("View"), btn -> {
            previewId = id;
            status("Preview: " + label.replace("[E] ", ""));
        }).dimensions(equipped ? Math.min(383, this.width - 190) : 175, y + 28, 40, 20).build());
    }

    private void addCompactRow(String id, String label, boolean equipped, int y) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> toggleEquip(id))
                .dimensions(listX + 44, y + 3, Math.max(60, listWidth - 44), 20).build());

        String[] actions = equipped
                ? new String[]{"Pos", "Anim", "Copy", "Paste", "View"}
                : new String[]{"View"};
        int gap = 4;
        boolean splitActions = equipped && listWidth < 390;
        int firstRowCount = splitActions ? 3 : actions.length;
        int firstRowWidth = splitActions
                ? Math.max(1, (listWidth - gap * 2) / firstRowCount)
                : Math.max(1, (listWidth - gap * (actions.length - 1)) / actions.length);
        int x = listX;

        for (int i = 0; i < actions.length; i++) {
            String action = actions[i];
            final String currentAction = action;
            boolean secondRow = splitActions && i >= firstRowCount;
            if (secondRow && i == firstRowCount) x = listX;
            int buttonWidth = splitActions
                    ? (secondRow ? Math.max(32, (listWidth - gap) / 2) : Math.max(32, firstRowWidth))
                    : Math.max(32, firstRowWidth);
            int buttonY = splitActions && secondRow ? y + 48 : y + 28;
            this.addDrawableChild(ButtonWidget.builder(Text.literal(action), btn -> {
                switch (currentAction) {
                    case "Pos" -> openTransform(id);
                    case "Anim" -> {
                        manager.cycleAnimation(id);
                        this.clearAndInit();
                    }
                    case "Copy" -> {
                        EquippedCosmetic eq = manager.getEquipped(id);
                        if (eq != null) {
                            clipboardTransform = eq.transform.copy();
                            status("Copied transform");
                        }
                    }
                    case "Paste" -> {
                        if (clipboardTransform != null) {
                            manager.updateTransform(id, clipboardTransform);
                            status("Pasted transform");
                            this.clearAndInit();
                        } else {
                            status("Clipboard empty");
                        }
                    }
                    case "View" -> {
                        previewId = id;
                        status("Preview: " + label.replace("[E] ", ""));
                    }
                }
            }).dimensions(x, buttonY, buttonWidth, splitActions ? 16 : 18).build());
            x += buttonWidth + gap;
        }
    }

    private void toggleEquip(String id) {
        if (manager.isEquipped(id)) {
            manager.unequip(id);
            if (id.equals(previewId)) previewId = null;
        } else {
            manager.equip(id);
            previewId = id;
        }
        this.clearAndInit();
    }

    private void openTransform(String id) {
        EquippedCosmetic eq = manager.getEquipped(id);
        if (eq != null && this.client != null) {
            this.client.setScreen(new TransformEditScreen(this, eq));
        }
    }

    private List<Cosmetic> filtered() {
        String q = searchBox != null ? searchBox.getText().trim().toLowerCase(Locale.ROOT) : "";
        return manager.getAllCosmetics().stream()
                .filter(c -> {
                    if (!filterType.equals("ALL")) {
                        try {
                            if (c.type != CosmeticType.valueOf(filterType)) return false;
                        } catch (Exception ignored) {
                            return false;
                        }
                    }
                    if (q.isEmpty()) return true;
                    return (c.id != null && c.id.toLowerCase(Locale.ROOT).contains(q))
                            || (c.name != null && c.name.toLowerCase(Locale.ROOT).contains(q));
                })
                .collect(Collectors.toList());
    }

    private void status(String msg) {
        statusMsg = msg;
        statusUntil = System.currentTimeMillis() + 2500;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        BackgroundManager.getInstance().draw(context, this.width, this.height);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Draw thumbnails first. Drawing them after super.render() paints over
        // clickable row buttons, making the menu look and behave as if controls
        // are missing.
        drawModelThumbnails(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        // The top-right navigation buttons occupy this row. Avoid drawing a
        // centered title over them on compact GUI scales.
        if (this.width >= 520) {
            context.drawTextWithShadow(this.textRenderer, this.title, 20, 10, 0xFFFFFF);
        }
        context.drawTextWithShadow(this.textRenderer,
                compactLayout ? "Select a cosmetic, then use its action row." :
                        "Search / Type filter · Copy/Paste transform · Packs · Backup",
                20, this.height - 14, 0x888888);

        if (System.currentTimeMillis() < statusUntil && statusMsg != null) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(statusMsg),
                    this.width / 2, this.height - 42, 0x88FFAA);
        }

        String syncStatus = CosmeticSyncManager.getTransferStatus();
        if (syncStatus != null && !syncStatus.isBlank()) {
            int barX = 20;
            int barY = this.height - 43;
            int barWidth = Math.min(150, Math.max(90, this.width / 5));
            context.drawTextWithShadow(this.textRenderer, Text.literal(syncStatus),
                    barX, barY - 11, 0xFFB5EEFF);
            context.fill(barX, barY, barX + barWidth, barY + 4, 0xAA303744);
            context.fill(barX, barY, barX + (int) (barWidth * CosmeticSyncManager.getTransferProgress()),
                    barY + 4, 0xFF83DDF2);
        }

        if (showPreview) renderPreview(context, mouseX, mouseY, delta);
    }

    private void drawModelThumbnails(DrawContext context, int mouseX, int mouseY, float delta) {
        List<Cosmetic> list = filtered();
        int listBottom = this.height - 48;
        context.enableScissor(listX, contentTop, listX + listWidth, Math.max(contentTop, listBottom));
        try {
            for (int i = 0; i < list.size(); i++) {
                int y = contentTop + i * rowHeight - scrollOffset;
                if (y + rowHeight < contentTop || y > listBottom) continue;
                Cosmetic cosmetic = list.get(i);
                int x = listX;
                context.fill(x, y + 2, x + 40, y + rowHeight - 2, 0xAA171B25);
                PlayerPreview.drawCosmeticOnly(context, x + 1, y + 2, x + 39, y + rowHeight - 2,
                        38, mouseX, mouseY, delta, cosmetic.id);
            }
        } finally {
            context.disableScissor();
            manager.setPreviewCosmetic(null);
        }
    }

    private void renderPreview(DrawContext context, int mouseX, int mouseY, float delta) {
        int panelW = compactLayout ? 112 : 260;
        int panelX = this.width - panelW - (compactLayout ? 8 : 16);
        int panelY = contentTop;
        int panelH = Math.min(compactLayout ? 180 : 320,
                Math.max(96, this.height - contentTop - 48));

        context.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xCC101018);
        context.fill(panelX, panelY, panelX + panelW, panelY + 1, 0xFF83DDF2);
        context.fill(panelX, panelY + panelH - 1, panelX + panelW, panelY + panelH, 0xFF83DDF2);
        context.fill(panelX, panelY, panelX + 1, panelY + panelH, 0xFF83DDF2);
        context.fill(panelX + panelW - 1, panelY, panelX + panelW, panelY + panelH, 0xFF83DDF2);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("PLAYER PREVIEW"),
                panelX + panelW / 2, panelY + 4, 0xFFFFFF);

        manager.setPreviewCosmetic(previewId);
        try {
            if (this.client != null && this.client.player == null) {
                // The cosmetics screen can be opened directly from the title
                // screen, where there is no ClientPlayerEntity to preview.
                PlayerPreview.drawTitleScreen(context, panelX + 4, panelY + 18,
                        panelX + panelW - 4, panelY + panelH - 6,
                        compactLayout ? 48 : 105, delta);
            } else {
                PlayerPreview.draw(context, panelX + 4, panelY + 18, panelX + panelW - 4,
                        panelY + panelH - 6, compactLayout ? 48 : 105,
                        (float) mouseX, (float) mouseY, delta);
            }
        } finally {
            manager.setPreviewCosmetic(null);
        }

        if (previewId != null) {
            Cosmetic cos = manager.getCosmetic(previewId);
            if (cos != null) {
                context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(cos.getDisplayName()),
                        panelX + panelW / 2, panelY + panelH - 14, 0xFFB5EEFF);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int maxScroll = Math.max(0, filtered().size() * rowHeight - Math.max(0, this.height - contentTop - 42));
        scrollOffset = (int) Math.max(0, Math.min(maxScroll, scrollOffset - verticalAmount * rowHeight));
        this.clearAndInit();
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
