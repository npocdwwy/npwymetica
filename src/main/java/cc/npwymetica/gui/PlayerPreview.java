package cc.npwymetica.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;

/**
 * Full player-skin preview using vanilla InventoryScreen entity drawer.
 * Cosmetics render via the normal feature renderer on the player model.
 */
public final class PlayerPreview {
    private PlayerPreview() {}

    /**
     * Draw the client player (with equipped cosmetics) inside a rectangle.
     *
     * @param mouseX/Y used for look-at cursor (like inventory)
     */
    public static void draw(DrawContext context, int x1, int y1, int x2, int y2,
                            int size, float mouseX, float mouseY, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return;
        ClientPlayerEntity player = client.player;

        // Center of panel
        float cx = (x1 + x2) / 2f;
        float cy = (y1 + y2) / 2f;

        try {
            // 1.21+ InventoryScreen.drawEntity(DrawContext, x1, y1, x2, y2, size, lookAt, mouseX, mouseY, entity)
            InventoryScreen.drawEntity(context, x1, y1, x2, y2, size, 0.0625f, mouseX, mouseY, player);
        } catch (Throwable t1) {
            try {
                // Older signature fallback: drawEntity(context, x, y, size, lookX, lookY, entity)
                InventoryScreen.drawEntity(context, (int) cx, (int) cy, size, cx - mouseX, cy - mouseY, player);
            } catch (Throwable t2) {
                // Last resort: simple label
                context.drawCenteredTextWithShadow(client.textRenderer,
                        net.minecraft.text.Text.literal("(preview)"),
                        (int) cx, (int) cy, 0xAAAAAA);
            }
        }
    }

    public static void drawLiving(DrawContext context, int x, int y, int size,
                                  float lookX, float lookY, LivingEntity entity) {
        try {
            InventoryScreen.drawEntity(context, x, y, size, lookX, lookY, entity);
        } catch (Throwable ignored) {}
    }
}
