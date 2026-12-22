package cc.npwymetica.cosmetic;

import cc.npwymetica.cosmetic.animation.AnimClip;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;

import java.util.HashMap;
import java.util.Map;

/** Builds a real parent/child ModelPart tree from Blockbench outliner groups. */
public final class CosmeticModelBuilder {
    private CosmeticModelBuilder() {}

    public static String sanitizeName(String raw, int index) {
        String name = raw != null ? raw : "node_" + index;
        name = name.replaceAll("[^a-zA-Z0-9_\\-]", "_");
        return name.isEmpty() ? "node_" + index : name;
    }

    private static String partName(ModelCube cube, int index) {
        String raw = cube.uuid != null ? cube.uuid : cube.name;
        return sanitizeName(raw, index) + "_" + index;
    }

    private static String bonePartName(ModelBone bone, int index) {
        return sanitizeName(bone.uuid != null ? bone.uuid : bone.name, index) + "_bone";
    }

    public static ModelPart build(Cosmetic cosmetic) {
        if (cosmetic.cubes == null || cosmetic.cubes.isEmpty()) {
            return TexturedModelData.of(new ModelData(), 64, 64).createModel();
        }
        int texW = 64, texH = 64;
        for (ModelCube cube : cosmetic.cubes) {
            if (cube.textureWidth > 0 && cube.textureHeight > 0) {
                texW = cube.textureWidth; texH = cube.textureHeight; break;
            }
        }

        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        Map<String, ModelPartData> boneData = new HashMap<>();
        Map<String, ModelBone> boneById = new HashMap<>();
        Map<String, Integer> boneIndices = new HashMap<>();
        if (cosmetic.bones != null) {
            for (int i = 0; i < cosmetic.bones.size(); i++) {
                ModelBone bone = cosmetic.bones.get(i);
                if (bone.uuid != null) {
                    boneById.put(bone.uuid, bone);
                    boneIndices.put(bone.uuid, i);
                }
            }
            // Outliner is normally parent-first. Repeated passes also tolerate reordered data.
            int remaining = boneById.size();
            for (int pass = 0; pass <= boneById.size() && remaining > 0; pass++) {
                for (ModelBone bone : cosmetic.bones) {
                    if (bone.uuid == null || boneData.containsKey(bone.uuid)) continue;
                    ModelPartData parent = bone.parentUuid == null ? root : boneData.get(bone.parentUuid);
                    if (parent == null) continue;
                    ModelBone parentBone = bone.parentUuid == null ? null : boneById.get(bone.parentUuid);
                    float px = bone.originX - (parentBone == null ? 0 : parentBone.originX);
                    float py = bone.originY - (parentBone == null ? 0 : parentBone.originY);
                    float pz = bone.originZ - (parentBone == null ? 0 : parentBone.originZ);
                    ModelPartData part = parent.addChild(bonePartName(bone, boneIndices.get(bone.uuid)),
                            ModelPartBuilder.create(),
                            ModelTransform.of(px, py, pz,
                                    (float)Math.toRadians(bone.rotX),
                                    (float)Math.toRadians(bone.rotY),
                                    (float)Math.toRadians(bone.rotZ)));
                    boneData.put(bone.uuid, part);
                    remaining--;
                }
            }
        }

        for (int i = 0; i < cosmetic.cubes.size(); i++) {
            ModelCube cube = cosmetic.cubes.get(i);
            float sx = cube.toX - cube.fromX, sy = cube.toY - cube.fromY, sz = cube.toZ - cube.fromZ;
            if (sx <= 0 || sy <= 0 || sz <= 0) continue;
            ModelBone parentBone = cube.parentUuid == null ? null : boneById.get(cube.parentUuid);
            ModelPartData parent = cube.parentUuid == null ? root : boneData.get(cube.parentUuid);
            if (parent == null) parent = root;
            float ox = parentBone == null ? 0 : parentBone.originX;
            float oy = parentBone == null ? 0 : parentBone.originY;
            float oz = parentBone == null ? 0 : parentBone.originZ;
            float pivotX = cube.originX - ox, pivotY = cube.originY - oy, pivotZ = cube.originZ - oz;
            ModelPartBuilder builder = ModelPartBuilder.create().uv(cube.u, cube.v)
                    .cuboid(cube.fromX - cube.originX, cube.fromY - cube.originY,
                            cube.fromZ - cube.originZ, sx, sy, sz, new Dilation(0));
            parent.addChild(partName(cube, i), builder,
                    ModelTransform.of(pivotX, pivotY, pivotZ,
                            (float)Math.toRadians(cube.rotX),
                            (float)Math.toRadians(cube.rotY),
                            (float)Math.toRadians(cube.rotZ)));
        }
        return TexturedModelData.of(data, texW, texH).createModel();
    }

