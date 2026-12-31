package com.aeroengines.assembly;

import java.util.Locale;

/** What hangs on the rack of the assembly table, in the order of its hooks. */
public enum Tool {
    SCREWDRIVER, ENGINE_SPANNER,
    /** Clicks when the bolt is as tight as it should be. */
    TORQUE_WRENCH,
    OIL_CAN,
    /** Quick and rough: turns by itself, and lets go somewhere near the right torque. */
    IMPACT_DRIVER;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean clicks() {
        return this == TORQUE_WRENCH;
    }
}
