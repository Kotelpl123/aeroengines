import java.util.Random;
import java.util.function.DoubleUnaryOperator;

/** Engines that blow or whistle: rotors, jets, rockets, the pulsejet and the electric ones. */
class JetSounds extends Dsp {
    /** Three seconds for what is mostly tones, six for what is mostly noise, in which the ear would notice the same gust again. */
    private static final int LOOP = 1 << 17, LONG = 1 << 18;

    /**
     * A rotor heard from the front. Every row of blades chops the air as many times a second as its blades pass by.
     *
     * @param turns    of the rotor that is heard [per second]
     * @param rows     {blades, loudness} of its rows
     * @param saw      loudness of the buzz of a fan with supersonic tips, in which every blade can be heard alone
     * @param air      noise of the air drawn in
     * @param centre   where that noise is strongest [Hz]
     */
    static double[] whine(double turns, double[][] rows, double saw, double air, double centre, int seed) {
        int n = LOOP;
        double[] s = noise(n, seed, f -> band(f, centre, 1.2) + 0.5 * band(f, centre * 3.6, 0.9) + 0.18 * band(f, 260, 1.0));
        level(s, air);
        double[] flutter = noise(n, seed + 9, f -> f < 9 ? 1 : 0);
        for (int r = 0; r < rows.length; r++) {
            double f = turns * rows[r][0], a = rows[r][1];
            for (int h = 1; h <= 3 && f * h < 15500; h++) {
                double[] t = new double[n];
                tone(t, f * h, a / Math.pow(h, 1.4), 0.0006, seed + 3 * r + h);
                // turbulence smears each tone a little
                double[] smear = noise(n, seed + 40 + 7 * r + h, hum(f * h));
                for (int i = 0; i < n; i++) {
                    s[i] += t[i] * (1 + 0.18 * flutter[i]) + 0.45 * a / Math.pow(h, 1.4) * smear[i];
                }
            }
        }
        if (saw > 0) {
            Random random = new Random(seed + 77);
            for (int k = 2; k * turns < 1500; k++) {
                tone(s, turns * k, saw * (0.15 + 0.85 * random.nextDouble()) * band(k * turns, 420, 1.3), 0.0004, seed + 100 + k);
            }
        }
        return finish(outdoors(s, 0.08, seed, true), 0.70, 1.0, true);
    }

    private static DoubleUnaryOperator hum(double f) {
        return x -> Math.exp(-Math.pow((x - f) / (0.010 * f + 4), 2));
    }

    /** Shape of the noise of a jet: rises to its peak, falls off slowly, and hisses a bit at the very edge of the flow. */
    static DoubleUnaryOperator jet(double peak, double hiss, double hissAt) {
        return f -> Math.pow(f / peak, 1.1) / Math.pow(1 + 0.75 * Math.pow(f / peak, 1.25), 2.05) + hiss * band(f, hissAt, 1.0);
    }

    /**
     * @param flicker how much its loudness jumps about
     * @param shock   how far its waves have broken into shocks: 0 for an airliner, 10 and more for a big rocket
     */
    static double[] roar(int seed, DoubleUnaryOperator spectrum, double flicker, double shock) {
        int n = LONG;
        double[] s = noise(n, seed, spectrum), slow = noise(n, seed + 50, f -> f < 11 ? 1 : 0), fast = noise(n, seed + 51, f -> f > 11 && f < 60 ? 1 : 0);
        for (int i = 0; i < n; i++) {
            s[i] *= Math.exp(flicker * (0.8 * slow[i] + 0.5 * fast[i]));
        }
        level(s, 1);
        if (shock > 0) {
            s = steepen(s, shock);
        }
        return s;
    }

    static double[] done(double[] s, int seed, double drive) {
        return finish(outdoors(s, 0.10, seed, true), 0.90, drive, true);
    }

    /** The exhaust of a turbine that has spent its power on a shaft: a hollow blast out of a short, hot pipe. */
    static double[] stack(int seed, DoubleUnaryOperator spectrum, double metres, double drive) {
        return done(level(pipe(roar(seed, spectrum, 0.15, 0), metres, 620, 0.45, 0.4), 1), seed + 1, drive);
    }

    /** Fuel burning in the jet pipe: the whole pipe rumbles, screeches a little, and the jet is torn by its own shocks. */
    static double[] burner(int seed, double peak, double screech, double shock) {
        double[] s = roar(seed, jet(peak, 0.07, 2300), 0.36, 0);
        mix(s, 0.30, noise(s.length, seed + 1, f -> band(f, screech, 0.10) + 0.6 * band(f, screech * 2, 0.08) + 0.3 * band(f, screech * 3, 0.07)));
        mix(s, 0.35, noise(s.length, seed + 2, f -> band(f, 42, 0.6)));
        return done(steepen(level(s, 1), shock), seed, 1.75);
    }

