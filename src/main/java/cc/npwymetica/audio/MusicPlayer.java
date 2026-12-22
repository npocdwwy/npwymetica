package cc.npwymetica.audio;

import cc.npwymetica.Npwymetica;
import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lightweight MP3 playlist player. MP3 decoding is supplied by MP3SPI;
 * playback uses Java Sound and is deliberately independent from Minecraft's
 * sound engine, so muted video backgrounds cannot mute the music player.
 */
public final class MusicPlayer {
    private static final MusicPlayer INSTANCE = new MusicPlayer();
    private static final long MAX_FILE_BYTES = 64L * 1024 * 1024;
    private final List<Path> tracks = new CopyOnWriteArrayList<>();
    private final Path directory = Path.of("npwymetica", "music");
    private volatile Clip clip;
    private volatile int currentIndex = -1;
    private volatile float volume = 0.65f;
    private volatile boolean repeatAll = true;
    private volatile boolean shuffle = false;
    private volatile boolean userPaused = false;
    private final Random random = new Random();

    private MusicPlayer() {}

    public static MusicPlayer getInstance() { return INSTANCE; }

    public Path getDirectory() {
        Path gameDir = net.minecraft.client.MinecraftClient.getInstance().runDirectory.toPath();
        return gameDir.resolve(directory);
    }

    public synchronized List<Path> reload() {
        stop();
        tracks.clear();
        try {
            Files.createDirectories(getDirectory());
            try (var stream = Files.list(getDirectory())) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp3"))
                        .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                        .limit(256)
                        .forEach(tracks::add);
            }
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Could not scan music directory", e);
        }
        if (currentIndex >= tracks.size()) currentIndex = -1;
        return List.copyOf(tracks);
    }

    public List<Path> getTracks() { return List.copyOf(tracks); }
    public int getCurrentIndex() { return currentIndex; }
    public boolean isPlaying() { Clip c = clip; return c != null && c.isRunning(); }
    public boolean isPaused() { return userPaused; }
    public boolean isRepeatAll() { return repeatAll; }
    public boolean isShuffle() { return shuffle; }
    public float getVolume() { return volume; }

    public synchronized void play(int index) {
        if (tracks.isEmpty()) reload();
        if (index < 0 || index >= tracks.size()) return;
        closeClip();
        currentIndex = index;
        userPaused = false;
        Path file = tracks.get(index);
        try {
            if (Files.size(file) > MAX_FILE_BYTES) throw new IOException("MP3 exceeds 64 MiB limit");
            try (AudioInputStream encoded = AudioSystem.getAudioInputStream(file.toFile())) {
                AudioFormat source = encoded.getFormat();
                AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                        source.getSampleRate(), 16, source.getChannels(),
                        source.getChannels() * 2, source.getSampleRate(), false);
                try (AudioInputStream decoded = AudioSystem.getAudioInputStream(pcm, encoded)) {
                    Clip next = AudioSystem.getClip();
                    next.open(decoded);
                    next.addLineListener(event -> {
                        if (event.getType() == LineEvent.Type.STOP && next.getMicrosecondPosition() >= next.getMicrosecondLength() - 100_000) {
                            onTrackFinished(next);
                        }
                    });
                    clip = next;
                    applyVolume();
                    next.start();
                }
            }
        } catch (Exception e) {
            Npwymetica.LOGGER.error("Could not play MP3: {}", file, e);
            closeClip();
        }
    }

    private synchronized void onTrackFinished(Clip finished) {
        if (clip != finished || userPaused) return;
        if (tracks.isEmpty()) return;
        int next;
        if (shuffle && tracks.size() > 1) {
            do { next = random.nextInt(tracks.size()); } while (next == currentIndex);
        } else {
            next = currentIndex + 1;
            if (next >= tracks.size()) {
                if (!repeatAll) { closeClip(); currentIndex = -1; return; }
                next = 0;
            }
        }
        play(next);
    }

    public synchronized void togglePause() {
        Clip c = clip;
        if (c == null) {
            if (!tracks.isEmpty()) play(currentIndex >= 0 ? currentIndex : 0);
            return;
        }
        if (c.isRunning()) {
            userPaused = true;
            c.stop();
        } else {
            userPaused = false;
            c.start();
        }
    }

    public synchronized void next() {
        if (tracks.isEmpty()) reload();
        if (tracks.isEmpty()) return;
        int next = shuffle && tracks.size() > 1 ? random.nextInt(tracks.size())
                : (Math.max(-1, currentIndex) + 1) % tracks.size();
        play(next);
    }

    public synchronized void previous() {
        if (tracks.isEmpty()) reload();
        if (tracks.isEmpty()) return;
        int previous = currentIndex <= 0 ? tracks.size() - 1 : currentIndex - 1;
        play(previous);
    }

    public synchronized void stop() {
        userPaused = false;
        closeClip();
        currentIndex = -1;
    }

    private void closeClip() {
        Clip old = clip;
        clip = null;
        if (old != null) {
            old.stop();
            old.flush();
            old.close();
        }
    }

    public void setVolume(float value) {
        volume = Math.max(0.0f, Math.min(1.0f, value));
        applyVolume();
    }

    private void applyVolume() {
        Clip c = clip;
        if (c == null || !c.isControlSupported(FloatControl.Type.MASTER_GAIN)) return;
        FloatControl gain = (FloatControl) c.getControl(FloatControl.Type.MASTER_GAIN);
        float db = volume <= 0.0001f ? gain.getMinimum()
                : (float) (20.0 * Math.log10(volume));
        gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
    }

    public void setRepeatAll(boolean value) { repeatAll = value; }
    public void setShuffle(boolean value) { shuffle = value; }

    public long getPositionMillis() { Clip c = clip; return c == null ? 0 : c.getMicrosecondPosition() / 1000; }
    public long getDurationMillis() { Clip c = clip; return c == null ? 0 : c.getMicrosecondLength() / 1000; }

    public static String formatTime(long millis) {
        long seconds = Math.max(0, millis / 1000);
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}
