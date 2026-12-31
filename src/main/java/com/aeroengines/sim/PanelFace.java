package com.aeroengines.sim;

import java.util.List;
import java.util.Locale;

/**
 * Draws what moves and shines on an instrument panel: scales, needles, lights and the hour meter. All sizes are in blocks,
 * from the middle of the panel to the right, up and towards the pilot. It knows nothing of the game, so tools/PanelPreview
 * can make a picture of it.
 */
public final class PanelFace {
    /** Same as in tools/PanelModels: middles of the dials and their size. */
    static final float[] DIAL_X = {-0.315f, 0, 0.315f}, DIAL_Y = {0.265f, -0.065f};
    static final float DIAL = 0.140f;
    /** Where the switches are; see InstrumentPanelBlock. */
    public static final double SWITCH_Y = -0.345, COCK_X = -0.385, HEAT_X = -0.225;
    private static final float LIGHT_X = 0.247f, LIGHT_Y = -0.313f, LIGHT_WIDE = 0.106f, LIGHT_HIGH = 0.054f;
    private static final int WHITE = 0xFFE9E6DA, GREY = 0xFF9A9890;

    /** How brightly something is lit. */
    public enum Glow {
        /** By the light in the room. */
        NONE,
        /** By the small lamps in the dials. */
        LAMP,
        /** It shines itself. */
        FULL
    }

    public interface Pen {
        /** Four corners, counter-clockwise. */
        void quad(float z, int argb, Glow glow, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3);

        /** A straight line with soft edges, as wide as this at each end. */
        void line(float z, int argb, Glow glow, float x0, float y0, float x1, float y1, float w0, float w1);

        /** One line, with its middle here; the letters are 7 high in their own units, and a unit is this big. */
        void text(String text, float x, float y, float unit, int argb, Glow glow);

        /** In the letters' own units. */
        float width(String text);

        /** From the language files, below "gauge.aeroengines.". */
        String say(String key);
    }

    private final Pen pen;

    public PanelFace(Pen pen) {
        this.pen = pen;
    }

    /**
     * @param sim     null when no engine is connected
     * @param needles where they point [degrees from straight up]
     * @param blink   whether what blinks is on at the moment
     */
    public void draw(EngineSim sim, List<Gauge> gauges, float[] needles, boolean powered, boolean blink) {
        for (int i = 0; i < Math.min(6, gauges.size()); i++) {
            dial(gauges.get(i), needles[i], DIAL_X[i % 3], DIAL_Y[i / 3], powered ? Glow.LAMP : Glow.NONE);
        }
        lower(sim, powered, blink);
    }

    private void dial(Gauge gauge, float needle, float x, float y, Glow glow) {
        float r = DIAL * 0.95f;
        for (Gauge.Band band : gauge.bands()) {
            arc(x, y, r * 0.90f, r, gauge.angle(band.from()), gauge.angle(band.to()), 0.0012f, switch (band.colour()) {
                case GREEN -> 0xFF2F9A46;
                case YELLOW -> 0xFFD9B32A;
                case RED -> 0xFFC8301F;
            }, glow);
        }
        int numbers = gauge.numbers(), parts = numbers > 6 ? 2 : 5;
        for (int i = 0; i <= numbers * parts; i++) {
            boolean big = i % parts == 0;
            mark(x, y, gauge.angle(gauge.step() * i / parts), big ? r * 0.79f : r * 0.87f, r * 0.985f, big ? 0.0034f : 0.0019f, 0.0018f, glow);
        }
        // long numbers would touch if there were one at every mark
        int every = numbers > 6 && longest(gauge) > 2 ? 2 : 1;
        for (int i = 0; i <= numbers; i += every) {
            String number = gauge.number(i);
            double a = Math.toRadians(gauge.angle(gauge.step() * i));
            float far = r * (number.length() > 2 ? 0.56f : 0.63f);
            text(number, x + (float) Math.sin(a) * far, y + (float) Math.cos(a) * far, 0.0030f, WHITE, glow);
        }
        // at the bottom, where the scale leaves room and the needle never comes
        text(pen.say(gauge.key()), x, y - r * 0.71f, 0.0026f, WHITE, glow, r * 1.06f);
        String[] unit = gauge.unit().split(" ");
        text(unit[0], x, y - r * 0.40f, 0.0022f, GREY, glow, r * 0.40f);
        if (unit.length > 1) {
            // "times 100" above the middle
            text(unit[1], x, y + r * 0.27f, 0.0022f, GREY, glow, r * 0.40f);
        }

        // the needle, with its short tail and the cap it turns on
        double a = Math.toRadians(needle);
        float s = (float) Math.sin(a), c = (float) Math.cos(a), z = 0.0075f, w = 0.0042f, tip = r * 0.90f, tail = -r * 0.24f;
        pen.line(z, 0xFFF3F0E4, glow, x + s * tail, y + c * tail, x + s * tip, y + c * tip, w * 2.8f, w * 0.6f);
        arc(x, y, 0, r * 0.105f, 0, 360, z + 0.001f, 0xFF2A2A2D, glow);
        // a gleam on the glass
        arc(x, y, r * 0.80f, r * 0.97f, -62, -22, z + 0.002f, 0x14FFFFFF, Glow.NONE);
    }

