package com.aeroengines.sim;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

/**
 * One running engine: start-up, spool, temperature, wear and failure. Call {@link #tick} with a fixed step and read
 * the public fields afterwards.
 */
public final class EngineSim {
    public enum Phase {
        OFF,
        /** The starter turns it. */
        CRANKING,
        /** Lit, running up to idle on its own. */
        RUN_UP,
        RUNNING,
        /** Seized or burnt out: needs a repair kit. */
        FAILED
    }

    /** Why the engine isn't running (or would not start). */
    public enum Trouble {
        NONE, NO_FUEL, NO_OXIDIZER, NO_AIR, SUBMERGED, INTAKE_BLOCKED, EXHAUST_BLOCKED, STARTER_EMPTY, OVERLOADED, BROKEN,
        /** No current. */
        NO_ENERGY,
        /** The propellant grain has burnt out, or the xenon bottle is empty. */
        NO_CHARGE,
        /** A ramjet that does not fly fast enough. */
        TOO_SLOW,
        /** Too much air for an ion engine. */
        TOO_DENSE,
        /** The fuel cock is shut. */
        FUEL_CUT,
        /** The carburettor is full of ice. */
        ICED,
        /** Its compressor stalled again and again, until the flame went out. */
        SURGED,
        /** Something went in at the front that should not have. */
        INGESTED;

        /** These need the lever pulled back to 0 before the next start. */
        boolean latches() {
            return this == OVERLOADED || this == NO_AIR || this == SUBMERGED || this == SURGED || this == INGESTED;
        }
    }

    public enum Event {
        CRANK, LIGHT, AFTERBURNER, SHUTDOWN, FLAMEOUT, STALL, FAILURE,
        /** A bang, and flames out of both ends: the air in the compressor turned back. */
        SURGE,
        /** It swallowed something. */
        INGESTION,
        /** It caught fire; the fire went out. */
        FIRE, FIRE_OUT
    }

    /** Below this pressure the flame goes out [atm]. */
    public static final double FLAMEOUT_PRESSURE = 0.12;
    /** Share of the starter battery used per second of cranking, and won back per second of running. */
    public static final double STARTER_DRAIN = 0.08, STARTER_CHARGE = 1.0 / 60;
    /** A rocket's igniter is good for four starts. */
    public static final double IGNITION_COST = 0.25;
    /** Below this a piston engine is cold and hates high power [°C]. */
    public static final double WARM = 40;
    private static final double OVERLOAD_SECONDS = 3;
    /** Speed through the air at which cooling is what the engine was designed for [m/s]. */
    private static final double DESIGN_AIRSPEED = 30;
    /** Cooling left with the cowl flaps (or the thermostat) shut, which they are until the engine is warm. */
    private static final double SHUT_COOLING = 0.35;
    /** Air-cooled cylinders that cool faster than this crack [°C/s]. */
    public static final double SHOCK = 0.5;
    /** Turbines hotter than this times their idle temperature should not be shut down: the oil in their bearings burns to coke. */
    public static final double COKING = 1.18;
    /** How long a compressor takes to catch itself [s]. */
    private static final double SURGE_TIME = 0.5;

    /** What it can do; changes when the engine is found to have been built differently. */
    public EngineSpec spec;

    // ---- state that is saved ----
    public Phase phase = Phase.OFF;
    public Trouble trouble = Trouble.NONE;
    /** Speed as a fraction of 100%: crankshaft, gas generator or turbopump. */
    public double speed;
    /** Cylinder head, coolant or turbine temperature [°C]. */
    public double temperature = 15;
    /** 1 new, 0 destroyed. */
    public double condition = 1;
    /** Starter battery (rockets: igniter), 0..1. */
    public double starter = 1;
    /** What is left of the propellant grain or of the xenon, 0..1. New engines come without. */
    public double charge;
    /** Afterburner, or the extra take-off power, fading in and out, 0..1. */
    public double boost;
    /** The oil in it. */
    public final Oil oil = new Oil();
    /** How smoothly it runs: ice, plugs and the like. */
    public final Running running = new Running();
    /** How much of it is on fire, 0..1. */
    public double fire;
    /** How long it has run in its life [s]. */
    public double seconds;
    private double phaseTime;
    private double overloadTime;
    private boolean latched;
    /** Time until the compressor works again [s], and how many times it stalled of late. */
    public double surge;
    private double surges;
    /** How long it has burnt [s]. */
    private double burning;
    /** How fast its cylinders cool [°C/s]. */
    public double coolsBy;

