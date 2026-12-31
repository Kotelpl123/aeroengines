package com.aeroengines.sim;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * The plain engraved letters of instruments, each made of a few strokes. The game's own letters are made for the screen: on
 * a dial a step away whole strokes of them go missing. Capitals are 7 units high and stand on 0; y goes up.
 */
public final class Lettering {
    /** Width of all strokes, and the room between two letters. */
    public static final float STROKE = 0.98f, GAP = 1.0f;
    /** What a letter may take up: from the lowest tail to the highest accent. */
    static final float BOTTOM = -2.4f, TOP = 10.4f, EDGE = 1.1f;

    /** @param lines each a row of points, x and y in turn */
    public record Glyph(float wide, List<float[]> lines) {
    }

    /** A letter of a line of text, and where it goes. */
    public record Placed(Glyph glyph, float x, float y) {
    }

    private static final Map<Character, Glyph> GLYPHS = new HashMap<>();
    /** Combining accents: drawn round x = 0, above a letter or at its foot. */
    private static final Map<Character, Glyph> MARKS = new HashMap<>();

    static {
        // m: go there; l: a line to there; a: an arc round x y with two radii from one angle to another
        glyph('A', 4.4, "m 0 0 l 2.2 7 l 4.4 0 m 0.75 2.2 l 3.65 2.2");
        glyph('B', 4.0, "m 0 0 l 0 7 l 2.1 7 a 2.1 5.3 1.7 1.7 90 -90 l 0 3.6 m 2.1 3.6 a 2.1 1.8 1.9 1.8 90 -90 l 0 0");
        glyph('C', 4.0, "a 2.1 4.8 2.1 2.2 15 180 l 0 2.2 a 2.1 2.2 2.1 2.2 180 345");
        glyph('D', 4.1, "m 0 0 l 0 7 l 1.7 7 a 1.7 4.6 2.4 2.4 90 0 l 4.1 2.4 a 1.7 2.4 2.4 2.4 0 -90 l 0 0");
        glyph('E', 3.5, "m 3.5 7 l 0 7 l 0 0 l 3.5 0 m 0 3.6 l 3 3.6");
        glyph('F', 3.4, "m 3.4 7 l 0 7 l 0 0 m 0 3.5 l 2.9 3.5");
        glyph('G', 4.2, "a 2.1 4.8 2.1 2.2 15 180 l 0 2.2 a 2.1 2.2 2.1 2.2 180 360 l 4.2 3.2 l 2.6 3.2");
        glyph('H', 4.1, "m 0 0 l 0 7 m 4.1 0 l 4.1 7 m 0 3.6 l 4.1 3.6");
        glyph('I', 0, "m 0 0 l 0 7");
        glyph('J', 2.9, "m 2.9 7 l 2.9 1.6 a 1.45 1.6 1.45 1.6 0 -165");
        glyph('K', 4.0, "m 0 0 l 0 7 m 3.8 7 l 0 2.5 m 1.3 4.1 l 4 0");
        glyph('L', 3.3, "m 0 7 l 0 0 l 3.3 0");
        glyph('M', 5.0, "m 0 0 l 0 7 l 2.5 2 l 5 7 l 5 0");
        glyph('N', 4.1, "m 0 0 l 0 7 l 4.1 0 l 4.1 7");
        glyph('O', 4.2, "a 2.1 4.8 2.1 2.2 0 180 l 0 2.2 a 2.1 2.2 2.1 2.2 180 360 l 4.2 4.8");
        glyph('P', 3.9, "m 0 0 l 0 7 l 2.0 7 a 2.0 5.05 1.9 1.95 90 -90 l 0 3.1");
        glyph('Q', 4.3, "a 2.1 4.8 2.1 2.2 0 180 l 0 2.2 a 2.1 2.2 2.1 2.2 180 360 l 4.2 4.8 m 2.5 1.7 l 4.3 -0.3");
        glyph('R', 4.1, "m 0 0 l 0 7 l 2.0 7 a 2.0 5.1 1.9 1.9 90 -90 l 0 3.2 m 2.1 3.2 l 4.1 0");
        glyph('S', 4.0, "a 2.0 5.2 1.85 1.8 25 255 l 2.45 3.35 a 2.0 1.8 2.0 1.8 75 -155");
        glyph('T', 4.0, "m 0 7 l 4 7 m 2 7 l 2 0");
        glyph('U', 4.1, "m 0 7 l 0 2.1 a 2.05 2.1 2.05 2.1 180 360 l 4.1 7");
        glyph('V', 4.2, "m 0 7 l 2.1 0 l 4.2 7");
        glyph('W', 5.8, "m 0 7 l 1.5 0 l 2.9 6 l 4.3 0 l 5.8 7");
        glyph('X', 4.0, "m 0 0 l 4 7 m 0 7 l 4 0");
        glyph('Y', 4.2, "m 0 7 l 2.1 3.3 l 4.2 7 m 2.1 3.3 l 2.1 0");
        glyph('Z', 3.9, "m 0 7 l 3.9 7 l 0 0 l 3.9 0");
        glyph('Ł', 3.6, "m 0.3 7 l 0.3 0 l 3.6 0 m -0.7 2.6 l 2.1 4.5");
        glyph('0', 3.7, "a 1.85 5.0 1.85 2.0 0 180 l 0 2.0 a 1.85 2.0 1.85 2.0 180 360 l 3.7 5.0");
        glyph('1', 2.0, "m 0 5.4 l 1.8 7 l 1.8 0");
        glyph('2', 3.8, "a 1.85 5.1 1.85 1.9 165 -30 l 0 0 l 3.8 0");
        glyph('3', 3.8, "a 1.85 5.3 1.7 1.7 150 -90 a 1.85 1.8 1.95 1.8 90 -150");
        glyph('4', 4.1, "m 3.0 0 l 3.0 7 l 0 1.9 l 4.1 1.9");
        glyph('5', 3.8, "m 3.5 7 l 0.6 7 l 0.3 3.6 a 1.85 2.25 1.95 2.25 140 -150");
        glyph('6', 3.8, "a 1.9 2.1 1.9 2.1 0 360 m 0 2.1 a 3.4 2.4 3.4 4.6 180 100");
        glyph('7', 3.8, "m 0 7 l 3.8 7 l 1.3 0");
        glyph('8', 3.8, "a 1.9 5.3 1.65 1.7 0 360 m 3.8 1.8 a 1.9 1.8 1.9 1.8 0 360");
        glyph('9', 3.8, "a 1.9 4.9 1.9 2.1 0 360 m 3.8 4.9 a 0.4 4.6 3.4 4.6 0 -80");
        glyph('.', 0.2, "m 0.1 0.1 l 0.1 0.12");
        glyph(',', 0.4, "m 0.3 0.1 l 0 -1.1");
        glyph('-', 2.4, "m 0 3.2 l 2.4 3.2");
        glyph('/', 2.8, "m 0 -0.5 l 2.8 7.5");
        glyph('%', 5.2, "a 1.05 5.6 1.05 1.4 0 360 m 5.2 1.4 a 4.15 1.4 1.05 1.4 0 360 m 0.9 0 l 4.3 7");
        glyph('°', 1.9, "a 0.95 5.95 0.95 1.0 0 360");
        glyph('×', 3.2, "m 0 0.8 l 3.2 4.0 m 0 4.0 l 3.2 0.8");
        glyph('a', 3.1, "a 1.6 2.2 1.6 2.2 0 360 m 3.1 4.5 l 3.1 0");
        glyph('b', 3.2, "m 0 7 l 0 0 m 0 2.2 a 1.6 2.2 1.6 2.2 180 -180");
        glyph('k', 3.0, "m 0 7 l 0 0 m 2.8 4.5 l 0 1.7 m 1.0 2.7 l 3.0 0");
        glyph('r', 2.0, "m 0 4.5 l 0 0 m 0 2.6 a 1.8 2.6 1.8 1.9 180 80");
        glyph('m', 4.6, "m 0 4.5 l 0 0 m 0 3.2 a 1.15 3.2 1.15 1.3 180 0 l 2.3 0 m 2.3 3.2 a 3.45 3.2 1.15 1.3 180 0 l 4.6 0");
        glyph('s', 2.6, "a 1.3 3.35 1.2 1.15 25 250 l 1.6 2.15 a 1.3 1.15 1.3 1.15 70 -155");
        glyph('h', 3.0, "m 0 7 l 0 0 m 0 3.0 a 1.5 3.0 1.5 1.5 180 0 l 3 0");
        mark('\u0301', "m -0.4 8.2 l 0.7 9.3"); // Ć Ń Ó Ś Ź
        mark('\u0300', "m 0.4 8.2 l -0.7 9.3");
        mark('\u0302', "m -1.0 8.1 l 0 9.1 l 1.0 8.1");
        mark('\u030c', "m -1.0 9.1 l 0 8.1 l 1.0 9.1");
        mark('\u0307', "m 0 8.6 l 0 8.62"); // Ż
        mark('\u0308', "m -1.0 8.6 l -1.0 8.62 m 1.0 8.6 l 1.0 8.62");
        mark('\u030a', "a 0 8.7 0.7 0.7 0 360");
        mark('\u0328', "m 0 0 a 0.6 -0.75 0.75 0.75 135 290"); // Ą Ę: at the right foot
    }

