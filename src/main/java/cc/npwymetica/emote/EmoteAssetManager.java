package cc.npwymetica.emote;

import cc.npwymetica.Npwymetica;
import cc.npwymetica.cosmetic.BlockbenchModelLoader;
import cc.npwymetica.cosmetic.Cosmetic;
import cc.npwymetica.cosmetic.ModelBone;
import cc.npwymetica.cosmetic.ModDataPaths;
import cc.npwymetica.cosmetic.animation.AnimClip;
import net.minecraft.client.model.ModelPart;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Collections;
import java.util.WeakHashMap;

/** Loads Blockbench animation rigs that pose the vanilla player skeleton. */
public final class EmoteAssetManager {
    private record Asset(String name, Cosmetic model, AnimClip clip, Map<String, String> boneTargets) {}
    private static final Map<String, Asset> ASSETS = new ConcurrentHashMap<>();
    private record BasePose(float x, float y, float z, float scaleX, float scaleY, float scaleZ) {}
    private static final Map<ModelPart, BasePose> BASE_POSES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private EmoteAssetManager() {}

    /** Restore positions and scales changed by a previous custom emote before vanilla poses this frame. */
    public static void reset(Map<String, ModelPart> playerParts) {
        synchronized (BASE_POSES) {
            for (ModelPart part : playerParts.values()) {
                BasePose base = BASE_POSES.get(part);
                if (base == null) continue;
                part.originX = base.x();
                part.originY = base.y();
                part.originZ = base.z();
                part.xScale = base.scaleX();
                part.yScale = base.scaleY();
                part.zScale = base.scaleZ();
            }
        }
    }

    private static BasePose basePose(ModelPart part) {
        synchronized (BASE_POSES) {
            return BASE_POSES.computeIfAbsent(part, p -> new BasePose(
                    p.originX, p.originY, p.originZ, p.xScale, p.yScale, p.zScale));
        }
    }

    public static synchronized void reload() {
        ASSETS.clear();
        Path dir = ModDataPaths.getEmoteModelsDir();
        ModDataPaths.getEmoteAnimationsDir();
        ModDataPaths.getEmoteTexturesDir();
        try (var files = Files.list(dir)) {
            files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".bbmodel"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .limit(64)
                    .forEach(EmoteAssetManager::load);
        } catch (IOException e) {
            Npwymetica.LOGGER.error("Could not scan emote models directory {}", dir, e);
        }
        Npwymetica.LOGGER.info("Loaded {} custom Blockbench emote clips from {}", ASSETS.size(), dir);
    }

    private static void load(Path path) {
        Cosmetic model = BlockbenchModelLoader.load(path);
        if (model == null || model.animations == null || model.animations.isEmpty()) {
            Npwymetica.LOGGER.warn("Skipping emote model without animations: {}", path);
            return;
        }
        String base = path.getFileName().toString().replaceFirst("(?i)\\.bbmodel$", "");
        String safeBase = base.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_");
        Map<String, String> boneTargets = new java.util.HashMap<>();
        if (model.bones != null) {
            for (ModelBone bone : model.bones) {
                if (bone.uuid != null && bone.name != null) {
                    String target = normalizeBone(bone.name);
                    if (!target.isEmpty()) boneTargets.put(bone.uuid, target);
                }
            }
        }
        Map<String, String> cachedTargets = Map.copyOf(boneTargets);
        for (AnimClip clip : model.animations) {
            if (clip == null || clip.name == null || clip.name.isBlank()) continue;
            String safeClip = clip.name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_");
            String stableSuffix = String.format(Locale.ROOT, "%08x",
                    (base + "|" + clip.name).hashCode());
            // EmoteLibrary accepts at most 57 characters after "custom_".
            // Keep the complete suffix (stem + "_" + 8 hex digits) within that limit.
            String stem = safeBase + "_" + safeClip;
            int maxStemLength = 57 - stableSuffix.length() - 1;
            if (stem.length() > maxStemLength) stem = stem.substring(0, maxStemLength);
            String id = "custom_" + stem + "_" + stableSuffix;
            ASSETS.putIfAbsent(id, new Asset(model.getDisplayName() + " / " + clip.name, model, clip, cachedTargets));
        }
    }

    public static boolean contains(String id) { return id != null && ASSETS.containsKey(id); }

    public static List<EmoteLibrary.Emote> all() {
        List<EmoteLibrary.Emote> result = new ArrayList<>();
        ASSETS.forEach((id, asset) -> result.add(
                new EmoteLibrary.Emote(id, asset.name(), "Blockbench animation")));
        result.sort(Comparator.comparing(EmoteLibrary.Emote::name, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    /** Apply Blockbench channels to groups named head/body/left_arm/right_arm/left_leg/right_leg. */
    public static boolean apply(String id, float timeSeconds, Map<String, ModelPart> playerParts) {
        Asset asset = ASSETS.get(id);
        if (asset == null) return false;
        Map<String, AnimClip.Sample> samples = asset.clip().sampleAll(timeSeconds);
        boolean applied = false;
        for (var entry : samples.entrySet()) {
            String target = asset.boneTargets().get(entry.getKey());
            if (target == null) target = normalizeBone(entry.getKey());
            if (target.isEmpty()) continue;
            ModelPart part = playerParts.get(target);
            if (part == null) continue;
            AnimClip.Sample sample = entry.getValue();
            BasePose base = basePose(part);
            // Position channels are absolute offsets from the vanilla pivot, not per-frame deltas.
            part.originX = base.x() + sample.position[0] / 16.0f;
            part.originY = base.y() + sample.position[1] / 16.0f;
            part.originZ = base.z() + sample.position[2] / 16.0f;
            part.pitch += (float) Math.toRadians(sample.rotation[0]);
            part.yaw += (float) Math.toRadians(sample.rotation[1]);
            part.roll += (float) Math.toRadians(sample.rotation[2]);
            part.xScale = base.scaleX() * sample.scale[0];
            part.yScale = base.scaleY() * sample.scale[1];
            part.zScale = base.scaleZ() * sample.scale[2];
            applied = true;
        }
        return applied;
    }

    private static String normalizeBone(String name) {
        if (name == null) return "";
        String key = name.replaceAll("[^A-Za-z]", "").toLowerCase(Locale.ROOT);
        return switch (key) {
            case "head", "body", "leftarm", "rightarm", "leftleg", "rightleg" -> key;
            default -> "";
        };
    }
}
