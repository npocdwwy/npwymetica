package cc.npwymetica.cosmetic;

import cc.npwymetica.Npwymetica;
import cc.npwymetica.cosmetic.animation.AnimChannel;
import cc.npwymetica.cosmetic.animation.AnimClip;
import cc.npwymetica.cosmetic.animation.Keyframe;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Identifier;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Map;

/**
 * Loads Blockbench .bbmodel files (and also our simple JSON format).
 *
 * Supported:
 * - elements[] with from / to / origin / rotation / faces
 * - resolution (texture size)
 * - box_uv and per-face UV
 * - texture path or embedded base64 (saved next to the model as .png)
 *
 * Hierarchy (groups / outliner) is flattened for now – all cubes are rendered
 * relative to the attach point. Per-cube origin/rotation is applied.
 */
public final class BlockbenchModelLoader {

    private BlockbenchModelLoader() {}

    /**
     * Try to load a cosmetic from a .json or .bbmodel file.
     * Returns null if the file is not a valid model.
     */
    private static final long MAX_MODEL_FILE_BYTES = 8L * 1024 * 1024;
    private static final int MAX_CUBES = 2048;
    private static final int MAX_ANIMATIONS = 64;
    private static final int MAX_TEXTURES = 16;
    private static final int MAX_OUTLINER_DEPTH = 64;