    private Lettering() {
    }

    private static void glyph(char c, double wide, String path) {
        GLYPHS.put(c, new Glyph((float) wide, lines(path)));
    }

    private static void mark(char c, String path) {
        MARKS.put(c, new Glyph(0, lines(path)));
    }

    private static List<float[]> lines(String path) {
        List<float[]> all = new ArrayList<>();
        List<Float> line = new ArrayList<>();
        try (Scanner in = new Scanner(path)) {
            in.useLocale(java.util.Locale.ROOT);
            while (in.hasNext()) {
                switch (in.next()) {
                    case "m" -> {
                        end(all, line);
                        line.add(in.nextFloat());
                        line.add(in.nextFloat());
                    }
                    case "l" -> {
                        line.add(in.nextFloat());
                        line.add(in.nextFloat());
                    }
                    case "a" -> {
                        float x = in.nextFloat(), y = in.nextFloat(), rx = in.nextFloat(), ry = in.nextFloat(), from = in.nextFloat(), to = in.nextFloat();
                        int parts = (int) Math.ceil(Math.abs(to - from) / 12);
                        for (int i = 0; i <= parts; i++) {
                            double a = Math.toRadians(from + (to - from) * i / parts);
                            line.add((float) (x + rx * Math.cos(a)));
                            line.add((float) (y + ry * Math.sin(a)));
                        }
                    }
                    default -> throw new IllegalArgumentException(path);
                }
            }
        }
        end(all, line);
        return List.copyOf(all);
    }