    // ---- results of the last tick ----
    /** Torque it can give now, as a fraction of the torque at full continuous power. */
    public double torque;
    /** Power really delivered to the shaft [kW]. */
    public double powerKw;
    public double thrustKn;
    public double fuelKgS;
    public double oxidizerKgS;
    /** Current it draws [kW]. */
    public double electricKw;
    /** Coolant boiling away [litres per second]. */
    public double coolantLoss;
    private final Set<Event> events = EnumSet.noneOf(Event.class);
    /** What happened between two ticks. */
    private final Set<Event> pending = EnumSet.noneOf(Event.class);
    private boolean ticking;
    private final Random random = new Random();

    public EngineSim(EngineSpec spec) {
        this.spec = spec;
    }

    public Set<Event> events() {
        return events;
    }

    public boolean isLit() {
        return phase == Phase.RUN_UP || phase == Phase.RUNNING;
    }

    /**
     * Lever position: 0 at idle, 1 at full continuous power. That is at 14 for engines that have more to give in the last notch,
     * and at 15 for the others, so that every notch makes a difference.
     */
    public static double leverFraction(EngineSpec spec, int throttle) {
        return clamp((throttle - 1) / (spec.hasBoost() ? 13.0 : 14.0), 0, 1);
    }

    /** Speed it will settle at with the lever there. */
    public static double speedAt(EngineSpec spec, int throttle) {
        double lever = leverFraction(spec, throttle);
        // Thrust grows with the square of the speed above idle, so this makes the lever linear in thrust.
        double x = spec.family == EngineSpec.Family.JET ? Math.sqrt(lever) : lever;
        return spec.idle + (1 - spec.idle) * x;
    }

    private void raise(Event event) {
        (ticking ? events : pending).add(event);
    }

    /** For tests: the same luck every time. */
    void seed(long seed) {
        random.setSeed(seed);
    }

    public void tick(double dt, Conditions c) {
        ticking = true;
        events.clear();
        events.addAll(pending);
        pending.clear();
        phaseTime += dt;
        if (c.throttle <= 0) {
            latched = false;
        }
        switch (phase) {
            case OFF -> tickOff(dt, c);
            case CRANKING -> tickCranking(dt, c);
            case RUN_UP, RUNNING -> tickLit(dt, c);
            case FAILED -> {
                trouble = Trouble.BROKEN;
                coast(dt);
            }
        }
        if (phase == Phase.RUNNING && spec.family.breathesAir() && spec.family.usesStarter()) {
            starter = Math.min(1, starter + STARTER_CHARGE * dt);
        }
        if (isLit()) {
            seconds += dt;
        }
        tickTemperature(dt, c);
        if (spec.usesOil()) {
            oil.tick(dt, this, c);
        }
        running.tick(dt, this, c);
        tickSurge(dt, c);
        tickHarm(dt, c);
        tickFire(dt, c);
        updateOutput(c);
        ticking = false;
    }

    /**
     * Off although nothing is wrong with it. With a signal it would be starting, or say what is in the way; only a solid motor
     * may be waiting for the signal to go away.
     */
    public boolean lacksSignal() {
        return phase == Phase.OFF && trouble == Trouble.NONE && spec.family != EngineSpec.Family.SOLID;
    }

    /** Puts in a full charge. A solid motor then waits for the lever to go to 0 first, so that it does not go off in one's hands. */
    public void reload() {
        charge = 1;
        trouble = Trouble.NONE;
        latched = spec.family == EngineSpec.Family.SOLID;
    }

    // ------------------------------------------------------------------ phases

    private void tickOff(double dt, Conditions c) {
        coast(dt);
        if (c.throttle <= 0) {
            trouble = Trouble.NONE;
            return;
        }
        if (latched) {
            return;
        }
        trouble = startProblem(c);
        if (trouble != Trouble.NONE) {
            return;
        }
        boolean driven = drivenFastEnough(c);
        double needed = spec.usesOxidizer() ? IGNITION_COST : spec.family.usesStarter() ? STARTER_DRAIN * spec.starterFactor * spec.crankSeconds : 0;
        if (!driven && !c.freeStarter && starter < needed - 1e-6) {
            trouble = Trouble.STARTER_EMPTY;
            return;
        }
        if (spec.usesOxidizer() && !c.freeStarter) {
            starter = Math.max(0, starter - IGNITION_COST);
        }
        enter(Phase.CRANKING);
        raise(Event.CRANK);
    }

