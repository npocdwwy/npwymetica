package cc.npwymetica.gui;

import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.cosmetic.EquippedCosmetic;
import cc.npwymetica.cosmetic.RenderFlags;
import cc.npwymetica.cosmetic.Transform;
import cc.npwymetica.cosmetic.TransformPresets;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.Map;

public class TransformEditScreen extends Screen {

    private final Screen parent;
    private final EquippedCosmetic equipped;
    private final Transform transform;

    private TextFieldWidget offsetX, offsetY, offsetZ;
    private TextFieldWidget rotX, rotY, rotZ;
    private TextFieldWidget scaleX, scaleY, scaleZ;

    public TransformEditScreen(Screen parent, EquippedCosmetic equipped) {
        super(Text.literal("Edit – " + equipped.cosmetic.getDisplayName()));
        this.parent = parent;
        this.equipped = equipped;
        this.transform = equipped.transform.copy();
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int startY = 36;
        int gap = 20;

        offsetX = addField(cx - 150, startY, transform.offsetX);
        offsetY = addField(cx - 50, startY, transform.offsetY);
        offsetZ = addField(cx + 50, startY, transform.offsetZ);

        rotX = addField(cx - 150, startY + gap, transform.rotX);
        rotY = addField(cx - 50, startY + gap, transform.rotY);
        rotZ = addField(cx + 50, startY + gap, transform.rotZ);

        scaleX = addField(cx - 150, startY + gap * 2, transform.scaleX);
        scaleY = addField(cx - 50, startY + gap * 2, transform.scaleY);
        scaleZ = addField(cx + 50, startY + gap * 2, transform.scaleZ);

        // Quick sliders for Y offset and uniform scale (most used)
        int sliderWidth = Math.max(110, Math.min(160, (this.width - 60) / 2));
        int sliderGap = 10;
        int sliderX2 = 20 + sliderWidth + sliderGap;
        this.addDrawableChild(new SliderWidget(20, startY + gap * 3 + 4, sliderWidth, 18,
                Text.literal("Offset Y"), (transform.offsetY + 16) / 32.0) {
            @Override
            protected void updateMessage() {
                setMessage(Text.literal("Offset Y: " + String.format("%.1f", (value * 32 - 16))));
            }
            @Override
            protected void applyValue() {
                transform.offsetY = (float) (value * 32 - 16);
                offsetY.setText(String.format("%.2f", transform.offsetY));
            }
        });

        this.addDrawableChild(new SliderWidget(sliderX2, startY + gap * 3 + 4, sliderWidth, 18,
                Text.literal("Scale"), (Math.max(0.1, Math.min(3, transform.scaleX))) / 3.0) {
            @Override
            protected void updateMessage() {
                float s = (float) (value * 3);
                setMessage(Text.literal("Scale: " + String.format("%.2f", s)));
            }
            @Override
            protected void applyValue() {
                float s = (float) Math.max(0.05, value * 3);
                transform.scaleX = transform.scaleY = transform.scaleZ = s;
                scaleX.setText(String.format("%.2f", s));
                scaleY.setText(String.format("%.2f", s));
                scaleZ.setText(String.format("%.2f", s));
            }
        });

        // Presets
        int presetY = startY + gap * 4 + 12;
        int px = 20;
        Map<String, Transform> presets = TransformPresets.forCosmetic(equipped.cosmetic);
        int count = 0;
        for (var e : presets.entrySet()) {
            if (count >= 12) break;
            final Transform pt = e.getValue();
            String label = e.getKey();
            if (label.length() > 11) label = label.substring(0, 10) + ".";
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> {
                pt.applyTo(transform);
                refreshFields();
            }).dimensions(px, presetY, 72, 16).build());
            px += 76;
            if (px > this.width - 90) { px = 20; presetY += 18; }
            count++;
        }

        int btnY = Math.min(this.height - 100, presetY + 28);
        RenderFlags f = equipped.flags != null ? equipped.flags : new RenderFlags();

        boolean compact = this.width < 560;
        int toggleWidth = compact ? Math.min(130, (this.width - 50) / 2) : 96;
        int toggleGap = compact ? 8 : 4;
        int toggleX1 = compact ? (this.width - (toggleWidth * 2 + toggleGap)) / 2 : cx - 200;
        int toggleX2 = compact ? toggleX1 + toggleWidth + toggleGap : cx - 100;
        int toggleX3 = compact ? toggleX1 : cx;
        int toggleX4 = compact ? toggleX2 : cx + 100;

        addToggle(toggleX1, btnY, f.glow ? "[ON] Glow" : "[OFF] Glow", () -> {
            f.glow = !f.glow; CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        }, toggleWidth);
        addToggle(toggleX2, btnY, f.cull ? "[ON] Cull" : "[OFF] Cull", () -> {
            f.cull = !f.cull; CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        }, toggleWidth);
        addToggle(toggleX3, btnY + (compact ? 22 : 0), f.translucent ? "[ON] Alpha" : "[OFF] Alpha", () -> {
            f.translucent = !f.translucent; CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        }, toggleWidth);
        addToggle(toggleX4, btnY + (compact ? 22 : 0), "LOD " + (int) f.lodDistance, () -> {
            float[] steps = {0, 24, 48, 96};
            int idx = 0;
            for (int i = 0; i < steps.length; i++) if (Math.abs(f.lodDistance - steps[i]) < 0.5f) idx = i;
            f.lodDistance = steps[(idx + 1) % steps.length];
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        }, toggleWidth);

        int secondaryY = btnY + (compact ? 44 : 22);
        addToggle(compact ? toggleX1 : cx - 200, secondaryY, f.hideFirstPerson ? "[ON] Hide 1st" : "[OFF] Hide 1st", () -> {
            f.hideFirstPerson = !f.hideFirstPerson;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        }, toggleWidth);
        addToggle(compact ? toggleX2 : cx - 70, secondaryY, f.hideWhenInvisible ? "[ON] Hide invis" : "[OFF] Hide invis", () -> {
            f.hideWhenInvisible = !f.hideWhenInvisible;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        }, toggleWidth);

        int utilityY = secondaryY + 22;
        int utilityStartX = compact ? (this.width - 108) / 2 : cx + 80;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Copy"), btn -> {
            CosmeticsScreen.clipboardTransform = transform.copy();
        }).dimensions(utilityStartX, utilityY, 50, 18).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Paste"), btn -> {
            if (CosmeticsScreen.clipboardTransform != null) {
                CosmeticsScreen.clipboardTransform.applyTo(transform);
                refreshFields();
            }
        }).dimensions(utilityStartX + 54, utilityY, 50, 18).build());

        btnY = utilityY + 24;

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Apply"), btn -> {
            applyValues();
            CosmeticManager.getInstance().updateTransform(equipped.cosmetic.id, transform);
        }).dimensions(cx - 110, btnY, 100, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), btn -> {
            applyValues();
            CosmeticManager.getInstance().updateTransform(equipped.cosmetic.id, transform);
            if (this.client != null) this.client.setScreen(parent);
        }).dimensions(cx + 10, btnY, 100, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), btn -> {
            equipped.cosmetic.defaultTransform.applyTo(transform);
            refreshFields();
        }).dimensions(cx - 50, btnY + 24, 100, 18).build());
    }

    private void addToggle(int x, int y, String label, Runnable action, int width) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> action.run())
                .dimensions(x, y, width, 18).build());
    }

    private TextFieldWidget addField(int x, int y, float value) {
        TextFieldWidget field = new TextFieldWidget(this.textRenderer, x, y, 80, 16, Text.empty());
        field.setText(String.format("%.2f", value));
        this.addDrawableChild(field);
        return field;
    }

    private void applyValues() {
        transform.offsetX = parse(offsetX, transform.offsetX);
        transform.offsetY = parse(offsetY, transform.offsetY);
        transform.offsetZ = parse(offsetZ, transform.offsetZ);
        transform.rotX = parse(rotX, transform.rotX);
        transform.rotY = parse(rotY, transform.rotY);
        transform.rotZ = parse(rotZ, transform.rotZ);
        transform.scaleX = parse(scaleX, transform.scaleX);
        transform.scaleY = parse(scaleY, transform.scaleY);
        transform.scaleZ = parse(scaleZ, transform.scaleZ);
    }

    private void refreshFields() {
        offsetX.setText(String.format("%.2f", transform.offsetX));
        offsetY.setText(String.format("%.2f", transform.offsetY));
        offsetZ.setText(String.format("%.2f", transform.offsetZ));
        rotX.setText(String.format("%.2f", transform.rotX));
        rotY.setText(String.format("%.2f", transform.rotY));
        rotZ.setText(String.format("%.2f", transform.rotZ));
        scaleX.setText(String.format("%.2f", transform.scaleX));
        scaleY.setText(String.format("%.2f", transform.scaleY));
        scaleZ.setText(String.format("%.2f", transform.scaleZ));
    }

    private float parse(TextFieldWidget field, float fallback) {
        try { return Float.parseFloat(field.getText().trim()); }
        catch (NumberFormatException e) { return fallback; }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 10, 0xFFFFFF);
        int cx = this.width / 2;
        int startY = 36;
        context.drawTextWithShadow(this.textRenderer, "Offset X/Y/Z", cx - 150, startY - 12, 0xAAAAAA);
        context.drawTextWithShadow(this.textRenderer, "Rot °", cx - 150, startY + 8, 0xAAAAAA);
        context.drawTextWithShadow(this.textRenderer, "Scale", cx - 150, startY + 28, 0xAAAAAA);
        context.drawTextWithShadow(this.textRenderer, "Presets", 20, startY + 72, 0x88CCFF);
    }

    @Override
    public boolean shouldPause() { return false; }
}
