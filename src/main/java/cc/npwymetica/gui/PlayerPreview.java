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
        var renderState = client.getEntityRenderDispatcher().getAndUpdateRenderState(player, tickDelta);
        if (renderState instanceof net.minecraft.client.render.entity.state.LivingEntityRenderState livingState) {
            // InventoryScreen's legacy helper derives rotation from the cursor.
            // Set the extracted render state directly so the preview has its own rotation.
            livingState.bodyYaw = 180.0f + yawOffset;
            livingState.relativeHeadYaw = 0.0f;
            livingState.pitch = 0.0f;
        }

        // Keep the vanilla GUI orientation correction, then pitch the entire model.
        org.joml.Quaternionf rotation = new org.joml.Quaternionf()
                .rotateZ((float) Math.PI)
                .rotateX((float) Math.toRadians(pitchOffset));
        context.addEntity(
                renderState,
                (float) size,
                new org.joml.Vector3f(0.0f, 0.0625f, 0.0f),
                rotation,
                null,
                x1, y1, x2, y2
        );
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
