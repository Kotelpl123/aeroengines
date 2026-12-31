package com.aeroengines.sim;

/**
 * How hard an engine has to push to get rid of its gas. Every pipe is as wide as the others, so a big engine loses more
 * through one of them than a small one, and loses less when it has two.
 *
 * <p>The pressure lost in a pipe grows with the square of the flow. Pipes one after another add up; side by side, each
 * takes what makes the pressure in all of them the same, so the square roots of what they let through add up.
 */
public final class ExhaustFlow {
    /** A sharp turn, a place where pipes meet, and the open end. */
    public static final double BEND = 0.45, JUNCTION = 0.2, OPEN_END = 0.5;
    /** Extra for an end under water, and for one that rain falls into. */
    public static final double UNDER_WATER = 1.5, RAIN = 0.6;
    /** Share of the noise that does not come out of the exhaust: gears, valves, the intake. No muffler takes it away. */
    private static final double MECHANICAL_PISTON = 0.08, MECHANICAL_TURBINE = 0.16;
    private static final double PER_RESISTANCE = 0.01, TURBINES_MIND = 1.3;
    public static final double MOST = 0.6;

    private ExhaustFlow() {
    }

    /** Resistance of branches side by side; infinite if all of them are. */
    public static double parallel(double... branches) {
        double through = 0;
        for (double r : branches) {
            through += letsThrough(r);
        }
        return through == 0 ? Double.POSITIVE_INFINITY : 1 / (through * through);
    }

    /** How much gas goes through a branch, compared with the others beside it. */
    public static double letsThrough(double resistance) {
        return Double.isInfinite(resistance) ? 0 : 1 / Math.sqrt(Math.max(resistance, 1e-4));
    }

    /**
     * Share of the power that is lost.
     *
     * @param kw power of all the engines that breathe out through the line
     */
    public static double loss(EngineSpec spec, double resistance, double kw) {
        if (Double.isInfinite(resistance)) {
            return MOST;
        }
        double x = PER_RESISTANCE * resistance * Math.sqrt(kw / 100) * (spec.family == EngineSpec.Family.TURBOSHAFT ? TURBINES_MIND : 1);
        return Math.min(MOST, x / (1 + x));
    }

    /** How loud the whole engine is with this much of its exhaust noise left. */
    public static double noise(EngineSpec spec, double exhaustNoise) {
        double rest = spec.family == EngineSpec.Family.TURBOSHAFT ? MECHANICAL_TURBINE : MECHANICAL_PISTON;
        return rest + (1 - rest) * exhaustNoise;
    }
}
