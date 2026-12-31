package com.aeroengines.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * What one hears of an engine at work: which loops play, how loud and how high. A real engine does not sound like a faster
 * recording of itself when it winds up, so there is a loop for every stretch of its speed, and they blend into each other.
 */
public final class EngineVoice {
    /** Loops of a piston engine from idle to full speed, in even steps; one more is for the last notch. tools/CycleSounds.java has the same. */
    public static final int REVS = 5;
    /** The same for an electric motor, which has no last loop of its own. */
    public static final int MOTOR_REVS = 5;
    /** With the lever all the way up it turns this much faster still, as far as the ear can tell. */
    public static final double OVERSPEED = 0.05;
    /** Rotor speeds the whine of a turbine and the buzz of a fan were made for. */
    public static final double WHINE_AT = 0.8, BUZZ_AT = 0.92;

    /** What the engine does at the moment. */
    public static final class State {
        public boolean running;
        /** Speed, the last notch of the lever, and thrust, as in {@link EngineSim}. */
        public double speed, boost, thrust;
        /** 1: winding up as hard as it can; 0: steady; -1: the lever was pulled back, and what it turns drives it on. */
        public double load;
        /** Share of its exhaust noise that comes through a muffler. */
        public double muffled;
    }

    public interface Curve {
        double of(State s);
    }

    /** One loop. Volume and pitch are 1 as it was made. */
    public record Loop(String sound, Curve volume, Curve pitch) {
    }

    private EngineVoice() {
    }

    public static List<Loop> of(EngineSpec spec) {
        String name = spec.id.substring(0, spec.id.length() - "_engine".length());
        List<Loop> loops = new ArrayList<>();
        switch (spec.family) {
            case PISTON -> {
                for (int i = 0; i <= REVS; i++) {
                    int k = i;
                    double made = k >= REVS ? 1 : spec.idle * Math.pow(1 / spec.idle, k / (REVS - 1.0));
                    exhaust(loops, name + "_rev" + (k + 1), s -> piston(spec, s) * share(spec, s, k), s -> revs(s) / made);
                }
            }
            case ELECTRIC -> {
                for (int i = 0; i < MOTOR_REVS; i++) {
                    int k = i;
                    double made = spec.idle * Math.pow(1 / spec.idle, k / (MOTOR_REVS - 1.0));
                    loops.add(new Loop(name + "_rev" + (k + 1), s -> (0.8 * Math.sqrt(s.speed) * (1 + 0.10 * Math.max(0, s.load)) + 0.10 * s.boost)
                        * blend(place(spec, s.speed, MOTOR_REVS), k, MOTOR_REVS), s -> revs(s) / made));
                }
            }
            case TURBOSHAFT -> {
                loops.add(new Loop(name + "_whine", s -> 0.66 * Math.pow(s.speed, 1.3) + 0.06 * s.boost, s -> revs(s) / WHINE_AT));
                exhaust(loops, name + "_low", s -> lit(s) * 0.42 * (1 + 0.5 * above(spec, s)) * Math.cos(turn(above(spec, s) / 0.7)), s -> 0.92 + 0.25 * above(spec, s));
                exhaust(loops, name + "_power", s -> lit(s) * (0.40 + 0.42 * above(spec, s) + 0.14 * s.boost) * Math.sin(turn(above(spec, s) / 0.7)),
                    s -> 0.82 + 0.18 * above(spec, s) + 0.06 * s.boost);
            }
            case JET -> {
                loops.add(new Loop(name + "_whine", s -> 0.72 * Math.pow(s.speed, 1.2) * (1 - 0.30 * push(s)), s -> (s.speed + 0.02 * s.boost) / WHINE_AT));
                loops.add(new Loop(name + "_low", s -> lit(s) * (0.40 + 0.35 * push(s)) * Math.cos(turn(push(s) / 0.6)), s -> 0.90 + 0.30 * push(s)));
                loops.add(new Loop(name + "_roar", s -> (0.42 + 0.46 * push(s) + 0.10 * s.boost) * Math.sin(turn(push(s) / 0.6)), s -> 0.80 + 0.20 * push(s) + 0.04 * s.boost));
                if (hasBuzz(spec)) {
                    // its tips are faster than sound only near full power, and then every blade is heard
                    loops.add(new Loop(name + "_buzz", s -> (0.42 + 0.10 * s.boost) * smooth((s.speed - 0.76) / 0.22), s -> (s.speed + 0.02 * s.boost) / BUZZ_AT));
                }
                if (spec.afterburner) {
                    loops.add(new Loop(name + "_burner", s -> s.boost, s -> 0.88 + 0.12 * s.boost));
                }
            }
            case ION -> loops.add(new Loop(name + "_hum", s -> 0.40 * s.speed, s -> 0.75 + 0.25 * s.speed));
            // the pulses follow the length of the pipe, not the lever
            case PULSEJET -> loops.add(new Loop(name + "_roar", s -> smooth(s.thrust / 0.15) * (0.35 + 0.65 * above(spec, s)), s -> 0.95 + 0.05 * above(spec, s)));
            case ROCKET, SOLID, RAMJET -> loops.add(new Loop(name + "_roar", s -> smooth(s.thrust / 0.08) * (0.40 + 0.60 * above(spec, s)), s -> 0.80 + 0.20 * above(spec, s)));
        }
        return List.copyOf(loops);
    }

