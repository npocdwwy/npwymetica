package cc.npwymetica.mixin;

import cc.npwymetica.background.BackgroundManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draw the configured background beneath Minecraft's resource/world loading UI.
 */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void npwymetica$renderLoadingBackground(DrawContext context, int mouseX,
                                                     int mouseY, float delta,
                                                     CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) {
            BackgroundManager.getInstance().draw(context,
                    client.getWindow().getScaledWidth(),
                    client.getWindow().getScaledHeight());
        }
    }
}
