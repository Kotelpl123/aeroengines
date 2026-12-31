package com.aeroengines.sim;

import java.util.EnumSet;
import java.util.Set;

/**
 * What goes on in a gearbox: gears that go in and out, a clutch, converter or belt that slips, oil that warms up, and
 * teeth that wear. Knows nothing of the game; {@link #ratio} is what the block has to make of it.
 */
public final class GearboxSim {
    /** Where the lever stands. On a box that is shifted by hand, 1 and up are its gears. */
    public static final int PARK = -2, REVERSE = -1, NEUTRAL = 0, DRIVE = 1, LOW = 2;
    /** The oil is made for this [°C]; above the second it goes bad, above the third the teeth suffer. */
    public static final double WARM = 80, HOT = 120, TOO_HOT = 150;
    /** An output slower than this counts as standing [rpm]. */
    private static final double STANDING = 10;
    private static final double RAD_S = Math.PI / 30;

    public enum Trouble {
        NONE, BROKEN, NO_OIL, OVERHEATED, OVERLOADED, SLIPPING, LINING_WORN, LOW_OIL, OLD_OIL, WORN
    }

    /** What there is to hear. */
    public enum Event {
        /** A gear went in. */
        CLUNK,
        /** Teeth that would not go in. */
        GRIND,
        BREAK
    }

    public enum Answer {
        DONE, ALREADY_THERE, NO_SUCH_GEAR, ONE_AT_A_TIME, GRINDS, BROKEN
    }

    /** What the box is up against. */
    public static final class Conditions {
        public double dt = 0.05;
        /** Speed of the input shaft [rpm]. */
        public double inputRpm;
        /** The ratio that the shafts in the world have now, which lags behind {@link GearboxSim#ratio} a little. */
        public double ratio;
        /** No shaft may turn faster. */
        public double maxRpm = 256;
        /** What hangs on the output takes this much at that ratio, less what engines on that side give [kW]. */
        public double loadKw;
        /** What else the engines have to drive, and what they can give at most [kW]. */
        public double otherKw;
        public double capacityKw;
        /** The engine is on the output, so the box runs backwards. */
        public boolean backwards;
        /** Redstone signal: the clutch pedal of a manual, the highest gear of an automatic, the ratio of a belt. */
        public int signal;
        public double airTemperature = 15;
        /** Air flowing past it [m/s]. */
        public double airSpeed;
        public boolean inWater;
        /** How fast things wear, and whether they do. */
        public double wear = 1;
        public boolean usesOil = true;
        /** How it was built, next to one from the catalogue: what its teeth carry, what its clutch holds, how long it lasts, how well it cools. */
        public double strength = 1, grip = 1, life = 1, cools = 1;
    }

    public final GearboxSpec spec;
    /** 1 is new, 0 is broken. */
    public double condition = 1;
    /** Clutch lining or belt; 1 is new. */
    public double lining = 1;
    /** [l] */
    public double oil;
    /** 0 is fresh, 1 has to be changed. */
    public double oilAge;
    public double temperature = 15;
    /** How long it has run [h]. */
    public double hours;
    public int lever;
    /** The gear that is in: 1 and up, {@link #REVERSE} or {@link #NEUTRAL}. */
    public int gear;
    /** Turns of the output for one of the input, below 0 if it turns the other way. 0 lets go of it. */
    public double ratio;
    /** How fast the output still turns by its own weight after it was let go [rpm]. */
    public double coast;
    /** The converter is locked: nothing slips. */
    public boolean locked;

    /** Seconds until the gear is in, and since the last one went in. */
    private double shifting;
    private double since = 10;
    private double inGear;
    private int next;
    /** Share of the speed that is lost in the clutch, converter or belt. */
    private double slip;
    private double torque;
    private double lossKw;
    private boolean overloaded;
    private Trouble trouble = Trouble.NONE;
    private final Set<Event> events = EnumSet.noneOf(Event.class);

    public GearboxSim(GearboxSpec spec) {
        this.spec = spec;
        if (!spec.kind.shifts()) {
            gear = next = lever = 1;
            ratio = spec.speedIn(1);
        }
    }

