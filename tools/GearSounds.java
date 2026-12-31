import java.util.Random;

/** Gearboxes: teeth that pass each other, dogs that fall in, valves that open, and what breaks. */
class GearSounds extends Dsp {
    private static final int LOOP = 1 << 17, LONG = 1 << 17;

    private static double[] seconds(double t) {
        return new double[(int) (t * RATE)];
    }

    private static double hit(double t, double after, double decay) {
        return t < after ? 0 : (1 - Math.exp(-(t - after) / 0.0004)) * Math.exp(-(t - after) / decay);
    }

    /** A lump of metal that is struck: it rings at frequencies that do not fit each other. */
    private static double ring(double t, double after, double f, double decay) {
        if (t < after) {
            return 0;
        }
        double u = t - after, w = 2 * Math.PI * f * u;
        return (1 - Math.exp(-u / 0.0003)) * (Math.exp(-u / decay) * Math.sin(w) + 0.6 * Math.exp(-u / decay * 1.6) * Math.sin(1.62 * w + 1) + 0.4 * Math.exp(-u / decay * 2.4) * Math.sin(2.77 * w + 2));
    }

    private static double[] done(double[] s, double fade, double peak, double drive, int seed) {
        return finish(fade(outdoors(s, 0.16, seed, false), fade), peak, drive, false);
    }

    /**
     * Two pairs of gears. Each tooth that comes into mesh pushes a little; no wheel is quite round, so the note swells
     * with every turn of its shaft, which the ear hears as tones beside it.
     *
     * @param pairs {teeth, turns of its shaft a second, loudness}
     * @param sharp how much is left of each higher harmonic: little for slanted teeth, a lot for straight ones
     */
    static double[] whine(double[][] pairs, double sharp, double rumble, int seed) {
        double[] s = noise(LOOP, seed, f -> band(f, 420, 1.3) + 0.25 * band(f, 2600, 1.0));
        level(s, rumble);
        for (int k = 0; k < pairs.length; k++) {
            double turns = pairs[k][1], mesh = pairs[k][0] * turns;
            for (int h = 1; h <= 6 && mesh * h < 13000; h++) {
                double a = pairs[k][2] * Math.pow(sharp, h - 1);
                tone(s, mesh * h, a, 0.0003, seed + 7 * k + h);
                for (int side = 1; side <= 2; side++) {
                    tone(s, mesh * h + side * turns, a * 0.30 / side, 0.0003, seed + 50 + 7 * k + h);
                    tone(s, mesh * h - side * turns, a * 0.26 / side, 0.0003, seed + 90 + 7 * k + h);
                }
                double centre = mesh * h;
                mix(s, 0.35 * a, noise(LOOP, seed + 130 + 7 * k + h, f -> band(f, centre, 0.03)));
            }
        }
        return finish(outdoors(s, 0.05, seed + 1, true), 0.62, 0.95, true);
    }

    /** Some four hundred steel links a turn, of several widths on purpose, so that it whirrs and does not sing. */
    static double[] belt() {
        double[] s = noise(LOOP, 511, f -> band(f, 2500, 0.16) + 0.55 * band(f, 5000, 0.14) + 0.35 * band(f, 900, 0.9) + 0.25 * band(f, 260, 0.8));
        double[] sway = noise(LOOP, 512, f -> f < 14 ? 1 : 0);
        for (int i = 0; i < s.length; i++) {
            s[i] *= 1 + 0.22 * sway[i];
        }
        tone(s, 27 * 43.0, 0.40, 0.0005, 3);
        tone(s, 27 * 86.0, 0.16, 0.0005, 4);
        tone(s, 43, 0.12, 0.001, 5);
        return finish(outdoors(s, 0.05, 513, true), 0.55, 0.9, true);
    }

