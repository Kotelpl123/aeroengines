package com.aeroengines.mount;

import com.aeroengines.block.EngineGeometry;

/**
 * How far a crane's mast and boom are pushed out, for the engine it has to deal with [m].
 *
 * @param height of the pin that the boom turns on
 * @param length of the boom, from that pin to where the chain hangs
 */
public record CraneShape(double height, double length) {
    /** The mast stands behind the middle of the crane; the inner tube begins inside the outer one. See tools/CraneModels. */
    public static final double MAST_Z = 0.42, MAST_FOOT = 0.55;
    /** From the end of the boom to what lies in the hook. */
    public static final double CHAIN = 0.30, HANGS = CHAIN + 0.16;
    /** How the boom points [degrees above level] at 0 and 1. */
    private static final double LOW = -25, HIGH = 35;
    /** Where it is while it holds an engine in its place. */
    public static final float HOLDS = 0.25f;
    public static final CraneShape SMALL = new CraneShape(1.5, 1.15);

    public static double angle(double lift) {
        return LOW + (HIGH - LOW) * lift;
    }

    /** From the hook to the top of the engine: a longer one hangs on longer chains. */
    public static double sling(EngineGeometry engine) {
        return Math.min(0.5, 0.2 + 0.08 * (engine.rear() - engine.front()));
    }

    /** With an engine on the hook that has to clear the mast and the floor. */
    public static CraneShape carrying(EngineGeometry engine) {
        double length = Math.max(SMALL.length, (1.15 * engine.halfWidth() + 0.3) / cos(HIGH));
        return new CraneShape(Math.max(SMALL.height, 2 * engine.halfHeight() + HANGS + sling(engine) + 0.1 - length * sin(LOW)), length);
    }

    /**
     * Over an engine that is in its place.
     *
     * @param far how far its middle is from the middle of the crane, along the floor
     * @param top how much higher its top is than the floor
     */
    public static CraneShape holding(EngineGeometry engine, double far, double top) {
        double angle = angle(HOLDS), length = Math.max(0.9, (far + MAST_Z) / cos(angle));
        return new CraneShape(Math.clamp(top + sling(engine) + HANGS - length * sin(angle), SMALL.height, 9), length);
    }

    /** How much thicker all its tubes are than those of the smallest. */
    public double stoutness() {
        return 1 + 0.1 * (height - SMALL.height);
    }

    /** Some way from this one to another. */
    public CraneShape towards(CraneShape to, double most) {
        return new CraneShape(height + Math.clamp(to.height - height, -most, most), length + Math.clamp(to.length - length, -most, most));
    }

    public CraneShape mix(CraneShape to, double part) {
        return new CraneShape(height + (to.height - height) * part, length + (to.length - length) * part);
    }

    private static double sin(double degrees) {
        return Math.sin(Math.toRadians(degrees));
    }

    private static double cos(double degrees) {
        return Math.cos(Math.toRadians(degrees));
    }
}
