package com.aeroengines.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class GaugeTest {
    static List<EngineSpec> engines() {
        return EngineSpec.ALL;
    }

    @ParameterizedTest
    @MethodSource("engines")
    void scalesCanBeRead(EngineSpec spec) {
        Set<String> keys = new HashSet<>();
        List<Gauge> gauges = Gauge.of(spec);
        assertTrue(gauges.size() >= 4 && gauges.size() <= 6, spec.id + ": " + gauges.size());
        for (Gauge g : gauges) {
            String what = spec.id + " " + g.key();
            assertTrue(keys.add(g.key()), what + " twice");
            assertTrue(g.numbers() >= 4 && g.numbers() <= 9, what + ": " + g.numbers() + " numbers");
            assertEquals(g.max(), g.numbers() * g.step(), 1e-6 * g.max(), what);
            for (int i = 0; i <= g.numbers(); i++) {
                assertTrue(g.number(i).length() <= 5, what + ": " + g.number(i));
            }
            for (Gauge.Band band : g.bands()) {
                assertTrue(band.from() >= 0 && band.from() < band.to() && band.to() <= g.max(), what + " " + band);
            }
            assertEquals(-Gauge.SWEEP, g.angle(0), 1e-9);
            assertEquals(Gauge.SWEEP, g.angle(g.max()), 1e-9);
        }
    }

    /** At full continuous power, warmed up, no needle is in the red and no light is on. */
    @ParameterizedTest
    @MethodSource("engines")
    void noNeedleInTheRedWhenAllIsWell(EngineSpec spec) {
        EngineSim sim = new EngineSim(spec);
        sim.seed(1);
        sim.charge = 1;
        sim.temperature = 15;
        Conditions c = new Conditions();
        c.freeStarter = true;
        c.airspeed = Math.max(spec.minSpeed * 1.2, spec.designSpeed);
        c.pressure = spec.family == EngineSpec.Family.ION ? 0 : 1;
        c.humidity = 0.4;
        double time = spec.family == EngineSpec.Family.SOLID ? spec.chargeSeconds * 0.5 : 420;
        for (double t = 0; t < time; t += 0.05) {
            c.throttle = t < 90 && spec.family != EngineSpec.Family.SOLID ? 3 : 14;
            c.load = 0.7;
            sim.tick(0.05, c);
        }
        assertTrue(sim.isLit(), spec.id + " " + sim.phase + " " + sim.trouble);
        Gauge.Source source = new Gauge.Source(sim, c, 0.8, 0.8, 0.8);
        for (Gauge g : Gauge.of(spec)) {
            double v = g.value().applyAsDouble(source);
            assertTrue(v >= 0 && v <= g.max(), spec.id + " " + g.key() + " off the scale: " + v + " of " + g.max());
            for (Gauge.Band band : g.bands()) {
                assertFalse(band.colour() == Gauge.Colour.RED && v > band.from() && v < band.to(), spec.id + " " + g.key() + " in the red: " + v + " " + band);
            }
        }
        for (Gauge.Light light : Gauge.Light.values()) {
            assertFalse(light.isOn(sim), spec.id + " " + light);
        }
    }

    @ParameterizedTest
    @MethodSource("engines")
    void lightsComeOn(EngineSpec spec) {
        EngineSim sim = new EngineSim(spec);
        sim.temperature = spec.limitMax + 5;
        assertTrue(Gauge.Light.HOT.isOn(sim));
        sim.fire = 0.2;
        assertTrue(Gauge.Light.FIRE.isOn(sim));
        sim.oil.level = 0.1;
        assertEquals(spec.usesOil(), Gauge.Light.OIL.isOn(sim));
        sim.condition = 0.1;
        assertTrue(Gauge.Light.ENGINE.isOn(sim));
    }
}
