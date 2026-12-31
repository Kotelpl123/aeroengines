import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;

/**
 * Computes all sounds of the mod from what makes them: firing order and exhaust pipes, blades passing by, the noise of
 * jets and the shocks in it. Nothing is recorded. Names match {@code SoundNames}.
 *
 * <pre>
 * java -cp build/tools SoundGen src/main/resources/assets/aeroengines/sounds path/to/ffmpeg [folder for the WAVs]
 * </pre>
 */
public class SoundGen extends Dsp {
    /** Rotor speed the whines are made for; EngineSound uses the same numbers. */
    static final double WHINE_LOOP = 0.8, BUZZ_LOOP = 0.92;
    static final int MOTOR_REVS = 5;
    /** Loudness of the loops of a piston engine, from idle up [LUFS]: every engine gets louder by the same with every step. */
    private static final double[] REV_LOUDNESS = {-14.0, -12.7, -11.5, -10.5, -9.7, -9.2};

    static Map<String, CycleSounds> pistons() {
        Map<String, CycleSounds> p = new LinkedHashMap<>();
        // fires 1-3-2-4: twice on the right, twice on the left, and that is the burble of every light aircraft
        CycleSounds e = new CycleSounds(4, 2700, 0.24, 11);
        e.bore = 0.130;
        e.stroke = 0.0984;
        e.ratio = 8.5;
        e.outlet = new int[]{0, 0, 1, 1};
        e.pipe = new double[]{0.55, 0.42, 0.55, 0.42};
        e.shared = 0.55;
        e.sharedWidth = 1.25;
        e.mouths = new double[][]{{0, 1}, {0.55, 0.85}};
        e.runUp = 1.0;
        p.put("boxer", e);

        // 1-3-4-2 into one long pipe
        e = new CycleSounds(4, 2100, 0.28, 12);
        e.bore = 0.118;
        e.stroke = 0.140;
        e.ratio = 5.5;
        e.pipe = new double[]{0.52, 0.28, 0.18, 0.40};
        e.shared = 0.95;
        e.sharedWidth = 1.3;
        e.uneven = 0.11;
        e.valvesIdle = 0.30;
        e.runUp = 1.0;
        p.put("inline", e);

        // three sides of one rotor, each through the same port, which opens all at once
        e = new CycleSounds(3, 7750, 0.30, 13);
        e.turns = 3;
        e.bore = 0.075;
        e.stroke = 0.0665;
        e.ratio = 9;
        e.pipe = new double[]{0.05, 0.05, 0.05};
        e.shared = 0.65;
        e.sharedWidth = 1.2;
        e.sudden = 1.6;
        e.shock = 1;
        e.opens = 112;
        e.uneven = 0.05;
        e.valvesIdle = e.valvesFull = 0;
        e.block = new double[]{980, 1900, 3100, 4700};
        e.whines = new double[][]{{23, 0.10}, {46, 0.05}};
        e.runUp = 0.7;
        p.put("wankel", e);

        // nine short bangs in the open air, no pipes at all, and the cylinders fly past the ear
        e = new CycleSounds(9, 1300, 0.45, 14);
        e.bore = 0.105;
        e.stroke = 0.140;
        e.ratio = 5;
        java.util.Arrays.fill(e.pipe, 0.055);
        e.spins = true;
        e.crack = 3.0;
        e.fillIdle = 0.50;
        e.uneven = 0.14;
        e.rough = 0.18;
        e.misses = 0.05;
        e.airShare = 0.22;
        e.valvesIdle = 0.24;
        e.runUp = 0.8;
        p.put("rotary", e);

        // 1-3-5-7-9-2-4-6-8 into a ring with two ways out at the bottom, so each cylinder has a pipe of its own length
        e = new CycleSounds(9, 2500, 0.24, 15);
        e.bore = 0.1556;
        e.stroke = 0.1746;
        e.ratio = 6.4;
        for (int k = 0; k < 9; k++) {
            double round = 40 * (2 * k % 9);
            e.outlet[k] = round <= 180 ? 0 : 1;
            e.pipe[k] = 0.22 + 0.0080 * Math.abs(180 - round);
        }
        e.shared = 0.60;
        e.sharedWidth = 2.1;
        e.shock = 1.2;
        e.mouths = new double[][]{{0, 1}, {0.7, 0.9}};
        e.uneven = 0.11;
        e.rough = 0.13;
        e.fillIdle = 0.38;
        e.fillFull = 1.15;
        e.fillBoost = 1.40;
        e.whines = new double[][]{{7.0 * 11, 0.035}};
        e.air = 3200;
        e.runUp = 1.5;
        p.put("radial", e);

        // four rows of seven; the four cylinders behind each other share a pipe
        e = new CycleSounds(28, 2700, 0.24, 16);
        e.bore = 0.146;
        e.stroke = 0.1524;
        e.ratio = 7;
        for (int k = 0; k < 28; k++) {
            e.outlet[k] = k % 7;
            e.pipe[k] = 0.25 + 0.21 * (k / 7);
        }
        e.shared = 0.45;
        e.sharedWidth = 1.4;
        e.mouths = new double[][]{{0, 1}, {0.4, 0.85}, {0.9, 0.65}, {1.3, 0.50}, {1.2, 0.50}, {0.8, 0.70}, {0.3, 0.90}};
        e.uneven = 0.11;
        e.rough = 0.13;
        e.fillIdle = 0.40;
        e.fillFull = 1.25;
        e.fillBoost = 1.65;
        e.whines = new double[][]{{6.4 * 13, 0.045}, {31, 0.035}};
        e.air = 4000;
        e.runUp = 2.0;
        p.put("large_radial", e);

        // twelve short stubs, six on each side, and a two-speed blower that howls behind them
        e = new CycleSounds(12, 3000, 0.22, 17);
        e.bore = 0.1372;
        e.stroke = 0.1524;
        e.ratio = 6;
        for (int k = 0; k < 12; k++) {
            e.outlet[k] = k % 2;
            e.pipe[k] = 0.155 + 0.006 * (k * 5 % 7);
        }
        e.mouths = new double[][]{{0, 1}, {1.35, 0.62}};
        e.valves = 0.21;
        e.shock = 3;
        e.crack = 3.2;
        e.uneven = 0.09;
        e.rough = 0.12;
        e.misses = 0.035;
        e.fillIdle = 0.38;
        e.fillFull = 1.45;
        e.fillBoost = 2.05;
        e.whines = new double[][]{{7.35 * 8, 0.10}, {7.35 * 16, 0.045}, {29, 0.045}};
        e.runUp = 1.2;
        p.put("v12", e);

        // a two-stroke diesel: ports instead of valves, a hard knock and a blower
        e = new CycleSounds(6, 2250, 0.26, 18);
        e.turns = 1;
        e.diesel = true;
        e.bore = 0.105;
        e.stroke = 0.320;
        e.ratio = 17;
        for (int k = 0; k < 6; k++) {
            e.outlet[k] = k % 2;
            e.pipe[k] = 0.22 + 0.13 * (k * 2 % 6 / 2);
        }
        e.shared = 1.2;
        e.sharedWidth = 1.6;
        e.mouths = new double[][]{{0, 1}, {0.5, 0.9}};
        e.sudden = 1.8;
        e.shock = 1.2;
        e.fillIdle = 1.10;
        e.fillFull = 1.50;
        e.fillBoost = 1.56;
        e.rough = 0.05;
        e.misses = 0;
        e.blockIdle = 0.85;
        e.blockFull = 0.55;
        e.valvesIdle = e.valvesFull = 0;
        e.block = new double[]{480, 950, 1650, 2600, 3900};
        e.whines = new double[][]{{8.8 * 7, 0.08}, {41, 0.045}};
        e.runUp = 1.0;
        p.put("diesel", e);
        return p;
    }

