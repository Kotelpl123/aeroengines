package com.aeroengines.sim;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Other materials and upgrades: always something for something, and never an engine that cannot work. */
class TuningTest {
    private static boolean gives(Tuning t) {
        return t.worthTelling().stream().anyMatch(e -> e.getKey().isGood(e.getValue()));
    }

    private static boolean costs(Tuning t) {
        return t.brittle || t.burns || t.worthTelling().stream().anyMatch(e -> !e.getKey().isGood(e.getValue()));
    }

    @Test
    void everyMaterialGivesSomethingAndCostsSomething() {
        for (PartRole role : PartRole.values()) {
            assertFalse(role.others.isEmpty() || role.others.contains(role.standard), role.item());
            for (PartMaterial material : role.others) {
                Tuning t = Tuning.of(role, material, role == PartRole.ROCKET_NOZZLE);
                assertTrue(gives(t), role.item() + " of " + material.id() + " is good for nothing");
                assertTrue(costs(t), role.item() + " of " + material.id() + " costs nothing");
            }
            assertTrue(Tuning.of(role, role.standard, false).worthTelling().isEmpty(), role.item());
        }
    }

    @Test
    void everyUpgradeGivesSomethingAndCostsSomething() {
        for (Upgrade u : Upgrade.values()) {
            Tuning t = Tuning.of(EngineSpec.BOXER, Map.of(), Tuning.USUAL_QUALITY, List.of(u));
            assertTrue(gives(t) && costs(t), u.id());
            assertTrue(EngineSpec.ALL.stream().anyMatch(u::fits), u.id() + " fits nothing");
        }
        for (EngineSpec spec : EngineSpec.ALL) {
            long fit = java.util.Arrays.stream(Upgrade.values()).filter(u -> u.fits(spec)).count();
            assertTrue(fit >= 1 || spec.family == EngineSpec.Family.SOLID, spec.id + " has no upgrades");
        }
    }

    @Test
    void theUsualEngineIsTheOneFromTheCatalogue() {
        for (EngineSpec spec : EngineSpec.ALL) {
            EngineSpec same = spec.tuned(Tuning.of(spec, Map.of(), Tuning.USUAL_QUALITY, List.of()));
            assertSame(spec, same.base, spec.id);
            assertEquals(spec.powerKw, same.powerKw, 1e-9, spec.id);
            assertEquals(spec.massKg, same.massKg, 1e-9, spec.id);
            assertEquals(1, same.noise, 1e-9, spec.id);
        }
    }

    @Test
    void qualityCountsForPowerAndWear() {
        EngineSpec good = EngineSpec.RADIAL.tuned(Tuning.of(EngineSpec.RADIAL, Map.of(), 1, List.of()));
        EngineSpec bad = EngineSpec.RADIAL.tuned(Tuning.of(EngineSpec.RADIAL, Map.of(), 0.2, List.of()));
        assertTrue(good.powerKw > EngineSpec.RADIAL.powerKw && bad.powerKw < EngineSpec.RADIAL.powerKw);
        assertTrue(good.wearFactor < 1 && bad.wearFactor > 1.5);
    }

    @Test
    void mixedPistonsShakeAndADamperHelps() {
        Map<String, String> mixed = Map.of("engine_piston", "AASS");
        assertTrue(Tuning.of(EngineSpec.BOXER, mixed, 0.8, List.of()).unbalanced);
        assertFalse(Tuning.of(EngineSpec.BOXER, Map.of("engine_piston", "AAAA"), 0.8, List.of()).unbalanced);
        assertFalse(Tuning.of(EngineSpec.BOXER, mixed, 0.8, List.of(Upgrade.VIBRATION_DAMPER)).unbalanced);
        assertFalse(Tuning.of(EngineSpec.BOXER, Map.of("crankcase", "A"), 0.8, List.of()).unbalanced);
    }

    /** The wildest engines that can be built still start, run and make power, and do not leave the weights the blocks know. */
    @Test
    void anythingThatCanBeBuiltWorks() {
        for (EngineSpec spec : EngineSpec.ALL) {
            List<Upgrade> fit = java.util.Arrays.stream(Upgrade.values()).filter(u -> u.fits(spec)).toList();
            for (PartMaterial material : PartMaterial.values()) {
                java.util.HashMap<String, String> all = new java.util.HashMap<>();
                for (PartRole role : PartRole.values()) {
                    if (role.others.contains(material)) {
                        all.put(role.item(), String.valueOf(material.code).repeat(4));
                    }
                }
                for (int from = 0; from < Math.max(1, fit.size()); from++) {
                    List<Upgrade> some = fit.subList(Math.min(from, fit.size()), Math.min(from + Upgrade.MOST, fit.size()));
                    for (double quality : new double[]{0, 1}) {
                        EngineSpec tuned = spec.tuned(Tuning.of(spec, all, quality, some));
                        String what = spec.id + " of " + material.id() + " with " + some + ", quality " + quality;
                        assertTrue(tuned.massKg > 0.25 * spec.massKg && tuned.massKg < 1.3 * spec.massKg, what + ": " + tuned.massKg + " kg");
                        assertTrue(tuned.powerKw >= 0.6 * spec.powerKw && tuned.powerKw <= 1.6 * spec.powerKw, what + ": " + tuned.powerKw + " kW");
                        assertTrue(tuned.limitMax > 0.7 * spec.limitMax, what + ": red line " + tuned.limitMax);
                        assertTrue(tuned.wearFactor > 0.1 && tuned.wearFactor < 6, what + ": wear " + tuned.wearFactor);
                    }
                }
            }
        }
    }
}
