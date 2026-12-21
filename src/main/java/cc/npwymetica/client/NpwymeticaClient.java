package cc.npwymetica.client;

import cc.npwymetica.Npwymetica;
import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.gui.CosmeticsScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class NpwymeticaClient implements ClientModInitializer {

    public static KeyBinding openMenuKey;

    @Override
    public void onInitializeClient() {
        Npwymetica.LOGGER.info("Initializing Npwymetica client...");

        CosmeticManager.getInstance().loadCosmetics();

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.npwymetica.open_menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.npwymetica"
        ));

        // Persist pending cosmetic changes even when the game closes before the
        // 400 ms debounce window has elapsed.
        ClientLifecycleEvents.CLIENT_STOPPING.register(client ->
                CosmeticManager.getInstance().flushSync(true));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Light sync: debounced flush of equipped.json
            CosmeticManager.getInstance().tickSync();

            while (openMenuKey.wasPressed()) {
                if (client.player != null) {
                    client.setScreen(new CosmeticsScreen());
                }
            }
        });

        Npwymetica.LOGGER.info("Npwymetica client ready. Press Right Shift to open menu.");
    }
}
