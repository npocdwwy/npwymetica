package cc.npwymetica.mixin;

import cc.npwymetica.background.BackgroundManager;
import cc.npwymetica.emote.EmoteManager;
import cc.npwymetica.gui.CosmeticsScreen;
import cc.npwymetica.gui.EmoteScreen;
import cc.npwymetica.gui.MusicScreen;
import cc.npwymetica.gui.PlayerPreview;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Inject(method = "init", at = @At("TAIL"))
    private void npwymetica$addQuickAccessButtons(CallbackInfo ci) {
        Screen parent = (Screen)(Object)this;

        if (((ScreenAccessor)(Object)this).npwymetica$getWidth() >= 700 && ((ScreenAccessor)(Object)this).npwymetica$getHeight() >= 360) {
            int panelWidth = Math.min(190, Math.max(166, ((ScreenAccessor)(Object)this).npwymetica$getWidth() / 5));
            int panelHeight = Math.min(276, ((ScreenAccessor)(Object)this).npwymetica$getHeight() - 72);
            int panelX = 12;
            int panelY = Math.max(36, (((ScreenAccessor)(Object)this).npwymetica$getHeight() - panelHeight) / 2);
            int buttonY = panelY + panelHeight - 48;
            int gap = 5;
            int buttonWidth = (panelWidth - 18 - gap) / 2;

            ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Music"), button ->
                    MinecraftClient.getInstance().setScreen(new MusicScreen(parent)))
                    .dimensions(panelX + 6, buttonY, buttonWidth, 20).build());
            ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Style"), button ->
                    MinecraftClient.getInstance().setScreen(new CosmeticsScreen()))
                    .dimensions(panelX + 6 + buttonWidth + gap, buttonY, buttonWidth, 20).build());
            ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Emotes"), button ->
                    MinecraftClient.getInstance().setScreen(new EmoteScreen(parent)))
                    .dimensions(panelX + 6, buttonY + 23, panelWidth - 12, 20).build());
        } else {
            int buttonWidth = 58;
            int gap = 4;
            int totalWidth = buttonWidth * 3 + gap * 2;
            int startX = Math.max(4, ((ScreenAccessor)(Object)this).npwymetica$getWidth() - totalWidth - 8);
            ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Music"), button ->
                    MinecraftClient.getInstance().setScreen(new MusicScreen(parent)))
                    .dimensions(startX, 8, buttonWidth, 20).build());
            ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Style"), button ->
                    MinecraftClient.getInstance().setScreen(new CosmeticsScreen()))
                    .dimensions(startX + buttonWidth + gap, 8, buttonWidth, 20).build());
            ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Emotes"), button ->
                    MinecraftClient.getInstance().setScreen(new EmoteScreen(parent)))
                    .dimensions(startX + (buttonWidth + gap) * 2, 8, buttonWidth, 20).build());
        }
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
    private void npwymetica$renderCharacterCardBackground(DrawContext context, int mouseX, int mouseY,
                                                           float delta, CallbackInfo ci) {
        if (((ScreenAccessor)(Object)this).npwymetica$getWidth() < 700 || ((ScreenAccessor)(Object)this).npwymetica$getHeight() < 360) return;
        int panelWidth = Math.min(190, Math.max(166, ((ScreenAccessor)(Object)this).npwymetica$getWidth() / 5));
        int panelHeight = Math.min(276, ((ScreenAccessor)(Object)this).npwymetica$getHeight() - 72);
        int panelX = 12;
        int panelY = Math.max(36, (((ScreenAccessor)(Object)this).npwymetica$getHeight() - panelHeight) / 2);
        int panelBottom = panelY + panelHeight;

        // Draw the card before vanilla widgets so it cannot cover the quick-access buttons.
        context.fill(panelX, panelY, panelX + panelWidth, panelBottom, 0xD910121A);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + 1, 0xFF83DDF2);
        context.fill(panelX, panelY, panelX + 1, panelBottom, 0xAA83DDF2);
        context.fill(panelX + panelWidth - 1, panelY, panelX + panelWidth, panelBottom, 0xAA83DDF2);
        context.fill(panelX, panelBottom - 1, panelX + panelWidth, panelBottom, 0xAA83DDF2);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void npwymetica$renderCharacterPreview(DrawContext context, int mouseX, int mouseY,
                                                    float delta, CallbackInfo ci) {
        if (((ScreenAccessor)(Object)this).npwymetica$getWidth() < 700 || ((ScreenAccessor)(Object)this).npwymetica$getHeight() < 360) return;

        EmoteManager.setPreview(EmoteManager.getTitleScreenEmote());

        int panelWidth = Math.min(190, Math.max(166, ((ScreenAccessor)(Object)this).npwymetica$getWidth() / 5));
        int panelHeight = Math.min(276, ((ScreenAccessor)(Object)this).npwymetica$getHeight() - 72);
        int panelX = 12;
        int panelY = Math.max(36, (((ScreenAccessor)(Object)this).npwymetica$getHeight() - panelHeight) / 2);
        int panelBottom = panelY + panelHeight;

        // Character details are drawn after vanilla widgets; the card background is drawn at render HEAD.
        MinecraftClient client = MinecraftClient.getInstance();
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal("NPW YMETICA"), panelX + panelWidth / 2, panelY + 8, 0xFFB5EEFF);

        int previewBottom = panelBottom - 76;
        PlayerPreview.drawTitleScreen(context, panelX + 5, panelY + 26,
                panelX + panelWidth - 5, previewBottom,
                Math.min(118, Math.max(72, (previewBottom - panelY - 26) / 2)), delta);

        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal(client.getSession().getUsername()),
                panelX + panelWidth / 2, panelBottom - 69, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal("Emote: " + EmoteManager.getTitleScreenEmote()),
                panelX + panelWidth / 2, panelBottom - 57, 0xFF9AA6B8);
    }
}