    private static int longest(Gauge gauge) {
        int most = 0;
        for (int i = 0; i <= gauge.numbers(); i++) {
            most = Math.max(most, gauge.number(i).length());
        }
        return most;
    }

    private void lower(EngineSim sim, boolean powered, boolean blink) {
        float y = (float) SWITCH_Y;
        Glow lamp = powered ? Glow.LAMP : Glow.NONE;
        text(pen.say("switch.fuel"), (float) COCK_X, y - 0.085f, 0.0026f, WHITE, lamp);
        text(pen.say("switch.heat"), (float) HEAT_X, y - 0.085f, 0.0026f, WHITE, lamp);

        // drums with the hours it has run, the last one in tenths
        double hours = sim == null ? 0 : sim.seconds / 3600;
        String count = String.format(Locale.ROOT, "%05d", (int) Math.min(99999, hours)), tenth = String.valueOf((int) (hours * 10) % 10);
        for (int i = 0; i < 6; i++) {
            float x = -0.088f + 0.031f * i;
            quad(0.0012f, i == 5 ? 0xFFDAD6C8 : 0xFF151517, Glow.NONE, x, y - 0.024f, x + 0.029f, y - 0.024f, x + 0.029f, y + 0.026f, x, y + 0.026f);
            text(i == 5 ? tenth : count.substring(i, i + 1), x + 0.0145f, y, 0.0038f, i == 5 ? 0xFF1A1A1A : WHITE, Glow.NONE);
        }
        text(pen.say("hours"), 0.005f, y - 0.085f, 0.0026f, WHITE, lamp);

        Gauge.Light[] lights = Gauge.Light.values();
        for (int i = 0; i < lights.length; i++) {
            Gauge.Light light = lights[i];
            float x = LIGHT_X + (i % 2) * (LIGHT_WIDE + 0.008f), top = LIGHT_Y - (i / 2) * (LIGHT_HIGH + 0.008f), w = LIGHT_WIDE / 2, h = LIGHT_HIGH / 2;
            // they shine only while there is current, and fire blinks
            boolean on = powered && sim != null && light.isOn(sim) && (light != Gauge.Light.FIRE || blink);
            quad(0.0012f, on ? light.red ? 0xFFFF3A24 : 0xFFFFB627 : light.red ? 0xFF3A1512 : 0xFF3A2C12, on ? Glow.FULL : Glow.NONE, x - w, top - h, x + w, top - h, x + w, top + h, x - w, top + h);
            text(pen.say("light." + light.name().toLowerCase(Locale.ROOT)), x, top, 0.0028f, on ? 0xFF1A0A06 : 0xFF8A8074, on ? Glow.FULL : Glow.NONE, LIGHT_WIDE * 0.92f);
        }
    }

    private void text(String text, float x, float y, float unit, int colour, Glow glow) {
        text(text, x, y, unit, colour, glow, DIAL * 1.02f);
    }

    /** Smaller if it would be wider than this. */
    private void text(String text, float x, float y, float unit, int colour, Glow glow, float most) {
        float wide = pen.width(text);
        if (wide > 0) {
            pen.text(text, x, y, Math.min(unit, most / wide), colour, glow);
        }
    }

    /** From the inner to the outer radius, clockwise from straight up. */
    private void arc(float x, float y, float inner, float outer, double from, double to, float z, int colour, Glow glow) {
        int parts = Math.max(1, (int) Math.ceil((to - from) / 12));
        for (int i = 0; i < parts; i++) {
            double a = Math.toRadians(from + (to - from) * i / parts), b = Math.toRadians(from + (to - from) * (i + 1) / parts);
            float sa = (float) Math.sin(a), ca = (float) Math.cos(a), sb = (float) Math.sin(b), cb = (float) Math.cos(b);
            quad(z, colour, glow, x + sa * inner, y + ca * inner, x + sb * inner, y + cb * inner, x + sb * outer, y + cb * outer, x + sa * outer, y + ca * outer);
        }
    }

    private void mark(float x, float y, double angle, float from, float to, float wide, float z, Glow glow) {
        double a = Math.toRadians(angle);
        float s = (float) Math.sin(a), c = (float) Math.cos(a);
        pen.line(z, WHITE, glow, x + s * from, y + c * from, x + s * to, y + c * to, wide, wide);
    }

    /** The other way round it would not be seen, so the corners are put in order here. */
    private void quad(float z, int argb, Glow glow, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3) {
        float turn = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0) + (x2 - x0) * (y3 - y0) - (y2 - y0) * (x3 - x0);
        if (turn >= 0) {
            pen.quad(z, argb, glow, x0, y0, x1, y1, x2, y2, x3, y3);
        } else {
            pen.quad(z, argb, glow, x0, y0, x3, y3, x2, y2, x1, y1);
        }
    }
}
