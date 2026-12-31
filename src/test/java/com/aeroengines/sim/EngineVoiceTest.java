package com.aeroengines.sim;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The higher the redstone signal, the higher and the louder the engine is heard, without holes between its loops. */
class EngineVoiceTest {
    static List<EngineSpec> all() {
        return EngineSpec.ALL;
    }

    /** The real F-1 and the JATO bottle run at full thrust or not at all. */
    static List<EngineSpec> withALever() {
        return EngineSpec.ALL.stream().filter(s -> s.family != EngineSpec.Family.SOLID && s.idle < 0.999).toList();
    }

    static List<EngineSpec> pistons() {
        return EngineSpec.ALL.stream().filter(s -> s.family == EngineSpec.Family.PISTON).toList();
    }

    private static Conditions flying(EngineSpec spec, int throttle) {
        Conditions c = new Conditions();
        c.throttle = throttle;
        c.load = 0.8;
        c.airspeed = spec.family == EngineSpec.Family.RAMJET ? spec.designSpeed : 12;
        c.pressure = spec.family == EngineSpec.Family.ION ? 0 : 1;
        c.overheating = false;
        c.freeStarter = true;
        return c;
    }

    private static EngineVoice.State at(EngineSpec spec, int throttle) {
        EngineSim sim = new EngineSim(spec);
        sim.charge = spec.family.usesCharge() ? 1 : 0;
        Conditions c = flying(spec, throttle);
        for (int t = 0; t < (spec.family == EngineSpec.Family.SOLID ? 60 : 1400); t++) {
            sim.tick(0.05, c);
        }
        assertEquals(EngineSim.Phase.RUNNING, sim.phase, spec.id);
        return state(sim, spec);
    }

    private static EngineVoice.State state(EngineSim sim, EngineSpec spec) {
        EngineVoice.State s = new EngineVoice.State();
        s.running = sim.isLit();
        s.speed = sim.speed;
        s.boost = sim.boost;
        s.thrust = spec.family.drivesShaft() || !sim.isLit() ? 0 : Math.min(1.2, sim.thrustKn / spec.thrustKn);
        return s;
    }

    /** Strength of all loops together. */
    private static double loudness(EngineSpec spec, EngineVoice.State s) {
        double sum = 0;
        for (EngineVoice.Loop loop : EngineVoice.of(spec)) {
            sum += Math.pow(loop.volume().of(s), 2);
        }
        return Math.sqrt(sum);
    }

    @ParameterizedTest
    @MethodSource("withALever")
    void everyNotchRevsItUp(EngineSpec spec) {
        double revs = 0;
        for (int signal = 1; signal <= 15; signal++) {
            double now = EngineVoice.revs(at(spec, signal));
            assertTrue(now > revs * 1.004, spec.id + " at " + signal + ": " + now + " after " + revs);
            revs = now;
        }
        assertTrue(revs >= 0.99, spec.id + " only gets to " + revs);
    }

    @ParameterizedTest
    @MethodSource("pistons")
    void everyNotchMakesItLouder(EngineSpec spec) {
        double before = 0;
        for (int signal = 1; signal <= 15; signal++) {
            double now = loudness(spec, at(spec, signal));
            assertTrue(now > before * 1.02, spec.id + " at " + signal + ": " + now + " after " + before);
            before = now;
        }
        assertTrue(before > 0.95 && before <= 1.0001, spec.id + " " + before);
    }

    @ParameterizedTest
    @MethodSource("all")
    void loopsAreNeverStretchedFarNorMissing(EngineSpec spec) {
        for (int signal = 1; signal <= 15; signal++) {
            EngineVoice.State s = at(spec, signal);
            assertTrue(loudness(spec, s) > 0.05, spec.id + " is silent at " + signal);
            for (EngineVoice.Loop loop : EngineVoice.of(spec)) {
                double volume = loop.volume().of(s), pitch = loop.pitch().of(s);
                assertTrue(volume >= 0 && volume <= 1.0001, loop.sound() + " at " + signal + ": volume " + volume);
                if (volume > 0.05) {
                    assertTrue(pitch > 0.58 && pitch < 1.65, loop.sound() + " at " + signal + ": pitch " + pitch);
                }
            }
        }
    }

    @ParameterizedTest
    @MethodSource("withALever")
    void nothingJumpsWhileTheLeverIsMoved(EngineSpec spec) {
        EngineSim sim = new EngineSim(spec);
        sim.charge = spec.family.usesCharge() ? 1 : 0;
        Conditions c = flying(spec, 1);
        double before = 0;
        boolean ran = false;
        for (int t = 0; t < 2400; t++) {
            c.throttle = t < 1200 ? 1 : t < 1700 ? 15 : 3;
            sim.tick(0.05, c);
            EngineVoice.State s = state(sim, spec);
            s.load = Math.max(-1, Math.min(1, (EngineSim.speedAt(spec, c.throttle) - sim.speed) / 0.22));
            double now = loudness(spec, s);
            assertTrue(Double.isFinite(now), spec.id);
            if (ran && sim.phase == EngineSim.Phase.RUNNING && t != 1200 && t != 1700) {
                assertTrue(Math.abs(now - before) < 0.16, spec.id + " jumps from " + before + " to " + now + " at " + t);
            }
            ran = sim.phase == EngineSim.Phase.RUNNING;
            before = now;
        }
    }

    @Test
    void aMufflerTakesTheExhaustAndLeavesTheRest() {
        for (EngineSpec spec : EngineSpec.ALL) {
            EngineVoice.State s = at(spec, 10);
            double open = loudness(spec, s);
            s.muffled = 0.6;
            assertEquals(open, loudness(spec, s), 1e-9, spec.id);
            s.muffled = 1;
            for (EngineVoice.Loop loop : EngineVoice.of(spec)) {
                boolean twin = EngineVoice.of(spec).stream().anyMatch(other -> other.sound().equals(loop.sound() + "_muffled"));
                assertTrue(!twin || loop.volume().of(s) == 0, loop.sound());
            }
        }
    }

    @Test
    void lettingGoIsQuieterThanWindingUp() {
        for (EngineSpec spec : pistons()) {
            EngineVoice.State s = at(spec, 8);
            double steady = loudness(spec, s);
            s.load = 1;
            assertTrue(loudness(spec, s) > steady * 1.05, spec.id);
            s.load = -1;
            assertTrue(loudness(spec, s) < steady * 0.8, spec.id);
        }
    }
}
