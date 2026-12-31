package com.aeroengines.sim;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExhaustTest {
    static List<EngineSpec> withPipes() {
        return EngineSpec.ALL.stream().filter(EngineSpec::hasExhaustPipes).toList();
    }

    @Test
    void onlyEnginesWithAnExhaustToJoinHavePipes() {
        assertEquals(10, withPipes().size());
        for (EngineSpec spec : EngineSpec.ALL) {
            boolean turnsAShaft = spec.family == EngineSpec.Family.PISTON || spec.family == EngineSpec.Family.TURBOSHAFT;
            assertEquals(turnsAShaft, spec.hasExhaustPipes(), spec.id);
            assertEquals(turnsAShaft, EngineVoice.of(spec).stream().anyMatch(loop -> loop.sound().endsWith("_muffled")), spec.id);
        }
    }

    @Test
    void twoEqualPipesAreAsGoodAsOneOfFourTimesTheArea() {
        assertEquals(1, ExhaustFlow.parallel(4, 4), 1e-9);
        assertEquals(4, ExhaustFlow.parallel(4, Double.POSITIVE_INFINITY), 1e-9);
        assertTrue(Double.isInfinite(ExhaustFlow.parallel(Double.POSITIVE_INFINITY)));
        assertTrue(ExhaustFlow.parallel(2, 9) < 2, "a second way out always helps");
    }

    @ParameterizedTest
    @MethodSource("withPipes")
    void aPipeCostsLittleAndABigMufflerMore(EngineSpec spec) {
        double pipe = ExhaustFlow.loss(spec, 3 * ExhaustPiece.EXHAUST_TUBE.resistance + ExhaustFlow.OPEN_END, spec.powerKw);
        double straight = ExhaustFlow.loss(spec, ExhaustPiece.STRAIGHT_MUFFLER.resistance + ExhaustFlow.OPEN_END, spec.powerKw);
        double chamber = ExhaustFlow.loss(spec, ExhaustPiece.CHAMBER_MUFFLER.resistance + ExhaustFlow.OPEN_END, spec.powerKw);
        assertTrue(pipe > 0 && pipe < 0.05, spec.id + " loses " + pipe);
        assertTrue(pipe < straight && straight < chamber, spec.id);
        assertTrue(chamber > 0.02 && chamber < 0.20, spec.id + " loses " + chamber);
        assertEquals(ExhaustFlow.MOST, ExhaustFlow.loss(spec, Double.POSITIVE_INFINITY, spec.powerKw));
    }

    @ParameterizedTest
    @MethodSource("withPipes")
    void muffledEnginesAreQuieterButNeverSilent(EngineSpec spec) {
        double before = 1.0001;
        for (double left : new double[]{1, ExhaustPiece.STRAIGHT_MUFFLER.noise, ExhaustPiece.CHAMBER_MUFFLER.noise, 0}) {
            double now = ExhaustFlow.noise(spec, left);
            assertTrue(now < before && now >= 0.05, spec.id);
            before = now;
        }
        // to the ear 10 decibels are half as loud: that much for the small muffler, and half again for the big one
        double small = decibels(spec, ExhaustPiece.STRAIGHT_MUFFLER), big = decibels(spec, ExhaustPiece.CHAMBER_MUFFLER);
        assertTrue(small < -7 && small > -12, spec.id + " " + small);
        assertTrue(big < -12 && big > -20, spec.id + " " + big);
    }

    private static double decibels(EngineSpec spec, ExhaustPiece muffler) {
        return 20 * Math.log10(ExhaustFlow.noise(spec, muffler.noise));
    }

    private static Conditions atWork() {
        Conditions c = new Conditions();
        c.throttle = 15;
        c.airspeed = 30;
        c.load = 1;
        return c;
    }

    private static EngineSim running(EngineSpec spec, Conditions c) {
        EngineSim sim = new EngineSim(spec);
        for (int i = 0; i < 1200; i++) {
            sim.tick(0.05, c);
        }
        return sim;
    }

    @ParameterizedTest
    @MethodSource("withPipes")
    void whatThePipesTakeIsMissingOnTheShaft(EngineSpec spec) {
        EngineSim free = running(spec, atWork());
        Conditions c = atWork();
        c.exhaustLoss = 0.2;
        EngineSim choked = running(spec, c);
        assertTrue(free.isLit() && choked.isLit(), spec.id);
        double left = choked.powerKw / free.powerKw;
        assertTrue(left > 0.6 && left < 0.9, spec.id + " keeps " + left);
    }

    @ParameterizedTest
    @MethodSource("withPipes")
    void exhaustIsHotWithoutALoadToo(EngineSpec spec) {
        Conditions c = atWork();
        double full = running(spec, c).exhaustKw();
        c.load = 0;
        c.throttle = 1;
        EngineSim idling = running(spec, c);
        assertTrue(full > 0.6 * spec.powerKw && full < 1.6 * spec.powerKw, spec.id + ": " + full);
        assertTrue(idling.isLit() && idling.exhaustKw() > 0.02 * spec.powerKw && idling.exhaustKw() < 0.5 * full, spec.id + ": " + idling.exhaustKw());
    }

    @ParameterizedTest
    @MethodSource("withPipes")
    void aStoppedUpPipeStopsTheEngine(EngineSpec spec) {
        Conditions c = atWork();
        EngineSim sim = running(spec, c);
        c.pipesPlugged = true;
        for (int i = 0; i < 100; i++) {
            sim.tick(0.05, c);
        }
        assertFalse(sim.isLit(), spec.id);
        assertEquals(EngineSim.Trouble.EXHAUST_BLOCKED, sim.trouble, spec.id);
    }

    /** Whatever they are joined to, the pipes have to be there, whole, near the engine, and not cost much to draw. */
    @ParameterizedTest
    @MethodSource("withPipes")
    void joiningPipesReachEverySide(EngineSpec spec) {
        for (int mask = 1; mask < 32; mask++) {
            List<int[]> sides = new ArrayList<>();
            for (int side = 0; side < 5; side++) {
                if ((mask & 1 << side) != 0) {
                    sides.add(new int[]{side, side == HeaderShape.BACK ? 2 : 1});
                }
            }
            HeaderShape.Faces faces = HeaderShape.of(spec, 0.4, 0.4, sides);
            float[] c = faces.corners();
            int n = faces.shades().length;
            assertTrue(n > 50 && n < 5000, spec.id + " " + mask + ": " + n + " faces");
            assertEquals(n * 32, c.length);
            boolean[] reached = new boolean[5];
            for (int i = 0; i < c.length; i += 8) {
                double x = c[i] - 0.5, y = c[i + 1] - 0.5, z = c[i + 2] - 0.5;
                assertTrue(Math.abs(x) < 1.3 && Math.abs(y) < 1.3 && z > -1.3 && z < 3.5, spec.id + " " + mask + ": " + x + " " + y + " " + z);
                assertEquals(1, Math.sqrt(c[i + 3] * c[i + 3] + c[i + 4] * c[i + 4] + c[i + 5] * c[i + 5]), 0.01);
                assertTrue(c[i + 6] >= -1e-4 && c[i + 6] <= 1.0001 && c[i + 7] >= -1e-4 && c[i + 7] <= 1.0001, "outside of the picture");
                double[][] to = {{1, 0, 0}, {0, 1, 0}, {-1, 0, 0}, {0, -1, 0}, {0, 0, 2}};
                for (int s = 0; s < 5; s++) {
                    reached[s] |= Math.abs(x - to[s][0]) < 0.25 && Math.abs(y - to[s][1]) < 0.25 && Math.abs(z - to[s][2]) < 0.25;
                }
            }
            for (int[] side : sides) {
                assertTrue(reached[side[0]], spec.id + " " + mask + " does not reach side " + side[0]);
            }
        }
    }

    /** Turns a side as blockstate files do: 90 degrees round X take up to north, round Y north to east. */
    private static int turned(int side, int x, int y) {
        for (; x > 0; x -= 90) {
            side = new int[]{PipeShape.SOUTH, PipeShape.NORTH, PipeShape.DOWN, PipeShape.UP, PipeShape.WEST, PipeShape.EAST}[side];
        }
        for (; y > 0; y -= 90) {
            side = new int[]{PipeShape.DOWN, PipeShape.UP, PipeShape.EAST, PipeShape.WEST, PipeShape.NORTH, PipeShape.SOUTH}[side];
        }
        return side;
    }

    /** Whatever arms a pipe has, it shows an opening on each of those sides, once, and none anywhere else. */
    @Test
    void pipesLookLikeWhereTheyLead() {
        for (int n = 0; n < 128; n++) {
            int pipes = n & 63, shown = 0, middles = 0;
            boolean engine = n > 63;
            for (PipeShape.Piece piece : PipeShape.of(pipes, engine)) {
                int[] ends = switch (piece.kind()) {
                    case STRAIGHT -> new int[]{PipeShape.UP, PipeShape.DOWN};
                    case ELBOW -> new int[]{PipeShape.UP, PipeShape.EAST};
                    case ARM -> new int[]{PipeShape.UP};
                    case HUB -> new int[0];
                };
                middles += piece.kind() == PipeShape.Kind.ARM ? 0 : 1;
                for (int end : ends) {
                    int bit = 1 << turned(end, piece.x(), piece.y());
                    assertEquals(0, shown & bit, n + " shows a side twice");
                    shown |= bit;
                }
            }
            assertEquals(pipes, shown, "arms " + n);
            assertEquals(1, middles, "arms " + n);
            assertEquals(!engine && Integer.bitCount(pipes) == 2 ? 1 : 1 + Integer.bitCount(pipes), PipeShape.of(pipes, engine).size());
        }
    }
}
