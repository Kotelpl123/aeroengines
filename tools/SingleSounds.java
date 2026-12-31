import java.util.Random;

/** Sounds that are heard once: starting, lighting up, stopping, breaking. */
class SingleSounds extends Dsp {
    private static double[] seconds(double t) {
        return new double[(int) (t * RATE)];
    }

    private static double hit(double t, double after, double decay) {
        return t < after ? 0 : (1 - Math.exp(-(t - after) / 0.0006)) * Math.exp(-(t - after) / decay);
    }

    private static double[] done(double[] s, double fade, double peak, double drive, int seed) {
        return finish(fade(outdoors(s, 0.22, seed, false), fade), peak, drive, false);
    }

    /** A small electric motor drags the crankshaft over one compression after another. */
    static double[] starterElectric() {
        double[] s = seconds(2.6), air = noise(LONG, 51, f -> band(f, 1500, 1.1)), body = noise(LONG, 52, f -> band(f, 420, 0.7));
        double phase = 0, crank = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE, up = 1 - Math.exp(-t / 0.10);
            crank += 2 * Math.PI * 6.4 * up / RATE;
            double squeeze = Math.pow(Math.max(0, Math.sin(crank)), 1.5), load = 1 - 0.30 * squeeze;
            phase += 2 * Math.PI * 172 * up * load / RATE;
            double v = 0;
            for (int h = 1; h <= 12; h++) {
                v += Math.sin(h * phase + h * h * 0.7) / Math.pow(h, 0.75) * (h % 3 == 0 ? 1.3 : 0.7);
            }
            s[i] = 0.36 * v * load + 0.40 * air[i] * (0.25 + 0.4 * squeeze) + 0.9 * body[i] * squeeze
                + 2.2 * hit(t, 0, 0.012) * Math.sin(2 * Math.PI * 340 * t) + 1.5 * hit(t, 0, 0.030) * Math.sin(2 * Math.PI * 130 * t);
        }
        return done(s, 0.25, 0.72, 1.1, 53);
    }

    /** The old way for big engines: a flywheel is wound up until it howls, then a clutch throws it onto the crankshaft. */
    static double[] starterInertia() {
        double[] s = seconds(4.0), air = noise(LONG, 55, f -> band(f, 1900, 1.0)), body = noise(LONG, 56, f -> band(f, 230, 0.9));
        double phase = 0, crank = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE, engaged = Math.max(0, t - 2.0);
            double f = t < 2 ? 150 + 1050 * (1 - Math.exp(-t / 1.1)) : 1030 * Math.exp(-engaged / 1.5) + 160;
            phase += 2 * Math.PI * f / RATE;
            double v = Math.sin(phase) + 0.6 * Math.sin(2 * phase + 1) + 0.35 * Math.sin(3.02 * phase) + 0.2 * Math.sin(5 * phase);
            double load = 0;
            if (t >= 2) {
                crank += 2 * Math.PI * 5.0 * Math.min(1, engaged / 0.25) / RATE;
                load = Math.pow(Math.max(0, Math.sin(crank)), 1.3);
            }
            s[i] = 0.5 * v * Math.min(1, t / 0.3) * (1 - 0.35 * load) * (0.4 + 0.6 * f / 1200) + 0.12 * air[i] * f / 1200 + 1.5 * body[i] * load
                + 3.0 * hit(t, 2.0, 0.05) * Math.sin(2 * Math.PI * 95 * t) + 1.6 * hit(t, 2.0, 0.012) * Math.sin(2 * Math.PI * 1300 * t);
        }
        return done(s, 0.3, 0.76, 1.15, 57);
    }

    /** Compressed air turns the compressor: a hiss, and under it a note that climbs. */
    static double[] starterAir() {
        double[] s = seconds(4.2), hiss = noise(LONG, 58, f -> band(f, 3600, 0.8) + 0.4 * band(f, 900, 1.0));
        double phase = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE, up = 1 - Math.exp(-t / 1.9);
            phase += 2 * Math.PI * (120 + 1750 * up) / RATE;
            double open = 1 - Math.exp(-t / 0.05);
            s[i] = hiss[i] * open * (0.55 + 0.35 * Math.exp(-t / 0.25))
                + up * (0.38 * Math.sin(phase) + 0.22 * Math.sin(1.52 * phase + 1) + 0.16 * Math.sin(2.31 * phase)) + 1.4 * hit(t, 0, 0.02) * Math.sin(2 * Math.PI * 210 * t);
        }
        return done(s, 0.9, 0.6, 1.0, 59);
    }

    /** Air from a bottle straight into the cylinders: sharp gasps that come faster and faster. */
    static double[] starterPneumatic() {
        double[] s = seconds(2.6), hiss = noise(LONG, 61, f -> band(f, 2300, 1.0) + 0.5 * band(f, 500, 1.0)), body = noise(LONG, 62, f -> band(f, 130, 0.9));
        double at = 0, turn = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            turn += (3.0 + 5.5 * Math.min(1, t / 1.8)) / RATE;
            double x = turn - at;
            if (x >= 1) {
                at += 1;
                x -= 1;
            }
            double gasp = (1 - Math.exp(-x / 0.02)) * Math.exp(-x / 0.22);
            s[i] = hiss[i] * (0.18 + 1.1 * gasp) + 1.3 * body[i] * gasp + 1.5 * hit(t, 0, 0.02) * Math.sin(2 * Math.PI * 260 * t);
        }
        return done(s, 0.35, 0.72, 1.15, 63);
    }

    /** A mechanic swings the propeller: the engine sighs through one compression after another and the magneto clicks. */
    static double[] starterHand() {
        double[] s = seconds(1.8), sigh = noise(LONG, 64, f -> band(f, 480, 1.0) + 0.3 * band(f, 1700, 0.9));
        double[] pulls = {0.10, 0.42, 0.70, 0.95, 1.17, 1.37};
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE, v = 0;
            for (int k = 0; k < pulls.length; k++) {
                double u = t - pulls[k];
                v += sigh[i] * Math.exp(-Math.pow(u / 0.055, 2)) * (0.6 + 0.12 * k);
                v += hit(t, pulls[k] + 0.075, 0.006) * (0.9 * Math.sin(2 * Math.PI * 1900 * t) + 0.6 * Math.sin(2 * Math.PI * 3300 * t));
                v += 0.9 * hit(t, pulls[k] + 0.07, 0.03) * Math.sin(2 * Math.PI * 120 * t);
            }
            s[i] = v;
        }
        return done(s, 0.25, 0.6, 1.05, 65);
    }

    /** A heavy relay closes. */
    static double[] contactor() {
        double[] s = seconds(0.55), dust = noise(LONG, 66, f -> band(f, 2500, 1.0));
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            s[i] = 1.6 * hit(t, 0.01, 0.018) * Math.sin(2 * Math.PI * 175 * t) + 0.9 * hit(t, 0.01, 0.007) * Math.sin(2 * Math.PI * 1450 * t)
                + 0.5 * hit(t, 0.026, 0.005) * Math.sin(2 * Math.PI * 2300 * t) + 0.5 * dust[i] * hit(t, 0.01, 0.006)
                + 0.10 * Math.sin(2 * Math.PI * 100 * t) * (1 - Math.exp(-t / 0.05)) * Math.exp(-t / 0.2);
        }
        return done(s, 0.2, 0.6, 1.0, 67);
    }

    /** Igniters tick, then the fuel takes fire with a soft thump. */
    static double[] ignitionTurbine() {
        double[] s = seconds(2.0), fire = noise(LONG, 75, f -> band(f, 150, 1.2) + 0.25 * band(f, 700, 1.0)), spark = noise(LONG, 76, f -> band(f, 5000, 0.8));
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE, v = 0;
            for (int k = 0; k < 7; k++) {
                v += 0.45 * spark[i] * hit(t, 0.02 + 0.13 * k, 0.0022);
            }
            double u = Math.max(0, t - 0.42);
            v += fire[i] * (1 - Math.exp(-u / 0.09)) * (0.35 + 1.0 * Math.exp(-u / 0.35)) + 0.9 * (1 - Math.exp(-u / 0.03)) * Math.exp(-u / 0.13) * Math.sin(2 * Math.PI * 62 * u);
            s[i] = v;
        }
        return done(s, 1.0, 0.62, 1.1, 77);
    }

    /** Pulsejet and ramjet: a hard bang in the pipe and the flame is there. */
    static double[] ignitionBurner() {
        double[] s = seconds(1.2), fire = noise(LONG, 78, f -> band(f, 190, 1.1) + 0.4 * band(f, 1100, 1.1));
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            s[i] = fire[i] * (1.6 * hit(t, 0, 0.06) + 0.7 * hit(t, 0.03, 0.35)) + 1.8 * hit(t, 0, 0.07) * Math.sin(2 * Math.PI * (88 * t - 40 * t * t)) + 0.9 * hit(t, 0, 0.03) * Math.sin(2 * Math.PI * 262 * t);
        }
        return done(s, 0.5, 0.88, 1.4, 79);
    }

    /** A crack, then a wall of sound. */
    static double[] ignitionRocket() {
        double[] s = seconds(2.4), deep = noise(LONG, 81, f -> band(f, 55, 1.1) + 0.55 * band(f, 260, 1.3) + 0.16 * band(f, 1800, 1.1));
        double[] torn = steepen(deep, 9);
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            s[i] = torn[i] * (2.6 * hit(t, 0, 0.035) + 1.5 * hit(t, 0.02, 0.30) + 0.75 * hit(t, 0.02, 1.1))
                + 2.0 * hit(t, 0, 0.22) * Math.sin(2 * Math.PI * (52 * t - 12 * t * t));
        }
        return done(s, 1.1, 0.95, 1.7, 82);
    }

    /** Fuel in the tailpipe takes fire: a thud one feels, and the noise is twice what it was. */
    static double[] afterburner() {
        double[] s = seconds(1.9), deep = steepen(noise(LONG, 83, f -> band(f, 85, 1.1) + 0.5 * band(f, 330, 1.2) + 0.12 * band(f, 2200, 1.0)), 6);
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            s[i] = 2.1 * hit(t, 0, 0.24) * Math.sin(2 * Math.PI * (54 * t - 13 * t * t)) + deep[i] * (1 - Math.exp(-t / 0.02)) * (0.55 + 1.3 * Math.exp(-t / 0.20));
        }
        return done(s, 0.9, 0.92, 1.6, 84);
    }

    /** The flame is gone: a pop, a sigh, and the rotors run down. */
    static double[] flameout() {
        double[] s = seconds(2.2), air = noise(LONG, 87, f -> band(f, 260, 1.2) + 0.3 * band(f, 1400, 1.0));
        double phase = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            phase += 2 * Math.PI * (1500 * Math.exp(-t / 0.9) + 90) / RATE;
            s[i] = 2.0 * hit(t, 0, 0.05) * Math.sin(2 * Math.PI * 92 * t) + 1.1 * air[i] * (hit(t, 0, 0.10) + 0.6 * hit(t, 0.02, 0.45))
                + 0.16 * (Math.sin(phase) + 0.5 * Math.sin(1.7 * phase)) * Math.exp(-t / 0.8);
        }
        return done(s, 0.7, 0.75, 1.3, 88);
    }

    /** Something inside gives way, and the pieces find their way out. */
    static double[] failure() {
        double[] s = seconds(3.0), deep = steepen(noise(LONG, 91, f -> band(f, 62, 1.1) + 0.55 * band(f, 360, 1.4) + 0.2 * band(f, 3000, 1)), 8);
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            s[i] = deep[i] * (2.4 * hit(t, 0, 0.12) + 0.5 * hit(t, 0.01, 0.9)) + 1.9 * hit(t, 0, 0.28) * Math.sin(2 * Math.PI * (48 * t - 9 * t * t));
        }
        Random random = new Random(92);
        for (int k = 0; k < 34; k++) {
            double at = 0.04 + 2.0 * Math.pow(random.nextDouble(), 1.6), f = 500 + 2600 * random.nextDouble(), a = 0.7 * Math.exp(-at / 1.0) * (0.3 + random.nextDouble());
            double ring = 0.02 + 0.06 * random.nextDouble();
            for (int i = 0; i < 9000; i++) {
                double t = i / (double) RATE;
                int j = (int) (at * RATE) + i;
                if (j < s.length) {
                    s[j] += a * (1 - Math.exp(-t / 0.0002)) * Math.exp(-t / ring) * (Math.sin(2 * Math.PI * f * t) + 0.7 * Math.sin(2 * Math.PI * f * 1.53 * t) + 0.5 * Math.sin(2 * Math.PI * f * 2.71 * t));
                }
            }
        }
        return done(s, 0.7, 0.94, 1.5, 93);
    }

    /**
     * The air in a compressor turns back all at once: a bang like a cannon, once or again and again as the engine tries to catch
     * itself, and a deep sigh.
     */
    static double[] surge(int kind) {
        double[] s = seconds(1.9), deep = steepen(noise(LONG, 101 + kind, f -> band(f, 95, 1.2) + 0.5 * band(f, 480, 1.4) + 0.16 * band(f, 2600, 1.1)), 9);
        double[] at = kind == 0 ? new double[]{0.004} : new double[]{0.004, 0.105, 0.215};
        for (int k = 0; k < at.length; k++) {
            double loud = k == 0 ? 1 : 0.75;
            for (int i = (int) (at[k] * RATE); i < s.length; i++) {
                double t = i / (double) RATE - at[k], u = t / 0.0085;
                s[i] += loud * (3.0 * (1 - u) * Math.exp(-u) + deep[i] * (2.2 * hit(t, 0, 0.045) + 0.75 * hit(t, 0.004, 0.22))
                    + 1.5 * hit(t, 0, 0.11) * Math.sin(2 * Math.PI * (66 * t - 40 * t * t)));
            }
        }
        double[] sigh = noise(LONG, 104 + kind, f -> band(f, 210, 1.3) + 0.3 * band(f, 1300, 1.2));
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE - at[at.length - 1];
            s[i] += t < 0 ? 0 : 0.5 * sigh[i] * (1 - Math.exp(-t / 0.05)) * Math.exp(-t / 0.4);
        }
        return done(s, 0.7, 0.95, 1.6, 107 + kind);
    }

    /** Something goes through the blades: a crunch, and a rattle of thin metal that dies away. */
    static double[] ingestion() {
        double[] s = seconds(1.3), crunch = noise(LONG, 111, f -> band(f, 900, 1.3) + 0.5 * band(f, 3400, 1.0) + 0.5 * band(f, 180, 1.0));
        Random random = new Random(112);
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            s[i] = crunch[i] * (1.7 * hit(t, 0, 0.05) + 0.6 * hit(t, 0.03, 0.16)) + 1.2 * hit(t, 0, 0.05) * Math.sin(2 * Math.PI * 118 * t);
        }
        for (int k = 0; k < 40; k++) {
            double at = 0.004 + 0.8 * Math.pow(random.nextDouble(), 1.8), a = 0.55 * Math.exp(-at / 0.3) * (0.3 + random.nextDouble());
            double f = 1100 + 3200 * random.nextDouble(), ring = 0.008 + 0.03 * random.nextDouble();
            for (int i = 0; i < 5000; i++) {
                int j = (int) (at * RATE) + i;
                if (j < s.length) {
                    double t = i / (double) RATE;
                    s[j] += a * (1 - Math.exp(-t / 0.0002)) * Math.exp(-t / ring) * (Math.sin(2 * Math.PI * f * t) + 0.6 * Math.sin(2 * Math.PI * f * 1.61 * t) + 0.4 * Math.sin(2 * Math.PI * f * 2.43 * t));
                }
            }
        }
        return done(s, 0.4, 0.9, 1.4, 113);
    }

    /** Spilt fuel takes light: a soft thud, and flames that flap in the wind. */
    static double[] fire() {
        double[] s = seconds(2.2), deep = noise(LONG, 115, f -> band(f, 120, 1.2) + 0.45 * band(f, 420, 1.2) + 0.12 * band(f, 2300, 1.2)), flap = noise(LONG, 116, f -> band(f, 9, 0.8));
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) RATE;
            s[i] = 1.3 * hit(t, 0.01, 0.10) * Math.sin(2 * Math.PI * (70 * t - 16 * t * t))
                + deep[i] * (1 - Math.exp(-t / 0.05)) * (0.5 + 1.1 * Math.exp(-t / 0.25)) * (1 + 0.45 * Math.max(-1.5, Math.min(1.5, flap[i])));
        }
        return done(s, 1.1, 0.85, 1.3, 117);
    }

    private static final int LONG = 1 << 18;
}
