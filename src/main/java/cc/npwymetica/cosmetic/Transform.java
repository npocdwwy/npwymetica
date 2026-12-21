package cc.npwymetica.cosmetic;

public class Transform {
    public float offsetX = 0;
    public float offsetY = 0;
    public float offsetZ = 0;
    public float rotX = 0;   // degrees
    public float rotY = 0;
    public float rotZ = 0;
    public float scaleX = 1;
    public float scaleY = 1;
    public float scaleZ = 1;

    public Transform() {}

    public Transform(float ox, float oy, float oz,
                     float rx, float ry, float rz,
                     float sx, float sy, float sz) {
        this.offsetX = ox;
        this.offsetY = oy;
        this.offsetZ = oz;
        this.rotX = rx;
        this.rotY = ry;
        this.rotZ = rz;
        this.scaleX = sx;
        this.scaleY = sy;
        this.scaleZ = sz;
    }

    public Transform copy() {
        return new Transform(offsetX, offsetY, offsetZ, rotX, rotY, rotZ, scaleX, scaleY, scaleZ);
    }

    public void applyTo(Transform other) {
        other.offsetX = this.offsetX;
        other.offsetY = this.offsetY;
        other.offsetZ = this.offsetZ;
        other.rotX = this.rotX;
        other.rotY = this.rotY;
        other.rotZ = this.rotZ;
        other.scaleX = this.scaleX;
        other.scaleY = this.scaleY;
        other.scaleZ = this.scaleZ;
    }
}
