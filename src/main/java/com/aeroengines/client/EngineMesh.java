package com.aeroengines.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * A model laid out for the block entity renderers, which send it to the graphics card anew in every frame. Nothing shades
 * what they draw, so each corner is shaded here, by where it looks once the pose has turned it. Faces turned away from
 * the camera, about half of them, are left out.
 */
final class EngineMesh {
    /** Floats per corner: position, normal, texture. */
    private static final int STRIDE = 8;
    private static final int CORNERS = 4;

    private final int quads;
    private final float[] corners;
    private final int[] colours;
    /** Where each face looks, and how far its plane is from the origin of the model. */
    private final float[] planes;

    /** @param corners for each corner, four to a face, its position, normal and place in the texture */
    EngineMesh(float[] corners, int[] colours) {
        this.corners = corners;
        this.colours = colours;
        quads = colours.length / CORNERS;
        planes = new float[quads * 4];
        for (int q = 0; q < quads; q++) {
            plane(q);
        }
    }

    static EngineMesh of(List<BakedQuad> from) {
        int quads = from.size();
        float[] corners = new float[quads * CORNERS * STRIDE];
        int[] colours = new int[quads * CORNERS];
        Vector3f n = new Vector3f();
        for (int q = 0; q < quads; q++) {
            BakedQuad quad = from.get(q);
            int[] data = quad.getVertices();
            for (int i = 0; i < CORNERS; i++) {
                int in = i * EngineModel.STRIDE, out = (q * CORNERS + i) * STRIDE;
                for (int k = 0; k < 3; k++) {
                    corners[out + k] = Float.intBitsToFloat(data[in + k]);
                }
                EngineModel.normal(data[in + EngineModel.NORMAL], quad.getDirection(), n);
                corners[out + 3] = n.x;
                corners[out + 4] = n.y;
                corners[out + 5] = n.z;
                corners[out + 6] = Float.intBitsToFloat(data[in + EngineModel.U]);
                corners[out + 7] = Float.intBitsToFloat(data[in + EngineModel.V]);
                colours[q * CORNERS + i] = data[in + EngineModel.COLOUR];
            }
        }
        return new EngineMesh(corners, colours);
    }

    /** The plane through the middle of a face. The diagonals give its direction for triangles (two corners in one) too. */
    private void plane(int q) {
        int a = q * CORNERS * STRIDE, b = a + STRIDE, c = b + STRIDE, d = c + STRIDE;
        Vector3f n = new Vector3f(corners[c] - corners[a], corners[c + 1] - corners[a + 1], corners[c + 2] - corners[a + 2])
            .cross(corners[d] - corners[b], corners[d + 1] - corners[b + 1], corners[d + 2] - corners[b + 2]);
        if (n.lengthSquared() < 1e-14f) {
            planes[q * 4 + 3] = -1e9f; // no plane to speak of: always drawn
            return;
        }
        n.normalize();
        float least = Float.MAX_VALUE;
        for (int i = a; i <= d; i += STRIDE) {
            least = Math.min(least, n.x * corners[i] + n.y * corners[i + 1] + n.z * corners[i + 2]);
        }
        planes[q * 4] = n.x;
        planes[q * 4 + 1] = n.y;
        planes[q * 4 + 2] = n.z;
        planes[q * 4 + 3] = least;
    }

    int quads() {
        return quads;
    }

    /** Grows the box {x0, y0, z0, x1, y1, z1} to hold these faces. */
    void bounds(int from, int to, float[] box) {
        for (int c = from * CORNERS * STRIDE; c < to * CORNERS * STRIDE; c += STRIDE) {
            for (int k = 0; k < 3; k++) {
                box[k] = Math.min(box[k], corners[c + k]);
                box[k + 3] = Math.max(box[k + 3], corners[c + k]);
            }
        }
    }

    /** @param inWorld drawn for the player's own camera, which is then the origin of the pose */
    void draw(PoseStack.Pose pose, VertexConsumer out, int light, boolean inWorld) {
        draw(pose, out, light, inWorld, 0, quads, 255, MaterialLook.PLAIN);
    }