    private void tickCranking(double dt, Conditions c) {
        if (c.throttle <= 0) {
            enter(Phase.OFF);
            return;
        }
        Trouble problem = startProblem(c);
        if (problem != Trouble.NONE) {
            trouble = problem;
            enter(Phase.OFF);
            return;
        }
        boolean driven = drivenFastEnough(c);
        if (!driven && spec.family.usesStarter() && !spec.usesOxidizer() && !c.freeStarter) {
            starter -= STARTER_DRAIN * spec.starterFactor * dt;
            if (starter <= 0) {
                starter = 0;
                trouble = Trouble.STARTER_EMPTY;
                enter(Phase.OFF);
                return;
            }
        }
        speed = Math.min(spec.lightOff, speed + spec.lightOff / (spec.crankSeconds * coldFactor()) * dt);
        if (speed >= spec.lightOff - 1e-9) {
            enter(Phase.RUN_UP);
            raise(Event.LIGHT);
        }
    }

    /** Oil is thick in a cold piston engine, so the starter needs longer. */
    private double coldFactor() {
        return spec.family == EngineSpec.Family.PISTON ? 1 + clamp((5 - temperature) / 30, 0, 1) : 1;
    }

    private void tickLit(double dt, Conditions c) {
        if (spec.family.usesCharge()) {
            charge = Math.max(0, charge - dt / spec.chargeSeconds * (spec.family == EngineSpec.Family.SOLID ? 1 : speed));
        }
        if (spec.family == EngineSpec.Family.SOLID) {
            tickSolid(dt);
            return;
        }
        if (c.throttle <= 0) {
            trouble = Trouble.NONE;
            if (isTooHotToStop() && c.overheating) {
                oil.age = Math.min(1, oil.age + 0.08);
                wear(0.002);
            }
            stop(Event.SHUTDOWN);
            return;
        }
        Trouble problem = runProblem(c);
        if (problem != Trouble.NONE) {
            trouble = problem;
            latched = problem.latches();
            if (problem == Trouble.NO_FUEL && spec.usesOxidizer() && c.hasOxidizer && c.overheating) {
                wear(0.15); // for a moment the chamber runs on nearly pure oxygen
            }
            stop(Event.FLAMEOUT);
            return;
        }
        trouble = Trouble.NONE;

        if (phase == Phase.RUN_UP) {
            speed = Math.min(spec.idle, speed + (spec.idle - spec.lightOff) / spec.runUpSeconds * dt);
            if (speed >= spec.idle - 1e-9) {
                enter(Phase.RUNNING);
            }
            return;
        }

        double target = speedAt(spec, c.throttle);
        if (c.overloaded && spec.family.drivesShaft()) {
            overloadTime += dt;
            target = Math.min(target, spec.idle * 0.6);
            if (overloadTime >= OVERLOAD_SECONDS) {
                trouble = Trouble.OVERLOADED;
                latched = true;
                stop(Event.STALL);
                return;
            }
        } else {
            overloadTime = Math.max(0, overloadTime - dt);
        }
        double tau = target > speed ? spec.tauUp * (1 + 1.2 * (1 - speed)) : spec.tauDown;
        speed += (target - speed) * (1 - Math.exp(-dt / tau));

        boolean wantBoost = c.throttle >= 15 && speed > 0.93 && spec.hasBoost();
        if (wantBoost && boost == 0 && spec.afterburner) {
            raise(Event.AFTERBURNER);
        }
        double boostRate = spec.afterburner ? 1.2 : 0.8;
        boost = clamp(boost + (wantBoost ? boostRate : -boostRate * 1.5) * dt, 0, 1);
    }

    /** Nothing puts out a burning grain: not the lever, not water, not a block behind the nozzle. */
    private void tickSolid(double dt) {
        trouble = Trouble.NONE;
        if (phase == Phase.RUN_UP) {
            enter(Phase.RUNNING);
        }
        speed += (1 - speed) * (1 - Math.exp(-dt / spec.tauUp));
        if (charge <= 0) {
            trouble = Trouble.NO_CHARGE;
            stop(Event.SHUTDOWN);
        }
    }

