package cc.npwymetica.gui;

import cc.npwymetica.emote.EmoteLibrary;
import cc.npwymetica.emote.EmoteManager;
import cc.npwymetica.emote.EmoteAssetManager;
import cc.npwymetica.emote.EmotePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class EmoteScreen extends Screen {
    private final Screen parent;
    public EmoteScreen(Screen parent) {
        super(Text.literal("Npwymetica Emotes"));
        this.parent = parent;
    }

    private int scrollOffset;
    private int maxScroll;
    private int listTop;
    private int listBottom;

    @Override
    protected void init() {
        int buttonWidth = Math.min(340, this.width - 32);
        int x = (this.width - buttonWidth) / 2;
        listTop = 48;
        listBottom = this.height - 62;
        java.util.List<EmoteLibrary.Emote> emotes = new java.util.ArrayList<>(EmoteLibrary.all());
        emotes.addAll(EmoteAssetManager.all());
        int rowHeight = 24;
        maxScroll = Math.max(0, emotes.size() * rowHeight - Math.max(0, listBottom - listTop));
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
        for (int i = 0; i < emotes.size(); i++) {
            EmoteLibrary.Emote emote = emotes.get(i);
            int y = listTop + i * rowHeight - scrollOffset;
            if (y < listTop || y + 20 > listBottom) continue;
            boolean active = client != null && client.player != null
                    && EmoteManager.get(client.player.getId()) != null
                    && EmoteManager.get(client.player.getId()).id().equals(emote.id());
            String label = (active ? "■  " : "") + emote.name() + "  ·  " + emote.description();
            this.addDrawableChild(ButtonWidget.builder(
                    Text.literal(label), button -> {
                        if (client != null && client.player != null) {
                            int entityId = client.player.getId();
                            EmoteManager.ActiveEmote current = EmoteManager.get(entityId);
                            boolean toggleOff = current != null && current.id().equals(emote.id());
                            String payloadId = toggleOff ? "stop" : emote.id();
                            if (toggleOff) {
                                EmoteManager.stop(entityId);
                            } else {
                                EmoteManager.play(entityId, emote.id());
                            }
                            if (ClientPlayNetworking.canSend(EmotePayload.ID)) {
                                ClientPlayNetworking.send(new EmotePayload(entityId, payloadId));
                            }
                            // Keep the menu open so the same button can toggle the emote off.
                            clearAndInit();
                        }
                    }).dimensions(x, y, buttonWidth, 20).build());
        }
        int footerY = this.height - 28;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Models"), button -> {
            if (client != null) client.setScreen(parent instanceof CosmeticsScreen ? parent : new CosmeticsScreen());
        }).dimensions(x, footerY, 78, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), button -> {
            EmoteAssetManager.reload();
            if (client != null) client.setScreen(new EmoteScreen(parent));
        }).dimensions(x + buttonWidth - 78, footerY, 78, 20).build());
    }

    @Override
    public void render(net.minecraft.client.gui.DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 16, 0xFFFFFF);
        if (maxScroll > 0) {
            int trackTop = listTop, trackBottom = listBottom;
            int thumbHeight = Math.max(18, (trackBottom - trackTop) * (trackBottom - trackTop)
                    / Math.max(1, trackBottom - trackTop + maxScroll));
            int thumbY = trackTop + (trackBottom - trackTop - thumbHeight) * scrollOffset / maxScroll;
            context.fill(width - 8, trackTop, width - 5, trackBottom, 0x88303030);
            context.fill(width - 8, thumbY, width - 5, thumbY + thumbHeight, 0xFF83DDF2);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseY < listTop || mouseY > listBottom || maxScroll <= 0) return false;
        int next = (int) Math.max(0, Math.min(maxScroll, scrollOffset - verticalAmount * 24));
        if (next != scrollOffset) {
            scrollOffset = next;
            clearAndInit();
        }
        return true;
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() { return false; }
}