    /** Large fans turn so fast at their tips that they buzz. */
    public static boolean hasBuzz(EngineSpec spec) {
        return spec.base == EngineSpec.TURBOFAN || spec.base == EngineSpec.LARGE_TURBOFAN;
    }

    /** What leaves through the exhaust is heard straight, through a muffler, or a little of both. */
    private static void exhaust(List<Loop> loops, String sound, Curve volume, Curve pitch) {
        loops.add(new Loop(sound, s -> volume.of(s) * Math.sqrt(1 - s.muffled), pitch));
        loops.add(new Loop(sound + "_muffled", s -> volume.of(s) * Math.sqrt(s.muffled), pitch));
    }

    /** Speed as it is heard. */
    public static double revs(State s) {
        return s.speed * (1 + OVERSPEED * s.boost);
    }

    /** Loudness of a piston engine: it grows all the way up, more while it is winding up, and less when it is let go. */
    private static double piston(EngineSpec spec, State s) {
        double steady = 0.42 + 0.46 * above(spec, s) + 0.10 * s.boost;
        double there = s.running ? smooth((s.speed / spec.idle - 0.65) / 0.33) : smooth((s.speed / spec.idle - 0.9) / 2);
        return there * steady * (s.load > 0 ? 1 + 0.12 * s.load : 1 + 0.30 * s.load);
    }

    /** How much of it comes from one of its loops. The harder it works, the further up it borrows. */
    private static double share(EngineSpec spec, State s, int loop) {
        double over = turn(s.boost);
        if (loop >= REVS) {
            return Math.sin(over);
        }
        return blend(place(spec, s.speed, REVS) + 0.45 * s.load, loop, REVS) * Math.cos(over);
    }

    /** Where among its loops an engine is: 0 at idle, one more for each loop. */
    private static double place(EngineSpec spec, double speed, int loops) {
        return Math.log(Math.max(1e-3, speed) / spec.idle) / Math.log(1 / spec.idle) * (loops - 1);
    }

    /** Between two loops one fades as the other rises, and together they stay as loud. */
    private static double blend(double place, int loop, int loops) {
        double x = clamp(place, 0, loops - 1), off = x - loop;
        return Math.abs(off) >= 1 ? 0 : Math.cos(turn((Math.abs(off) - 0.2) / 0.6));
    }

    /** A quarter turn, eased at both ends. */
    private static double turn(double x) {
        return Math.PI / 2 * smooth(x);
    }

    private static double smooth(double x) {
        double t = clamp(x, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double lit(State s) {
        return s.running ? 1 : 0;
    }

    private static double push(State s) {
        return clamp(s.thrust, 0, 1);
    }

    /** 0 at idle, 1 at full speed; some rockets know nothing in between. */
    private static double above(EngineSpec spec, State s) {
        return spec.idle >= 0.999 ? 1 : clamp((s.speed - spec.idle) / (1 - spec.idle), 0, 1);
    }

    private static double clamp(double x, double min, double max) {
        return Math.max(min, Math.min(max, x));
    }
}
