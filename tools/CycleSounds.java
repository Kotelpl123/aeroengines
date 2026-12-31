import java.util.Random;
import java.util.function.DoubleUnaryOperator;

/**
 * Piston engines, computed from what goes on inside them: gas is drawn in, squeezed, burnt and let out of every cylinder,
 * and the waves it makes run up and down the exhaust pipes until they leave them. The sound is how the flow at the open
 * ends changes, with the intake, the ringing of the crankcase, the valves and the gears on top.
 */
class CycleSounds extends Dsp {
    /** Loops of each engine: from idle to full speed in even steps, and one more for the last notch of the lever. EngineSpec has the same. */
    static final int STEPS = 5, LAYERS = STEPS + 1;
    private static final int OVER = 2, FS = RATE * OVER;
    private static final double R = 287, GAMMA = 1.34, OUTSIDE = 101325;
    /** A cylinder's cycle is counted from this long before the top, as the spark comes before it [degrees]. */
    private static final double EARLY = 60;

    final int cylinders;
    final double rpm, idle;
    /** Turns of the shaft for one working cycle: 2 for a four-stroke, 1 for a two-stroke, 3 for a Wankel. */
    double turns = 2;
    /** Of one cylinder [m], and how far it squeezes. */
    double bore = 0.13, stroke = 0.13, ratio = 6.5;
    /** Which way out each cylinder has, in the order they fire. */
    int[] outlet;
    /** Pipe of each cylinder, in the same order, and the pipe they share (0: none) [m]. */
    double[] pipe;
    double shared;
    double sharedWidth = 1.5;
    /** Each way out: how far behind the nearest one it is heard [m], and how loud. */
    double[][] mouths = {{0, 1}};
    /** Degrees after firing at which the exhaust opens and shuts; how suddenly it opens. */
    double opens = 128, shuts = 382, sudden = 1;
    /** Pressure of the air it draws in, at idle, at full speed and with the lever all the way up [bar]. */
    double fillIdle = 0.36, fillFull = 0.98, fillBoost = 1.05;
    /** Area of its exhaust valves, next to the bore squared. */
    double valves = 0.13;
    /** How far the strongest waves have broken into shocks when they reach the ear. */
    double shock = 2.2;
    /** How much its high notes are brought out at full power. */
    double crack = 0;
    boolean diesel;
    /** How much its cylinders differ, how much one turn differs from the next at idle, and how often it misses there. */
    double uneven = 0.09, rough = 0.10, misses = 0.02;
    /** Shares of the rest, next to the exhaust, at idle and at full power. */
    double intakeShare = 0.30, blockIdle = 0.22, blockFull = 0.12, valvesIdle = 0.20, valvesFull = 0.06, airShare = 0.10, hissIdle = 0.09, hissFull = 0.24;
    /** Notes the crankcase rings with [Hz]. */
    double[] block = {620, 1150, 1840, 2900, 4300};
    /** Whines of gears and blowers: {turns of the crankshaft times this, loudness at full power}. */
    double[][] whines = {};
    /** The cylinders fly round with the propeller. */
    boolean spins;
    /** Seconds from the first bang to idle. */
    double runUp = 1;
    /** Highest notes that carry [Hz]. */
    double air = 7000;
    final int seed;

    CycleSounds(int cylinders, double rpm, double idle, int seed) {
        this.cylinders = cylinders;
        this.rpm = rpm;
        this.idle = idle;
        this.seed = seed;
        outlet = new int[cylinders];
        pipe = new double[cylinders];
        java.util.Arrays.fill(pipe, 0.4);
    }

    /** Speed a loop is made for, as a fraction of full speed. */
    double speed(int layer) {
        return layer >= STEPS - 1 ? 1 : idle * Math.pow(1 / idle, layer / (STEPS - 1.0));
    }

