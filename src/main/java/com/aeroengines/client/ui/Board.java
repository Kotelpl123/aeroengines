package com.aeroengines.client.ui;

import java.util.List;

import static com.aeroengines.client.ui.Paint.*;

/** What the panels of the table's screen look like, and the signs at the engine that show what the hand is doing. */
public final class Board {
    public static final float BODY = 7.5f, SMALL = 6.5f, TITLE = 9.5f;
    private static final float TAU = (float) (2 * Math.PI);

    public enum State {
        DONE, NOW, LATER
    }

    /** One thing to do at a place. */
    public record Row(Object icon, String label, String count, State state) {
    }

    /** What the hand has to do. */
    public enum Gesture {
        CARRY, PUSH, PULL, ALIGN, SPIN, TIGHTEN, LOOSEN, HOLD, RUB, LOOK
    }

    public enum Look {
        PLAIN, MAIN, DANGER, CHOSEN
    }

    private Board() {
    }

    // ------------------------------------------------------------------ the frame

    public static void backdrop(Canvas c, Layout l) {
        falling(c, 0, 0, l.width(), l.height(), 0xFF2B3037, 0xFF15171A);
        // a pool of light on the floor, where the engine hangs
        Box v = l.view();
        float x = v.midX(), y = v.midY() + v.h() * 0.1f, rx = v.w() * 0.62f, ry = v.h() * 0.62f;
        int sides = 40, light = 0x30B9C6D6;
        for (int i = 0; i < sides; i++) {
            float a = TAU * i / sides, b = TAU * (i + 1) / sides;
            c.quad(x, y, light, x + rx * cos(a), y + ry * sin(a), 0xB9C6D6, x + rx * cos(b), y + ry * sin(b), 0xB9C6D6, x, y, light);
        }
    }

    /**
     * The bar at the top.
     *
     * @param model   the real engine it is modelled on; may be empty
     * @param steps   how many there are, or 0 for no progress
     * @param quality 0 to 1, or negative while there is none
     */
    public static void top(Canvas c, Layout l, String name, String model, float done, int steps, float quality, String qualityName) {
        Box t = l.top();
        rect(c, 0, 0, t.w(), t.h(), 0xF0181A1E);
        rect(c, 0, t.h() - c.pixel(), t.w(), c.pixel(), EDGE);
        float line = t.midY() + 3, left = 10, right = t.w() - 10;
        rect(c, 0, 0, 3, t.h(), ACCENT);
        if (quality >= 0) {
            String percent = Math.round(quality * 100) + "%";
            int colour = quality >= 0.8f ? GOOD : quality >= 0.55f ? WARN : BAD;
            float x = right - 8;
            ring(c, x, t.midY(), 5, 7.5f, HOLLOW);
            arc(c, x, t.midY(), 5, 7.5f, -TAU / 4, -TAU / 4 + TAU * Math.max(0.001f, quality), colour);
            toRight(c, percent, x - 12, line, BODY, true, colour);
            right = x - 14 - c.width(percent, BODY, true);
            if (t.w() >= 400) {
                toRight(c, qualityName, right - 2, line, SMALL, false, SOFT);
                right -= 8 + c.width(qualityName, SMALL, false);
            }
        }
        float middle = t.w() / 2, wide = Math.min(220, t.w() * 0.3f), room = (steps > 0 ? middle - wide / 2 : right) - left - 10;
        String title = cut(c, name, TITLE, true, room);
        c.text(title, left, line, TITLE, true, TEXT);
        float after = left + c.width(title, TITLE, true) + 7;
        if (room + left - after > 30) {
            c.text(cut(c, model, SMALL, false, room + left - after), after, line, SMALL, false, SOFT);
        }
        if (steps > 0) {
            // a piece of the bar for every step
            float gap = steps > 14 ? 1 : 1.5f, each = (wide - (steps - 1) * gap) / steps;
            for (int i = 0; i < steps; i++) {
                float x = middle - wide / 2 + i * (each + gap), part = Math.max(0, Math.min(1, done - i));
                rect(c, x, t.midY() - 2, each, 4, part >= 1 ? GOOD : 0xFF33383F);
                if (part < 1 && done >= i) {
                    rect(c, x, t.midY() - 2, each * Math.max(part, 0.12f), 4, ACCENT);
                }
            }
        }
    }

