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
import net.minecraft.client.gui.Click;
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
        // Minimal accessory gallery: no text-heavy toolbar or player panel.
        compactLayout = true;
        showPreview = true;
        listX = 20;
        int panelX = this.width - 120;
        listWidth = Math.max(72, panelX - listX - 12);
        rowHeight = 120;
        contentTop = 42;

        int navY = 10;
        int navW = Math.max(28, Math.min(86, (panelX - 30) / 4));
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close())
                .dimensions(12, navY, navW, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Background"), b -> {
            if (client != null) client.setScreen(new BackgroundScreen(this));
        }).dimensions(18 + navW, navY, navW, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Emote"), b -> {
            if (client != null) client.setScreen(new EmoteScreen(this));
        }).dimensions(24 + navW * 2, navY, navW, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Playlist"), b -> {
            if (client != null) client.setScreen(new MusicScreen(this));
        }).dimensions(30 + navW * 3, navY, navW, 20).build());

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
            String label = cos.getDisplayName();

            addCompactRow(id, label, equipped, rowY);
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
        String[] actions = new String[]{"Edit"};
        int gap = 4;
        boolean splitActions = false;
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
            int buttonY = y + 72;
            this.addDrawableChild(ButtonWidget.builder(Text.literal(action), btn -> {
                switch (currentAction) {
                    case "Edit" -> openTransform(id);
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
                }
            }).dimensions(x, buttonY, Math.min(72, listWidth), 18).build());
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
        super.render(context, mouseX, mouseY, delta);
        // Thumbnails occupy their own column and are drawn after the screen
        // background, without covering the action buttons below each model.
        drawModelThumbnails(context, mouseX, mouseY, delta);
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
                context.fill(x, y + 2, x + 72, y + 70, 0xAA171B25);
                PlayerPreview.drawCosmeticOnly(context, x + 3, y + 4, x + 69, y + 68,
                        52, mouseX, mouseY, delta, cosmetic.id);
            }
        } finally {
            context.disableScissor();
            manager.setPreviewCosmetic(null);
        }
        int trackTop = contentTop, trackBottom = listBottom, trackX = listX + listWidth - 3;
        int trackHeight = Math.max(1, trackBottom - trackTop);
        int contentHeight = Math.max(1, list.size() * rowHeight);
        context.fill(trackX, trackTop, trackX + 3, trackBottom, 0x663F4654);
        if (contentHeight > trackHeight) {
            int thumbHeight = Math.max(18, trackHeight * trackHeight / contentHeight);
            int thumbY = trackTop + (trackHeight - thumbHeight) * scrollOffset / Math.max(1, contentHeight - trackHeight);
            context.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, 0xFF83DDF2);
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


        manager.setPreviewCosmetic(previewId);
        try {
            PlayerPreview.drawTitleScreen(context, panelX + 4, panelY + 10,
                    panelX + panelW - 4, panelY + panelH - 4,
                    compactLayout ? 40 : 96, delta);
        } finally {
            manager.setPreviewCosmetic(null);
        }


    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        if (click.button() == 0 && mouseX >= listX && mouseX < listX + 72) {
            List<Cosmetic> list = filtered();
            for (int i = 0; i < list.size(); i++) {
                int y = contentTop + i * rowHeight - scrollOffset;
                if (mouseY >= y + 2 && mouseY <= y + 70) {
                    toggleEquip(list.get(i).id);
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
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
