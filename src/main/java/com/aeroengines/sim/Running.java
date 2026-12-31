package com.aeroengines.sim;

/**
 * What keeps a petrol engine from running smoothly: ice in its carburettor, spark plugs that oil up while it idles, a float
 * that hangs the wrong way up, and wear.
 */
public final class Running {
    /** With this much ice the engine dies. */
    public static final double CHOKED = 0.9;
    /** No more than this may be left of it for the next start. */
    public static final double THAWED = 0.4;
    /** How long the worst weather takes to choke it, how long carburettor heat needs to clear it, and an engine that has stopped [s]. */
    private static final double FREEZES = 200, MELTS = 14, THAWS = 90;
    /** How long plugs take to foul at idle, and to burn clean at high power [s]. */
    private static final double FOULS = 420, CLEANS = 14;
    /** Petrol left in the float chamber when it no longer comes [s]. */
    private static final double FLOAT_CHAMBER = 2.5;

    /** 0 clean, 1 a block of ice. */
    public double ice;
    /** Soot and oil on the spark plugs, 0..1. */
    public double fouling;
    /** How long it has been upside down [s]. */
    private double inverted;
    /** How unevenly it runs, 0..1: it shakes, and misses. */
    public double roughness;

    /** How fast ice grows here, 0..1: worst just above freezing in wet air, because the petrol that evaporates cools it by 20 degrees. */
    public static double icing(double airTemp, double humidity) {
        double cold = airTemp > 7 ? 1 - (airTemp - 7) / 20 : 1 - (7 - airTemp) / 19;
        return EngineSim.clamp(cold, 0, 1) * EngineSim.clamp((humidity - 0.35) / 0.55, 0, 1);
    }

    void tick(double dt, EngineSim sim, Conditions c) {
        EngineSpec spec = sim.spec;
        boolean running = sim.phase == EngineSim.Phase.RUNNING;
        double open = EngineSim.clamp((sim.speed - spec.idle) / (1 - spec.idle), 0, 1);

        if (!spec.carburettor || !c.icing) {
            ice = 0;
        } else if (!sim.isLit()) {
            ice = Math.max(0, ice - dt / THAWS);
        } else {
            double grows = icing(c.airTemp, c.humidity);
            if (c.carbHeat) {
                ice = Math.max(0, ice - dt / MELTS);
            } else if (grows > 0) {
                // it grows on the edge of a throttle plate that is nearly shut; at full power hardly at all
                ice = Math.min(1, ice + grows * (1 - 0.92 * open) / FREEZES * dt);
            } else {
                ice = Math.max(0, ice - 0.5 * dt / MELTS);
            }
        }

        if (spec.sparkPlugs && running) {
            if (open < 0.12) {
                fouling = Math.min(1, fouling + (spec.cleanIgnition ? 0.35 : 1) * dt / FOULS);
            } else if (open > 0.5) {
                fouling = Math.max(0, fouling - dt / CLEANS);
            }
        }

        inverted = c.upsideDown && sim.isLit() ? inverted + dt : 0;

        double worn = EngineSim.clamp((0.5 - sim.condition) * 1.6, 0, 0.8);
        double dirty = EngineSim.clamp((fouling - 0.35) / 0.65, 0, 1) * 0.7;
        double frozen = EngineSim.clamp((ice - 0.3) / 0.6, 0, 1);
        double cold = spec.family == EngineSpec.Family.PISTON ? 0.25 * EngineSim.clamp((10 - sim.temperature) / 30, 0, 1) : 0;
        double now = sim.isLit() ? Math.min(1, Math.max(Math.max(worn, dirty), Math.max(frozen, cold)) + (isStarved(spec) ? 0.9 : 0)) : 0;
        roughness += (now - roughness) * (1 - Math.exp(-dt / 0.8));
        if (roughness < 0.002) {
            roughness = 0;
        }
    }

    /** Upside down its carburettor gives nothing any more. */
    public boolean isStarved(EngineSpec spec) {
        return spec.carburettor && inverted > FLOAT_CHAMBER;
    }

    /** What is left of its power. */
    double powerFactor(EngineSpec spec, boolean carbHeat) {
        double hot = spec.carburettor && carbHeat ? 0.92 : 1; // warm air is thin
        double plugs = 1 - 0.30 * EngineSim.clamp((fouling - 0.35) / 0.65, 0, 1);
        return hot * plugs * (1 - 0.65 * ice) * (isStarved(spec) ? 0.12 : 1);
    }
}
