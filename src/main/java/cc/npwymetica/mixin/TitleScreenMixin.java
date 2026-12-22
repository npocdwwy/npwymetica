package cc.npwymetica.mixin;

import cc.npwymetica.background.BackgroundManager;
import cc.npwymetica.emote.EmoteManager;
import cc.npwymetica.gui.CosmeticsScreen;
import cc.npwymetica.gui.MusicScreen;
import cc.npwymetica.gui.PlayerPreview;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Shadow
    protected abstract <T extends Element & Drawable & Selectable> T addDrawableChild(T drawableElement);

    @Inject(method = "init", at = @At("TAIL"))
    private void npwymetica$addQuickAccessButtons(CallbackInfo ci) {
        int buttonWidth = 92;
        int gap = 6;
        int startX = width - buttonWidth * 2 - gap - 12;
        Screen parent = (Screen)(Object)this;

        addDrawableChild(ButtonWidget.builder(Text.literal("Music"), button ->
                MinecraftClient.getInstance().setScreen(new MusicScreen(parent)))
                .dimensions(startX, 8, buttonWidth, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Customize"), button ->
                MinecraftClient.getInstance().setScreen(new CosmeticsScreen()))
                .dimensions(startX + buttonWidth + gap, 8, buttonWidth, 20).build());
    }

    @Inject(method = "renderBackground", at = @At("TAIL"))
    private void npwymetica$renderCustomBackground(DrawContext context, int mouseX, int mouseY,
                                                   float deltaTicks, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) {
            BackgroundManager.getInstance().draw(context,
                    client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void npwymetica$renderCharacterPreview(DrawContext context, int mouseX, int mouseY,
                                                    float delta, CallbackInfo ci) {
        EmoteManager.setPreview(EmoteManager.getTitleScreenEmote());
        int panelWidth = Math.min(210, Math.max(150, width / 4));
        int panelX = width - panelWidth - 8;
        int panelTop = 34;
        int panelBottom = height - 28;
        if (panelBottom - panelTop < 100) return;

        context.fill(panelX, panelTop, panelX + panelWidth, panelBottom, 0x660A0D14);
        context.fill(panelX, panelTop, panelX + panelWidth, panelTop + 1, 0xAA83DDF2);
        PlayerPreview.drawTitleScreen(context, panelX + 4, panelTop + 4,
                panelX + panelWidth - 4, panelBottom - 4,
                Math.min(112, (panelBottom - panelTop) / 2), delta);
        context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer,
                Text.literal("YOUR CHARACTER"), panelX + panelWidth / 2, panelTop + 4, 0xFFB5EEFF);
    }
}