    private void coast(double dt) {
        boost = 0;
        overloadTime = 0;
        double tau = switch (spec.family) {
            case PISTON, ELECTRIC -> 0.5;
            case TURBOSHAFT, JET -> 4;
            case ROCKET, SOLID, PULSEJET, RAMJET, ION -> 0.15;
        };
        speed *= Math.exp(-dt / tau);
        if (speed < 0.002) {
            speed = 0;
        }
    }

    private void stop(Event why) {
        raise(why);
        enter(Phase.OFF);
    }

    private void enter(Phase next) {
        phase = next;
        phaseTime = 0;
        overloadTime = 0;
    }

    private boolean drivenFastEnough(Conditions c) {
        return spec.family == EngineSpec.Family.PISTON && Math.abs(c.drivenRpm) >= 16;
    }

    private Trouble startProblem(Conditions c) {
        Trouble t = runProblem(c);
        if (t != Trouble.NONE) {
            return t;
        }
        if (running.ice > Running.THAWED) {
            return Trouble.ICED;
        }
        return c.exhaustBlocked && spec.exhaustAtTheBack() ? Trouble.EXHAUST_BLOCKED : Trouble.NONE;
    }

    private Trouble runProblem(Conditions c) {
        if (spec.family.usesCurrent() && !c.hasEnergy) {
            return Trouble.NO_ENERGY;
        }
        if (spec.family.usesCharge() && charge <= 0) {
            return Trouble.NO_CHARGE;
        }
        switch (spec.family) {
            case ELECTRIC -> {
                return c.submerged ? Trouble.SUBMERGED : Trouble.NONE;
            }
            case ION -> {
                return c.pressure > FLAMEOUT_PRESSURE ? Trouble.TOO_DENSE : c.exhaustBlocked ? Trouble.EXHAUST_BLOCKED : Trouble.NONE;
            }
            case SOLID -> {
                return Trouble.NONE;
            }
            default -> {
            }
        }
        if (c.fuelCut) {
            return Trouble.FUEL_CUT;
        }
        if (!c.hasFuel) {
            return Trouble.NO_FUEL;
        }
        if (spec.usesOxidizer()) {
            return !c.hasOxidizer ? Trouble.NO_OXIDIZER : c.exhaustBlocked ? Trouble.EXHAUST_BLOCKED : Trouble.NONE;
        }
        if (c.submerged) {
            return Trouble.SUBMERGED;
        }
        if (c.pressure < FLAMEOUT_PRESSURE) {
            return Trouble.NO_AIR;
        }
        if (c.pipesPlugged) {
            return Trouble.EXHAUST_BLOCKED;
        }
        if (running.ice >= Running.CHOKED) {
            return Trouble.ICED;
        }
        if (spec.family.hasIntake()) {
            if (c.intakeBlocked) {
                return Trouble.INTAKE_BLOCKED;
            }
            if (c.exhaustBlocked) {
                return Trouble.EXHAUST_BLOCKED;
            }
        }
        if (spec.minSpeed > 0 && c.airspeed < spec.minSpeed) {
            return Trouble.TOO_SLOW;
        }
        return Trouble.NONE;
    }

    // ------------------------------------------------------------------ heat and wear

    private void tickTemperature(double dt, Conditions c) {
        double target;
        double tau = spec.thermalTau;
        coolantLoss = 0;
        if (!isLit()) {
            target = c.airTemp;
            tau = spec.family == EngineSpec.Family.PISTON ? 120 : 25;
        } else {
            target = switch (spec.family) {
                case PISTON, ELECTRIC -> cooledTemperature(c);
                case TURBOSHAFT, JET -> turbineTemperature(c);
                case ROCKET, SOLID, PULSEJET, RAMJET, ION -> c.airTemp + (spec.tempCont - 15) * (0.5 + 0.5 * speed);
            };
        }
        double change = (target + 60 * fire - temperature) * (1 - Math.exp(-dt / tau));
        temperature += change;
        coolsBy += (-change / dt - coolsBy) * (1 - Math.exp(-dt / 2));

        if (!isLit() || !c.overheating) {
            return;
        }
        if (spec.usesCoolant() && temperature > spec.limitMax) {
            coolantLoss = 5;
        }
        if (phase == Phase.RUNNING) {
            if (temperature > spec.limitMax) {
                wear((spec.burns ? 3 : 1) * (0.002 + 0.06 * (temperature - spec.limitMax) / spec.limitMax) * dt);
            } else if (temperature > spec.limitCont) {
                wear(0.0002 * (temperature - spec.limitCont) / (spec.limitMax - spec.limitCont) * dt);
            }
            if (spec.lifeSeconds > 0) {
                wear(dt / spec.lifeSeconds);
            }
            if (isColdAndPushed(c.throttle)) {
                wear((spec.brittle ? 2.5 : 1) * 0.001 * (0.3 + 0.7 * clamp(c.load, 0, 1)) * dt);
            }
        }
    }

