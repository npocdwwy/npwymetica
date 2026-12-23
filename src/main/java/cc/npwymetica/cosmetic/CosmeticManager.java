package cc.npwymetica.cosmetic;

import cc.npwymetica.Npwymetica;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads cosmetics and tracks equipped state.
 * Save is "light sync": dirty-flag + debounced flush (not every click hits disk).
 */
public class CosmeticManager {
    private static CosmeticManager INSTANCE;

    private final Map<String, Cosmetic> available = new LinkedHashMap<>();
    private final Map<String, Path> sourceFiles = new LinkedHashMap<>();
    private final Map<String, EquippedCosmetic> equipped = new LinkedHashMap<>();
    private String previewCosmeticId;
    private boolean guiPreviewRendering;
    private boolean cosmeticOnlyPreview;
    private final Map<Integer, String> guiPreviewCosmetics = new LinkedHashMap<>();
    private final java.util.Set<Integer> guiCosmeticOnlyEntities = new java.util.HashSet<>();
    private int nextGuiPreviewEntityId = Integer.MIN_VALUE + 1024;

    private final Path dataDir;
    private final Path cosmeticsDir;
    private final Path dataFile;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    /** Light sync: mark dirty, flush after delay or on explicit flush. */
    private volatile boolean dirty = false;
    private long dirtySinceMs = 0;
    /** Min interval between disk writes (ms). */
    private static final long SYNC_DEBOUNCE_MS = 400;

    private CosmeticManager() {
        dataDir = ModDataPaths.getDataDir();
        cosmeticsDir = dataDir.resolve("cosmetics");
        dataFile = dataDir.resolve("equipped.json");
        try {
            Files.createDirectories(cosmeticsDir);
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Failed to create cosmetics directory", e);
        }
    }

