package cc.npwymetica.cosmetic;

import cc.npwymetica.Npwymetica;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class DynamicTextureHelper {

    private static final Map<String, Identifier> REGISTERED = new HashMap<>();

    private DynamicTextureHelper() {}

    public static Identifier registerFromConfig(Path modelPath, String cosmeticId, String preferredFileName) {
        return registerVariant(modelPath, cosmeticId, preferredFileName, "", "dynamic/");
    }

    public static Identifier registerEmissive(Path modelPath, String cosmeticId) {
        String[] names = {
                cosmeticId + "_e.png",
                cosmeticId + "_emissive.png",
                cosmeticId + "_glow.png"
        };
        for (String n : names) {
            Identifier id = registerVariant(modelPath, cosmeticId + "_e", n, "_e", "dynamic/e_");
            if (id != null) return id;
        }
        return null;
    }

    private static Identifier registerVariant(Path modelPath, String cacheKey, String preferredFileName,
                                              String suffix, String idPrefix) {
        if (cosmeticIdBad(cacheKey)) return null;
        Identifier existing = REGISTERED.get(cacheKey);
        if (existing != null) return existing;

        Path dir = modelPath != null ? modelPath.toAbsolutePath().normalize().getParent() : null;
        if (dir == null || !Files.isDirectory(dir)) return null;

        Path found = null;
        if (preferredFileName != null && !preferredFileName.isBlank()) {
            Path p = dir.resolve(preferredFileName).normalize();
            if (p.startsWith(dir.toAbsolutePath().normalize()) && Files.isRegularFile(p)) found = p;
        }
        if (found == null && modelPath != null) {
            String base = modelPath.getFileName().toString()
                    .replace(".bbmodel", "").replace(".json", "");
            for (String n : new String[]{
                    preferredFileName,
                    cacheKey.replace("_e", "") + suffix + ".png",
                    base + suffix + ".png",
                    base + ".png"
            }) {
                if (n == null || n.isBlank()) continue;
                Path p = dir.resolve(n).normalize();
                if (p.startsWith(dir.toAbsolutePath().normalize()) && Files.isRegularFile(p)) {
                    found = p;
                    break;
                }
            }
        }
        if (found == null) return null;

        try {
            String safe = cacheKey.replaceAll("[^a-zA-Z0-9_\\-]", "_");
            Identifier id = Identifier.of(Npwymetica.MOD_ID, idPrefix + safe);
            registerNative(id, found);
            REGISTERED.put(cacheKey, id);
            Npwymetica.LOGGER.info("Registered texture {} from {}", id, found.getFileName());
            return id;
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Failed to register texture {}: {}", cacheKey, e.getMessage());
            return null;
        }
    }

    private static boolean cosmeticIdBad(String id) {
        return id == null || id.isEmpty();
    }

    private static void registerNative(Identifier id, Path pngPath) throws IOException {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) throw new IllegalStateException("MinecraftClient not ready");
        try (InputStream in = Files.newInputStream(pngPath)) {
            NativeImage image = NativeImage.read(in);
            NativeImageBackedTexture texture = new NativeImageBackedTexture(
                    () -> "Npwymetica texture " + id,
                    image
            );
            client.getTextureManager().registerTexture(id, texture);
        }
    }

    public static void clear() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) {
            for (Identifier id : REGISTERED.values()) {
                try {
                    client.getTextureManager().destroyTexture(id);
                } catch (Exception ignored) {
                }
            }
        }
        REGISTERED.clear();
    }
}
