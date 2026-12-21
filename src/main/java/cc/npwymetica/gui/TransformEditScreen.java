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
    private int fieldTop;
    private int fieldGap;
    private int presetTop;

    public TransformEditScreen(Screen parent, EquippedCosmetic equipped) {
        super(Text.literal("Edit – " + equipped.cosmetic.getDisplayName()));
        this.parent = parent;
        this.equipped = equipped;
        this.transform = equipped.transform.copy();
    }

    @Override
    protected void init() {
        // Lay out every control from the actual GUI dimensions. The old
        // absolute coordinates pushed the last row below the screen and
        // allowed preset/toggle buttons to collide at common GUI scales.
        fieldTop = this.height < 340 ? 27 : 34;
        fieldGap = this.height < 340 ? 19 : 22;

        int fieldWidth = Math.max(58, Math.min(80, (this.width - 48) / 3));
        int fieldSpacing = 8;
        int fieldsWidth = fieldWidth * 3 + fieldSpacing * 2;
        int fieldX = (this.width - fieldsWidth) / 2;

        offsetX = addField(fieldX, fieldTop, fieldWidth, transform.offsetX);
        offsetY = addField(fieldX + fieldWidth + fieldSpacing, fieldTop, fieldWidth, transform.offsetY);
        offsetZ = addField(fieldX + (fieldWidth + fieldSpacing) * 2, fieldTop, fieldWidth, transform.offsetZ);

        rotX = addField(fieldX, fieldTop + fieldGap, fieldWidth, transform.rotX);
        rotY = addField(fieldX + fieldWidth + fieldSpacing, fieldTop + fieldGap, fieldWidth, transform.rotY);
        rotZ = addField(fieldX + (fieldWidth + fieldSpacing) * 2, fieldTop + fieldGap, fieldWidth, transform.rotZ);

        scaleX = addField(fieldX, fieldTop + fieldGap * 2, fieldWidth, transform.scaleX);
        scaleY = addField(fieldX + fieldWidth + fieldSpacing, fieldTop + fieldGap * 2, fieldWidth, transform.scaleY);
        scaleZ = addField(fieldX + (fieldWidth + fieldSpacing) * 2, fieldTop + fieldGap * 2, fieldWidth, transform.scaleZ);

        int sliderY = fieldTop + fieldGap * 3 + 4;
        int sliderGap = 8;
        int sliderWidth = Math.max(90, (this.width - 40 - sliderGap) / 2);
        int sliderX1 = (this.width - (sliderWidth * 2 + sliderGap)) / 2;
        int sliderX2 = sliderX1 + sliderWidth + sliderGap;

        this.addDrawableChild(new SliderWidget(sliderX1, sliderY, sliderWidth, 18,
                Text.literal("Offset Y"), (transform.offsetY + 16) / 32.0) {
            @Override
            protected void updateMessage() {
                setMessage(Text.literal("Offset Y: " + String.format("%.1f", value * 32 - 16)));
            }
            @Override
            protected void applyValue() {
                transform.offsetY = (float) (value * 32 - 16);
                offsetY.setText(String.format("%.2f", transform.offsetY));
            }
        });

        this.addDrawableChild(new SliderWidget(sliderX2, sliderY, sliderWidth, 18,
                Text.literal("Scale"), Math.max(0.1, Math.min(3, transform.scaleX)) / 3.0) {
            @Override
            protected void updateMessage() {
                setMessage(Text.literal("Scale: " + String.format("%.2f", value * 3)));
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

        Map<String, Transform> presets = TransformPresets.forCosmetic(equipped.cosmetic);
        int presetCount = Math.min(12, presets.size());
        int presetColumns = this.width < 430 ? 3 : 4;
        int presetGap = 4;
        int presetWidth = (this.width - 40 - presetGap * (presetColumns - 1)) / presetColumns;
        int presetHeight = 18;
        int presetRowGap = 3;
        presetTop = sliderY + 24;
        int presetIndex = 0;
        for (var entry : presets.entrySet()) {
            if (presetIndex >= presetCount) break;
            final Transform preset = entry.getValue();
            String label = entry.getKey();
            if (label.length() > 12) label = label.substring(0, 11) + ".";
            int col = presetIndex % presetColumns;
            int row = presetIndex / presetColumns;
            int x = 20 + col * (presetWidth + presetGap);
            int y = presetTop + row * (presetHeight + presetRowGap);
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> {
                preset.applyTo(transform);
                refreshFields();
            }).dimensions(x, y, presetWidth, presetHeight).build());
            presetIndex++;
        }

        int presetRows = (presetCount + presetColumns - 1) / presetColumns;
        int toggleTop = presetTop + presetRows * (presetHeight + presetRowGap) + 6;
        int toggleGapX = 8;
        int toggleGapY = 3;
        int toggleWidth = (this.width - 40 - toggleGapX) / 2;
        int leftX = 20;
        int rightX = leftX + toggleWidth + toggleGapX;
        RenderFlags flags = equipped.flags != null ? equipped.flags : new RenderFlags();

        addToggle(leftX, toggleTop, flags.glow ? "[ON] Glow" : "[OFF] Glow", () -> {
            flags.glow = !flags.glow;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        }, toggleWidth);
        addToggle(rightX, toggleTop, flags.cull ? "[ON] Cull" : "[OFF] Cull", () -> {
            flags.cull = !flags.cull;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        }, toggleWidth);

        int row2 = toggleTop + 18 + toggleGapY;
        addToggle(leftX, row2, flags.translucent ? "[ON] Alpha" : "[OFF] Alpha", () -> {
            flags.translucent = !flags.translucent;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        }, toggleWidth);
        addToggle(rightX, row2, "LOD " + (int) flags.lodDistance, () -> {
            float[] steps = {0, 24, 48, 96};
            int index = 0;
            for (int i = 0; i < steps.length; i++) {
                if (Math.abs(flags.lodDistance - steps[i]) < 0.5f) index = i;
            }
            flags.lodDistance = steps[(index + 1) % steps.length];
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        }, toggleWidth);

        int row3 = row2 + 18 + toggleGapY;
        addToggle(leftX, row3, flags.hideFirstPerson ? "[ON] Hide 1st" : "[OFF] Hide 1st", () -> {
            flags.hideFirstPerson = !flags.hideFirstPerson;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        }, toggleWidth);
        addToggle(rightX, row3, flags.hideWhenInvisible ? "[ON] Hide invis" : "[OFF] Hide invis", () -> {
            flags.hideWhenInvisible = !flags.hideWhenInvisible;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        }, toggleWidth);

        int utilityY = row3 + 24;
        int utilityWidth = 52;
        int utilityGap = 6;
        int utilityX = (this.width - (utilityWidth * 2 + utilityGap)) / 2;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Copy"), btn -> {
            CosmeticsScreen.clipboardTransform = transform.copy();
        }).dimensions(utilityX, utilityY, utilityWidth, 18).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Paste"), btn -> {
            if (CosmeticsScreen.clipboardTransform != null) {
                CosmeticsScreen.clipboardTransform.applyTo(transform);
                refreshFields();
            }
        }).dimensions(utilityX + utilityWidth + utilityGap, utilityY, utilityWidth, 18).build());

        int actionY = utilityY + 22;
        int actionGap = 6;
        int actionWidth = (this.width - 40 - actionGap * 2) / 3;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Apply"), btn -> {
            applyValues();
            CosmeticManager.getInstance().updateTransform(equipped.cosmetic.id, transform);
        }).dimensions(20, actionY, actionWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), btn -> {
            applyValues();
            CosmeticManager.getInstance().updateTransform(equipped.cosmetic.id, transform);
            if (this.client != null) this.client.setScreen(parent);
        }).dimensions(20 + actionWidth + actionGap, actionY, actionWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Reset"), btn -> {
            equipped.cosmetic.defaultTransform.applyTo(transform);
            refreshFields();
        }).dimensions(20 + (actionWidth + actionGap) * 2, actionY, actionWidth, 20).build());
    }

    private void addToggle(int x, int y, String label, Runnable action, int width) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> action.run())
                .dimensions(x, y, width, 18).build());
    }

    private TextFieldWidget addField(int x, int y, int width, float value) {
        TextFieldWidget field = new TextFieldWidget(this.textRenderer, x, y, width, 16, Text.empty());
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
        context.drawTextWithShadow(this.textRenderer, "Offset X/Y/Z", 20, fieldTop - 12, 0xAAAAAA);
        context.drawTextWithShadow(this.textRenderer, "Rot °", 20, fieldTop + fieldGap - 12, 0xAAAAAA);
        context.drawTextWithShadow(this.textRenderer, "Scale", 20, fieldTop + fieldGap * 2 - 12, 0xAAAAAA);
        context.drawTextWithShadow(this.textRenderer, "Presets", 20, presetTop - 12, 0x88CCFF);
    }

    @Override
    public boolean shouldPause() { return false; }
}