    public static CosmeticManager getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new CosmeticManager();
        }
        return INSTANCE;
    }

    public void loadCosmetics() {
        for (Cosmetic cos : available.values()) {
            cos.modelPart = null;
        }
        available.clear();
        sourceFiles.clear();
        DynamicTextureHelper.clear();
        try {
            if (!Files.exists(cosmeticsDir)) {
                Files.createDirectories(cosmeticsDir);
            }
            try (var stream = Files.list(cosmeticsDir)) {
                stream.filter(p -> {
                    String name = p.getFileName().toString().toLowerCase();
                    return name.endsWith(".json") || name.endsWith(".bbmodel");
                }).sorted().limit(128).forEach(this::loadSingleCosmetic);
            }
            Npwymetica.LOGGER.info("Loaded {} cosmetics", available.size());
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Failed to load cosmetics", e);
        }
        loadEquippedData();
    }

    private void loadSingleCosmetic(Path path) {
        Cosmetic cos = BlockbenchModelLoader.load(path);
        if (cos == null) {
            Npwymetica.LOGGER.warn("Skipped invalid model: {}", path.getFileName());
            return;
        }
        cos.recomputePerFaceFlag();
        available.put(cos.id, cos);
        sourceFiles.put(cos.id, path.toAbsolutePath().normalize());
        Npwymetica.LOGGER.info("Loaded cosmetic: {} ({}) – {} cubes, perFaceUV={}",
                cos.name, cos.id, cos.cubes.size(), cos.hasPerFaceUV);
    }

    private float getFloat(JsonObject obj, String key, float def) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive()
                || !obj.getAsJsonPrimitive(key).isNumber()) return def;
        final float value;
        try {
            value = obj.get(key).getAsFloat();
        } catch (RuntimeException ignored) {
            return def;
        }
        if (!Float.isFinite(value)) return def;
        if (key.startsWith("scale")) return Math.max(0.05f, Math.min(8.0f, value));
        if (key.startsWith("rot")) return Math.max(-3600.0f, Math.min(3600.0f, value));
        if ("alpha".equals(key)) return Math.max(0.0f, Math.min(1.0f, value));
        if ("lodDistance".equals(key)) return Math.max(0.0f, Math.min(512.0f, value));
        return Math.max(-128.0f, Math.min(128.0f, value));
    }

    private boolean getBool(JsonObject obj, String key, boolean def) {
        return obj.has(key) ? obj.get(key).getAsBoolean() : def;
    }

    public void reload() {
        flushSync(true);
        try {
            cc.npwymetica.pack.PackManager.getInstance().backupEquipped();
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Could not back up equipped data before reload", e);
        }
        loadCosmetics();
    }

    /** Reload models and the already-persisted equipped state without overwriting it. */
    public void reloadFromDisk() {
        loadCosmetics();
    }

    public Path getCosmeticsDir() { return cosmeticsDir; }

    public Path getSourceFile(String id) { return sourceFiles.get(id); }

    /** Cosmetic rendered only while drawing the GUI preview player. */
    public void setPreviewCosmetic(String id) { previewCosmeticId = id; }

    public Cosmetic getPreviewCosmetic() {
        return previewCosmeticId == null ? null : available.get(previewCosmeticId);
    }

    /** True only while a GUI entity preview is being drawn. */
    public boolean isGuiPreviewRendering() { return guiPreviewRendering; }

    public void setGuiPreviewRendering(boolean rendering) { guiPreviewRendering = rendering; }

    /** True while rendering a standalone accessory thumbnail with the player body hidden. */
    public boolean isCosmeticOnlyPreview() { return cosmeticOnlyPreview; }

    public void setCosmeticOnlyPreview(boolean preview) { cosmeticOnlyPreview = preview; }

    /** Register a stable marker for a queued GUI entity render command. */
    public int registerGuiPreviewCosmetic(String cosmeticId) { return registerGuiPreviewCosmetic(cosmeticId, false); }

    public int registerGuiPreviewCosmetic(String cosmeticId, boolean cosmeticOnly) {
        int id = nextGuiPreviewEntityId++;
        if (guiPreviewCosmetics.size() >= 256) { guiPreviewCosmetics.clear(); guiCosmeticOnlyEntities.clear(); }
        guiPreviewCosmetics.put(id, cosmeticId);
        if (cosmeticOnly) guiCosmeticOnlyEntities.add(id);
        return id;
    }

    public boolean isGuiPreviewEntity(int entityId) { return guiPreviewCosmetics.containsKey(entityId); }
    public boolean isGuiCosmeticOnlyEntity(int entityId) { return guiCosmeticOnlyEntities.contains(entityId); }
    public String getGuiPreviewCosmeticId(int entityId) { return guiPreviewCosmetics.get(entityId); }

    public List<Cosmetic> getAllCosmetics() {
        return new ArrayList<>(available.values());
    }

    public Cosmetic getCosmetic(String id) {
        return available.get(id);
    }

    public boolean isEquipped(String id) {
        return equipped.containsKey(id);
    }

    public EquippedCosmetic getEquipped(String id) {
        return equipped.get(id);
    }

    public List<EquippedCosmetic> getAllEquipped() {
        return new ArrayList<>(equipped.values());
    }

    public void equip(String id) {
        Cosmetic cos = available.get(id);
        if (cos == null) return;
        equipped.put(id, new EquippedCosmetic(cos));
        markDirty();
    }

    public void unequip(String id) {
        equipped.remove(id);
        markDirty();
    }

    public void updateTransform(String id, Transform transform) {
        EquippedCosmetic eq = equipped.get(id);
        if (eq != null) {
            transform.applyTo(eq.transform);
            markDirty();
        }
    }

    public void setSelectedAnimation(String id, String animationName) {
        EquippedCosmetic eq = equipped.get(id);
        if (eq != null) {
            eq.selectedAnimation = animationName;
            markDirty();
        }
    }

    public void cycleAnimation(String id) {
        EquippedCosmetic eq = equipped.get(id);
        if (eq != null) {
            eq.cycleAnimation();
            markDirty();
        }
    }

    public void updateFlags(String id, RenderFlags flags) {
        EquippedCosmetic eq = equipped.get(id);
        if (eq != null && flags != null) {
            eq.flags = flags.copy();
            markDirty();
        }
    }

    // ------------------------------------------------------------------
    // Light sync (debounced disk write)
    // ------------------------------------------------------------------

    private void markDirty() {
        // Debounce from the most recent edit, not the first edit in a burst.
        dirtySinceMs = System.currentTimeMillis();
        dirty = true;
    }

    /**
     * Call each client tick (or occasionally). Flushes if dirty long enough.
     */
    public void tickSync() {
        if (!dirty) return;
        long elapsed = System.currentTimeMillis() - dirtySinceMs;
        if (elapsed >= SYNC_DEBOUNCE_MS) {
            flushSync(false);
        }
    }

    /** Force write now (e.g. on disconnect / reload). */
    public void flushSync(boolean force) {
        if (!dirty && !force) return;
        if (saveEquippedDataNow()) dirty = false;
    }

    private boolean saveEquippedDataNow() {
        try {
            JsonObject root = new JsonObject();
            for (var entry : equipped.entrySet()) {
                JsonObject obj = new JsonObject();
                EquippedCosmetic eq = entry.getValue();
                Transform t = eq.transform;
                obj.addProperty("offsetX", t.offsetX);
                obj.addProperty("offsetY", t.offsetY);
                obj.addProperty("offsetZ", t.offsetZ);
                obj.addProperty("rotX", t.rotX);
                obj.addProperty("rotY", t.rotY);
                obj.addProperty("rotZ", t.rotZ);
                obj.addProperty("scaleX", t.scaleX);
                obj.addProperty("scaleY", t.scaleY);
                obj.addProperty("scaleZ", t.scaleZ);
                if (eq.selectedAnimation != null) {
                    obj.addProperty("animation", eq.selectedAnimation);
                }
                if (eq.flags != null) {
                    obj.addProperty("glow", eq.flags.glow);
                    obj.addProperty("cull", eq.flags.cull);
                    obj.addProperty("lodDistance", eq.flags.lodDistance);
                    obj.addProperty("lodSimplify", eq.flags.lodSimplify);
                    obj.addProperty("translucent", eq.flags.translucent);
                    obj.addProperty("alpha", eq.flags.alpha);
                    obj.addProperty("hideFirstPerson", eq.flags.hideFirstPerson);
                    obj.addProperty("hideWhenInvisible", eq.flags.hideWhenInvisible);
                }
                root.add(entry.getKey(), obj);
            }
            Files.createDirectories(dataDir);
            Path tempFile = dataFile.resolveSibling(dataFile.getFileName() + ".tmp");
            Files.writeString(tempFile, gson.toJson(root));
            try {
                Files.move(tempFile, dataFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tempFile, dataFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Failed to save equipped data; changes remain pending", e);
            return false;
        }
    }

    private void loadEquippedData() {
        equipped.clear();
        if (!Files.exists(dataFile)) return;
        try (Reader reader = Files.newBufferedReader(dataFile)) {
            JsonObject root = gson.fromJson(reader, JsonObject.class);
            if (root == null) return;
            for (var entry : root.entrySet()) {
                try {
                    String id = entry.getKey();
                    Cosmetic cos = available.get(id);
                    if (cos == null || !entry.getValue().isJsonObject()) continue;
                    JsonObject t = entry.getValue().getAsJsonObject();
                    Transform transform = new Transform(
                            getFloat(t, "offsetX", cos.defaultTransform.offsetX),
                            getFloat(t, "offsetY", cos.defaultTransform.offsetY),
                            getFloat(t, "offsetZ", cos.defaultTransform.offsetZ),
                            getFloat(t, "rotX", cos.defaultTransform.rotX),
                            getFloat(t, "rotY", cos.defaultTransform.rotY),
                            getFloat(t, "rotZ", cos.defaultTransform.rotZ),
                            getFloat(t, "scaleX", cos.defaultTransform.scaleX),
                            getFloat(t, "scaleY", cos.defaultTransform.scaleY),
                            getFloat(t, "scaleZ", cos.defaultTransform.scaleZ)
                    );
                    // Migrate old zero-offset head hats: their Blockbench
                    // geometry was being drawn through the head volume.
                    if (cos.type == CosmeticType.HAT && cos.attachPoint == AttachPoint.HEAD
                            && Math.abs(transform.offsetY) < 0.001f) {
                        transform.offsetY = -8.0f;
                    }
                    String anim = t.has("animation") ? t.get("animation").getAsString() : cos.defaultAnimation;
                    RenderFlags flags = cos.renderFlags != null ? cos.renderFlags.copy() : new RenderFlags();
                    if (t.has("glow")) flags.glow = t.get("glow").getAsBoolean();
                    if (t.has("cull")) flags.cull = t.get("cull").getAsBoolean();
                    if (t.has("lodDistance")) flags.lodDistance = getFloat(t, "lodDistance", flags.lodDistance);
                    if (t.has("lodSimplify")) flags.lodSimplify = t.get("lodSimplify").getAsBoolean();
                    if (t.has("translucent")) flags.translucent = t.get("translucent").getAsBoolean();
                    if (t.has("alpha")) flags.alpha = getFloat(t, "alpha", flags.alpha);
                    if (t.has("hideFirstPerson")) flags.hideFirstPerson = t.get("hideFirstPerson").getAsBoolean();
                    if (t.has("hideWhenInvisible")) flags.hideWhenInvisible = t.get("hideWhenInvisible").getAsBoolean();
                    equipped.put(id, new EquippedCosmetic(cos, transform, anim, flags));
                } catch (Exception e) {
                    Npwymetica.LOGGER.warn("Skipping invalid equipped entry '{}'", entry.getKey(), e);
                }
            }
        } catch (Exception e) {
            Npwymetica.LOGGER.error("Failed to load equipped data", e);
        }
        dirty = false;
    }
}
