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
    private static net.minecraft.client.render.entity.state.PlayerEntityRenderState lastPlayerRenderState;
    private static java.util.UUID lastPlayerSkinOwner;
    private static java.util.UUID requestedSkinOwner;
    private static final net.minecraft.client.render.entity.state.PlayerEntityRenderState cachedTitleSkinState =
            new net.minecraft.client.render.entity.state.PlayerEntityRenderState();
    private static volatile boolean cachedTitleSkinReady;

    private PlayerPreview() {}

    public static void draw(DrawContext context, int x1, int y1, int x2, int y2,
                            int size, float mouseX, float mouseY, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return;

        ClientPlayerEntity player = client.player;
        var extractedState = client.getEntityRenderDispatcher().getAndUpdateRenderState(player, tickDelta);
        if (extractedState instanceof net.minecraft.client.render.entity.state.PlayerEntityRenderState playerState) {
            lastPlayerRenderState = playerState;
            lastPlayerSkinOwner = player.getUuid();
        }
        var manager = cc.npwymetica.cosmetic.CosmeticManager.getInstance();
        manager.setGuiPreviewRendering(true);
        try {
            InventoryScreen.drawEntity(
                    context,
                    x1, y1, x2, y2,
                    size,
                    0.0625f,
                    mouseX, mouseY,
                    player
            );
        } finally {
            manager.setGuiPreviewRendering(false);
        }
    }

    private static boolean uuidMatches(java.util.UUID sessionUuid, java.util.UUID cachedUuid) {
        return sessionUuid != null && sessionUuid.equals(cachedUuid);
    }

    /** Render the logged-in profile on the title screen, where no ClientPlayerEntity exists. */
    public static void drawTitleScreen(DrawContext context, int x1, int y1, int x2, int y2,
                                       int size, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;

        net.minecraft.client.render.entity.state.PlayerEntityRenderState state =
                new net.minecraft.client.render.entity.state.PlayerEntityRenderState();
        var session = client.getSession();
        java.util.UUID uuid = session.getUuidOrNull();
        if (uuid == null) uuid = java.util.UUID.nameUUIDFromBytes(
                session.getUsername().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        // Use the authenticated profile, which includes the texture property when
        // available. Rebuilding it from username/UUID discards that property and
        // can leave the title screen stuck on the default Steve texture.
        com.mojang.authlib.GameProfile profile = client.getGameProfile();
        // When the mod menu is opened from a world, extract the live player's
        // render state directly. Do not depend on another preview screen having
        // populated lastPlayerRenderState first.
        if (client.player != null) {
            var liveState = client.getEntityRenderDispatcher()
                    .getAndUpdateRenderState(client.player, tickDelta);
            if (liveState instanceof net.minecraft.client.render.entity.state.PlayerEntityRenderState playerState
                    && playerState.skinTextures != null) {
                lastPlayerRenderState = playerState;
                lastPlayerSkinOwner = client.player.getUuid();
                state.skinTextures = playerState.skinTextures;
            }
        }

        // Reuse the live skin after leaving a world, then fall back to the
        // authenticated profile lookup on the title screen.
        if (state.skinTextures == null && lastPlayerRenderState != null
                && lastPlayerSkinOwner != null
                && (uuid.equals(lastPlayerSkinOwner)
                    || uuidMatches(session.getUuidOrNull(), lastPlayerSkinOwner))) {
            state.skinTextures = lastPlayerRenderState.skinTextures;
        }
        if (state.skinTextures == null) {
            if (!uuid.equals(requestedSkinOwner)) {
                requestedSkinOwner = uuid;
                cachedTitleSkinReady = false;
                cachedTitleSkinState.skinTextures = null;
                java.util.concurrent.CompletableFuture.runAsync(() -> {
                    try {
                        var textures = client.getSkinProvider().supplySkinTextures(profile, true).get();
                        if (textures != null) {
                            cachedTitleSkinState.skinTextures = textures;
                            cachedTitleSkinReady = true;
                        } else {
                            requestedSkinOwner = null;
                        }
                    } catch (Throwable error) {
                        requestedSkinOwner = null;
                        cc.npwymetica.Npwymetica.LOGGER.warn("Could not load title-screen player skin", error);
                    }
                });
            }
            if (cachedTitleSkinReady && cachedTitleSkinState.skinTextures != null) {
                state.skinTextures = cachedTitleSkinState.skinTextures;
            }
        }
        // Some launchers or offline sessions can return no skin without throwing.
        // Always provide a valid default so the player render state is drawable.
        if (state.skinTextures == null) {
            state.skinTextures = net.minecraft.client.util.DefaultSkinHelper.getSteve();
        }

        state.entityType = net.minecraft.entity.EntityType.PLAYER;
        var previewManager = cc.npwymetica.cosmetic.CosmeticManager.getInstance();
        var previewCosmetic = previewManager.getPreviewCosmetic();
        // DrawContext queues entity rendering until after the screen method
        // returns. A temporary guiPreviewRendering flag is therefore too short
        // lived; the render-state ID marks this title/GUI preview for the feature renderer.
        state.id = previewManager.registerGuiPreviewCosmetic(
                previewManager.isCosmeticOnlyPreview() && previewCosmetic != null ? previewCosmetic.id : null,
                previewManager.isCosmeticOnlyPreview());
        state.playerName = net.minecraft.text.Text.literal(session.getUsername());
        state.displayName = state.playerName;
        state.age = (System.currentTimeMillis() % 86_400_000L) / 50.0f;
        state.height = 1.8f;
        state.width = 0.6f;
        state.standingEyeHeight = 1.62f;
        state.shadowRadius = 0.5f;
        // A manually-created render state does not pass through the vanilla
        // entity-state extractor. Set scale and pose explicitly; their Java
        // defaults are zero/null and can make the preview invisible or invalid.
        state.baseScale = 1.0f;
        state.ageScale = 1.0f;
        state.baby = false;
        state.pose = net.minecraft.entity.EntityPose.STANDING;
        state.flipUpsideDown = false;
        // Keep state visible so hideWhenInvisible does not suppress the accessory.
        // PlayerEntityModelMixin hides body parts for cosmetic-only preview IDs.
        state.invisibleToPlayer = false;
        state.bodyYaw = 180.0f;
        state.relativeHeadYaw = -12.0f;
        state.pitch = 0.0f;
        state.squaredDistanceToCamera = 0.0;
        state.light = 0x00F000F0;
        state.hatVisible = true;
        state.jacketVisible = true;
        state.leftSleeveVisible = true;
        state.rightSleeveVisible = true;
        state.leftPantsLegVisible = true;
        state.rightPantsLegVisible = true;
        state.capeVisible = true;

        org.joml.Quaternionf rotation = new org.joml.Quaternionf().rotateZ((float) Math.PI);
        org.joml.Vector3f translation = new org.joml.Vector3f(0.0f, 0.9f, 0.0f);
        var manager = cc.npwymetica.cosmetic.CosmeticManager.getInstance();
        manager.setGuiPreviewRendering(true);
        try {
            context.addEntity(state, size, translation, rotation, null, x1, y1, x2, y2);
        } finally {
            manager.setGuiPreviewRendering(false);
        }
    }

    /** Draw one selected accessory without the player body or other equipped cosmetics. */
    public static void drawCosmeticOnly(DrawContext context, int x1, int y1, int x2, int y2,
                                        int size, float mouseX, float mouseY, float tickDelta,
                                        String cosmeticId) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || cosmeticId == null) return;
        var manager = cc.npwymetica.cosmetic.CosmeticManager.getInstance();
        manager.setPreviewCosmetic(cosmeticId);
        manager.setGuiPreviewRendering(true);
        manager.setCosmeticOnlyPreview(true);
        try {
            // Use a fresh profile render state in every screen context.
            // This works both from Mod Menu (no client player) and in-world,
            // and hides the player body so only the selected accessory is visible.
            drawTitleScreen(context, x1, y1, x2, y2, size, tickDelta);
        } finally {
            manager.setCosmeticOnlyPreview(false);
            manager.setGuiPreviewRendering(false);
            manager.setPreviewCosmetic(null);
        }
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
        // Match vanilla's entity-preview framing: translate from the feet to
        // the entity's vertical midpoint, then add a small camera-space lift.
        // The requested GUI size must be normalized by the player's actual scale.
        float playerScale = player.getScale();
        float safeScale = Math.max(0.001f, playerScale);
        org.joml.Vector3f translation = new org.joml.Vector3f(
                0.0f,
                player.getHeight() / 2.0f + 0.0625f * playerScale,
                0.0f
        );
        var manager = cc.npwymetica.cosmetic.CosmeticManager.getInstance();
        manager.setGuiPreviewRendering(true);
        try {
            context.addEntity(
                    renderState,
                    size / safeScale,
                    translation,
                    rotation,
                    null,
                    x1, y1, x2, y2
            );
        } finally {
            manager.setGuiPreviewRendering(false);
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
