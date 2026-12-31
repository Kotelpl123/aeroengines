package com.aeroengines.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Oil, ice, plugs, compressor stalls, dirt and fire. */
class TroublesTest {
    private static final double DT = 0.05;
    private final Conditions c = new Conditions();
    private final Set<EngineSim.Event> seen = EnumSet.noneOf(EngineSim.Event.class);

    static List<EngineSpec> oiled() {
        return EngineSpec.ALL.stream().filter(EngineSpec::usesOil).toList();
    }

    private EngineSim running(EngineSpec spec, int throttle) {
        EngineSim sim = new EngineSim(spec);
        sim.seed(1);
        c.load = 1;
        c.airspeed = 30;
        c.throttle = 1;
        run(sim, 90 + spec.crankSeconds + spec.runUpSeconds);
        assertEquals(EngineSim.Phase.RUNNING, sim.phase, spec.id);
        c.throttle = throttle;
        return sim;
    }

    private void run(EngineSim sim, double seconds) {
        for (int i = 0; i < seconds / DT; i++) {
            sim.tick(DT, c);
            seen.addAll(sim.events());
        }
    }

    @Test
    void whatTurnsHasOil() {
        for (EngineSpec spec : EngineSpec.ALL) {
            boolean turns = spec.family == EngineSpec.Family.PISTON || spec.canSurge();
            assertEquals(turns, spec.usesOil(), spec.id);
            assertEquals(turns, spec.inertia > 0, spec.id);
        }
    }

    @ParameterizedTest
    @MethodSource("oiled")
    void aHealthyEngineHasItsOilPressure(EngineSpec spec) {
        EngineSim sim = running(spec, 14);
        double idle = sim.oil.pressure;
        assertFalse(sim.oil.isLow(spec, sim.speed), "at idle: " + idle);
        run(sim, 900);
        assertEquals(spec.oilBar, sim.oil.pressure, spec.oilBar * 0.2, spec.id);
        assertEquals(spec.oilTemp, sim.oil.temperature, 25, spec.id);
        assertTrue(sim.oil.film > 0.99);
        assertTrue(sim.oil.level > 0.9 && sim.oil.level < 1, "level " + sim.oil.level);
        assertTrue(sim.condition > 0.99, "condition " + sim.condition);
    }

    @ParameterizedTest
    @MethodSource("oiled")
    void withoutOilItSeizes(EngineSpec spec) {
        EngineSim sim = running(spec, 13);
        run(sim, 60);
        double before = sim.condition;
        sim.oil.level = 0;
        run(sim, 6);
        assertTrue(sim.oil.isLow(spec, sim.speed), "pressure " + sim.oil.pressure);
        assertTrue(sim.condition > before - 0.06, "it lives a few seconds on what is left in the bearings: " + sim.condition);
        run(sim, 170);
        assertEquals(EngineSim.Phase.FAILED, sim.phase, "condition " + sim.condition);
    }

    @Test
    void anIdlingEngineLastsLongerWithoutOil() {
        EngineSim sim = running(EngineSpec.BOXER, 1);
        sim.oil.level = 0;
        run(sim, 90);
        assertTrue(sim.condition > 0.5 && sim.condition < 0.95, "condition " + sim.condition);
    }

    @Test
    void theServerCanDoWithoutOil() {
        c.usesOil = false;
        EngineSim sim = running(EngineSpec.V12, 13);
        sim.oil.level = 0;
        run(sim, 120);
        assertEquals(1, sim.oil.level);
        assertTrue(sim.condition > 0.99);
    }

    @Test
    void coldOilIsThickAndSlow() {
        EngineSim warm = new EngineSim(EngineSpec.RADIAL), cold = new EngineSim(EngineSpec.RADIAL);
        warm.oil.temperature = 75;
        warm.temperature = 150;
        cold.oil.temperature = -20;
        cold.temperature = -20;
        c.throttle = 1;
        run(warm, 8);
        c.airTemp = -20;
        run(cold, 9);
        assertTrue(cold.oil.pressure < warm.oil.pressure, "after a few seconds: " + cold.oil.pressure + " / " + warm.oil.pressure);
        run(cold, 40);
        assertTrue(cold.oil.pressure > warm.oil.pressure * 1.1, "later: " + cold.oil.pressure + " / " + warm.oil.pressure);
    }

