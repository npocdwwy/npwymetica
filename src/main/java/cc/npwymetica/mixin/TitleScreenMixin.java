package cc.npwymetica.mixin;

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

        if (((ScreenAccessor)(Object)this).npwymetica$getWidth() >= 480 && ((ScreenAccessor)(Object)this).npwymetica$getHeight() >= 280) {
            int panelWidth = Math.min(190, Math.max(120, ((ScreenAccessor)(Object)this).npwymetica$getWidth() / 4));
            int panelHeight = Math.min(276, ((ScreenAccessor)(Object)this).npwymetica$getHeight() - 72);
            int panelX = 12;
            int panelY = Math.max(36, (((ScreenAccessor)(Object)this).npwymetica$getHeight() - panelHeight) / 2);
            if (panelWidth < 150) {
                int buttonY = panelY + panelHeight - 70;
                int buttonWidth = panelWidth - 12;
                ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Music"), button ->
                        MinecraftClient.getInstance().setScreen(new MusicScreen(parent)))
                        .dimensions(panelX + 6, buttonY, buttonWidth, 20).build());
                ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Style"), button ->
                        MinecraftClient.getInstance().setScreen(new CosmeticsScreen()))
                        .dimensions(panelX + 6, buttonY + 22, buttonWidth, 20).build());
                ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Emotes"), button ->
                        MinecraftClient.getInstance().setScreen(new EmoteScreen(parent)))
                        .dimensions(panelX + 6, buttonY + 44, buttonWidth, 20).build());
            } else {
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
            }
        } else if (((ScreenAccessor)(Object)this).npwymetica$getHeight() >= 360) {
            // On narrow screens put shortcuts below the vanilla menu group.
            int buttonWidth = 64;
            int startX = 8;
            int startY = ((ScreenAccessor)(Object)this).npwymetica$getHeight() - 76;
            ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Music"), button ->
                    MinecraftClient.getInstance().setScreen(new MusicScreen(parent)))
                    .dimensions(startX, startY, buttonWidth, 20).build());
            ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Style"), button ->
                    MinecraftClient.getInstance().setScreen(new CosmeticsScreen()))
                    .dimensions(startX, startY + 24, buttonWidth, 20).build());
            ((ScreenAccessor)(Object)this).npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Emotes"), button ->
                    MinecraftClient.getInstance().setScreen(new EmoteScreen(parent)))
                    .dimensions(startX, startY + 48, buttonWidth, 20).build());
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void npwymetica$renderCharacterCardBackground(DrawContext context, int mouseX, int mouseY,
                                                           float delta, CallbackInfo ci) {
        if (((ScreenAccessor)(Object)this).npwymetica$getWidth() < 480 || ((ScreenAccessor)(Object)this).npwymetica$getHeight() < 280) return;
        int panelWidth = Math.min(190, Math.max(120, ((ScreenAccessor)(Object)this).npwymetica$getWidth() / 4));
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
        if (((ScreenAccessor)(Object)this).npwymetica$getWidth() < 480 || ((ScreenAccessor)(Object)this).npwymetica$getHeight() < 280) return;

        EmoteManager.setPreview(EmoteManager.getTitleScreenEmote());

        int panelWidth = Math.min(190, Math.max(120, ((ScreenAccessor)(Object)this).npwymetica$getWidth() / 4));
        int panelHeight = Math.min(276, ((ScreenAccessor)(Object)this).npwymetica$getHeight() - 72);
        int panelX = 12;
        int panelY = Math.max(36, (((ScreenAccessor)(Object)this).npwymetica$getHeight() - panelHeight) / 2);
        int panelBottom = panelY + panelHeight;

        // Character details are drawn after vanilla widgets; the card background is drawn at render HEAD.
        MinecraftClient client = MinecraftClient.getInstance();
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal("NPW YMETICA"), panelX + panelWidth / 2, panelY + 8, 0xFFB5EEFF);

        // Reserve separate vertical bands for the model, profile labels and
        // shortcut buttons. The old previewBottom left the labels underneath
        // the three vertically stacked buttons on compact GUI scales.
        int previewBottom = panelBottom - 108;
        PlayerPreview.drawTitleScreen(context, panelX + 5, panelY + 26,
                panelX + panelWidth - 5, previewBottom,
                Math.min(118, Math.max(72, (previewBottom - panelY - 26) / 2)), delta);

        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal(client.getSession().getUsername()),
                panelX + panelWidth / 2, panelBottom - 96, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal("Emote: " + EmoteManager.getTitleScreenEmote()),
                panelX + panelWidth / 2, panelBottom - 82, 0xFF9AA6B8);
    }
}
