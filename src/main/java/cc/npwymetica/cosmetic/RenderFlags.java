package cc.npwymetica.cosmetic;

/**
 * Per-cosmetic / per-equip render options.
 */
public class RenderFlags {
    public boolean glow = false;
    public boolean cull = false;
    public float lodDistance = 48f;
    public boolean lodSimplify = true;

    /** Use translucent render layer (alpha blending). */
    public boolean translucent = false;
    /** Overall alpha 0..1 when translucent. */
    public float alpha = 1f;
    /** Hide in first-person (own player). */
    public boolean hideFirstPerson = true;
    /** Hide when player is invisible / spectator. */
    public boolean hideWhenInvisible = true;

    public RenderFlags() {}

    public RenderFlags copy() {
        RenderFlags f = new RenderFlags();
        f.glow = glow;
        f.cull = cull;
        f.lodDistance = lodDistance;
        f.lodSimplify = lodSimplify;
        f.translucent = translucent;
        f.alpha = alpha;
        f.hideFirstPerson = hideFirstPerson;
        f.hideWhenInvisible = hideWhenInvisible;
        return f;
    }
}