    /** A fan whose tips are faster than sound: shocks from every blade, no two alike, so that each turn of the shaft is heard as a buzz. */
    static double[] buzz(double turns, double centre, int seed) {
        int n = LOOP;
        double[] s = new double[n], flutter = noise(n, seed + 9, f -> f < 12 ? 1 : 0);
        Random random = new Random(seed);
        for (int k = 2; k * turns < 3200; k++) {
            tone(s, turns * k, (0.10 + 0.90 * Math.pow(random.nextDouble(), 1.5)) * band(k * turns, centre, 1.4), 0.0004, seed + k);
        }
        level(s, 1);
        for (int i = 0; i < n; i++) {
            s[i] *= 1 + 0.16 * flutter[i];
        }
        return finish(outdoors(steepen(s, 6), 0.08, seed, true), 0.75, 1.0, true);
    }

    /** Forty-five bangs a second, each ringing in three metres of pipe. */
    static double[] pulsejet() {
        double rate = 45;
        int pulses = 156, n = (int) Math.round(pulses / rate * RATE);
        double[] s = new double[n], rough = noise(n, 321, f -> 1 / (1 + Math.pow(f / 1500, 1.6)));
        Random random = new Random(322);
        for (int k = 0; k < pulses; k++) {
            int start = (int) Math.round((k + 0.012 * random.nextGaussian()) * n / pulses);
            double a = 1 + 0.10 * random.nextGaussian();
            for (int i = 0; i < 1900; i++) {
                double t = i / (double) RATE, p = (1 - Math.exp(-t / 0.0005)) * Math.exp(-t / 0.0036);
                int j = Math.floorMod(start + i, n);
                s[j] += a * p * (1 + 0.8 * rough[j]);
            }
        }
        s = pipe(s, 2.95, 4 * 2.95 * rate, 0.60, 0.45);
        s = high(s, 70);
        level(s, 1);
        s = steepen(s, 16);
        // the shutters rattle against their grid
        double[] rattle = noise(n, 323, f -> band(f, 3300, 0.7));
        for (int i = 0; i < n; i++) {
            double x = (i * (double) pulses / n) % 1;
            s[i] += 0.16 * rattle[i] * Math.exp(-x / 0.16) + 0.10 * rough[i];
        }
        return done(s, 324, 1.35);
    }

    /** A huge blowlamp in a gale; the flame hums in its pipe. */
    static double[] ramjet() {
        double[] s = roar(331, jet(170, 0.20, 2500), 0.22, 3);
        double[] hum = noise(s.length, 332, f -> band(f, 118, 0.10) + 0.5 * band(f, 236, 0.08) + 0.25 * band(f, 354, 0.07));
        return done(mix(s, 0.55, hum), 333, 1.3);
    }

    /** Hardly a sound of its own: in space one hears it through the hull, as the hum of its power supply. */
    static double[] ion() {
        int n = LOOP;
        double[] s = noise(n, 341, f -> band(f, 5200, 0.6) + 0.4 * band(f, 900, 1));
        level(s, 0.16);
        double[] parts = {1, 0.75, 0.32, 0.42, 0.12, 0.20, 0.06, 0.12};
        for (int k = 0; k < parts.length; k++) {
            tone(s, 100 * (k + 1), 0.5 * parts[k], 0.0002, 60 + k);
        }
        tone(s, 6100, 0.05, 0.0004, 8);
        return finish(s, 0.5, 0.9, true);
    }

    /** The motor's magnets sing, its gears and bearings hum, and the inverter whistles far above, always at the same height. */
    static double[] electric(double turns, double speed) {
        int n = LOOP;
        double[] s = new double[n];
        double pairs = turns * 10, hard = 0.35 + 0.65 * speed;
        double[][] notes = {{1, 0.16}, {2, 0.30}, {4, 0.10}, {6, 0.42}, {12, 0.22 * hard}, {18, 0.12 * hard}, {24, 0.06 * hard}};
        for (int k = 0; k < notes.length; k++) {
            double f = pairs * notes[k][0], a = notes[k][1];
            tone(s, f, a * 0.8, 0.0008, 1 + k);
            mix(s, a * 0.4, noise(n, 360 + k, hum(f)));
        }
        for (int side = -2; side <= 2; side++) {
            if (side != 0) {
                tone(s, 8000 + side * pairs, 0.05 / Math.abs(side), 0.0002, 20 + side);
            }
        }
        tone(s, turns, 0.10, 0.002, 30);
        mix(s, 0.10 + 0.22 * speed, noise(n, 352, f -> band(f, 420 + 900 * speed, 1.3)));
        return finish(outdoors(s, 0.06, 353, true), 0.60, 0.9 + 0.2 * speed, true);
    }
}