    public boolean isColdAndPushed(int throttle) {
        return spec.family == EngineSpec.Family.PISTON && phase == Phase.RUNNING && temperature < WARM && throttle > 8;
    }

    /** Heat from the power it makes, carried off by the air (through a radiator for the liquid-cooled ones). */
    private double cooledTemperature(Conditions c) {
        // what is lost in the exhaust was burnt all the same, and hot gas stays behind in the cylinders
        double heat = (0.25 + 0.75 * grossFraction(c)) * (1 + 0.8 * c.exhaustLoss);
        if (boost > 0) {
            heat *= 1 + boost * ((spec.tempMax - 15) / (spec.tempCont - 15) / (0.25 + 0.75 * spec.maxPowerKw / spec.powerKw) - 1);
        }
        double flow = spec.staticCooling + (1 - spec.staticCooling) * clamp(Math.abs(c.airspeed) / DESIGN_AIRSPEED, 0, 1.2);
        double cooling = flow * Math.pow(clamp(c.pressure, 0.05, 1.5), 0.4) * c.coolingOpenness;
        if (spec.usesCoolant()) {
            cooling *= 0.25 + 0.75 * clamp(c.coolant * 4, 0, 1);
        }
        double open = c.airTemp + (spec.tempCont - 15) * heat / Math.max(0.05, cooling);
        double comfortable = 0.75 * spec.tempCont;
        if (open >= comfortable) {
            return open;
        }
        return Math.min(comfortable, c.airTemp + (spec.tempCont - 15) * heat / Math.max(0.05, cooling * SHUT_COOLING));
    }

    // ------------------------------------------------------------------ what goes wrong

    /** A turbine that comes straight from hard work wants to idle for a while first. */
    public boolean isTooHotToStop() {
        return spec.canSurge() && phase == Phase.RUNNING && temperature > spec.tempIdle * COKING && spec.usesOil();
    }

    /** The lever was pulled back so far that the cylinders cool faster than is good for them. */
    public boolean isShocked() {
        return phase == Phase.RUNNING && spec.family == EngineSpec.Family.PISTON && spec.cooling == EngineSpec.Cooling.AIR
            && coolsBy > SHOCK && temperature > 110;
    }

    /** Wear from what it breathes and how it is treated, apart from heat. */
    private void tickHarm(double dt, Conditions c) {
        if (!isLit() || !c.overheating) {
            return;
        }
        if (spec.usesOil() && c.usesOil) {
            wear(oil.wear(speed) * dt);
            wear(1.5 * Math.max(0, oil.age - 0.5) * dt / spec.serviceSeconds());
        }
        if (phase != Phase.RUNNING) {
            return;
        }
        if (c.dust > 0 && spec.family.breathesAir()) {
            wear(0.00022 * c.dust * speed * (spec.canSurge() ? 1.5 : 1) * (spec.filtered ? 0.2 : 1) * dt);
        }
        if (isShocked()) {
            wear(0.0004 * (coolsBy - SHOCK) * dt);
        }
    }

    /** How likely its compressor is to stall [1/s]. */
    private double surgeRisk(Conditions c) {
        // air that comes in at an angle breaks away from the blades
        double askew = spec.family == EngineSpec.Family.JET ? clamp((c.sideWind - 18 - 0.6 * Math.max(0, c.airspeed)) / 40, 0, 1) : 0;
        // fuel comes at once, the air only as the rotor speeds up; a worn compressor has no reserve for that
        double slammed = clamp((speedAt(spec, c.throttle) - speed - 0.30) / 0.35, 0, 1) * clamp((0.6 - condition) / 0.5, 0, 1);
        double thin = clamp((0.28 - c.pressure) / 0.16, 0, 1) * (0.05 + 0.25 * boost);
        return (0.8 * askew + 1.5 * slammed + thin) * (0.3 + 0.7 * speed) * (2 - condition);
    }

