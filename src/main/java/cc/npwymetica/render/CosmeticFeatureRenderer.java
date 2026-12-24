package cc.npwymetica.render;

import cc.npwymetica.cosmetic.AttachPoint;
import cc.npwymetica.cosmetic.Cosmetic;
import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.cosmetic.CosmeticModelBuilder;
import cc.npwymetica.cosmetic.EquippedCosmetic;
import cc.npwymetica.cosmetic.ModelCube;
import cc.npwymetica.cosmetic.ModelBone;
import cc.npwymetica.cosmetic.RenderFlags;
import cc.npwymetica.cosmetic.Transform;
import cc.npwymetica.cosmetic.animation.AnimClip;
import cc.npwymetica.sync.RemoteCosmeticManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.HashSet;

/**
 * Client-local cosmetic renderer using the queued rendering API introduced
 * by Minecraft 1.21.6+.
 */
public final class CosmeticFeatureRenderer
        extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    public CosmeticFeatureRenderer(
            FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices,
                       OrderedRenderCommandQueue queue,
                       int light,
                       PlayerEntityRenderState state,
                       float limbAngle,
                       float limbDistance) {
        MinecraftClient client = MinecraftClient.getInstance();
        CosmeticManager manager = CosmeticManager.getInstance();
        boolean queuedCosmeticPreview = manager.isGuiPreviewEntity(state.id);
        boolean guiPreview = manager.isGuiPreviewRendering() || queuedCosmeticPreview;
        if (client.player == null && !guiPreview) return;

        boolean localPlayer = guiPreview
                || (client.player != null && client.player.getId() == state.id);
        boolean playerInvisible = state.invisible;
        boolean firstPersonSelf = !guiPreview && localPlayer
                && client.options.getPerspective().isFirstPerson();
        float timeSeconds = client.world != null
                ? (client.world.getTime() + (state.age % 1.0f)) / 20.0f
                : state.age / 20.0f;
        float distToCamera = (float) Math.sqrt(Math.max(0.0, state.squaredDistanceToCamera));
        PlayerEntityModel model = getContextModel();

        List<EquippedCosmetic> renderList;
        Cosmetic queuedPreviewCosmetic = queuedCosmeticPreview
                ? manager.getCosmetic(manager.getGuiPreviewCosmeticId(state.id)) : null;
        if (localPlayer && (manager.isCosmeticOnlyPreview()
                || (queuedCosmeticPreview && queuedPreviewCosmetic != null))) {
            Cosmetic previewCosmetic = queuedPreviewCosmetic != null
                    ? queuedPreviewCosmetic : manager.getPreviewCosmetic();
            renderList = previewCosmetic == null
                    ? new ArrayList<>()
                    : new ArrayList<>(List.of(new EquippedCosmetic(previewCosmetic)));
        } else if (localPlayer) {
            renderList = new ArrayList<>(manager.getAllEquipped());
            Cosmetic previewCosmetic = manager.getPreviewCosmetic();
            if (previewCosmetic != null && !manager.isEquipped(previewCosmetic.id)) {
                renderList.add(new EquippedCosmetic(previewCosmetic));
            }
        } else {
            renderList = new ArrayList<>(RemoteCosmeticManager.getEquipped(state.id));
        }

        for (EquippedCosmetic eq : renderList) {
            Cosmetic cosmetic = eq.cosmetic;
            if (cosmetic == null) continue;

            RenderFlags flags = eq.flags != null ? eq.flags : cosmetic.renderFlags;
            if (flags == null) flags = new RenderFlags();
            if (flags.hideWhenInvisible && playerInvisible && !manager.isGuiCosmeticOnlyEntity(state.id)) continue;
            if (flags.hideFirstPerson && firstPersonSelf) continue;

            float lodScale = 1.0f;
            if (flags.lodDistance > 0 && distToCamera > flags.lodDistance) {
                if (!flags.lodSimplify) continue;
                float over = distToCamera - flags.lodDistance;
                lodScale = Math.max(0.35f, 1.0f - over / Math.max(1.0f, flags.lodDistance));
                if (lodScale < 0.4f && distToCamera > flags.lodDistance * 2.5f) continue;
            }

            matrices.push();
            try {
                // Standalone accessory thumbnails should be framed around the
                // accessory itself, not offset to the player bone at the top of
                // the full-body preview. Normal player rendering keeps its anchor.
                boolean cosmeticOnlyPreview = manager.isGuiCosmeticOnlyEntity(state.id)
                        || (guiPreview && manager.isCosmeticOnlyPreview());
                if (!cosmeticOnlyPreview) {
                    attachToBone(matrices, model, cosmetic.attachPoint);
                }
                applyTransform(matrices, eq.transform);
                if (cosmeticOnlyPreview) {
                    applyCosmeticOnlyPreviewFit(matrices, cosmetic);
                }

                Identifier texture = cosmetic.texture != null
                        ? cosmetic.texture
                        : Identifier.of("minecraft", "textures/block/white_concrete.png");
                int useLight = flags.glow ? 0xF000F0 : light;
                float alpha = flags.translucent
                        ? Math.max(0.05f, Math.min(1.0f, flags.alpha))
                        : 1.0f;
                int tint = (Math.round(alpha * 255.0f) << 24) | 0x00FFFFFF;

                String animationName = eq.selectedAnimation != null
                        ? eq.selectedAnimation : cosmetic.defaultAnimation;
                AnimClip clip = cosmetic.getAnimation(animationName);
                applyRootAnimation(matrices, clip, timeSeconds);

                if (cosmetic.hasPerFaceUV) {
                    // Build the outliner lookup once per cosmetic render, not once
                    // per cube. Cache parent chains and reuse them for the emissive pass.
                    Map<String, ModelBone> bonesById = new HashMap<>();
                    if (cosmetic.bones != null) {
                        for (ModelBone bone : cosmetic.bones) {
                            if (bone.uuid != null) bonesById.put(bone.uuid, bone);
                        }
                    }
                    Map<String, List<ModelBone>> hierarchyCache = new HashMap<>();
                    submitPerFaceCubes(queue, matrices, cosmetic, clip, timeSeconds,
                            texture, flags, useLight, alpha, lodScale, bonesById, hierarchyCache);
                    if (cosmetic.emissiveTexture != null) {
                        submitPerFaceCubes(queue, matrices, cosmetic, clip, timeSeconds,
                                cosmetic.emissiveTexture, flags, 0xF000F0, alpha, lodScale,
                                bonesById, hierarchyCache);
                    }
                } else {
                    ModelPart part = CosmeticModelBuilder.getOrBuild(cosmetic);
                    Map<ModelPart, float[]> backup = null;
                    try {
                        if (clip != null && clip.hasBoneTargets()) {
                            backup = CosmeticModelBuilder.applyBoneAnimation(
                                    part, cosmetic, clip, timeSeconds);
                        }
                        if (lodScale < 0.999f) {
                            matrices.scale(lodScale, lodScale, lodScale);
                        }
                        queue.submitModelPart(part, matrices, pickLayer(texture, flags),
                                useLight, OverlayTexture.DEFAULT_UV, null, tint, null);
                        if (cosmetic.emissiveTexture != null) {
                            queue.submitModelPart(part, matrices,
                                    pickLayer(cosmetic.emissiveTexture, flags),
                                    0xF000F0, OverlayTexture.DEFAULT_UV, null, tint, null);
                        }
                    } finally {
                        CosmeticModelBuilder.restoreBoneAnimation(backup);
                    }
                }
            } finally {
                matrices.pop();
            }
        }
    }

    private static void submitPerFaceCubes(OrderedRenderCommandQueue queue,
                                           MatrixStack matrices,
                                           Cosmetic cosmetic,
                                           AnimClip clip,
                                           float timeSeconds,
                                           Identifier texture,
                                           RenderFlags flags,
                                           int light,
                                           float alpha,
                                           float lodScale,
                                           Map<String, ModelBone> bonesById,
                                           Map<String, List<ModelBone>> hierarchyCache) {
        RenderLayer layer = pickLayer(texture, flags);
        for (ModelCube cube : cosmetic.cubes) {
            matrices.push();
            try {
                applyBoneHierarchy(matrices, cube.parentUuid, clip, timeSeconds,
                        bonesById, hierarchyCache);
                applyCubeAnimation(matrices, cube, clip, timeSeconds);
                queue.submitCustom(matrices, layer, (entry, vertexConsumer) ->
                        PerFaceCubeRenderer.render(cube, entry, vertexConsumer,
                                light, OverlayTexture.DEFAULT_UV, alpha, lodScale));
            } finally {
                matrices.pop();
            }
        }
    }

    private static RenderLayer pickLayer(Identifier texture, RenderFlags flags) {
        if (flags.translucent) return RenderLayers.entityTranslucent(texture);
        return flags.cull
                ? RenderLayers.entityCutout(texture)
                : RenderLayers.entityCutoutNoCull(texture);
    }

    private static void applyRootAnimation(MatrixStack matrices, AnimClip clip, float timeSeconds) {
        if (clip == null) return;
        AnimClip.Sample sample = clip.sample(timeSeconds);
        matrices.translate(sample.position[0] / 16.0f,
                sample.position[1] / 16.0f,
                sample.position[2] / 16.0f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sample.rotation[0]));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sample.rotation[1]));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(sample.rotation[2]));
        matrices.scale(sample.scale[0], sample.scale[1], sample.scale[2]);
    }

    /**
     * Applies Blockbench outliner transforms to per-face cubes. Group origins are
     * absolute model-space pivots, so each group rotates the existing world-space
     * cube coordinates around its own pivot without flattening child geometry.
     */
    private static void applyBoneHierarchy(MatrixStack matrices,
                                            String parentUuid,
                                            AnimClip clip,
                                            float timeSeconds,
                                            Map<String, ModelBone> bonesById,
                                            Map<String, List<ModelBone>> hierarchyCache) {
        if (parentUuid == null || bonesById.isEmpty()) return;
        List<ModelBone> chain = hierarchyCache.computeIfAbsent(parentUuid, key -> {
            List<ModelBone> result = new ArrayList<>();
            java.util.Set<String> visited = new HashSet<>();
            String current = key;
            while (current != null && visited.add(current)) {
                ModelBone bone = bonesById.get(current);
                if (bone == null) break;
                result.add(0, bone);
                current = bone.parentUuid;
            }
            return result;
        });
        for (ModelBone bone : chain) {
            matrices.translate(bone.originX / 16f, bone.originY / 16f, bone.originZ / 16f);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(bone.rotZ));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(bone.rotY));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(bone.rotX));
            matrices.translate(-bone.originX / 16f, -bone.originY / 16f, -bone.originZ / 16f);
            if (clip != null) {
                AnimClip.Sample sample = clip.sampleBone(bone.uuid, timeSeconds);
                if (sample == null && bone.name != null) sample = clip.sampleBone(bone.name, timeSeconds);
                if (sample != null) {
                    matrices.translate(sample.position[0] / 16f, sample.position[1] / 16f, sample.position[2] / 16f);
                    matrices.translate(bone.originX / 16f, bone.originY / 16f, bone.originZ / 16f);
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(sample.rotation[2]));
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sample.rotation[1]));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sample.rotation[0]));
                    matrices.scale(sample.scale[0], sample.scale[1], sample.scale[2]);
                    matrices.translate(-bone.originX / 16f, -bone.originY / 16f, -bone.originZ / 16f);
                }
            }
        }
    }

    private static void applyCubeAnimation(MatrixStack matrices,
                                            ModelCube cube,
                                            AnimClip clip,
                                            float timeSeconds) {
        if (clip == null || cube == null) return;
        AnimClip.Sample sample = cube.uuid != null
                ? clip.sampleBone(cube.uuid, timeSeconds) : null;
        if (sample == null && cube.name != null) {
            sample = clip.sampleBone(cube.name, timeSeconds);
        }
        if (sample == null) return;

        matrices.translate(sample.position[0] / 16.0f,
                sample.position[1] / 16.0f,
                sample.position[2] / 16.0f);
        matrices.translate(cube.originX / 16.0f, cube.originY / 16.0f, cube.originZ / 16.0f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sample.rotation[0]));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sample.rotation[1]));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(sample.rotation[2]));
        matrices.scale(sample.scale[0], sample.scale[1], sample.scale[2]);
        matrices.translate(-cube.originX / 16.0f, -cube.originY / 16.0f, -cube.originZ / 16.0f);
    }

    /**
     * Fits standalone accessory thumbnails to the small gallery viewport.
     * This is deliberately preview-only: equipped/world transforms are untouched.
     * CosmeticType acts as the semantic tag and supplies a small framing bias.
     */
    private static void applyCosmeticOnlyPreviewFit(MatrixStack matrices, Cosmetic cosmetic) {
        if (cosmetic.cubes == null || cosmetic.cubes.isEmpty()) return;

        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        for (ModelCube cube : cosmetic.cubes) {
            if (cube == null) continue;
            minX = Math.min(minX, Math.min(cube.fromX, cube.toX));
            minY = Math.min(minY, Math.min(cube.fromY, cube.toY));
            minZ = Math.min(minZ, Math.min(cube.fromZ, cube.toZ));
            maxX = Math.max(maxX, Math.max(cube.fromX, cube.toX));
            maxY = Math.max(maxY, Math.max(cube.fromY, cube.toY));
            maxZ = Math.max(maxZ, Math.max(cube.fromZ, cube.toZ));
        }
        if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(minZ)) return;

        float centerX = (minX + maxX) / 32.0f;
        float centerY = (minY + maxY) / 32.0f;
        float centerZ = (minZ + maxZ) / 32.0f;
        float width = Math.max(0.01f, (maxX - minX) / 16.0f);
        float height = Math.max(0.01f, (maxY - minY) / 16.0f);
        float depth = Math.max(0.01f, (maxZ - minZ) / 16.0f);
        float largest = Math.max(width, Math.max(height, depth));

        // Keep the longest dimension inside the thumbnail, while avoiding
        // extreme magnification for tiny rings or other small accessories.
        float targetSize = switch (cosmetic.type) {
            case HAT, HELMET -> 0.78f;
            case FACE -> 0.72f;
            case BACK, WINGS, ELYTRA, CAPE, ANIMATED_CAPE -> 0.88f;
            case HAND, SHOULDER -> 0.68f;
            case SHOES, PANTS -> 0.76f;
            default -> 0.78f;
        };
        float fitScale = Math.max(0.55f, Math.min(2.5f, targetSize / largest));
        float verticalBias = switch (cosmetic.type) {
            case HAT, HELMET -> -0.035f;
            case FACE -> 0.015f;
            case HAND, SHOULDER -> 0.025f;
            default -> 0.0f;
        };

        matrices.translate(centerX, centerY, centerZ);
        matrices.scale(fitScale, fitScale, fitScale);
        matrices.translate(-centerX, -centerY + verticalBias, -centerZ);
    }

    private static void attachToBone(MatrixStack matrices,
                                     PlayerEntityModel model,
                                     AttachPoint point) {
        switch (point) {
            case HEAD -> model.head.applyTransform(matrices);
            case NECK, BODY, WAIST, BACK, CAPE, ELYTRA -> model.body.applyTransform(matrices);
            case LEFT_SHOULDER, LEFT_ARM, LEFT_HAND -> model.leftArm.applyTransform(matrices);
            case RIGHT_SHOULDER, RIGHT_ARM, RIGHT_HAND -> model.rightArm.applyTransform(matrices);
            case LEFT_LEG, LEFT_FOOT -> model.leftLeg.applyTransform(matrices);
            case RIGHT_LEG, RIGHT_FOOT -> model.rightLeg.applyTransform(matrices);
        }
    }

    private static void applyTransform(MatrixStack matrices, Transform transform) {
        matrices.translate(transform.offsetX / 16.0f,
                transform.offsetY / 16.0f,
                transform.offsetZ / 16.0f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(transform.rotX));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(transform.rotY));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(transform.rotZ));
        matrices.scale(transform.scaleX, transform.scaleY, transform.scaleZ);
    }
}
