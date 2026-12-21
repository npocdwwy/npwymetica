package cc.npwymetica.cosmetic.animation;

/**
 * Single keyframe: time (seconds) + 3-component value (x,y,z).
 * Optional Molang-like expressions are evaluated at sample time with anim_time.
 */
public class Keyframe {
    public final float time;
    public final float x, y, z;
    public final String interpolation;
    /** If non-null, evaluated at sample time instead of constant x/y/z. */
    public final String exprX, exprY, exprZ;

    public Keyframe(float time, float x, float y, float z, String interpolation) {
        this(time, x, y, z, interpolation, null, null, null);
    }

    public Keyframe(float time, float x, float y, float z, String interpolation,
                    String exprX, String exprY, String exprZ) {
        this.time = time;
        this.x = x;
        this.y = y;
        this.z = z;
        this.interpolation = interpolation != null ? interpolation : "linear";
        this.exprX = exprX;
        this.exprY = exprY;
        this.exprZ = exprZ;
    }

    public float[] valuesAt(float animTime) {
        float vx = exprX != null ? Molang.eval(exprX, animTime) : x;
        float vy = exprY != null ? Molang.eval(exprY, animTime) : y;
        float vz = exprZ != null ? Molang.eval(exprZ, animTime) : z;
        return new float[]{vx, vy, vz};
    }

    public boolean hasExpr() {
        return exprX != null || exprY != null || exprZ != null;
    }
}