    static Map<String, Supplier<double[]>> all() {
        Map<String, Supplier<double[]>> m = new LinkedHashMap<>();
        pistons().forEach((name, e) -> {
            for (int k = 0; k < CycleSounds.LAYERS; k++) {
                int layer = k;
                m.put(name + "_rev" + (k + 1), () -> loud(e.make(layer, false), REV_LOUDNESS[layer]));
                m.put(name + "_rev" + (k + 1) + "_muffled", () -> matched(loud(e.make(layer, false), REV_LOUDNESS[layer]), e.make(layer, true)));
            }
            m.put(name + "_start", e::start);
            m.put(name + "_stop", e::stop);
        });
        for (int k = 0; k < MOTOR_REVS; k++) {
            double speed = 0.10 * Math.pow(10, k / (MOTOR_REVS - 1.0));
            m.put("electric_rev" + (k + 1), () -> JetSounds.electric(2350 / 60.0 * speed, speed));
        }

        // rotors: turns a second at 80%, blades of the rows that are heard, and the teeth of the gears behind them
        m.put("turboprop_whine", () -> JetSounds.whine(37500 / 60.0 * WHINE_LOOP, new double[][]{{16, 0.24}, {5.6, 0.34}, {3.23, 0.12}, {1, 0.16}}, 0, 0.80, 1100, 401));
        m.put("turboshaft_whine", () -> JetSounds.whine(44700 / 60.0 * WHINE_LOOP, new double[][]{{12, 0.22}, {4.7, 0.36}, {1.87, 0.20}, {1, 0.18}}, 0, 0.75, 1300, 402));
        m.put("turbojet_whine", () -> JetSounds.whine(16500 / 60.0 * WHINE_LOOP, new double[][]{{31, 0.26}, {17, 0.42}, {8, 0.24}}, 0.10, 0.75, 1200, 403));
        m.put("fighter_turbofan_whine", () -> JetSounds.whine(10500 / 60.0 * WHINE_LOOP, new double[][]{{24, 0.55}, {41, 0.20}}, 0.16, 0.80, 1100, 404));
        m.put("turbofan_whine", () -> JetSounds.whine(5175 / 60.0 * WHINE_LOOP, new double[][]{{38, 0.55}, {99, 0.14}}, 0, 0.80, 900, 405));
        m.put("large_turbofan_whine", () -> JetSounds.whine(2355 / 60.0 * WHINE_LOOP, new double[][]{{22, 0.60}, {150, 0.12}}, 0, 0.85, 520, 406));
        m.put("turbofan_buzz", () -> JetSounds.buzz(5175 / 60.0 * BUZZ_LOOP, 470, 407));
        m.put("large_turbofan_buzz", () -> JetSounds.buzz(2355 / 60.0 * BUZZ_LOOP, 300, 408));

        // what comes out behind a turbine that turns a shaft, idling and at work, and the same through a muffler
        m.put("turboprop_low", () -> JetSounds.stack(301, JetSounds.jet(130, 0.05, 1500), 0.75, 0.9));
        m.put("turboprop_power", () -> JetSounds.stack(303, JetSounds.jet(210, 0.12, 2100), 0.55, 1.25));
        m.put("turboshaft_low", () -> JetSounds.stack(311, JetSounds.jet(210, 0.08, 2000), 0.55, 0.9));
        m.put("turboshaft_power", () -> JetSounds.stack(313, JetSounds.jet(340, 0.22, 3000), 0.42, 1.25));
        for (String name : new String[]{"turboprop_low", "turboprop_power", "turboshaft_low", "turboshaft_power"}) {
            Supplier<double[]> open = m.get(name);
            m.put(name + "_muffled", () -> muffled(open.get(), 520));
        }

        // jets at idle: a dull rumble, nothing breaks up yet
        m.put("turbojet_low", () -> JetSounds.done(JetSounds.roar(431, JetSounds.jet(140, 0.06, 2200), 0.12, 0), 431, 0.9));
        m.put("fighter_turbofan_low", () -> JetSounds.done(JetSounds.roar(432, JetSounds.jet(95, 0.05, 1800), 0.14, 0), 432, 0.9));
        m.put("turbofan_low", () -> JetSounds.done(JetSounds.roar(433, JetSounds.jet(70, 0.05, 1100), 0.10, 0), 433, 0.9));
        m.put("large_turbofan_low", () -> JetSounds.done(JetSounds.roar(434, JetSounds.jet(48, 0.04, 800), 0.10, 0), 434, 0.9));
        // fuel burnt in the jet pipe: much lower, much louder, and it tears
        m.put("turbojet_burner", () -> JetSounds.burner(441, 150, 380, 14));
        m.put("fighter_turbofan_burner", () -> JetSounds.burner(442, 95, 270, 22));

        // jets: the faster and the narrower, the higher the note; the faster, the more it crackles
        m.put("turbojet_roar", () -> JetSounds.done(JetSounds.roar(411, JetSounds.jet(270, 0.10, 3200), 0.16, 5), 411, 1.35));
        m.put("fighter_turbofan_roar", () -> JetSounds.done(JetSounds.roar(412, JetSounds.jet(150, 0.07, 2600), 0.24, 11), 412, 1.55));
        m.put("turbofan_roar", () -> JetSounds.done(JetSounds.roar(413, JetSounds.jet(115, 0.05, 1500), 0.12, 0), 413, 1.15));
        m.put("large_turbofan_roar", () -> {
            double[] s = JetSounds.roar(414, JetSounds.jet(72, 0.04, 1000), 0.13, 0);
            for (int k = 2; k < 12; k++) {
                tone(s, 2355 / 60.0 * k, 0.07 * band(k, 5, 0.9), 0.0004, 430 + k);
            }
            return JetSounds.done(s, 414, 1.2);
        });
        m.put("pulsejet_roar", JetSounds::pulsejet);
        m.put("ramjet_roar", JetSounds::ramjet);
        m.put("solid_rocket_roar", () -> JetSounds.done(JetSounds.roar(421, JetSounds.jet(230, 0.18, 3000), 0.18, 5), 421, 1.4));
        m.put("small_rocket_roar", () -> JetSounds.done(JetSounds.roar(422, JetSounds.jet(190, 0.16, 2800), 0.20, 7), 422, 1.45));
        m.put("large_rocket_roar", () -> JetSounds.done(JetSounds.roar(423, JetSounds.jet(78, 0.05, 1900), 0.30, 15), 423, 1.7));
        m.put("heavy_rocket_roar", () -> JetSounds.done(JetSounds.roar(424, JetSounds.jet(44, 0.03, 1300), 0.42, 26), 424, 1.9));
        m.put("hydrogen_rocket_roar", () -> JetSounds.done(JetSounds.roar(425, JetSounds.jet(110, 0.10, 3000), 0.18, 8), 425, 1.45));
        m.put("large_hydrogen_rocket_roar", () -> JetSounds.done(JetSounds.roar(426, JetSounds.jet(60, 0.09, 2400), 0.30, 18), 426, 1.75));
        m.put("ion_hum", JetSounds::ion);

        // gears: {teeth, turns of the shaft a second at 160 rpm of Create, loudness}
        m.put("gear_whine_helical", () -> GearSounds.whine(new double[][]{{27, 43, 0.62}, {22, 29, 0.34}}, 0.28, 0.42, 501));
        m.put("gear_whine_straight", () -> GearSounds.whine(new double[][]{{19, 43, 0.70}, {24, 27, 0.50}}, 0.66, 0.36, 505));
        m.put("gear_whine_belt", GearSounds::belt);
        m.put("gear_shift", GearSounds::shift);
        m.put("gear_dog", GearSounds::dog);
        m.put("gear_valve", GearSounds::valve);
        m.put("gear_grind", GearSounds::grind);
        m.put("gear_break", GearSounds::smash);

        m.put("starter_electric", SingleSounds::starterElectric);
        m.put("starter_inertia", SingleSounds::starterInertia);
        m.put("starter_air", SingleSounds::starterAir);
        m.put("starter_pneumatic", SingleSounds::starterPneumatic);
        m.put("starter_hand", SingleSounds::starterHand);
        m.put("contactor", SingleSounds::contactor);
        m.put("ignition_turbine", SingleSounds::ignitionTurbine);
        m.put("ignition_burner", SingleSounds::ignitionBurner);
        m.put("ignition_rocket", SingleSounds::ignitionRocket);
        m.put("afterburner", SingleSounds::afterburner);
        for (int k = 0; k < 3; k++) {
            int kind = k;
            m.put("backfire_" + (k + 1), () -> CycleSounds.pop(kind));
            m.put("misfire_" + (k + 1), () -> CycleSounds.cough(kind));
        }
        m.put("flameout", SingleSounds::flameout);
        m.put("failure", SingleSounds::failure);
        m.put("surge_1", () -> SingleSounds.surge(0));
        m.put("surge_2", () -> SingleSounds.surge(1));
        m.put("ingestion", SingleSounds::ingestion);
        m.put("engine_fire", SingleSounds::fire);
        return m;
    }

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[0]), wavs = Path.of(args.length > 2 ? args[2] : "build/wav");
        String ffmpeg = args[1];
        Files.createDirectories(out);
        Files.createDirectories(wavs);
        Map<String, Future<String>> jobs = new LinkedHashMap<>();
        try (var pool = Executors.newFixedThreadPool(Integer.getInteger("threads", 3))) {
            String only = System.getProperty("only", "");
            all().forEach((name, sound) -> {
                if (!name.matches(".*(" + only + ").*")) {
                    return;
                }
                jobs.put(name, pool.submit(() -> {
                String line = save(wavs, name, sound.get());
                Process p = new ProcessBuilder(ffmpeg, "-v", "error", "-y", "-threads", "1", "-i", wavs.resolve(name + ".wav").toString(),
                    "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", "4", out.resolve(name + ".ogg").toString()).inheritIO().start();
                if (p.waitFor() != 0) {
                    throw new IOException("ffmpeg failed on " + name);
                }
                return line;
                }));
            });
            for (Future<String> job : jobs.values()) {
                System.out.print(job.get());
            }
        }
    }

    /** What a muffler leaves: the low notes, and a little of the hiss. The loop is run through twice, so its ends still meet. */
    static double[] muffled(double[] open, double above) {
        int n = open.length;
        double[] twice = new double[2 * n];
        System.arraycopy(open, 0, twice, 0, n);
        System.arraycopy(open, 0, twice, n, n);
        double[] deep = low(low(twice, above), above * 1.6), hiss = low(high(twice, 900), 2400), s = new double[n];
        for (int i = 0; i < n; i++) {
            s[i] = deep[n + i] + 0.05 * hiss[n + i];
        }
        return matched(open, s);
    }

    /** The game turns it down by what the muffler takes; the file is a little softer still, and by the same for every engine. */
    private static double[] matched(double[] open, double[] s) {
        return rounded(level(s, rms(s) * 0.7 * heard(open) / heard(s)));
    }

    private static double[] loud(double[] s, double lufs) {
        for (int pass = 0; pass < 3; pass++) {
            rounded(level(s, rms(s) * Math.pow(10, (lufs - lufs(s)) / 20)));
        }
        return s;
    }

    /** Rounds off the few peaks that would not fit. */
    private static double[] rounded(double[] s) {
        for (int i = 0; i < s.length; i++) {
            s[i] /= Math.pow(1 + Math.pow(Math.abs(s[i]), 8), 1 / 8.0);
        }
        return s;
    }

    /** How strong a sound is to the ear, which hardly hears the lowest notes and hears the high ones best. */
    private static double heard(double[] s) {
        double[] body = high(s, 60), top = high(s, 1500), out = new double[s.length];
        for (int i = 0; i < s.length; i++) {
            out[i] = body[i] + 0.6 * top[i];
        }
        return rms(out);
    }

    static String save(Path dir, String name, double[] s) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(44 + s.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + s.length * 2).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
            .putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(s.length * 2);
        double steps = 0, most = 0;
        for (int i = 0; i < s.length; i++) {
            b.putShort((short) Math.round(Math.max(-1, Math.min(1, s[i])) * 32767));
            most = Math.max(most, Math.abs(s[i]));
            steps += i > 0 ? Math.abs(s[i] - s[i - 1]) / (s.length - 1) : 0;
        }
        Files.write(dir.resolve(name + ".wav"), b.array());
        // how big the jump over the seam is, next to the usual step between two samples
        return String.format(Locale.ROOT, "%-28s %.2f s  rms %.3f  crest %.1f  seam %.1f x step%n", name, s.length / (double) RATE, rms(s),
            most / rms(s), Math.abs(s[0] - s[s.length - 1]) / steps);
    }
}
