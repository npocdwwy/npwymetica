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
    private static final int MAX_TEXTURE_DIMENSION = 1920;
    private static final long MAX_IMAGE_BYTES = 32L * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 512L * 1024 * 1024;
    private static final Identifier TEXTURE_ID = Identifier.of(Npwymetica.MOD_ID, "background/current");
    private final AtomicBoolean videoRunning = new AtomicBoolean(false);
    private final AtomicBoolean videoEnded = new AtomicBoolean(false);
    private volatile boolean fallbackToImages;
    private final AtomicReference<BufferedImage> decodedFrame = new AtomicReference<>();
    private volatile long frameVersion;
    private long uploadedFrameVersion = -1;
    private Thread videoThread;
    private volatile long videoGeneration;
    private Path currentVideo;
    private NativeImageBackedTexture texture;
    private BufferedImage currentSource;
    private boolean textureReady;
    private int textureWidth;
    private int textureHeight;
    private List<Path> images = List.of();
    private List<Path> videos = List.of();
    private int imageIndex = -1;
    private int videoIndex = -1;
    private int lastImageIndex = -1;
    private int lastVideoIndex = -1;
    private long nextImageAt;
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

    private synchronized void ensurePaths() {
        if (imageDirectory != null && videoDirectory != null && configPath != null) return;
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

    /**
     * Explicitly refreshes the video library. Normal ticks and screen rendering
     * use the cached list and never touch the video directory.
     */
    public synchronized void reloadMediaFiles() {
        if (imageDirectory == null) ensurePaths();
        try {
            scanFiles();
            imageIndex = -1;
            videoIndex = -1;
            lastImageIndex = -1;
            lastVideoIndex = -1;
            nextImageAt = 0;
            currentSource = null;
            fallbackToImages = false;
            stopVideo();
            textureReady = false;
            Npwymetica.LOGGER.info("Reloaded background library: {} image(s), {} video(s)",
                    images.size(), videos.size());
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Could not reload background folders", e);
        }
    }

    public void reloadVideoFiles() {
        reloadMediaFiles();
    }

    public void tick(MinecraftClient client) {
        if (client == null) return;
        // Keep background media active on GUI screens, including Create World,
        // world-selection, options and other vanilla/mod screens. Do not render
        // backgrounds over the in-world HUD.
        if (client.currentScreen == null && client.getOverlay() == null) { stopVideo(); return; }
        if (imageDirectory == null) ensurePaths();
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
        // A broken video should not leave every screen with a blank background.
        return !fallbackToImages && !videos.isEmpty() && !"IMAGES".equals(mode);
    }

    public void draw(DrawContext context, int width, int height) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        if (imageDirectory == null) ensurePaths();
        // Loading screens can outlive or skip ordinary client-tick updates.
        // Advance the media state whenever a GUI actually asks for its background.
        tick(client);
        int pixelWidth = Math.max(1, client.getWindow().getFramebufferWidth());
        int pixelHeight = Math.max(1, client.getWindow().getFramebufferHeight());
        double resolutionScale = Math.min(1.0, (double) MAX_TEXTURE_DIMENSION / Math.max(pixelWidth, pixelHeight));
        int desiredWidth = Math.max(1, (int) Math.round(pixelWidth * resolutionScale));
        int desiredHeight = Math.max(1, (int) Math.round(pixelHeight * resolutionScale));
        boolean sizeChanged = desiredWidth != textureWidth || desiredHeight != textureHeight;
        if (sizeChanged) {
            // Do not resize an existing texture from a stale image while video is
            // selected but its decoder has not produced a frame yet. Keep the old
            // dimensions until a valid source is available.
            BufferedImage source = useVideo() ? decodedFrame.get() : currentSource;
            if (source != null || texture == null) {
                textureWidth = desiredWidth;
                textureHeight = desiredHeight;
                if (source != null) {
                    uploadFrame(source);
                    if (useVideo()) uploadedFrameVersion = frameVersion;
                }
            }
        }

        if (!useVideo() && currentSource == null && !images.isEmpty()) {
            imageIndex = nextIndex(images.size(), imageIndex, lastImageIndex, imagePlayback, imagePlaylist, selectedImage, images);
            lastImageIndex = imageIndex;
            loadImage(images.get(imageIndex));
            nextImageAt = System.currentTimeMillis() + imageIntervalMs;
        }
        if (useVideo() && !videoRunning.get() && !videoEnded.get()) startVideo();
        if (useVideo() && decodedFrame.get() != null && frameVersion != uploadedFrameVersion) {
            uploadFrame(decodedFrame.get());
            uploadedFrameVersion = frameVersion;
        }
        if (texture == null || !textureReady) return;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, TEXTURE_ID, 0, 0, 0.0f, 0.0f, width, height, textureWidth, textureHeight, textureWidth, textureHeight);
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
            currentSource = image;
            uploadFrame(image);
            Npwymetica.LOGGER.info("Loaded background image {}", path.getFileName());
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Could not load background image {}", path, e);
            nextImageAt = System.currentTimeMillis() + 1_000;
        }
    }

    private BufferedImage fitImage(BufferedImage source) {
        return fitImage(source, textureWidth, textureHeight);
    }

    private BufferedImage fitImage(BufferedImage source, int targetWidth, int targetHeight) {
        // Fill the canvas with an enlarged, softly blurred copy of the same image.
        // A low-resolution intermediate gives an inexpensive blur approximation,
        // which is important because this method also processes video frames.
        BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        int blurWidth = Math.max(1, targetWidth / 12);
        int blurHeight = Math.max(1, targetHeight / 12);
        BufferedImage blurred = new BufferedImage(blurWidth, blurHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D bg = blurred.createGraphics();
        bg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double coverScale = Math.max((double) blurWidth / source.getWidth(),
                (double) blurHeight / source.getHeight());
        int coverWidth = Math.max(1, (int) Math.ceil(source.getWidth() * coverScale));
        int coverHeight = Math.max(1, (int) Math.ceil(source.getHeight() * coverScale));
        bg.drawImage(source, (blurWidth - coverWidth) / 2, (blurHeight - coverHeight) / 2,
                coverWidth, coverHeight, null);
        bg.dispose();
        g.drawImage(blurred, 0, 0, targetWidth, targetHeight, null);
        // Slightly darken the blurred fill so the sharp foreground remains clear.
        g.setColor(new java.awt.Color(0, 0, 0, 72));
        g.fillRect(0, 0, targetWidth, targetHeight);

        // Keep the complete, sharp source image visible in the foreground.
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double containScale = Math.min((double) targetWidth / source.getWidth(),
                (double) targetHeight / source.getHeight());
        int scaledWidth = Math.max(1, (int) Math.round(source.getWidth() * containScale));
        int scaledHeight = Math.max(1, (int) Math.round(source.getHeight() * containScale));
        int x = (targetWidth - scaledWidth) / 2;
        int y = (targetHeight - scaledHeight) / 2;
        g.drawImage(source, x, y, scaledWidth, scaledHeight, null);
        g.dispose();
        return target;
    }

    private void uploadFrame(BufferedImage source) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || source == null || textureWidth < 1 || textureHeight < 1) return;
        BufferedImage scaled = fitImage(source, textureWidth, textureHeight);
        NativeImage nativeImage = new NativeImage(textureWidth, textureHeight, false);
        for (int y = 0; y < textureHeight; y++) {
            for (int x = 0; x < textureWidth; x++) {
                nativeImage.setColorArgb(x, y, scaled.getRGB(x, y));
            }
        }

        if (texture == null || texture.getImage().getWidth() != textureWidth
                || texture.getImage().getHeight() != textureHeight) {
            if (texture != null) client.getTextureManager().destroyTexture(TEXTURE_ID);
            texture = new NativeImageBackedTexture(() -> "Npwymetica background", nativeImage);
            client.getTextureManager().registerTexture(TEXTURE_ID, texture);
        } else {
            NativeImage previous = texture.getImage();
            texture.setImage(nativeImage);
            texture.upload();
            if (previous != null) previous.close();
        }
        textureReady = true;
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
                // Backgrounds do not need 24+ FPS. A 20 FPS ceiling reduces
                // decode and texture-upload pressure while remaining visually smooth.
                Thread.sleep(Math.max(1, 50 - elapsed));
            }
            if (videoRunning.get() && generation == videoGeneration) videoEnded.set(true);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Background video decoder stopped for {}", video.getFileName(), e);
            if (generation == videoGeneration) {
                fallbackToImages = true;
                videoEnded.set(true);
            }
        } finally {
            NIOUtils.closeQuietly(channel);
            if (generation == videoGeneration) videoRunning.set(false);
        }
    }

    private synchronized void stopVideo() {
        // Capture this before clearing the decoder state. Otherwise the old
        // video frame remains marked as ready after the decoder is stopped.
        boolean hadVideoFrame = uploadedFrameVersion >= 0 || decodedFrame.get() != null;
        videoGeneration++;
        videoRunning.set(false);
        videoEnded.set(false);
        decodedFrame.set(null);
        uploadedFrameVersion = -1;
        if (videoThread != null) { videoThread.interrupt(); videoThread = null; }
        currentVideo = null;
        if (hadVideoFrame) textureReady = false;
    }

    public List<String> getImages() {
        if (imageDirectory == null) ensurePaths();
        return images.stream().map(p -> p.getFileName().toString()).toList();
    }
    public List<String> getVideos() {
        if (videoDirectory == null) ensurePaths();
        return videos.stream().map(p -> p.getFileName().toString()).toList();
    }
    public String getMode() { return mode; }
    public String getImagePlayback() { return imagePlayback; }
    public String getVideoPlayback() { return videoPlayback; }
    public boolean isInPlaylist(boolean video, String name) { return (video ? videoPlaylist : imagePlaylist).contains(name); }
    public void setMode(String value) {
        if (!List.of("AUTO", "IMAGES", "VIDEOS").contains(value)) return;
        if (!mode.equals(value)) {
            mode = value;
            fallbackToImages = false;
            currentSource = null;
            textureReady = false;
            nextImageAt = 0;
            videoIndex = -1;
            stopVideo();
        }
        saveConfig();
    }
    public void setPlayback(boolean video, String value) {
        if (video) { videoPlayback = value; videoIndex = -1; fallbackToImages = false; stopVideo(); }
        else { imagePlayback = value; imageIndex = -1; nextImageAt = 0; }
        saveConfig();
    }
    public void selectFile(boolean video, String name) {
        if (video) { selectedVideo = name; videoPlayback = "SPECIFIC"; videoIndex = -1; fallbackToImages = false; stopVideo(); }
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

    public Path getMediaDirectory(boolean video) {
        if (imageDirectory == null || videoDirectory == null) ensurePaths();
        return video ? videoDirectory : imageDirectory;
    }
    public void shutdown() {
        stopVideo();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && texture != null) { client.getTextureManager().destroyTexture(TEXTURE_ID); texture = null; }
        textureReady = false;
        currentSource = null;
    }
}