    private void tickSurge(double dt, Conditions c) {
        surge = Math.max(0, surge - dt);
        surges = Math.max(0, surges - dt / 6);
        if (!spec.canSurge() || phase != Phase.RUNNING || !c.surges || surge > 0) {
            return;
        }
        double risk = surgeRisk(c);
        if (risk > 0 && random.nextDouble() < risk * dt) {
            surge(c.overheating);
        }
    }

    private void surge(boolean wears) {
        surge = SURGE_TIME;
        surges++;
        raise(Event.SURGE);
        speed *= 0.87;
        boost = 0;
        temperature += 90;
        if (wears) {
            wear(0.004);
        }
        if (surges > 3.5 && phase == Phase.RUNNING) {
            surges = 0;
            trouble = Trouble.SURGED;
            latched = true;
            stop(Event.FLAMEOUT);
        }
    }

    /** Something flew into it. @param harm share of its life that it costs */
    public void ingest(double harm, boolean wears) {
        if (!isLit() || speed < 0.15) {
            return;
        }
        raise(Event.INGESTION);
        if (wears) {
            wear(harm);
        }
        if (phase != Phase.RUNNING) {
            return;
        }
        if (harm >= 0.2) {
            trouble = Trouble.INGESTED;
            latched = true;
            stop(Event.FLAMEOUT);
        } else if (spec.canSurge() && harm >= 0.02) {
            surge(false);
        }
    }

    private boolean canBurn() {
        return spec.fuelTankMb > 0 && !spec.usesOxidizer();
    }

    private void tickFire(double dt, Conditions c) {
        if (!c.fires || !canBurn()) {
            fire = 0;
            return;
        }
        if (fire <= 0) {
            burning = 0;
            if (c.submerged || !c.hasFuel || c.fuelCut) {
                return;
            }
            if (events.contains(Event.FAILURE)) {
                if (random.nextDouble() < 0.6) {
                    ignite();
                }
                return;
            }
            if (!isLit() || !c.overheating) {
                return;
            }
            double risk = Math.max(0, 0.2 - condition) / 0.2 / 90;
            if (temperature > spec.limitMax * 1.12) {
                risk += (spec.burns ? 3 : 1) / 60.0;
            }
            if (spec.usesOil() && c.usesOil && oil.film < 0.25 && speed > 0.4) {
                risk += 1 / 90.0; // a bearing glows
            }
            if (risk > 0 && random.nextDouble() < risk * dt) {
                ignite();
            }
            return;
        }
        burning += dt;
        boolean fed = c.hasFuel && !c.fuelCut && c.throttle > 0 && burning < 60;
        double blown = c.submerged ? 5 : c.airspeed > 60 ? 0.2 : c.rain ? 0.06 : 0;
        fire = clamp(fire + ((fed ? 0.10 : -0.07) - blown) * dt, 0, 1);
        if (fire <= 0) {
            raise(Event.FIRE_OUT);
        } else if (c.overheating && phase != Phase.FAILED) {
            wear(0.010 * fire * dt);
        }
    }

    public void ignite() {
        if (fire <= 0 && canBurn()) {
            fire = 0.3;
            raise(Event.FIRE);
        }
    }

    /** @param much 1 puts out any fire. @return whether there was one */
    public boolean extinguish(double much) {
        if (fire <= 0) {
            return false;
        }
        fire = Math.max(0, fire - much);
        if (fire <= 0) {
            raise(Event.FIRE_OUT);
        }
        return true;
    }

    private double turbineTemperature(Conditions c) {
        if (phase == Phase.RUN_UP) {
            // the hot start: the flame is lit before there is much air to cool it
            double done = clamp((speed - spec.lightOff) / (spec.idle - spec.lightOff), 0, 1);
            return done < 0.6 ? spec.tempStart : spec.tempIdle;
        }
        double x = spec.family == EngineSpec.Family.JET ? thrustLevel() : 0.25 * lever() + 0.75 * grossFraction(c);
        double t = spec.tempIdle + (spec.tempCont - spec.tempIdle) * Math.min(1, x) + (spec.tempMax - spec.tempCont) * boost;
        t += (c.airTemp - 15) * 0.9 + 300 * c.exhaustLoss;
        t += Math.max(0, speedAt(spec, c.throttle) - speed) * 120;
        return t + (1 - condition) * 60;
    }

