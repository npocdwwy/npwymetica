package cc.npwymetica.gui;

import cc.npwymetica.background.BackgroundManager;
import cc.npwymetica.emote.EmoteAssetManager;
import cc.npwymetica.emote.EmoteLibrary;
import cc.npwymetica.emote.EmoteManager;
import cc.npwymetica.emote.EmotePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Click;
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
        int panelWidth = Math.min(220, Math.max(120, width / 3));
        int panelX = width - panelWidth - 18;
        int left = 18;
        int listWidth = Math.max(80, panelX - left - 16);
        listTop = 24;
        listBottom = height - 42;

        List<EmoteLibrary.Emote> emotes = new ArrayList<>(EmoteLibrary.all());
        emotes.addAll(EmoteAssetManager.all());
        int rowHeight = 30;
        maxScroll = Math.max(0, emotes.size() * rowHeight - Math.max(0, listBottom - listTop));
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Stop"), button -> stopPlayerEmote())
                .dimensions(width - 160, 10, 68, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), button -> {
            if (selectedId != null) EmoteManager.setTitleScreenEmote(selectedId);
            EmoteManager.clearPreview();
            if (client != null) client.setScreen(parent);
        }).dimensions(width - 86, 10, 68, 20).build());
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
        selectedId = null;
        EmoteManager.clearPreview();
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
        int panelWidth = Math.min(220, Math.max(120, width / 3));
        int panelX = width - panelWidth - 18;
        int panelY = 28;
        int panelHeight = Math.max(80, height - 72);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xCC101018);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + 1, 0xFFFFD34E);
        context.fill(panelX, panelY + panelHeight - 1, panelX + panelWidth, panelY + panelHeight, 0xFFFFD34E);

        List<EmoteLibrary.Emote> emotes = new ArrayList<>(EmoteLibrary.all());
        emotes.addAll(EmoteAssetManager.all());
        int rowHeight = 30;
        context.enableScissor(18, listTop, panelX - 8, listBottom);
        try {
            for (int i = 0; i < emotes.size(); i++) {
                int y = listTop + i * rowHeight - scrollOffset;
                if (y < listTop || y + rowHeight > listBottom) continue;
                boolean selected = emotes.get(i).id().equals(selectedId);
                if (selected) context.fill(18, y, panelX - 8, y + 26, 0xAA806020);
                context.drawTextWithShadow(textRenderer, Text.literal(emotes.get(i).name()),
                        26, y + 8, selected ? 0xFFFFD34E : 0xFFFFFFFF);
            }
        } finally {
            context.disableScissor();
        }

        if (selectedId != null) EmoteManager.setPreview(selectedId);
        else EmoteManager.clearPreview();
        PlayerPreview.drawTitleScreen(context, panelX + 8, panelY + 8,
                panelX + panelWidth - 8, panelY + panelHeight - 8,
                Math.min(84, Math.max(32, panelHeight / 2)), delta);

        int trackX = panelX - 5, trackTop = listTop, trackHeight = Math.max(1, listBottom - listTop);
        int contentHeight = Math.max(trackHeight, emotes.size() * rowHeight);
        context.fill(trackX, trackTop, trackX + 3, listBottom, 0x663F4654);
        if (maxScroll > 0) {
            int thumbHeight = Math.max(18, trackHeight * trackHeight / contentHeight);
            int thumbY = trackTop + (trackHeight - thumbHeight) * scrollOffset / maxScroll;
            context.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, 0xFFFFD34E);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mouseX = click.x();
        double mouseY = click.y();
        if (click.button() == 0 && mouseX >= 18 && mouseX < width - Math.min(220, Math.max(120, width / 3)) - 26
                && mouseY >= listTop && mouseY < listBottom) {
            List<EmoteLibrary.Emote> emotes = new ArrayList<>(EmoteLibrary.all());
            emotes.addAll(EmoteAssetManager.all());
            int index = (int) ((mouseY - listTop + scrollOffset) / 30);
            if (index >= 0 && index < emotes.size()) {
                String id = emotes.get(index).id();
                selectedId = id.equals(selectedId) ? null : id;
                if (selectedId == null) EmoteManager.clearPreview();
                else EmoteManager.setPreview(selectedId);
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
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
