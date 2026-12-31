package com.aeroengines.client;

import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Looks at the engine on the table's screen: without perspective, as a drawing does. In what it sees, x is to the right,
 * y up and z towards whoever looks. It glides to where it is told to go, and jumps when it is moved by hand.
 */
final class TableCamera {
    private static final float STEEP = 1.45f;
    /** From the front left and a little from above, the front of the engine to the right. */
    private static final float YAW = (float) Math.toRadians(-115), PITCH = (float) Math.toRadians(18);

    /** Ways to look at something that sticks out: how far round it and how far above it, from straight on. The best comes first. */
    static final float[][] ASIDE = {{0.35f, 0.2f}, {-0.35f, 0.2f}, {0.75f, 0.25f}, {-0.75f, 0.25f}, {0, 0.05f}, {0.35f, 0.7f}, {-0.35f, 0.7f},
        {1.05f, 0.1f}, {-1.05f, 0.1f}, {0.35f, -0.35f}, {-0.35f, -0.35f}};

    /** The same for something that is pushed in: from beside the way that it takes. */
    static final float[][] FROM_THE_SIDE = {{0.9f, 0.25f}, {-0.9f, 0.25f}, {1.15f, 0.3f}, {-1.15f, 0.3f}, {0.9f, -0.2f}, {-0.9f, -0.2f}, {0.35f, 0.75f}, {-0.35f, 0.75f},
        {0, 0.95f}, {0, -0.95f}, {0.6f, -0.9f}, {-0.6f, -0.9f}, {0.3f, -1.15f}, {0.3f, 1.15f}};

    /** Where it is, and where it is going: turn [rad], pixels per block, and the point in the middle. */
    private final float[] now = {YAW, PITCH, 60, 0.5f, 0.5f, 0.5f}, to = now.clone();

    /** Pixels per block at which this box fits, however it is turned. */
    static float fit(float[] box, int width, int height) {
        float x = box[3] - box[0], y = box[4] - box[1], z = box[5] - box[2];
        return 0.92f * Math.min(width / (float) Math.sqrt(x * x + z * z), height / Math.min((float) Math.sqrt(x * x + y * y + z * z), 1.35f * Math.max(y, x) + 0.35f * z));
    }

    /** All of the engine, above a strip of this height that is taken by something else. */
    void whole(float[] box, int width, int height, int strip, boolean atOnce) {
        to[0] = YAW;
        to[1] = PITCH;
        // as large as it can be from here
        float x = box[3] - box[0], y = box[4] - box[1], z = box[5] - box[2], sin = Math.abs(Mth.sin(YAW)), cos = Math.abs(Mth.cos(YAW));
        to[2] = 0.88f * Math.min(width / (cos * x + sin * z), (height - strip) / (Mth.cos(PITCH) * y + Mth.sin(PITCH) * (sin * x + cos * z)));
        centre(box);
        Vector3f down = rotation(YAW, PITCH).conjugate().transform(new Vector3f(0, -strip / 2f / to[2], 0));
        to[3] += down.x;
        to[4] += down.y;
        to[5] += down.z;
        if (atOnce) {
            System.arraycopy(to, 0, now, 0, now.length);
        }
    }

    private void centre(float[] box) {
        for (int k = 0; k < 3; k++) {
            to[3 + k] = (box[k] + box[k + 3]) / 2;
        }
    }

    /** Turn and tilt for looking at the side that this direction points to, in one of the ways above. */
    float[] way(float nx, float ny, float nz, float[] aside) {
        float level = (float) Math.sqrt(nx * nx + nz * nz);
        return new float[]{(level > 0.05f ? (float) Mth.atan2(-nx, nz) : now[0]) + aside[0], Mth.clamp((float) Mth.atan2(ny, level) + aside[1], -STEEP, STEEP)};
    }

    static Vector3f towardsEye(float[] way) {
        return rotation(way[0], way[1]).conjugate().transform(new Vector3f(0, 0, 1));
    }

    /** One that stands still and looks this way, with this box in the middle. */
    static TableCamera still(float[] way, float[] box, float zoom) {
        TableCamera camera = new TableCamera();
        camera.to[0] = way[0];
        camera.to[1] = way[1];
        camera.to[2] = zoom;
        camera.centre(box);
        System.arraycopy(camera.to, 0, camera.now, 0, camera.now.length);
        return camera;
    }

    /** Goes to where another one is. */
    void follow(TableCamera other) {
        System.arraycopy(other.now, 0, to, 0, to.length);
        to[0] = now[0] + Mth.wrapDegrees((to[0] - now[0]) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD; // the short way round
    }

    void turn(double dx, double dy) {
        to[0] = now[0] += (float) dx * 0.012f;
        to[1] = now[1] = Mth.clamp(now[1] + (float) dy * 0.012f, -STEEP, STEEP);
    }

    void pan(double dx, double dy) {
        Vector3f by = back(new Vector3f((float) -dx / now[2], (float) dy / now[2], 0));
        to[3] = now[3] += by.x;
        to[4] = now[4] += by.y;
        to[5] = now[5] += by.z;
    }

    /** Zooms so that what is under the mouse, this far from the middle, stays there. */
    void zoom(double notches, double x, double y) {
        float before = now[2];
        now[2] = to[2] = Mth.clamp(before * (float) Math.pow(1.18, notches), 12, 1600);
        Vector3f by = back(new Vector3f((float) x * (1 / before - 1 / now[2]), (float) -y * (1 / before - 1 / now[2]), 0));
        to[3] = now[3] += by.x;
        to[4] = now[4] += by.y;
        to[5] = now[5] += by.z;
    }

    void glide(float seconds) {
        float part = 1 - (float) Math.exp(-seconds * 9);
        for (int i = 0; i < now.length; i++) {
            now[i] = i == 2 ? now[i] * (float) Math.pow(to[i] / now[i], part) : now[i] + (to[i] - now[i]) * part;
        }
    }

    // ------------------------------------------------------------------ geometry

    float zoom() {
        return now[2];
    }

    Quaternionf rotation() {
        return rotation(now[0], now[1]);
    }

    private static Quaternionf rotation(float yaw, float pitch) {
        return new Quaternionf().rotateX(pitch).rotateY(yaw);
    }

    float centre(int axis) {
        return now[3 + axis];
    }

    /** Where a point of the model is seen: pixels right of and below the middle, and pixels nearer to the eye. */
    Vector3f see(float x, float y, float z) {
        Vector3f v = rotation().transform(new Vector3f(x - now[3], y - now[4], z - now[5])).mul(now[2]);
        v.y = -v.y;
        return v;
    }

    /** Whether a side of the model looking this way is seen: 1 for straight on, below 0 from behind. */
    float facing(float nx, float ny, float nz) {
        return rotation().transform(new Vector3f(nx, ny, nz)).z;
    }

    private Vector3f back(Vector3f seen) {
        return rotation().conjugate().transform(seen);
    }

    /** The point of the model in the plane of the middle that is seen at these pixels right of and below it. */
    Vector3f under(double x, double y) {
        return back(new Vector3f((float) x / now[2], (float) -y / now[2], 0)).add(now[3], now[4], now[5]);
    }

    Vector3f towardsEye() {
        return back(new Vector3f(0, 0, 1));
    }
}
