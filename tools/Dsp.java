import java.util.Random;
import java.util.function.DoubleUnaryOperator;

/** What the sounds are built from. Loops are treated as rings: whatever runs over the end goes on at the start. */
class Dsp {
    static final int RATE = 44100;

    /** Bell-shaped band in octaves. */
    static double band(double f, double centre, double octaves) {
        double x = Math.log(Math.max(f, 1) / centre) / Math.log(2) / octaves;
        return Math.exp(-0.5 * x * x);
    }

    /** Adds a tone that fits the loop a whole number of times; it wanders a little, as nothing turns perfectly evenly. */
    static void tone(double[] s, double f, double amplitude, double wobble, int seed) {
        int n = s.length;
        double k = Math.max(1, Math.round(f * n / RATE)), w = 2 + seed % 5, p = seed * 1.7;
        for (int i = 0; i < n; i++) {
            double x = 2 * Math.PI * i / n;
            s[i] += amplitude * Math.sqrt(2) * Math.sin(k * x + p + wobble * k / w * Math.sin(w * x + p)) * (1 + 0.15 * Math.sin((w + 1) * x + p));
        }
    }

    /** Noise with this amplitude spectrum that repeats seamlessly after n samples (any n). */
    static double[] noise(int n, int seed, DoubleUnaryOperator spectrum) {
        int size = Integer.highestOneBit(n) == n ? n : Integer.highestOneBit(n) * 2;
        Random random = new Random(seed);
        double[] re = new double[size], im = new double[size];
        for (int k = 1; k < size / 2; k++) {
            double a = spectrum.applyAsDouble(k * (double) RATE / size), p = 2 * Math.PI * random.nextDouble();
            re[k] = a * Math.cos(p);
            im[k] = a * Math.sin(p);
            re[size - k] = re[k];
            im[size - k] = -im[k];
        }
        fft(re, im);
        if (size == n) {
            return level(re, 1);
        }
        // for other lengths: blend the start into what would come next
        double[] out = new double[n];
        int blend = Math.min(size - n, n / 4);
        for (int i = 0; i < n; i++) {
            double t = i < blend ? i / (double) blend : 1;
            out[i] = i < blend ? re[i] * Math.sqrt(t) + re[n + i] * Math.sqrt(1 - t) : re[i];
        }
        return level(out, 1);
    }