    /**
     * Draws the faces from one to before another, in the order of the model.
     *
     * @param tint what to multiply red, green and blue by; above 1 is brighter
     */
    void draw(PoseStack.Pose pose, VertexConsumer out, int light, boolean inWorld, int from, int to, int alpha, float[] tint) {
        draw(pose, out, light, inWorld, null, from, to, alpha, tint);
    }

    /** @param order which faces those are that "from" and "to" count; null for the order of the model */
    void draw(PoseStack.Pose pose, VertexConsumer out, int light, boolean inWorld, int @Nullable [] order, int from, int to, int alpha, float[] tint) {
        Matrix4f at = pose.pose();
        Matrix3f turn = pose.normal();
        float scale = 1 / (float) Math.sqrt(turn.m00() * turn.m00() + turn.m01() * turn.m01() + turn.m02() * turn.m02());
        // a flat projection (a picture in a book, a shadow map) has no camera point to look from
        boolean cull = inWorld && RenderSystem.getProjectionMatrix().m33() == 0;
        Vector3f eye = cull ? at.invert(new Matrix4f()).transformPosition(new Vector3f()) : new Vector3f();
        // bent faces: their two triangles do not look quite the same way
        float slack = 0.02f * (1 + eye.length());
        for (int k = from; k < to; k++) {
            int q = order == null ? k : order[k], p = q * 4;
            if (cull && planes[p] * eye.x + planes[p + 1] * eye.y + planes[p + 2] * eye.z < planes[p + 3] - slack) {
                continue;
            }
            for (int i = q * CORNERS, end = i + CORNERS; i < end; i++) {
                int c = i * STRIDE;
                float x = corners[c], y = corners[c + 1], z = corners[c + 2];
                float a = corners[c + 3], b = corners[c + 4], d = corners[c + 5];
                float nx = (turn.m00() * a + turn.m10() * b + turn.m20() * d) * scale;
                float ny = (turn.m01() * a + turn.m11() * b + turn.m21() * d) * scale;
                float nz = (turn.m02() * a + turn.m12() * b + turn.m22() * d) * scale;
                int abgr = colours[i];
                float bright = EngineModel.brightness(nx, ny, nz);
                int red = shade(abgr & 255, bright * tint[0]), green = shade(abgr >> 8 & 255, bright * tint[1]), blue = shade(abgr >> 16 & 255, bright * tint[2]);
                out.addVertex(at.m00() * x + at.m10() * y + at.m20() * z + at.m30(),
                    at.m01() * x + at.m11() * y + at.m21() * z + at.m31(),
                    at.m02() * x + at.m12() * y + at.m22() * z + at.m32(),
                    alpha << 24 | red << 16 | green << 8 | blue,
                    corners[c + 6], corners[c + 7], OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
            }
        }
    }

    /**
     * Only the light these faces give off, a hair in front of them. For {@link GlowRenderType#HOT}.
     *
     * @param heat  for each corner, see {@link #heat}
     * @param light for each heat, from 0 to 1 in even steps
     */
    void glow(PoseStack.Pose pose, VertexConsumer out, float[] heat, int[] light) {
        Matrix4f at = pose.pose();
        int most = light.length - 1;
        for (int q = 0; q < quads * CORNERS; q += CORNERS) {
            if (light[(int) (heat[q] * most)] == 0 && light[(int) (heat[q + 2] * most)] == 0) {
                continue;
            }
            for (int i = q; i < q + CORNERS; i++) {
                int c = i * STRIDE;
                float x = corners[c] + 0.0015f * corners[c + 3], y = corners[c + 1] + 0.0015f * corners[c + 4], z = corners[c + 2] + 0.0015f * corners[c + 5];
                out.addVertex(at, x, y, z).setColor(light[(int) (heat[i] * most + 0.5f)]);
            }
        }
    }

    interface Heat {
        double at(float x, float y, float z);
    }

    /** How hot each corner is, between the air (0) and the gas (1). */
    float[] heat(Heat heat) {
        float[] all = new float[quads * CORNERS];
        for (int i = 0; i < all.length; i++) {
            all[i] = (float) Math.max(0, Math.min(1, heat.at(corners[i * STRIDE], corners[i * STRIDE + 1], corners[i * STRIDE + 2])));
        }
        return all;
    }

    private static int shade(int colour, float by) {
        return Math.min(255, (int) (colour * by + 0.5f));
    }

    /** These faces, sorted round the shaft, or along it if they lie beside it. */
    int[] sorted(int from, int to, boolean round) {
        return IntStream.range(from, to).boxed().sorted(Comparator.comparingDouble(q -> {
            float x = 0, y = 0, z = 0;
            for (int i = 0; i < CORNERS; i++) {
                int c = (q * CORNERS + i) * STRIDE;
                x += corners[c] / CORNERS - 0.5f / CORNERS;
                y += corners[c + 1] / CORNERS - 0.5f / CORNERS;
                z += corners[c + 2] / CORNERS;
            }
            return round ? Math.atan2(x, y) : z;
        })).mapToInt(q -> q).toArray();
    }

    /** Widens {least, most} by how far these faces reach in a direction. */
    void reach(int from, int to, Vector3f way, float[] range) {
        for (int c = from * CORNERS * STRIDE; c < to * CORNERS * STRIDE; c += STRIDE) {
            float at = corners[c] * way.x + corners[c + 1] * way.y + corners[c + 2] * way.z;
            range[0] = Math.min(range[0], at);
            range[1] = Math.max(range[1], at);
        }
    }

    /** Whether a line, through the point p in the direction d, goes through this box: x0, y0, z0, x1, y1, z1. */
    static boolean meets(Vector3f p, Vector3f d, float[] box) {
        float from = Float.NEGATIVE_INFINITY, to = Float.POSITIVE_INFINITY;
        for (int k = 0; k < 3; k++) {
            float at = p.get(k), by = d.get(k), a = box[k] - 0.002f - at, b = box[k + 3] + 0.002f - at;
            if (Math.abs(by) < 1e-6f) {
                if (a > 0 || b < 0) {
                    return false;
                }
                continue;
            }
            from = Math.max(from, Math.min(a / by, b / by));
            to = Math.min(to, Math.max(a / by, b / by));
        }
        return from <= to;
    }

    /**
     * How far along a line, from its point p in the direction d, the last of these faces that it goes through is;
     * negative infinity if there is none.
     */
    float pick(Vector3f p, Vector3f d, int from, int to) {
        float best = Float.NEGATIVE_INFINITY;
        for (int q = from; q < to; q++) {
            int a = q * CORNERS * STRIDE;
            best = Math.max(best, Math.max(pick(p, d, a, a + STRIDE, a + 2 * STRIDE), pick(p, d, a, a + 2 * STRIDE, a + 3 * STRIDE)));
        }
        return best;
    }

    private float pick(Vector3f p, Vector3f d, int a, int b, int c) {
        float ux = corners[b] - corners[a], uy = corners[b + 1] - corners[a + 1], uz = corners[b + 2] - corners[a + 2];
        float vx = corners[c] - corners[a], vy = corners[c + 1] - corners[a + 1], vz = corners[c + 2] - corners[a + 2];
        float hx = d.y * vz - d.z * vy, hy = d.z * vx - d.x * vz, hz = d.x * vy - d.y * vx;
        float det = ux * hx + uy * hy + uz * hz;
        if (Math.abs(det) < 1e-12f) {
            return Float.NEGATIVE_INFINITY;
        }
        float sx = p.x - corners[a], sy = p.y - corners[a + 1], sz = p.z - corners[a + 2];
        float s = (sx * hx + sy * hy + sz * hz) / det;
        float qx = sy * uz - sz * uy, qy = sz * ux - sx * uz, qz = sx * uy - sy * ux;
        float t = (d.x * qx + d.y * qy + d.z * qz) / det;
        return s < 0 || t < 0 || s + t > 1 ? Float.NEGATIVE_INFINITY : (vx * qx + vy * qy + vz * qz) / det;
    }
}
