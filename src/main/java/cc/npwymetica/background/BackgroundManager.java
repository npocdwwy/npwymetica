package cc.npwymetica.background;

import cc.npwymetica.Npwymetica;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.jcodec.api.FrameGrab;
import org.jcodec.scale.AWTUtil;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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
    private long nextImageAt;
    private long nextRescanAt;
    private long imageIntervalMs = 15_000;
    private float darken = 0.38f;
    private String mode = "AUTO";
    private Path imageDirectory;
    private Path videoDirectory;
    private Path configPath;

    private BackgroundManager() {}

    public static BackgroundManager getInstance() { return INSTANCE; }

    private void ensurePaths() {
        Path root = MinecraftClient.getInstance().runDirectory.toPath().resolve("npwymetica").resolve("backgrounds");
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
            JsonObject config = JsonParser.parseString(Files.readString(configPath)).getAsJsonObject();
            String requested = config.has("mode") ? config.get("mode").getAsString().toUpperCase(Locale.ROOT) : "AUTO";
            mode = List.of("AUTO", "IMAGES", "VIDEOS").contains(requested) ? requested : "AUTO";
            int seconds = config.has("imageIntervalSeconds") ? config.get("imageIntervalSeconds").getAsInt() : 15;
            imageIntervalMs = Math.max(5, Math.min(600, seconds)) * 1000L;
            double darkness = config.has("darken") ? config.get("darken").getAsDouble() : 0.38;
            darken = (float) Math.max(0.0, Math.min(0.85, darkness));
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Invalid backgrounds.json; using defaults", e);
            mode = "AUTO";
            imageIntervalMs = 15_000;
            darken = 0.38f;
        }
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
        imageIndex = images.isEmpty() ? -1 : Math.floorMod(imageIndex, images.size());
    }

    public void tick(MinecraftClient client) {
        if (client == null) return;
        boolean relevant = client.currentScreen instanceof TitleScreen
                || client.currentScreen instanceof cc.npwymetica.gui.CosmeticsScreen
                || client.currentScreen instanceof cc.npwymetica.gui.EmoteScreen;
        if (!relevant) {
            stopVideo();
            return;
        }
        if (imageDirectory == null) ensurePaths();
        if (System.currentTimeMillis() >= nextRescanAt) {
            try {
                scanFiles();
                loadConfig();
            } catch (IOException e) {
                Npwymetica.LOGGER.warn("Could not rescan background files", e);
            }
            nextRescanAt = System.currentTimeMillis() + 10_000;
        }
        if (useVideo() && !videos.isEmpty()) startVideo();
        else {
            stopVideo();
            if (!images.isEmpty() && System.currentTimeMillis() >= nextImageAt) {
                imageIndex = (imageIndex + 1) % images.size();
                loadImage(images.get(imageIndex));
                nextImageAt = System.currentTimeMillis() + imageIntervalMs;
            }
        }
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
                imageIndex = imageIndex < 0 ? 0 : imageIndex;
                loadImage(images.get(imageIndex));
                nextImageAt = System.currentTimeMillis() + imageIntervalMs;
            }
        }
        if (useVideo() && decodedFrame.get() != null && frameVersion != uploadedFrameVersion) {
            uploadFrame(decodedFrame.get());
            uploadedFrameVersion = frameVersion;
        }
        if (texture == null) return;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, TEXTURE_ID,
                0, 0, 0.0f, 0.0f, width, height, TEX_WIDTH, TEX_HEIGHT);
        int alpha = Math.round(darken * 255.0f);
        if (alpha > 0) context.fill(0, 0, width, height, alpha << 24);
    }

    private void loadImage(Path path) {
        try {
            if (Files.size(path) > MAX_IMAGE_BYTES) throw new IOException("Image exceeds 32 MiB");
            BufferedImage image = ImageIO.read(path.toFile());
            if (image == null) throw new IOException("Unsupported image format");
            if (image.getWidth() < 1 || image.getHeight() < 1
                    || image.getWidth() > 8192 || image.getHeight() > 8192
                    || (long) image.getWidth() * image.getHeight() > 33_554_432L) {
                throw new IOException("Image dimensions exceed the safety limit");
            }
            uploadFrame(fitImage(image));
            Npwymetica.LOGGER.info("Loaded background image {}", path.getFileName());
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Could not load background image {}", path, e);
            if (images.size() > 1) {
                imageIndex = (imageIndex + 1) % images.size();
                nextImageAt = System.currentTimeMillis() + 1_000;
            }
        }
    }

    private BufferedImage fitImage(BufferedImage source) {
        BufferedImage target = new BufferedImage(TEX_WIDTH, TEX_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = target.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double scale = Math.max((double) TEX_WIDTH / source.getWidth(), (double) TEX_HEIGHT / source.getHeight());
        int w = (int) Math.ceil(source.getWidth() * scale);
        int h = (int) Math.ceil(source.getHeight() * scale);
        int x = (TEX_WIDTH - w) / 2;
        int y = (TEX_HEIGHT - h) / 2;
        graphics.drawImage(source, x, y, w, h, null);
        graphics.dispose();
        return target;
    }

    private void uploadFrame(BufferedImage source) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || source == null) return;
        BufferedImage scaled = source.getWidth() == TEX_WIDTH && source.getHeight() == TEX_HEIGHT
                ? source : fitImage(source);
        NativeImage nativeImage = new NativeImage(TEX_WIDTH, TEX_HEIGHT, false);
        for (int y = 0; y < TEX_HEIGHT; y++) {
            for (int x = 0; x < TEX_WIDTH; x++) nativeImage.setColorArgb(x, y, scaled.getRGB(x, y));
        }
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
        Path selected = videos.get(0);
        if (videoRunning.get() && selected.equals(currentVideo)) return;
        stopVideo();
        try {
            if (Files.size(selected) > MAX_VIDEO_BYTES) throw new IOException("Video exceeds 512 MiB");
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Cannot use background video {}", selected, e);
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
        while (videoRunning.get() && generation == videoGeneration) {
            SeekableByteChannel channel = null;
            try {
                channel = NIOUtils.readableChannel(video.toFile());
                FrameGrab grab = FrameGrab.createFrameGrab(channel);
                while (videoRunning.get() && generation == videoGeneration) {
                    long started = System.nanoTime();
                    var picture = grab.getNativeFrame();
                    if (picture == null) break;
                    BufferedImage frame = AWTUtil.toBufferedImage(picture);
                    if (frame.getWidth() > 3840 || frame.getHeight() > 2160
                            || (long) frame.getWidth() * frame.getHeight() > 8_294_400L) {
                        throw new IOException("Video frame exceeds 4K limit");
                    }
                    decodedFrame.set(frame);
                    frameVersion++;
                    long elapsed = (System.nanoTime() - started) / 1_000_000L;
                    long wait = Math.max(1, 42 - elapsed);
                    Thread.sleep(wait);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                Npwymetica.LOGGER.warn("Background video decoder stopped for {}", video.getFileName(), e);
                break;
            } finally {
                NIOUtils.closeQuietly(channel);
            }
            if (videoRunning.get() && generation == videoGeneration) {
                try { Thread.sleep(250); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
            }
        }
        if (generation == videoGeneration) videoRunning.set(false);
    }

    private synchronized void stopVideo() {
        videoGeneration++;
        videoRunning.set(false);
        decodedFrame.set(null);
        uploadedFrameVersion = -1;
        if (videoThread != null) {
            videoThread.interrupt();
            videoThread = null;
        }
        currentVideo = null;
    }

    public void shutdown() {
        stopVideo();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && texture != null) {
            client.getTextureManager().destroyTexture(TEXTURE_ID);
            texture = null;
        }
    }

    public Path getRootDirectory() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("npwymetica").resolve("backgrounds");
    }
}
