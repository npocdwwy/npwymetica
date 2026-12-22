package cc.npwymetica.gui;

import cc.npwymetica.audio.MusicPlayer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class MusicScreen extends Screen {
    private final Screen parent;
    private final MusicPlayer player = MusicPlayer.getInstance();
    private int scroll;
    private List<Path> tracks = List.of();

    public MusicScreen(Screen parent) {
        super(Text.literal("Npwymetica Music"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        tracks = player.getTracks();
        if (tracks.isEmpty()) tracks = player.reload();

        int top = 52;
        int bottom = height - 112;
        int row = 24;
        int visible = Math.max(0, (bottom - top) / row);
        int maxScroll = Math.max(0, tracks.size() - visible);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        for (int i = scroll; i < Math.min(tracks.size(), scroll + visible); i++) {
            int index = i;
            int y = top + (i - scroll) * row;
            String name = tracks.get(i).getFileName().toString();
            boolean active = index == player.getCurrentIndex();
            addDrawableChild(ButtonWidget.builder(Text.literal((active ? "▶ " : "") + name),
                    b -> { player.play(index); clearAndInit(); })
                    .dimensions(20, y, Math.max(80, width - 40), 20).build());
        }

        // Two compact control rows prevent overlap at small GUI scales.
        int gap = 4;
        int usable = Math.max(120, width - 32);
        int row1Y = height - 82;
        int[] widths = weightedWidths(usable, gap, new int[]{1, 1, 1, 2, 2});
        String[] labels = {"Prev", player.isPlaying() ? "Pause" : "Play", "Next",
                "Repeat " + (player.isRepeatAll() ? "ON" : "OFF"),
                "Shuffle " + (player.isShuffle() ? "ON" : "OFF")};
        int x = 16;
        for (int i = 0; i < labels.length; i++) {
            final int action = i;
            addDrawableChild(ButtonWidget.builder(Text.literal(labels[i]), b -> {
                switch (action) {
                    case 0 -> player.previous();
                    case 1 -> player.togglePause();
                    case 2 -> player.next();
                    case 3 -> player.setRepeatAll(!player.isRepeatAll());
                    case 4 -> player.setShuffle(!player.isShuffle());
                }
                clearAndInit();
            }).dimensions(x, row1Y, widths[i], 20).build());
            x += widths[i] + gap;
        }

        int row2Y = height - 54;
        int[] bottomWidths = weightedWidths(usable, gap, new int[]{1, 1, 2, 1, 1});
        String[] bottomLabels = {"Vol −", "Vol +", "Open folder", "Reload", "Back"};
        x = 16;
        for (int i = 0; i < bottomLabels.length; i++) {
            final int action = i;
            addDrawableChild(ButtonWidget.builder(Text.literal(bottomLabels[i]), b -> {
                switch (action) {
                    case 0 -> player.setVolume(player.getVolume() - 0.1f);
                    case 1 -> player.setVolume(player.getVolume() + 0.1f);
                    case 2 -> openMusicFolder();
                    case 3 -> { tracks = player.reload(); scroll = 0; clearAndInit(); }
                    case 4 -> close();
                }
            }).dimensions(x, row2Y, bottomWidths[i], 20).build());
            x += bottomWidths[i] + gap;
        }
    }

    private int[] weightedWidths(int usable, int gap, int[] weights) {
        int available = Math.max(weights.length, usable - gap * (weights.length - 1));
        int total = java.util.Arrays.stream(weights).sum();
        int[] result = new int[weights.length];
        int used = 0;
        for (int i = 0; i < weights.length; i++) {
            result[i] = i == weights.length - 1
                    ? available - used : Math.max(1, available * weights[i] / total);
            used += result[i];
        }
        return result;
    }

    private void openMusicFolder() {
        try {
            Files.createDirectories(player.getDirectory());
            Util.getOperatingSystem().open(player.getDirectory().toFile());
        } catch (Exception ignored) {
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFF);
        String current = player.getCurrentIndex() >= 0 && player.getCurrentIndex() < tracks.size()
                ? tracks.get(player.getCurrentIndex()).getFileName().toString() : "Nothing playing";
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(current + "  "
                + MusicPlayer.formatTime(player.getPositionMillis()) + " / "
                + MusicPlayer.formatTime(player.getDurationMillis())), width / 2, 30, 0xFFB5EEFF);
        if (tracks.isEmpty()) context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Add .mp3 files to npwymetica/music"), width / 2, 68, 0xAAAAAA);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int top = 52, bottom = height - 112;
        int visible = Math.max(0, (bottom - top) / 24);
        int max = Math.max(0, tracks.size() - visible);
        scroll = (int) Math.max(0, Math.min(max, scroll - Math.signum(verticalAmount)));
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
