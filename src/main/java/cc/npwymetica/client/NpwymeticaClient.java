package cc.npwymetica.client;

import cc.npwymetica.Npwymetica;
import cc.npwymetica.background.BackgroundManager;
import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.emote.EmoteManager;
import cc.npwymetica.emote.EmoteAssetManager;
import cc.npwymetica.emote.EmotePayload;
import cc.npwymetica.gui.CosmeticsScreen;
import cc.npwymetica.gui.EmoteScreen;
import cc.npwymetica.sync.CosmeticModelChunkPayload;
import cc.npwymetica.sync.CosmeticStatePayload;
import cc.npwymetica.sync.CosmeticSyncManager;
import cc.npwymetica.sync.CosmeticSyncRequestPayload;
import cc.npwymetica.sync.RemoteCosmeticManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class NpwymeticaClient implements ClientModInitializer {
    public static KeyBinding openMenuKey;
    public static KeyBinding openEmotesKey;

    @Override
    public void onInitializeClient() {
        Npwymetica.LOGGER.info("Initializing Npwymetica client...");

        ClientPlayNetworking.registerGlobalReceiver(EmotePayload.ID, (payload, context) -> {
            if ("stop".equals(payload.emoteId())) EmoteManager.stop(payload.entityId());
            else EmoteManager.play(payload.entityId(), payload.emoteId());
        });
        ClientPlayNetworking.registerGlobalReceiver(CosmeticStatePayload.ID, (payload, context) ->
                RemoteCosmeticManager.receiveState(payload.entityId(), payload.stateJson()));
        ClientPlayNetworking.registerGlobalReceiver(CosmeticModelChunkPayload.ID, (payload, context) ->
                RemoteCosmeticManager.receiveChunk(payload));
        ClientPlayNetworking.registerGlobalReceiver(CosmeticSyncRequestPayload.ID, (payload, context) ->
                CosmeticSyncManager.syncNow(true));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> CosmeticSyncManager.onJoin());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            CosmeticSyncManager.onDisconnect();
            EmoteManager.clear();
        });

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(Npwymetica.MOD_ID, "main"));
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.npwymetica.open_menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        openEmotesKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.npwymetica.open_emotes", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, category));

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            CosmeticManager.getInstance().flushSync(true);
            EmoteManager.clear();
            RemoteCosmeticManager.clear();
            BackgroundManager.getInstance().shutdown();
        });

        final boolean[] assetsLoaded = {false};
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // GPU texture registration must wait until Minecraft has initialized
            // its render backend and texture manager.
            if (!assetsLoaded[0]) {
                CosmeticManager.getInstance().loadCosmetics();
                EmoteAssetManager.reload();
                assetsLoaded[0] = true;
            }
            CosmeticManager.getInstance().tickSync();
            CosmeticSyncManager.tick();
            BackgroundManager.getInstance().tick(client);
            while (openMenuKey.wasPressed()) if (client.player != null) client.setScreen(new CosmeticsScreen());
            while (openEmotesKey.wasPressed())
                if (client.player != null) client.setScreen(new EmoteScreen(client.currentScreen));
        });
        Npwymetica.LOGGER.info("Npwymetica ready. Right Shift: cosmetics, G: emotes.");
    }
}