    public static Cosmetic load(Path path) {
        try {
            if (!Files.isRegularFile(path) || Files.size(path) > MAX_MODEL_FILE_BYTES) {
                Npwymetica.LOGGER.warn("Rejected model outside the 8 MiB file limit: {}", path);
                return null;
            }
        } catch (Exception e) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(path)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (root == null) return null;
            if (root.has("elements") && root.get("elements").isJsonArray()
                    && root.getAsJsonArray("elements").size() > MAX_CUBES) return null;
            if (root.has("cubes") && root.get("cubes").isJsonArray()
                    && root.getAsJsonArray("cubes").size() > MAX_CUBES) return null;
            if (root.has("animations") && root.get("animations").isJsonArray()
                    && root.getAsJsonArray("animations").size() > MAX_ANIMATIONS) return null;
            if (root.has("textures") && root.get("textures").isJsonArray()
                    && root.getAsJsonArray("textures").size() > MAX_TEXTURES) return null;

            // Detect format
            boolean isBbmodel = root.has("meta") || root.has("elements") || root.has("resolution");
            boolean isSimple = root.has("cubes") && !isBbmodel;

            if (isBbmodel) {
                return loadBbmodel(root, path);
            } else if (isSimple || root.has("id")) {
                return loadSimple(root, path);
            }
            return null;
        } catch (Exception e) {
            Npwymetica.LOGGER.error("Failed to load model from {}", path, e);
            return null;
        }
    }

    // -------------------------------------------------------------------------
    // Simple format (our original JSON)
    // -------------------------------------------------------------------------
    private static Cosmetic loadSimple(JsonObject root, Path path) {
        Cosmetic cos = new Cosmetic();
        cos.id = root.has("id") ? root.get("id").getAsString()
                : path.getFileName().toString().replace(".json", "").replace(".bbmodel", "");
        cos.name = root.has("name") ? root.get("name").getAsString() : cos.id;
        cos.type = CosmeticType.fromString(root.has("type") ? root.get("type").getAsString() : null);
        cos.attachPoint = AttachPoint.fromString(root.has("attachPoint") ? root.get("attachPoint").getAsString() : null);

        if (root.has("texture")) {
            String tex = root.get("texture").getAsString();
            if (tex.contains(":")) {
                cos.texture = Identifier.of(tex);
            } else {
                // relative name → try config folder first, then mod resources
                String fileName = tex.toLowerCase().endsWith(".png") ? tex : tex + ".png";
                Identifier dyn = DynamicTextureHelper.registerFromConfig(path, cos.id, fileName);
                cos.texture = dyn != null ? dyn
                        : Identifier.of(Npwymetica.MOD_ID, "textures/cosmetics/" + fileName);
            }
        } else {
            Identifier dyn = DynamicTextureHelper.registerFromConfig(path, cos.id, null);
            cos.texture = dyn != null ? dyn
                    : Identifier.of(Npwymetica.MOD_ID, "textures/cosmetics/" + cos.id + ".png");
        }

        if (root.has("defaultTransform")) {
            JsonObject t = root.getAsJsonObject("defaultTransform");
            cos.defaultTransform = new Transform(
                    getF(t, "offsetX", 0), getF(t, "offsetY", 0), getF(t, "offsetZ", 0),
                    getF(t, "rotX", 0), getF(t, "rotY", 0), getF(t, "rotZ", 0),
                    getF(t, "scaleX", 1), getF(t, "scaleY", 1), getF(t, "scaleZ", 1)
            );
        }
        if (root.has("glow")) cos.renderFlags.glow = root.get("glow").getAsBoolean();
        if (root.has("cull")) cos.renderFlags.cull = root.get("cull").getAsBoolean();
        if (root.has("lodDistance")) cos.renderFlags.lodDistance = getF(root, "lodDistance", cos.renderFlags.lodDistance);
        if (root.has("lodSimplify")) cos.renderFlags.lodSimplify = root.get("lodSimplify").getAsBoolean();

        // Optional simple-format animations use the same keyframe schema as Blockbench.
        if (root.has("animations") && root.get("animations").isJsonArray()) {
            for (JsonElement animEl : root.getAsJsonArray("animations")) {
                AnimClip clip = parseAnimation(animEl.getAsJsonObject(), false);
                if (clip != null) cos.animations.add(clip);
            }
            if (root.has("defaultAnimation")) {
                cos.defaultAnimation = root.get("defaultAnimation").getAsString();
            }
            if (cos.defaultAnimation == null && !cos.animations.isEmpty()) {
                cos.defaultAnimation = cos.animations.get(0).name;
            }
        }

        if (root.has("cubes")) {
            for (JsonElement el : root.getAsJsonArray("cubes")) {
                JsonObject c = el.getAsJsonObject();
                ModelCube cube = new ModelCube();
                if (c.has("name")) cube.name = c.get("name").getAsString();
                if (c.has("uuid")) cube.uuid = c.get("uuid").getAsString();
                if (c.has("origin")) {
                    JsonArray origin = c.getAsJsonArray("origin");
                    cube.originX = origin.get(0).getAsFloat();
                    cube.originY = origin.get(1).getAsFloat();
                    cube.originZ = origin.get(2).getAsFloat();
                }
                if (c.has("rotation")) {
                    JsonArray rotation = c.getAsJsonArray("rotation");
                    cube.rotX = rotation.get(0).getAsFloat();
                    cube.rotY = rotation.get(1).getAsFloat();
                    cube.rotZ = rotation.get(2).getAsFloat();
                }
                if (c.has("from")) {
                    JsonArray from = c.getAsJsonArray("from");
                    cube.fromX = from.get(0).getAsFloat();
                    cube.fromY = from.get(1).getAsFloat();
                    cube.fromZ = from.get(2).getAsFloat();
                }
                if (c.has("to")) {
                    JsonArray to = c.getAsJsonArray("to");
                    cube.toX = to.get(0).getAsFloat();
                    cube.toY = to.get(1).getAsFloat();
                    cube.toZ = to.get(2).getAsFloat();
                }
                if (c.has("uv")) {
                    JsonArray uv = c.getAsJsonArray("uv");
                    cube.u = uv.get(0).getAsInt();
                    cube.v = uv.get(1).getAsInt();
                }
                if (c.has("textureSize")) {
                    JsonArray ts = c.getAsJsonArray("textureSize");
                    cube.textureWidth = ts.get(0).getAsInt();
                    cube.textureHeight = ts.get(1).getAsInt();
                }
                cos.cubes.add(cube);
            }
        }
        Identifier emis = DynamicTextureHelper.registerEmissive(path, cos.id);
        if (emis != null) cos.emissiveTexture = emis;
        return cos;
    }

    // -------------------------------------------------------------------------
    // Blockbench .bbmodel
    // -------------------------------------------------------------------------
    private static Cosmetic loadBbmodel(JsonObject root, Path path) {
        Cosmetic cos = new Cosmetic();
        cos.isBlockbench = true;

        // id / name from filename or meta
        String fileName = path.getFileName().toString()
                .replace(".bbmodel", "")
                .replace(".json", "");
        cos.id = fileName;
        cos.name = root.has("name") ? root.get("name").getAsString() : fileName;

        // Optional metadata in a companion sidecar or inside the file
        // We also accept a top-level "npwymetica" object for attachPoint / type
        if (root.has("npwymetica")) {
            JsonObject meta = root.getAsJsonObject("npwymetica");
            if (meta.has("id")) cos.id = meta.get("id").getAsString();
            if (meta.has("name")) cos.name = meta.get("name").getAsString();
            if (meta.has("type")) cos.type = CosmeticType.fromString(meta.get("type").getAsString());
            if (meta.has("attachPoint")) cos.attachPoint = AttachPoint.fromString(meta.get("attachPoint").getAsString());
            if (meta.has("defaultTransform")) {
                JsonObject t = meta.getAsJsonObject("defaultTransform");
                cos.defaultTransform = new Transform(
                        getF(t, "offsetX", 0), getF(t, "offsetY", 0), getF(t, "offsetZ", 0),
                        getF(t, "rotX", 0), getF(t, "rotY", 0), getF(t, "rotZ", 0),
                        getF(t, "scaleX", 1), getF(t, "scaleY", 1), getF(t, "scaleZ", 1)
                );
            }
            // Blockbench Generic Model coordinates are centered on the
            // attachment pivot. A Minecraft head's top surface is at Y=-8,
            // so a zero-offset hat otherwise intersects the head mesh.
            if (cos.type == CosmeticType.HAT && cos.attachPoint == AttachPoint.HEAD
                    && Math.abs(cos.defaultTransform.offsetY) < 0.001f) {
                cos.defaultTransform.offsetY = -8.0f;
            }
            // Render flags
            if (meta.has("glow")) cos.renderFlags.glow = meta.get("glow").getAsBoolean();
            if (meta.has("cull")) cos.renderFlags.cull = meta.get("cull").getAsBoolean();
            if (meta.has("lodDistance")) cos.renderFlags.lodDistance = getF(meta, "lodDistance", cos.renderFlags.lodDistance);
            if (meta.has("lodSimplify")) cos.renderFlags.lodSimplify = meta.get("lodSimplify").getAsBoolean();
        }

        // Resolution (texture size)
        int texW = 64, texH = 64;
        if (root.has("resolution")) {
            JsonObject res = root.getAsJsonObject("resolution");
            texW = res.has("width") ? res.get("width").getAsInt() : 64;
            texH = res.has("height") ? res.get("height").getAsInt() : 64;
            if (texW < 1 || texH < 1 || texW > 2048 || texH > 2048) return null;
        }

        // Texture – prefer PNG next to the model in config (no rebuild)
        String preferredPngName = null;
        if (root.has("textures") && root.get("textures").isJsonArray()) {
            JsonArray textures = root.getAsJsonArray("textures");
            if (!textures.isEmpty()) {
                JsonObject texObj = textures.get(0).getAsJsonObject();
                if (texObj.has("name") && !texObj.get("name").getAsString().isEmpty()) {
                    preferredPngName = texObj.get("name").getAsString();
                    if (!preferredPngName.toLowerCase().endsWith(".png")) {
                        preferredPngName = preferredPngName + ".png";
                    }
                }
                if (texObj.has("path") && !texObj.get("path").getAsString().isEmpty()) {
                    String p = texObj.get("path").getAsString();
                    int slash = Math.max(p.lastIndexOf('/'), p.lastIndexOf('\\'));
                    preferredPngName = slash >= 0 ? p.substring(slash + 1) : p;
                } else if (texObj.has("source") && texObj.get("source").getAsString().startsWith("data:image")) {
                    tryExportEmbeddedTexture(texObj.get("source").getAsString(), path, cos.id);
                    preferredPngName = cos.id + ".png";
                }
            }
        }

        Identifier dyn = DynamicTextureHelper.registerFromConfig(path, cos.id, preferredPngName);
        if (dyn != null) {
            cos.texture = dyn;
        } else {
            cos.texture = Identifier.of(Npwymetica.MOD_ID, "textures/cosmetics/" + cos.id + ".png");
        }

        Identifier emis = DynamicTextureHelper.registerEmissive(path, cos.id);
        if (emis != null) cos.emissiveTexture = emis;

        // Elements → cubes
        if (root.has("elements")) {
            for (JsonElement el : root.getAsJsonArray("elements")) {
                JsonObject elem = el.getAsJsonObject();
                // Skip non-cube / invisible
                if (elem.has("visibility") && !elem.get("visibility").getAsBoolean()) continue;
                if (elem.has("type") && !"cube".equalsIgnoreCase(elem.get("type").getAsString())) continue;

                ModelCube cube = parseElement(elem, texW, texH, true);
                if (cube != null) {
                    cos.cubes.add(cube);
                }
            }
        }

        // Preserve Blockbench outliner groups and associate each cube with its parent bone.
        if (root.has("outliner") && root.get("outliner").isJsonArray()) {
            Map<String, String> elementParents = new HashMap<>();
            parseOutliner(root.getAsJsonArray("outliner"), null, elementParents, cos.bones, 0, true);
            for (ModelCube cube : cos.cubes) {
                if (cube.uuid != null) cube.parentUuid = elementParents.get(cube.uuid);
            }
        }

        // Animations
        if (root.has("animations") && root.get("animations").isJsonArray()) {
            for (JsonElement animEl : root.getAsJsonArray("animations")) {
                AnimClip clip = parseAnimation(animEl.getAsJsonObject(), true);
                if (clip != null) {
                    cos.animations.add(clip);
                }
            }
            if (root.has("npwymetica")) {
                JsonObject meta = root.getAsJsonObject("npwymetica");
                if (meta.has("defaultAnimation")) {
                    cos.defaultAnimation = meta.get("defaultAnimation").getAsString();
                }
            }
            if (cos.defaultAnimation == null && !cos.animations.isEmpty()) {
                cos.defaultAnimation = cos.animations.get(0).name;
            }
        }

        cos.recomputePerFaceFlag();
        Npwymetica.LOGGER.info("Loaded Blockbench model '{}' with {} cubes, {} animations ({}x{}), perFaceUV={}",
                cos.name, cos.cubes.size(), cos.animations.size(), texW, texH, cos.hasPerFaceUV);
        return cos;
    }

    private static void parseOutliner(JsonArray entries, String parentUuid,
                                      Map<String, String> elementParents,
                                      java.util.List<ModelBone> bones, int depth, boolean convertBlockbenchAxes) {
        if (depth > MAX_OUTLINER_DEPTH) return;
        for (JsonElement entry : entries) {
            if (entry.isJsonPrimitive()) {
                elementParents.put(entry.getAsString(), parentUuid);
                continue;
            }
            if (!entry.isJsonObject()) continue;
            JsonObject group = entry.getAsJsonObject();
            if (!group.has("children") || !group.get("children").isJsonArray()) continue;
            ModelBone bone = new ModelBone();
            if (bones.size() >= MAX_CUBES) return;
            bone.uuid = group.has("uuid") ? group.get("uuid").getAsString() : null;
            bone.name = group.has("name") ? group.get("name").getAsString() : bone.uuid;
            bone.parentUuid = parentUuid;
            if (group.has("origin") && group.get("origin").isJsonArray()) {
                JsonArray o = group.getAsJsonArray("origin");
                if (o.size() >= 3) {
                    bone.originX = o.get(0).getAsFloat();
                    bone.originY = convertBlockbenchAxes ? -o.get(1).getAsFloat() : o.get(1).getAsFloat();
                    bone.originZ = o.get(2).getAsFloat();
                }
            }
            if (group.has("rotation") && group.get("rotation").isJsonArray()) {
                JsonArray r = group.getAsJsonArray("rotation");
                if (r.size() >= 3) {
                    bone.rotX = (convertBlockbenchAxes ? -1f : 1f) * r.get(0).getAsFloat();
                    bone.rotY = r.get(1).getAsFloat();
                    bone.rotZ = (convertBlockbenchAxes ? -1f : 1f) * r.get(2).getAsFloat();
                }
            }
            if (bone.uuid != null) bones.add(bone);
            parseOutliner(group.getAsJsonArray("children"),
                    bone.uuid != null ? bone.uuid : parentUuid, elementParents, bones, depth + 1, convertBlockbenchAxes);
        }
    }

    private static AnimClip parseAnimation(JsonObject anim, boolean convertBlockbenchAxes) {
        if (anim == null) return null;
        AnimClip clip = new AnimClip();
        clip.uuid = anim.has("uuid") ? anim.get("uuid").getAsString() : null;
        clip.name = anim.has("name") ? anim.get("name").getAsString() : "unnamed";
        clip.length = anim.has("length") ? anim.get("length").getAsFloat() : 1f;
        if (!Float.isFinite(clip.length) || clip.length <= 0.0f) return null;
        clip.length = Math.min(3600.0f, clip.length);
        clip.loop = anim.has("loop") ? anim.get("loop").getAsString() : "loop";

        if (!anim.has("animators") || !anim.get("animators").isJsonObject()) {
            return clip;
        }

        JsonObject animators = anim.getAsJsonObject("animators");
        int totalKeyframes = 0;
        for (var entry : animators.entrySet()) {
            String boneId = entry.getKey();
            JsonObject boneAnim = entry.getValue().getAsJsonObject();
            if (!boneAnim.has("keyframes")) continue;

            Map<AnimChannel.Type, AnimChannel> channels = new HashMap<>();
            if (!boneAnim.has("keyframes") || !boneAnim.get("keyframes").isJsonArray()) continue;
            JsonArray frames = boneAnim.getAsJsonArray("keyframes");
            totalKeyframes += frames.size();
            if (totalKeyframes > 4096) return null;
            for (JsonElement kfEl : frames) {
                JsonObject kf = kfEl.getAsJsonObject();
                String channelName = kf.has("channel") ? kf.get("channel").getAsString() : "rotation";
                AnimChannel.Type type = switch (channelName.toLowerCase()) {
                    case "position" -> AnimChannel.Type.POSITION;
                    case "scale" -> AnimChannel.Type.SCALE;
                    default -> AnimChannel.Type.ROTATION;
                };

                AnimChannel channel = channels.computeIfAbsent(type, AnimChannel::new);
                float time = kf.has("time") ? kf.get("time").getAsFloat() : 0f;
                if (!Float.isFinite(time) || time < 0.0f || time > 3600.0f) continue;
                String interp = kf.has("interpolation") ? kf.get("interpolation").getAsString() : "linear";

                // data points: usually { "x": "...", "y": "...", "z": "..." } or array
                float x = 0, y = 0, z = 0;
                String ex = null, ey = null, ez = null;
                if (kf.has("data_points") && kf.get("data_points").isJsonArray()) {
                    JsonArray dps = kf.getAsJsonArray("data_points");
                    if (!dps.isEmpty()) {
                        JsonObject dp = dps.get(0).getAsJsonObject();
                        x = parseAnimValue(dp, "x");
                        y = parseAnimValue(dp, "y");
                        z = parseAnimValue(dp, "z");
                        ex = parseAnimExpr(dp, "x");
                        ey = parseAnimExpr(dp, "y");
                        ez = parseAnimExpr(dp, "z");
                    }
                }
                // Blockbench Generic Model uses +Y upward; Minecraft entity model space
                // uses +Y downward. Reflect position and rotation vectors into
                // Minecraft space while leaving scale and texture coordinates intact.
                if (convertBlockbenchAxes) {
                    if (type == AnimChannel.Type.POSITION) {
                        y = -y;
                        ey = negateNumericExpression(ey);
                    } else if (type == AnimChannel.Type.ROTATION) {
                        x = -x;
                        z = -z;
                        ex = negateNumericExpression(ex);
                        ez = negateNumericExpression(ez);
                    }
                }
                channel.keyframes.add(new Keyframe(time, x, y, z, interp, ex, ey, ez));
            }
            for (AnimChannel ch : channels.values()) {
                ch.sort();
            }
            clip.animators.put(boneId, channels);
        }
        return clip;
    }

    private static String negateNumericExpression(String expression) {
        if (expression == null || expression.isBlank()) return expression;
        try {
            return Float.toString(-Float.parseFloat(expression));
        } catch (NumberFormatException ignored) {
            // Arbitrary animation expressions need a real expression parser.
            return expression;
        }
    }

    /** Parse a keyframe component that may be a number or a Molang-ish string. */
    private static float parseAnimValue(JsonObject dp, String key) {
        if (!dp.has(key)) return 0f;
        JsonElement el = dp.get(key);
        if (el.isJsonPrimitive()) {
            try {
                float value = el.getAsFloat();
                return Float.isFinite(value) ? Math.max(-4096.0f, Math.min(4096.0f, value)) : 0f;
            } catch (Exception e) {
                String s = el.getAsString().trim();
                try {
                    float value = Float.parseFloat(s);
                    return Float.isFinite(value) ? Math.max(-4096.0f, Math.min(4096.0f, value)) : 0f;
                } catch (NumberFormatException ignored) {
                    // Keep 0 at load time; expression stored separately
                    return 0f;
                }
            }
        }
        return 0f;
    }

    private static String parseAnimExpr(JsonObject dp, String key) {
        if (!dp.has(key)) return null;
        JsonElement el = dp.get(key);
        if (!el.isJsonPrimitive()) return null;
        try {
            el.getAsFloat();
            return null; // pure number
        } catch (Exception e) {
            String s = el.getAsString().trim();
            try {
                Float.parseFloat(s);
                return null;
            } catch (NumberFormatException ignored) {
                return s.isEmpty() || s.length() > 256 ? null : s;
            }
        }
    }

    private static ModelCube parseElement(JsonObject elem, int texW, int texH, boolean convertBlockbenchAxes) {
        if (!elem.has("from") || !elem.has("to")) return null;

        JsonArray from = elem.getAsJsonArray("from");
        JsonArray to = elem.getAsJsonArray("to");
        if (from.size() < 3 || to.size() < 3) return null;
        float[] coordinates = {
                from.get(0).getAsFloat(), from.get(1).getAsFloat(), from.get(2).getAsFloat(),
                to.get(0).getAsFloat(), to.get(1).getAsFloat(), to.get(2).getAsFloat()
        };
        for (float coordinate : coordinates) {
            if (!Float.isFinite(coordinate) || Math.abs(coordinate) > 1024.0f) return null;
        }

        ModelCube cube = new ModelCube();
        cube.fromX = coordinates[0];
        cube.fromY = convertBlockbenchAxes ? -coordinates[4] : coordinates[1];
        cube.fromZ = coordinates[2];
        cube.toX = coordinates[3];
        cube.toY = convertBlockbenchAxes ? -coordinates[1] : coordinates[4];
        cube.toZ = coordinates[5];
        cube.textureWidth = texW;
        cube.textureHeight = texH;

        if (elem.has("name")) cube.name = elem.get("name").getAsString();
        if (elem.has("uuid")) cube.uuid = elem.get("uuid").getAsString();

        // Pivot (origin) + rotation of this element
        if (elem.has("origin")) {
            JsonArray origin = elem.getAsJsonArray("origin");
            cube.originX = origin.get(0).getAsFloat();
            cube.originY = convertBlockbenchAxes ? -origin.get(1).getAsFloat() : origin.get(1).getAsFloat();
            cube.originZ = origin.get(2).getAsFloat();
        }
        if (elem.has("rotation")) {
            JsonArray rotation = elem.getAsJsonArray("rotation");
            cube.rotX = (convertBlockbenchAxes ? -1f : 1f) * rotation.get(0).getAsFloat();
            cube.rotY = rotation.get(1).getAsFloat();
            cube.rotZ = (convertBlockbenchAxes ? -1f : 1f) * rotation.get(2).getAsFloat();
        }

        // Box UV or first face UV as fallback for ModelPartBuilder.uv()
        // ModelPartBuilder only supports a single UV origin per cuboid (box UV style)
        if (elem.has("uv_offset")) {
            JsonArray uvOff = elem.getAsJsonArray("uv_offset");
            cube.u = (int) uvOff.get(0).getAsFloat();
            cube.v = (int) uvOff.get(1).getAsFloat();
        } else if (elem.has("faces")) {
            // Try to get UV from north face (common convention)
            JsonObject faces = elem.getAsJsonObject("faces");
            JsonObject face = null;
            if (faces.has("north")) face = faces.getAsJsonObject("north");
            else if (faces.has("up")) face = faces.getAsJsonObject("up");
            else if (faces.entrySet().iterator().hasNext()) {
                face = faces.entrySet().iterator().next().getValue().getAsJsonObject();
            }
            if (face != null && face.has("uv")) {
                JsonArray uv = face.getAsJsonArray("uv");
                // uv is [u1, v1, u2, v2]
                cube.u = (int) Math.min(uv.get(0).getAsFloat(), uv.get(2).getAsFloat());
                cube.v = (int) Math.min(uv.get(1).getAsFloat(), uv.get(3).getAsFloat());
            }
        }

        // Store per-face UV if present (for future advanced renderer)
        if (elem.has("faces")) {
            JsonObject faces = elem.getAsJsonObject("faces");
            cube.northUV = faceUV(faces, "north");
            cube.eastUV  = faceUV(faces, "east");
            cube.southUV = faceUV(faces, "south");
            cube.westUV  = faceUV(faces, "west");
            cube.upUV    = faceUV(faces, "up");
            cube.downUV  = faceUV(faces, "down");
        }

        // Note: origin + rotation of the element itself are ignored in the simple ModelPart path.
        // A more advanced renderer could create child ModelParts with pivot/rotation.
        return cube;
    }

    private static float[] faceUV(JsonObject faces, String name) {
        if (!faces.has(name)) return null;
        JsonObject face = faces.getAsJsonObject(name);
        if (!face.has("uv")) return null;
        JsonArray uv = face.getAsJsonArray("uv");
        return new float[]{
                uv.get(0).getAsFloat(),
                uv.get(1).getAsFloat(),
                uv.get(2).getAsFloat(),
                uv.get(3).getAsFloat()
        };
    }

    /**
     * If the texture is embedded as base64, write it next to the model file
     * so the user can later put it into the mod resources.
     */
    private static void tryExportEmbeddedTexture(String dataUrl, Path modelPath, String id) {
        try {
            int comma = dataUrl.indexOf(',');
            if (comma < 0) return;
            String b64 = dataUrl.substring(comma + 1);
            if (b64.length() > 8 * 1024 * 1024) return;
            byte[] png = Base64.getDecoder().decode(b64);
            if (png.length > 6 * 1024 * 1024) return;
            String safeId = id == null ? "cosmetic" : id.replaceAll("[^a-zA-Z0-9_\\-]", "_");
            if (safeId.isBlank() || safeId.equals(".") || safeId.equals("..")) safeId = "cosmetic";
            Path out = modelPath.toAbsolutePath().normalize().getParent().resolve(safeId + ".png").normalize();
            if (!Files.exists(out) || Files.size(out) != png.length
                    || !java.util.Arrays.equals(Files.readAllBytes(out), png)) {
                Files.write(out, png);
                Npwymetica.LOGGER.info("Exported embedded texture to {}", out);
            }
        } catch (Exception e) {
            Npwymetica.LOGGER.warn("Could not export embedded texture for {}", id, e);
        }
    }

    private static float getF(JsonObject obj, String key, float def) {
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
        if ("lodDistance".equals(key)) return Math.max(0.0f, Math.min(512.0f, value));
        return Math.max(-128.0f, Math.min(128.0f, value));
    }
}
