package cc.npwymetica.sync;

import cc.npwymetica.Npwymetica;
import cc.npwymetica.cosmetic.BlockbenchModelLoader;
import cc.npwymetica.cosmetic.Cosmetic;
import cc.npwymetica.cosmetic.EquippedCosmetic;
import cc.npwymetica.cosmetic.ModDataPaths;
import cc.npwymetica.cosmetic.RenderFlags;
import cc.npwymetica.cosmetic.Transform;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class RemoteCosmeticManager {
    private static final int MAX_CHUNKS = 256;
    private static final int MAX_TRANSFER_CHARS = 2_800_000;
    private static final int MAX_ACTIVE_TRANSFERS = 8;
    private static final long TRANSFER_TIMEOUT_MS = 30_000L;
    private static final int MAX_BUNDLE_BYTES = 2 * 1024 * 1024;
    private static final Map<Integer, Map<String, Cosmetic>> MODELS = new ConcurrentHashMap<>();
    private static final Map<Integer, List<EquippedCosmetic>> EQUIPPED = new ConcurrentHashMap<>();
    private static final Map<Integer, String> PENDING_STATES = new ConcurrentHashMap<>();
    private static final Map<String, Transfer> TRANSFERS = new ConcurrentHashMap<>();
    private RemoteCosmeticManager() {}

    public static String remoteId(int entityId, String modelId) {
        String safe = modelId == null ? "model" : modelId.replaceAll("[^a-zA-Z0-9_-]", "_");
        if (safe.length() > 64) safe = safe.substring(0, 64);
        return "remote_" + entityId + "_" + safe;
    }

    public static List<EquippedCosmetic> getEquipped(int entityId) {
        return EQUIPPED.getOrDefault(entityId, List.of());
    }

    public static void receiveState(int entityId, String json) {
        if (json == null || json.length() > 24000) return;
        try {
            JsonArray state = JsonParser.parseString(json).getAsJsonArray();
            if (state.isEmpty()) {
                removeEntity(entityId);
                return;
            }
        } catch (Exception ignored) {
            return;
        }
        PENDING_STATES.put(entityId, json);
        applyPendingState(entityId);
    }

    public static void receiveChunk(CosmeticModelChunkPayload payload) {
        if (payload.totalBytes() < 1 || payload.totalBytes() > MAX_BUNDLE_BYTES
                || payload.sha256() == null || !payload.sha256().matches("[a-fA-F0-9]{64}")
                || payload.chunkCount() < 1 || payload.chunkCount() > MAX_CHUNKS
                || payload.chunkIndex() < 0 || payload.chunkIndex() >= payload.chunkCount()
                || payload.data() == null || payload.data().length() > 12000
                || payload.transferId() == null || payload.transferId().length() > 128
                || !payload.transferId().matches("remote_" + payload.entityId() + "_[a-zA-Z0-9_-]{1,64}")) return;
        String key = payload.entityId() + ":" + payload.transferId();
        long now = System.currentTimeMillis();
        TRANSFERS.entrySet().removeIf(entry -> now - entry.getValue().createdAt > TRANSFER_TIMEOUT_MS);
        if (!TRANSFERS.containsKey(key) && TRANSFERS.size() >= MAX_ACTIVE_TRANSFERS) return;
        Transfer transfer = TRANSFERS.compute(key, (ignored, current) ->
                current == null ? new Transfer(payload.chunkCount(), payload.totalBytes(), payload.sha256(), now) : current);
        if (transfer.parts.length != payload.chunkCount() || transfer.totalBytes != payload.totalBytes()
                || !transfer.sha256.equalsIgnoreCase(payload.sha256())) {
            TRANSFERS.remove(key);
            return;
        }
        synchronized (transfer) {
            if (transfer.parts[payload.chunkIndex()] == null) {
                transfer.parts[payload.chunkIndex()] = payload.data();
                transfer.totalChars += payload.data().length();
            }
            if (transfer.totalChars > MAX_TRANSFER_CHARS) {
                TRANSFERS.remove(key);
                return;
            }
            for (String part : transfer.parts) if (part == null) return;
            TRANSFERS.remove(key);
            StringBuilder encoded = new StringBuilder(transfer.totalChars);
            for (String part : transfer.parts) encoded.append(part);
            try {
                byte[] bundle = Base64.getDecoder().decode(encoded.toString());
                if (bundle.length == transfer.totalBytes && bundle.length <= MAX_BUNDLE_BYTES
                        && sha256(bundle).equalsIgnoreCase(transfer.sha256)) {
                    installBundle(payload.entityId(), payload.transferId(), bundle);
                } else {
                    Npwymetica.LOGGER.warn("Rejected cosmetic transfer with invalid size or SHA-256 from entity {}", payload.entityId());
                }
            } catch (IllegalArgumentException e) {
                Npwymetica.LOGGER.warn("Rejected invalid cosmetic transfer from entity {}", payload.entityId());
            }
        }
    }

    private static void installBundle(int entityId, String transferId, byte[] bundle) {
        Path root = ModDataPaths.getDataDir().resolve("remote_models")
                .resolve(Integer.toString(entityId)).resolve(transferId);
        boolean installed = false;
        try {
            Files.createDirectories(root);
            Path modelPath = null;
            int entries = 0;
            int totalBytes = 0;
            java.util.Set<String> entryNames = new java.util.HashSet<>();
            try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bundle))) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    if (++entries > 8 || entry.isDirectory()) return;
                    String name = entry.getName();
                    if (!entryNames.add(name) || name.contains("/") || name.contains("\\") || name.contains("..")) return;
                    String lower = name.toLowerCase(java.util.Locale.ROOT);
                    if (!(lower.endsWith(".bbmodel") || lower.endsWith(".json") || lower.endsWith(".png"))) return;
                    byte[] bytes = readLimited(zip, MAX_BUNDLE_BYTES);
                    totalBytes += bytes.length;
                    if (totalBytes > MAX_BUNDLE_BYTES) return;
                    Path out = root.resolve(name).normalize();
                    if (!out.startsWith(root)) return;
                    Files.write(out, bytes);
                    if (lower.endsWith(".bbmodel") || lower.endsWith(".json")) modelPath = out;
                }
            }
            if (modelPath == null) return;
            JsonObject json = JsonParser.parseString(Files.readString(modelPath)).getAsJsonObject();
            if (json.has("meta") || json.has("elements")) {
                JsonObject meta = json.has("npwymetica") && json.get("npwymetica").isJsonObject()
                        ? json.getAsJsonObject("npwymetica") : new JsonObject();
                meta.addProperty("id", transferId);
                json.add("npwymetica", meta);
            } else {
                json.addProperty("id", transferId);
            }
            Files.writeString(modelPath, json.toString());
            Cosmetic cosmetic = BlockbenchModelLoader.load(modelPath);
            if (cosmetic == null || cosmetic.cubes == null || cosmetic.cubes.size() > 2048) return;
            cosmetic.id = transferId;
            cosmetic.recomputePerFaceFlag();
            MODELS.computeIfAbsent(entityId, ignored -> new ConcurrentHashMap<>()).put(transferId, cosmetic);
            installed = true;
            applyPendingState(entityId);
            Npwymetica.LOGGER.info("Received shared cosmetic '{}' from entity {}", cosmetic.name, entityId);
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Could not install shared cosmetic from entity {}", entityId, e);
        } finally {
            if (!installed) deleteTree(root);
        }
    }

    private static void deleteTree(Path root) {
        try {
            if (Files.exists(root)) {
                try (var walk = Files.walk(root)) {
                    for (Path path : walk.sorted(java.util.Comparator.reverseOrder()).toList())
                        Files.deleteIfExists(path);
                }
            }
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Could not remove incomplete remote model cache {}", root, e);
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private static byte[] readLimited(ZipInputStream zip, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = zip.read(buffer)) != -1) {
            if (out.size() + read > limit) throw new IOException("Cosmetic bundle entry too large");
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private static void applyPendingState(int entityId) {
        String json = PENDING_STATES.get(entityId);
        if (json == null) return;
        try {
            JsonArray array = JsonParser.parseString(json).getAsJsonArray();
            if (array.size() > 16) return;
            List<EquippedCosmetic> list = new ArrayList<>();
            Map<String, Cosmetic> models = MODELS.getOrDefault(entityId, Map.of());
            for (var element : array) {
                if (!element.isJsonObject()) continue;
                JsonObject item = element.getAsJsonObject();
                String id = item.get("id").getAsString();
                Cosmetic cosmetic = models.get(id);
                if (cosmetic == null) continue;
                JsonObject t = item.has("transform") && item.get("transform").isJsonObject()
                        ? item.getAsJsonObject("transform") : new JsonObject();
                Transform transform = new Transform(
                        number(t, "offsetX", 0), number(t, "offsetY", 0), number(t, "offsetZ", 0),
                        number(t, "rotX", 0), number(t, "rotY", 0), number(t, "rotZ", 0),
                        number(t, "scaleX", 1), number(t, "scaleY", 1), number(t, "scaleZ", 1));
                String animation = item.has("animation") && !item.get("animation").isJsonNull()
                        ? item.get("animation").getAsString() : cosmetic.defaultAnimation;
                RenderFlags flags = cosmetic.renderFlags != null ? cosmetic.renderFlags.copy() : new RenderFlags();
                if (item.has("flags") && item.get("flags").isJsonObject()) {
                    JsonObject f = item.getAsJsonObject("flags");
                    if (f.has("glow")) flags.glow = f.get("glow").getAsBoolean();
                    if (f.has("cull")) flags.cull = f.get("cull").getAsBoolean();
                    if (f.has("translucent")) flags.translucent = f.get("translucent").getAsBoolean();
                    if (f.has("alpha")) flags.alpha = f.get("alpha").getAsFloat();
                    if (f.has("lodDistance")) flags.lodDistance = f.get("lodDistance").getAsFloat();
                    if (f.has("lodSimplify")) flags.lodSimplify = f.get("lodSimplify").getAsBoolean();
                    if (f.has("hideFirstPerson")) flags.hideFirstPerson = f.get("hideFirstPerson").getAsBoolean();
                    if (f.has("hideWhenInvisible")) flags.hideWhenInvisible = f.get("hideWhenInvisible").getAsBoolean();
                }
                list.add(new EquippedCosmetic(cosmetic, transform, animation, flags));
            }
            EQUIPPED.put(entityId, List.copyOf(list));
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Rejected invalid cosmetic state from entity {}", entityId, e);
        }
    }

    private static float number(JsonObject object, String key, float fallback) {
        if (!object.has(key) || !object.get(key).isJsonPrimitive()
                || !object.getAsJsonPrimitive(key).isNumber()) return fallback;
        float value;
        try {
            value = object.get(key).getAsFloat();
        } catch (RuntimeException ignored) {
            return fallback;
        }
        if (!Float.isFinite(value)) return fallback;
        if (key.startsWith("scale")) return Math.max(0.05f, Math.min(8.0f, value));
        if (key.startsWith("rot")) return Math.max(-3600.0f, Math.min(3600.0f, value));
        if ("alpha".equals(key)) return Math.max(0.0f, Math.min(1.0f, value));
        if ("lodDistance".equals(key)) return Math.max(0.0f, Math.min(512.0f, value));
        return Math.max(-128.0f, Math.min(128.0f, value));
    }

    public static void removeEntity(int entityId) {
        EQUIPPED.remove(entityId);
        PENDING_STATES.remove(entityId);
        MODELS.remove(entityId);
        String prefix = entityId + ":";
        TRANSFERS.keySet().removeIf(key -> key.startsWith(prefix));
        Path playerDir = ModDataPaths.getDataDir().resolve("remote_models").resolve(Integer.toString(entityId));
        try {
            if (Files.exists(playerDir)) {
                try (var walk = Files.walk(playerDir)) {
                    for (Path path : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
                }
            }
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Could not clean remote cosmetic cache for entity {}", entityId, e);
        }
    }

    public static void clear() {
        EQUIPPED.clear();
        PENDING_STATES.clear();
        MODELS.clear();
        TRANSFERS.clear();
        Path cacheRoot = ModDataPaths.getDataDir().resolve("remote_models");
        try {
            if (Files.exists(cacheRoot)) {
                try (var walk = Files.walk(cacheRoot)) {
                    for (Path path : walk.sorted(java.util.Comparator.reverseOrder()).toList())
                        Files.deleteIfExists(path);
                }
            }
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Could not clean remote cosmetic cache", e);
        }
    }

    private static final class Transfer {
        final String[] parts;
        final int totalBytes;
        final String sha256;
        final long createdAt;
        int totalChars;
        Transfer(int count, int totalBytes, String sha256, long createdAt) {
            this.parts = new String[count];
            this.totalBytes = totalBytes;
            this.sha256 = sha256;
            this.createdAt = createdAt;
        }
    }
}
