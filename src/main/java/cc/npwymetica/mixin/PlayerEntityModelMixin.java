package cc.npwymetica.mixin;

import cc.npwymetica.emote.EmoteManager;
import cc.npwymetica.emote.EmoteAssetManager;
import java.util.Map;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * BipedEntityModel owns the six shared player body-part fields.
 * PlayerEntityModel inherits them, so shadowing them on PlayerEntityModel
 * fails at runtime because Mixin only resolves shadows on the target class.
 */
@Mixin(BipedEntityModel.class)
public abstract class PlayerEntityModelMixin {
    @Shadow public ModelPart head;
    @Shadow public ModelPart body;
    @Shadow public ModelPart leftArm;
    @Shadow public ModelPart rightArm;
    @Shadow public ModelPart leftLeg;
    @Shadow public ModelPart rightLeg;

    @Inject(method = "setAngles", at = @At("TAIL"))
    private void npwymetica$applyEmote(BipedEntityRenderState state, CallbackInfo ci) {
        EmoteManager.ActiveEmote active = EmoteManager.get(state.id);
        if (active == null) return;
        float t = active.elapsedSeconds();
        if (EmoteAssetManager.apply(active.id(), t, Map.of(
                "head", head, "body", body,
                "leftarm", leftArm, "rightarm", rightArm,
                "leftleg", leftLeg, "rightleg", rightLeg))) return;
        float wave = (float) Math.sin(t * 8.0f);
        switch (active.id()) {
            case "wave" -> {
                rightArm.pitch = -2.65f + wave * 0.16f;
                rightArm.yaw = -0.25f;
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
