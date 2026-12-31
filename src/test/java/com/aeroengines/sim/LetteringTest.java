package com.aeroengines.sim;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class LetteringTest {
    @Test
    void everythingOnThePanelsCanBeWritten() throws IOException {
        for (String language : new String[]{"en_us", "pl_pl"}) {
            Matcher m = Pattern.compile("\"gauge\\.aeroengines\\.[\\w.]+\": \"([^\"]*)\"").matcher(Files.readString(Path.of("src/main/resources/assets/aeroengines/lang/" + language + ".json")));
            int found = 0;
            while (m.find()) {
                assertTrue(Lettering.knows(m.group(1)), language + ": " + m.group(1));
                found++;
            }
            assertTrue(found > 20, language + ": " + found);
        }
        for (EngineSpec spec : EngineSpec.ALL) {
            for (Gauge gauge : Gauge.of(spec)) {
                assertTrue(Lettering.knows(gauge.unit()), spec.id + ": " + gauge.unit());
                for (int i = 0; i <= gauge.numbers(); i++) {
                    assertTrue(Lettering.knows(gauge.number(i)), gauge.number(i));
                }
            }
        }
        assertFalse(Lettering.knows("ТОПЛИВО"));
    }

    @Test
    void lettersStandInARow() {
        float x = -1;
        for (Lettering.Placed letter : Lettering.lay("OLEJ 12")) {
            assertTrue(letter.x() > x);
            x = letter.x();
        }
        assertTrue(Lettering.width("OLEJ 12") > x);
        assertEquals(Lettering.width("LODZ"), Lettering.width("LÓDŹ"), 1e-4, "accents take no room");
        assertEquals(0, Lettering.width(""));
    }

    /** Each letter keeps clear of the edge of its own room, so nothing of its neighbour is seen beside it. */
    @Test
    void lettersKeepApartInTheSheet() {
        Lettering.Sheet sheet = new Lettering.Sheet();
        int size = Lettering.Sheet.SIZE;
        for (Lettering.Glyph glyph : Lettering.all()) {
            float[] p = sheet.place(glyph);
            int x0 = Math.round(p[4] * size), x1 = Math.round(p[6] * size), y0 = Math.round(p[7] * size), y1 = Math.round(p[5] * size), ink = 0;
            for (int y = y0; y < y1; y++) {
                for (int x = x0; x < x1; x++) {
                    int alpha = sheet.pixels[y * size + x] & 255;
                    ink += alpha > 128 ? 1 : 0;
                    assertTrue(alpha == 0 || x > x0 + 1 && x < x1 - 2 && y > y0 + 1 && y < y1 - 2, "ink at the edge");
                }
            }
            assertTrue(ink > 20, "an empty letter");
        }
    }
}
