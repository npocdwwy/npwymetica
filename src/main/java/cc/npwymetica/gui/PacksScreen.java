package cc.npwymetica.gui;

import cc.npwymetica.pack.PackManager;
import cc.npwymetica.pack.ProfilePack;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.nio.file.Path;
import java.util.List;

public class PacksScreen extends Screen {

    private final Screen parent;
    private final PackManager packs = PackManager.getInstance();
    private TextFieldWidget nameField;
    private String status = "";

    public PacksScreen(Screen parent) {
        super(Text.literal("Profile Packs & Backups"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        nameField = new TextFieldWidget(this.textRenderer, 20, 40, 160, 18, Text.literal("Pack name"));
        nameField.setText("my_look");
        this.addDrawableChild(nameField);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Save current as pack"), btn -> {
            String id = nameField.getText().trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
            if (id.isEmpty()) id = "pack";
            packs.saveCurrentAsPack(id, id, "");
            status = "Saved pack: " + id;
            this.clearAndInit();
        }).dimensions(190, 40, 150, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Backup now"), btn -> {
            Path p = packs.backupEquipped();
            status = p != null ? "Backup OK: " + p.getFileName() : "No equipped.json";
        }).dimensions(350, 40, 100, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Back"), btn -> {
            if (this.client != null) this.client.setScreen(parent);
        }).dimensions(this.width / 2 - 40, this.height - 28, 80, 20).build());

        // List packs
        List<ProfilePack> list = packs.listPacks();
        int y = 70;
        for (ProfilePack pack : list) {
            if (y > this.height - 80) break;
            final ProfilePack p = pack;
            this.addDrawableChild(ButtonWidget.builder(
                    Text.literal("Apply: " + p.name + " (" + p.entries.size() + ")"),
                    btn -> {
                        packs.applyPack(p);
                        status = "Applied pack: " + p.name;
                    }).dimensions(20, y, 220, 18).build());
            y += 22;
        }

        // Backups
        int by = 70;
        List<Path> backups = packs.listBackups();
        for (Path b : backups) {
            if (by > this.height - 80) break;
            final Path bp = b;
            this.addDrawableChild(ButtonWidget.builder(
                    Text.literal("Restore: " + b.getFileName()),
                    btn -> {
                        boolean ok = packs.restoreBackup(bp);
                        status = ok ? "Restored " + bp.getFileName() : "Restore failed";
                    }).dimensions(this.width / 2 + 10, by, 240, 18).build());
            by += 22;
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFFFFF);
        context.drawTextWithShadow(this.textRenderer, "Packs (left)", 20, 58, 0x88CCFF);
        context.drawTextWithShadow(this.textRenderer, "Backups (right)", this.width / 2 + 10, 58, 0x88CCFF);
        context.drawTextWithShadow(this.textRenderer,
                "Folder: config/npwymetica/packs  ·  backups: config/npwymetica/backups",
                20, this.height - 14, 0x888888);
        if (status != null && !status.isEmpty()) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(status),
                    this.width / 2, this.height - 44, 0x88FFAA);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
