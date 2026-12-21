package cc.npwymetica.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;

/**
 * Full player-skin preview using the current vanilla InventoryScreen entity drawer.
 * Cosmetics render through the regular player feature renderer.
 */
public final class PlayerPreview {
    private PlayerPreview() {}

    public static void draw(DrawContext context, int x1, int y1, int x2, int y2,
                            int size, float mouseX, float mouseY, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return;

        ClientPlayerEntity player = client.player;
        InventoryScreen.drawEntity(
                context,
                x1, y1, x2, y2,
                size,
                0.0625f,
                mouseX, mouseY,
                player
        );
    }

    public static void drawRotated(DrawContext context, int x1, int y1, int x2, int y2,
                                   int size, float yawOffset, float pitchOffset, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return;
        ClientPlayerEntity player = client.player;
        float oldYaw = player.getYaw();
        float oldPitch = player.getPitch();
        float oldBodyYaw = player.getBodyYaw();
        float oldHeadYaw = player.getHeadYaw();
        try {
            float yaw = oldYaw + yawOffset;
            player.setYaw(yaw);
            player.setBodyYaw(oldBodyYaw + yawOffset);
            player.setHeadYaw(oldHeadYaw + yawOffset);
            player.setPitch(Math.max(-85.0f, Math.min(85.0f, oldPitch + pitchOffset)));
            float centerX = (x1 + x2) * 0.5f;
            float centerY = (y1 + y2) * 0.5f;
            InventoryScreen.drawEntity(context, x1, y1, x2, y2, size, 0.0625f, centerX, centerY, player);
        } finally {
            player.setYaw(oldYaw);
            player.setPitch(oldPitch);
            player.setBodyYaw(oldBodyYaw);
            player.setHeadYaw(oldHeadYaw);
        }
    }

    public static void drawLiving(DrawContext context, int x, int y, int size,
                                  float lookX, float lookY, LivingEntity entity) {
        // The generic preview helper is intentionally omitted on 1.21.11 because
        // InventoryScreen's renderer now requires the full bounding rectangle.
        if (entity == null) return;
        int half = Math.max(1, size / 2);
        InventoryScreen.drawEntity(
                context,
                x - half, y - size,
                x + half, y,
                size,
                0.0625f,
                lookX, lookY,
                entity
        );
    }
}