    // --- the lever ---

    /** Moves the lever to a position; on a box without one, changes the gears for others, which is for the block to allow. */
    public Answer move(int to, double inputRpm) {
        if (condition <= 0) {
            return Answer.BROKEN;
        }
        if (!spec.kind.shifts()) {
            if (to < 1 || to > spec.gears.length) {
                return Answer.NO_SUCH_GEAR;
            }
            lever = gear = next = to;
            ratio = spec.speedIn(to);
            return Answer.DONE;
        }
        if (to < spec.leverFrom() || to > spec.leverTo()) {
            return Answer.NO_SUCH_GEAR;
        }
        if (to == lever) {
            return Answer.ALREADY_THERE;
        }
        if (spec.kind == GearboxSpec.Kind.SEQUENTIAL && Math.abs(to - lever) > 1) {
            return Answer.ONE_AT_A_TIME;
        }
        if (!spec.kind.shiftsItself()) {
            // no synchroniser turns a shaft round: the output has to stand, or to turn that way already
            boolean across = to != NEUTRAL && Math.abs(coast) > STANDING && Math.abs(inputRpm) > 1
                && Math.signum(coast) != Math.signum(inputRpm * spec.speedIn(to));
            if (across) {
                hurt(0.012);
                events.add(Event.GRIND);
                return Answer.GRINDS;
            }
            lever = next = to;
            shifting = spec.kind == GearboxSpec.Kind.SEQUENTIAL ? 0.10 : 0.45 + 0.35 * (1 - condition);
            if (to == NEUTRAL) {
                gear = NEUTRAL;
                shifting = 0;
            }
            return Answer.DONE;
        }
        lever = to;
        return Answer.DONE;
    }

    // --- running ---

    public void step(Conditions c) {
        double in = Math.abs(c.inputRpm), out = in * Math.abs(c.ratio);
        coast = out > Math.abs(coast) || c.ratio != 0 ? c.inputRpm * c.ratio : coast * Math.exp(-c.dt / 1.2);
        since += c.dt;
        inGear = c.ratio != 0 && in > 1 ? inGear + c.dt : 0;
        torque = in > 1 && c.ratio != 0 ? Math.max(0, c.loadKw) / (in * RAD_S) : 0;
        overloaded = torque > spec.maxTorque * c.strength * 1.02;
        if (condition <= 0) {
            gear = NEUTRAL;
            ratio = slip = 0;
            locked = false;
        } else if (spec.kind.shifts()) {
            changeGear(c);
            turn(c, in);
        } else {
            gear = next = lever; // also after a repair
            ratio = Math.copySign(Math.min(Math.abs(spec.speedIn(gear)), limit(c)), spec.speedIn(gear));
        }
        warmAndWear(c, in, out);
        trouble = findTrouble(c, in);
    }

    /** The highest ratio at which nothing turns faster than it may. */
    private static double limit(Conditions c) {
        return c.backwards || Math.abs(c.inputRpm) < 0.01 ? 1e9 : c.maxRpm / Math.abs(c.inputRpm);
    }

    private void changeGear(Conditions c) {
        if (spec.kind.shiftsItself()) {
            next = wanted(c);
            // the valves wait until the output is slow enough to be turned round, or to be locked
            boolean turnsRound = Math.signum(next) != Math.signum(gear) || gear == NEUTRAL;
            if (next != gear && turnsRound && next != NEUTRAL && Math.abs(coast) > STANDING && Math.abs(c.inputRpm) > 1
                && Math.signum(coast) != Math.signum(c.inputRpm * next)) {
                gear = NEUTRAL;
                return;
            }
        } else if (shifting > 0) {
            shifting -= c.dt;
            if (shifting > 0) {
                return;
            }
        }
        if (next == gear) {
            return;
        }
        boolean fromForward = gear > 0;
        gear = next;
        since = 0;
        if (gear == NEUTRAL) {
            return;
        }
        events.add(Event.CLUNK);
        locked = false;
        if (Math.abs(c.inputRpm) > 1) {
            double load = Math.min(2, torque / (spec.maxTorque * c.strength));
            switch (spec.kind) {
                // dogs hit each other every time, harder under load
                case SEQUENTIAL -> hurt((0.00015 + 0.00045 * load) * c.wear / c.life);
                case MANUAL -> hurt(0.00004 * c.wear / c.life);
                case AUTOMATIC -> wearLining((fromForward ? 0.00012 : 0.0002) * (1 + load) * c.wear / c.life);
                default -> {
                }
            }
        }
    }