    /** How hard it works in a loop: 0 at idle, 1 at full power, more in the last one. A propeller asks for much more the faster it turns. */
    private double effort(int layer) {
        double s = speed(layer);
        return layer >= STEPS ? 1.25 : (s * s - idle * idle) / (1 - idle * idle);
    }

    private double fill(double effort) {
        return effort > 1 ? fillBoost : fillIdle + (fillFull - fillIdle) * Math.pow(effort, 0.8);
    }

    // ------------------------------------------------------------------ the engine itself

    /** What is heard of it, each part by itself. */
    private static final class Parts {
        double[][] flow;
        /** How hard the gas tears the air at each way out. */
        double[][] torn;
        double[] intake, shake, ticks;
    }

    /** What the engine does while it is listened to. */
    private interface Course {
        /** Working cycles done so far, at a sample of the fine time. */
        double cycles(int i);

        /** Pressure of the air it gets [bar]. */
        double fill(double cycle);

        /** Strength of one bang; 0 when it misses. */
        double bang(int cycle, int cylinder);

        /** By how much it burns early or late [degrees]. */
        double late(int cycle, int cylinder);
    }

    private static double flow(double area, double up, double upT, double down, double impedance) {
        // through an opening into a pipe that pushes back: solved for the flow, which cannot get faster than sound
        double k = area * area * 2 * up / (R * upT) * 0.62, d = up - down;
        if (d <= 0) {
            return 0;
        }
        double q = (-k * impedance + Math.sqrt(k * k * impedance * impedance + 4 * k * d)) / 2;
        return Math.min(q, area * up / Math.sqrt(R * upT) * 0.67);
    }

    private static double lift(double x, double sudden) {
        if (x <= 0 || x >= 1) {
            return 0;
        }
        double s = Math.sin(Math.PI * x);
        return Math.min(1, sudden * 2 * s * s / (0.25 + 0.75 * s));
    }

    private static final class Pipe {
        final double[] out, back;
        final double delay, impedance;
        int at;
        double dull, behind;

        Pipe(double metres, double sound, double area) {
            delay = Math.max(2, metres / sound * FS);
            out = new double[(int) (delay * 1.5) + 8];
            back = new double[out.length];
            impedance = sound / area;
        }

        /** What arrives at the far end; the crest of a strong wave runs faster than its foot and catches up with it. */
        double arrives() {
            double p = read(out, delay) / OUTSIDE;
            double q = read(out, delay * (1 - 0.8 * Math.max(-0.35, Math.min(0.4, p))));
            behind += 0.75 * (0.97 * q - behind);
            return behind;
        }

        double returns() {
            dull += 0.65 * (0.95 * read(back, delay) - dull);
            return dull;
        }

        private double read(double[] line, double ago) {
            double x = at - ago;
            int i = (int) Math.floor(x);
            double t = x - i;
            return line[Math.floorMod(i, line.length)] * (1 - t) + line[Math.floorMod(i + 1, line.length)] * t;
        }

        void next(double sent, double sentBack) {
            out[at % out.length] = sent;
            back[at % out.length] = sentBack;
            at++;
            if (at == 1 << 30) {
                throw new IllegalStateException("too long");
            }
        }
    }

