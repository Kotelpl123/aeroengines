package com.aeroengines.sim;

import java.util.ArrayList;
import java.util.List;

/** Which sound belongs to which engine. Names only: the sounds themselves come from tools/SoundGen.java. */
public final class SoundNames {
    public static final List<String> SINGLE = List.of("starter_electric", "starter_inertia", "starter_air", "starter_pneumatic", "starter_hand",
        "contactor", "ignition_turbine", "ignition_burner", "ignition_rocket",
        "afterburner", "backfire_1", "backfire_2", "backfire_3", "flameout", "failure",
        "misfire_1", "misfire_2", "misfire_3", "surge_1", "surge_2", "ingestion", "engine_fire",
        "gear_shift", "gear_dog", "gear_valve", "gear_grind", "gear_break", "gear_whine_helical", "gear_whine_straight", "gear_whine_belt");
    public static final int BACKFIRES = 3, MISFIRES = 3, SURGES = 2;

    private SoundNames() {
    }

    /** Every sound of the mod. */
    public static List<String> all() {
        List<String> names = new ArrayList<>(SINGLE);
        for (EngineSpec spec : EngineSpec.ALL) {
            EngineVoice.of(spec).forEach(loop -> names.add(loop.sound()));
            if (spec.family == EngineSpec.Family.PISTON) {
                names.add(ignition(spec));
                names.add(stop(spec, true));
            }
        }
        return names;
    }

    /** Null for engines that are simply lit. */
    public static String starter(EngineSpec spec) {
        return switch (spec.family) {
            case PISTON -> spec == EngineSpec.ROTARY ? "starter_hand" : spec == EngineSpec.DIESEL ? "starter_pneumatic"
                : spec.massKg > 400 ? "starter_inertia" : "starter_electric";
            case TURBOSHAFT, JET -> "starter_air";
            case PULSEJET -> "starter_pneumatic";
            case ELECTRIC, ION -> "contactor";
            case ROCKET, SOLID, RAMJET -> null;
        };
    }

    /** Null for engines that make no noise of their own when they begin to run. */
    public static String ignition(EngineSpec spec) {
        return switch (spec.family) {
            case PISTON -> own(spec, "start"); // from the first cough to idle
            case TURBOSHAFT, JET -> "ignition_turbine";
            case PULSEJET, RAMJET -> "ignition_burner";
            case ROCKET, SOLID -> "ignition_rocket";
            case ELECTRIC, ION -> null;
        };
    }

    /** What is heard when it stops, on purpose or not; null when it only fades. */
    public static String stop(EngineSpec spec, boolean onPurpose) {
        return switch (spec.family) {
            case PISTON -> own(spec, "stop");
            case ELECTRIC, ION -> "contactor";
            case TURBOSHAFT, JET, ROCKET, SOLID, PULSEJET, RAMJET -> onPurpose ? null : "flameout";
        };
    }

    private static String own(EngineSpec spec, String what) {
        return spec.base.id.replace("_engine", "_" + what);
    }
}
