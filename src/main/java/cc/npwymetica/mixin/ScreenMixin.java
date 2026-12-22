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
    @Inject(method = "renderBackground", at = @At("TAIL"))
    private void npwymetica$renderTitleScreenBackground(DrawContext context, int mouseX, int mouseY,
                                                         float deltaTicks, CallbackInfo ci) {
        if (!((Object) this instanceof TitleScreen)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) {
            BackgroundManager.getInstance().draw(context,
                    client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
        }
    }
}
