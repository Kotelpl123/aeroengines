package com.aeroengines.sim;

/** How a gearbox sounds: which teeth it has, how fast they pass each other, and how hard they press. */
public final class GearVoice {
    /** Speed of the input that the loops are made for [rpm of Create]: at this it is played as it is. */
    static final double LOOP = 160;

    private GearVoice() {
    }

    /** Slanted teeth roll into each other and sing; straight ones meet all at once and howl; a belt of steel links whirrs. */
    public static String sound(GearboxSpec spec) {
        return switch (spec.kind) {
            case SEQUENTIAL, PLANETARY -> "gear_whine_straight";
            case CVT -> "gear_whine_belt";
            case MANUAL, AUTOMATIC, BEVEL, ROTOR -> "gear_whine_helical";
        };
    }

    /** How loud each is at full load; a helicopter's main gearbox is what one hears most in its cabin. */
    private static double loudness(GearboxSpec spec) {
        return switch (spec.kind) {
            case MANUAL -> 0.34;
            case SEQUENTIAL -> 0.75;
            case AUTOMATIC -> 0.20;
            case CVT -> 0.30;
            case PLANETARY -> 0.42;
            case BEVEL -> 0.30;
            case ROTOR -> 0.80;
        };
    }

    /**
     * @param input  speed of its input [rpm of Create]
     * @param torque at its output [kN m]
     */
    public static double volume(GearboxSpec spec, double input, double torque, double condition) {
        double turns = Math.min(1, Math.abs(input) / LOOP), load = Math.min(1.3, Math.abs(torque) / spec.maxTorque);
        // worn teeth have play between them, and are heard even without a load
        double wear = 1 + 1.2 * Math.max(0, 0.7 - condition);
        return turns < 0.02 ? 0 : loudness(spec) * Math.sqrt(turns) * (0.16 + 0.84 * Math.pow(load, 0.7)) * wear;
    }

    /** The teeth that are heard most are those of the gears on both shafts, so it goes by the speed of both. */
    public static double pitch(GearboxSpec spec, double input, double output) {
        double mean = Math.sqrt(Math.max(1, Math.abs(input)) * Math.max(1, output == 0 ? Math.abs(input) : Math.abs(output)));
        return Math.max(0.5, Math.min(2, 0.42 + 0.58 * mean / LOOP * scale(spec)));
    }

    /** Large boxes sing lower. */
    private static double scale(GearboxSpec spec) {
        return Math.pow(45 / spec.massKg, 0.15);
    }
}
