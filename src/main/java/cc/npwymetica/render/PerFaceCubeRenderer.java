package cc.npwymetica.render;

import cc.npwymetica.cosmetic.ModelCube;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Direction;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws a ModelCube with correct per-face UVs (Blockbench faces[]).
 * Falls back to box-UV style when a face UV is missing.
 *
 * Coordinates are in model pixels; caller must already have applied
 * bone / user / animation transforms (including /16 scale as needed).
 */
public final class PerFaceCubeRenderer {

    private PerFaceCubeRenderer() {}

    /**
     * Render all faces of the cube.
     * @param light packed light
     * @param overlay overlay UV
     * @param alpha 0..1
     * @param lodScale 1 = full detail; &lt;1 shrinks the cube slightly (cheap LOD)
     */
    public static void render(ModelCube cube, MatrixStack matrices, VertexConsumer buffer,
                              int light, int overlay, float alpha, float lodScale) {
        float fx = cube.fromX;
        float fy = cube.fromY;
        float fz = cube.fromZ;
        float tx = cube.toX;
        float ty = cube.toY;
        float tz = cube.toZ;

        // LOD: shrink toward center
        if (lodScale < 0.999f) {
            float cx = (fx + tx) * 0.5f;
            float cy = (fy + ty) * 0.5f;
            float cz = (fz + tz) * 0.5f;
            fx = cx + (fx - cx) * lodScale;
            fy = cy + (fy - cy) * lodScale;
            fz = cz + (fz - cz) * lodScale;
            tx = cx + (tx - cx) * lodScale;
            ty = cy + (ty - cy) * lodScale;
            tz = cz + (tz - cz) * lodScale;
        }

        // Convert model pixels → block units
        fx /= 16f; fy /= 16f; fz /= 16f;
        tx /= 16f; ty /= 16f; tz /= 16f;

        float texW = cube.textureWidth > 0 ? cube.textureWidth : 64;
        float texH = cube.textureHeight > 0 ? cube.textureHeight : 64;

        MatrixStack.Entry entry = matrices.peek();
        Matrix4f pos = entry.getPositionMatrix();
        Matrix3f normal = entry.getNormalMatrix();

        // Pivot/rotation of element: apply relative to origin
        matrices.push();
        if (cube.originX != 0 || cube.originY != 0 || cube.originZ != 0
                || cube.rotX != 0 || cube.rotY != 0 || cube.rotZ != 0) {
            matrices.translate(cube.originX / 16f, cube.originY / 16f, cube.originZ / 16f);
            if (cube.rotZ != 0) matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(cube.rotZ));
            if (cube.rotY != 0) matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(cube.rotY));
            if (cube.rotX != 0) matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(cube.rotX));
            matrices.translate(-cube.originX / 16f, -cube.originY / 16f, -cube.originZ / 16f);
            entry = matrices.peek();
            pos = entry.getPositionMatrix();
            normal = entry.getNormalMatrix();
        }

        // Six faces: north(-Z), south(+Z), east(+X), west(-X), up(+Y), down(-Y)
        emitFace(buffer, pos, normal, light, overlay, alpha,
                fx, fy, tz,  tx, fy, tz,  tx, ty, tz,  fx, ty, tz,
                uv(cube.northUV, cube, Direction.NORTH, texW, texH),
                0, 0, -1);

        emitFace(buffer, pos, normal, light, overlay, alpha,
                tx, fy, fz,  fx, fy, fz,  fx, ty, fz,  tx, ty, fz,
                uv(cube.southUV, cube, Direction.SOUTH, texW, texH),
                0, 0, 1);

        emitFace(buffer, pos, normal, light, overlay, alpha,
                tx, fy, tz,  tx, fy, fz,  tx, ty, fz,  tx, ty, tz,
                uv(cube.eastUV, cube, Direction.EAST, texW, texH),
                1, 0, 0);

        emitFace(buffer, pos, normal, light, overlay, alpha,
                fx, fy, fz,  fx, fy, tz,  fx, ty, tz,  fx, ty, fz,
                uv(cube.westUV, cube, Direction.WEST, texW, texH),
                -1, 0, 0);

        emitFace(buffer, pos, normal, light, overlay, alpha,
                fx, ty, tz,  tx, ty, tz,  tx, ty, fz,  fx, ty, fz,
                uv(cube.upUV, cube, Direction.UP, texW, texH),
                0, 1, 0);

        emitFace(buffer, pos, normal, light, overlay, alpha,
                fx, fy, fz,  tx, fy, fz,  tx, fy, tz,  fx, fy, tz,
                uv(cube.downUV, cube, Direction.DOWN, texW, texH),
                0, -1, 0);

        matrices.pop();
    }


    /**
     * Queue-compatible entry point. The queued command provides an immutable
     * matrix entry, so copy it into a temporary stack before reusing the
     * existing cube tessellation routine.
     */
    public static void render(ModelCube cube, MatrixStack.Entry entry, VertexConsumer buffer,
                              int light, int overlay, float alpha, float lodScale) {
        MatrixStack matrices = new MatrixStack();
        matrices.peek().getPositionMatrix().set(entry.getPositionMatrix());
        matrices.peek().getNormalMatrix().set(entry.getNormalMatrix());
        render(cube, matrices, buffer, light, overlay, alpha, lodScale);
    }

    /** Resolve face UV to normalized [u1,v1,u2,v2]. */
    private static float[] uv(float[] faceUV, ModelCube cube, Direction dir, float texW, float texH) {
        if (faceUV != null && faceUV.length >= 4) {
            return new float[]{
                    faceUV[0] / texW, faceUV[1] / texH,
                    faceUV[2] / texW, faceUV[3] / texH
            };
        }
        // Box-UV fallback from (u,v) origin
        float sizeX = Math.abs(cube.toX - cube.fromX);
        float sizeY = Math.abs(cube.toY - cube.fromY);
        float sizeZ = Math.abs(cube.toZ - cube.fromZ);
        float u0 = cube.u;
        float v0 = cube.v;
        // Simplified box layout approximation
        return switch (dir) {
            case NORTH -> norm(u0 + sizeZ, v0 + sizeZ, u0 + sizeZ + sizeX, v0 + sizeZ + sizeY, texW, texH);
            case SOUTH -> norm(u0 + sizeZ + sizeX + sizeZ, v0 + sizeZ, u0 + sizeZ + sizeX + sizeZ + sizeX, v0 + sizeZ + sizeY, texW, texH);
            case EAST  -> norm(u0 + sizeZ + sizeX, v0 + sizeZ, u0 + sizeZ + sizeX + sizeZ, v0 + sizeZ + sizeY, texW, texH);
            case WEST  -> norm(u0, v0 + sizeZ, u0 + sizeZ, v0 + sizeZ + sizeY, texW, texH);
            case UP    -> norm(u0 + sizeZ, v0, u0 + sizeZ + sizeX, v0 + sizeZ, texW, texH);
            case DOWN  -> norm(u0 + sizeZ + sizeX, v0, u0 + sizeZ + sizeX + sizeX, v0 + sizeZ, texW, texH);
        };
    }

    private static float[] norm(float u1, float v1, float u2, float v2, float tw, float th) {
        return new float[]{u1 / tw, v1 / th, u2 / tw, v2 / th};
    }

    private static void emitFace(VertexConsumer buffer, Matrix4f pos, Matrix3f normalMat,
                                 int light, int overlay, float alpha,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3,
                                 float x4, float y4, float z4,
                                 float[] uv,
                                 float nx, float ny, float nz) {
        // uv: u1,v1,u2,v2  — map corners: BL, BR, TR, TL in face order
        float u1 = uv[0], v1 = uv[1], u2 = uv[2], v2 = uv[3];

        Vector3f n = new Vector3f(nx, ny, nz);
        normalMat.transform(n);
        n.normalize();

        // Order: bottom-left, bottom-right, top-right, top-left
        vert(buffer, pos, light, overlay, alpha, x1, y1, z1, u1, v2, n);
        vert(buffer, pos, light, overlay, alpha, x2, y2, z2, u2, v2, n);
        vert(buffer, pos, light, overlay, alpha, x3, y3, z3, u2, v1, n);
        vert(buffer, pos, light, overlay, alpha, x4, y4, z4, u1, v1, n);
    }

    private static void vert(VertexConsumer buffer, Matrix4f pos, int light, int overlay, float alpha,
                             float x, float y, float z, float u, float v, Vector3f n) {
        buffer.vertex(pos, x, y, z)
                .color(1f, 1f, 1f, alpha)
                .texture(u, v)
                .overlay(overlay)
                .light(light)
                .normal(n.x, n.y, n.z);
    }
}