    public static void slot(Canvas c, Box s, boolean wanted, boolean over) {
        Box in = s.in(0.5f);
        round(c, in, 2, over ? 0xFF343A43 : 0xFF14171A);
        outline(c, in, 2, c.pixel(), over ? 0xFF6A727D : 0xFF31363D);
        if (wanted) {
            outline(c, in, 2, Math.max(1, c.pixel()), ACCENT);
        }
    }

    public static void button(Canvas c, Box b, String text, Look look, boolean active, boolean over) {
        int back = switch (look) {
            case MAIN -> ACCENT;
            case DANGER -> 0xFF5B2A28;
            case CHOSEN -> 0xFF3B4049;
            case PLAIN -> RAISED;
        };
        if (!active) {
            back = 0xFF23262B;
        } else if (over) {
            back = mix(back, 0xFFFFFFFF, 0.14f);
        }
        round(c, b, 3, back);
        if (look != Look.MAIN || !active) {
            outline(c, b, 3, c.pixel(), look == Look.CHOSEN ? ACCENT : EDGE);
        }
        float size = c.width(text, BODY, look == Look.MAIN) > b.w() - 6 ? SMALL : BODY;
        centred(c, cut(c, text, size, look == Look.MAIN, b.w() - 4), b.midX(), b.midY() + size * 0.36f, size, look == Look.MAIN,
            !active ? FAINT : look == Look.MAIN ? 0xFF1A1206 : TEXT);
    }

    // ------------------------------------------------------------------ the card

    /**
     * What is to be done at one place, in order.
     *
     * @return the top of what comes below
     */
    public static float work(Canvas c, Box area, String title, String where, float done, List<Row> rows, float time) {
        float x = area.x(), y = area.y();
        y = text(c, title, x, y, area.w(), y + 25, TITLE, true, TEXT) + 1;
        c.text(cut(c, where, SMALL, false, area.w()), x, y + SMALL, SMALL, false, SOFT);
        y += SMALL + 4;
        bar(c, x, y, area.w(), 2.5f, done, done >= 1 ? GOOD : ACCENT);
        y += 7;
        float high = Math.max(11, Math.min(17, (area.bottom() - y) / Math.max(1, rows.size())));
        int fit = (int) ((area.bottom() + 1 - y) / high), now = 0;
        while (now < rows.size() - 1 && rows.get(now).state == State.DONE) {
            now++;
        }
        int from = Math.max(0, Math.min(rows.size() - fit, now - (fit > 1 ? 1 : 0)));
        for (int i = from; i < Math.min(rows.size(), from + fit); i++) {
            row(c, new Box(x, y, area.w(), high - 1.5f), rows.get(i), time);
            y += high;
        }
        return y;
    }

    private static void row(Canvas c, Box b, Row row, float time) {
        boolean now = row.state == State.NOW, done = row.state == State.DONE;
        if (now) {
            round(c, b, 2.5f, 0xFF33302A);
            round(c, b.x(), b.y(), 2, b.h(), 1, mix(ACCENT, 0xFFFFD9A8, 0.5f + 0.5f * sin(time * 4)));
        }
        float icon = Math.min(12, b.h() - 1), x = b.x() + 5, line = b.midY() + BODY * 0.36f;
        c.icon(row.icon, x, b.midY() - icon / 2, icon);
        if (done) {
            tick(c, b.right() - 11, b.midY() - 4.5f, 9, GOOD);
        }
        float right = b.right() - (done ? 14 : 4);
        if (!row.count.isEmpty() && !done) {
            toRight(c, row.count, right, line, BODY, now, now ? ACCENT : FAINT);
            right -= c.width(row.count, BODY, now) + 4;
        }
        float size = c.width(row.label, BODY, false) > right - x - icon - 4 ? SMALL : BODY;
        c.text(cut(c, row.label, size, false, right - x - icon - 4), x + icon + 4, line, size, false, now ? TEXT : done ? SOFT : FAINT);
    }

