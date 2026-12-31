package com.aeroengines.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class IncandescenceTest {
    @Test
    void coldMetalIsDark() {
        assertEquals(0, Incandescence.brightness(20));
        assertEquals(0, Incandescence.brightness(480));
        assertTrue(Incandescence.brightness(520) < 0.02);
    }

    @Test
    void itGetsBrighterAndYellower() {
        double bright = 0;
        int green = 0;
        for (int t = 500; t <= 1300; t += 50) {
            int colour = Incandescence.colour(t);
            assertEquals(255, colour >> 16, "red at " + t);
            assertTrue(Incandescence.brightness(t) >= bright && Incandescence.brightness(t) <= 1, "brightness at " + t);
            assertTrue((colour >> 8 & 255) > green && (colour & 255) < (colour >> 8 & 255), "colour at " + t);
            bright = Incandescence.brightness(t);
            green = colour >> 8 & 255;
        }
    }

    /** Cherry red, not brick: a body of 1140 K gives off hardly any green. */
    @Test
    void redHotIsRed() {
        int colour = Incandescence.colour(870);
        assertTrue((colour >> 8 & 255) < 80 && (colour & 255) == 0, Integer.toHexString(colour));
        assertTrue(Incandescence.brightness(870) > 0.5);
    }

    /** Faint in the sun, all there at night under the open sky, still bright beside a lamp. */
    @Test
    void sunOutshinesIt() {
        assertEquals(0.1, Incandescence.seen(0, 1, 1), 1e-9);
        assertEquals(1, Incandescence.seen(0, 1, 0), 1e-9);
        assertEquals(1, Incandescence.seen(0, 0, 1), 1e-9);
        assertTrue(Incandescence.seen(1, 1, 0) > 0.6);
    }

    /** A radial's collector ring is dark while it idles and cherry red at take-off; a turbojet glows more with its afterburner. */
    @Test
    void engines() {
        EngineSim radial = new EngineSim(EngineSpec.RADIAL);
        radial.phase = EngineSim.Phase.RUNNING;
        assertEquals(0, Incandescence.brightness(radial.exhaustTemperature()));
        radial.fuelKgS = EngineSpec.RADIAL.fuelKgS;
        double full = Incandescence.brightness(radial.exhaustTemperature());
        assertTrue(full > 0.15 && full < 0.6, "radial " + full);
        EngineSim jet = new EngineSim(EngineSpec.TURBOJET);
        jet.phase = EngineSim.Phase.RUNNING;
        jet.temperature = 650;
        double dry = Incandescence.brightness(jet.exhaustTemperature());
        jet.boost = 1;
        assertTrue(Incandescence.brightness(jet.exhaustTemperature()) > dry + 0.2);
    }
}