    static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) {
                j ^= bit;
            }
            j ^= bit;
            if (i < j) {
                double t = re[i];
                re[i] = re[j];
                re[j] = t;
                t = im[i];
                im[i] = im[j];
                im[j] = t;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double a = 2 * Math.PI / len;
            for (int k = 0; k < len / 2; k++) {
                double c = Math.cos(a * k), s = Math.sin(a * k);
                for (int i = k; i < n; i += len) {
                    int j = i + len / 2;
                    double x = re[j] * c - im[j] * s, y = re[j] * s + im[j] * c;
                    re[j] = re[i] - x;
                    im[j] = im[i] - y;
                    re[i] += x;
                    im[i] += y;
                }
            }
        }
    }

    /**
     * A pipe open at its far end: what comes out goes back in, upside down and duller, after the time sound needs for the
     * way there and back. Run round the ring until it has settled.
     */
    static double[] pipe(double[] in, double metres, double speedOfSound, double reflection, double dull) {
        int n = in.length;
        double delay = 2 * metres / speedOfSound * RATE;
        int whole = (int) delay;
        double part = delay - whole;
        double[] out = new double[n];
        double low = 0;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                double back = out[Math.floorMod(i - whole, n)] * (1 - part) + out[Math.floorMod(i - whole - 1, n)] * part;
                low += (1 - dull) * (back - low);
                out[i] = in[i] - reflection * low;
            }
        }
        return out;
    }

    /** One-pole low-pass on a ring. */
    static double[] low(double[] in, double f) {
        double k = 1 - Math.exp(-2 * Math.PI * f / RATE), y = 0;
        double[] out = new double[in.length];
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < in.length; i++) {
                y += k * (in[i] - y);
                out[i] = y;
            }
        }
        return out;
    }

    static double[] high(double[] in, double f) {
        double[] low = low(in, f), out = new double[in.length];
        for (int i = 0; i < in.length; i++) {
            out[i] = in[i] - low[i];
        }
        return out;
    }

    /**
     * Very loud sound travels faster where its pressure is higher, so its waves lean forward until they break into shocks.
     * That is what crackles behind a fighter or a rocket. 'far' is how many samples a wave of level 1 gets ahead.
     */
    static double[] steepen(double[] in, double far) {
        int n = in.length;
        double[] out = new double[n];
        double before = Double.NEGATIVE_INFINITY, beforeValue = 0;
        for (int k = -400; k < n + 400; k++) {
            double value = in[Math.floorMod(k, n)], at = k - far * value;
            if (at <= before) {
                // overtaken: this part of the wave is lost in the shock
                beforeValue = value;
                continue;
            }
            for (int i = (int) Math.ceil(Math.max(before, -1)); i < at && i < n; i++) {
                if (i >= 0 && before > Double.NEGATIVE_INFINITY) {
                    double t = (i - before) / (at - before);
                    out[i] = beforeValue + t * (value - beforeValue);
                }
            }
            before = at;
            beforeValue = value;
        }
        return out;
    }

    /** Echoes from the ground and whatever stands about: a handful of late, weak, duller copies. */
    static double[] outdoors(double[] in, double amount, int seed, boolean ring) {
        int n = in.length;
        Random random = new Random(seed);
        double[] dull = low(in, 2600), out = in.clone();
        for (int k = 0; k < 40; k++) {
            double t = 0.004 + 0.26 * Math.pow(random.nextDouble(), 1.4);
            double a = amount * Math.exp(-t / 0.09) * (random.nextBoolean() ? 1 : -1) * (0.4 + random.nextDouble());
            int d = (int) (t * RATE);
            for (int i = ring ? 0 : d; i < n; i++) {
                out[i] += a * dull[Math.floorMod(i - d, n)];
            }
        }
        return out;
    }

    static double rms(double[] s) {
        double sum = 0;
        for (double v : s) {
            sum += v * v;
        }
        return Math.sqrt(sum / s.length);
    }

    /** Loudness as broadcasters measure it, without the gate [LUFS]. */
    static double lufs(double[] s) {
        // the two filters of ITU-R BS.1770, for 48 kHz; at 44.1 kHz they are a little lower, by the same for every sound
        double[] x = biquad(biquad(s, 1.53512485958697, -2.69169618940638, 1.19839281085285, -1.69065929318241, 0.73248077421585), 1, -2, 1, -1.99004745483398, 0.99007225036621);
        double r = rms(x);
        return -0.691 + 20 * Math.log10(r + 1e-9);
    }

    private static double[] biquad(double[] in, double b0, double b1, double b2, double a1, double a2) {
        double[] out = new double[in.length];
        double z1 = 0, z2 = 0;
        for (int i = 0; i < in.length; i++) {
            double y = b0 * in[i] + z1;
            z1 = b1 * in[i] - a1 * y + z2;
            z2 = b2 * in[i] - a2 * y;
            out[i] = y;
        }
        return out;
    }

    static double[] level(double[] s, double rms) {
        double k = rms / Math.max(1e-12, rms(s));
        for (int i = 0; i < s.length; i++) {
            s[i] *= k;
        }
        return s;
    }

    /** s += a * t */
    static double[] mix(double[] s, double a, double[] t) {
        for (int i = 0; i < s.length; i++) {
            s[i] += a * t[i % t.length];
        }
        return s;
    }

    static double[] fade(double[] s, double seconds) {
        int n = (int) (seconds * RATE);
        for (int i = 0; i < n; i++) {
            double t = i / (double) n;
            s[s.length - 1 - i] *= t * t * (3 - 2 * t);
        }
        return s;
    }

    /** Takes away what cannot be heard, rounds off the highest peaks as a tape would, and sets the wanted peak. */
    static double[] finish(double[] s, double peak, double drive, boolean ring) {
        double[] x = high(s, 24);
        double r = rms(x), most = 0;
        for (int i = 0; i < x.length; i++) {
            x[i] = Math.tanh(x[i] / r * 0.35 * drive);
            most = Math.max(most, Math.abs(x[i]));
        }
        for (int i = 0; i < x.length; i++) {
            x[i] *= peak / most;
        }
        return ring ? quietSeam(x) : x;
    }

    /** Turns the ring so that it is cut open where the wave is calmest, and not in the middle of a bang. */
    private static double[] quietSeam(double[] x) {
        int n = x.length, reach = 48, best = 0;
        double least = Double.MAX_VALUE, sum = 0;
        for (int i = -reach; i < reach; i++) {
            sum += Math.abs(x[Math.floorMod(i, n)] - x[Math.floorMod(i - 1, n)]);
        }
        for (int i = 0; i < n; i++) {
            double cut = sum + 40 * Math.abs(x[i] - x[Math.floorMod(i - 1, n)]) + 4 * Math.abs(x[i]);
            if (cut < least) {
                least = cut;
                best = i;
            }
            sum += Math.abs(x[Math.floorMod(i + reach, n)] - x[Math.floorMod(i + reach - 1, n)]) - Math.abs(x[Math.floorMod(i - reach, n)] - x[Math.floorMod(i - reach - 1, n)]);
        }
        double[] out = new double[n];
        System.arraycopy(x, best, out, 0, n - best);
        System.arraycopy(x, 0, out, n - best, best);
        return out;
    }
}
