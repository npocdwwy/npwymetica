package cc.npwymetica.render;

import cc.npwymetica.cosmetic.AttachPoint;
import cc.npwymetica.cosmetic.Cosmetic;
import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.cosmetic.CosmeticModelBuilder;
import cc.npwymetica.cosmetic.EquippedCosmetic;
import cc.npwymetica.cosmetic.ModelCube;
import cc.npwymetica.cosmetic.RenderFlags;
import cc.npwymetica.cosmetic.Transform;
import cc.npwymetica.cosmetic.animation.AnimClip;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import java.util.Map;

public class CosmeticFeatureRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {

    public CosmeticFeatureRenderer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                       AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
                       float tickDelta, float animationProgress, float headYaw, float headPitch) {

        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntityModel<AbstractClientPlayerEntity> model = this.getContextModel();
        CosmeticManager manager = CosmeticManager.getInstance();

        // This mod is deliberately client-local: equipped.json belongs to the local player.
        // Rendering that same list on every remote player makes all players wear the local cosmetics.
        if (client.player == null || player != client.player) return;

        boolean playerInvisible = player.isInvisible() || player.isSpectator();
        boolean firstPersonSelf = client.player == player
                && client.options.getPerspective().isFirstPerson();

        float timeSeconds = 0f;
        if (client.world != null) {
            timeSeconds = (client.world.getTime() + tickDelta) / 20f;
        }

        float distToCamera = 0f;
        if (client.getCameraEntity() != null) {
            distToCamera = (float) client.getCameraEntity().getPos().distanceTo(player.getPos());
        }

        for (EquippedCosmetic eq : manager.getAllEquipped()) {
            Cosmetic cos = eq.cosmetic;
            if (cos == null) continue;

            RenderFlags flags = eq.flags != null ? eq.flags : cos.renderFlags;
            if (flags == null) flags = new RenderFlags();

            if (flags.hideWhenInvisible && playerInvisible) continue;
            if (flags.hideFirstPerson && firstPersonSelf) continue;

            float lodScale = 1f;
            if (flags.lodDistance > 0 && distToCamera > flags.lodDistance) {
                if (!flags.lodSimplify) continue;
                float over = distToCamera - flags.lodDistance;
                float fadeRange = Math.max(1f, flags.lodDistance);
                lodScale = Math.max(0.35f, 1f - over / fadeRange);
                if (lodScale < 0.4f && distToCamera > flags.lodDistance * 2.5f) continue;
            }

            matrices.push();
            try {
            attachToBone(matrices, model, cos.attachPoint);
            applyTransform(matrices, eq.transform);

            Identifier texture = cos.texture != null
                    ? cos.texture
                    : Identifier.of("minecraft", "textures/block/white_concrete.png");
            int useLight = flags.glow ? 0xF000F0 : light;
            float alpha = flags.translucent ? Math.max(0.05f, Math.min(1f, flags.alpha)) : 1f;

            String animName = eq.selectedAnimation != null ? eq.selectedAnimation : cos.defaultAnimation;
            AnimClip clip = cos.getAnimation(animName);

            // Root animation is shared by both rendering paths so UV mode does not
            // silently disable whole-model transforms.
            applyRootAnimation(matrices, clip, timeSeconds);

            if (cos.hasPerFaceUV) {
                RenderLayer layer = pickLayer(texture, flags);
                VertexConsumer buffer = vertexConsumers.getBuffer(layer);
                for (ModelCube cube : cos.cubes) {
                    matrices.push();
                    try {
                        applyCubeAnimation(matrices, cube, clip, timeSeconds);
                        PerFaceCubeRenderer.render(cube, matrices, buffer, useLight, OverlayTexture.DEFAULT_UV, alpha, lodScale);
                    } finally {
                        matrices.pop();
                    }
                }
                // Emissive second pass uses the same transforms and UV geometry.
                if (cos.emissiveTexture != null) {
                    VertexConsumer ebuf = vertexConsumers.getBuffer(pickLayer(cos.emissiveTexture, flags));
                    for (ModelCube cube : cos.cubes) {
                        matrices.push();
                        try {
                            applyCubeAnimation(matrices, cube, clip, timeSeconds);
                            PerFaceCubeRenderer.render(cube, matrices, ebuf, 0xF000F0, OverlayTexture.DEFAULT_UV, alpha, lodScale);
                        } finally {
                            matrices.pop();
                        }
                    }
                }
            } else {
                ModelPart part = CosmeticModelBuilder.getOrBuild(cos);
                Map<ModelPart, float[]> boneBackup = null;
                try {
                    if (clip != null && clip.hasBoneTargets()) {
                        boneBackup = CosmeticModelBuilder.applyBoneAnimation(part, cos, clip, timeSeconds);
                    }
                    if (lodScale < 0.999f) matrices.scale(lodScale, lodScale, lodScale);

                    RenderLayer layer = pickLayer(texture, flags);
                    VertexConsumer buffer = vertexConsumers.getBuffer(layer);
                    part.render(matrices, buffer, useLight, OverlayTexture.DEFAULT_UV);

                    if (cos.emissiveTexture != null) {
                        VertexConsumer ebuf = vertexConsumers.getBuffer(pickLayer(cos.emissiveTexture, flags));
                        part.render(matrices, ebuf, 0xF000F0, OverlayTexture.DEFAULT_UV);
                    }
                } finally {
                    CosmeticModelBuilder.restoreBoneAnimation(boneBackup);
                }
            }

            } finally {
                matrices.pop();
            }
        }
    }

    private static RenderLayer pickLayer(Identifier texture, RenderFlags flags) {
        if (flags.translucent) {
            return RenderLayer.getEntityTranslucent(texture);
        }
        return flags.cull
                ? RenderLayer.getEntityCutout(texture)
                : RenderLayer.getEntityCutoutNoCull(texture);
    }

    private void applyRootAnimation(MatrixStack matrices, AnimClip clip, float timeSeconds) {
        if (clip == null) return;
        AnimClip.Sample s = clip.sample(timeSeconds);
        matrices.translate(s.position[0] / 16f, s.position[1] / 16f, s.position[2] / 16f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(s.rotation[0]));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s.rotation[1]));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s.rotation[2]));
        matrices.scale(s.scale[0], s.scale[1], s.scale[2]);
    }

    /** Apply an element animator around its Blockbench origin for the per-face UV renderer. */
    private void applyCubeAnimation(MatrixStack matrices, ModelCube cube, AnimClip clip, float timeSeconds) {
        if (clip == null || cube == null) return;
        AnimClip.Sample sample = null;
        if (cube.uuid != null) sample = clip.sampleBone(cube.uuid, timeSeconds);
        if (sample == null && cube.name != null) sample = clip.sampleBone(cube.name, timeSeconds);
        if (sample == null) return;

        matrices.translate(sample.position[0] / 16f, sample.position[1] / 16f, sample.position[2] / 16f);
        matrices.translate(cube.originX / 16f, cube.originY / 16f, cube.originZ / 16f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(sample.rotation[0]));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sample.rotation[1]));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(sample.rotation[2]));
        matrices.scale(sample.scale[0], sample.scale[1], sample.scale[2]);
        matrices.translate(-cube.originX / 16f, -cube.originY / 16f, -cube.originZ / 16f);
    }

    private void attachToBone(MatrixStack matrices, PlayerEntityModel<?> model, AttachPoint point) {
        switch (point) {
            case HEAD -> model.head.rotate(matrices);
            case BODY -> model.body.rotate(matrices);
            case LEFT_ARM -> model.leftArm.rotate(matrices);
            case RIGHT_ARM -> model.rightArm.rotate(matrices);
            case LEFT_LEG -> model.leftLeg.rotate(matrices);
            case RIGHT_LEG -> model.rightLeg.rotate(matrices);
            case CAPE -> model.body.rotate(matrices);
        }
    }

    private void applyTransform(MatrixStack matrices, Transform t) {
        matrices.translate(t.offsetX / 16f, t.offsetY / 16f, t.offsetZ / 16f);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(t.rotX));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t.rotY));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(t.rotZ));
        matrices.scale(t.scaleX, t.scaleY, t.scaleZ);
    }
}
