package cc.npwymetica.gui;

import cc.npwymetica.background.BackgroundManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public final class BackgroundScreen extends Screen {
    private final Screen parent;
    private final BackgroundManager backgrounds = BackgroundManager.getInstance();
    private int fileScroll;
    private int playlistScroll;
    private List<String> files = List.of();
    private List<String> playlist = List.of();

    public BackgroundScreen(Screen parent) {
        super(Text.literal("Background settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int leftX = 18;
        int top = 78;
        int usableWidth = Math.max(160, width - leftX - 18);
        int leftWidth = Math.max(80, Math.min(220, (usableWidth - 12) / 2));
        leftWidth = Math.min(leftWidth, usableWidth - 92);
        int rightX = leftX + leftWidth + 12;
        int rightWidth = Math.max(80, usableWidth - leftWidth - 12);

        int folderWidth = Math.min(72, Math.max(48, (width - 40) * 25 / 100));
        int reloadWidth = Math.min(64, Math.max(48, (width - 40) * 22 / 100));
        int doneWidth = Math.min(64, Math.max(48, (width - 40) * 22 / 100));
        int folderX = 8;
        int reloadX = folderX + folderWidth + 4;
        int doneX = width - doneWidth - 8;

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Image folder"), b -> {
            try {
                java.nio.file.Files.createDirectories(backgrounds.getMediaDirectory(false));
                net.minecraft.util.Util.getOperatingSystem().open(backgrounds.getMediaDirectory(false).toFile());
            } catch (Exception ignored) {}
        }).dimensions(folderX, 8, folderWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), b -> {
            backgrounds.reloadMediaFiles();
            clearAndInit();
        }).dimensions(reloadX, 8, Math.max(40, Math.min(reloadWidth, doneX - reloadX - 4)), 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> {
            if (client != null) client.setScreen(parent);
        }).dimensions(doneX, 8, doneWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Images: " + backgrounds.getImagePlayback()), b -> {
            backgrounds.setPlayback(false, nextPlayback(backgrounds.getImagePlayback()));
            clearAndInit();
        }).dimensions(18, 38, Math.min(150, leftWidth), 20).build());

        files = backgrounds.getImages();
        playlist = new ArrayList<>();
        for (String name : files) if (backgrounds.isInPlaylist(false, name)) playlist.add(name);

        int rowHeight = 25;
        int visibleRows = Math.max(1, (height - top - 42) / rowHeight);
        fileScroll = Math.max(0, Math.min(fileScroll, Math.max(0, files.size() - visibleRows)));
        playlistScroll = Math.max(0, Math.min(playlistScroll, Math.max(0, playlist.size() - visibleRows)));

        for (int i = 0; i < Math.min(visibleRows, playlist.size() - playlistScroll); i++) {
            String name = playlist.get(playlistScroll + i);
            int y = top + i * rowHeight;
            this.addDrawableChild(ButtonWidget.builder(Text.literal("− " + trim(name, leftWidth - 48)), b -> {
                backgrounds.togglePlaylist(false, name);
                clearAndInit();
            }).dimensions(leftX, y, leftWidth, 21).build());
        }

        for (int i = 0; i < Math.min(visibleRows, files.size() - fileScroll); i++) {
            String name = files.get(fileScroll + i);
            int y = top + i * rowHeight;
            int selectWidth = Math.min(72, Math.max(1, (rightWidth - 5) / 2));
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Select"), b -> {
                backgrounds.selectFile(false, name);
                clearAndInit();
            }).dimensions(rightX, y, selectWidth, 21).build());
            int playlistButtonWidth = Math.max(1, rightWidth - selectWidth - 5);
            this.addDrawableChild(ButtonWidget.builder(Text.literal(
                    backgrounds.isInPlaylist(false, name) ? "In list" : "+ List"), b -> {
                backgrounds.togglePlaylist(false, name);
                clearAndInit();
            }).dimensions(rightX + selectWidth + 5, y, playlistButtonWidth, 21).build());
        }
    }

    private String nextPlayback(String current) {
        String[] values = {"RANDOM", "SEQUENTIAL", "REPEAT_ONE", "PLAYLIST"};
        int i = java.util.Arrays.asList(values).indexOf(current);
        return values[(i + 1) % values.length];
    }

    private String trim(String value, int max) {
        if (value.length() <= max) return value;
        return value.substring(0, Math.max(1, max - 3)) + "...";
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        backgrounds.draw(context, width, height);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int usableWidth = Math.max(160, width - 36);
        int leftWidth = Math.max(80, Math.min(220, (usableWidth - 12) / 2));
        leftWidth = Math.min(leftWidth, usableWidth - 92);
        int rightX = 18 + leftWidth + 12;
        context.drawTextWithShadow(textRenderer, Text.literal("PLAYLIST"), 18, 64, 0xFFB5EEFF);
        context.drawTextWithShadow(textRenderer, Text.literal("IMAGE LIBRARY"), rightX, 64, 0xFFB5EEFF);
        context.fill(14, 74, 18 + leftWidth, height - 24, 0x55303040);
        context.fill(rightX - 4, 74, width - 14, height - 24, 0x55303040);
        if (playlist.isEmpty()) {
            context.drawTextWithShadow(textRenderer, Text.literal("Playlist is empty. Add images from the library."),
                    24, 88, 0xFFBBBBBB);
        }
        if (files.isEmpty()) {
            context.drawTextWithShadow(textRenderer, Text.literal("No supported images found."),
                    rightX + 8, 88, 0xFFBBBBBB);
        } else {
            int rowHeight = 25;
            int rightWidth = Math.max(80, width - rightX - 18);
            int selectWidth = Math.min(72, Math.max(1, (rightWidth - 5) / 2));
            int playlistButtonWidth = Math.max(1, rightWidth - selectWidth - 5);
            int nameX = rightX + selectWidth + 5 + playlistButtonWidth + 8;
            int maxChars = Math.max(1, (width - nameX - 20) / 6);
            if (maxChars >= 4) {
                for (int i = 0; i < Math.min(Math.max(1, (height - 120) / rowHeight), files.size() - fileScroll); i++) {
                    context.drawTextWithShadow(textRenderer, Text.literal(trim(files.get(fileScroll + i), maxChars)),
                            nameX, 85 + i * rowHeight, 0xFFFFFFFF);
                }
            }
        }
        context.drawTextWithShadow(textRenderer, Text.literal("Scroll to browse. Select an image or add it to the playlist."),
                18, height - 16, 0xFFAAAAAA);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int rows = Math.max(1, (height - 120) / 25);
        if (mouseX < width / 3 + 12) {
            playlistScroll = Math.max(0, Math.min(Math.max(0, playlist.size() - rows),
                    playlistScroll - (int) Math.signum(verticalAmount)));
        } else {
            fileScroll = Math.max(0, Math.min(Math.max(0, files.size() - rows),
                    fileScroll - (int) Math.signum(verticalAmount)));
        }
        clearAndInit();
        return true;
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() { return false; }
}
