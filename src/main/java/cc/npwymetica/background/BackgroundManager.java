package cc.npwymetica.background;

import cc.npwymetica.Npwymetica;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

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

public final class BackgroundManager {
    private static final BackgroundManager INSTANCE = new BackgroundManager();
    private static final int MAX_TEXTURE_DIMENSION = 1920;
    private static final long MAX_IMAGE_BYTES = 32L * 1024 * 1024;
    private static final Identifier TEXTURE_ID = Identifier.of(Npwymetica.MOD_ID, "background/current");

    private NativeImageBackedTexture texture;
    private BufferedImage currentSource;
    private boolean textureReady;
    private int textureWidth;
    private int textureHeight;
    private List<Path> images = List.of();
    private int imageIndex = -1;
    private int lastImageIndex = -1;
    private long nextImageAt;
    private long imageIntervalMs = 15_000;
    private float darken = 0.38f;
    private String imagePlayback = "RANDOM";
    private String selectedImage = "";
    private final List<String> imagePlaylist = new ArrayList<>();
    private Path imageDirectory;
    private Path configPath;

    private BackgroundManager() {}
    public static BackgroundManager getInstance() { return INSTANCE; }

    private synchronized void ensurePaths() {
        if (imageDirectory != null && configPath != null) return;
        Path root = getRootDirectory();
        imageDirectory = root.resolve("images");
        configPath = root.resolve("backgrounds.json");
        try {
            Files.createDirectories(imageDirectory);
            if (Files.notExists(configPath)) {
                JsonObject defaults = new JsonObject();
                defaults.addProperty("imageIntervalSeconds", 15);
                defaults.addProperty("darken", 0.38);
                defaults.addProperty("imagePlayback", "RANDOM");
                defaults.addProperty("selectedImage", "");
                defaults.add("imagePlaylist", new JsonArray());
                Files.writeString(configPath, defaults.toString());
            }
            loadConfig();
            scanImages();
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Could not initialize background image folder", e);
        }
    }

    private void loadConfig() {
        try {
            JsonObject c = JsonParser.parseString(Files.readString(configPath)).getAsJsonObject();
            imagePlayback = valid(c, "imagePlayback", "RANDOM",
                    List.of("SEQUENTIAL", "RANDOM", "REPEAT_ONE", "SPECIFIC", "PLAYLIST"));
            int seconds = c.has("imageIntervalSeconds") ? c.get("imageIntervalSeconds").getAsInt() : 15;
            imageIntervalMs = Math.max(5, Math.min(600, seconds)) * 1000L;
            double darkness = c.has("darken") ? c.get("darken").getAsDouble() : 0.38;
            darken = (float) Math.max(0.0, Math.min(0.85, darkness));
            selectedImage = c.has("selectedImage") ? c.get("selectedImage").getAsString() : "";
            imagePlaylist.clear();
            if (c.has("imagePlaylist") && c.get("imagePlaylist").isJsonArray()) {
                for (var item : c.getAsJsonArray("imagePlaylist")) {
                    if (item.isJsonPrimitive()) imagePlaylist.add(item.getAsString());
                }
            }
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Invalid backgrounds.json; using image defaults", e);
        }
    }

    private String valid(JsonObject c, String key, String fallback, List<String> values) {
        String value = c.has(key) ? c.get(key).getAsString().toUpperCase(Locale.ROOT) : fallback;
        return values.contains(value) ? value : fallback;
    }

    private void saveConfig() {
        if (configPath == null) return;
        try {
            JsonObject c = new JsonObject();
            c.addProperty("imageIntervalSeconds", (int) (imageIntervalMs / 1000L));
            c.addProperty("darken", darken);
            c.addProperty("imagePlayback", imagePlayback);
            c.addProperty("selectedImage", selectedImage);
            JsonArray array = new JsonArray();
            imagePlaylist.forEach(array::add);
            c.add("imagePlaylist", array);
            Files.writeString(configPath, c.toString());
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Could not save background settings", e);
        }
    }

