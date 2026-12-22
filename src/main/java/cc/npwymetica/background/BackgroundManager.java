package cc.npwymetica.background;

import cc.npwymetica.Npwymetica;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.jcodec.api.FrameGrab;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.scale.AWTUtil;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class BackgroundManager {
    private static final BackgroundManager INSTANCE = new BackgroundManager();
    private static final int TEX_WIDTH = 1280;
    private static final int TEX_HEIGHT = 720;
    private static final long MAX_IMAGE_BYTES = 32L * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 512L * 1024 * 1024;
    private static final Identifier TEXTURE_ID = Identifier.of(Npwymetica.MOD_ID, "background/current");
    private final AtomicBoolean videoRunning = new AtomicBoolean(false);
    private final AtomicBoolean videoEnded = new AtomicBoolean(false);
    private final AtomicReference<BufferedImage> decodedFrame = new AtomicReference<>();
    private volatile long frameVersion;
    private long uploadedFrameVersion = -1;
    private Thread videoThread;
    private volatile long videoGeneration;
    private Path currentVideo;
    private NativeImageBackedTexture texture;
    private List<Path> images = List.of();
    private List<Path> videos = List.of();
    private int imageIndex = -1;
    private int videoIndex = -1;
    private int lastImageIndex = -1;
    private int lastVideoIndex = -1;
    private long nextImageAt;
    private long nextRescanAt;
    private long imageIntervalMs = 15_000;
    private float darken = 0.38f;
    private String mode = "AUTO";
    private String imagePlayback = "RANDOM";
    private String videoPlayback = "RANDOM";
    private String selectedImage = "";
    private String selectedVideo = "";
    private final List<String> imagePlaylist = new ArrayList<>();
    private final List<String> videoPlaylist = new ArrayList<>();
    private Path imageDirectory;
    private Path videoDirectory;
    private Path configPath;

    private BackgroundManager() {}
    public static BackgroundManager getInstance() { return INSTANCE; }

    private void ensurePaths() {
        Path root = getRootDirectory();
        imageDirectory = root.resolve("images");
        videoDirectory = root.resolve("videos");
        configPath = root.resolve("backgrounds.json");
        try {
            Files.createDirectories(imageDirectory);
            Files.createDirectories(videoDirectory);
            if (Files.notExists(configPath)) {
                JsonObject defaults = new JsonObject();
                defaults.addProperty("mode", "AUTO");
                defaults.addProperty("imageIntervalSeconds", 15);
                defaults.addProperty("darken", 0.38);
                defaults.addProperty("imagePlayback", "RANDOM");
                defaults.addProperty("videoPlayback", "RANDOM");
                defaults.addProperty("selectedImage", "");
                defaults.addProperty("selectedVideo", "");
                defaults.add("imagePlaylist", new JsonArray());
                defaults.add("videoPlaylist", new JsonArray());
                Files.writeString(configPath, defaults.toString());
            }
            loadConfig();
            scanFiles();
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Could not initialize background folders", e);
        }
    }

    private void loadConfig() {
        try {
            JsonObject c = JsonParser.parseString(Files.readString(configPath)).getAsJsonObject();
            mode = valid(c, "mode", "AUTO", List.of("AUTO", "IMAGES", "VIDEOS"));
            imagePlayback = valid(c, "imagePlayback", "RANDOM", List.of("SEQUENTIAL", "RANDOM", "REPEAT_ONE", "SPECIFIC", "PLAYLIST"));
            videoPlayback = valid(c, "videoPlayback", "RANDOM", List.of("SEQUENTIAL", "RANDOM", "REPEAT_ONE", "SPECIFIC", "PLAYLIST"));
            int seconds = c.has("imageIntervalSeconds") ? c.get("imageIntervalSeconds").getAsInt() : 15;
            imageIntervalMs = Math.max(5, Math.min(600, seconds)) * 1000L;
            double darkness = c.has("darken") ? c.get("darken").getAsDouble() : 0.38;
            darken = (float) Math.max(0.0, Math.min(0.85, darkness));
            selectedImage = c.has("selectedImage") ? c.get("selectedImage").getAsString() : "";
            selectedVideo = c.has("selectedVideo") ? c.get("selectedVideo").getAsString() : "";
            readPlaylist(c, "imagePlaylist", imagePlaylist);
            readPlaylist(c, "videoPlaylist", videoPlaylist);
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Invalid backgrounds.json; using defaults", e);
        }
    }

    private String valid(JsonObject c, String key, String fallback, List<String> values) {
        String value = c.has(key) ? c.get(key).getAsString().toUpperCase(Locale.ROOT) : fallback;
        return values.contains(value) ? value : fallback;
    }

    private void readPlaylist(JsonObject c, String key, List<String> target) {
        target.clear();
        if (!c.has(key) || !c.get(key).isJsonArray()) return;
        for (var item : c.getAsJsonArray(key)) if (item.isJsonPrimitive()) target.add(item.getAsString());
    }

    private void saveConfig() {
        if (configPath == null) return;
        try {
            JsonObject c = new JsonObject();
            c.addProperty("mode", mode);
            c.addProperty("imageIntervalSeconds", (int) (imageIntervalMs / 1000L));
            c.addProperty("darken", darken);
            c.addProperty("imagePlayback", imagePlayback);
            c.addProperty("videoPlayback", videoPlayback);
            c.addProperty("selectedImage", selectedImage);
            c.addProperty("selectedVideo", selectedVideo);
            c.add("imagePlaylist", toArray(imagePlaylist));
            c.add("videoPlaylist", toArray(videoPlaylist));
            Files.writeString(configPath, c.toString());
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Could not save background settings", e);
        }
    }

    private JsonArray toArray(List<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }

    private void scanFiles() throws IOException {
        try (var stream = Files.list(imageDirectory)) {
            images = stream.filter(Files::isRegularFile)
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                        return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".webp");
                    })
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .limit(128).toList();
        }
        try (var stream = Files.list(videoDirectory)) {
            videos = stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp4"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .limit(32).toList();
        }
        imageIndex = images.isEmpty() ? -1 : Math.max(-1, Math.min(imageIndex, images.size() - 1));
        videoIndex = videos.isEmpty() ? -1 : Math.max(-1, Math.min(videoIndex, videos.size() - 1));
    }

    public void refreshFiles() {
        if (imageDirectory == null) ensurePaths();
        try { scanFiles(); }
        catch (IOException e) { Npwymetica.LOGGER.warn("Could not scan background media", e); }
    }

    public void tick(MinecraftClient client) {
        if (client == null) return;
        boolean relevant = client.currentScreen instanceof TitleScreen
                || client.currentScreen instanceof cc.npwymetica.gui.CosmeticsScreen
                || client.currentScreen instanceof cc.npwymetica.gui.EmoteScreen;
        if (!relevant) { stopVideo(); return; }
        if (imageDirectory == null) ensurePaths();
        if (System.currentTimeMillis() >= nextRescanAt) {
            try { scanFiles(); loadConfig(); }
            catch (IOException e) { Npwymetica.LOGGER.warn("Could not rescan background files", e); }
            nextRescanAt = System.currentTimeMillis() + 10_000;
        }
        if (useVideo() && !videos.isEmpty()) {
            if (videoEnded.getAndSet(false)) {
                videoRunning.set(false);
                videoIndex = nextIndex(videos.size(), videoIndex, lastVideoIndex, videoPlayback, videoPlaylist, selectedVideo, videos);
                lastVideoIndex = videoIndex;
                currentVideo = null;
            }
            if (!videoRunning.get()) startVideo();
        } else {
            stopVideo();
            if (!images.isEmpty() && System.currentTimeMillis() >= nextImageAt) {
                imageIndex = nextIndex(images.size(), imageIndex, lastImageIndex, imagePlayback, imagePlaylist, selectedImage, images);
                lastImageIndex = imageIndex;
                loadImage(images.get(imageIndex));
                nextImageAt = System.currentTimeMillis() + imageIntervalMs;
            }
        }
    }

    private int nextIndex(int size, int current, int previous, String strategy, List<String> playlist,
                          String specific, List<Path> files) {
        if (size <= 1) return size == 0 ? -1 : 0;
        if ("SPECIFIC".equals(strategy)) {
            for (int i = 0; i < files.size(); i++) if (files.get(i).getFileName().toString().equals(specific)) return i;
            return 0;
        }
        if ("REPEAT_ONE".equals(strategy)) return current < 0 ? 0 : current;
        List<Integer> allowed = new ArrayList<>();
        if ("PLAYLIST".equals(strategy)) {
            for (int i = 0; i < files.size(); i++) if (playlist.contains(files.get(i).getFileName().toString())) allowed.add(i);
        }
        if (allowed.isEmpty()) for (int i = 0; i < size; i++) allowed.add(i);
        if ("RANDOM".equals(strategy)) {
            List<Integer> choices = allowed.stream().filter(i -> i != previous).toList();
            List<Integer> pool = choices.isEmpty() ? allowed : choices;
            return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        }
        int pos = allowed.indexOf(current);
        return allowed.get((pos + 1) % allowed.size());
    }

    private boolean useVideo() {
        if ("VIDEOS".equals(mode)) return true;
        if ("IMAGES".equals(mode)) return false;
        return !videos.isEmpty();
    }

    public void draw(DrawContext context, int width, int height) {
        if (texture == null) {
            if (imageDirectory == null) ensurePaths();
            if (!images.isEmpty()) {
                imageIndex = nextIndex(images.size(), imageIndex, lastImageIndex, imagePlayback, imagePlaylist, selectedImage, images);
                lastImageIndex = imageIndex;
                loadImage(images.get(imageIndex));
                nextImageAt = System.currentTimeMillis() + imageIntervalMs;
            }
        }
        if (useVideo() && decodedFrame.get() != null && frameVersion != uploadedFrameVersion) {
            uploadFrame(decodedFrame.get());
            uploadedFrameVersion = frameVersion;
        }
        if (texture == null) return;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, TEXTURE_ID, 0, 0, 0.0f, 0.0f, width, height, TEX_WIDTH, TEX_HEIGHT);
        int alpha = Math.round(darken * 255.0f);
        if (alpha > 0) context.fill(0, 0, width, height, alpha << 24);
    }

    private void loadImage(Path path) {
        try {
            if (Files.size(path) > MAX_IMAGE_BYTES) throw new IOException("Image exceeds 32 MiB");
            BufferedImage image = ImageIO.read(path.toFile());
            if (image == null) throw new IOException("Unsupported image format");
            if (image.getWidth() < 1 || image.getHeight() < 1 || image.getWidth() > 8192 || image.getHeight() > 8192
                    || (long) image.getWidth() * image.getHeight() > 33_554_432L) throw new IOException("Image dimensions exceed the safety limit");
            uploadFrame(fitImage(image));
            Npwymetica.LOGGER.info("Loaded background image {}", path.getFileName());
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Could not load background image {}", path, e);
            nextImageAt = System.currentTimeMillis() + 1_000;
        }
    }

    private BufferedImage fitImage(BufferedImage source) {
        BufferedImage target = new BufferedImage(TEX_WIDTH, TEX_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double scale = Math.max((double) TEX_WIDTH / source.getWidth(), (double) TEX_HEIGHT / source.getHeight());
        int w = (int) Math.ceil(source.getWidth() * scale), h = (int) Math.ceil(source.getHeight() * scale);
        g.drawImage(source, (TEX_WIDTH - w) / 2, (TEX_HEIGHT - h) / 2, w, h, null);
        g.dispose();
        return target;
    }

    private void uploadFrame(BufferedImage source) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || source == null) return;
        BufferedImage scaled = source.getWidth() == TEX_WIDTH && source.getHeight() == TEX_HEIGHT ? source : fitImage(source);
        NativeImage nativeImage = new NativeImage(TEX_WIDTH, TEX_HEIGHT, false);
        for (int y = 0; y < TEX_HEIGHT; y++) for (int x = 0; x < TEX_WIDTH; x++) nativeImage.setColorArgb(x, y, scaled.getRGB(x, y));
        if (texture == null) {
            texture = new NativeImageBackedTexture(() -> "Npwymetica background", nativeImage);
            client.getTextureManager().registerTexture(TEXTURE_ID, texture);
        } else {
            NativeImage previous = texture.getImage();
            texture.setImage(nativeImage);
            texture.upload();
            if (previous != null) previous.close();
        }
    }

    private synchronized void startVideo() {
        if (videos.isEmpty()) return;
        int index = videoIndex < 0 ? nextIndex(videos.size(), -1, lastVideoIndex, videoPlayback, videoPlaylist, selectedVideo, videos) : videoIndex;
        videoIndex = index;
        Path selected = videos.get(index);
        if (videoRunning.get() && selected.equals(currentVideo)) return;
        stopVideo();
        try {
            if (Files.size(selected) > MAX_VIDEO_BYTES) throw new IOException("Video exceeds 512 MiB");
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Cannot use background video {}", selected, e);
            videoEnded.set(true);
            return;
        }
        currentVideo = selected;
        long generation = ++videoGeneration;
        videoRunning.set(true);
        videoThread = new Thread(() -> decodeLoop(selected, generation), "Npwymetica-Background-Video");
        videoThread.setDaemon(true);
        videoThread.start();
    }

    private void decodeLoop(Path video, long generation) {
        SeekableByteChannel channel = null;
        try {
            channel = NIOUtils.readableChannel(video.toFile());
            FrameGrab grab = FrameGrab.createFrameGrab(channel);
            while (videoRunning.get() && generation == videoGeneration) {
                long started = System.nanoTime();
                var picture = grab.getNativeFrame();
                if (picture == null) break;
                BufferedImage frame = AWTUtil.toBufferedImage(picture);
                if (frame.getWidth() > 3840 || frame.getHeight() > 2160 || (long) frame.getWidth() * frame.getHeight() > 8_294_400L)
                    throw new IOException("Video frame exceeds 4K limit");
                decodedFrame.set(frame);
                frameVersion++;
                long elapsed = (System.nanoTime() - started) / 1_000_000L;
                Thread.sleep(Math.max(1, 42 - elapsed));
            }
            if (videoRunning.get() && generation == videoGeneration) videoEnded.set(true);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Background video decoder stopped for {}", video.getFileName(), e);
            if (generation == videoGeneration) videoEnded.set(true);
        } finally {
            NIOUtils.closeQuietly(channel);
            if (generation == videoGeneration) videoRunning.set(false);
        }
    }

    private synchronized void stopVideo() {
        videoGeneration++;
        videoRunning.set(false);
        videoEnded.set(false);
        decodedFrame.set(null);
        uploadedFrameVersion = -1;
        if (videoThread != null) { videoThread.interrupt(); videoThread = null; }
        currentVideo = null;
    }

    public List<String> getImages() { refreshFiles(); return images.stream().map(p -> p.getFileName().toString()).toList(); }
    public List<String> getVideos() { refreshFiles(); return videos.stream().map(p -> p.getFileName().toString()).toList(); }
    public String getMode() { return mode; }
    public String getImagePlayback() { return imagePlayback; }
    public String getVideoPlayback() { return videoPlayback; }
    public boolean isInPlaylist(boolean video, String name) { return (video ? videoPlaylist : imagePlaylist).contains(name); }
    public void setMode(String value) { mode = value; saveConfig(); }
    public void setPlayback(boolean video, String value) {
        if (video) { videoPlayback = value; videoIndex = -1; stopVideo(); }
        else { imagePlayback = value; imageIndex = -1; nextImageAt = 0; }
        saveConfig();
    }
    public void selectFile(boolean video, String name) {
        if (video) { selectedVideo = name; videoPlayback = "SPECIFIC"; videoIndex = -1; stopVideo(); }
        else { selectedImage = name; imagePlayback = "SPECIFIC"; imageIndex = -1; nextImageAt = 0; }
        saveConfig();
    }
    public void togglePlaylist(boolean video, String name) {
        List<String> list = video ? videoPlaylist : imagePlaylist;
        if (!list.remove(name)) list.add(name);
        saveConfig();
    }
    public Path getRootDirectory() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("npwymetica").resolve("backgrounds");
    }
    public void shutdown() {
        stopVideo();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && texture != null) { client.getTextureManager().destroyTexture(TEXTURE_ID); texture = null; }
    }
}
