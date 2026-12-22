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

    @Override
    protected void init() {
        int buttonWidth = Math.min(220, this.width - 32);
        int x = (this.width - buttonWidth) / 2;
        int y = Math.max(32, this.height / 2 - 110);
        java.util.List<EmoteLibrary.Emote> emotes = new java.util.ArrayList<>(EmoteLibrary.all());
        emotes.addAll(EmoteAssetManager.all());
        for (EmoteLibrary.Emote emote : emotes.stream().limit(12).toList()) {
            this.addDrawableChild(ButtonWidget.builder(
                    Text.literal(emote.name() + "  ·  " + emote.description()), button -> {
                        if (client != null && client.player != null) {
                            int entityId = client.player.getId();
                            EmoteManager.play(entityId, emote.id());
                            if (ClientPlayNetworking.canSend(EmotePayload.ID)) {
                                ClientPlayNetworking.send(new EmotePayload(entityId, emote.id()));
                            }
                            client.setScreen(parent);
                        }
                    }).dimensions(x, y, buttonWidth, 20).build());
            y += 24;
        }
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Stop emote"), button -> {
            if (client != null && client.player != null) {
                int entityId = client.player.getId();
                EmoteManager.stop(entityId);
                if (ClientPlayNetworking.canSend(EmotePayload.ID)) {
                    ClientPlayNetworking.send(new EmotePayload(entityId, "stop"));
                }
                client.setScreen(parent);
            }
        }).dimensions(x, y + 2, buttonWidth, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Reload custom emotes"), button -> {
            EmoteAssetManager.reload();
            if (client != null) client.setScreen(new EmoteScreen(parent));
        }).dimensions(x, y + 28, buttonWidth, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Back"), button -> close())
                .dimensions(x, y + 52, buttonWidth, 20).build());
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() { return false; }
}
