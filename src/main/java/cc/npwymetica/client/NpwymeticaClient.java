package cc.npwymetica.client;

import cc.npwymetica.Npwymetica;
import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.emote.EmoteManager;
import cc.npwymetica.emote.EmotePayload;
import cc.npwymetica.gui.CosmeticsScreen;
import cc.npwymetica.gui.EmoteScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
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
        CosmeticManager.getInstance().loadCosmetics();

        // Payload codecs must be registered on both sides before receivers are registered.
        PayloadTypeRegistry.playC2S().register(EmotePayload.ID, EmotePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(EmotePayload.ID, EmotePayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(EmotePayload.ID, (payload, context) -> {
            if ("stop".equals(payload.emoteId())) {
                EmoteManager.stop(payload.entityId());
            } else {
                EmoteManager.play(payload.entityId(), payload.emoteId());
            }
        });

        KeyBinding.Category category = KeyBinding.Category.create(
                Identifier.of(Npwymetica.MOD_ID, "main")
        );
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.npwymetica.open_menu", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, category
        ));
        openEmotesKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.npwymetica.open_emotes", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_G, category
        ));

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            CosmeticManager.getInstance().flushSync(true);
            EmoteManager.clear();
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            CosmeticManager.getInstance().tickSync();
            while (openMenuKey.wasPressed()) {
                if (client.player != null) client.setScreen(new CosmeticsScreen());
            }
            while (openEmotesKey.wasPressed()) {
                if (client.player != null) client.setScreen(new EmoteScreen(client.currentScreen));
            }
        });

        Npwymetica.LOGGER.info("Npwymetica ready. Right Shift: cosmetics, G: emotes.");
    }
}