    /** All steps, with the one being done in sight. */
    public static void steps(Canvas c, Box b, String title, List<String> names, int now, float time) {
        panel(c, b);
        c.text(title, b.x() + 8, b.y() + 13, BODY, true, SOFT);
        float top = b.y() + 20, high = 12;
        int fit = (int) ((b.bottom() - 5 - top) / high), from = Math.max(0, Math.min(names.size() - fit, now - fit / 2));
        for (int i = from; i < Math.min(names.size(), from + fit); i++) {
            float y = top + (i - from) * high, mid = y + high / 2;
            if (i == now) {
                round(c, b.x() + 4, y, b.w() - 8, high - 1, 2.5f, 0xFF33302A);
            }
            if (i < now) {
                tick(c, b.x() + 7, mid - 4.5f, 8, GOOD);
            } else {
                toRight(c, String.valueOf(i + 1), b.x() + 16, mid + 2, SMALL, i == now, i == now ? ACCENT : FAINT);
            }
            c.text(cut(c, names.get(i), SMALL, i == now, b.w() - 27), b.x() + 20, mid + 2, SMALL, i == now, i == now ? TEXT : i < now ? SOFT : FAINT);
        }
        if (names.size() > fit) {
            float room = fit * high, size = room * fit / names.size();
            rect(c, b.right() - 3, top, 1, room, HOLLOW);
            rect(c, b.right() - 3, top + (room - size) * from / (names.size() - fit), 1, size, FAINT);
        }
    }

