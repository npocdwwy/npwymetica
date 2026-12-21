package cc.npwymetica.cosmetic.animation;

import java.util.HashMap;
import java.util.Map;

/**
 * One animation clip from Blockbench (e.g. "idle", "flap").
 * Animators are keyed by bone/group UUID (or name / "root").
 */
public class AnimClip {
    public String name;
    public String uuid;
    public float length = 1f;
    public String loop = "loop";
    /** boneUuid → channels */
    public final Map<String, Map<AnimChannel.Type, AnimChannel>> animators = new HashMap<>();

    public float localTime(float timeSeconds) {
        float t = timeSeconds;
        if (length > 0 && "loop".equalsIgnoreCase(loop)) {
            t = t % length;
            if (t < 0) t += length;
        } else if (length > 0) {
            t = Math.min(t, length);
        }
        return t;
    }

    /** Sample only the explicit root animator. Bone animators must not leak into the root transform. */
    public Sample sample(float timeSeconds) {
        return sampleBone("root", timeSeconds);
    }

    public Sample sampleBone(String boneId, float timeSeconds) {
        float t = localTime(timeSeconds);
        float[] pos = {0, 0, 0};
        float[] rot = {0, 0, 0};
        float[] scale = {1, 1, 1};

        Map<AnimChannel.Type, AnimChannel> channels = null;
        if (boneId != null) {
            channels = animators.get(boneId);
            if (channels == null) {
                // Case-insensitive exact match only; suffix matching can bind the wrong bone.
                for (var e : animators.entrySet()) {
                    if (e.getKey().equalsIgnoreCase(boneId)) {
                        channels = e.getValue();
                        break;
                    }
                }
            }
        }
        if (channels == null && boneId == null) channels = animators.get("root");
        if (channels != null) {
            AnimChannel cPos = channels.get(AnimChannel.Type.POSITION);
            AnimChannel cRot = channels.get(AnimChannel.Type.ROTATION);
            AnimChannel cScl = channels.get(AnimChannel.Type.SCALE);
            if (cPos != null) pos = cPos.sample(t);
            if (cRot != null) rot = cRot.sample(t);
            if (cScl != null) scale = cScl.sample(t);
        }
        return new Sample(pos, rot, scale);
    }

    /** Sample every animator bone at time t. */
    public Map<String, Sample> sampleAll(float timeSeconds) {
        float t = localTime(timeSeconds);
        Map<String, Sample> out = new HashMap<>();
        for (var e : animators.entrySet()) {
            float[] pos = {0, 0, 0};
            float[] rot = {0, 0, 0};
            float[] scale = {1, 1, 1};
            Map<AnimChannel.Type, AnimChannel> channels = e.getValue();
            AnimChannel cPos = channels.get(AnimChannel.Type.POSITION);
            AnimChannel cRot = channels.get(AnimChannel.Type.ROTATION);
            AnimChannel cScl = channels.get(AnimChannel.Type.SCALE);
            if (cPos != null) pos = cPos.sample(t);
            if (cRot != null) rot = cRot.sample(t);
            if (cScl != null) scale = cScl.sample(t);
            out.put(e.getKey(), new Sample(pos, rot, scale));
        }
        return out;
    }

    /** True when at least one animator targets a named bone rather than the model root. */
    public boolean hasBoneTargets() {
        for (String key : animators.keySet()) {
            if (key != null && !key.equalsIgnoreCase("root")) return true;
        }
        return false;
    }

    /** Kept for source compatibility with older callers. */
    public boolean hasMultipleBones() {
        return hasBoneTargets();
    }

    public static class Sample {
        public final float[] position;
        public final float[] rotation;
        public final float[] scale;

        public Sample(float[] position, float[] rotation, float[] scale) {
            this.position = position;
            this.rotation = rotation;
            this.scale = scale;
        }
    }
}
