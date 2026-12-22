package cc.npwymetica.cosmetic;

import cc.npwymetica.cosmetic.animation.AnimClip;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public class Cosmetic {
    public String id;
    public String name;
    public CosmeticType type = CosmeticType.OTHER;
    public AttachPoint attachPoint = AttachPoint.HEAD;
    public Transform defaultTransform = new Transform();
    public List<ModelCube> cubes = new ArrayList<>();
    /** Blockbench group hierarchy, in parent-before-child order. */
    public List<ModelBone> bones = new ArrayList<>();
    public Identifier texture;
    /** Optional emissive/glow map (fullbright second pass). */
    public Identifier emissiveTexture;
    public boolean isBlockbench = false;

    /** Animations loaded from Blockbench. */
    public List<AnimClip> animations = new ArrayList<>();
    public String defaultAnimation;

    /** Default render options from model meta. */
    public RenderFlags renderFlags = new RenderFlags();

    /** True if any cube has explicit per-face UVs (use custom renderer). */
    public boolean hasPerFaceUV = false;

    // Runtime ModelPart (built later, box-UV path)
    public transient net.minecraft.client.model.ModelPart modelPart;

    public Cosmetic() {}

    public Cosmetic(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getDisplayName() {
        return name != null ? name : id;
    }

    public AnimClip getAnimation(String name) {
        if (name == null) {
            return animations.isEmpty() ? null : animations.get(0);
        }
        for (AnimClip clip : animations) {
            if (name.equalsIgnoreCase(clip.name)) return clip;
        }
        return animations.isEmpty() ? null : animations.get(0);
    }

    public void recomputePerFaceFlag() {
        hasPerFaceUV = false;
        if (cubes == null) return;
        for (ModelCube c : cubes) {
            if (c.northUV != null || c.eastUV != null || c.southUV != null
                    || c.westUV != null || c.upUV != null || c.downUV != null) {
                hasPerFaceUV = true;
                return;
            }
        }
    }
}