    private void wear(double amount) {
        if (phase == Phase.FAILED) {
            return;
        }
        condition -= amount * spec.wearFactor;
        if (condition <= 0) {
            condition = 0;
            trouble = Trouble.BROKEN;
            raise(Event.FAILURE);
            enter(Phase.FAILED);
        }
    }

    // ------------------------------------------------------------------ output

    /** How far above idle it runs, 0..1. */
    private double lever() {
        return spec.idle >= 1 ? 1 : clamp((speed - spec.idle) / (1 - spec.idle), 0, 1);
    }

    private double thrustLevel() {
        double x = lever();
        return x * x;
    }

    /** Power delivered, as a fraction of full continuous power. */
    private double powerFraction(Conditions c) {
        return torque * clamp(c.load, 0, 1) * speed;
    }

    /** Heat that goes out with the exhaust gas [kW]: about as much as goes to the shaft, and some while it idles. */
    public double exhaustKw() {
        return spec.fuelKgS > 0 ? spec.powerKw * fuelKgS / spec.fuelKgS : 0;
    }

    /** How hot the pipes are that its exhaust leaves through [°C], once they have warmed up. */
    public double exhaustTemperature() {
        if (!isLit()) {
            return 15;
        }
        return switch (spec.family) {
            case PISTON -> spec.fuel == EngineSpec.Fuel.KEROSENE ? 260 + 300 * exhaustKw() / spec.powerKw : 430 + 400 * Math.min(1.1, exhaustKw() / spec.powerKw);
            case TURBOSHAFT, JET -> 0.78 * temperature + 480 * boost * (spec.afterburner ? 1 : 0);
            case PULSEJET, RAMJET -> 500 + 450 * Math.min(1, speed);
            case ROCKET, SOLID -> 350;
            case ELECTRIC, ION -> 15;
        };
    }

    /** Pressure in the intake pipe of a piston engine [atm]: that of the air round it while it stands. */
    public double manifoldPressure(double air) {
        if (!isLit() || spec.family != EngineSpec.Family.PISTON) {
            return air;
        }
        double shut = 0.33 * Math.min(1, air), open = spec.manifold * Math.min(1, air / spec.criticalPressure);
        return shut + Math.max(0, open - shut) * lever() * (1 + 0.12 * boost);
    }

    /** The same with what it takes to push out the exhaust gas. */
    private double grossFraction(Conditions c) {
        return powerFraction(c) / (1 - c.exhaustLoss);
    }

    /** A worn engine gives less: nothing is lost down to half, then up to 40%. */
    public double conditionFactor() {
        return condition >= 0.5 ? 1 : 0.6 + 0.8 * condition;
    }

    /** What thin air leaves of the power. Superchargers and flat rating hold it up to the critical pressure. */
    public static double altitudeFactor(EngineSpec spec, double pressure) {
        if (!spec.family.breathesAir()) {
            return 1;
        }
        double ratio = pressure / spec.criticalPressure;
        if (ratio >= 1) {
            // dense air below sea level helps an engine that isn't held back by its supercharger or gearbox
            return spec.criticalPressure < 1 ? 1 : Math.min(1.05, 1 + (ratio - 1) * 0.1);
        }
        return Math.pow(Math.max(0, ratio), spec.altitudeExponent);
    }

    /** Turbines lose power on hot days. */
    private double hotDay(Conditions c) {
        return spec.family == EngineSpec.Family.TURBOSHAFT || spec.family == EngineSpec.Family.JET
            ? clamp(1 - 0.006 * (c.airTemp - 25), 0.7, 1) : 1;
    }