    /** One of the engines to choose from. */
    public static void engine(Canvas c, Box b, Object picture, String name, boolean chosen, boolean over) {
        round(c, b, 4, chosen ? 0xFF3A342B : over ? 0xFF31363E : 0xF0202328);
        outline(c, b, 4, chosen ? 1 : c.pixel(), chosen ? ACCENT : EDGE);
        boolean named = b.h() >= 48;
        float size = Math.min(b.w() - 6, b.h() - (named ? 21 : 4));
        c.icon(picture, b.midX() - size / 2, b.y() + (named ? 2 : (b.h() - size) / 2), size);
        if (named) {
            List<String> lines = wrap(c, name, 6, false, b.w() - 4);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                String line = i == 1 && lines.size() > 2 ? cut(c, lines.get(1) + " " + lines.get(2), 6, false, b.w() - 4) : lines.get(i);
                centred(c, line, b.midX(), b.bottom() - (lines.size() == 1 ? 7 : 11 - 7 * i), 6, false, chosen ? TEXT : SOFT);
            }
        }
    }

    /** How much of a thing is needed, and whether it is there. */
    public static void needed(Canvas c, Box b, Object icon, int count, boolean enough, boolean over) {
        round(c, b, 2, over ? 0xFF343A43 : 0xFF14171A);
        c.icon(icon, b.midX() - 8, b.y() + 1, 16);
        toRight(c, String.valueOf(count), b.right() - 1.5f, b.bottom() - 2, SMALL, true, enough ? GOOD : BAD);
    }

    // ------------------------------------------------------------------ how to move the hand

    /** A moving picture of what the hand has to do, and a sentence about it. */
    public static void hint(Canvas c, Box b, Gesture gesture, String title, String text, boolean warning, float time) {
        panel(c, b);
        if (warning) {
            round(c, b.x(), b.y(), 3, b.h(), 1.5f, BAD);
        }
        if (b.h() < 40) {
            Box picture = new Box(b.x() + 4, b.y() + 2, 30, b.h() - 4);
            show(c, picture, gesture, 0.42f, time);
            List<String> lines = wrap(c, text, SMALL, false, b.w() - 42);
            float y = b.midY() - Math.min(2, lines.size()) * 4.4f;
            text(c, text, b.x() + 38, y, b.w() - 42, b.bottom(), SMALL, false, warning ? 0xFFFFB3AE : TEXT);
            return;
        }
        Box picture = new Box(b.x() + 6, b.y() + 6, 74, b.h() - 12);
        round(c, picture, 3, 0xFF15181B);
        show(c, picture, gesture, 1, time);
        float x = picture.right() + 8, room = b.right() - 7 - x;
        float y = text(c, title, x, b.y() + 8, room, b.y() + 28, BODY, true, warning ? BAD : ACCENT) + 2;
        text(c, text, x, y, room, b.bottom() - 4, 7, false, TEXT);
    }

    private static void show(Canvas c, Box b, Gesture gesture, float s, float time) {
        float x = b.midX(), y = b.midY(), t = time * 0.55f % 1, go = smooth(Math.min(1, t / 0.7f)), alive = 1 - smooth((t - 0.82f) / 0.18f);
        int metal = 0xFF8E97A3, dark = 0xFF4A515B;
        switch (gesture) {
            case CARRY -> {
                float ax = x - 24 * s, bx = x + 20 * s, px = ax + (bx - ax) * go, py = y + 10 * s - 26 * s * sin(go * TAU / 2) * 0.6f - 4 * s * go;
                outline(c, new Box(ax - 8 * s, y + 2 * s, 16 * s, 16 * s), 2 * s, Math.max(c.pixel(), s), dark);
                outline(c, new Box(bx - 9 * s, y - 13 * s, 18 * s, 18 * s), 2 * s, Math.max(c.pixel(), s), ACCENT);
                round(c, px - 6 * s, py - 6 * s, 12 * s, 12 * s, 2 * s, fade(metal, alive));
                mouse(c, px + 9 * s, py + 9 * s, s, 1, alive);
            }
            case PUSH, PULL -> {
                float way = gesture == Gesture.PUSH ? go : 1 - go, py = y - 24 * s + 22 * s * way;
                // the piston in front of the wall of its bore
                round(c, x - 17 * s, py, 18 * s, 14 * s, 2 * s, metal);
                rect(c, x - 17 * s, py + 3 * s, 18 * s, 1.2f * s, dark);
                rect(c, x - 17 * s, py + 6 * s, 18 * s, 1.2f * s, dark);
                rect(c, x - 22 * s, y - 5 * s, 4 * s, 27 * s, 0xFF656E7A);
                rect(c, x + 2 * s, y - 5 * s, 4 * s, 27 * s, 0xFF656E7A);
                mouse(c, x + 17 * s, py + 9 * s, s, 1, 1);
                float from = gesture == Gesture.PUSH ? y - 20 * s : y + 18 * s, to = gesture == Gesture.PUSH ? y + 18 * s : y - 20 * s;
                line(c, x + 29 * s, from, x + 29 * s, to, 1.6f * s, ACCENT);
                head(c, x + 29 * s, to + Math.signum(to - from) * 3 * s, 0, to - from, 6 * s, ACCENT);
            }
            case ALIGN, SPIN, TIGHTEN, LOOSEN -> {
                boolean left = gesture == Gesture.LOOSEN;
                float a = -TAU / 4 + (left ? -1 : 1) * time * 2.4f, r = 23 * s;
                round(c, x, y, r, 1.6f * s, left ? -0.4f : TAU / 2 + 0.4f, left ? -4.2f : 4.2f, fade(ACCENT, 0.75f));
                if (gesture == Gesture.ALIGN) {
                    ring(c, x, y, 8 * s, 13 * s, 0xFFB87345);
                    disc(c, x + 14 * s * cos(a), y + 14 * s * sin(a), 2.6f * s, 0xFFB87345);
                } else {
                    hexagon(c, x, y, 8 * s, a, metal);
                    if (gesture != Gesture.SPIN) {
                        line(c, x + 7 * s * cos(a), y + 7 * s * sin(a), x + 20 * s * cos(a), y + 20 * s * sin(a), 5 * s, 0xFFC4CBD4);
                        ring(c, x, y, 7.5f * s, 11 * s, 0xFFC4CBD4);
                    }
                }
                mouse(c, x + (r + 3 * s) * cos(a), y + (r + 3 * s) * sin(a) * 0.8f, s, left ? 2 : 1, 1);
            }
            case HOLD -> {
                boolean down = t < 0.7f;
                hexagon(c, x - 12 * s, y, 9 * s, down ? time * 14 : 0, metal);
                if (down) {
                    round(c, x - 12 * s, y, 15 * s, 1.6f * s, 0, 4.6f, fade(ACCENT, 0.75f));
                }
                mouse(c, x + 18 * s, y, 1.4f * s, down ? 1 : 0, 1);
            }
            case RUB -> {
                disc(c, x, y + 3 * s, 21 * s, 0xFF33383F);
                disc(c, x, y + 3 * s, 21 * s * (0.35f + 0.6f * go), fade(0xFFB07A2A, 0.7f));
                float px = x + 15 * s * sin(time * 7), py = y - 9 * s + 24 * s * go;
                mouse(c, px, py, s, 1, 1);
            }
            case LOOK -> {
                float px = x + 18 * s * sin(time * 1.8f);
                box(c, x, y - 6 * s, 13 * s, sin(time * 1.8f) * 0.9f, metal);
                line(c, x - 22 * s, y + 21 * s, x + 22 * s, y + 21 * s, 1.2f * s, fade(ACCENT, 0.6f));
                head(c, x - 26 * s, y + 21 * s, -1, 0, 5 * s, ACCENT);
                head(c, x + 26 * s, y + 21 * s, 1, 0, 5 * s, ACCENT);
                mouse(c, px, y + 17 * s, s, 2, 1);
            }
        }
    }

    /** A block seen from a little above, turned this far. */
    private static void box(Canvas c, float x, float y, float r, float turn, int colour) {
        float[] px = new float[4], pz = new float[4];
        for (int i = 0; i < 4; i++) {
            px[i] = r * cos(turn + TAU / 8 + i * TAU / 4) * 1.2f;
            pz[i] = r * sin(turn + TAU / 8 + i * TAU / 4) * 0.42f;
        }
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            if (px[j] < px[i]) {
                int side = mix(colour, 0xFF000000, 0.25f + 0.35f * (0.5f + (px[i] + px[j]) / (3 * r)));
                c.quad(x + px[i], y + pz[i] - r * 0.5f, side, x + px[j], y + pz[j] - r * 0.5f, side, x + px[j], y + pz[j] + r * 0.6f, side, x + px[i], y + pz[i] + r * 0.6f, side);
            }
        }
        c.quad(x + px[0], y + pz[0] - r * 0.5f, colour, x + px[1], y + pz[1] - r * 0.5f, colour, x + px[2], y + pz[2] - r * 0.5f, colour, x + px[3], y + pz[3] - r * 0.5f, colour);
    }

    private static void hexagon(Canvas c, float x, float y, float r, float turn, int colour) {
        for (int i = 0; i < 6; i++) {
            float a = turn + i * TAU / 6, b = turn + (i + 1) * TAU / 6;
            triangle(c, x, y, x + r * cos(a), y + r * sin(a), x + r * cos(b), y + r * sin(b), colour);
        }
        disc(c, x, y, r * 0.5f, mix(colour, 0xFF000000, 0.3f));
        line(c, x, y, x + r * 0.8f * cos(turn), y + r * 0.8f * sin(turn), r * 0.18f, 0xFF20242A);
    }

    /** @param pressed 1 for the left button, 2 for the right one, 0 for none */
    private static void mouse(Canvas c, float x, float y, float s, int pressed, float alive) {
        float w = 13 * s, h = 18 * s;
        round(c, x - w / 2 - s, y - h / 2 - s, w + 2 * s, h + 2 * s, 6.5f * s, fade(0xFF15181B, alive));
        round(c, x - w / 2, y - h / 2, w, h, 5.5f * s, fade(0xFFE9EBEE, alive));
        if (pressed > 0) {
            float px = pressed == 1 ? x - w / 2 : x + 0.5f * s;
            round(c, px, y - h / 2, w / 2 - 0.5f * s, h * 0.45f, 2.5f * s, fade(ACCENT, alive));
        }
        rect(c, x - 0.5f * s, y - h / 2, s, h * 0.45f, fade(0xFF6B727C, alive));
        rect(c, x - w / 2, y - h * 0.05f, w, s, fade(0xFF6B727C, alive));
    }

    // ------------------------------------------------------------------ signs at the engine

    /** A hole that still waits for its bolt, or a bolt that is not tight yet. */
    public static void hole(Canvas c, float x, float y, float r, boolean empty, boolean next, boolean over, float time) {
        int colour = next ? ACCENT : empty ? 0xFFE9EBEE : WARN;
        if (empty) {
            disc(c, x, y, r * 0.75f, 0xC00B0C0E);
        }
        ring(c, x, y, r - 0.8f, r + (over ? 0.8f : 0.2f), fade(colour, next || over ? 1 : 0.75f));
        if (next) {
            float t = time * 0.9f % 1;
            ring(c, x, y, r + 1 + 7 * t, r + 2 + 7 * t, fade(ACCENT, 1 - t));
        }
    }

    /** What a place is waiting for. */
    public static void place(Canvas c, float x, float y, Object icon, boolean now, boolean over, float time) {
        float r = now || over ? 10 : 7;
        disc(c, x, y, r, over ? 0xF0343A43 : 0xE01A1D21);
        ring(c, x, y, r - (now || over ? 1.2f : 0.6f), r, now || over ? ACCENT : 0xFF59616C);
        c.icon(icon, x - r * 0.68f, y - r * 0.68f, r * 1.36f);
        if (now) {
            float t = time * 0.8f % 1;
            ring(c, x, y, r + 1 + 8 * t, r + 2 + 8 * t, fade(ACCENT, 1 - t));
        }
    }

    /**
     * The way a part has to go.
     *
     * @param part how far in it is
     */
    public static void guide(Canvas c, float ax, float ay, float bx, float by, float part, boolean stiff, float time) {
        float dx = bx - ax, dy = by - ay, l = (float) Math.hypot(dx, dy);
        line(c, ax, ay, bx, by, 5, 0x90101214);
        line(c, ax, ay, ax + dx * part, ay + dy * part, 3, stiff ? WARN : ACCENT);
        for (float at = time * 26 % 13; at < l - 3; at += 13) {
            if (at > part * l) {
                head(c, ax + dx * at / l, ay + dy * at / l, dx, dy, 5, fade(TEXT, 0.8f));
            }
        }
        disc(c, bx, by, 4, 0xFF101214);
        ring(c, bx, by, 2.6f, 4, stiff ? WARN : ACCENT);
    }

    /** How far something has got, round a point. */
    public static void progress(Canvas c, float x, float y, float r, float part, String text) {
        ring(c, x, y, r, r + 3.5f, 0xC0101214);
        if (part > 0) {
            arc(c, x, y, r + 0.6f, r + 2.9f, -TAU / 4, -TAU / 4 + TAU * Math.min(1, part), part >= 1 ? GOOD : ACCENT);
        }
        if (!text.isEmpty()) {
            pill(c, text, x, y + r + 12, TEXT);
        }
    }

    /**
     * How the gasket lies: its tab has to come to the mark.
     *
     * @param mark where that is [rad], clockwise from the right
     * @param off  how far on from there the tab is
     */
    public static void dial(Canvas c, float x, float y, float r, float mark, float off) {
        ring(c, x, y, r, r + 1, 0x90E9EBEE);
        float mx = cos(mark), my = sin(mark);
        triangle(c, x + (r + 2) * mx, y + (r + 2) * my, x + (r + 10) * mx - 4 * my, y + (r + 10) * my + 4 * mx, x + (r + 10) * mx + 4 * my, y + (r + 10) * my - 4 * mx, GOOD);
        float a = mark + off;
        disc(c, x + r * cos(a), y + r * sin(a), 4, 0xFF101214);
        disc(c, x + r * cos(a), y + r * sin(a), 3, Math.abs(off) < 0.2f ? GOOD : ACCENT);
        if (Math.abs(off) > 0.35f) {
            round(c, x, y, r - 5, 1.4f, a - Math.signum(off) * 0.2f, -Math.signum(off) * Math.min(1.2f, Math.abs(off) - 0.2f), 0xC0F08A24);
        }
    }

    /**
     * How tight a bolt is, round its head.
     *
     * @param low,high,breaks from where on it holds, is too tight, and strips
     */
    public static void gauge(Canvas c, float x, float y, float r, float low, float high, float breaks, float torque, String text) {
        float from = TAU * 0.375f, all = TAU * 0.75f, full = breaks * 1.05f;
        arc(c, x, y, r - 1.5f, r + 7, from - 0.05f, from + all + 0.05f, 0xD0101214);
        arc(c, x, y, r + 0.5f, r + 5, from, from + all * low / full, 0xFF4B515A);
        arc(c, x, y, r + 0.5f, r + 5, from + all * low / full, from + all * high / full, 0xFF2F8A5A);
        arc(c, x, y, r + 0.5f, r + 5, from + all * high / full, from + all * breaks / full, 0xFFB4632A);
        arc(c, x, y, r + 0.5f, r + 5, from + all * breaks / full, from + all, 0xFFB03733);
        float right = from + all / full, a = from + all * Math.min(1, torque / full);
        line(c, x + (r + 5) * cos(right), y + (r + 5) * sin(right), x + (r + 9) * cos(right), y + (r + 9) * sin(right), 1.4f, TEXT);
        line(c, x + (r - 3) * cos(a), y + (r - 3) * sin(a), x + (r + 7) * cos(a), y + (r + 7) * sin(a), 2, 0xFFFFFFFF);
        pill(c, text, x, y + r + 4, torque < low ? WARN : torque <= high ? GOOD : BAD);
    }

    /** A short text in a dark lozenge. */
    public static void pill(Canvas c, String text, float x, float y, int colour) {
        float w = c.width(text, BODY, true) + 10;
        round(c, x - w / 2, y - 6, w, 12, 6, 0xE0101214);
        centred(c, text, x, y + 2.7f, BODY, true, colour);
    }

    private static float smooth(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
    }

    private static float cos(double a) {
        return (float) Math.cos(a);
    }
}