    /** Runs the engine for 'skip' samples to settle and then n more that are kept (both in fine time). */
    private Parts run(int skip, int n, Course course) {
        int ways = mouths.length;
        Parts parts = new Parts();
        parts.flow = new double[ways][n / OVER];
        parts.torn = new double[ways][n / OVER];
        parts.intake = new double[n / OVER];
        parts.shake = new double[n / OVER];
        parts.ticks = new double[n / OVER];
        double swept = Math.PI / 4 * bore * bore * stroke, least = swept / (ratio - 1), valve = valves * bore * bore, pipeArea = 0.85 * valve;
        boolean twoStroke = turns == 1;
        double[] p = new double[cylinders], m = new double[cylinders], v = new double[cylinders], burnt = new double[cylinders], heat = new double[cylinders];
        int[] last = new int[cylinders];
        Pipe[] own = new Pipe[cylinders], common = new Pipe[ways];
        for (int c = 0; c < cylinders; c++) {
            p[c] = OUTSIDE;
            v[c] = swept;
            m[c] = OUTSIDE * swept / (R * 600);
            last[c] = Integer.MIN_VALUE;
            own[c] = new Pipe(pipe[c], 610, pipeArea);
        }
        for (int w = 0; w < ways && shared > 0; w++) {
            common[w] = new Pipe(shared * (1 + 0.06 * w), 560, pipeArea * sharedWidth * sharedWidth);
        }
        double[] mouthDull = new double[Math.max(ways, cylinders)];
        double mouthKeep = 1 - Math.exp(-2 * Math.PI * 610 / (2 * Math.PI * Math.sqrt(pipeArea / Math.PI) * (shared > 0 ? sharedWidth : 1)) * 0.6 / FS);
        double dt = 1.0 / FS;
        double[] flows = new double[ways], keep = new double[ways], tears = new double[ways];
        double intakeKeep = 0, shakeKeep = 0, ticksKeep = 0;
        for (int i = -skip; i < n; i++) {
            double cycle = course.cycles(i), intake = 0, shake = 0, ticks = 0;
            java.util.Arrays.fill(flows, 0);
            java.util.Arrays.fill(tears, 0);
            double pull = course.fill(cycle) * 1e5, step = 720 * (course.cycles(i + 1) - cycle);
            for (int c = 0; c < cylinders; c++) {
                double at = cycle - (double) c / cylinders + EARLY / 720;
                int turn = (int) Math.floor(at);
                double deg = (at - turn) * 720 - EARLY; // 0: the piston is at the top and the mixture burns
                if (turn != last[c]) {
                    last[c] = turn;
                    burnt[c] = 0;
                    // what it burns is what it holds; a diesel holds the same air at any power and is given less fuel
                    double fuel = diesel ? 0.14 + 1.5 * (course.fill(cycle) - 1.1) : 1;
                    heat[c] = 1.75e6 * m[c] * fuel * course.bang(turn, c);
                }
                double crank = twoStroke ? deg / 2 : deg;
                double now = least + swept * 0.5 * (1 - Math.cos(Math.toRadians(crank)) + 0.13 * (1 - Math.cos(2 * Math.toRadians(crank)))) ;
                double dv = now - v[c], before = p[c];
                double dq = 0;
                double from = course.late(turn, c) + (diesel ? 2 : -6), length = twoStroke ? 90 : diesel ? 60 : 58;
                double x = (deg - from) / length;
                if (x > 0 && burnt[c] < 0.999) {
                    double w = 1 - Math.exp(-5 * x * x * x);
                    if (diesel) {
                        // what has gathered before it catches goes off all at once
                        w = 0.35 * (1 - Math.exp(-Math.pow(x / 0.055, 2))) + 0.65 * w;
                    }
                    dq = heat[c] * (w - burnt[c]);
                    burnt[c] = w;
                }
                double t = Math.max(200, p[c] * v[c] / (m[c] * R));
                // exhaust
                double gone = 0, back = own[c].returns();
                double e = twoStroke ? (deg - 218) / (502 - 218) : (deg - opens) / (shuts - opens);
                double open = valve * (twoStroke ? 1.5 : 1) * lift(e, sudden);
                if (open > 0) {
                    double z = own[c].impedance;
                    gone = flow(open, p[c], t, OUTSIDE + 2 * back, z);
                    if (gone == 0) {
                        gone = -flow(open, OUTSIDE + 2 * back, 750, p[c], z);
                    }
                    double most = 0.4 * Math.abs(p[c] - OUTSIDE - 2 * back) * v[c] / (GAMMA * R * t) * FS;
                    gone = Math.max(-most, Math.min(most, gone)) * dt;
                }
                double sent = back + own[c].impedance * gone * FS;
                // intake
                double come = 0, s = twoStroke ? (deg - 262) / (510 - 262) : (deg - 342) / (590 - 342);
                double gate = 1.1 * valve * lift(s, 1);
                if (gate > 0) {
                    double d = pull - p[c], hot = d > 0 ? 310 : t;
                    come = Math.signum(d) * Math.min(gate * Math.sqrt(2 * Math.max(pull, p[c]) / (R * hot) * Math.abs(d)) * 0.8, 0.4 * Math.abs(d) * v[c] / (GAMMA * R * hot) * FS) * dt;
                }
                double tin = come > 0 ? 310 : t, tout = gone > 0 ? t : 750;
                p[c] += (-GAMMA * p[c] * dv + (GAMMA - 1) * dq + GAMMA * R * (tin * come - tout * gone)) / now;
                p[c] = Math.max(8000, p[c]);
                m[c] = Math.max(1e-6, m[c] + come - gone);
                v[c] = now;
                intake += come * FS;
                shake += (p[c] - before) * FS;
                // the valves drop onto their seats
                if (i >= 0 && !twoStroke && sudden <= 1) {
                    if (deg >= shuts && deg < shuts + step || deg >= 590 && deg < 590 + step) {
                        ticks += 0.8 + 0.4 * hash(turn * 61 + c * 7 + (deg > 500 ? 3 : 0));
                    }
                }
                // to the end of its pipe
                double arrived = own[c].arrives(), turned;
                int w = outlet[c];
                if (shared > 0) {
                    turned = arrived; // set below, once all have arrived
                    flows[w] += arrived / own[c].impedance;
                    own[c].next(sent, 0);
                    mouthDull[c] = arrived;
                } else {
                    mouthDull[c] += mouthKeep * (arrived - mouthDull[c]);
                    turned = -0.96 * mouthDull[c];
                    double out = (arrived - turned) / own[c].impedance;
                    if (spins) {
                        out *= 1 + 0.45 * Math.cos(2 * Math.PI * (cycle * turns + 5.0 * c / cylinders));
                    }
                    flows[w] += out;
                    tears[w] += tear(out, own[c].impedance);
                    own[c].next(sent, turned);
                }
            }
            if (shared > 0) {
                for (int w = 0; w < ways; w++) {
                    Pipe q = common[w];
                    double back = q.returns(), sum = 2 * flows[w] + 2 * back / q.impedance, admit = 1 / q.impedance;
                    for (int c = 0; c < cylinders; c++) {
                        admit += outlet[c] == w ? 1 / own[c].impedance : 0;
                    }
                    double joint = sum / admit;
                    for (int c = 0; c < cylinders; c++) {
                        if (outlet[c] == w) {
                            own[c].back[(own[c].at - 1) % own[c].back.length] = joint - mouthDull[c];
                        }
                    }
                    double arrived = q.arrives();
                    keep[w] += mouthKeep * (arrived - keep[w]);
                    double turned = -0.96 * keep[w];
                    q.next(joint - back, turned);
                    flows[w] = (arrived - turned) / q.impedance;
                    tears[w] = tear(flows[w], q.impedance) * sharedWidth * sharedWidth;
                }
            }
            if (i >= 0) {
                int j = i / OVER;
                if (j < parts.intake.length) {
                    for (int w = 0; w < ways; w++) {
                        parts.flow[w][j] += flows[w] / OVER;
                        parts.torn[w][j] += tears[w] / OVER;
                    }
                    parts.intake[j] += intake / OVER;
                    parts.shake[j] += shake / OVER;
                    parts.ticks[j] += ticks;
                }
            }
        }
        return parts;
    }

