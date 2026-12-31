package com.aeroengines.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aeroengines.sim.GearboxSim.Answer;
import com.aeroengines.sim.GearboxSim.Event;
import com.aeroengines.sim.GearboxSim.Trouble;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GearboxSimTest {
    /** An engine, a gearbox and something on the output that takes power in step with its speed, as blocks of Create do. */
    private static final class Rig {
        final GearboxSim box;
        final GearboxSim.Conditions c = new GearboxSim.Conditions();
        /** What hangs on the output, per rpm [kW]. */
        double perRpm;
        boolean stalled;
        double hottest;
        final Set<Event> heard = EnumSet.noneOf(Event.class);

        Rig(GearboxSpec spec, double rpm, double capacityKw) {
            box = new GearboxSim(spec);
            box.oil = spec.oilLitres;
            box.temperature = GearboxSim.WARM;
            c.inputRpm = rpm;
            c.capacityKw = capacityKw;
        }

        Rig load(double kwAtInputSpeed) {
            perRpm = kwAtInputSpeed / Math.abs(c.inputRpm);
            return this;
        }

        double out() {
            return c.inputRpm * c.ratio;
        }

        Rig run(double seconds) {
            for (int i = 0; i < Math.round(seconds / c.dt); i++) {
                c.ratio = box.ratio;
                c.loadKw = perRpm * Math.abs(out());
                stalled = c.loadKw + c.otherKw > c.capacityKw;
                box.step(c);
                heard.addAll(box.takeEvents());
                hottest = Math.max(hottest, box.temperature);
                assertTrue(Double.isFinite(box.ratio) && Double.isFinite(box.temperature), "numbers ran away");
                assertTrue(Math.abs(c.inputRpm * box.ratio) <= c.maxRpm + 1e-6, "too fast: " + c.inputRpm * box.ratio);
            }
            return this;
        }
    }

    @Test
    void everyBoxHasSensibleNumbers() {
        Set<String> ids = new HashSet<>();
        for (GearboxSpec spec : GearboxSpec.ALL) {
            assertTrue(ids.add(spec.id), spec.id);
            assertEquals(spec, GearboxSpec.byId(spec.id));
            assertTrue(spec.massKg > 5 && spec.massKg < 100, spec.id + " needs no crane");
            assertTrue(spec.efficiency > 0.85 && spec.efficiency < 1 && spec.oilLitres > 0 && spec.cooling > 0 && spec.maxTorque > 0, spec.id);
            for (int i = 1; i < spec.gears.length; i++) {
                assertEquals(spec.kind.shifts(), spec.gears[i] < spec.gears[i - 1], spec.id + ": gears in order");
            }
            assertEquals(spec.kind.shifts(), spec.reverse > 0, spec.id);
            assertTrue(spec.leverTo() >= spec.leverFrom());
        }
    }

    @Test
    void aManualTurnsTheOutputByTheRatioOfItsGear() {
        Rig rig = new Rig(GearboxSpec.MANUAL, 128, 1000).load(100).run(1);
        assertEquals(0, rig.out(), "it starts in neutral");
        for (int gear = 1; gear <= 5; gear++) {
            assertEquals(Answer.DONE, rig.box.move(gear, rig.c.inputRpm));
            rig.run(4);
            assertEquals(128 / GearboxSpec.MANUAL.gears[gear - 1], rig.out(), 0.5, "gear " + gear);
            assertEquals(0, rig.box.slip());
        }
        assertTrue(rig.heard.contains(Event.CLUNK));
        rig.box.move(GearboxSim.NEUTRAL, 128);
        rig.run(0.1);
        assertEquals(0, rig.out());
    }

    @Test
    void theClutchTakesUpTheOutputGently() {
        Rig rig = new Rig(GearboxSpec.MANUAL, 128, 1000).load(100);
        rig.box.move(1, 128);
        double before = 0;
        int steps = 0;
        for (int i = 0; i < 60; i++) {
            rig.run(0.05);
            assertTrue(rig.out() >= before - 1e-9 && rig.out() - before < 8, "a jump from " + before + " to " + rig.out());
            steps += rig.out() > before ? 1 : 0;
            before = rig.out();
        }
        assertTrue(steps > 10, "in " + steps + " steps");
        assertTrue(rig.box.lining < 1, "that costs some of the lining");
        assertTrue(rig.box.lining > 0.995, "but not much: " + rig.box.lining);
    }

    @Test
    void thePedalLetsGoOfTheOutput() {
        Rig rig = new Rig(GearboxSpec.MANUAL, 128, 1000).load(100);
        rig.box.move(2, 128);
        rig.run(4);
        double full = rig.out();
        rig.c.signal = 15;
        rig.run(0.2);
        assertEquals(0, rig.out());
        rig.c.signal = 7; // where it bites
        rig.run(4);
        assertTrue(rig.out() > 0.2 * full && rig.out() < 0.9 * full, "half a pedal: " + rig.out() + " of " + full);
        assertEquals(Trouble.SLIPPING, rig.box.trouble());
        double worn = rig.box.lining;
        rig.run(20);
        assertTrue(rig.box.lining < worn, "riding the clutch wears it");
        rig.c.signal = 0;
        rig.run(4);
        assertEquals(full, rig.out(), 0.5);
    }

    @Test
    void reverseGrindsWhileTheOutputStillTurns() {
        for (GearboxSpec spec : new GearboxSpec[]{GearboxSpec.MANUAL, GearboxSpec.SEQUENTIAL}) {
            Rig rig = new Rig(spec, 200, 1000).load(50);
            rig.box.move(1, 200);
            rig.run(4);
            rig.box.move(GearboxSim.NEUTRAL, 200);
            rig.run(0.2);
            double before = rig.box.condition;
            assertEquals(Answer.GRINDS, rig.box.move(GearboxSim.REVERSE, 200), spec.id);
            assertEquals(Set.of(Event.GRIND), rig.box.takeEvents());
            assertTrue(rig.box.condition < before - 0.01);
            assertEquals(GearboxSim.NEUTRAL, rig.box.lever);
            rig.run(5);
            assertEquals(Answer.DONE, rig.box.move(GearboxSim.REVERSE, 200), spec.id);
            rig.run(4);
            assertEquals(-200 / spec.reverse, rig.out(), 0.5, spec.id);
        }
    }

    @Test
    void aSequentialGoesThroughItsGearsOneByOneAndFast() {
        Rig rig = new Rig(GearboxSpec.SEQUENTIAL, 100, 1000).load(100);
        assertEquals(Answer.ONE_AT_A_TIME, rig.box.move(2, 100));
        rig.box.move(1, 100);
        rig.run(3);
        for (int gear = 2; gear <= 6; gear++) {
            assertEquals(Answer.DONE, rig.box.move(gear, 100));
            rig.run(0.25);
            assertEquals(100 / GearboxSpec.SEQUENTIAL.gears[gear - 1], rig.out(), 0.5, "gear " + gear + " within a quarter of a second");
        }
        assertEquals(Answer.NO_SUCH_GEAR, rig.box.move(7, 100));
        double synchronised = wearOfShifts(GearboxSpec.MANUAL), dogs = wearOfShifts(GearboxSpec.SEQUENTIAL);
        assertTrue(dogs > 3 * synchronised, "dogs wear more: " + dogs + " and " + synchronised);
    }

    private static double wearOfShifts(GearboxSpec spec) {
        Rig rig = new Rig(spec, 128, 1000).load(300);
        rig.box.move(1, 128);
        rig.run(3);
        double before = rig.box.condition;
        for (int i = 0; i < 50; i++) {
            rig.box.move(1 + (i + 1) % 2, 128);
            rig.run(1);
        }
        return before - rig.box.condition;
    }

    @Test
    void anAutomaticClimbsAsHighAsTheEnginePulls() {
        Rig light = new Rig(GearboxSpec.AUTOMATIC, 100, 400).load(100);
        light.box.move(GearboxSim.DRIVE, 100);
        light.run(25);
        assertEquals(6, light.box.gear);
        assertEquals(100 / 0.691, light.out(), 1.5);
        assertTrue(light.box.locked);
        assertEquals("D6", light.box.display());

        Rig heavy = new Rig(GearboxSpec.AUTOMATIC, 100, 400).load(400);
        heavy.box.move(GearboxSim.DRIVE, 100);
        heavy.run(25);
        assertEquals(3, heavy.box.gear, "1.143 would take 350 kW, more than 84%");
        assertFalse(heavy.stalled);
        // up a hill, then down again
        heavy.load(620);
        heavy.run(10);
        assertEquals(2, heavy.box.gear);
        heavy.load(100);
        heavy.run(15);
        assertEquals(6, heavy.box.gear);
    }

    @Test
    void anAutomaticDoesNotHunt() {
        for (double load = 40; load < 1500; load += 35) {
            Rig rig = new Rig(GearboxSpec.AUTOMATIC, 100, 400).load(load);
            rig.box.move(GearboxSim.DRIVE, 100);
            rig.run(25);
            int gear = rig.box.gear;
            rig.heard.clear();
            rig.run(30);
            assertEquals(gear, rig.box.gear);
            assertFalse(rig.heard.contains(Event.CLUNK), "keeps shifting at " + load + " kW");
        }
    }

    @Test
    void theConverterSlipsInsteadOfStallingTheEngine() {
        Rig rig = new Rig(GearboxSpec.AUTOMATIC, 100, 150).load(1200); // first gear would take 288
        rig.box.move(GearboxSim.DRIVE, 100);
        rig.run(30);
        assertFalse(rig.stalled);
        assertEquals(1, rig.box.gear);
        assertTrue(rig.out() > 5 && rig.out() < 100 / 4.171 * 0.6, "" + rig.out());
        assertEquals(Trouble.SLIPPING, rig.box.trouble());
        assertTrue(rig.box.temperature > 90, "which heats its oil: " + rig.box.temperature);
        // a clutch does not give way: the engine is overloaded, and it is for the engine to stall
        Rig manual = new Rig(GearboxSpec.MANUAL, 100, 150).load(800);
        manual.box.move(1, 100);
        manual.run(6);
        assertTrue(manual.stalled);
    }

    @Test
    void theSignalHoldsAnAutomaticInALowGear() {
        Rig rig = new Rig(GearboxSpec.AUTOMATIC, 100, 400).load(50);
        rig.c.signal = 3;
        rig.box.move(GearboxSim.DRIVE, 100);
        rig.run(20);
        assertEquals(3, rig.box.gear);
        rig.box.move(GearboxSim.LOW, 100);
        rig.run(5);
        assertEquals(2, rig.box.gear);
    }

    @Test
    void anAutomaticWaitsBeforeItReverses() {
        for (GearboxSpec spec : new GearboxSpec[]{GearboxSpec.AUTOMATIC, GearboxSpec.CVT}) {
            Rig rig = new Rig(spec, 100, 400).load(50);
            rig.box.move(GearboxSim.DRIVE, 100);
            rig.run(20);
            assertEquals(Answer.DONE, rig.box.move(GearboxSim.REVERSE, 100));
            rig.run(0.5);
            assertEquals(0, rig.out(), spec.id + " still turns forward");
            rig.run(8);
            assertEquals(-100 / spec.reverse, rig.out(), 3, spec.id);
            assertEquals(1, rig.box.condition, 0.001, "nothing grinds");
            rig.box.move(GearboxSim.PARK, 100);
            rig.run(0.2);
            assertEquals(0, rig.out());
            assertEquals("P", rig.box.display());
        }
    }

    @Test
    void theBeltFindsTheRatioThatSuitsTheEngine() {
        Rig rig = new Rig(GearboxSpec.CVT, 100, 100).load(80);
        rig.box.move(GearboxSim.DRIVE, 100);
        rig.run(20);
        assertEquals(0.86, rig.c.loadKw / rig.c.capacityKw, 0.02, "at the engine's best load");
        rig.load(160);
        rig.run(20);
        assertEquals(0.86, rig.c.loadKw / rig.c.capacityKw, 0.02);
        // told by redstone
        rig.load(10);
        rig.c.signal = 1;
        rig.run(20);
        assertEquals(100 / 2.349, rig.out(), 0.5);
        rig.c.signal = 15;
        rig.run(20);
        assertEquals(100 / 0.394, rig.out(), 1);
    }

    @Test
    void theBeltSlipsAndWearsUnderTooMuchTorque() {
        Rig rig = new Rig(GearboxSpec.CVT, 60, 1000).load(300);
        rig.c.signal = 8;
        rig.box.move(GearboxSim.DRIVE, 60);
        rig.run(30);
        assertTrue(rig.box.torque() <= GearboxSpec.CVT.maxTorque * 1.15, "" + rig.box.torque());
        assertTrue(rig.box.slip() > 0.1);
        assertTrue(rig.box.lining < 0.95, "" + rig.box.lining);
    }

    @Test
    void nothingTurnsFasterThanItMay() {
        for (GearboxSpec spec : GearboxSpec.ALL) {
            Rig rig = new Rig(spec, 40, 2000).load(20);
            if (spec.kind.shifts()) {
                for (int lever = 1; lever <= (spec.kind.shiftsItself() ? 1 : spec.leverTo()); lever++) {
                    rig.box.move(lever, 40);
                    rig.run(2);
                }
            }
            for (double rpm = 40; rpm <= 256; rpm += 4) {
                rig.c.inputRpm = rpm;
                rig.c.ratio = rig.box.ratio;
                rig.box.step(rig.c);
                assertTrue(rpm * Math.abs(rig.box.ratio) <= 256.001, spec.id + " at " + rpm);
            }
        }
    }

    @Test
    void reducersReduce() {
        Rig rig = new Rig(GearboxSpec.PLANETARY, 144, 2000).load(300).run(1);
        assertEquals(96, rig.out(), 0.01);
        assertEquals(Answer.DONE, rig.box.move(3, 0));
        rig.run(1);
        assertEquals(48, rig.out(), 0.01);
        assertEquals(Answer.NO_SUCH_GEAR, rig.box.move(0, 0));
        assertEquals(Answer.NO_SUCH_GEAR, rig.box.move(9, 0));
        assertEquals(128, new Rig(GearboxSpec.BEVEL, 128, 500).run(1).out(), 0.01);
    }

    @Test
    void tooMuchTorqueBreaksTeeth() {
        double rated = life(1), over = life(1.6), twice = life(2.5);
        assertTrue(rated > 100000, "lasts many hours at what it is made for: " + rated + " s");
        assertTrue(over < rated / 40 && over > 300, "" + over);
        assertTrue(twice < 200, "" + twice);
        Rig rig = new Rig(GearboxSpec.PLANETARY, 128, 1e6).load(GearboxSpec.PLANETARY.maxTorque * 4 * 128 * Math.PI / 30 * 1.5);
        rig.run(30);
        assertEquals(Trouble.BROKEN, rig.box.trouble());
        assertTrue(rig.heard.contains(Event.BREAK));
        assertEquals(0, rig.out(), "a broken box turns nothing");
        assertEquals(Answer.BROKEN, rig.box.move(2, 0));
    }

    /** Seconds from new to broken at this share of the torque it is made for, from the wear of a second. */
    private static double life(double share) {
        GearboxSpec spec = GearboxSpec.PLANETARY;
        Rig rig = new Rig(spec, 256, 1e6).load(spec.maxTorque * share * 256 * Math.PI / 30 * 1.5);
        rig.run(1);
        double before = rig.box.condition;
        rig.box.temperature = GearboxSim.WARM;
        rig.run(1);
        return 1 / (before - rig.box.condition);
    }

    @Test
    void betterMaterialsTakeMore() {
        Rig plain = new Rig(GearboxSpec.PLANETARY, 128, 1e6).load(8000).run(10);
        Rig strong = new Rig(GearboxSpec.PLANETARY, 128, 1e6).load(8000);
        strong.c.strength = 1.3;
        strong.c.life = 1.5;
        strong.run(10);
        assertTrue(1 - strong.box.condition < (1 - plain.box.condition) / 3);
    }

    @Test
    void itRunsWarmButNotHotAtItsFullPower() {
        for (GearboxSpec spec : GearboxSpec.ALL) {
            Rig rig = new Rig(spec, 200, 1e5);
            rig.box.temperature = 15;
            if (spec.kind.shifts()) {
                rig.box.move(1, 200);
                rig.c.signal = spec.kind.shiftsItself() ? 4 : 0;
                rig.run(3);
                for (int gear = 2; gear <= 3 && !spec.kind.shiftsItself(); gear++) {
                    rig.box.move(gear, 200);
                    rig.run(2);
                }
                rig.run(12);
            }
            // seven tenths of the torque it can take at the input
            rig.perRpm = 0.7 * spec.maxTorque * 200 * Math.PI / 30 / Math.abs(200 * rig.box.ratio);
            rig.c.airSpeed = 30;
            rig.run(1800);
            assertTrue(rig.box.temperature > 45 && rig.box.temperature < 135, spec.id + ": " + rig.box.temperature);
            assertTrue(rig.box.lossKw() > 0 && rig.box.lossKw() < 0.16 * rig.c.loadKw, spec.id + " loses " + rig.box.lossKw() + " of " + rig.c.loadKw);
        }
    }

    @Test
    void withoutOilItDoesNotLast() {
        for (GearboxSpec spec : new GearboxSpec[]{GearboxSpec.PLANETARY, GearboxSpec.ROTOR, GearboxSpec.BEVEL}) {
            Rig rig = new Rig(spec, 200, 1e5).load(0.8 * spec.maxTorque * 200 * Math.PI / 30 / Math.abs(spec.speedIn(1)));
            rig.box.oil = 0;
            rig.run(1);
            assertEquals(Trouble.NO_OIL, rig.box.trouble());
            rig.run(900);
            assertTrue(rig.box.condition < 0.6 && rig.hottest > 130, spec.id + ": " + rig.box.condition + " at " + rig.hottest);
        }
        Rig automatic = new Rig(GearboxSpec.AUTOMATIC, 100, 400).load(50);
        automatic.box.oil = 0;
        automatic.box.move(GearboxSim.DRIVE, 100);
        automatic.run(5);
        assertEquals(0, automatic.out(), "no pressure, no drive");
        // whoever does not want to care about oil
        Rig carefree = new Rig(GearboxSpec.PLANETARY, 200, 1e5).load(500);
        carefree.box.oil = 0;
        carefree.c.usesOil = false;
        assertEquals(Trouble.NONE, carefree.run(60).box.trouble());
    }

    @Test
    void wornLiningsHoldLess() {
        Rig rig = new Rig(GearboxSpec.MANUAL, 128, 1e5).load(600);
        rig.box.move(1, 128);
        rig.run(4);
        rig.box.move(4, 128);
        rig.run(4);
        assertEquals(128, rig.out(), 0.5);
        rig.box.lining = 0;
        rig.run(4);
        assertTrue(rig.out() < 40, "" + rig.out());
        assertEquals(Trouble.SLIPPING, rig.box.trouble());
    }

    @Test
    void drivenFromTheOtherEndItStillTurns() {
        Rig rig = new Rig(GearboxSpec.AUTOMATIC, 50, 100).load(90);
        rig.c.backwards = true;
        rig.box.move(GearboxSim.DRIVE, 50);
        rig.run(10);
        assertNotEquals(0, rig.box.ratio);
        assertTrue(rig.box.gear >= 1);
    }

    @Test
    void itRemembersItsGear() {
        GearboxSim box = new GearboxSim(GearboxSpec.MANUAL);
        box.restore(3, 3, 1 / 1.40);
        assertEquals("3", box.display());
        assertEquals(1 / 1.40, box.ratio);
        box.restore(99, -7, Double.NaN);
        assertEquals(5, box.lever);
        assertEquals(GearboxSim.REVERSE, box.gear);
        assertEquals(0, box.ratio);
        GearboxSim reducer = new GearboxSim(GearboxSpec.PLANETARY);
        reducer.restore(0, 0, 0.5);
        assertEquals(1, reducer.gear, "always in some gear");
    }

    @Test
    void theLeverSaysWhereItStands() {
        assertEquals("P", GearboxSpec.AUTOMATIC.leverName(GearboxSim.PARK));
        assertEquals("L", GearboxSpec.CVT.leverName(GearboxSim.LOW));
        assertEquals("R", GearboxSpec.MANUAL.leverName(GearboxSim.REVERSE));
        assertEquals("5", GearboxSpec.MANUAL.leverName(5));
        assertEquals(-1, GearboxSpec.SEQUENTIAL.leverFrom());
        assertEquals(6, GearboxSpec.SEQUENTIAL.leverTo());
        assertEquals(-2, GearboxSpec.AUTOMATIC.leverFrom());
    }

    /** A box without a lever has no way to put its gears in again but by itself. */
    @Test
    void repairedBoxesTurnAgain() {
        for (GearboxSpec spec : GearboxSpec.ALL) {
            GearboxSim sim = new GearboxSim(spec);
            GearboxSim.Conditions c = new GearboxSim.Conditions();
            sim.oil = spec.oilLitres;
            sim.move(1, 0);
            for (int phase = 0; phase < 3; phase++) {
                sim.condition = phase == 1 ? 0 : 1;
                for (int i = 0; i < 200; i++) {
                    c.inputRpm = 100;
                    c.capacityKw = 100;
                    sim.step(c);
                    c.ratio = sim.ratio;
                }
                assertEquals(phase == 1, sim.ratio == 0, spec.id + " in phase " + phase);
            }
        }
    }
}