    @Test
    void oilIsUsedUpAndTurnsBlack() {
        c.oilScale = 10;
        EngineSim sim = running(EngineSpec.ROTARY, 14);
        run(sim, 600);
        assertEquals(1 - 10 * 6 / 24.0 / 6, sim.oil.level, 0.08, "ten minutes at ten times the pace");
        assertTrue(sim.oil.age > 0.05);
        double age = sim.oil.age;
        double in = sim.oil.pour(1);
        assertEquals(1, sim.oil.level, 1e-9);
        assertTrue(sim.oil.age < age * (1 - in) + 1e-9, "fresh oil thins it out");
        assertEquals(1, sim.oil.drain(5), 1e-9);
        assertEquals(0, sim.oil.level, 1e-9);
    }

    @Test
    void iceGrowsInColdWetAirAndHeatMeltsIt() {
        assertTrue(Running.icing(6, 1) > 0.9);
        assertEquals(0, Running.icing(6, 0.2), "dry");
        assertEquals(0, Running.icing(30, 1), "warm");
        assertEquals(0, Running.icing(-20, 1), "frost holds no water");
        c.airTemp = 6;
        EngineSim sim = running(EngineSpec.BOXER, 3);
        c.humidity = 0.9;
        run(sim, 120);
        double ice = sim.running.ice;
        assertTrue(ice > 0.35 && ice < 0.9, "after two minutes " + ice);
        assertTrue(sim.running.roughness > 0.05);
        c.carbHeat = true;
        run(sim, 14);
        assertEquals(0, sim.running.ice, 1e-9);
        c.carbHeat = false;
        run(sim, 400);
        assertEquals(EngineSim.Trouble.ICED, sim.trouble);
        assertFalse(sim.isLit());
        run(sim, 60);
        assertTrue(sim.isLit(), "it thaws by itself");
    }

    @Test
    void fullPowerAndInjectionDoNotFreeze() {
        c.airTemp = 6;
        EngineSim sim = running(EngineSpec.BOXER, 14);
        c.humidity = 1;
        run(sim, 600);
        assertTrue(sim.running.ice < 0.45, "at full power " + sim.running.ice);
        EngineSim diesel = running(EngineSpec.DIESEL, 3);
        run(diesel, 600);
        assertEquals(0, diesel.running.ice);
    }

    @Test
    void longIdlingFoulsThePlugs() {
        EngineSim sim = running(EngineSpec.RADIAL, 1);
        run(sim, 400);
        assertTrue(sim.running.fouling > 0.9, "fouled " + sim.running.fouling);
        c.throttle = 14;
        run(sim, 5);
        assertTrue(sim.running.roughness > 0.2, "it misses at first");
        run(sim, 25);
        assertEquals(0, sim.running.fouling, 1e-9);
        assertTrue(sim.running.roughness < 0.05);
    }

    @Test
    void upsideDownAFloatStarvesTheEngine() {
        EngineSim boxer = running(EngineSpec.BOXER, 14);
        run(boxer, 20);
        double power = boxer.powerKw;
        c.upsideDown = true;
        run(boxer, 1);
        assertTrue(boxer.powerKw > 0.9 * power, "what is in the float chamber still burns");
        run(boxer, 5);
        assertTrue(boxer.powerKw < 0.2 * power);
        assertTrue(boxer.oil.isLow(boxer.spec, boxer.speed), "its oil is in the wrong place too");
        c.upsideDown = false;
        run(boxer, 4);
        assertTrue(boxer.powerKw > 0.8 * power);
        EngineSim diesel = running(EngineSpec.DIESEL, 14);
        run(diesel, 20);
        power = diesel.powerKw;
        c.upsideDown = true;
        run(diesel, 20);
        assertEquals(power, diesel.powerKw, 0.05 * power);
    }

    @Test
    void windAcrossTheIntakeStallsTheCompressor() {
        EngineSim sim = running(EngineSpec.TURBOJET, 13);
        run(sim, 20);
        assertFalse(seen.contains(EngineSim.Event.SURGE));
        c.airspeed = 0;
        c.sideWind = 45;
        run(sim, 30);
        assertTrue(seen.contains(EngineSim.Event.SURGE));
        assertEquals(EngineSim.Trouble.SURGED, sim.trouble);
        assertFalse(sim.isLit());
        c.sideWind = 0;
        c.throttle = 0;
        run(sim, 1);
        c.throttle = 5;
        run(sim, 40);
        assertTrue(sim.isLit(), "it can be lit again");
    }

    @Test
    void aGoodCompressorStandsAQuickLever() {
        EngineSim good = running(EngineSpec.TURBOFAN, 14);
        run(good, 20);
        assertFalse(seen.contains(EngineSim.Event.SURGE));
        for (int i = 0; i < 6 && !seen.contains(EngineSim.Event.SURGE); i++) {
            EngineSim worn = running(EngineSpec.TURBOFAN, 14);
            worn.seed(i);
            worn.condition = 0.2;
            c.fires = false;
            run(worn, 20);
        }
        assertTrue(seen.contains(EngineSim.Event.SURGE), "a worn one does not");
    }

