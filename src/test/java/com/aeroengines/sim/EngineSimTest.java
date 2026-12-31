package com.aeroengines.sim;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EngineSimTest {
    private static final double DT = 0.05;

    static List<EngineSpec> all() {
        return EngineSpec.ALL;
    }

    static List<EngineSpec> boosted() {
        return EngineSpec.ALL.stream().filter(EngineSpec::hasBoost).toList();
    }

    /** Engines that heat up standing still, because only the wind cools them well. */
    static List<EngineSpec> windCooled() {
        return EngineSpec.ALL.stream().filter(s -> s.family == EngineSpec.Family.PISTON && s.staticCooling < 1).toList();
    }

    static List<EngineSpec> airBreathers() {
        return EngineSpec.ALL.stream().filter(s -> s.family.breathesAir()).toList();
    }

    private static void run(EngineSim sim, Conditions c, double seconds) {
        for (double t = 0; t < seconds - 1e-9; t += DT) {
            sim.tick(DT, c);
        }
    }

    private static Conditions inFlight(int throttle) {
        Conditions c = new Conditions();
        c.throttle = throttle;
        c.airspeed = 30;
        c.load = 1;
        return c;
    }

    /** Where this engine works: a ramjet at the speed it was made for, an ion engine in space. */
    private static Conditions inFlight(EngineSpec spec, int throttle) {
        Conditions c = inFlight(throttle);
        if (spec.family == EngineSpec.Family.RAMJET) {
            c.airspeed = spec.designSpeed;
        } else if (spec.family == EngineSpec.Family.ION) {
            c.pressure = 0;
        }
        return c;
    }

    private static EngineSim fresh(EngineSpec spec) {
        EngineSim sim = new EngineSim(spec);
        sim.charge = spec.family.usesCharge() ? 1 : 0;
        return sim;
    }

    private static EngineSim started(EngineSpec spec) {
        EngineSim sim = fresh(spec);
        run(sim, inFlight(spec, 1), spec.family == EngineSpec.Family.SOLID ? 1 : 40);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase, spec.id);
        return sim;
    }

    @ParameterizedTest
    @MethodSource("all")
    void startsAndIdles(EngineSpec spec) {
        EngineSim sim = fresh(spec);
        Conditions c = inFlight(spec, 1);
        double t = 0;
        while (sim.phase != EngineSim.Phase.RUNNING && t < 60) {
            sim.tick(DT, c);
            t += DT;
        }
        double expected = spec.crankSeconds + spec.runUpSeconds;
        assertEquals(expected, t, 0.5, spec.id + " start time");
        assertEquals(1.0, sim.condition, spec.lifeSeconds > 0 ? 1e-3 : 1e-9, spec.id + " wears out just by starting");
        run(sim, c, 10);
        // a solid motor knows no idle
        assertEquals(spec.family == EngineSpec.Family.SOLID ? 1 : spec.idle, sim.speed, 0.01, spec.id);
    }

    @ParameterizedTest
    @MethodSource("all")
    void staysOffWithoutLeverOrFuel(EngineSpec spec) {
        EngineSim sim = fresh(spec);
        run(sim, inFlight(spec, 0), 5);
        assertEquals(EngineSim.Phase.OFF, sim.phase);
        Conditions dry = inFlight(spec, 8);
        dry.hasFuel = false;
        dry.hasEnergy = false;
        EngineSim.Trouble expected = EngineSim.Trouble.NO_FUEL;
        if (spec.family.usesCurrent()) {
            expected = EngineSim.Trouble.NO_ENERGY;
        } else if (spec.family == EngineSpec.Family.SOLID) {
            sim.charge = 0;
            expected = EngineSim.Trouble.NO_CHARGE;
        }
        run(sim, dry, 5);
        assertEquals(EngineSim.Phase.OFF, sim.phase);
        assertEquals(expected, sim.trouble);
        assertEquals(1.0, sim.starter, 1e-9, "the starter must not run the battery down without fuel");
    }

    /** Only the ramjet cares; the others must not be put out by a craft that rolls backwards. */
    @ParameterizedTest
    @MethodSource("all")
    void windFromBehindPutsNothingOut(EngineSpec spec) {
        EngineSim sim = started(spec);
        Conditions c = inFlight(spec, 5);
        c.airspeed = -6;
        run(sim, c, 3);
        if (spec == EngineSpec.RAMJET) {
            assertEquals(EngineSim.Trouble.TOO_SLOW, sim.trouble);
        } else {
            assertEquals(EngineSim.Phase.RUNNING, sim.phase, spec.id + ": " + sim.trouble);
        }
    }

    @ParameterizedTest
    @MethodSource("all")
    void fullPowerInFlightMatchesTheDataAndDoesNoHarm(EngineSpec spec) {
        EngineSim sim = started(spec);
        boolean solid = spec.family == EngineSpec.Family.SOLID;
        Conditions c = inFlight(spec, 5);
        run(sim, c, solid ? 1 : 120); // warm up first
        c.throttle = spec.hasBoost() ? 14 : 15;
        run(sim, c, solid ? 5 : 600);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase, spec.id);
        assertTrue(sim.temperature < spec.limitCont, spec.id + " runs at " + sim.temperature + " °C, limit " + spec.limitCont);
        assertEquals(spec.lifeSeconds > 0 ? 1 - 760 / spec.lifeSeconds : 1.0, sim.condition, 0.002, spec.id);
        if (spec.family.drivesShaft()) {
            assertEquals(spec.powerKw, sim.powerKw, spec.powerKw * 0.01, spec.id);
            assertEquals(spec.shaftRpm, sim.shaftRpm(), 0.5, spec.id);
        } else {
            if (spec.family != EngineSpec.Family.RAMJET) {
                c.airspeed = 0;
            }
            run(sim, c, 5);
            assertEquals(spec.thrustKn, sim.thrustKn, spec.thrustKn * 0.01, spec.id);
        }
        assertEquals(spec.fuelKgS, sim.fuelKgS, spec.fuelKgS * 0.02, spec.id);
        if (spec.family.usesCurrent()) {
            assertTrue(sim.electricKw > spec.powerKw - 0.01 && sim.electricKw < spec.powerKw * 1.1, spec.id + " draws " + sim.electricKw + " kW");
        } else {
            assertEquals(0, sim.electricKw, spec.id);
        }
    }

    @ParameterizedTest
    @MethodSource("boosted")
    void lastNotchGivesMaximumPowerButWearsTheEngine(EngineSpec spec) {
        EngineSim sim = started(spec);
        Conditions c = inFlight(5);
        run(sim, c, 120);
        c.throttle = 15;
        // the electric motor may give its full power for 90 seconds only
        double time = spec.family == EngineSpec.Family.ELECTRIC ? 90 : 300;
        run(sim, c, time);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase, spec.id);
        if (spec.family.drivesShaft()) {
            assertEquals(spec.maxPowerKw, sim.powerKw, spec.maxPowerKw * 0.01, spec.id);
        } else {
            assertEquals(spec.maxThrustKn * (1 - 30 / (spec.exhaustVelocity * spec.maxThrustKn / spec.thrustKn)), sim.thrustKn,
                spec.maxThrustKn * 0.01, spec.id);
        }
        assertTrue(sim.temperature < spec.limitMax, spec.id + " passes the red line: " + sim.temperature);
        assertTrue(sim.condition > 0.9, spec.id + " worn to " + sim.condition + " in " + time + " s");
    }

    @ParameterizedTest
    @MethodSource("windCooled")
    void pistonEngineOverheatsOnTheGroundAtFullPower(EngineSpec spec) {
        EngineSim sim = started(spec);
        // the small ones can just hold full continuous power standing still, but not take-off power
        Conditions c = inFlight(15);
        c.airspeed = 0;
        double t = 0;
        while (sim.temperature < spec.limitMax && t < 1000) {
            sim.tick(DT, c);
            t += DT;
        }
        assertTrue(t > 20 && t < 400, spec.id + " reaches the red line after " + t + " s");
        run(sim, c, 600);
        // worn out: it breaks down, or loses so much power that it stops getting hotter
        assertTrue(sim.condition < 0.5, spec.id + " " + sim.phase + " " + sim.condition);
        // half power on the ground is fine
        EngineSim careful = started(spec);
        c.throttle = 7;
        run(careful, c, 1200);
        assertEquals(1.0, careful.condition, 1e-3, spec.id + " at half power: " + careful.temperature);
    }

    @Test
    void smallPistonEngineCanWorkOnTheGround() {
        EngineSim sim = started(EngineSpec.BOXER);
        Conditions c = inFlight(5);
        c.airspeed = 0;
        run(sim, c, 60);
        c.throttle = 14;
        run(sim, c, 1800);
        assertTrue(sim.temperature < EngineSpec.BOXER.limitMax && sim.condition > 0.6, sim.temperature + " °C, " + sim.condition);
    }

    /** The thermostat stays shut, so even a V12 that only idles gets warm, and stays below its working temperature. */
    @ParameterizedTest
    @MethodSource("windCooled")
    void pistonEnginesWarmUpAtIdle(EngineSpec spec) {
        EngineSim sim = new EngineSim(spec);
        Conditions c = inFlight(1);
        c.airspeed = 0;
        c.load = 0;
        run(sim, c, 90);
        assertTrue(sim.temperature > EngineSim.WARM, spec.id + " only " + sim.temperature + " °C after a minute and a half");
        run(sim, c, 1200);
        assertTrue(sim.temperature <= 0.75 * spec.tempCont + 1 && sim.condition == 1, spec.id + " idles at " + sim.temperature);
    }

    @ParameterizedTest
    @MethodSource("all")
    void onlyEnginesWithTheirExhaustAtTheBackNeedItClear(EngineSpec spec) {
        EngineSim sim = fresh(spec);
        Conditions c = inFlight(spec, 14);
        c.exhaustBlocked = true;
        run(sim, c, 10);
        boolean runs = !spec.exhaustAtTheBack();
        assertEquals(runs, sim.isLit(), spec.id);
        assertEquals(runs ? EngineSim.Trouble.NONE : EngineSim.Trouble.EXHAUST_BLOCKED, sim.trouble, spec.id);
        assertEquals(spec.family == EngineSpec.Family.PISTON || spec.family == EngineSpec.Family.ELECTRIC || spec == EngineSpec.TURBOPROP,
            !spec.exhaustAtTheBack(), spec.id);
    }

    @ParameterizedTest
    @MethodSource("cooledByWater")
    void liquidCooledEnginesBoilWithoutCoolant(EngineSpec spec) {
        EngineSim sim = started(spec);
        Conditions c = inFlight(8);
        c.coolant = 0;
        run(sim, c, 240);
        assertTrue(sim.condition < 0.9 || sim.phase == EngineSim.Phase.FAILED, spec.id + " condition " + sim.condition);
    }

    static List<EngineSpec> cooledByWater() {
        return EngineSpec.ALL.stream().filter(EngineSpec::usesCoolant).toList();
    }

    @Test
    void coldEngineHatesFullPower() {
        EngineSim warm = started(EngineSpec.RADIAL);
        run(warm, inFlight(5), 120);
        run(warm, inFlight(14), 20);
        EngineSim cold = new EngineSim(EngineSpec.RADIAL);
        Conditions c = inFlight(14);
        c.airTemp = -20;
        cold.temperature = -20;
        run(cold, c, 30);
        assertTrue(cold.condition < warm.condition - 0.005, cold.condition + " vs " + warm.condition);
    }

    @Test
    void altitudeTakesPowerButSuperchargerHoldsIt() {
        assertEquals(0.6, EngineSim.altitudeFactor(EngineSpec.BOXER, 0.6), 1e-9);
        assertEquals(1.0, EngineSim.altitudeFactor(EngineSpec.V12, 0.6), 0.05);
        assertEquals(0.8, EngineSim.altitudeFactor(EngineSpec.RADIAL, 0.6), 1e-9);
        assertEquals(1.0, EngineSim.altitudeFactor(EngineSpec.LARGE_ROCKET, 0.0), 1e-9);
    }

    /** Specific impulse in vacuum [s], from the makers' data. It has to come out of thrust and flow. */
    @Test
    void rocketsGainThrustInVacuumAndNeedNoAir() {
        var impulse = java.util.Map.of(EngineSpec.SMALL_ROCKET, 343.0, EngineSpec.LARGE_ROCKET, 305.0, EngineSpec.HEAVY_ROCKET, 304.0,
            EngineSpec.HYDROGEN_ROCKET, 373.0, EngineSpec.LARGE_HYDROGEN_ROCKET, 452.0);
        for (EngineSpec spec : EngineSpec.ALL) {
            if (!spec.usesOxidizer()) {
                continue;
            }
            EngineSim sim = started(spec);
            Conditions c = inFlight(15);
            c.pressure = 0;
            run(sim, c, 10);
            assertEquals(spec.vacuumThrustKn, sim.thrustKn, spec.vacuumThrustKn * 0.002, spec.id);
            assertTrue(sim.thrustKn > spec.thrustKn, spec.id);
            assertEquals(EngineSim.Phase.RUNNING, sim.phase);
            double isp = sim.thrustKn * 1000 / ((sim.fuelKgS + sim.oxidizerKgS) * 9.80665);
            assertEquals(impulse.get(spec), isp, 8, spec.id);
        }
    }

    @ParameterizedTest
    @MethodSource("airBreathers")
    void flameGoesOutWithoutAir(EngineSpec spec) {
        EngineSim sim = started(spec);
        Conditions c = inFlight(spec, 8);
        c.pressure = 0.05;
        run(sim, c, 1);
        assertEquals(EngineSim.Phase.OFF, sim.phase);
        assertEquals(EngineSim.Trouble.NO_AIR, sim.trouble);
        c.pressure = 1;
        run(sim, c, 5);
        assertEquals(EngineSim.Phase.OFF, sim.phase, "must wait for the lever to go back to 0");
        c.throttle = 0;
        run(sim, c, 1);
        c.throttle = 1;
        run(sim, c, 40);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase);
    }

    // ------------------------------------------------------------------ the odd ones

    @Test
    void rotaryNeedsNoWind() {
        EngineSim sim = started(EngineSpec.ROTARY);
        Conditions c = inFlight(14);
        c.airspeed = 0;
        run(sim, c, 1800);
        assertTrue(sim.temperature < EngineSpec.ROTARY.limitCont, "at " + sim.temperature);
        assertEquals(1.0, sim.condition, 1e-3);
    }

    @Test
    void electricMotorNeedsNoAirAndNoStarter() {
        EngineSim sim = new EngineSim(EngineSpec.ELECTRIC);
        sim.starter = 0;
        Conditions c = inFlight(14);
        c.pressure = 0;
        c.hasFuel = false;
        run(sim, c, 3);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase);
        assertEquals(EngineSpec.ELECTRIC.powerKw, sim.powerKw, 1);
        assertEquals(1.0, sim.condition, 1e-3, "full power right away does it no harm");
        c.hasEnergy = false;
        run(sim, c, 0.2);
        assertEquals(EngineSim.Phase.OFF, sim.phase);
        assertEquals(EngineSim.Trouble.NO_ENERGY, sim.trouble);
    }

    @Test
    void pulsejetWearsOutInAnHourAndLikesSpeed() {
        EngineSim sim = started(EngineSpec.PULSEJET);
        Conditions c = inFlight(15);
        c.airspeed = 0;
        run(sim, c, 10);
        assertEquals(2.2, sim.thrustKn, 0.03);
        c.airspeed = 208; // 750 km/h
        run(sim, c, 1);
        assertEquals(3.53, sim.thrustKn, 0.05);
        run(sim, c, 1800);
        assertEquals(0.5, sim.condition, 0.03, "half of its shutters' life");
        run(sim, c, 1800);
        assertEquals(EngineSim.Phase.FAILED, sim.phase, "left at " + sim.condition);
    }

    @Test
    void ramjetNeedsSpeedAndRelightsByItself() {
        EngineSim sim = new EngineSim(EngineSpec.RAMJET);
        Conditions c = inFlight(15);
        run(sim, c, 5);
        assertEquals(EngineSim.Phase.OFF, sim.phase);
        assertEquals(EngineSim.Trouble.TOO_SLOW, sim.trouble);
        c.airspeed = 111; // half of the speed it was made for
        run(sim, c, 8);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase, "the lever was never put back");
        assertEquals(15.7 / 4, sim.thrustKn, 0.1);
        c.airspeed = 222;
        run(sim, c, 3);
        assertEquals(15.7, sim.thrustKn, 0.2);
        c.airspeed = 20;
        run(sim, c, 1);
        assertEquals(EngineSim.Trouble.TOO_SLOW, sim.trouble);
        assertEquals(0, sim.thrustKn);
    }

    @Test
    void solidMotorBurnsForFifteenSecondsWhateverTheLeverSays() {
        EngineSim sim = new EngineSim(EngineSpec.SOLID);
        Conditions c = inFlight(1);
        run(sim, c, 2);
        assertEquals(EngineSim.Trouble.NO_CHARGE, sim.trouble);
        sim.reload();
        run(sim, c, 1);
        assertEquals(EngineSim.Phase.OFF, sim.phase, "must not go off while it is being loaded");
        c.throttle = 0;
        run(sim, c, 1);
        c.throttle = 1;
        run(sim, c, 1);
        assertEquals(4.45, sim.thrustKn, 0.05);
        c.throttle = 0;
        c.submerged = true;
        c.exhaustBlocked = true;
        run(sim, c, 10);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase);
        assertEquals(4.45, sim.thrustKn, 0.05);
        run(sim, c, 6);
        assertEquals(EngineSim.Phase.OFF, sim.phase);
        assertEquals(0, sim.thrustKn);
        assertEquals(0, sim.charge);
    }

    @Test
    void ionEngineWorksOnlyNearVacuum() {
        EngineSim sim = fresh(EngineSpec.ION);
        Conditions c = inFlight(15);
        run(sim, c, 3);
        assertEquals(EngineSim.Trouble.TOO_DENSE, sim.trouble);
        c.pressure = 0;
        run(sim, c, 20);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase);
        assertEquals(0.0054, sim.thrustKn, 1e-4);
        double before = sim.charge;
        run(sim, c, 360);
        assertEquals(0.1, before - sim.charge, 0.002, "a bottle lasts an hour");
    }

    @Test
    void theF1HasNoThrottle() {
        EngineSim sim = started(EngineSpec.HEAVY_ROCKET);
        run(sim, inFlight(1), 5);
        assertEquals(EngineSpec.HEAVY_ROCKET.thrustKn, sim.thrustKn, 70);
    }

    @Test
    void overloadStallsAfterAMoment() {
        EngineSim sim = started(EngineSpec.BOXER);
        Conditions c = inFlight(10);
        c.overloaded = true;
        run(sim, c, 2);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase);
        run(sim, c, 2);
        assertEquals(EngineSim.Phase.OFF, sim.phase);
        assertEquals(EngineSim.Trouble.OVERLOADED, sim.trouble);
    }

    @Test
    void starterRunsDownAndRecharges() {
        EngineSim sim = new EngineSim(EngineSpec.TURBOFAN);
        Conditions c = inFlight(1);
        int starts = 0;
        for (int i = 0; i < 10; i++) {
            c.throttle = 1;
            run(sim, c, 7);
            if (sim.isLit()) {
                starts++;
            }
            c.throttle = 0;
            run(sim, c, 60);
        }
        assertEquals(2, starts, "a full battery is good for two starts of the big fan");
        c.throttle = 1;
        run(sim, c, 1);
        assertEquals(EngineSim.Trouble.STARTER_EMPTY, sim.trouble);
        sim.starter = 1;
        run(sim, c, 100);
        assertEquals(1.0, sim.starter, 0.01, "charged by running");
    }

    @Test
    void shaftTurnedFromOutsideStartsAnEngineWithAFlatBattery() {
        EngineSim sim = new EngineSim(EngineSpec.V12);
        sim.starter = 0;
        Conditions c = inFlight(1);
        run(sim, c, 5);
        assertEquals(EngineSim.Phase.OFF, sim.phase);
        c.drivenRpm = 32;
        run(sim, c, 6);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase);
    }

    @Test
    void afterburnerDrinksFuel() {
        EngineSim sim = started(EngineSpec.TURBOJET);
        Conditions c = inFlight(14);
        run(sim, c, 20);
        double dry = sim.fuelKgS;
        c.throttle = 15;
        run(sim, c, 5);
        assertEquals(1.33 / 0.546, sim.fuelKgS / dry, 0.05);
    }

    @Test
    void jetThrustFadesWithSpeed() {
        EngineSim fan = started(EngineSpec.TURBOFAN);
        Conditions c = inFlight(14);
        c.airspeed = 0;
        run(fan, c, 30);
        double still = fan.thrustKn;
        c.airspeed = 160;
        run(fan, c, 1);
        assertEquals(0.5, fan.thrustKn / still, 0.03);
    }

    @Test
    void rulesCanBeSwitchedOff() {
        EngineSim sim = new EngineSim(EngineSpec.RADIAL);
        sim.starter = 0;
        Conditions c = inFlight(15);
        c.airspeed = 0;
        c.overheating = false;
        c.freeStarter = true;
        run(sim, c, 1200);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase);
        assertEquals(1.0, sim.condition, 1e-9);
    }

    @ParameterizedTest
    @MethodSource("all")
    void soundNamesAreComplete(EngineSpec spec) {
        assertFalse(EngineVoice.of(spec).isEmpty());
        for (String name : new String[]{SoundNames.starter(spec), SoundNames.ignition(spec), SoundNames.stop(spec, true), SoundNames.stop(spec, false)}) {
            assertTrue(name == null || SoundNames.all().contains(name), spec.id + ": " + name);
        }
    }
}