    private void updateOutput(Conditions c) {
        torque = 0;
        powerKw = 0;
        thrustKn = 0;
        fuelKgS = 0;
        oxidizerKgS = 0;
        electricKw = 0;
        if (!isLit()) {
            return;
        }
        double air = altitudeFactor(spec, c.pressure) * hotDay(c) * conditionFactor() * running.powerFactor(spec, c.carbHeat) * (surge > 0 ? 0.25 : 1);
        if (spec.family == EngineSpec.Family.ION) {
            thrustKn = phase == Phase.RUNNING ? spec.thrustKn * speed * conditionFactor() : 0;
            electricKw = spec.powerKw * speed;
            return;
        }
        if (spec.family == EngineSpec.Family.PULSEJET) {
            // each puff of air is a little denser when the engine flies into it
            double ram = 1 + (spec.maxThrustKn / spec.thrustKn - 1) * clamp(c.airspeed / spec.designSpeed, 0, 1);
            double level = phase == Phase.RUNNING ? speed : speed * speed;
            thrustKn = spec.thrustKn * ram * level * air;
            fuelKgS = spec.fuelKgS * ram * level * altitudeFactor(spec, c.pressure);
            return;
        }
        if (spec.family == EngineSpec.Family.RAMJET) {
            // twice the speed: twice the air, sped up by twice as much
            double mach = clamp(c.airspeed / spec.designSpeed, 0, 1.25);
            thrustKn = spec.thrustKn * mach * mach * speed * air;
            fuelKgS = spec.fuelKgS * mach * speed * altitudeFactor(spec, c.pressure);
            return;
        }
        if (spec.usesOxidizer() || spec.family == EngineSpec.Family.SOLID) {
            double level = phase == Phase.RUNNING ? speed : speed * speed;
            fuelKgS = spec.fuelKgS * level;
            oxidizerKgS = spec.oxidizerKgS * level;
            // the same nozzle gives more when less air pushes back on it
            double full = spec.vacuumThrustKn - (spec.vacuumThrustKn - spec.thrustKn) * clamp(c.pressure, 0, 1.5);
            double lost = (1 - level) * (spec.vacuumThrustKn - spec.thrustKn) * clamp(c.pressure, 0, 1.5);
            thrustKn = Math.max(0, full * level - lost) * conditionFactor();
            return;
        }
        if (spec.family == EngineSpec.Family.JET) {
            if (phase == Phase.RUN_UP) {
                fuelKgS = spec.fuelKgS * spec.idleFuel * 0.7;
                return;
            }
            double x = thrustLevel();
            double dry = spec.thrustKn * (spec.idleThrust + (1 - spec.idleThrust) * x);
            double wet = dry + (spec.maxThrustKn - spec.thrustKn) * boost;
            // the faster it flies, the less the air is sped up on its way through (faster still with the afterburner)
            double jet = spec.exhaustVelocity * wet / Math.max(dry, 1e-6);
            double ram = clamp(1 - Math.max(0, c.airspeed) / jet, 0, 1);
            thrustKn = wet * air * ram;
            fuelKgS = (spec.fuelKgS * (spec.idleFuel + (1 - spec.idleFuel) * x)
                + (spec.maxFuelKgS - spec.fuelKgS) * boost) * Math.min(1, altitudeFactor(spec, c.pressure));
            return;
        }
        if (phase == Phase.RUN_UP) {
            fuelKgS = spec.fuelKgS * spec.idleFuel;
            electricKw = spec.family.usesCurrent() ? 0.01 * spec.powerKw : 0;
            return;
        }
        torque = air * (1 + (spec.maxPowerKw / spec.powerKw - 1) * boost) * (1 - c.exhaustLoss);
        double fraction = powerFraction(c);
        powerKw = spec.powerKw * fraction;
        if (spec.family == EngineSpec.Family.ELECTRIC) {
            electricKw = powerKw / EngineSpec.MOTOR_EFFICIENCY + 0.01 * spec.powerKw * speed;
            return;
        }
        double idleFlow = spec.fuelKgS * spec.idleFuel * (0.6 + 0.4 * speed);
        fuelKgS = idleFlow + (spec.fuelKgS - idleFlow) * Math.min(1, grossFraction(c))
            + (spec.maxFuelKgS - spec.fuelKgS) * boost * clamp(c.load, 0, 1);
    }

    /** Speed of the output shaft [game rpm]. */
    public double shaftRpm() {
        if (!spec.family.drivesShaft() || phase != Phase.RUNNING) {
            return 0;
        }
        // The propeller side of a turbine idles far slower than its gas generator.
        double idleShaft = spec.family == EngineSpec.Family.TURBOSHAFT ? 0.35 : spec.idle;
        return spec.shaftRpm * (idleShaft + (1 - idleShaft) * lever());
    }

    public static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