    @Test
    void birdsHurt() {
        EngineSim sim = running(EngineSpec.TURBOJET, 13);
        run(sim, 10);
        sim.ingest(0.05, true);
        double thrust = sim.thrustKn;
        run(sim, DT);
        assertTrue(sim.events().contains(EngineSim.Event.INGESTION) && sim.events().contains(EngineSim.Event.SURGE), sim.events().toString());
        assertTrue(sim.thrustKn < 0.5 * thrust);
        assertEquals(0.95, sim.condition, 0.01);
        run(sim, 5);
        assertTrue(sim.isLit());
        sim.ingest(0.3, true);
        run(sim, DT);
        assertEquals(EngineSim.Trouble.INGESTED, sim.trouble);
        assertFalse(sim.isLit());
    }

    @Test
    void sandGrindsAndAFilterHelps() {
        c.dust = 1;
        EngineSim open = running(EngineSpec.TURBOSHAFT, 14);
        run(open, 300);
        EngineSpec with = EngineSpec.TURBOSHAFT.tuned(Tuning.of(EngineSpec.TURBOSHAFT, java.util.Map.of(), 0.8, List.of(Upgrade.AIR_FILTER)));
        EngineSim filtered = running(with, 14);
        run(filtered, 300);
        assertEquals(0.90, open.condition, 0.02);
        assertTrue(1 - filtered.condition < 0.4 * (1 - open.condition), "with a filter " + filtered.condition);
    }

    @Test
    void cylindersCrackWhenTheyCoolAtOnce() {
        EngineSim sim = running(EngineSpec.RADIAL, 14);
        run(sim, 400);
        assertFalse(sim.isShocked());
        double before = sim.condition;
        c.airspeed = 60;
        c.throttle = 1;
        run(sim, 10);
        assertTrue(sim.isShocked(), "cools by " + sim.coolsBy);
        run(sim, 60);
        assertFalse(sim.isShocked(), "cools by " + sim.coolsBy);
        assertTrue(sim.condition < before - 0.0005 && sim.condition > before - 0.05, "it cost " + (before - sim.condition));
    }

    @Test
    void aTurbineWantsToCoolDownFirst() {
        EngineSim sim = running(EngineSpec.TURBOPROP, 14);
        run(sim, 60);
        assertTrue(sim.isTooHotToStop());
        c.throttle = 1;
        run(sim, 120);
        assertFalse(sim.isTooHotToStop(), sim.temperature + " °C");
        double condition = sim.condition, age = sim.oil.age;
        c.throttle = 0;
        run(sim, DT);
        assertEquals(condition, sim.condition, 1e-4);
        assertEquals(age, sim.oil.age, 1e-3);
    }

    @Test
    void aFireLivesOnFuel() {
        EngineSim sim = running(EngineSpec.V12, 10);
        sim.ignite();
        run(sim, DT);
        assertTrue(sim.events().contains(EngineSim.Event.FIRE));
        run(sim, 8);
        assertTrue(sim.fire > 0.9 && sim.condition < 0.99);
        c.fuelCut = true;
        run(sim, 5);
        assertTrue(sim.fire > 0 && !sim.isLit());
        assertEquals(EngineSim.Trouble.FUEL_CUT, sim.trouble);
        run(sim, 12);
        assertEquals(0, sim.fire);
        assertTrue(seen.contains(EngineSim.Event.FIRE_OUT));
        c.fuelCut = false;
        sim.ignite();
        assertTrue(sim.extinguish(1));
        assertEquals(0, sim.fire);
        assertFalse(sim.extinguish(1));
    }

    @Test
    void noFireLastsForEver() {
        EngineSim sim = running(EngineSpec.BOXER, 14);
        sim.ignite();
        run(sim, 100);
        assertEquals(0, sim.fire);
        assertTrue(sim.condition < 0.6, "it cost " + (1 - sim.condition));
    }

    @Test
    void theManifoldGaugeFollowsTheLever() {
        EngineSim sim = new EngineSim(EngineSpec.V12);
        assertEquals(1, sim.manifoldPressure(1), 1e-9);
        sim = running(EngineSpec.V12, 1);
        assertEquals(0.33, sim.manifoldPressure(1), 0.02);
        c.throttle = 15;
        run(sim, 20);
        assertEquals(2.3, sim.manifoldPressure(1), 0.1, "the Merlin's 67 inches");
        assertTrue(sim.manifoldPressure(0.5) > 2.2, "its supercharger holds it up");
        EngineSim small = running(EngineSpec.BOXER, 15);
        run(small, 20);
        assertTrue(small.manifoldPressure(0.5) < 0.6);
    }
}
