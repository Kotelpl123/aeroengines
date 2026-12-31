package com.aeroengines.sim;

import java.util.List;

/**
 * The gearboxes, with the ratios of real ones. A ratio is turns of the input for one turn of the output, as on a data
 * sheet: 3.83 is a low gear, 0.81 an overdrive. Torque is that of the shaft in the game [kN·m]: engines turn it much
 * slower than their real crankshafts, so it is much larger than on a data sheet.
 */
public final class GearboxSpec {
    public enum Kind {
        /** Synchronised gears and a dry clutch, shifted by hand through a gate. */
        MANUAL,
        /** Straight teeth and dogs, one gear up or down at a time, in a tenth of a second. */
        SEQUENTIAL,
        /** Planetary sets behind a torque converter; it shifts by itself. */
        AUTOMATIC,
        /** A steel belt between two pairs of cones: any ratio in between. */
        CVT,
        /** One planetary set, for slow propellers. */
        PLANETARY,
        /** Two bevel gears: turns a shaft round a corner. */
        BEVEL,
        /** Engine in at the back, rotor mast at the top, tail rotor shaft at the front. */
        ROTOR;

        /** Has a lever, that is, gears to choose from while it runs. */
        public boolean shifts() {
            return this == MANUAL || this == SEQUENTIAL || this == AUTOMATIC || this == CVT;
        }

        /** Its lever says P, R, N, D and L. */
        public boolean shiftsItself() {
            return this == AUTOMATIC || this == CVT;
        }

        /** Has linings or a belt that wear. */
        public boolean hasLining() {
            return shifts();
        }
    }

    public final String id;
    public final String model;
    public final Kind kind;
    /** Mass with oil [kg]. */
    public double massKg;
    /** Half of its width and height, and how much higher its middle is than its shaft [m]. */
    public double halfWidth, halfHeight, rise;
    /** Forward gears, lowest first. For those without a lever: what can be chosen while it stands still. */
    public double[] gears;
    /** 0: has no reverse. */
    public double reverse;
    /** Torque it takes for good at the input [kN·m of the game's shafts]. */
    public double maxTorque;
    /** Share of the power that gets through its teeth. */
    public double efficiency;
    /** Power it takes to stir its oil at full speed [kW]. */
    public double stirring;
    public double oilLitres;
    /** Heat it gets rid of in still air for each degree [kW/K]. */
    public double cooling;

    private GearboxSpec(String id, String model, Kind kind) {
        this.id = id;
        this.model = model;
        this.kind = kind;
    }

    private GearboxSpec body(double kg, double litres) {
        massKg = kg;
        oilLitres = litres;
        return this;
    }

    private GearboxSpec size(double wide, double high, double up) {
        halfWidth = wide;
        halfHeight = high;
        rise = up;
        return this;
    }

    private GearboxSpec gears(double back, double... forward) {
        reverse = back;
        gears = forward;
        return this;
    }

    private GearboxSpec power(double torque, double share, double stir, double cools) {
        maxTorque = torque;
        efficiency = share;
        stirring = stir;
        cooling = cools;
        return this;
    }

    /** Getrag 265: five gears, straight through in fourth. */
    public static final GearboxSpec MANUAL = new GearboxSpec("manual_gearbox", "Getrag 265", Kind.MANUAL)
        .body(43, 1.6).size(0.20, 0.25, 0.02).gears(3.46, 3.83, 2.20, 1.40, 1.00, 0.81).power(65, 0.970, 1.5, 0.31);

    /** A Hewland for racing cars: six gears with straight teeth, engaged by dogs. */
    public static final GearboxSpec SEQUENTIAL = new GearboxSpec("sequential_gearbox", "Hewland NLT", Kind.SEQUENTIAL)
        .body(48, 2.0).size(0.20, 0.25, 0.02).gears(2.92, 2.92, 2.12, 1.65, 1.35, 1.14, 1.00).power(90, 0.980, 1.2, 0.30);

    /** ZF 6HP26: three planetary sets, five clutches and a converter that locks up. */
    public static final GearboxSpec AUTOMATIC = new GearboxSpec("automatic_gearbox", "ZF 6HP26", Kind.AUTOMATIC)
        .body(89, 9.0).size(0.23, 0.25, -0.03).gears(3.403, 4.171, 2.340, 1.521, 1.143, 0.867, 0.691).power(75, 0.945, 5.0, 0.65);

    /** Jatco JF011E: a push belt between two variators. */
    public static final GearboxSpec CVT = new GearboxSpec("cvt_gearbox", "Jatco JF011E", Kind.CVT)
        .body(75, 7.4).size(0.27, 0.27, 0).gears(1.750, 2.349, 0.394).power(16, 0.900, 2.5, 0.28);

    /** As between the crankshaft and the propeller of a Pratt & Whitney R-2800, which turns half as fast. */
    public static final GearboxSpec PLANETARY = new GearboxSpec("planetary_gearbox", "Pratt & Whitney R-2800", Kind.PLANETARY)
        .body(58, 3.0).size(0.27, 0.27, 0).gears(0, 1.5, 2, 3, 4, 5).power(230, 0.988, 1.5, 0.40);

    /** The gearbox at the end of a helicopter's tail boom. */
    public static final GearboxSpec BEVEL = new GearboxSpec("bevel_gearbox", "Bell 206", Kind.BEVEL)
        .body(14, 0.4).size(0.20, 0.35, -0.15).gears(0, 1, 1.5, 2.35).power(60, 0.985, 0.4, 0.14);

    /** Main gearbox of a helicopter: a bevel pair, then a planetary set under the mast. */
    public static final GearboxSpec ROTOR = new GearboxSpec("rotor_gearbox", "Bell 206", Kind.ROTOR)
        .body(72, 4.7).size(0.29, 0.40, 0.10).gears(0, 2, 3, 4, 6).power(130, 0.975, 2.0, 0.48);

    public static final List<GearboxSpec> ALL = List.of(MANUAL, SEQUENTIAL, AUTOMATIC, CVT, PLANETARY, BEVEL, ROTOR);

    /** Null if there is none of that name. */
    public static GearboxSpec byId(String id) {
        return ALL.stream().filter(s -> s.id.equals(id)).findFirst().orElse(null);
    }

    /** Turns of the output for one of the input in a forward gear, counted from 1; below 0 for reverse. */
    public double speedIn(int gear) {
        return gear == 0 ? 0 : gear < 0 ? -1 / reverse : 1 / gears[Math.min(gear, gears.length) - 1];
    }

    /** Slowest and fastest a belt can make the output [turns for one of the input]. */
    public double slowest() {
        return 1 / gears[0];
    }

    public double fastest() {
        return 1 / gears[gears.length - 1];
    }

    /** The lowest position of its lever. */
    public int leverFrom() {
        return kind.shiftsItself() ? GearboxSim.PARK : reverse > 0 ? GearboxSim.REVERSE : GearboxSim.NEUTRAL;
    }

    public int leverTo() {
        return kind.shiftsItself() ? GearboxSim.LOW : kind.shifts() ? gears.length : 0;
    }

    /** What is written on the lever: P, R, N, D, L or the number of a gear. */
    public String leverName(int lever) {
        if (lever == GearboxSim.NEUTRAL) {
            return "N";
        }
        if (lever == GearboxSim.REVERSE) {
            return "R";
        }
        return !kind.shiftsItself() ? String.valueOf(lever) : lever == GearboxSim.PARK ? "P" : lever == GearboxSim.DRIVE ? "D" : "L";
    }
}
