package cc.npwymetica.gui;

import cc.npwymetica.background.BackgroundManager;
import cc.npwymetica.emote.EmoteAssetManager;
import cc.npwymetica.emote.EmoteLibrary;
import cc.npwymetica.emote.EmoteManager;
import cc.npwymetica.emote.EmotePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public final class EmoteScreen extends Screen {
    private final Screen parent;
    private int scrollOffset;
    private int maxScroll;
    private int listTop;
    private int listBottom;
    private String selectedId = EmoteManager.getTitleScreenEmote();

    public EmoteScreen(Screen parent) {
        super(Text.literal("Npwymetica Emotes"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(300, Math.max(120, width / 3));
        int left = 18;
        int right = width - panelWidth - 18;
        int listWidth = Math.max(80, right - left - 10);
        boolean narrow = width < 480;
        listTop = 52;
        listBottom = height - (narrow ? 88 : 64);

        List<EmoteLibrary.Emote> emotes = new ArrayList<>(EmoteLibrary.all());
        emotes.addAll(EmoteAssetManager.all());
        int rowHeight = 30;
        maxScroll = Math.max(0, emotes.size() * rowHeight - Math.max(0, listBottom - listTop));
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        for (int i = 0; i < emotes.size(); i++) {
            EmoteLibrary.Emote emote = emotes.get(i);
            int y = listTop + i * rowHeight - scrollOffset;
            if (y < listTop || y + 25 > listBottom) continue;
            boolean selected = emote.id().equals(selectedId);
            String label = (selected ? "◆ " : "") + emote.name();
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), button -> {
                selectedId = emote.id();
                EmoteManager.setPreview(selectedId);
                clearAndInit();
            }).dimensions(left, y, listWidth, 24).build());
        }

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Use on title"), button -> {
            EmoteManager.setTitleScreenEmote(selectedId);
            EmoteManager.setPreview(selectedId);
        }).dimensions(width - 210, 16, 104, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Music"), button -> {
            if (client != null) client.setScreen(new MusicScreen(this));
        }).dimensions(width - 98, 16, 80, 20).build());

        int footerY = height - 28;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Models"), button -> {
            EmoteManager.clearPreview();
            if (client != null) client.setScreen(parent instanceof CosmeticsScreen ? parent : new CosmeticsScreen());
        }).dimensions(18, footerY, 78, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Background"), button -> {
            if (client != null) client.setScreen(new BackgroundScreen(this));
        }).dimensions(102, footerY, 90, 20).build());
        if (narrow) {
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), button -> {
                EmoteAssetManager.reload();
                if (client != null) client.setScreen(new EmoteScreen(parent));
            }).dimensions(width - 82, footerY, 64, 20).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Play on me"), button -> playSelected())
                    .dimensions(width / 2 - 78, height - 52, 96, 20).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Stop"), button -> stopPlayerEmote())
                    .dimensions(width / 2 + 24, height - 52, 52, 20).build());
        } else {
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), button -> {
                EmoteAssetManager.reload();
                if (client != null) client.setScreen(new EmoteScreen(parent));
            }).dimensions(width - 96, footerY, 78, 20).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Play on me"), button -> playSelected())
                    .dimensions(width / 2 - 48, footerY, 96, 20).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Stop"), button -> stopPlayerEmote())
                    .dimensions(width / 2 + 54, footerY, 52, 20).build());
        }
    }

    private void playSelected() {
        if (client == null || client.player == null || selectedId == null) return;
        int entityId = client.player.getId();
        EmoteManager.play(entityId, selectedId);
        if (ClientPlayNetworking.canSend(EmotePayload.ID)) {
            ClientPlayNetworking.send(new EmotePayload(entityId, selectedId));
        }
    }

    private void stopPlayerEmote() {
        if (client == null || client.player == null) return;
        int entityId = client.player.getId();
        EmoteManager.stop(entityId);
        if (ClientPlayNetworking.canSend(EmotePayload.ID)) {
            ClientPlayNetworking.send(new EmotePayload(entityId, "stop"));
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        BackgroundManager.getInstance().draw(context, this.width, this.height);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, width < 480 ? 2 : 16, 0xFFFFFF);

        int panelWidth = Math.min(300, Math.max(120, width / 3));
        int panelX = width - panelWidth - 18;
        int panelY = 48;
        int panelHeight = Math.max(96, height - 104);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xCC101018);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + 1, 0xFF83DDF2);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("ANIMATION PREVIEW"),
                panelX + panelWidth / 2, panelY + 8, 0xFFB5EEFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(selectedName()),
                panelX + panelWidth / 2, panelY + 24, 0xFFFFFFFF);

        EmoteManager.setPreview(selectedId);
        var cosmetics = cc.npwymetica.cosmetic.CosmeticManager.getInstance();
        cosmetics.setGuiPreviewRendering(true);
        try {
            if (client != null && client.player == null) {
                // The emote screen is also reachable from the title screen.
                // There is no ClientPlayerEntity there, so render the account skin.
                PlayerPreview.drawTitleScreen(context, panelX + 8, panelY + 42,
                        panelX + panelWidth - 8, panelY + panelHeight - 8,
                        Math.min(105, Math.max(32, panelHeight / 2)), delta);
            } else {
                PlayerPreview.draw(context, panelX + 8, panelY + 42,
                        panelX + panelWidth - 8, panelY + panelHeight - 8,
                        Math.min(105, Math.max(32, panelHeight / 2)), mouseX, mouseY, delta);
            }
        } finally {
            cosmetics.setGuiPreviewRendering(false);
        }

        if (maxScroll > 0) {
            int trackTop = listTop, trackBottom = listBottom;
            int trackHeight = Math.max(1, trackBottom - trackTop);
            int thumbHeight = Math.max(18, trackHeight * trackHeight / Math.max(1, trackHeight + maxScroll));
            int thumbY = trackTop + (trackHeight - thumbHeight) * scrollOffset / maxScroll;
            context.fill(width - panelWidth - 24, trackTop, width - panelWidth - 21, trackBottom, 0x88303030);
            context.fill(width - panelWidth - 24, thumbY, width - panelWidth - 21, thumbY + thumbHeight, 0xFF83DDF2);
        }
    }

    private String selectedName() {
        for (EmoteLibrary.Emote emote : EmoteLibrary.all()) if (emote.id().equals(selectedId)) return emote.name();
        for (EmoteLibrary.Emote emote : EmoteAssetManager.all()) if (emote.id().equals(selectedId)) return emote.name();
        return "Select an emote";
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX > width - Math.min(300, Math.max(120, width / 3)) - 18
                || mouseY < listTop || mouseY > listBottom || maxScroll <= 0) return false;
        int next = (int) Math.max(0, Math.min(maxScroll, scrollOffset - verticalAmount * 30));
        if (next != scrollOffset) {
            scrollOffset = next;
            clearAndInit();
        }
        return true;
    }

    @Override
    public void close() {
        EmoteManager.clearPreview();
        if (client != null) client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() { return false; }
}
