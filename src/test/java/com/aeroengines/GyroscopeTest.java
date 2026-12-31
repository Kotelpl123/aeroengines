package com.aeroengines;

import static org.junit.jupiter.api.Assertions.*;

import com.aeroengines.sim.Gyroscope;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class GyroscopeTest {
    private static final double STEP = 1 / 40.0;

    /** Turns the body on with so many rotors, each with its share of the spin. */
    private static void step(Matrix3d inverse, Vector3d[] spins, Vector3d turning) {
        Vector3d all = new Vector3d(), impulse = new Vector3d();
        for (Vector3d spin : spins) {
            all.add(spin);
        }
        for (Vector3d spin : spins) {
            impulse.add(Gyroscope.impulse(spin, Gyroscope.halfway(inverse, all, turning, STEP), STEP));
        }
        turning.add(inverse.transform(impulse));
    }

    private static double energy(Matrix3d inertia, Vector3d turning) {
        return turning.dot(inertia.transform(new Vector3d(turning))) / 2;
    }

    @Test
    void energyStaysWhatItWasHoweverLightTheCraft() {
        for (double weight : new double[]{0.001, 0.1, 1, 30, 1000}) {
            Matrix3d inertia = new Matrix3d(1.65, 0.1, 0, 0.1, 5.65, -0.2, 0, -0.2, 4.25).scale(weight), inverse = new Matrix3d(inertia).invert();
            for (int engines : new int[]{1, 4}) {
                Vector3d[] spins = new Vector3d[engines];
                for (int i = 0; i < engines; i++) {
                    spins[i] = new Vector3d(0.3 * i, 1, -12.8 / engines); // they need not all point the same way
                }
                Vector3d turning = new Vector3d(0.25, 0.1, 0.02);
                double before = energy(inertia, turning);
                for (int i = 0; i < 40 * 600; i++) {
                    step(inverse, spins, turning);
                }
                assertEquals(before, energy(inertia, turning), 1e-6 * before, "weight " + weight + ", engines " + engines);
            }
        }
    }

    @Test
    void theRateIsThatOfTheTextbook() {
        // a turn about y with a spin along z: torque is spin x turning, about -x
        Matrix3d inertia = new Matrix3d().scaling(50), inverse = new Matrix3d(inertia).invert();
        Vector3d turning = new Vector3d(0, 0.6, 0);
        step(inverse, new Vector3d[]{new Vector3d(0, 0, 12.8)}, turning);
        assertEquals(-12.8 * 0.6 / 50 * STEP, turning.x, 1e-6);
        assertEquals(0.6, turning.y, 1e-4);
    }

    @Test
    void rotorsThatTurnOppositeWaysCancelOut() {
        Matrix3d inverse = new Matrix3d().scaling(0.2);
        Vector3d turning = new Vector3d(0.1, 0.6, 0.3);
        step(inverse, new Vector3d[]{new Vector3d(0, 0, 12.8), new Vector3d(0, 0, -12.8)}, turning);
        assertEquals(0, turning.distance(0.1, 0.6, 0.3), 1e-12);
    }
}
