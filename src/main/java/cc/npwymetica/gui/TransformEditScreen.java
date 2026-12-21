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
import net.minecraft.text.Text;

import java.util.Map;

public class TransformEditScreen extends Screen {
    private final Screen parent;
    private final EquippedCosmetic equipped;
    private final Transform transform;

    private TransformSlider offsetX, offsetY, offsetZ;
    private TransformSlider rotX, rotY, rotZ;
    private TransformSlider scaleX, scaleY, scaleZ;

    private int previewTop, previewBottom, contentTop, footerTop;
    private int scrollOffset, maxScroll, contentBottom, presetLabelY;
    private boolean draggingPreview;
    private float previewYaw, previewPitch;
    private long lastPreviewInteraction;
    private long returnStartTime;
    private float returnFromYaw, returnFromPitch;
    private boolean returningPreview;
    private ButtonWidget applyButton, doneButton, resetButton;

    public TransformEditScreen(Screen parent, EquippedCosmetic equipped) {
        super(Text.literal("Model Transform – " + equipped.cosmetic.getDisplayName()));
        this.parent = parent;
        this.equipped = equipped;
        this.transform = equipped.transform.copy();
    }

    @Override
    protected void init() {
        previewTop = 34;
        int previewHeight = Math.min(height - 86, Math.max(150, height - 100));
        previewBottom = previewTop + previewHeight;
        contentTop = 54;
        footerTop = height - 27;
        if (lastPreviewInteraction == 0L) lastPreviewInteraction = System.currentTimeMillis();

        int controlWidth = Math.max(190, width - 148);
        int fw = Math.max(48, Math.min(76, (controlWidth - 48) / 3));
        int gx = 6;
        int x = 12;
        int y = contentTop + 12 - scrollOffset;

        offsetX = addSlider(x, y + 13, fw, "Offset X", transform.offsetX, -16, 16,
                v -> transform.offsetX = v);
        offsetY = addSlider(x + fw + gx, y + 13, fw, "Offset Y", transform.offsetY, -16, 16,
                v -> transform.offsetY = v);
        offsetZ = addSlider(x + (fw + gx) * 2, y + 13, fw, "Offset Z", transform.offsetZ, -16, 16,
                v -> transform.offsetZ = v);
        y += 48;

        rotX = addSlider(x, y + 13, fw, "Rotate X", transform.rotX, -180, 180,
                v -> transform.rotX = v);
        rotY = addSlider(x + fw + gx, y + 13, fw, "Rotate Y", transform.rotY, -180, 180,
                v -> transform.rotY = v);
        rotZ = addSlider(x + (fw + gx) * 2, y + 13, fw, "Rotate Z", transform.rotZ, -180, 180,
                v -> transform.rotZ = v);
        y += 48;

        scaleX = addSlider(x, y + 13, fw, "Scale X", transform.scaleX, 0.05f, 3,
                v -> transform.scaleX = v);
        scaleY = addSlider(x + fw + gx, y + 13, fw, "Scale Y", transform.scaleY, 0.05f, 3,
                v -> transform.scaleY = v);
        scaleZ = addSlider(x + (fw + gx) * 2, y + 13, fw, "Scale Z", transform.scaleZ, 0.05f, 3,
                v -> transform.scaleZ = v);
        y += 42;

        int sg = 6;
        int sw = Math.max(78, (controlWidth - 24 - sg) / 2);
        int sx = 12;
        addDrawableChild(new SliderWidget(sx + sw + sg, y, sw, 18, Text.literal("Uniform Scale"),
                (Math.max(0.05f, Math.min(3f, transform.scaleX)) - 0.05) / 2.95) {
            @Override protected void updateMessage() {
                setMessage(Text.literal("Uniform: " + String.format("%.2f", 0.05 + value * 2.95)));
            }
            @Override protected void applyValue() {
                float s = (float) (0.05 + value * 2.95);
                transform.scaleX = transform.scaleY = transform.scaleZ = s;
                scaleX.setNormalizedValue((s - 0.05) / 2.95);
                scaleY.setNormalizedValue((s - 0.05) / 2.95);
                scaleZ.setNormalizedValue((s - 0.05) / 2.95);
            }
        });
        y += 26;

        Map<String, Transform> presets = TransformPresets.forCosmetic(equipped.cosmetic);
        int count = Math.min(12, presets.size());
        int cols = controlWidth < 300 ? 3 : 4;
        int gap = 4;
        int bw = (controlWidth - 24 - gap * (cols - 1)) / cols;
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
            }).dimensions(12 + col * (bw + gap), y + row * 21, bw, 18).build());
            i++;
        }
        y += ((count + cols - 1) / cols) * 21 + 8;

        RenderFlags flags = equipped.flags != null ? equipped.flags : new RenderFlags();
        int tw = (controlWidth - 36) / 2;
        addToggle(20, y, tw, flags.glow ? "Glow: ON" : "Glow: OFF", () -> {
            flags.glow = !flags.glow;
            CosmeticManager.getInstance().updateFlags(equipped.cosmetic.id, flags);
            clearAndInit();
        });
        addToggle(24 + tw, y, tw, flags.cull ? "Cull: ON" : "Cull: OFF", () -> {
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
        addToggle(24 + tw, y, tw, "LOD: " + (int) flags.lodDistance, () -> {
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

        int uw = Math.min(70, (controlWidth - 30) / 2), ug = 8, ux = 12;
        addDrawableChild(ButtonWidget.builder(Text.literal("⧉"), btn -> {
            applyValues();
            CosmeticsScreen.clipboardTransform = transform.copy();
        }).dimensions(ux, y, uw, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("▣"), btn -> {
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

        int aw = (controlWidth - 30) / 3, ag = 6;
        applyButton = ButtonWidget.builder(Text.literal("✓"), btn -> {
            applyValues();
            CosmeticManager.getInstance().updateTransform(equipped.cosmetic.id, transform);
        }).dimensions(12, footerTop, aw, 20).build();
        doneButton = ButtonWidget.builder(Text.literal("↵"), btn -> {
            applyValues();
            CosmeticManager.getInstance().updateTransform(equipped.cosmetic.id, transform);
            if (client != null) client.setScreen(parent);
        }).dimensions(12 + aw + ag, footerTop, aw, 20).build();
        resetButton = ButtonWidget.builder(Text.literal("↺"), btn -> {
            equipped.cosmetic.defaultTransform.applyTo(transform);
            refreshFields();
        }).dimensions(12 + (aw + ag) * 2, footerTop, aw, 20).build();
    }

    private static class TransformSlider extends SliderWidget {
        TransformSlider(int x, int y, int width, int height, Text message, double value) {
            super(x, y, width, height, message, value);
        }

        @Override
        protected void applyValue() {
            // Concrete sliders override this to update their associated transform value.
        }

        @Override
        protected void updateMessage() {
            // Concrete sliders provide their own label formatting.
        }

        public void setNormalizedValue(double value) {
            super.setValue(Math.max(0.0, Math.min(1.0, value)));
            updateMessage();
            applyValue();
        }
    }

    @FunctionalInterface
    private interface FloatSetter { void set(float value); }

    private TransformSlider addSlider(int x, int y, int w, String label,
                                   float current, float min, float max, FloatSetter setter) {
        TransformSlider slider = new TransformSlider(x, y, w, 18,
                Text.literal(label + ": " + String.format("%.2f", current)),
                Math.max(0, Math.min(1, (current - min) / (max - min)))) {
            @Override protected void updateMessage() {
                float v = (float) (min + value * (max - min));
                setMessage(Text.literal(label + ": " + String.format("%.2f", v)));
            }
            @Override protected void applyValue() {
                setter.set((float) (min + value * (max - min)));
            }
        };
        return addDrawableChild(slider);
    }

    private void addToggle(int x, int y, int w, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), btn -> action.run())
                .dimensions(x, y, w, 18).build());
    }

    private void applyValues() {
        // SliderWidget applies each value immediately; retained for existing action handlers.
    }

    private void refreshFields() {
        offsetX.setNormalizedValue((transform.offsetX + 16) / 32.0);
        offsetY.setNormalizedValue((transform.offsetY + 16) / 32.0);
        offsetZ.setNormalizedValue((transform.offsetZ + 16) / 32.0);
        rotX.setNormalizedValue((transform.rotX + 180) / 360.0);
        rotY.setNormalizedValue((transform.rotY + 180) / 360.0);
        rotZ.setNormalizedValue((transform.rotZ + 180) / 360.0);
        scaleX.setNormalizedValue((transform.scaleX - 0.05) / 2.95);
        scaleY.setNormalizedValue((transform.scaleY - 0.05) / 2.95);
        scaleZ.setNormalizedValue((transform.scaleZ - 0.05) / 2.95);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        applyValues(); // Keep the 3D preview synchronized while the user edits fields.

        int pw = 112, px = width - pw - 10, py = previewTop, ph = previewBottom - previewTop;
        context.fill(px, py, px + pw, py + ph, 0xCC101018);
        context.fill(px, py, px + pw, py + 1, 0xFF83DDF2);
        context.fill(px, py + ph - 1, px + pw, py + ph, 0xFF7A6AFF);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("PLAYER"), px + pw / 2, py + 5, 0xFFB5EEFF);

        Transform backup = equipped.transform.copy();
        transform.applyTo(equipped.transform);
        try {
            updatePreviewReturn();
            PlayerPreview.drawRotated(context, px + 4, py + 20, px + pw - 4, py + ph - 8,
                    Math.min(65, Math.max(42, ph / 3)), previewYaw, previewPitch, delta);
        } finally {
            backup.applyTo(equipped.transform);
        }

        // Scrollable controls are clipped above the fixed footer, never beneath it.
        context.enableScissor(0, contentTop, width - 128, Math.max(contentTop, footerTop - 6));
        super.render(context, mouseX, mouseY, delta);
        context.disableScissor();

        context.drawCenteredTextWithShadow(textRenderer, title, (width - 128) / 2, 8, 0xFFFFFF);
        int y = contentTop + 12 - scrollOffset;
        drawSection(context, "OFFSET  (blocks)", y);
        drawAxes(context, y + 1);
        drawSection(context, "ROTATION  (degrees)", y + 48);
        drawAxes(context, y + 49);
        drawSection(context, "SCALE", y + 96);
        drawAxes(context, y + 97);
        context.drawTextWithShadow(textRenderer, "PRESETS", 20, presetLabelY - scrollOffset - 12, 0xFF9DEBFF);

        // Footer buttons are rendered separately so the content scissor cannot clip them.
        applyButton.render(context, mouseX, mouseY, delta);
        doneButton.render(context, mouseX, mouseY, delta);
        resetButton.render(context, mouseX, mouseY, delta);
    }

    private void drawSection(DrawContext context, String label, int y) {
        context.drawTextWithShadow(textRenderer, label, 20, y - 1, 0xFFCCCCCC);
    }

    private void drawAxes(DrawContext context, int y) {
        int controlWidth = Math.max(190, width - 148);
        int fw = Math.max(48, Math.min(76, (controlWidth - 48) / 3));
        int gap = 6, x = 12;
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("X"), x + fw / 2, y + 2, 0xFFAAAAAA);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Y"), x + fw + gap + fw / 2, y + 2, 0xFFAAAAAA);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Z"), x + (fw + gap) * 2 + fw / 2, y + 2, 0xFFAAAAAA);
    }

    private void updatePreviewReturn() {
        if (draggingPreview) return;
        long now = System.currentTimeMillis();
        if (!returningPreview && now - lastPreviewInteraction >= 5000L) {
            returningPreview = true;
            returnStartTime = now;
            returnFromYaw = previewYaw;
            returnFromPitch = previewPitch;
        }
        if (returningPreview) {
            float progress = Math.min(1.0f, (now - returnStartTime) / 1000.0f);
            float eased = progress * progress * (3.0f - 2.0f * progress);
            previewYaw = wrapDegrees(returnFromYaw * (1.0f - eased));
            previewPitch = returnFromPitch * (1.0f - eased);
            if (progress >= 1.0f) {
                previewYaw = 0.0f;
                previewPitch = 0.0f;
                returningPreview = false;
                lastPreviewInteraction = now;
            }
        }
    }

    private static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0f;
        if (wrapped >= 180.0f) wrapped -= 360.0f;
        if (wrapped < -180.0f) wrapped += 360.0f;
        return wrapped;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (applyButton.mouseClicked(click, doubled)
                || doneButton.mouseClicked(click, doubled)
                || resetButton.mouseClicked(click, doubled)) return true;
        if (click.button() == 0 && click.x() >= width - 122 && click.x() <= width - 10
                && click.y() >= previewTop && click.y() <= previewBottom) {
            draggingPreview = true;
            returningPreview = false;
            lastPreviewInteraction = System.currentTimeMillis();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (draggingPreview && click.button() == 0) {
            previewYaw = wrapDegrees(previewYaw + (float) offsetX * 0.8f);
            previewPitch = Math.max(-85.0f, Math.min(85.0f, previewPitch + (float) offsetY * 0.8f));
            lastPreviewInteraction = System.currentTimeMillis();
            returningPreview = false;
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
            lastPreviewInteraction = System.currentTimeMillis();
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