    /** Clutch down, the cone of the synchroniser rubs for a moment, and the sleeve slides home. */
    static double[] shift() {
        double[] s = seconds(0.65), rub = noise(LONG, 521, f -> band(f, 1700, 0.5)), dust = noise(LONG, 522, f -> band(f, 3000, 1));
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE, cone = Math.exp(-Math.pow((t - 0.10) / 0.045, 2));
            s[i] = 0.9 * hit(t, 0.004, 0.016) * Math.sin(2 * Math.PI * 210 * t) + 0.30 * ring(t, 0.004, 1450, 0.010)
                + 0.16 * rub[i] * cone + 1.5 * hit(t, 0.155, 0.026) * Math.sin(2 * Math.PI * 128 * t) + 0.65 * ring(t, 0.155, 890, 0.022) + 0.35 * dust[i] * hit(t, 0.155, 0.006);
        }
        return done(s, 0.25, 0.66, 1.1, 523);
    }

    /** Square teeth fall into each other at once: a crack like a hammer on an anvil. */
    static double[] dog() {
        double[] s = seconds(0.55), dust = noise(LONG, 526, f -> band(f, 4200, 1));
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            s[i] = 1.7 * hit(t, 0.004, 0.018) * Math.sin(2 * Math.PI * 165 * t) + 1.3 * ring(t, 0.004, 1240, 0.030) + 0.7 * ring(t, 0.019, 1920, 0.018)
                + 0.8 * dust[i] * hit(t, 0.004, 0.005) + 0.5 * ring(t, 0.046, 980, 0.014);
        }
        return done(s, 0.25, 0.80, 1.35, 527);
    }

    /** Oil under pressure closes a clutch: a tick of the valve, a sigh, and a soft push. */
    static double[] valve() {
        double[] s = seconds(0.60), sigh = noise(LONG, 531, f -> band(f, 1300, 0.9) + 0.3 * band(f, 4200, 0.7));
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            s[i] = 0.45 * ring(t, 0.004, 2300, 0.006) + 0.22 * sigh[i] * (1 - Math.exp(-t / 0.02)) * Math.exp(-t / 0.10)
                + 1.3 * hit(t, 0.120, 0.050) * Math.sin(2 * Math.PI * 88 * t) + 0.25 * ring(t, 0.120, 520, 0.020);
        }
        return done(s, 0.25, 0.55, 1.0, 532);
    }

    /** Teeth that turn at different speeds knock against each other a hundred times a second. */
    static double[] grind() {
        double[] s = seconds(1.05), dust = noise(LONG, 536, f -> band(f, 3300, 0.9) + 0.4 * band(f, 900, 0.8));
        Random random = new Random(537);
        double at = 0.01, gap = 1 / 165.0;
        while (at < 0.80) {
            double a = (0.55 + 0.6 * random.nextDouble()) * Math.min(1, at / 0.05 + 0.4) * (at > 0.62 ? 1 - (at - 0.62) / 0.2 : 1), f = 1050 + 380 * random.nextDouble();
            int from = (int) (at * RATE);
            for (int i = 0; i < 1500 && from + i < s.length; i++) {
                double t = i / (double) RATE;
                s[from + i] += a * (ring(t, 0, f, 0.007) + 0.7 * ring(t, 0, 2.3 * f, 0.004) + 0.45 * dust[from + i] * Math.exp(-t / 0.003) + 0.9 * Math.exp(-t / 0.006) * Math.sin(2 * Math.PI * 240 * t));
            }
            at += gap * (0.72 + 0.56 * random.nextDouble());
            gap *= 1.0035;
        }
        for (int i = 0; i < s.length; i++) {
            s[i] += 1.4 * hit(i / (double) RATE, 0.80, 0.03) * Math.sin(2 * Math.PI * 140 * i / RATE);
        }
        return done(s, 0.22, 0.84, 1.5, 538);
    }

    /** A tooth lets go, the next ones follow, and all of it goes round once more inside the case. */
    static double[] smash() {
        double[] s = seconds(2.2), deep = steepen(noise(LONG, 541, f -> band(f, 85, 1.0) + 0.5 * band(f, 420, 1.2) + 0.2 * band(f, 2800, 1)), 6);
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            s[i] = deep[i] * (2.0 * hit(t, 0, 0.07) + 1.0 * hit(t, 0.14, 0.05) + 0.7 * hit(t, 0.31, 0.04)) + 1.7 * hit(t, 0, 0.10) * Math.sin(2 * Math.PI * (74 * t - 18 * t * t));
        }
        Random random = new Random(542);
        for (int k = 0; k < 46; k++) {
            double at = 0.002 + 1.35 * Math.pow(random.nextDouble(), 1.7), f = 620 + 2100 * random.nextDouble(), a = 0.95 * Math.exp(-at / 0.6) * (0.35 + random.nextDouble()), decay = 0.010 + 0.035 * random.nextDouble();
            int from = (int) (at * RATE);
            for (int i = 0; i < 7000 && from + i < s.length; i++) {
                s[from + i] += a * ring(i / (double) RATE, 0, f, decay);
            }
        }
        return done(s, 0.6, 0.93, 1.5, 543);
    }
}
