package cc.npwymetica.gui;

import cc.npwymetica.cosmetic.Cosmetic;
import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.cosmetic.CosmeticModelBuilder;
import cc.npwymetica.cosmetic.CosmeticType;
import cc.npwymetica.cosmetic.EquippedCosmetic;
import cc.npwymetica.cosmetic.Transform;
import cc.npwymetica.pack.PackManager;
import cc.npwymetica.pack.ProfilePack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class CosmeticsScreen extends Screen {

    private final CosmeticManager manager = CosmeticManager.getInstance();
    private final PackManager packs = PackManager.getInstance();
    private int scrollOffset = 0;
    private static final int ROW_HEIGHT = 28;
    private String previewId = null;
    private float previewYaw = 0f;
    private TextFieldWidget searchBox;
    private String filterType = "ALL"; // ALL, HAT, WINGS, OTHER
    private String statusMsg = "";
    private long statusUntil = 0;

    /** Clipboard for transform copy/paste. */
    public static Transform clipboardTransform = null;

    public CosmeticsScreen() {
        super(Text.literal("Npwymetica Cosmetics"));
    }

    @Override
    protected void init() {
        int y = 52;

        searchBox = new TextFieldWidget(this.textRenderer, 20, 28, 160, 18, Text.literal("Search"));
        searchBox.setPlaceholder(Text.literal("Search..."));
        this.addDrawableChild(searchBox);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Type: " + filterType), btn -> {
            filterType = switch (filterType) {
                case "ALL" -> "HAT";
                case "HAT" -> "WINGS";
                case "WINGS" -> "OTHER";
                default -> "ALL";
            };
            this.clearAndInit();
        }).dimensions(190, 28, 80, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), btn -> {
            manager.reload();
            status("Reloaded (+ backup)");
            this.clearAndInit();
        }).dimensions(this.width - 250, 10, 70, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Backup"), btn -> {
            var p = packs.backupEquipped();
            status(p != null ? "Backup: " + p.getFileName() : "Nothing to backup");
        }).dimensions(this.width - 175, 10, 70, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Packs"), btn -> {
            if (this.client != null) this.client.setScreen(new PacksScreen(this));
        }).dimensions(this.width - 100, 10, 70, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), btn -> this.close())
                .dimensions(this.width / 2 - 40, this.height - 28, 80, 20).build());

        List<Cosmetic> list = filtered();
        int i = 0;
        for (Cosmetic cos : list) {
            final String id = cos.id;
            boolean equipped = manager.isEquipped(id);
            int btnY = y + i * ROW_HEIGHT - scrollOffset;
            if (btnY < 48 || btnY > this.height - 50) {
                i++;
                continue;
            }

            String label = (equipped ? "[E] " : "") + cos.getDisplayName();
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> {
                if (manager.isEquipped(id)) {
                    manager.unequip(id);
                    if (id.equals(previewId)) previewId = null;
                } else {
                    manager.equip(id);
                    previewId = id;
                }
                this.clearAndInit();
            }).dimensions(20, btnY, 150, 20).build());

            if (equipped) {
                EquippedCosmetic eq = manager.getEquipped(id);
                this.addDrawableChild(ButtonWidget.builder(Text.literal("Pos"), btn -> {
                    if (eq != null && this.client != null) {
                        this.client.setScreen(new TransformEditScreen(this, eq));
                    }
                }).dimensions(175, btnY, 36, 20).build());

                String animLabel = eq != null ? eq.getAnimationLabel() : "-";
                if (animLabel.length() > 10) animLabel = animLabel.substring(0, 9) + ".";
                this.addDrawableChild(ButtonWidget.builder(Text.literal(animLabel), btn -> {
                    manager.cycleAnimation(id);
                    this.clearAndInit();
                }).dimensions(215, btnY, 72, 20).build());

                this.addDrawableChild(ButtonWidget.builder(Text.literal("Copy"), btn -> {
                    if (eq != null) {
                        clipboardTransform = eq.transform.copy();
                        status("Copied transform");
                    }
                }).dimensions(291, btnY, 40, 20).build());

                this.addDrawableChild(ButtonWidget.builder(Text.literal("Paste"), btn -> {
                    if (clipboardTransform != null) {
                        manager.updateTransform(id, clipboardTransform);
                        status("Pasted transform");
                        this.clearAndInit();
                    } else status("Clipboard empty");
                }).dimensions(335, btnY, 44, 20).build());
            }

            this.addDrawableChild(ButtonWidget.builder(Text.literal("View"), btn -> previewId = id)
                    .dimensions(equipped ? 383 : 175, btnY, 40, 20).build());
            i++;
        }
    }

    private List<Cosmetic> filtered() {
        String q = searchBox != null ? searchBox.getText().trim().toLowerCase(Locale.ROOT) : "";
        return manager.getAllCosmetics().stream()
                .filter(c -> {
                    if (!filterType.equals("ALL")) {
                        try {
                            if (c.type != CosmeticType.valueOf(filterType)
                                    && !(filterType.equals("OTHER") && c.type == CosmeticType.OTHER)) {
                                // also allow partial match by name for OTHER
                                if (!filterType.equals("OTHER") || c.type.name().equals("OTHER")) {
                                    if (c.type != CosmeticType.OTHER && !c.type.name().equals(filterType))
                                        return false;
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                    if (q.isEmpty()) return true;
                    return (c.id != null && c.id.toLowerCase(Locale.ROOT).contains(q))
                            || (c.name != null && c.name.toLowerCase(Locale.ROOT).contains(q));
                })
                .collect(Collectors.toList());
    }

    private void status(String msg) {
        statusMsg = msg;
        statusUntil = System.currentTimeMillis() + 2500;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 10, 0xFFFFFF);
        context.drawTextWithShadow(this.textRenderer,
                "Search / Type filter · Copy/Paste transform · Packs · Backup",
                20, this.height - 14, 0x888888);

        if (System.currentTimeMillis() < statusUntil && statusMsg != null) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(statusMsg),
                    this.width / 2, this.height - 42, 0x88FFAA);
        }

        // Re-filter live when typing (rebuild buttons occasionally is heavy; just update preview filter list count)
        renderPreview(context, mouseX, mouseY, delta);
    }

    private void renderPreview(DrawContext context, int mouseX, int mouseY, float delta) {
        int panelX = this.width - 156;
        int panelY = 40;
        int panelW = 140;
        int panelH = 200;

        context.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xCC101018);
        context.fill(panelX, panelY, panelX + panelW, panelY + 1, 0xFF7A6AFF);
        context.fill(panelX, panelY + panelH - 1, panelX + panelW, panelY + panelH, 0xFF7A6AFF);
        context.fill(panelX, panelY, panelX + 1, panelY + panelH, 0xFF7A6AFF);
        context.fill(panelX + panelW - 1, panelY, panelX + panelW, panelY + panelH, 0xFF7A6AFF);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Player"),
                panelX + panelW / 2, panelY + 4, 0xFFFFFF);

        // Full player skin + live cosmetics (feature renderer)
        PlayerPreview.draw(context, panelX + 8, panelY + 18, panelX + panelW - 8, panelY + panelH - 8,
                55, (float) mouseX, (float) mouseY, delta);

        // Small label for selected cosmetic
        if (previewId != null) {
            Cosmetic cos = manager.getCosmetic(previewId);
            if (cos != null) {
                context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(cos.getDisplayName()),
                        panelX + panelW / 2, panelY + panelH - 14, 0x88FFCC);
            }
        }
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        boolean handled = super.keyPressed(input);
        if (searchBox != null && searchBox.isFocused()) {
            this.clearAndInit();
        }
        return handled;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scrollOffset = (int) Math.max(0, scrollOffset - verticalAmount * ROW_HEIGHT);
        this.clearAndInit();
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
