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
    private boolean showingVideos;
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

        int sourceButtonWidth = Math.min(112, Math.max(68, (width - 40) * 34 / 100));
        int folderButtonWidth = Math.min(72, Math.max(48, (width - 40) * 22 / 100));
        int reloadButtonWidth = Math.min(64, Math.max(48, (width - 40) * 20 / 100));
        int doneButtonWidth = Math.min(64, Math.max(48, (width - 40) * 20 / 100));
        int sourceX = 8;
        int folderX = sourceX + sourceButtonWidth + 4;
        int reloadX = folderX + folderButtonWidth + 4;
        int doneX = width - doneButtonWidth - 8;

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Source: " + backgrounds.getMode()), b -> {
            String[] modes = {"AUTO", "IMAGES", "VIDEOS"};
            int i = java.util.Arrays.asList(modes).indexOf(backgrounds.getMode());
            backgrounds.setMode(modes[(i + 1) % modes.length]);
            clearAndInit();
        }).dimensions(sourceX, 8, sourceButtonWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Folder"), b -> {
            try {
                java.nio.file.Files.createDirectories(backgrounds.getMediaDirectory(showingVideos));
                net.minecraft.util.Util.getOperatingSystem().open(backgrounds.getMediaDirectory(showingVideos).toFile());
            } catch (Exception ignored) {
            }
        }).dimensions(folderX, 8, folderButtonWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Reload"), b -> {
            backgrounds.reloadMediaFiles();
            clearAndInit();
        }).dimensions(reloadX, 8, Math.max(40, Math.min(reloadButtonWidth, doneX - reloadX - 4)), 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> {
            if (client != null) client.setScreen(parent);
        }).dimensions(doneX, 8, doneButtonWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Images: " + backgrounds.getImagePlayback()), b -> {
            backgrounds.setPlayback(false, nextPlayback(backgrounds.getImagePlayback()));
            clearAndInit();
        }).dimensions(18, 38, Math.min(150, leftWidth), 20).build());

        int videoControlWidth = Math.max(36, Math.min(110, (rightWidth - 6) / 2));
        int libraryToggleWidth = Math.max(36, rightWidth - videoControlWidth - 6);
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Videos: " + backgrounds.getVideoPlayback()), b -> {
            backgrounds.setPlayback(true, nextPlayback(backgrounds.getVideoPlayback()));
            clearAndInit();
        }).dimensions(rightX, 38, videoControlWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal(showingVideos ? "Images" : "Videos"), b -> {
            showingVideos = !showingVideos;
            fileScroll = 0;
            clearAndInit();
        }).dimensions(rightX + videoControlWidth + 6, 38, libraryToggleWidth, 20).build());

        files = showingVideos ? backgrounds.getVideos() : backgrounds.getImages();
        playlist = new ArrayList<>();
        for (String name : backgrounds.getImages()) if (backgrounds.isInPlaylist(false, name)) playlist.add("[IMG] " + name);
        for (String name : backgrounds.getVideos()) if (backgrounds.isInPlaylist(true, name)) playlist.add("[VID] " + name);

        int rowHeight = 25;
        int visibleRows = Math.max(1, (height - top - 42) / rowHeight);
        int maxFileStart = Math.max(0, files.size() - visibleRows);
        fileScroll = Math.max(0, Math.min(fileScroll, maxFileStart));
        int maxPlaylistStart = Math.max(0, playlist.size() - visibleRows);
        playlistScroll = Math.max(0, Math.min(playlistScroll, maxPlaylistStart));

        for (int i = 0; i < Math.min(visibleRows, playlist.size() - playlistScroll); i++) {
            String label = playlist.get(playlistScroll + i);
            boolean video = label.startsWith("[VID] ");
            String name = label.substring(6);
            int y = top + i * rowHeight;
            this.addDrawableChild(ButtonWidget.builder(Text.literal("− " + trim(label, leftWidth - 48)), b -> {
                backgrounds.togglePlaylist(video, name);
                clearAndInit();
            }).dimensions(leftX, y, leftWidth, 21).build());
        }

        for (int i = 0; i < Math.min(visibleRows, files.size() - fileScroll); i++) {
            String name = files.get(fileScroll + i);
            int y = top + i * rowHeight;
            boolean video = showingVideos;
            int selectWidth = Math.min(72, Math.max(1, (rightWidth - 5) / 2));
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Select"), b -> {
                backgrounds.selectFile(video, name);
                clearAndInit();
            }).dimensions(rightX, y, selectWidth, 21).build());
            int playlistButtonWidth = Math.max(1, rightWidth - selectWidth - 5);
            this.addDrawableChild(ButtonWidget.builder(Text.literal(
                    backgrounds.isInPlaylist(video, name) ? "In list" : "+ List"), b -> {
                backgrounds.togglePlaylist(video, name);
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
        context.drawTextWithShadow(textRenderer, Text.literal("BACKGROUND SETTINGS"), 18, 24, 0xFFFFFFFF);
        context.drawTextWithShadow(textRenderer, Text.literal("PLAYLIST"), 18, 64, 0xFFB5EEFF);
        context.drawTextWithShadow(textRenderer, Text.literal(showingVideos ? "VIDEO LIBRARY" : "IMAGE LIBRARY"),
                rightX, 64, 0xFFB5EEFF);
        context.fill(14, 74, 18 + leftWidth, height - 24, 0x55303040);
        context.fill(rightX - 4, 74, width - 14, height - 24, 0x55303040);
        if (playlist.isEmpty()) {
            context.drawTextWithShadow(textRenderer, Text.literal("Playlist is empty. Add files from the library."),
                    24, 88, 0xFFBBBBBB);
        }
        if (files.isEmpty()) {
            context.drawTextWithShadow(textRenderer, Text.literal("No supported media found."),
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
        context.drawTextWithShadow(textRenderer, Text.literal("Scroll to browse. Select plays one file; + List adds it to rotation."),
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
