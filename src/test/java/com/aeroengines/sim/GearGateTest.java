package com.aeroengines.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GearGateTest {
    @Test
    void everyPositionOfEveryLeverHasItsPlace() {
        for (GearboxSpec spec : GearboxSpec.ALL) {
            GearGate gate = GearGate.of(spec);
            if (!spec.kind.shifts()) {
                assertTrue(gate.spots.isEmpty() && gate.slots.isEmpty(), spec.id);
                continue;
            }
            assertTrue(!gate.slots.isEmpty(), spec.id);
            if (spec.kind == GearboxSpec.Kind.SEQUENTIAL) {
                continue;
            }
            Set<Integer> levers = new HashSet<>();
            for (GearGate.Spot spot : gate.spots) {
                assertTrue(levers.add(spot.lever()));
                assertEquals(spec.leverName(spot.lever()), spot.name(), spec.id);
                assertEquals(spot.lever(), gate.pick(spot.x() + 0.02, spot.y() - 0.02, 0), spec.id + " " + spot);
                assertArrayEquals(new double[]{spot.x(), spot.y()}, gate.stick(spot.lever()));
                assertTrue(Math.abs(spot.x()) < 0.25 && Math.abs(spot.y()) < 0.25, "on the plate");
                assertTrue(gate.slots.stream().anyMatch(s -> spot.x() >= Math.min(s.x0(), s.x1()) - 1e-9 && spot.x() <= Math.max(s.x0(), s.x1()) + 1e-9
                    && spot.y() >= Math.min(s.y0(), s.y1()) - 1e-9 && spot.y() <= Math.max(s.y0(), s.y1()) + 1e-9), spot + " is in a slot");
            }
            assertEquals(spec.leverTo() - spec.leverFrom() + 1, levers.size(), spec.id);
        }
    }

    @Test
    void clicksBesideThePlacesDoNothing() {
        assertNull(GearGate.of(GearboxSpec.MANUAL).pick(0.4, 0.4, 0));
        assertNull(GearGate.of(GearboxSpec.AUTOMATIC).pick(0.2, 0, 0));
    }

    @Test
    void aSequentialIsPushedUpAndPulledDown() {
        GearGate gate = GearGate.of(GearboxSpec.SEQUENTIAL);
        assertEquals(4, gate.pick(0, 0.1, 3));
        assertEquals(2, gate.pick(0.05, -0.1, 3));
        assertNull(gate.pick(0, 0, 3));
        assertArrayEquals(new double[2], gate.stick(3));
    }

    @Test
    void parkIsFurthestFromTheDriver() {
        GearGate gate = GearGate.of(GearboxSpec.AUTOMATIC);
        assertTrue(gate.stick(GearboxSim.PARK)[1] > gate.stick(GearboxSim.REVERSE)[1]);
        assertTrue(gate.stick(GearboxSim.LOW)[1] < gate.stick(GearboxSim.DRIVE)[1]);
    }
}
