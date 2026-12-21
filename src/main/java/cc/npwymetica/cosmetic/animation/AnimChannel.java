package cc.npwymetica.cosmetic.animation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class AnimChannel {
    public enum Type { POSITION, ROTATION, SCALE }

    public final Type type;
    public final List<Keyframe> keyframes = new ArrayList<>();

    public AnimChannel(Type type) {
        this.type = type;
    }

    public void sort() {
        keyframes.sort(Comparator.comparingDouble(k -> k.time));
    }

    public float[] sample(float t) {
        if (keyframes.isEmpty()) {
            return type == Type.SCALE ? new float[]{1, 1, 1} : new float[]{0, 0, 0};
        }
        if (keyframes.size() == 1) {
            return keyframes.get(0).valuesAt(t);
        }
        if (t <= keyframes.get(0).time) {
            return keyframes.get(0).valuesAt(t);
        }
        Keyframe last = keyframes.get(keyframes.size() - 1);
        if (t >= last.time) {
            return last.valuesAt(t);
        }

        Keyframe a = keyframes.get(0);
        Keyframe b = keyframes.get(1);
        for (int i = 0; i < keyframes.size() - 1; i++) {
            if (t >= keyframes.get(i).time && t <= keyframes.get(i + 1).time) {
                a = keyframes.get(i);
                b = keyframes.get(i + 1);
                break;
            }
        }

        float span = b.time - a.time;
        float alpha = span <= 0.0001f ? 0f : (t - a.time) / span;

        float[] av = a.valuesAt(t);
        if ("step".equalsIgnoreCase(a.interpolation)) {
            return av;
        }
        float[] bv = b.valuesAt(t);
        return new float[]{
                lerp(av[0], bv[0], alpha),
                lerp(av[1], bv[1], alpha),
                lerp(av[2], bv[2], alpha)
        };
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
