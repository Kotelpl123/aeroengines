package com.aeroengines.sim;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinkageTest {
    private static double[] v(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    private static LinkageRoute.Held held(double[] at, double[] out) {
        return new LinkageRoute.Held(at, out);
    }

    private static LinkageRoute straight(Linkage kind, double metres) {
        return new LinkageRoute(kind, List.of(held(v(0, 0, 0), v(1, 0, 0)), held(v(metres, 0, 0), v(-1, 0, 0))));
    }

    @Test
    void aRodIsStraightAndAnswersAtOnce() {
        LinkageRoute rod = new LinkageRoute(Linkage.ROD, List.of(held(v(0, 0, 0), v(1, 0, 0)), held(v(1, 2, 2), v(0, 1, 0))));
        assertEquals(2, rod.line.size());
        assertEquals(3, rod.length, 1e-9);
        assertEquals(3, rod.metres());
        assertEquals(0, rod.delay());
    }

    @Test
    void aCableDragsTheLongerAndTheMoreBentItIs() {
        assertEquals(4, straight(Linkage.CABLE, 4).length, 0.02);
        assertEquals(0, straight(Linkage.CABLE, 4).bent, 1e-6);
        assertTrue(straight(Linkage.CABLE, 1).delay() >= 1, "a wire always takes a moment");
        assertTrue(straight(Linkage.CABLE, 20).delay() > straight(Linkage.CABLE, 4).delay());
        LinkageRoute corner = new LinkageRoute(Linkage.CABLE, List.of(held(v(0, 0, 0), v(1, 0, 0)), held(v(2, 0, 0), v(0, 1, 0)), held(v(2, 0, 2), v(0, 0, -1))));
        assertEquals(Math.PI / 2, corner.bent, 1e-6);
        assertTrue(corner.delay() > straight(Linkage.CABLE, corner.length).delay());
        // the longest and most bent one that can be laid is a nuisance, but still works
        assertTrue(0.3 * Linkage.CABLE.reach + 1.2 * Linkage.MOST_BENT < 30);
    }

    /** Whatever somebody clicks on, the line goes through every clip, along its face, and nowhere jumps. */
    @Test
    void itRunsSmoothlyThroughItsClips() {
        List<LinkageRoute.Held> held = new ArrayList<>(List.of(held(v(0, 0, 0), v(0, 1, 0)), held(v(1, 1, 0), v(0, 1, 0)), held(v(1, 1, 0), v(0, 1, 0)),
            held(v(1, 1, 3), v(-1, 0, 0)), held(v(1, 4, 3), v(0, 0, 1)), held(v(3, 4, 3), v(1, 0, 0)), held(v(6, 4, 9), v(0, 1, 0))));
        LinkageRoute route = new LinkageRoute(Linkage.CABLE, held);
        assertEquals(held.size() - 2, route.along.size());
        for (int i = 1; i < held.size() - 1; i++) {
            double[] at = held.get(i).at(), out = held.get(i).out(), way = route.along.get(i - 1);
            assertTrue(route.line.stream().anyMatch(p -> Math.hypot(Math.hypot(p[0] - at[0], p[1] - at[1]), p[2] - at[2]) < 1e-9), "not through clip " + i);
            assertEquals(0, way[0] * out[0] + way[1] * out[1] + way[2] * out[2], 1e-9, "clip " + i);
            assertEquals(1, Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]), 1e-9, "clip " + i);
        }
        for (int i = 1; i < route.line.size(); i++) {
            double[] a = route.line.get(i - 1), b = route.line.get(i);
            double step = Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
            assertTrue(step < 0.4, "a jump of " + step + " m at " + i); // false for NaN, too
        }
        assertArrayEquals(held.getFirst().at(), route.line.getFirst());
        assertArrayEquals(held.getLast().at(), route.line.getLast(), 1e-9);
    }

    /** Beside the gearbox a cable runs straight, until it is clear of it. */
    @Test
    void itLeavesTheGearboxStraight() {
        LinkageRoute.Held box = new LinkageRoute.Held(v(3, 1, 0), v(-1, 0, 0), v(3.4, 1, 0));
        LinkageRoute there = new LinkageRoute(Linkage.CABLE, List.of(held(v(0, 0, 0), v(1, 0, 0)), box)), back = new LinkageRoute(Linkage.CABLE, List.of(box, held(v(0, 0, 0), v(1, 0, 0))));
        assertArrayEquals(box.fixed(), there.line.getLast());
        assertArrayEquals(box.at(), there.line.get(there.line.size() - 2), 1e-9);
        assertArrayEquals(box.fixed(), back.line.getFirst());
        assertEquals(there.length, back.length, 1e-9);
        assertEquals(there.bent, back.bent, 1e-9);
    }

    @Test
    void aFreeMiddleHangsThrough() {
        LinkageRoute wide = straight(Linkage.CABLE, 5);
        double lowest = wide.line.stream().mapToDouble(p -> p[1]).min().orElseThrow();
        assertTrue(lowest < -0.1 && lowest > -0.31, "hangs " + lowest);
        assertTrue(wide.length < 5.1, "it is " + wide.length + " m long");
    }

    /** From a lever on a floor along it and up to a gearbox, nothing of it is in the floor. */
    @Test
    void itLiesOnTheFloor() {
        double floor = 0, lies = 0.022;
        for (double apart : new double[]{0.4, 1.5, 3, 6}) {
            LinkageRoute route = new LinkageRoute(Linkage.CABLE, List.of(held(v(0, 0.125, 0), v(1, 0, 0)), held(v(apart, lies, 0.3), v(0, 1, 0)),
                held(v(2 * apart, lies, 0), v(0, 1, 0)), new LinkageRoute.Held(v(3 * apart, 0.7, 0), v(-1, 0, 0), v(3 * apart + 0.4, 0.7, 0))));
            double lowest = route.line.stream().mapToDouble(p -> p[1]).min().orElseThrow();
            assertTrue(lowest > floor + Linkage.CABLE.radius, "with clips " + apart + " m apart it is " + lowest + " m high");
        }
    }

    @Test
    void piecesOfAMetre() {
        assertEquals(1, straight(Linkage.ROD, 0.3).metres());
        assertEquals(1, straight(Linkage.ROD, 1.04).metres());
        assertEquals(2, straight(Linkage.ROD, 1.2).metres());
        for (Linkage linkage : Linkage.values()) {
            assertEquals(linkage, Linkage.byId(linkage.id));
        }
    }
}
