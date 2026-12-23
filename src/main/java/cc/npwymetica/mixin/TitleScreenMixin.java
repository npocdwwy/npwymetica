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
    private static final int PANEL_X = 8;

    private static int panelWidth(int screenWidth) {
        return Math.min(172, Math.max(112, screenWidth / 4));
    }

    private static int panelHeight(int screenHeight) {
        return Math.min(276, screenHeight - 48);
    }

    private static int panelY(int screenHeight, int height) {
        return Math.max(24, (screenHeight - height) / 2);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void npwymetica$addQuickAccessButtons(CallbackInfo ci) {
        Screen parent = (Screen)(Object)this;
        ScreenAccessor accessor = (ScreenAccessor)(Object)this;
        int width = accessor.npwymetica$getWidth();
        int height = accessor.npwymetica$getHeight();
        if (width < 320 || height < 220) return;

        int panelWidth = panelWidth(width);
        int panelHeight = panelHeight(height);
        int panelY = panelY(height, panelHeight);
        int buttonHeight = 16;
        int gap = 3;

        if (panelWidth < 150) {
            int buttonWidth = panelWidth - 12;
            int buttonY = panelY + panelHeight - (buttonHeight * 4 + gap * 3) - 7;
            accessor.npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Playlist"), button ->
                    MinecraftClient.getInstance().setScreen(new MusicScreen(parent)))
                    .dimensions(PANEL_X + 6, buttonY, buttonWidth, buttonHeight).build());
            accessor.npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Style"), button ->
                    MinecraftClient.getInstance().setScreen(new CosmeticsScreen()))
                    .dimensions(PANEL_X + 6, buttonY + buttonHeight + gap, buttonWidth, buttonHeight).build());
            accessor.npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Emotes"), button ->
                    MinecraftClient.getInstance().setScreen(new EmoteScreen(parent)))
                    .dimensions(PANEL_X + 6, buttonY + (buttonHeight + gap) * 2, buttonWidth, buttonHeight).build());
            accessor.npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Background"), button ->
                    MinecraftClient.getInstance().setScreen(new cc.npwymetica.gui.BackgroundScreen(parent)))
                    .dimensions(PANEL_X + 6, buttonY + (buttonHeight + gap) * 3, buttonWidth, buttonHeight).build());
        } else {
            int buttonY = panelY + panelHeight - (buttonHeight * 2 + gap) - 7;
            int buttonWidth = (panelWidth - 18 - gap) / 2;
            accessor.npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Playlist"), button ->
                    MinecraftClient.getInstance().setScreen(new MusicScreen(parent)))
                    .dimensions(PANEL_X + 6, buttonY, buttonWidth, buttonHeight).build());
            accessor.npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Style"), button ->
                    MinecraftClient.getInstance().setScreen(new CosmeticsScreen()))
                    .dimensions(PANEL_X + 6 + buttonWidth + gap, buttonY, buttonWidth, buttonHeight).build());
            accessor.npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Emotes"), button ->
                    MinecraftClient.getInstance().setScreen(new EmoteScreen(parent)))
                    .dimensions(PANEL_X + 6, buttonY + buttonHeight + gap, buttonWidth, buttonHeight).build());
            accessor.npwymetica$addDrawableChild(ButtonWidget.builder(Text.literal("Background"), button ->
                    MinecraftClient.getInstance().setScreen(new cc.npwymetica.gui.BackgroundScreen(parent)))
                    .dimensions(PANEL_X + 6 + buttonWidth + gap, buttonY + buttonHeight + gap,
                            buttonWidth, buttonHeight).build());
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void npwymetica$renderCharacterCardBackground(DrawContext context, int mouseX, int mouseY,
                                                           float delta, CallbackInfo ci) {
        ScreenAccessor accessor = (ScreenAccessor)(Object)this;
        int width = accessor.npwymetica$getWidth();
        int height = accessor.npwymetica$getHeight();
        if (width < 320 || height < 220) return;

        int panelWidth = panelWidth(width);
        int panelHeight = panelHeight(height);
        int panelY = panelY(height, panelHeight);
        int panelBottom = panelY + panelHeight;

        context.fill(PANEL_X, panelY, PANEL_X + panelWidth, panelBottom, 0xD910121A);
        context.fill(PANEL_X, panelY, PANEL_X + panelWidth, panelY + 1, 0xFF83DDF2);
        context.fill(PANEL_X, panelY, PANEL_X + 1, panelBottom, 0xAA83DDF2);
        context.fill(PANEL_X + panelWidth - 1, panelY, PANEL_X + panelWidth, panelBottom, 0xAA83DDF2);
        context.fill(PANEL_X, panelBottom - 1, PANEL_X + panelWidth, panelBottom, 0xAA83DDF2);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void npwymetica$renderCharacterPreview(DrawContext context, int mouseX, int mouseY,
                                                    float delta, CallbackInfo ci) {
        ScreenAccessor accessor = (ScreenAccessor)(Object)this;
        int width = accessor.npwymetica$getWidth();
        int height = accessor.npwymetica$getHeight();
        if (width < 320 || height < 220) return;

        EmoteManager.setPreview(EmoteManager.getTitleScreenEmote());

        int panelWidth = panelWidth(width);
        int panelHeight = panelHeight(height);
        int panelY = panelY(height, panelHeight);
        int panelBottom = panelY + panelHeight;
        int buttonBandHeight = panelWidth < 150 ? 4 * 16 + 3 * 3 : 2 * 16 + 3;
        int previewTop = panelY + 8;
        int previewBottom = panelBottom - buttonBandHeight - 14;
        int previewSize = Math.min(132, Math.max(64, (previewBottom - previewTop) * 2 / 3));

        // The preview uses a queued render-state marker so the player and
        // equipped cosmetics survive until DrawContext flushes entity commands.
        PlayerPreview.drawTitleScreen(context, PANEL_X + 4, previewTop,
                PANEL_X + panelWidth - 4, previewBottom, previewSize, delta);
    }
}
