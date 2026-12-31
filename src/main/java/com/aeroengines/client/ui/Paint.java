package com.aeroengines.client.ui;

import java.util.ArrayList;
import java.util.List;

/** Shapes with smooth edges, and text over several lines. */
public final class Paint {
    public static final int TEXT = 0xFFE9EBEE, SOFT = 0xFF9BA2AB, FAINT = 0xFF626973;
    public static final int PANEL = 0xF01D2025, RAISED = 0xFF2A2E35, EDGE = 0xFF353A42, HOLLOW = 0xFF131518;
    public static final int ACCENT = 0xFFF08A24, GOOD = 0xFF4DBB7F, WARN = 0xFFE6B83D, BAD = 0xFFE4574F;

    private static final float TAU = (float) (2 * Math.PI);

    private Paint() {
    }

    /** @param share 0 to 1 of the colour's own opacity */
    public static int fade(int colour, float share) {
        return Math.round((colour >>> 24) * Math.max(0, Math.min(1, share))) << 24 | colour & 0xFFFFFF;
    }

    public static int mix(int a, int b, float part) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            float from = a >>> shift & 255, to = b >>> shift & 255;
            out |= Math.round(from + (to - from) * part) << shift;
        }
        return out;
    }

    // ------------------------------------------------------------------ shapes

    public static void rect(Canvas c, float x, float y, float w, float h, int colour) {
        c.quad(x, y, colour, x, y + h, colour, x + w, y + h, colour, x + w, y, colour);
    }

    public static void falling(Canvas c, float x, float y, float w, float h, int top, int bottom) {
        c.quad(x, y, top, x, y + h, bottom, x + w, y + h, bottom, x + w, y, top);
    }

    public static void round(Canvas c, Box b, float r, int colour) {
        round(c, b.x(), b.y(), b.w(), b.h(), r, colour);
    }

    /** A rectangle with round corners. */
    public static void round(Canvas c, float x, float y, float w, float h, float r, int colour) {
        r = Math.min(r, Math.min(w, h) / 2);
        rect(c, x + r, y, w - 2 * r, h, colour);
        rect(c, x, y + r, r, h - 2 * r, colour);
        rect(c, x + w - r, y + r, r, h - 2 * r, colour);
        for (int i = 0; i < 4; i++) {
            float cx = i == 0 || i == 3 ? x + w - r : x + r, cy = i < 2 ? y + h - r : y + r;
            arc(c, cx, cy, 0, r, i * TAU / 4, (i + 1) * TAU / 4, colour);
        }
    }

    public static void outline(Canvas c, Box b, float r, float thick, int colour) {
        float x = b.x(), y = b.y(), w = b.w(), h = b.h();
        rect(c, x + r, y, w - 2 * r, thick, colour);
        rect(c, x + r, y + h - thick, w - 2 * r, thick, colour);
        rect(c, x, y + r, thick, h - 2 * r, colour);
        rect(c, x + w - thick, y + r, thick, h - 2 * r, colour);
        for (int i = 0; i < 4; i++) {
            float cx = i == 0 || i == 3 ? x + w - r : x + r, cy = i < 2 ? y + h - r : y + r;
            arc(c, cx, cy, r - thick, r, i * TAU / 4, (i + 1) * TAU / 4, colour);
        }
    }

    public static void panel(Canvas c, Box b) {
        round(c, b, 4, PANEL);
        outline(c, b, 4, c.pixel(), EDGE);
    }

    /** Part of a ring, or of a disc if the inner radius is 0; angles clockwise from the right [rad]. */
    public static void arc(Canvas c, float x, float y, float inner, float outer, float from, float to, int colour) {
        if (outer <= 0 || to <= from) {
            return;
        }
        float soft = Math.min(c.pixel(), outer), rim = outer - soft / 2, core = inner <= 0 ? 0 : Math.min(rim, inner + soft / 2);
        int none = colour & 0xFFFFFF;
        int sides = Math.max(1, (int) Math.ceil((to - from) / TAU * Math.max(12, Math.min(64, 10 * Math.sqrt(outer / c.pixel())))));
        float px = (float) Math.cos(from), py = (float) Math.sin(from);
        for (int i = 1; i <= sides; i++) {
            float a = from + (to - from) * i / sides, qx = (float) Math.cos(a), qy = (float) Math.sin(a);
            band(c, x, y, px, py, qx, qy, core, colour, rim, colour);
            band(c, x, y, px, py, qx, qy, rim, colour, rim + soft, none);
            if (core > 0) {
                band(c, x, y, px, py, qx, qy, Math.max(0, core - soft), none, core, colour);
            }
            px = qx;
            py = qy;
        }
    }

    private static void band(Canvas c, float x, float y, float px, float py, float qx, float qy, float in, int inside, float out, int outside) {
        c.quad(x + px * in, y + py * in, inside, x + qx * in, y + qy * in, inside, x + qx * out, y + qy * out, outside, x + px * out, y + py * out, outside);
    }

    public static void ring(Canvas c, float x, float y, float inner, float outer, int colour) {
        arc(c, x, y, inner, outer, 0, TAU, colour);
    }

    public static void disc(Canvas c, float x, float y, float r, int colour) {
        arc(c, x, y, 0, r, 0, TAU, colour);
    }

    public static void line(Canvas c, float ax, float ay, float bx, float by, float thick, int colour) {
        float dx = bx - ax, dy = by - ay, l = (float) Math.hypot(dx, dy);
        if (l < 1e-4f) {
            return;
        }
        float half = thick / 2, soft = c.pixel() / 2, nx = -dy / l, ny = dx / l;
        int none = colour & 0xFFFFFF;
        float in = Math.max(0, half - soft), out = half + soft;
        c.quad(ax + nx * in, ay + ny * in, colour, bx + nx * in, by + ny * in, colour, bx - nx * in, by - ny * in, colour, ax - nx * in, ay - ny * in, colour);
        c.quad(ax + nx * out, ay + ny * out, none, bx + nx * out, by + ny * out, none, bx + nx * in, by + ny * in, colour, ax + nx * in, ay + ny * in, colour);
        c.quad(ax - nx * in, ay - ny * in, colour, bx - nx * in, by - ny * in, colour, bx - nx * out, by - ny * out, none, ax - nx * out, ay - ny * out, none);
    }

    public static void triangle(Canvas c, float ax, float ay, float bx, float by, float cx, float cy, int colour) {
        c.quad(ax, ay, colour, bx, by, colour, cx, cy, colour, cx, cy, colour);
    }

    /** A pointed end at a place, for a line that comes in this direction. */
    public static void head(Canvas c, float x, float y, float dx, float dy, float size, int colour) {
        float l = (float) Math.hypot(dx, dy);
        dx *= size / l;
        dy *= size / l;
        triangle(c, x, y, x - dx - dy * 0.62f, y - dy + dx * 0.62f, x - dx + dy * 0.62f, y - dy - dx * 0.62f, colour);
    }

    /** A bent arrow; a negative sweep goes anticlockwise. */
    public static void round(Canvas c, float x, float y, float r, float thick, float from, float sweep, int colour) {
        arc(c, x, y, r - thick / 2, r + thick / 2, Math.min(from, from + sweep), Math.max(from, from + sweep), colour);
        float a = from + sweep, s = Math.signum(sweep), on = a + s * 3 * thick / r;
        head(c, x + r * (float) Math.cos(on), y + r * (float) Math.sin(on), -(float) Math.sin(on - s * 1.2f * thick / r) * s, (float) Math.cos(on - s * 1.2f * thick / r) * s, 4 * thick, colour);
    }

    public static void tick(Canvas c, float x, float y, float size, int colour) {
        float thick = size * 0.17f;
        line(c, x + size * 0.18f, y + size * 0.54f, x + size * 0.42f, y + size * 0.77f, thick, colour);
        line(c, x + size * 0.40f, y + size * 0.77f, x + size * 0.84f, y + size * 0.27f, thick, colour);
    }

    public static void bar(Canvas c, float x, float y, float w, float h, float part, int colour) {
        round(c, x, y, w, h, h / 2, HOLLOW);
        if (part > 0) {
            round(c, x, y, Math.max(h, w * Math.min(1, part)), h, h / 2, colour);
        }
    }

    // ------------------------------------------------------------------ text

    public static void centred(Canvas c, String text, float x, float y, float size, boolean bold, int colour) {
        c.text(text, x - c.width(text, size, bold) / 2, y, size, bold, colour);
    }

    public static void toRight(Canvas c, String text, float x, float y, float size, boolean bold, int colour) {
        c.text(text, x - c.width(text, size, bold), y, size, bold, colour);
    }

    /** As much of a line as there is room for. */
    public static String cut(Canvas c, String text, float size, boolean bold, float room) {
        if (c.width(text, size, bold) <= room) {
            return text;
        }
        int end = text.length();
        while (end > 0 && c.width(text.substring(0, end).stripTrailing() + "…", size, bold) > room) {
            end--;
        }
        return end == 0 ? "" : text.substring(0, end).stripTrailing() + "…";
    }

    /** Breaks at spaces, and within a word only if it has to. */
    public static List<String> wrap(Canvas c, String text, float size, boolean bold, float room) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n")) {
            String line = "";
            for (String word : paragraph.split(" ")) {
                String longer = line.isEmpty() ? word : line + " " + word;
                if (c.width(longer, size, bold) <= room) {
                    line = longer;
                    continue;
                }
                if (!line.isEmpty()) {
                    lines.add(line);
                }
                while (c.width(word, size, bold) > room && word.length() > 1) {
                    int end = word.length() - 1;
                    while (end > 1 && c.width(word.substring(0, end), size, bold) > room) {
                        end--;
                    }
                    lines.add(word.substring(0, end));
                    word = word.substring(end);
                }
                line = word;
            }
            lines.add(line);
        }
        return lines;
    }

    /**
     * Text over several lines, no lower than told; what does not fit ends in dots.
     *
     * @param y of the top of the first line
     * @return the top of what comes below
     */
    public static float text(Canvas c, String text, float x, float y, float room, float bottom, float size, boolean bold, int colour) {
        float high = Math.round(size * 1.3f * 2) / 2f;
        List<String> lines = wrap(c, text, size, bold, room);
        int fit = Math.max(0, (int) ((bottom - y + 0.01f) / high));
        for (int i = 0; i < Math.min(fit, lines.size()); i++) {
            String line = lines.get(i);
            if (i == fit - 1 && i < lines.size() - 1) {
                line = cut(c, line + " " + lines.get(i + 1), size, bold, room);
            }
            c.text(line, x, y + size * 0.98f, size, bold, colour);
            y += high;
        }
        return y;
    }
}
