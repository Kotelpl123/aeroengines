package com.aeroengines.sim;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

import static com.aeroengines.sim.Effect.*;
import static com.aeroengines.sim.EngineSpec.Family;

/** Things that can be screwed onto a finished engine. Each gives something and costs something. */
public enum Upgrade {
    TURBOCHARGER(s -> s.family == Family.PISTON && s.criticalPressure > 0.9,
        POWER, .15, ALTITUDE, .6, HEAT, .08, WEAR, .20, SPOOL, .25, MASS, .06),
    INTERCOOLER(s -> s.family == Family.PISTON, HEAT, -.07, POWER, .04, MASS, .05, SPOOL, .05),
    WATER_INJECTION(s -> s.family == Family.PISTON || s.family == Family.JET, BOOST, .35, HEAT, -.03, WEAR, .10, MASS, .03),
    RACING_CAMSHAFT(s -> s.family == Family.PISTON && s.base != EngineSpec.WANKEL && s.base != EngineSpec.DIESEL,
        POWER, .08, FUEL, .05, IDLE_FUEL, .4, WEAR, .08),
    OIL_COOLER(s -> s.family == Family.PISTON || s.family == Family.TURBOSHAFT, HEAT, -.10, WEAR, -.10, MASS, .03, WARM_UP, .3),
    ELECTRONIC_IGNITION(s -> s.family == Family.PISTON && s.base != EngineSpec.DIESEL || s.family == Family.PULSEJET,
        START, -.4, FUEL, -.04, STARTER, .5),
    DIGITAL_CONTROL(s -> s.family == Family.TURBOSHAFT || s.family == Family.JET, FUEL, -.06, SPOOL, -.15, WEAR, -.08, START, .25, MASS, .01),
    BLADE_COOLING(s -> s.family == Family.TURBOSHAFT || s.family == Family.JET, LIMIT, .07, POWER, -.02, FUEL, .03),
    CHEVRON_NOZZLE(s -> s.family == Family.JET, NOISE, -.5, POWER, -.015, MASS, .01),
    NOZZLE_EXTENSION(s -> s.family == Family.ROCKET, VACUUM, .06, SEA_LEVEL, -.08, MASS, .05),
    TURBOPUMP_BOOST(s -> s.family == Family.ROCKET, POWER, .10, WEAR, .60, MASS, .02),
    POWER_INVERTER(s -> s.family.usesCurrent(), POWER, .05, HEAT, -.10, BUFFER, -.3, MASS, .01),
    VIBRATION_DAMPER(s -> s.family.drivesShaft() || s.family == Family.JET, WEAR, -.20, MASS, .03, SPOOL, .08),
    AIR_FILTER(s -> s.family.breathesAir(), WEAR, -.15, POWER, -.03),
    LIGHTENING_KIT(s -> s.family != Family.SOLID, MASS, -.08, WEAR, .15);

    /** How many of them fit on one engine. */
    public static final int MOST = 3;

    private final Predicate<EngineSpec> fits;
    public final Map<Effect, Double> effects = new EnumMap<>(Effect.class);

    /** @param effects pairs: an {@link Effect} and its share */
    Upgrade(Predicate<EngineSpec> fits, Object... effects) {
        this.fits = fits;
        for (int i = 0; i < effects.length; i += 2) {
            this.effects.put((Effect) effects[i], (Double) effects[i + 1]);
        }
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean fits(EngineSpec spec) {
        return fits.test(spec);
    }

    /** Null if there is no such upgrade. */
    public static Upgrade byId(String id) {
        for (Upgrade u : values()) {
            if (u.id().equals(id)) {
                return u;
            }
        }
        return null;
    }
}
