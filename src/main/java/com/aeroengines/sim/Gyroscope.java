package com.aeroengines.sim;

import org.joml.Matrix3d;
import org.joml.Matrix3dc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * What a body with fast rotors in it does when it is turned. The rotors push at right angles to the turn, so they may pass a
 * movement round but never add to it. Working with the turn at the beginning of each step would add a little every time, and a
 * light craft would shake itself to pieces; with the turn halfway through the step the energy stays exactly what it was.
 */
public final class Gyroscope {
    private Gyroscope() {
    }

    /**
     * How fast the body turns halfway through a step. All in the body's own axes.
     *
     * @param inverseInertia of the body
     * @param spin           angular momentum of all its rotors together
     * @param turning        angular velocity at the beginning of the step [rad/s]
     */
    public static Vector3d halfway(Matrix3dc inverseInertia, Vector3dc spin, Vector3dc turning, double step) {
        // spin × (what follows), column by column
        Matrix3d cross = new Matrix3d(0, spin.z(), -spin.y(), -spin.z(), 0, spin.x(), spin.y(), -spin.x(), 0);
        Matrix3d change = new Matrix3d(inverseInertia).mul(cross).scale(-step / 2);
        change.m00(change.m00() + 1).m11(change.m11() + 1).m22(change.m22() + 1);
        return change.invert().transform(new Vector3d(turning));
    }

    /** What one rotor gives the body in this step [angular momentum]. */
    public static Vector3d impulse(Vector3dc spin, Vector3dc halfway, double step) {
        return spin.cross(halfway, new Vector3d()).mul(step);
    }
}
