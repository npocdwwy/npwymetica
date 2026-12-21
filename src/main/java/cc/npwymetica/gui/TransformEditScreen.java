package cc.npwymetica.gui;

import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.cosmetic.EquippedCosmetic;
import cc.npwymetica.cosmetic.RenderFlags;
import cc.npwymetica.cosmetic.Transform;
import cc.npwymetica.cosmetic.TransformPresets;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Click;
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

    private int previewTop, previewBottom, contentTop, footerTop;
    private int scrollOffset, maxScroll, contentBottom, presetLabelY;
    private boolean draggingPreview;
    private double previewMouseX, previewMouseY;
    private ButtonWidget applyButton, doneButton, resetButton;

    public TransformEditScreen(Screen parent, EquippedCosmetic equipped) {
        super(Text.literal("Model Transform – " + equipped.cosmetic.getDisplayName()));
        this.parent = parent;
        this.equipped = equipped;
        this.transform = equipped.transform.copy();
    }

    @Override
    protected void init() {
        previewTop = 27;
        int previewHeight = Math.min(94, Math.max(68, height / 4));
        previewBottom = previewTop + previewHeight;
        contentTop = previewBottom + 15;
        footerTop = height - 27;
        if (previewMouseX == 0 && previewMouseY == 0) {
            previewMouseX = width / 2.0;
            previewMouseY = previewTop + previewHeight / 2.0;
        }

        int fw = Math.max(52, Math.min(84, (width - 52) / 3));
        int gx = 8;
        int x = (width - (fw * 3 + gx * 2)) / 2;
        int y = contentTop + 12 - scrollOffset;

        offsetX = addField(x, y + 13, fw, transform.offsetX);
        offsetY = addField(x + fw + gx, y + 13, fw, transform.offsetY);
        offsetZ = addField(x + (fw + gx) * 2, y + 13, fw, transform.offsetZ);
        y += 48;

        rotX = addField(x, y + 13, fw, transform.rotX);
        rotY = addField(x + fw + gx, y + 13, fw, transform.rotY);
        rotZ = addField(x + (fw + gx) * 2, y + 13, fw, transform.rotZ);
        y += 48;

        scaleX = addField(x, y + 13, fw, transform.scaleX);
        scaleY = addField(x + fw + gx, y + 13, fw, transform.scaleY);
        scaleZ = addField(x + (fw + gx) * 2, y + 13, fw, transform.scaleZ);
        y += 42;

        int sg = 8;
        int sw = Math.max(84, (width - 40 - sg) / 2);
        int sx = (width - (sw * 2 + sg)) / 2;
        addDrawableChild(new SliderWidget(sx, y, sw, 18, Text.literal("Offset Y"),
                (transform.offsetY + 16) / 32.0) {
            @Override protected void updateMessage() {
                setMessage(Text.literal("Y: " + String.format("%.2f", value * 32 - 16)));
            }
            @Override protected void applyValue() {
                transform.offsetY = (float) (value * 32 - 16);
                offsetY.setText(String.format("%.2f", transform.offsetY));
            }
        });
        addDrawableChild(new SliderWidget(sx + sw + sg, y, sw, 18, Text.literal("Uniform Scale"),
                Math.max(0.05, Math.min(3, transform.scaleX)) / 3.0) {
            @Override protected void updateMessage() {
                setMessage(Text.literal("Scale: " + String.format("%.2f", value * 3)));
            }
            @Override protected void applyValue() {
                float s = (float) Math.max(0.05, value * 3);
                transform.scaleX = transform.scaleY = transform.scaleZ = s;
                scaleX.setText(String.format("%.2f", s));
                scaleY.setText(String.format("%.2f", s));
                scaleZ.setText(String.format("%.2f", s));
            }
        });
        y += 26;

        Map<String, Transform> presets = TransformPresets.forCosmetic(equipped.cosmetic);
        int count = Math.min(12, presets.size());
        int cols = width < 430 ? 3 : 4;
        int gap = 4;
        int bw = (width - 40 - gap * (cols - 1)) / cols;
        presetLabelY = y + scrollOffset;
        int i = 0;
        for (var entry : presets.entrySet()) {
            if (i >= count) break;
            final Transform preset = entry.getValue();
            String label = entry.getKey();
            if (label.length() > 12) label = label.substring(0, 11) + ".";
            int col = i % cols, row = i / cols;
            addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> {
                preset.applyTo(transform);
                refreshFields();
            }).dimensions(20 + col * (bw + gap), y + row * 21, bw, 18).build());
            i++;
        }
        y += ((count + cols - 1) / cols) * 21 + 8;

        RenderFlags flags = equipped.flags != null ? equipped.flags : new RenderFlags();
        int tw = (width - 48) / 2;
        addToggle(20, y, tw, flags.glow ? "Glow: ON" : "Glow: OFF", () -> {
            flags.glow = !flags.glow;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        });
        addToggle(28 + tw, y, tw, flags.cull ? "Cull: ON" : "Cull: OFF", () -> {
            flags.cull = !flags.cull;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        });
        y += 21;
        addToggle(20, y, tw, flags.translucent ? "Alpha: ON" : "Alpha: OFF", () -> {
            flags.translucent = !flags.translucent;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        });
        addToggle(28 + tw, y, tw, "LOD: " + (int) flags.lodDistance, () -> {
            float[] steps = {0, 24, 48, 96};
            int n = 0;
            for (int j = 0; j < steps.length; j++)
                if (Math.abs(flags.lodDistance - steps[j]) < 0.5f) n = j;
            flags.lodDistance = steps[(n + 1) % steps.length];
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        });
        y += 21;
        addToggle(20, y, tw, flags.hideFirstPerson ? "Hide 1st: ON" : "Hide 1st: OFF", () -> {
            flags.hideFirstPerson = !flags.hideFirstPerson;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        });
        addToggle(28 + tw, y, tw, flags.hideWhenInvisible ? "Hide invisible: ON" : "Hide invisible: OFF", () -> {
            flags.hideWhenInvisible = !flags.hideWhenInvisible;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        });
        y += 27;

        int uw = 58, ug = 8, ux = (width - (uw * 2 + ug)) / 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("Copy"), btn -> {
            applyValues();
            CosmeticsScreen.clipboardTransform = transform.copy();
        }).dimensions(ux, y, uw, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Paste"), btn -> {
            if (CosmeticsScreen.clipboardTransform != null) {
                CosmeticsScreen.clipboardTransform.applyTo(transform);
                refreshFields();
                clearAndInit();
            }
        }).dimensions(ux + uw + ug, y, uw, 18).build());
        y += 22;

        contentBottom = y + scrollOffset;
        maxScroll = Math.max(0, contentBottom - (footerTop - 8));
        if (scrollOffset > maxScroll) {
            scrollOffset = maxScroll;
            clearAndInit();
            return;
        }

        int aw = (width - 52) / 3, ag = 6;
        applyButton = ButtonWidget.builder(Text.literal("Apply"), btn -> {
            applyValues();
            CosmeticManager.getInstance().updateTransform(equipped.cosmetic.id, transform);
        }).dimensions(20, footerTop, aw, 20).build();
        doneButton = ButtonWidget.builder(Text.literal("Done"), btn -> {
            applyValues();
            CosmeticManager.getInstance().updateTransform(equipped.cosmetic.id, transform);
            if (client != null) client.setScreen(parent);
        }).dimensions(20 + aw + ag, footerTop, aw, 20).build();
        resetButton = ButtonWidget.builder(Text.literal("Reset"), btn -> {
            equipped.cosmetic.defaultTransform.applyTo(transform);
            refreshFields();
        }).dimensions(20 + (aw + ag) * 2, footerTop, aw, 20).build();
    }

    private TextFieldWidget addField(int x, int y, int w, float value) {
        TextFieldWidget field = new TextFieldWidget(textRenderer, x, y, w, 16, Text.empty());
        field.setText(String.format("%.2f", value));
        return addDrawableChild(field);
    }

    private void addToggle(int x, int y, int w, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> action.run())
                .dimensions(x, y, w, 18).build());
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

    private float parse(TextFieldWidget f, float fallback) {
        try { return Float.parseFloat(f.getText().trim()); }
        catch (Exception ignored) { return fallback; }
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

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        applyValues(); // Keep the 3D preview synchronized while the user edits fields.

        int px = 12, py = previewTop, pw = width - 24, ph = previewBottom - previewTop;
        context.fill(px, py, px + pw, py + ph, 0xCC101018);
        context.fill(px, py, px + pw, py + 1, 0xFF7A6AFF);
        context.fill(px, py + ph - 1, px + pw, py + ph, 0xFF7A6AFF);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("LIVE 3D PREVIEW  |  Drag to rotate"), width / 2, py + 4, 0xFFBBAAFF);

        Transform backup = equipped.transform.copy();
        transform.applyTo(equipped.transform);
        try {
            PlayerPreview.draw(context, px + 8, py + 17, px + pw - 8, py + ph - 3,
                    Math.max(30, ph - 34), (float) previewMouseX, (float) previewMouseY, delta);
        } finally {
            backup.applyTo(equipped.transform);
        }

        // Scrollable controls are clipped above the fixed footer, never beneath it.
        context.enableScissor(0, contentTop, width, Math.max(contentTop, footerTop - 6));
        super.render(context, mouseX, mouseY, delta);
        context.disableScissor();

        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);
        int y = contentTop + 12 - scrollOffset;
        drawSection(context, "OFFSET  (blocks)", y);
        drawAxes(context, y + 1);
        drawSection(context, "ROTATION  (degrees)", y + 48);
        drawAxes(context, y + 49);
        drawSection(context, "SCALE", y + 96);
        drawAxes(context, y + 97);
        context.drawTextWithShadow(textRenderer, "PRESETS", 20, presetLabelY - scrollOffset - 12, 0xFF88CCFF);

        // Footer buttons are rendered separately so the content scissor cannot clip them.
        applyButton.render(context, mouseX, mouseY, delta);
        doneButton.render(context, mouseX, mouseY, delta);
        resetButton.render(context, mouseX, mouseY, delta);
    }

    private void drawSection(DrawContext context, String label, int y) {
        context.drawTextWithShadow(textRenderer, label, 20, y - 1, 0xFFCCCCCC);
    }

    private void drawAxes(DrawContext context, int y) {
        int fw = Math.max(52, Math.min(84, (width - 52) / 3));
        int gap = 8, x = (width - (fw * 3 + gap * 2)) / 2;
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("X"), x + fw / 2, y + 2, 0xFFAAAAAA);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Y"), x + fw + gap + fw / 2, y + 2, 0xFFAAAAAA);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Z"), x + (fw + gap) * 2 + fw / 2, y + 2, 0xFFAAAAAA);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (applyButton.mouseClicked(click, doubled)
                || doneButton.mouseClicked(click, doubled)
                || resetButton.mouseClicked(click, doubled)) return true;
        if (click.button() == 0 && click.x() >= 12 && click.x() <= width - 12
                && click.y() >= previewTop && click.y() <= previewBottom) {
            draggingPreview = true;
            previewMouseX = click.x();
            previewMouseY = click.y();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (draggingPreview && click.button() == 0) {
            previewMouseX += offsetX;
            previewMouseY += offsetY;
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        applyButton.mouseReleased(click);
        doneButton.mouseReleased(click);
        resetButton.mouseReleased(click);
        if (click.button() == 0 && draggingPreview) {
            draggingPreview = false;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseY < contentTop || mouseY > footerTop) return false;
        applyValues();
        int next = (int) Math.max(0, Math.min(maxScroll, scrollOffset - verticalAmount * 24));
        if (next != scrollOffset) {
            scrollOffset = next;
            clearAndInit();
        }
        return true;
    }

    @Override
    public boolean shouldPause() { return false; }
}