    /** The gear an automatic would like: as high as the engine can pull. */
    private int wanted(Conditions c) {
        if (lever == PARK || lever == NEUTRAL) {
            return NEUTRAL;
        }
        if (lever == REVERSE) {
            return REVERSE;
        }
        if (spec.kind == GearboxSpec.Kind.CVT) {
            return 1;
        }
        int top = lever == LOW ? 2 : c.signal > 0 ? Math.min(c.signal, spec.gears.length) : spec.gears.length;
        int now = Math.max(1, gear);
        if (gear <= NEUTRAL) {
            return 1;
        }
        if (now > top) {
            return since > 0.6 ? now - 1 : now;
        }
        if (Math.abs(c.inputRpm) < 1) {
            return since > 0.6 ? 1 : now;
        }
        if (c.backwards) {
            return Math.min(now, top);
        }
        if (now > 1 && since > 0.6 && power(c, spec.speedIn(now)) > 0.97 * c.capacityKw) {
            return now - 1;
        }
        boolean settled = since > 1.4 && inGear > 1 && slip < 0.10;
        if (now < top && settled && spec.speedIn(now) < limit(c) * 0.999 && power(c, spec.speedIn(now + 1)) < 0.84 * c.capacityKw) {
            return now + 1;
        }
        return now;
    }

    /** What the engines would have to give at another ratio [kW]. */
    private static double power(Conditions c, double at) {
        return c.otherKw + (c.ratio == 0 ? 0 : Math.max(0, c.loadKw) * Math.min(Math.abs(at), limit(c)) / Math.abs(c.ratio));
    }

    /** How far the clutch, converter or belt lets the output follow. */
    private void turn(Conditions c, double in) {
        double full = goal(c);
        if (full == 0) {
            ratio = slip = 0;
            locked = false;
            return;
        }
        double most = Math.min(Math.abs(full), limit(c)), grip = grip(c);
        if (grip <= 0) {
            ratio = 0;
            slip = 1;
            return;
        }
        double held = most * grip;
        if (!c.backwards && c.ratio != 0 && in > 1 && c.loadKw > 0) {
            double each = c.loadKw / Math.abs(c.ratio);
            // what the friction can hold; then what the engine can pull, which a converter gives way to and a clutch does not
            held = Math.min(held, spec.maxTorque * c.grip * (spec.kind == GearboxSpec.Kind.CVT ? 1.1 : 1.5) * hold() * in * RAD_S / each);
            if (spec.kind.shiftsItself() && c.capacityKw > 0) {
                held = Math.min(held, Math.max(0, 0.96 * c.capacityKw - c.otherKw) / each);
            }
        }
        held = Math.max(held, 0.06 * most);
        double now = Math.signum(ratio) == Math.signum(full) ? Math.abs(ratio) : 0;
        boolean standing = in < 1;
        if (standing && !spec.kind.shiftsItself()) {
            now = held; // in gear while nothing turns: engine and output start together
        } else if (standing) {
            now = 0.15 * most;
        } else if (now == 0) {
            now = 0.10 * held;
        } else if (spec.kind == GearboxSpec.Kind.SEQUENTIAL && now >= 0.75 * held) {
            now = held; // dogs do not slip
        } else {
            now = held < now ? Math.max(held, now - pace(true) * most * c.dt) : Math.min(held, now + pace(false) * most * c.dt);
        }
        now = Math.min(now, limit(c));
        slip = standing ? 0 : Math.max(0, 1 - now / most);
        // two halves of a converter never turn quite alike, until a clutch in it takes hold
        if (spec.kind.shiftsItself() && !standing) {
            locked = slip < 0.06 && since > 1.0 && temperature > 0;
        }
        if (slip < 0.015) {
            slip = 0;
        }
        ratio = Math.copySign(now, full);
    }

