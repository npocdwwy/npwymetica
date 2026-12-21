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
        this.addDrawableChild(new SliderWidget(20, startY + gap * 3 + 4, 160, 18,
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

        this.addDrawableChild(new SliderWidget(190, startY + gap * 3 + 4, 160, 18,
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

        addToggle(cx - 200, btnY, f.glow ? "[ON] Glow" : "[OFF] Glow", () -> {
            f.glow = !f.glow; CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        });
        addToggle(cx - 100, btnY, f.cull ? "[ON] Cull" : "[OFF] Cull", () -> {
            f.cull = !f.cull; CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        });
        addToggle(cx, btnY, f.translucent ? "[ON] Alpha" : "[OFF] Alpha", () -> {
            f.translucent = !f.translucent; CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        });
        addToggle(cx + 100, btnY, "LOD " + (int) f.lodDistance, () -> {
            float[] steps = {0, 24, 48, 96};
            int idx = 0;
            for (int i = 0; i < steps.length; i++) if (Math.abs(f.lodDistance - steps[i]) < 0.5f) idx = i;
            f.lodDistance = steps[(idx + 1) % steps.length];
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        });

        addToggle(cx - 200, btnY + 22, f.hideFirstPerson ? "[ON] Hide 1st" : "[OFF] Hide 1st", () -> {
            f.hideFirstPerson = !f.hideFirstPerson;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        });
        addToggle(cx - 70, btnY + 22, f.hideWhenInvisible ? "[ON] Hide invis" : "[OFF] Hide invis", () -> {
            f.hideWhenInvisible = !f.hideWhenInvisible;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, f); clearAndInit();
        });

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Copy"), btn -> {
            CosmeticsScreen.clipboardTransform = transform.copy();
        }).dimensions(cx + 80, btnY + 22, 50, 18).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Paste"), btn -> {
            if (CosmeticsScreen.clipboardTransform != null) {
                CosmeticsScreen.clipboardTransform.applyTo(transform);
                refreshFields();
            }
        }).dimensions(cx + 134, btnY + 22, 50, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Apply"), btn -> {
            applyValues();
            CosmeticManager.getInstance().updateTransform(equipped.cosmetic.id, transform);
        }).dimensions(cx - 110, btnY + 48, 100, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), btn -> {
            applyValues();
            CosmeticManager.getInstance().updateTransform(equipped.cosmetic.id, transform);
            if (this.client != null) this.client.setScreen(parent);
        }).dimensions(cx + 10, btnY + 48, 100, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), btn -> {
            equipped.cosmetic.defaultTransform.applyTo(transform);
            refreshFields();
        }).dimensions(cx - 50, btnY + 72, 100, 18).build());
    }

    private void addToggle(int x, int y, String label, Runnable action) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> action.run())
                .dimensions(x, y, 96, 18).build());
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
