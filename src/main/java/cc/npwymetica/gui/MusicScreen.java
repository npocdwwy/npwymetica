package cc.npwymetica.gui;

import cc.npwymetica.audio.MusicPlayer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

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
        int top = 48, bottom = height - 88, row = 24;
        for (int i = 0; i < tracks.size(); i++) {
            int index = i;
            int y = top + i * row - scroll;
            if (y < top || y + 20 > bottom) continue;
            String name = tracks.get(i).getFileName().toString();
            boolean active = index == player.getCurrentIndex();
            addDrawableChild(ButtonWidget.builder(Text.literal((active ? "▶ " : "") + name),
                    b -> player.play(index)).dimensions(24, y, Math.max(120, width - 48), 20).build());
        }
        int y = height - 58;
        addDrawableChild(ButtonWidget.builder(Text.literal("Previous"), b -> player.previous())
                .dimensions(width / 2 - 154, y, 72, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(player.isPlaying() ? "Pause" : "Play"),
                b -> { player.togglePause(); clearAndInit(); })
                .dimensions(width / 2 - 76, y, 64, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Next"), b -> player.next())
                .dimensions(width / 2 - 6, y, 64, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Repeat: " + (player.isRepeatAll() ? "ON" : "OFF")),
                b -> { player.setRepeatAll(!player.isRepeatAll()); clearAndInit(); })
                .dimensions(width / 2 + 64, y, 94, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Shuffle: " + (player.isShuffle() ? "ON" : "OFF")),
                b -> { player.setShuffle(!player.isShuffle()); clearAndInit(); })
                .dimensions(width / 2 + 164, y, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Volume -"), b -> player.setVolume(player.getVolume() - 0.1f))
                .dimensions(24, height - 58, 76, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Volume +"), b -> player.setVolume(player.getVolume() + 0.1f))
                .dimensions(106, height - 58, 76, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Reload list"), b -> { tracks = player.reload(); clearAndInit(); })
                .dimensions(24, height - 30, 90, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Open music folder"), b -> {
            try { java.nio.file.Files.createDirectories(player.getDirectory()); net.minecraft.util.Util.getOperatingSystem().open(player.getDirectory().toFile()); }
            catch (Exception ignored) {}
        }).dimensions(120, height - 30, 130, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close())
                .dimensions(width - 94, height - 30, 70, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 16, 0xFFFFFF);
        String current = player.getCurrentIndex() >= 0 && player.getCurrentIndex() < tracks.size()
                ? tracks.get(player.getCurrentIndex()).getFileName().toString() : "Nothing playing";
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(current + "  "
                + MusicPlayer.formatTime(player.getPositionMillis()) + " / "
                + MusicPlayer.formatTime(player.getDurationMillis())), width / 2, 32, 0xFFB5EEFF);
        if (tracks.isEmpty()) context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Put .mp3 files in .minecraft/npwymetica/music"), width / 2, 70, 0xAAAAAA);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int max = Math.max(0, tracks.size() * 24 - (height - 136));
        scroll = (int) Math.max(0, Math.min(max, scroll - verticalAmount * 24));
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
