package com.aeroengines.sim;

/** What carries the hand on a gear lever over to a gearbox that stands apart from it. */
public enum Linkage {
    /** A steel tube with a ball joint at each end: the gear goes in at once, but it can only run straight, and not far. */
    ROD("shift_rod", 6, 0.011),
    /** A wire that slides in a sheath, led round corners in clips. It drags, the more so the longer and the more bent it is. */
    CABLE("shift_cable", 32, 0.0085);

    /** Through how many clips a cable can be led. */
    public static final int MOST_CLIPS = 24;
    /** How far round a cable can be bent altogether before the wire sticks in it [rad]. */
    public static final double MOST_BENT = 14;

    public final String id;
    /** The longest it can be made [m]. */
    public final int reach;
    /** [m] */
    public final double radius;

    Linkage(String id, int reach, double radius) {
        this.id = id;
        this.reach = reach;
        this.radius = radius;
    }

    public static Linkage byId(String id) {
        for (Linkage linkage : values()) {
            if (linkage.id.equals(id)) {
                return linkage;
            }
        }
        return null;
    }
}