    /** The ratio of the gear that is in, or the one to which the belt is on its way. */
    private double goal(Conditions c) {
        if (gear == NEUTRAL) {
            return 0;
        }
        if (spec.kind != GearboxSpec.Kind.CVT) {
            double full = spec.speedIn(gear);
            return spec.kind == GearboxSpec.Kind.AUTOMATIC && !locked ? full * 0.97 : full;
        }
        if (gear == REVERSE) {
            return -1 / spec.reverse;
        }
        double slow = spec.slowest(), fast = lever == LOW ? 0.8 : spec.fastest(), to;
        if (c.signal > 0) {
            to = slow * Math.pow(fast / slow, (c.signal - 1) / 14.0);
        } else if (c.backwards || c.ratio == 0 || c.loadKw <= 0) {
            to = fast;
        } else {
            to = (0.86 * c.capacityKw - c.otherKw) * Math.abs(c.ratio) / c.loadKw;
        }
        return Math.max(slow, Math.min(Math.min(fast, limit(c)), to));
    }

    /** From 0, let go, to 1. */
    private double grip(Conditions c) {
        double grip = 1;
        if (spec.kind == GearboxSpec.Kind.MANUAL) {
            // it bites in the middle of the pedal's way
            double pedal = Math.min(15, c.signal) / 15.0;
            grip = Math.max(0, Math.min(1, (0.80 - pedal) / 0.55));
        }
        if (spec.kind.shiftsItself() && c.usesOil) {
            // the pump draws air when there is too little to press the clutches together
            grip *= Math.max(0, Math.min(1, oil / spec.oilLitres / 0.45));
        }
        return grip;
    }

    /** What is left of the friction. */
    private double hold() {
        return lining <= 0 ? 0.08 : 0.45 + 0.55 * Math.min(1, lining / 0.35);
    }

    /** Share of the way that it moves in a second. */
    private double pace(boolean down) {
        return switch (spec.kind) {
            case MANUAL -> gear > 1 ? 3.0 : 1.1;
            case SEQUENTIAL -> 1.6;
            case AUTOMATIC -> down ? 2.5 : 0.9;
            default -> 0.40;
        };
    }

    private void warmAndWear(Conditions c, double in, double out) {
        double fast = Math.max(in, out) / 256;
        double kw = in > 1 && ratio != 0 ? Math.max(0, c.loadKw) : 0;
        double level = c.usesOil ? oil / spec.oilLitres : 1, dry = Math.max(0, Math.min(1, (0.5 - level) / 0.4));
        double thick = Math.max(0.7, Math.min(4, Math.exp((WARM - temperature) / 60)));
        double teeth = (1 - spec.efficiency) * (1 + (1 - condition)) * (1 + 6 * dry);
        if (spec.kind == GearboxSpec.Kind.MANUAL && gear > 0 && spec.gears[gear - 1] == 1) {
            teeth *= 0.35; // straight through: no teeth carry anything
        }
        double rubbing = in > 1 && ratio != 0 ? kw * Math.min(4, slip / Math.max(0.08, 1 - slip)) : 0;
        lossKw = kw * teeth + spec.stirring * fast * fast * thick * Math.min(1, level) + rubbing;
        double heat = (spec.massKg * 0.55 + (c.usesOil ? oil : spec.oilLitres) * 1.9);
        double air = spec.cooling * c.cools * (c.inWater ? 14 : 1 + 0.2 * Math.sqrt(Math.max(0, c.airSpeed)) + 0.5 * fast);
        // as the exact answer over one step, so that no step can overshoot
        double level0 = c.airTemperature + lossKw / air;
        temperature = level0 + (temperature - level0) * Math.exp(-air / heat * c.dt);

        if (in < 1 || c.wear <= 0) {
            return;
        }
        double pull = torque / (spec.maxTorque * c.strength);
        // teeth last a given number of blows, and that number falls with a high power of how hard the blows are
        double rate = 1 / 144000.0 * fast * (0.05 + (pull <= 1 ? pull * pull * pull : Math.pow(pull, 9)));
        rate *= 1 + 400 * dry * dry + (c.usesOil ? 2 * Math.max(0, oilAge - 0.5) : 0) + (temperature > TOO_HOT ? Math.min(60, (temperature - TOO_HOT)) : 0)
            + 4 * Math.max(0, temperature - 300); // by then the steel has lost its hardness
        hurt(rate * c.wear / c.life * c.dt);
        if (c.usesOil && oil > 0) {
            // twice as fast for every ten degrees too many
            oilAge = Math.min(1, oilAge + fast / 108000 * Math.pow(2, Math.max(0, temperature - 95) / 10) * c.wear * c.dt);
        }
        if (spec.kind.shifts() && rubbing > 0) {
            // a converter slips in oil and only warms it; plates and belts lose what they rub off
            double takes = spec.kind == GearboxSpec.Kind.AUTOMATIC ? 40000 : 1000;
            wearLining(rubbing * c.dt / (takes * spec.maxTorque) * c.wear / c.life);
        }
    }

