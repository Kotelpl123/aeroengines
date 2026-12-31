package com.aeroengines.client.ui;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The table's screen in every window that the game can have: nothing overlaps and nothing sticks out. */
class LayoutTest {
    private static final int SLOTS = Layout.HOOKS + Layout.DRAWERS + Layout.OWN;

    private static boolean overlap(Box a, Box b) {
        return a.x() < b.right() - 0.01 && b.x() < a.right() - 0.01 && a.y() < b.bottom() - 0.01 && b.y() < a.bottom() - 0.01;
    }

    private static boolean inside(Box a, Box b) {
        return a.x() >= b.x() - 0.01 && a.y() >= b.y() - 0.01 && a.right() <= b.right() + 0.01 && a.bottom() <= b.bottom() + 0.01;
    }

    private static void apart(Map<String, Box> all, Box within, String window) {
        for (var a : all.entrySet()) {
            assertTrue(a.getValue().w() > 0 && a.getValue().h() > 0, window + ": " + a);
            assertTrue(inside(a.getValue(), within), window + ": " + a + " sticks out");
            for (var b : all.entrySet()) {
                assertTrue(a.getKey().compareTo(b.getKey()) >= 0 || !overlap(a.getValue(), b.getValue()), window + ": " + a + " and " + b);
            }
        }
    }

    @Test
    void nothingOverlapsInAnyWindow() {
        for (int w = 320; w <= 1000; w += 20) {
            for (int h = 240; h <= 600; h += 20) {
                Layout l = new Layout(w, h);
                String window = w + "x" + h;
                Box all = new Box(0, 0, w, h);
                Map<String, Box> panels = new LinkedHashMap<>(Map.of("top", l.top(), "own", l.own(), "store", l.store(), "card", l.card(), "hint", l.hint()));
                if (l.steps() != null) {
                    panels.put("steps", l.steps());
                }
                apart(panels, all, window);
                Map<String, Box> work = new LinkedHashMap<>(panels);
                work.put("view", l.view());
                apart(work, all, window);
                assertTrue(l.view().w() >= 180 && l.view().h() >= 90, window + ": no room for the engine: " + l.view());

                Map<String, Box> slots = new LinkedHashMap<>();
                for (int i = 0; i < SLOTS; i++) {
                    slots.put("slot " + i, l.slot(i));
                    assertTrue(inside(l.slot(i), i < Layout.HOOKS + Layout.DRAWERS ? l.store() : l.own()), window + ": slot " + i);
                    assertEquals(Math.round(l.slot(i).x()), l.slot(i).x(), "slots are at whole pixels");
                    assertEquals(Math.round(l.slot(i).y()), l.slot(i).y(), "slots are at whole pixels");
                }
                apart(slots, all, window);
                apart(new LinkedHashMap<>(Map.of("a", l.button(0, -1), "b", l.button(0, 1), "c", l.button(1, 0))), l.card(), window);

                Map<String, Box> cells = new LinkedHashMap<>(Map.of("card", l.card(), "own", l.own(), "store", l.store(), "top", l.top()));
                for (int i = 0; i < 5; i++) {
                    cells.put("tab " + i, l.tab(i, 5));
                }
                for (int i = 0; i < l.rows() * l.columns(); i++) {
                    cells.put("engine " + i, l.cell(i));
                }
                apart(cells, all, window);
                assertTrue(l.rows() * l.columns() >= 8, window + ": " + l.rows() * l.columns() + " engines at a time");
            }
        }
    }

    @Test
    void upgradesAndOtherPlatesFit() {
        for (int count : new int[]{1, 3, 8, 28}) {
            for (int[] window : new int[][]{{320, 240}, {427, 240}, {640, 360}, {960, 540}}) {
                Layout l = new Layout(window[0], window[1]);
                Map<String, Box> plates = new LinkedHashMap<>();
                for (int i = 0; i < count; i++) {
                    Box plate = l.plate(i, count);
                    plates.put("plate " + i, plate);
                    for (int holes : new int[]{1, 4, 8}) {
                        for (int hole = 0; hole < holes; hole++) {
                            float[] at = Layout.hole(plate, hole, holes);
                            assertTrue(plate.in(1).has(at[0], at[1]), "a hole beside its plate");
                        }
                    }
                }
                apart(plates, l.view(), window[0] + "x" + window[1] + ", " + count + " plates");
            }
        }
    }
}