    public static ModelPart getOrBuild(Cosmetic cosmetic) {
        if (cosmetic.modelPart == null) cosmetic.modelPart = build(cosmetic);
        return cosmetic.modelPart;
    }

    private static ModelPart child(ModelPart parent, String name) {
        if (parent == null) return null;
        try { return parent.getChild(name); } catch (RuntimeException ignored) { return null; }
    }

    public static Map<ModelPart, float[]> applyBoneAnimation(ModelPart root, Cosmetic cosmetic,
                                                               AnimClip clip, float timeSeconds) {
        Map<ModelPart, float[]> backup = new HashMap<>();
        if (clip == null || root == null) return backup;
        Map<String, AnimClip.Sample> samples = clip.sampleAll(timeSeconds);
        Map<String, ModelPart> resolvedBones = new HashMap<>();
        if (cosmetic.bones != null) {
            // Resolve the hierarchy once per render instead of rebuilding it for
            // every bone and cube (which becomes quadratic for large models).
            int remaining = cosmetic.bones.size();
            for (int pass = 0; pass <= cosmetic.bones.size() && remaining > 0; pass++) {
                for (int i = 0; i < cosmetic.bones.size(); i++) {
                    ModelBone bone = cosmetic.bones.get(i);
                    if (bone.uuid == null || resolvedBones.containsKey(bone.uuid)) continue;
                    ModelPart parent = bone.parentUuid == null ? root : resolvedBones.get(bone.parentUuid);
                    if (parent == null) continue;
                    ModelPart part = child(parent, bonePartName(bone, i));
                    if (part != null) {
                        resolvedBones.put(bone.uuid, part);
                        remaining--;
                    }
                }
            }
            for (ModelBone bone : cosmetic.bones) {
                if (bone.uuid == null) continue;
                AnimClip.Sample sample = samples.get(bone.uuid);
                if (sample == null && bone.name != null) sample = samples.get(bone.name);
                applySample(resolvedBones.get(bone.uuid), sample, backup);
            }
        }
        for (int i = 0; i < cosmetic.cubes.size(); i++) {
            ModelCube cube = cosmetic.cubes.get(i);
            ModelPart parent = cube.parentUuid == null ? root : resolvedBones.get(cube.parentUuid);
            if (parent == null) parent = root;
            ModelPart part = child(parent, partName(cube, i));
            AnimClip.Sample sample = cube.uuid == null ? null : samples.get(cube.uuid);
            if (sample == null && cube.name != null) sample = samples.get(cube.name);
            applySample(part, sample, backup);
        }
        return backup;
    }

    private static void applySample(ModelPart part, AnimClip.Sample sample, Map<ModelPart, float[]> backup) {
        if (part == null || sample == null) return;
        backup.put(part, new float[]{part.originX,part.originY,part.originZ,part.pitch,part.yaw,part.roll,
                part.xScale,part.yScale,part.zScale});
        part.originX += sample.position[0] / 16f;
        part.originY += sample.position[1] / 16f;
        part.originZ += sample.position[2] / 16f;
        part.pitch += (float)Math.toRadians(sample.rotation[0]);
        part.yaw += (float)Math.toRadians(sample.rotation[1]);
        part.roll += (float)Math.toRadians(sample.rotation[2]);
        part.xScale *= sample.scale[0]; part.yScale *= sample.scale[1]; part.zScale *= sample.scale[2];
    }

    public static void restoreBoneAnimation(Map<ModelPart, float[]> backup) {
        if (backup == null) return;
        for (var entry : backup.entrySet()) {
            ModelPart part = entry.getKey(); float[] b = entry.getValue();
            part.originX=b[0]; part.originY=b[1]; part.originZ=b[2];
            part.pitch=b[3]; part.yaw=b[4]; part.roll=b[5];
            part.xScale=b[6]; part.yScale=b[7]; part.zScale=b[8];
        }
    }
}