    private void hurt(double by) {
        if (condition > 0) {
            condition = Math.max(0, condition - by);
            if (condition == 0) {
                events.add(Event.BREAK);
            }
        }
    }

    private void wearLining(double by) {
        lining = Math.max(0, lining - by);
    }

    private Trouble findTrouble(Conditions c, double in) {
        double level = c.usesOil ? oil / spec.oilLitres : 1;
        return condition <= 0 ? Trouble.BROKEN
            : level < 0.1 ? Trouble.NO_OIL
            : temperature > TOO_HOT ? Trouble.OVERHEATED
            : overloaded ? Trouble.OVERLOADED
            : slip > 0.12 && inGear > 3 && in > 1 ? Trouble.SLIPPING
            : spec.kind.hasLining() && lining < 0.12 ? Trouble.LINING_WORN
            : level < 0.5 ? Trouble.LOW_OIL
            : c.usesOil && oilAge > 0.9 ? Trouble.OLD_OIL
            : condition < 0.3 ? Trouble.WORN : Trouble.NONE;
    }

    // --- what there is to see ---

    public Trouble trouble() {
        return trouble;
    }

    /** Torque at the input [kN·m]. */
    public double torque() {
        return torque;
    }

    /** What the box takes for itself [kW]. */
    public double lossKw() {
        return lossKw;
    }

    /** 0: nothing slips; 1: nothing gets through. */
    public double slip() {
        return slip;
    }

    /** The lever has moved, but the gear is not in yet. */
    public boolean shifting() {
        return shifting > 0;
    }

    /** What there was to hear since the last call. */
    public Set<Event> takeEvents() {
        if (events.isEmpty()) {
            return Set.of();
        }
        Set<Event> all = EnumSet.copyOf(events);
        events.clear();
        return all;
    }

    /** What is in, as on a display: P, R, N, D3, 4… */
    public String display() {
        if (!spec.kind.shiftsItself()) {
            return spec.kind.shifts() ? spec.leverName(gear) : "";
        }
        return spec.kind == GearboxSpec.Kind.AUTOMATIC && lever > 0 && gear > 0 ? spec.leverName(lever) + gear : spec.leverName(lever);
    }

    /** On a client, which only shows what the server worked out. */
    public void show(double torque, double lossKw, double slip, Trouble trouble) {
        this.torque = torque;
        this.lossKw = lossKw;
        this.slip = slip;
        this.trouble = trouble;
    }

    /** After it was loaded: the gear goes with the lever. */
    public void restore(int lever, int gear, double ratio) {
        this.lever = Math.max(spec.leverFrom(), Math.min(spec.kind.shifts() ? spec.leverTo() : spec.gears.length, lever));
        this.gear = next = Math.max(REVERSE, Math.min(spec.gears.length, gear));
        this.ratio = Double.isFinite(ratio) ? ratio : 0;
        if (!spec.kind.shifts()) {
            this.lever = this.gear = next = Math.max(1, this.lever);
        }
    }
}