    /** Gas that leaves a pipe fast tears the air: that noise grows much faster than the flow. */
    private static double tear(double flow, double impedance) {
        double mach = Math.min(1, Math.abs(flow) * impedance / (GAMMA * OUTSIDE));
        return mach * mach * Math.sqrt(mach);
    }

    private static double hash(int x) {
        x = (x ^ x >>> 15) * 0x2c1b3c6d;
        x = (x ^ x >>> 12) * 0x297a2d39;
        return ((x ^ x >>> 15) & 0xFFFFFF) / (double) 0x1000000;
    }

    // ------------------------------------------------------------------ what one hears of it

    /** Things that ring after a knock: each note dies away by itself. */
    private static double[] ring(double[] in, double[] notes, double sharp) {
        double[] out = new double[in.length];
        for (int k = 0; k < notes.length; k++) {
            double w = 2 * Math.PI * notes[k] / RATE, r = Math.exp(-w / (2 * sharp)), a = 2 * r * Math.cos(w), b = -r * r, y1 = 0, y2 = 0, x1 = 0;
            double gain = 1 / Math.sqrt(1 + k);
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < in.length; i++) {
                    double y = in[i] - x1 + a * y1 + b * y2;
                    x1 = in[i];
                    y2 = y1;
                    y1 = y;
                    if (pass == 1) {
                        out[i] += gain * y;
                    }
                }
            }
        }
        return out;
    }

    private static double[] change(double[] in) {
        double[] out = new double[in.length];
        for (int i = 0; i < in.length; i++) {
            out[i] = in[i] - in[Math.floorMod(i - 1, in.length)];
        }
        return out;
    }

    private double[] exhaust(Parts parts, double effort, boolean muffled) {
        int n = parts.intake.length;
        double[] all = new double[n];
        for (int w = 0; w < mouths.length; w++) {
            double[] x = parts.flow[w];
            if (muffled) {
                // a wide chamber full of holes and wool, and a tailpipe
                x = low(x, 900);
                double[] chamber = pipe(x, 0.62, 520, 0.72, 0.55);
                x = pipe(low(chamber, 420), 0.9, 500, 0.45, 0.5);
                x = low(x, 700);
            }
            x = change(x);
            int away = (int) Math.round(mouths[w][0] / 340 * RATE);
            for (int i = 0; i < n; i++) {
                all[i] += mouths[w][1] * x[Math.floorMod(i - away, n)];
            }
        }
        // the ear and the open air: the very lowest and the very highest notes don't carry
        all = high(high(all, 42), 42);
        if (!muffled) {
            mix(all, 0.8 + crack * Math.max(0, Math.min(1, effort)), high(all, 280)); // close by, the crack of each bang stands out from its boom
        }
        return low(low(all, air), air * 1.5);
    }

    private double[] mixed(Parts parts, double effort, boolean muffled, double shaft, boolean loop) {
        int n = parts.intake.length;
        double e = Math.max(0, Math.min(1, effort));
        double[] s = exhaust(parts, effort, muffled);
        double loud = rms(s);
        if (Boolean.getBoolean("parts")) { // for a look at each of them
            System.out.printf("  exhaust %s rms %.4g%n  intake  %s%n  shake   %s%n  ticks   %s%n", octaves(s), loud, octaves(low(pipe(low(change(parts.intake), 1500), 0.42, 345, 0.6, 0.4), 1900)),
                octaves(low(ring(parts.shake, block, 7), 5200)), octaves(high(ring(parts.ticks, new double[]{1700, 2650, 3800, 5400, 7300}, 14), 1200)));
            double most = 0, mean = 0;
            for (double v : parts.flow[0]) {
                most = Math.max(most, Math.abs(v));
                mean += v / parts.flow[0].length;
            }
            System.out.printf("  flow at the first mouth: mean %.4f most %.4f kg/s, raw %s%n", mean, most, octaves(parts.flow[0]));
        }
        level(s, 1);
        if (!muffled) {
            s = steepen(s, shock * Math.max(0, effort));
        }
        // the hiss and the crack of the gas come in gusts, one with every bang
        double[] gusts = new double[n];
        for (int w = 0; w < mouths.length; w++) {
            double[] air = noise(n, seed + 200 + w, f -> Math.pow(f / 700, 1.2) / Math.pow(1 + Math.pow(f / 1300, 1.6), 1.45));
            int away = (int) Math.round(mouths[w][0] / 340 * RATE);
            for (int i = 0; i < n; i++) {
                int j = Math.floorMod(i - away, n);
                gusts[i] += mouths[w][1] * air[j] * parts.torn[w][j];
            }
        }
        mix(s, (muffled ? 0.25 : 1) * (hissIdle + (hissFull - hissIdle) * Math.max(0, effort)), level(low(gusts, air), 1));
        // through a muffler the rest of the engine is heard as well as before, and so stands out
        double rest = muffled ? 1.9 : 1;
        double[] intake = low(pipe(low(change(parts.intake), 1500), 0.42, 345, 0.6, 0.4), 1900);
        mix(s, intakeShare * rest * (0.5 + 0.5 * e), level(intake, 1));
        double[] shake = ring(parts.shake, block, 7);
        mix(s, rest * (blockIdle + (blockFull - blockIdle) * e), level(low(shake, 5200), 1));
        if (valvesIdle > 0) {
            double[] ticks = ring(parts.ticks, new double[]{1700, 2650, 3800, 5400, 7300}, 8);
            mix(s, rest * (valvesIdle + (valvesFull - valvesIdle) * e), level(high(ticks, 1200), 1));
        }
        double[] rush = noise(n, seed + 100, f -> 0.8 * band(f, 420, 1.3) + 0.4 * band(f, 1900, 1.1) + 0.10 * band(f, 5200, 0.9));
        mix(s, airShare * (0.25 + 0.75 * e), rush);
        if (loop) {
            for (int w = 0; w < whines.length; w++) {
                tone(s, shaft * whines[w][0], whines[w][1] * (0.35 + 0.65 * e) * (effort > 1 ? 1.3 : 1), 0.0010, seed + w);
            }
        }
        return s;
    }

    /** One loop, whole working cycles long, so that its end runs into its start. */
    double[] make(int layer, boolean muffled) {
        double shaft = speed(layer) * rpm / 60, perCycle = turns / shaft, effort = effort(layer), e = Math.min(1, effort);
        int cycles = Math.max(10, (int) Math.round((layer == 0 ? 5.0 : 3.8) / perCycle)), n = (int) Math.round(cycles * perCycle * RATE);
        Random random = new Random(seed * 31L + layer);
        double[][] bang = new double[cycles][cylinders], late = new double[cycles][cylinders];
        double[] own = new double[cylinders];
        for (int c = 0; c < cylinders; c++) {
            own[c] = 1 + uneven * random.nextGaussian();
        }
        double loose = rough * Math.pow(1 - e, 1.5) + 0.045;
        for (int k = 0; k < cycles; k++) {
            for (int c = 0; c < cylinders; c++) {
                bang[k][c] = own[c] * (1 + loose * Math.max(-2.5, Math.min(2, random.nextGaussian()))) * (random.nextDouble() < misses * (1 - e) * (1 - e) ? 0.05 : 1);
                late[k][c] = (3 + 5 * (1 - e)) * random.nextGaussian() + 8 * (1 - e);
            }
        }
        double fill = fill(effort), sway = 0.0040 * (1 - e) + 0.0007;
        int fine = n * OVER, skip = (int) (Math.max(3, 0.12 / perCycle) * perCycle * FS);
        Parts parts = run(skip, fine, new Course() {
            @Override
            public double cycles(int i) {
                double x = 2 * Math.PI * i / fine;
                // it never turns quite evenly
                return cycles * ((double) i / fine) + sway * cycles / (2 * Math.PI) * (Math.sin(2 * x + 1) / 2 + Math.sin(5 * x + 2) / 5 * 1.6 + Math.sin(11 * x) / 11 * 2);
            }

            @Override
            public double fill(double cycle) {
                return fill;
            }

            @Override
            public double bang(int cycle, int cylinder) {
                return bang[Math.floorMod(cycle, cycles)][cylinder];
            }

            @Override
            public double late(int cycle, int cylinder) {
                return late[Math.floorMod(cycle, cycles)][cylinder];
            }
        });
        double[] s = mixed(parts, effort, muffled, shaft, true);
        return finish(outdoors(s, muffled ? 0.08 : 0.13, seed, true), 0.88, 0.75 + 0.45 * Math.min(1.2, effort), true);
    }

    /** From the first cough to idle. */
    double[] start() {
        double seconds = runUp + 1.0;
        double crank = 0.07 * rpm / 60, slow = idle * rpm / 60;
        return once(seconds, t -> {
            double u = Math.max(0, t - 0.12), rise = 1 - Math.exp(-u * 2.6 / runUp);
            return crank + (slow - crank) * rise * (1 + 0.22 * Math.exp(-Math.pow((u - 0.9 * runUp) / (0.35 * runUp), 2)));
        }, t -> t < 0.10 ? 0 : Math.min(0.97, 0.45 + 0.75 * (t - 0.10) / runUp), t -> 0.62 - 0.24 * Math.min(1, t / runUp), 0.95, 901);
    }

    /** The lever is shut: the last few bangs, then it only pumps air, rattles, and rocks to a stop. */
    double[] stop() {
        double slow = idle * rpm / 60;
        return once(2.0, t -> slow * Math.max(0.02, Math.exp(-t / 0.52) - 0.03), t -> t < 0.10 ? 0.8 : t < 0.32 ? 0.35 : 0, t -> 0.42, 0.55, 902);
    }

    private double[] once(double seconds, DoubleUnaryOperator turnsPerSecond, DoubleUnaryOperator catches, DoubleUnaryOperator filled, double fade, int salt) {
        int n = (int) (seconds * RATE), fine = n * OVER, skip = FS / 5;
        double[] done = new double[fine + 2];
        for (int i = 1; i < done.length; i++) {
            done[i] = done[i - 1] + turnsPerSecond.applyAsDouble(i / (double) FS) / turns / FS;
        }
        double first = done[1] - done[0];
        Random random = new Random(seed * 77L + salt);
        long key = random.nextLong();
        double[] when = new double[(int) Math.ceil(done[done.length - 1]) + 3];
        for (int k = 0, i = 0; k < when.length; k++) {
            while (i < fine && done[i] < k) {
                i++;
            }
            when[k] = i / (double) FS;
        }
        Course course = new Course() {
            @Override
            public double cycles(int i) {
                return i < 0 ? i * first : done[Math.min(i, done.length - 1)];
            }

            @Override
            public double fill(double cycle) {
                int k = (int) Math.max(0, Math.min(when.length - 1, cycle));
                return diesel ? 1 + 0.5 * filled.applyAsDouble(when[k]) : filled.applyAsDouble(when[k]);
            }

            @Override
            public double bang(int cycle, int cylinder) {
                if (cycle < 0) {
                    return 0;
                }
                double at = cycle + (double) cylinder / cylinders;
                int k = (int) Math.min(when.length - 2, at);
                double t = when[k] + (when[k + 1] - when[k]) * (at - k);
                Random own = new Random(key + cycle * 131L + cylinder * 17L);
                own.nextInt();
                return own.nextDouble() < catches.applyAsDouble(t) ? 0.75 + 0.5 * own.nextDouble() : 0;
            }

            @Override
            public double late(int cycle, int cylinder) {
                return 10 + 14 * hash(cycle * 31 + cylinder);
            }
        };
        Parts parts = run(skip, fine, course);
        double[] s = mixed(parts, 0.15, false, 0, false);
        for (int i = 0; i < RATE / 200; i++) {
            s[i] *= i / (RATE / 200.0);
        }
        return finish(fade(outdoors(s, 0.18, seed, false), fade), 0.88, 1.0, false);
    }

    /** Fuel that has not burnt in the cylinder goes off in the hot pipe when the lever is pulled back. */
    static double[] pop(int kind) {
        double[] s = new double[(int) (0.75 * RATE)];
        Random random = new Random(700 + kind);
        double[] torn = noise(1 << 16, 710 + kind, f -> band(f, 420, 1.6) + 0.3 * band(f, 2200, 1.2));
        double at = 0.004;
        int bangs = kind == 0 ? 1 : kind == 1 ? 2 : 5;
        for (int k = 0; k < bangs; k++) {
            double a = (kind == 2 ? 0.45 : 1) * (0.6 + 0.6 * random.nextDouble()), long_ = 0.0035 + 0.004 * random.nextDouble();
            int start = (int) (at * RATE);
            for (int i = 0; i < 9000 && start + i < s.length; i++) {
                double t = i / (double) RATE, u = t / long_;
                // a blast: up at once, down below the pressure outside, and back
                s[start + i] += a * ((1 - u) * Math.exp(-u) * 2.4 + 0.8 * torn[(start * 3 + i) & 65535] * (1 - Math.exp(-t / 0.0006)) * Math.exp(-t / 0.016));
            }
            at += kind == 2 ? 0.03 + 0.07 * random.nextDouble() : 0.10 + 0.05 * random.nextDouble();
        }
        s = pipe(s, 0.85, 560, 0.55, 0.4);
        return finish(fade(outdoors(low(s, 6000), 0.20, 720 + kind, false), 0.3), 0.92, 1.4, false);
    }

    /** A cylinder that burns late, or only half of what is in it: a cough in the exhaust pipe, duller than a backfire. */
    static double[] cough(int kind) {
        double[] s = new double[(int) (0.45 * RATE)];
        double[] torn = noise(1 << 16, 730 + kind, f -> band(f, 260 + 60 * kind, 1.5) + 0.18 * band(f, 1500, 1.2));
        double[][] puffs = {{0.003, 1, 0.0065}, {0.003, 0.7, 0.0050}, {0.003, 0.9, 0.0085}, {0.075, 0.8, 0.0060}};
        for (int k = 0; k < puffs.length; k++) {
            if (k != kind && !(kind == 1 && k == 3)) {
                continue;
            }
            int start = (int) (puffs[k][0] * RATE);
            for (int i = 0; i < 9000 && start + i < s.length; i++) {
                double t = i / (double) RATE, u = t / puffs[k][2];
                s[start + i] += puffs[k][1] * ((1 - u) * Math.exp(-u) * 2.0 * (1 - Math.exp(-t / 0.0008)) + 0.9 * torn[(start * 3 + i) & 65535] * (1 - Math.exp(-t / 0.0015)) * Math.exp(-t / 0.028));
            }
        }
        s = pipe(s, 0.95, 540, 0.5, 0.45);
        return finish(fade(outdoors(low(s, 3200), 0.16, 740 + kind, false), 0.2), 0.8, 1.2, false);
    }

    /** How strong each octave from 31 Hz up is [dB below the strongest], for checking. */
    static String octaves(double[] s) {
        int size = 1 << 17;
        double[] re = new double[size], im = new double[size];
        for (int i = 0; i < size; i++) {
            re[i] = s[i % s.length] * (0.5 - 0.5 * Math.cos(2 * Math.PI * i / size));
        }
        fft(re, im);
        double[] sum = new double[10];
        for (int k = 1; k < size / 2; k++) {
            double f = k * (double) RATE / size;
            int o = (int) Math.round(Math.log(f / 31.25) / Math.log(2));
            if (o >= 0 && o < 10) {
                sum[o] += re[k] * re[k] + im[k] * im[k];
            }
        }
        double most = java.util.Arrays.stream(sum).max().orElse(1);
        StringBuilder b = new StringBuilder();
        for (double v : sum) {
            b.append(String.format(java.util.Locale.ROOT, "%4.0f", 10 * Math.log10(v / most + 1e-12)));
        }
        return b.toString();
    }
}