    private static void end(List<float[]> all, List<Float> line) {
        if (!line.isEmpty()) {
            float[] points = new float[line.size()];
            for (int i = 0; i < points.length; i++) {
                points[i] = line.get(i);
            }
            all.add(points);
            line.clear();
        }
    }

    /** All the shapes there are. */
    public static List<Glyph> all() {
        List<Glyph> all = new ArrayList<>(GLYPHS.values());
        all.addAll(MARKS.values());
        return all;
    }

    /** Whether there are strokes for each of these letters; other alphabets are left to the game's font. */
    public static boolean knows(String text) {
        String parts = split(text);
        for (int i = 0; i < parts.length(); i++) {
            char c = parts.charAt(i);
            if (c != ' ' && !GLYPHS.containsKey(c) && !MARKS.containsKey(c)) {
                return false;
            }
        }
        return true;
    }

    private static String split(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD);
    }

    /** The letters of a line that starts at 0. */
    public static List<Placed> lay(String text) {
        List<Placed> all = new ArrayList<>();
        go(text, all);
        return all;
    }

    /** From the left edge of the first letter to the right edge of the last. */
    public static float width(String text) {
        return go(text, new ArrayList<>());
    }

    private static float go(String text, List<Placed> all) {
        String parts = split(text);
        float x = STROKE / 2, last = 0;
        Glyph letter = null;
        for (int i = 0; i < parts.length(); i++) {
            char c = parts.charAt(i);
            Glyph mark = MARKS.get(c);
            if (mark != null && letter != null) {
                float at = last + (c == '\u0328' ? letter.wide - 0.15f : letter.wide / 2);
                all.add(new Placed(mark, at, 0));
                continue;
            }
            letter = GLYPHS.get(c);
            if (letter == null) {
                x += 2.4f;
                continue;
            }
            all.add(new Placed(letter, x, 0));
            last = x;
            x += letter.wide + STROKE + GAP;
        }
        return Math.max(0, x - GAP - STROKE / 2);
    }

    /**
     * All of them side by side in one picture, with enough room between them that they don't run into each other when it is
     * made smaller, and a soft-edged line for the scales.
     */
    public static final class Sheet {
        /** Pixels to a unit. */
        private static final int FINE = 6;
        public static final int SIZE = 512;
        /** How often it can be halved. */
        public static final int HALVES = 3;
        /** How opaque each pixel is, row by row from the top. */
        public final byte[] pixels = new byte[SIZE * SIZE];
        private final Map<Glyph, int[]> places = new HashMap<>();
        /** The line stands here, as wide as this, with as much room again on both sides. */
        private static final int LINE = 8;

        public Sheet() {
            int high = Math.round((TOP - BOTTOM) * FINE), left = 3 * LINE + 8, top = 0;
            for (int y = 0; y < high; y++) {
                for (int x = LINE; x < 2 * LINE; x++) {
                    pixels[y * SIZE + x] = (byte) 255;
                }
            }
            for (Glyph glyph : all()) {
                float from = left(glyph);
                int wide = Math.round((right(glyph) - from) * FINE);
                if (left + wide > SIZE) {
                    left = 0;
                    top += high;
                }
                if (top + high > SIZE) {
                    throw new IllegalStateException("too many letters");
                }
                places.put(glyph, new int[]{left, top, wide, high});
                for (float[] line : glyph.lines) {
                    for (int i = 0; i + 3 < line.length; i += 2) {
                        stroke((line[i] - from) * FINE, (TOP - line[i + 1]) * FINE, (line[i + 2] - from) * FINE, (TOP - line[i + 3]) * FINE, left, top, wide, high);
                    }
                }
                left += wide;
            }
        }

        /** A straight piece with round ends inside one letter's room, all in pixels. */
        private void stroke(float x0, float y0, float x1, float y1, int left, int top, int wide, int high) {
            float half = STROKE / 2 * FINE, dx = x1 - x0, dy = y1 - y0, length = dx * dx + dy * dy;
            int toX = Math.min(wide, (int) Math.ceil(Math.max(x0, x1) + half + 1)), toY = Math.min(high, (int) Math.ceil(Math.max(y0, y1) + half + 1));
            for (int py = Math.max(0, (int) (Math.min(y0, y1) - half - 1)); py < toY; py++) {
                for (int px = Math.max(0, (int) (Math.min(x0, x1) - half - 1)); px < toX; px++) {
                    float x = px + 0.5f - x0, y = py + 0.5f - y0, t = length == 0 ? 0 : Math.max(0, Math.min(1, (x * dx + y * dy) / length));
                    float covers = half + 0.5f - (float) Math.sqrt((x - t * dx) * (x - t * dx) + (y - t * dy) * (y - t * dy));
                    int at = (top + py) * SIZE + left + px, alpha = Math.round(255 * Math.max(0, Math.min(1, covers)));
                    if (alpha > (pixels[at] & 255)) {
                        pixels[at] = (byte) alpha;
                    }
                }
            }
        }

        /** Left, bottom, right and top of its picture in units, and the same in the sheet, 0..1 from its upper left corner. */
        public float[] place(Glyph glyph) {
            int[] p = places.get(glyph);
            float from = left(glyph);
            return new float[]{from, TOP - (float) p[3] / FINE, from + (float) p[2] / FINE, TOP,
                (float) p[0] / SIZE, (float) (p[1] + p[3]) / SIZE, (float) (p[0] + p[2]) / SIZE, (float) p[1] / SIZE};
        }

        /** Of a line and the room beside it, which is as wide as the line on each side: its left and right edge, and a height at which it is whole. */
        public static float[] line() {
            return new float[]{0, 3f * LINE / SIZE, (TOP - BOTTOM) / 2 * FINE / SIZE};
        }

        private static float left(Glyph glyph) {
            return reach(glyph, false) - EDGE;
        }

        private static float right(Glyph glyph) {
            return reach(glyph, true) + EDGE;
        }

        private static float reach(Glyph glyph, boolean right) {
            float most = right ? -99 : 99;
            for (float[] line : glyph.lines) {
                for (int i = 0; i < line.length; i += 2) {
                    most = right ? Math.max(most, line[i]) : Math.min(most, line[i]);
                }
            }
            return most;
        }
    }
}
