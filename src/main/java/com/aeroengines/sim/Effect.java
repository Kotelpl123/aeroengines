package com.aeroengines.sim;

/** One thing about an engine that a material or an upgrade changes, always as a share: 0.1 is ten percent more. */
public enum Effect {
    POWER(true), BOOST(true), SEA_LEVEL(true), VACUUM(true), ALTITUDE(true), LIMIT(true), BUFFER(true), CHARGE(true),
    /** What the teeth of a gearbox can carry, and what its clutch can hold. */
    TORQUE(true), GRIP(true),
    MASS(false), HEAT(false), FUEL(false), IDLE_FUEL(false), WEAR(false), SPOOL(false), START(false), STARTER(false), WARM_UP(false), NOISE(false);

    /** Whether more of it is better. */
    public final boolean moreIsBetter;

    Effect(boolean moreIsBetter) {
        this.moreIsBetter = moreIsBetter;
    }

    public boolean isGood(double change) {
        return change > 0 == moreIsBetter;
    }
}
