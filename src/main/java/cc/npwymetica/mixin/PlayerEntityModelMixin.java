package cc.npwymetica.mixin;

import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.emote.EmoteManager;
import cc.npwymetica.emote.EmoteAssetManager;
import java.util.Map;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityModel.class)
public abstract class PlayerEntityModelMixin {
    @Inject(method = "setAngles", at = @At("TAIL"))
    private void npwymetica$applyEmote(PlayerEntityRenderState state, CallbackInfo ci) {
        CosmeticManager cosmeticManager = CosmeticManager.getInstance();
        boolean guiPreview = cosmeticManager.isGuiPreviewRendering() || cosmeticManager.isGuiPreviewEntity(state.id);
        BipedEntityModel<?> previewModel = (BipedEntityModel<?>)(Object)this;
        Map<String, ModelPart> playerParts = Map.of(
                "head", previewModel.head, "body", previewModel.body,
                "leftarm", previewModel.leftArm, "rightarm", previewModel.rightArm,
                "leftleg", previewModel.leftLeg, "rightleg", previewModel.rightLeg);
        ModelPart head = previewModel.head;
        ModelPart body = previewModel.body;
        ModelPart leftArm = previewModel.leftArm;
        ModelPart rightArm = previewModel.rightArm;
        ModelPart leftLeg = previewModel.leftLeg;
        ModelPart rightLeg = previewModel.rightLeg;
        EmoteAssetManager.reset(playerParts);
        // Cosmetic-only thumbnails hide the vanilla body for one render. Always
        // restore visibility on the next model update, including after leaving
        // the cosmetics screen, otherwise head/body/legs can stay invisible.
        previewModel.head.visible = true;
        previewModel.body.visible = true;
        previewModel.leftArm.visible = true;
        previewModel.rightArm.visible = true;
        previewModel.leftLeg.visible = true;
        previewModel.rightLeg.visible = true;
        if (guiPreview && (cosmeticManager.isCosmeticOnlyPreview() || cosmeticManager.isGuiCosmeticOnlyEntity(state.id))) {
            previewModel.head.visible = false;
            previewModel.body.visible = false;
            previewModel.leftArm.visible = false;
            previewModel.rightArm.visible = false;
            previewModel.leftLeg.visible = false;
            previewModel.rightLeg.visible = false;
            return;
        }
        EmoteManager.ActiveEmote active = guiPreview
                ? EmoteManager.getPreview()
                : EmoteManager.get(state.id);
        if (active == null) return;

        float t = active.elapsedSeconds();
        if (EmoteAssetManager.apply(active.id(), t, playerParts)) return;
        float wave = (float) Math.sin(t * 8.0f);
        switch (active.id()) {
            case "wave" -> {
                rightArm.pitch = -2.65f + wave * 0.16f;
                rightArm.yaw = -0.25f;
            }
            case "heart" -> {
                // Bring both forearms inward at chest height to form a heart silhouette.
                // A restrained pulse keeps the pose readable without turning it into a dance.
                float pulse = (float) Math.sin(t * 3.2f) * 0.035f;
                leftArm.pitch = -1.05f - pulse;
                rightArm.pitch = -1.05f - pulse;
                leftArm.yaw = 0.10f;
                rightArm.yaw = -0.10f;
                leftArm.roll = -0.72f;
                rightArm.roll = 0.72f;
                head.roll = -0.08f;
            }
            case "cheer" -> {
                leftArm.pitch = -2.8f;
                rightArm.pitch = -2.8f;
                leftArm.roll = 0.25f;
                rightArm.roll = -0.25f;
            }
            case "bow" -> {
                body.pitch = 0.48f;
                head.pitch = 0.35f;
                leftArm.pitch = -0.25f;
                rightArm.pitch = -0.25f;
            }
            case "dance" -> {
                body.yaw = wave * 0.32f;
                body.roll = wave * 0.12f;
                leftArm.pitch = -1.7f + wave * 0.3f;
                rightArm.pitch = -1.7f - wave * 0.3f;
                leftLeg.yaw = wave * 0.18f;
                rightLeg.yaw = -wave * 0.18f;
            }
            case "point" -> {
                rightArm.pitch = -1.35f;
                rightArm.yaw = -0.75f;
            }
            case "sit" -> {
                leftLeg.pitch = -1.35f;
                rightLeg.pitch = -1.35f;
                leftLeg.yaw = -0.12f;
                rightLeg.yaw = 0.12f;
                body.pitch = 0.12f;
                leftArm.pitch = -0.2f;
                rightArm.pitch = -0.2f;
            }
        }
    }
}