    private void scanImages() throws IOException {
        try (var stream = Files.list(imageDirectory)) {
            images = stream.filter(Files::isRegularFile)
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                        return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".webp");
                    })
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .limit(128).toList();
        }
        imageIndex = images.isEmpty() ? -1 : Math.max(-1, Math.min(imageIndex, images.size() - 1));
    }

    public synchronized void reloadMediaFiles() {
        if (imageDirectory == null) ensurePaths();
        try {
            scanImages();
            imageIndex = -1;
            lastImageIndex = -1;
            nextImageAt = 0;
            currentSource = null;
            textureReady = false;
            Npwymetica.LOGGER.info("Reloaded background image library: {} image(s)", images.size());
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Could not reload background images", e);
        }
    }

    public void tick(MinecraftClient client) {
        if (client == null) return;
        if (client.currentScreen == null && client.getOverlay() == null) return;
        if (imageDirectory == null) ensurePaths();
        if (!images.isEmpty() && (currentSource == null || System.currentTimeMillis() >= nextImageAt)) {
            imageIndex = nextIndex();
            if (imageIndex >= 0) {
                lastImageIndex = imageIndex;
                loadImage(images.get(imageIndex));
                nextImageAt = System.currentTimeMillis() + imageIntervalMs;
            }
        }
    }

    private int nextIndex() {
        if (images.isEmpty()) return -1;
        if ("SPECIFIC".equals(imagePlayback)) {
            for (int i = 0; i < images.size(); i++)
                if (images.get(i).getFileName().toString().equals(selectedImage)) return i;
            return 0;
        }
        if ("REPEAT_ONE".equals(imagePlayback)) return imageIndex < 0 ? 0 : imageIndex;
        List<Integer> allowed = new ArrayList<>();
        if ("PLAYLIST".equals(imagePlayback)) {
            for (int i = 0; i < images.size(); i++)
                if (imagePlaylist.contains(images.get(i).getFileName().toString())) allowed.add(i);
        }
        if (allowed.isEmpty()) for (int i = 0; i < images.size(); i++) allowed.add(i);
        if ("RANDOM".equals(imagePlayback)) {
            List<Integer> choices = allowed.stream().filter(i -> i != lastImageIndex).toList();
            List<Integer> pool = choices.isEmpty() ? allowed : choices;
            return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        }
        int pos = allowed.indexOf(imageIndex);
        return allowed.get((pos + 1) % allowed.size());
    }

    public void draw(DrawContext context, int width, int height) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        if (imageDirectory == null) ensurePaths();
        tick(client);
        int pixelWidth = Math.max(1, client.getWindow().getFramebufferWidth());
        int pixelHeight = Math.max(1, client.getWindow().getFramebufferHeight());
        double scale = Math.min(1.0, (double) MAX_TEXTURE_DIMENSION / Math.max(pixelWidth, pixelHeight));
        int desiredWidth = Math.max(1, (int) Math.round(pixelWidth * scale));
        int desiredHeight = Math.max(1, (int) Math.round(pixelHeight * scale));
        if (desiredWidth != textureWidth || desiredHeight != textureHeight) {
            textureWidth = desiredWidth;
            textureHeight = desiredHeight;
            if (currentSource != null) uploadFrame(currentSource);
        }
        if (currentSource == null && !images.isEmpty()) {
            imageIndex = nextIndex();
            if (imageIndex >= 0) {
                lastImageIndex = imageIndex;
                loadImage(images.get(imageIndex));
                nextImageAt = System.currentTimeMillis() + imageIntervalMs;
            }
        }
        if (texture == null || !textureReady) return;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, TEXTURE_ID, 0, 0, 0.0f, 0.0f,
                width, height, textureWidth, textureHeight, textureWidth, textureHeight);
        int alpha = Math.round(darken * 255.0f);
        if (alpha > 0) context.fill(0, 0, width, height, alpha << 24);
    }

    private void loadImage(Path path) {
        try {
            if (Files.size(path) > MAX_IMAGE_BYTES) throw new IOException("Image exceeds 32 MiB");
            BufferedImage image = ImageIO.read(path.toFile());
            if (image == null) throw new IOException("Unsupported image format");
            if (image.getWidth() < 1 || image.getHeight() < 1 || image.getWidth() > 8192 || image.getHeight() > 8192
                    || (long) image.getWidth() * image.getHeight() > 33_554_432L)
                throw new IOException("Image dimensions exceed the safety limit");
            currentSource = image;
            uploadFrame(image);
            Npwymetica.LOGGER.info("Loaded background image {}", path.getFileName());
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Could not load background image {}", path, e);
            nextImageAt = System.currentTimeMillis() + 1_000;
        }
    }

    private BufferedImage fitImage(BufferedImage source, int targetWidth, int targetHeight) {
        BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int blurWidth = Math.max(1, targetWidth / 12);
        int blurHeight = Math.max(1, targetHeight / 12);
        BufferedImage blurred = new BufferedImage(blurWidth, blurHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D bg = blurred.createGraphics();
        bg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double coverScale = Math.max((double) blurWidth / source.getWidth(), (double) blurHeight / source.getHeight());
        int coverWidth = Math.max(1, (int) Math.ceil(source.getWidth() * coverScale));
        int coverHeight = Math.max(1, (int) Math.ceil(source.getHeight() * coverScale));
        bg.drawImage(source, (blurWidth - coverWidth) / 2, (blurHeight - coverHeight) / 2, coverWidth, coverHeight, null);
        bg.dispose();
        g.drawImage(blurred, 0, 0, targetWidth, targetHeight, null);
        g.setColor(new java.awt.Color(0, 0, 0, 72));
        g.fillRect(0, 0, targetWidth, targetHeight);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double containScale = Math.min((double) targetWidth / source.getWidth(), (double) targetHeight / source.getHeight());
        int scaledWidth = Math.max(1, (int) Math.round(source.getWidth() * containScale));
        int scaledHeight = Math.max(1, (int) Math.round(source.getHeight() * containScale));
        g.drawImage(source, (targetWidth - scaledWidth) / 2, (targetHeight - scaledHeight) / 2,
                scaledWidth, scaledHeight, null);
        g.dispose();
        return target;
    }

    private void uploadFrame(BufferedImage source) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || source == null || textureWidth < 1 || textureHeight < 1) return;
        BufferedImage scaled = fitImage(source, textureWidth, textureHeight);
        NativeImage nativeImage = new NativeImage(textureWidth, textureHeight, false);
        for (int y = 0; y < textureHeight; y++)
            for (int x = 0; x < textureWidth; x++) nativeImage.setColorArgb(x, y, scaled.getRGB(x, y));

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

    public List<String> getImages() {
        if (imageDirectory == null) ensurePaths();
        return images.stream().map(p -> p.getFileName().toString()).toList();
    }
    public String getImagePlayback() { return imagePlayback; }
    public boolean isInPlaylist(boolean ignoredVideoFlag, String name) { return imagePlaylist.contains(name); }
    public void setPlayback(boolean ignoredVideoFlag, String value) {
        if (!List.of("RANDOM", "SEQUENTIAL", "REPEAT_ONE", "PLAYLIST").contains(value)) return;
        imagePlayback = value;
        imageIndex = -1;
        nextImageAt = 0;
        saveConfig();
    }
    public void selectFile(boolean ignoredVideoFlag, String name) {
        selectedImage = name;
        imagePlayback = "SPECIFIC";
        imageIndex = -1;
        nextImageAt = 0;
        saveConfig();
    }
    public void togglePlaylist(boolean ignoredVideoFlag, String name) {
        if (!imagePlaylist.remove(name)) imagePlaylist.add(name);
        saveConfig();
    }
    public Path getRootDirectory() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("npwymetica").resolve("backgrounds");
    }
    public Path getMediaDirectory(boolean ignoredVideoFlag) {
        if (imageDirectory == null) ensurePaths();
        return imageDirectory;
    }
    public void shutdown() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && texture != null) {
            client.getTextureManager().destroyTexture(TEXTURE_ID);
            texture = null;
        }
        textureReady = false;
        currentSource = null;
    }
}
