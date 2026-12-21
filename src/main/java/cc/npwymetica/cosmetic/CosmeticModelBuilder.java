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

/**
 * Builds ModelPart tree from cubes. Child names use sanitized uuid/name
 * so per-bone animation can target them.
 */
public final class CosmeticModelBuilder {

    private CosmeticModelBuilder() {}

    public static String sanitizeName(String raw, int index) {
        String childName = raw != null ? raw : "cube_" + index;
        childName = childName.replaceAll("[^a-zA-Z0-9_\\-]", "_");
        if (childName.isEmpty()) childName = "cube_" + index;
        return childName;
    }

    private static String partName(ModelCube cube, int index) {
        String raw = cube.uuid != null ? cube.uuid : cube.name;
        return sanitizeName(raw, index) + "_" + index;
    }

    public static ModelPart build(Cosmetic cosmetic) {
        if (cosmetic.cubes == null || cosmetic.cubes.isEmpty()) {
            return TexturedModelData.of(new ModelData(), 64, 64).createModel();
        }

        int texW = 64, texH = 64;
        for (ModelCube c : cosmetic.cubes) {
            if (c.textureWidth > 0 && c.textureHeight > 0) {
                texW = c.textureWidth;
                texH = c.textureHeight;
                break;
            }
        }

        ModelData modelData = new ModelData();
        ModelPartData root = modelData.getRoot();

        int index = 0;
        for (ModelCube cube : cosmetic.cubes) {
            int cubeIndex = index++;
            float sizeX = cube.toX - cube.fromX;
            float sizeY = cube.toY - cube.fromY;
            float sizeZ = cube.toZ - cube.fromZ;
            if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) continue;

            float relFromX = cube.fromX - cube.originX;
            float relFromY = cube.fromY - cube.originY;
            float relFromZ = cube.fromZ - cube.originZ;

            ModelPartBuilder builder = ModelPartBuilder.create()
                    .uv(cube.u, cube.v)
                    .cuboid(relFromX, relFromY, relFromZ, sizeX, sizeY, sizeZ, new Dilation(0));

            ModelTransform transform = ModelTransform.of(
                    cube.originX, cube.originY, cube.originZ,
                    (float) Math.toRadians(cube.rotX),
                    (float) Math.toRadians(cube.rotY),
                    (float) Math.toRadians(cube.rotZ)
            );

            String childName = partName(cube, cubeIndex);
            root.addChild(childName, builder, transform);
        }

        return TexturedModelData.of(modelData, texW, texH).createModel();
    }

    public static ModelPart getOrBuild(Cosmetic cosmetic) {
        if (cosmetic.modelPart == null) {
            cosmetic.modelPart = build(cosmetic);
        }
        return cosmetic.modelPart;
    }

    /**
     * Apply per-bone animation samples onto ModelPart children.
     * Rest pose is the baked ModelTransform; we add animation as pitch/yaw/roll + pivot deltas.
     * Returns a map of part → previous state so caller can reset after render.
     */
    public static Map<ModelPart, float[]> applyBoneAnimation(ModelPart root, Cosmetic cosmetic, AnimClip clip, float timeSeconds) {
        Map<ModelPart, float[]> backup = new HashMap<>();
        if (clip == null || root == null) return backup;

        Map<String, AnimClip.Sample> samples = clip.sampleAll(timeSeconds);
        if (samples.isEmpty()) {
            // fallback whole-model root
            return backup;
        }

        // Resolve children via known cube uuid/name (avoids relying on Map visibility)
        int index = 0;
        if (cosmetic != null && cosmetic.cubes != null) {
            for (ModelCube cube : cosmetic.cubes) {
                String childName = partName(cube, index++);
                ModelPart part;
                try {
                    part = root.getChild(childName);
                } catch (Exception e) {
                    continue;
                }
                if (part == null) continue;
                AnimClip.Sample s = findSample(samples, childName, cube);
                if (s == null && cube.uuid != null) s = samples.get(cube.uuid);
                if (s == null && cube.name != null) s = samples.get(cube.name);
                if (s == null) continue;

                backup.put(part, new float[]{
                        part.originX, part.originY, part.originZ,
                        part.pitch, part.yaw, part.roll,
                        part.xScale, part.yScale, part.zScale
                });
                // Blockbench position is in pixels (1/16 block); ModelPart pivot uses the same unit after /16.
                part.originX += s.position[0] / 16f;
                part.originY += s.position[1] / 16f;
                part.originZ += s.position[2] / 16f;
                part.pitch += (float) Math.toRadians(s.rotation[0]);
                part.yaw   += (float) Math.toRadians(s.rotation[1]);
                part.roll  += (float) Math.toRadians(s.rotation[2]);
                part.xScale *= s.scale[0];
                part.yScale *= s.scale[1];
                part.zScale *= s.scale[2];
            }
        }
        return backup;
    }

    public static void restoreBoneAnimation(Map<ModelPart, float[]> backup) {
        if (backup == null) return;
        for (var e : backup.entrySet()) {
            ModelPart part = e.getKey();
            float[] b = e.getValue();
            part.originX = b[0]; part.originY = b[1]; part.originZ = b[2];
            part.pitch = b[3]; part.yaw = b[4]; part.roll = b[5];
            part.xScale = b[6]; part.yScale = b[7]; part.zScale = b[8];
        }
    }

    private static AnimClip.Sample findSample(Map<String, AnimClip.Sample> samples, String childName, ModelCube cube) {
        AnimClip.Sample sample = samples.get(childName);
        if (sample != null) return sample;
        if (cube.uuid != null) {
            sample = samples.get(cube.uuid);
            if (sample != null) return sample;
        }
        if (cube.name != null) return samples.get(cube.name);
        return null;
    }
}
