package cc.npwymetica.mixin;

import cc.npwymetica.background.BackgroundManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {
    /*
     * TitleScreen renders the panorama directly, while most other GUI screens
     * use Screen.renderBackground. Keep both paths so custom media works on
     * vanilla screens such as Create World and on other mod screens.
     */
    @Inject(method = "renderPanoramaBackground", at = @At("TAIL"))
    private void npwymetica$renderTitleScreenBackground(DrawContext context, float deltaTicks,
                                                         CallbackInfo ci) {
        if (!((Object) this instanceof TitleScreen)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) {
            BackgroundManager.getInstance().draw(context,
                    client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
        }
    }
    @Inject(method = "renderBackground", at = @At("TAIL"))
    private void npwymetica$renderBackgroundOnGuiScreens(DrawContext context, int mouseX, int mouseY,
                                                           float deltaTicks, CallbackInfo ci) {
        // These screens already draw the shared background themselves.
        if ((Object) this instanceof TitleScreen
                || (Object) this instanceof cc.npwymetica.gui.CosmeticsScreen
                || (Object) this instanceof cc.npwymetica.gui.EmoteScreen
                || (Object) this instanceof cc.npwymetica.gui.BackgroundScreen) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.currentScreen == (Object) this) {
            BackgroundManager.getInstance().draw(context,
                    client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
        }
    }

}
