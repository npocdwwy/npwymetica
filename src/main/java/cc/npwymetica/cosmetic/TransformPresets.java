package cc.npwymetica.cosmetic;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Built-in transform presets for quick positioning.
 */
public final class TransformPresets {

    private TransformPresets() {}

    public static final Map<String, Transform> PRESETS = new LinkedHashMap<>();

    static {
        PRESETS.put("Default", new Transform());
        PRESETS.put("Hat", new Transform(0, -8, 0, 0, 0, 0, 1, 1, 1));
        PRESETS.put("Hat High", new Transform(0, -10, 0, 0, 0, 0, 1, 1, 1));
        PRESETS.put("Wings Back", new Transform(0, 2, 2, 0, 0, 0, 1, 1, 1));
        PRESETS.put("Wings Wide", new Transform(0, 2, 3, 0, 0, 0, 1.15f, 1.15f, 1.15f));
        PRESETS.put("Shoulder L", new Transform(4, 0, 0, 0, 0, 0, 0.85f, 0.85f, 0.85f));
        PRESETS.put("Shoulder R", new Transform(-4, 0, 0, 0, 0, 0, 0.85f, 0.85f, 0.85f));
        PRESETS.put("Cape", new Transform(0, 0, 2, 10, 0, 0, 1, 1, 1));
        PRESETS.put("Scale 0.5", new Transform(0, 0, 0, 0, 0, 0, 0.5f, 0.5f, 0.5f));
        PRESETS.put("Scale 1.5", new Transform(0, 0, 0, 0, 0, 0, 1.5f, 1.5f, 1.5f));
        PRESETS.put("Zero", new Transform(0, 0, 0, 0, 0, 0, 1, 1, 1));
    }

    /** Presets that make sense for a given attach point / type. */
    public static Map<String, Transform> forCosmetic(Cosmetic cos) {
        Map<String, Transform> out = new LinkedHashMap<>();
        out.put("Model Default", cos.defaultTransform.copy());
        out.putAll(PRESETS);
        return out;
    }
}
