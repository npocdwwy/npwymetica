package cc.npwymetica.sync;

import cc.npwymetica.Npwymetica;
import cc.npwymetica.cosmetic.Cosmetic;
import cc.npwymetica.cosmetic.CosmeticManager;
import cc.npwymetica.cosmetic.EquippedCosmetic;
import cc.npwymetica.cosmetic.ModDataPaths;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.ArrayDeque;
import java.util.Queue;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class CosmeticSyncManager {
    private static final int CHUNK_SIZE = 12000;
    private static final int CHUNKS_PER_TICK = 8;
    private static final int MAX_QUEUED_CHUNKS = 512;
    private static final int MAX_QUEUED_BYTES = 4 * 1024 * 1024;
    private static int queuedBytes;
    private static final Set<String> QUEUED_OR_SENT = new HashSet<>();
    private static final Queue<CosmeticModelChunkPayload> OUTGOING = new ArrayDeque<>();
    private static int queuedTotal;
    private static int queuedSent;
    private static String transferStatus = "";
    private static final int MAX_BUNDLE_BYTES = 2 * 1024 * 1024;
    private static final Set<String> SENT_MODELS = new HashSet<>();
    private static final java.util.Map<String, Long> SENT_AT = new java.util.HashMap<>();
    private static final java.util.Map<String, Integer> SEND_ATTEMPTS = new java.util.HashMap<>();
    private static final long RETRY_AFTER_MS = 15_000L;
    private static final int MAX_SEND_ATTEMPTS = 3;
    private record BundleCache(String stamp, byte[] bytes) {}
    private static final java.util.Map<Path, BundleCache> BUNDLE_CACHE = new java.util.LinkedHashMap<>();
    private static String lastState;
    private static long lastCheck;
    private static Boolean sharingEnabled;
    private CosmeticSyncManager() {}

    public static boolean isSharingEnabled() {
        if (sharingEnabled == null) {
            Path file = ModDataPaths.getDataDir().resolve("sharing.json");
            try {
                if (Files.exists(file)) sharingEnabled = JsonParser.parseString(Files.readString(file))
                        .getAsJsonObject().get("enabled").getAsBoolean();
            } catch (Exception ignored) {}
            if (sharingEnabled == null) sharingEnabled = true;
        }
        return sharingEnabled;
    }

    public static void setSharingEnabled(boolean enabled) {
        sharingEnabled = enabled;
        resetTransfers();
        lastState = null;
        try {
            Path file = ModDataPaths.getDataDir().resolve("sharing.json");
            Files.createDirectories(file.getParent());
            JsonObject json = new JsonObject();
            json.addProperty("enabled", enabled);
            Files.writeString(file, json.toString());
        } catch (IOException e) {
            Npwymetica.LOGGER.warn("Could not save LAN sharing preference", e);
        }
        syncNow(true);
    }

    public static void onJoin() {
        resetTransfers();
        lastState = null;
        syncNow(true);
    }

    public static void onDisconnect() {
        resetTransfers();
        lastState = null;
        RemoteCosmeticManager.clear();
    }

    public static void tick() {
        pumpOutgoing();
        if (System.currentTimeMillis() - lastCheck < 500) return;
        lastCheck = System.currentTimeMillis();
        syncNow(false);
    }

    public static void syncNow(boolean force) {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        if (client.player == null || !ClientPlayNetworking.canSend(CosmeticStatePayload.ID)) return;
        if (!isSharingEnabled()) {
            if (force || !"[]".equals(lastState)) {
                ClientPlayNetworking.send(new CosmeticStatePayload(client.player.getId(), "[]"));
                lastState = "[]";
            }
            return;
        }
        if (!ClientPlayNetworking.canSend(CosmeticModelChunkPayload.ID)) return;

        CosmeticManager manager = CosmeticManager.getInstance();
        var equipped = manager.getAllEquipped();
        if (equipped.size() > 16) equipped = equipped.subList(0, 16);
        for (EquippedCosmetic eq : equipped) {
            Cosmetic cosmetic = eq.cosmetic;
            Path source = manager.getSourceFile(cosmetic.id);
            if (source == null || !Files.isRegularFile(source)) continue;
            try {
                byte[] bundle = getCachedBundle(source);
                String fingerprint = cosmetic.id + ":" + sha256(bundle);
                long now = System.currentTimeMillis();
                boolean retryDue = now - SENT_AT.getOrDefault(fingerprint, 0L) >= RETRY_AFTER_MS;
                int attempts = SEND_ATTEMPTS.getOrDefault(fingerprint, 0);
                if ((force || !SENT_MODELS.contains(fingerprint) || retryDue)
                        && attempts < MAX_SEND_ATTEMPTS && !QUEUED_OR_SENT.contains(fingerprint)) {
                    if (bundle.length <= MAX_BUNDLE_BYTES) {
                        if (sendBundle(client.player.getId(), RemoteCosmeticManager.remoteId(client.player.getId(), cosmetic.id), bundle)) {
                            SENT_MODELS.add(fingerprint);
                            SENT_AT.put(fingerprint, now);
                            SEND_ATTEMPTS.put(fingerprint, attempts + 1);
                            QUEUED_OR_SENT.add(fingerprint);
                        }
                    }
                }
            } catch (Exception e) {
                Npwymetica.LOGGER.warn("Could not share cosmetic model '{}'", cosmetic.id, e);
            }
        }
        String state = buildState(client.player.getId(), equipped);
        if (force || !state.equals(lastState)) {
            ClientPlayNetworking.send(new CosmeticStatePayload(client.player.getId(), state));
            lastState = state;
        }
    }

    private static String buildState(int entityId, java.util.List<EquippedCosmetic> equipped) {
        JsonArray array = new JsonArray();
        for (EquippedCosmetic eq : equipped) {
            Cosmetic cosmetic = eq.cosmetic;
            JsonObject item = new JsonObject();
            item.addProperty("id", RemoteCosmeticManager.remoteId(entityId, cosmetic.id));
            item.addProperty("animation", eq.selectedAnimation);
            JsonObject t = new JsonObject();
            t.addProperty("offsetX", eq.transform.offsetX); t.addProperty("offsetY", eq.transform.offsetY);
            t.addProperty("offsetZ", eq.transform.offsetZ); t.addProperty("rotX", eq.transform.rotX);
            t.addProperty("rotY", eq.transform.rotY); t.addProperty("rotZ", eq.transform.rotZ);
            t.addProperty("scaleX", eq.transform.scaleX); t.addProperty("scaleY", eq.transform.scaleY);
            t.addProperty("scaleZ", eq.transform.scaleZ);
            item.add("transform", t);
            if (eq.flags != null) {
                JsonObject f = new JsonObject();
                f.addProperty("glow", eq.flags.glow); f.addProperty("cull", eq.flags.cull);
                f.addProperty("translucent", eq.flags.translucent); f.addProperty("alpha", eq.flags.alpha);
                f.addProperty("lodDistance", eq.flags.lodDistance); f.addProperty("lodSimplify", eq.flags.lodSimplify);
                f.addProperty("hideFirstPerson", eq.flags.hideFirstPerson);
                f.addProperty("hideWhenInvisible", eq.flags.hideWhenInvisible);
                item.add("flags", f);
            }
            array.add(item);
        }
        return array.toString();
    }

    private static boolean sendBundle(int entityId, String transferId, byte[] bundle) {
        String encoded = Base64.getEncoder().encodeToString(bundle);
        int count = (encoded.length() + CHUNK_SIZE - 1) / CHUNK_SIZE;
        String checksum = sha256(bundle);
        if (count > MAX_QUEUED_CHUNKS || OUTGOING.size() + count > MAX_QUEUED_CHUNKS
                || queuedBytes + bundle.length > MAX_QUEUED_BYTES) {
            transferStatus = "Transfer queue full";
            return false;
        }
        for (int i = 0; i < count; i++) {
            int start = i * CHUNK_SIZE;
            int end = Math.min(encoded.length(), start + CHUNK_SIZE);
            OUTGOING.add(new CosmeticModelChunkPayload(entityId, transferId, i, count,
                    bundle.length, checksum, encoded.substring(start, end)));
            queuedTotal++;
        }
        queuedBytes += bundle.length;
        transferStatus = "Queued model transfer";
        return true;
    }

    private static void pumpOutgoing() {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        if (client.player == null || !ClientPlayNetworking.canSend(CosmeticModelChunkPayload.ID)) {
            resetTransfers();
            return;
        }
        int sent = 0;
        while (sent < CHUNKS_PER_TICK && !OUTGOING.isEmpty()) {
            ClientPlayNetworking.send(OUTGOING.remove());
            sent++;
            queuedSent++;
        }
        if (OUTGOING.isEmpty()) {
            if (queuedTotal > 0) transferStatus = "Models sent (" + queuedSent + " chunks)";
            queuedTotal = 0;
            queuedSent = 0;
            queuedBytes = 0;
            // The transfer has left the local queue. Permit a timed retry if
            // the receiver never completes it; SENT_AT prevents immediate resend.
            QUEUED_OR_SENT.clear();
        } else {
            transferStatus = "Sending models " + queuedSent + "/" + queuedTotal;
        }
    }

    private static void resetTransfers() {
        SENT_MODELS.clear();
        SENT_AT.clear();
        SEND_ATTEMPTS.clear();
        QUEUED_OR_SENT.clear();
        OUTGOING.clear();
        queuedTotal = 0;
        queuedSent = 0;
        queuedBytes = 0;
        transferStatus = "";
    }

    public static String getTransferStatus() { return transferStatus; }

    public static float getTransferProgress() {
        return queuedTotal <= 0 ? (OUTGOING.isEmpty() ? 1.0f : 0.0f)
                : Math.min(1.0f, (float) queuedSent / queuedTotal);
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private static byte[] getCachedBundle(Path model) throws IOException {
        Path normalized = model.toAbsolutePath().normalize();
        Path parent = normalized.getParent();
        StringBuilder stamp = new StringBuilder();
        stamp.append(Files.size(normalized)).append(':')
                .append(Files.getLastModifiedTime(normalized).toMillis()).append(';');
        try (var files = Files.list(parent)) {
            for (Path file : files.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
                    .sorted().toList()) {
                stamp.append(file.getFileName()).append(':')
                        .append(Files.size(file)).append(':')
                        .append(Files.getLastModifiedTime(file).toMillis()).append(';');
            }
        }
        String signature = stamp.toString();
        BundleCache cached = BUNDLE_CACHE.get(normalized);
        if (cached != null && cached.stamp().equals(signature)) return cached.bytes();
        byte[] bytes = createBundle(normalized);
        BUNDLE_CACHE.put(normalized, new BundleCache(signature, bytes));
        while (BUNDLE_CACHE.size() > 64) {
            Path first = BUNDLE_CACHE.keySet().iterator().next();
            BUNDLE_CACHE.remove(first);
        }
        return bytes;
    }

    private static byte[] createBundle(Path model) throws IOException {
        Path parent = model.toAbsolutePath().normalize().getParent();
        Set<Path> files = new LinkedHashSet<>();
        files.add(model);
        String base = model.getFileName().toString();
        int dot = base.lastIndexOf('.');
        String stem = dot >= 0 ? base.substring(0, dot) : base;
        addIfFile(files, parent.resolve(stem + ".png"), parent);
        addIfFile(files, parent.resolve(stem + "_e.png"), parent);
        try {
            JsonObject root = JsonParser.parseString(Files.readString(model)).getAsJsonObject();
            if (root.has("textures") && root.get("textures").isJsonArray()) {
                for (var texture : root.getAsJsonArray("textures")) {
                    if (!texture.isJsonObject()) continue;
                    JsonObject object = texture.getAsJsonObject();
                    if (object.has("path")) addReferenced(files, parent, object.get("path").getAsString());
                    if (object.has("name")) addReferenced(files, parent, object.get("name").getAsString());
                }
            }
            if (root.has("texture") && root.get("texture").isJsonPrimitive())
                addReferenced(files, parent, root.get("texture").getAsString());
        } catch (Exception ignored) {}
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (Path file : files) {
                if (!Files.isRegularFile(file)) continue;
                zip.putNextEntry(new ZipEntry(file.getFileName().toString()));
                Files.copy(file, zip);
                zip.closeEntry();
                if (bytes.size() > MAX_BUNDLE_BYTES) throw new IOException("Cosmetic bundle too large");
            }
        }
        return bytes.toByteArray();
    }

    private static void addReferenced(Set<Path> files, Path parent, String reference) {
        if (reference == null || reference.isBlank() || reference.startsWith("data:") || reference.contains(":")) return;
        Path leaf = Path.of(reference).getFileName();
        if (leaf != null) {
            String name = leaf.toString();
            if (!name.toLowerCase(java.util.Locale.ROOT).endsWith(".png")) name += ".png";
            addIfFile(files, parent.resolve(name), parent);
        }
    }

    private static void addIfFile(Set<Path> files, Path candidate, Path parent) {
        Path normalized = candidate.toAbsolutePath().normalize();
        if (normalized.startsWith(parent.toAbsolutePath().normalize()) && Files.isRegularFile(normalized)
                && normalized.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png")) files.add(normalized);
    }
}
