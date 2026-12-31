package com.aeroengines.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HearingTest {
    /** Flies past at the given speed and gives the pitch while it comes and while it goes. */
    private static double[] flyBy(double speed) {
        Hearing hearing = new Hearing();
        double coming = 0, going = 0;
        for (int tick = -60; tick <= 60; tick++) {
            double along = speed * tick / 20;
            hearing.moved(Math.hypot(along, 10));
            if (tick == -20) {
                coming = hearing.doppler();
            } else if (tick == 60) {
                going = hearing.doppler();
            }
        }
        return new double[]{coming, going};
    }

    @Test
    void itComesHigherAndGoesLower() {
        double[] pitch = flyBy(60);
        assertEquals(343 / (343 - 60.0), pitch[0], 0.02);
        assertEquals(343 / (343 + 60.0), pitch[1], 0.02);
    }

    @Test
    void standingItIsAsItIs() {
        Hearing hearing = new Hearing();
        for (int i = 0; i < 50; i++) {
            hearing.moved(12);
        }
        assertEquals(1, hearing.doppler(), 1e-9);
    }

    @Test
    void aJumpIsNoSpeed() {
        Hearing hearing = new Hearing();
        hearing.moved(10);
        hearing.moved(900);
        assertEquals(1, hearing.doppler(), 1e-9);
        hearing.moved(900);
        assertEquals(1, hearing.doppler(), 1e-9);
    }

    @Test
    void neverAbsurd() {
        for (double speed : new double[]{100, 200, 245}) {
            double[] pitch = flyBy(speed);
            assertTrue(pitch[0] > 1 && pitch[0] <= 2.51 && pitch[1] < 1 && pitch[1] > 0.5, speed + ": " + pitch[0] + ", " + pitch[1]);
        }
    }

    @Test
    void farAndBehindWallsItIsDull() {
        assertTrue(Hearing.high(0, 0) == 1);
        assertTrue(Hearing.high(100, 0) < 0.35 && Hearing.high(100, 0) > 0.15);
        assertTrue(Hearing.high(5, 2) < 0.2);
        assertTrue(Hearing.high(5000, 4) >= 0.01);
        assertTrue(Hearing.through(0) == 1 && Hearing.through(2) < 0.6 && Hearing.through(4) > 0.3);
    }

    @Test
    void theWhineGoesAheadAndTheRoarBehind() {
        assertTrue(Hearing.facing("turbofan_whine", 1) > 1.9 * Hearing.facing("turbofan_whine", -1));
        assertTrue(Hearing.facing("turbofan_roar", -1) > 1.4 * Hearing.facing("turbofan_roar", 1));
        assertEquals(1, Hearing.facing("radial_idle", -1));
        for (String sound : new String[]{"turbofan_whine", "turbofan_roar", "radial_idle"}) {
            assertTrue(Hearing.facing(sound, 1) <= 1 && Hearing.facing(sound, -1) <= 1);
        }
    }
}
