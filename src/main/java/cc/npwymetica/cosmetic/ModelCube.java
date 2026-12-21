package cc.npwymetica.cosmetic;

/**
 * Represents a single cube from a simple JSON model or Blockbench export.
 * Coordinates follow Minecraft model space (pixels).
 */
public class ModelCube {
    public float fromX, fromY, fromZ;
    public float toX, toY, toZ;
    public int u, v;                 // UV origin (box-UV style)
    public int textureWidth = 64;
    public int textureHeight = 64;
    public boolean mirror = false;

    // Element pivot / rotation (from Blockbench) – used when building hierarchy
    public float originX = 0, originY = 0, originZ = 0;
    public float rotX = 0, rotY = 0, rotZ = 0; // degrees
    public String name;
    public String uuid;
    public String parentUuid; // for future group hierarchy

    // Optional face UVs (if present from Blockbench) – [u1,v1,u2,v2]
    public float[] northUV;
    public float[] eastUV;
    public float[] southUV;
    public float[] westUV;
    public float[] upUV;
    public float[] downUV;

    public ModelCube() {}

    public ModelCube(float fx, float fy, float fz, float tx, float ty, float tz, int u, int v) {
        this.fromX = fx;
        this.fromY = fy;
        this.fromZ = fz;
        this.toX = tx;
        this.toY = ty;
        this.toZ = tz;
        this.u = u;
        this.v = v;
    }
}
