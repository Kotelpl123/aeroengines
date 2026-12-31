import com.aeroengines.sim.Conditions;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.EngineVoice;
import com.aeroengines.sim.SoundNames;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Plays an engine as the game does, without the game: the same simulation, the same loops, the same mixing, with the redstone
 * signal going up one step at a time. Says how loud and how high every step is, and can write the whole ride to a file.
 *
 * <pre>
 * java -cp build/tools;build/classes/java/main Ride build/wav measure
 * java -cp build/tools;build/classes/java/main Ride build/wav out.wav v12_engine [muffled 0..1]
 * </pre>
 */
public class Ride extends Dsp {
    private static final Map<String, double[]> FILES = new HashMap<>();

    static synchronized double[] load(Path dir, String name) {
        return FILES.computeIfAbsent(name, n -> {
            try {
                ByteBuffer b = ByteBuffer.wrap(Files.readAllBytes(dir.resolve(n + ".wav"))).order(ByteOrder.LITTLE_ENDIAN);
                double[] s = new double[(b.capacity() - 44) / 2];
                for (int i = 0; i < s.length; i++) {
                    s[i] = b.getShort(44 + 2 * i) / 32768.0;
                }
                return s;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    static Conditions conditions(EngineSpec spec) {
        Conditions c = new Conditions();
        c.hasFuel = c.hasEnergy = c.hasOxidizer = true;
        c.coolant = 1;
        c.load = 0.8;
        c.airspeed = spec.family == EngineSpec.Family.RAMJET ? spec.designSpeed : 12;
        c.pressure = spec.family == EngineSpec.Family.ION ? 0 : 1;
        c.overheating = false;
        c.freeStarter = true;
        return c;
    }

    static void listen(EngineSim sim, EngineSpec spec, EngineVoice.State v, int throttle) {
        v.running = sim.isLit();
        v.speed = sim.speed;
        v.boost = sim.boost;
        v.thrust = !spec.family.drivesShaft() && sim.isLit() ? Math.min(1.2, sim.thrustKn / spec.thrustKn) : 0;
        double ahead = sim.phase == EngineSim.Phase.RUNNING ? EngineSim.speedAt(spec, throttle) - sim.speed : 0;
        v.load += 0.3 * (Math.max(-1, Math.min(1, ahead / 0.22)) - v.load);
    }

    /** Pitch that the ear follows: where the middle of the sound's strength lies [Hz], on a logarithmic scale. */
    static double centre(double[] s) {
        int size = 1 << 16;
        double[] re = new double[size], im = new double[size];
        for (int i = 0; i < size; i++) {
            re[i] = s[i % s.length] * (0.5 - 0.5 * Math.cos(2 * Math.PI * i / size));
        }
        fft(re, im);
        double sum = 0, at = 0;
        for (int k = 60; k < size / 4; k++) {
            double p = re[k] * re[k] + im[k] * im[k];
            sum += p;
            at += p * Math.log(k * (double) RATE / size);
        }
        return Math.exp(at / sum);
    }

    /** The engine settled at a signal, for a while. */
    static double[] steady(Path dir, EngineSpec spec, int signal, double muffled, double seconds, EngineVoice.State v) {
        EngineSim sim = new EngineSim(spec);
        sim.charge = spec.family.usesCharge() ? 1 : 0;
        Conditions c = conditions(spec);
        c.throttle = signal;
        for (int t = 0; t < (spec.family == EngineSpec.Family.SOLID ? 60 : 1400); t++) {
            sim.tick(0.05, c);
            listen(sim, spec, v, signal);
        }
        v.muffled = muffled;
        double[] s = new double[(int) (seconds * RATE)];
        for (EngineVoice.Loop loop : EngineVoice.of(spec)) {
            double volume = loop.volume().of(v), pitch = Math.max(0.5, Math.min(2, loop.pitch().of(v)));
            if (volume > 0.012) {
                add(s, 0, s.length, load(dir, loop.sound()), 0, pitch, volume, volume);
            }
        }
        return s;
    }

    private static double add(double[] s, int from, int to, double[] file, double at, double pitch, double before, double after) {
        for (int i = from; i < to && i < s.length; i++) {
            int k = (int) at;
            double f = at - k, x = file[k % file.length] * (1 - f) + file[(k + 1) % file.length] * f;
            s[i] += x * (before + (after - before) * (i - from) / (to - from));
            at = (at + pitch) % file.length;
        }
        return at;
    }

    /** Started, taken up through every signal, held at the top, let go and shut down. */
    static double[] ride(Path dir, EngineSpec spec, double muffled, double step) {
        EngineSim sim = new EngineSim(spec);
        sim.charge = spec.family.usesCharge() ? 1 : 0;
        Conditions c = conditions(spec);
        EngineVoice.State v = new EngineVoice.State();
        v.muffled = muffled;
        List<EngineVoice.Loop> loops = EngineVoice.of(spec);
        double[] at = new double[loops.size()], volume = new double[loops.size()];
        int tick = RATE / 20, steps = 0, settled = -1, end = Integer.MAX_VALUE;
        double[] s = new double[RATE * 90];
        java.util.Random random = new java.util.Random(5);
        StringBuilder when = new StringBuilder();
        for (int t = 0; (t + 1) * tick < s.length && t < end; t++) {
            if (settled < 0) {
                c.throttle = 1;
                settled = sim.phase == EngineSim.Phase.RUNNING ? t : -1;
            } else {
                double seconds = (t - settled) / 20.0;
                int signal = 1 + (int) (seconds / step);
                double after = seconds - 15 * step;
                c.throttle = after < 0.8 ? Math.min(15, signal) : after < 4 ? 1 : after < 7 ? 15 : after < 9.5 ? 4 : 0;
                end = after >= 9.5 && end == Integer.MAX_VALUE ? t + 60 : end;
            }
            if (c.throttle != steps) {
                steps = c.throttle;
                when.append(String.format(Locale.ROOT, "%.1f s: %d  ", t / 20.0, steps));
            }
            sim.tick(0.05, c);
            listen(sim, spec, v, c.throttle);
            for (EngineSim.Event event : sim.events()) {
                String one = switch (event) {
                    case CRANK -> SoundNames.starter(spec);
                    case LIGHT -> SoundNames.ignition(spec);
                    case AFTERBURNER -> "afterburner";
                    case SHUTDOWN -> SoundNames.stop(spec, true);
                    default -> null;
                };
                if (one != null) {
                    double[] file = load(dir, one);
                    add(s, t * tick, Math.min(s.length, t * tick + file.length - 2), file, 0, 1, 0.8, 0.8);
                }
            }
            for (int k = 0; k < at.length; k++) {
                double now = volume[k] + 0.4 * (Math.max(0, Math.min(1, loops.get(k).volume().of(v))) - volume[k]);
                if (now > 0.002 || volume[k] > 0.002) {
                    at[k] = add(s, t * tick, (t + 1) * tick, load(dir, loops.get(k).sound()), at[k], Math.max(0.5, Math.min(2, loops.get(k).pitch().of(v))), volume[k], now);
                }
                volume[k] = now;
            }
            if (spec.family == EngineSpec.Family.PISTON && spec.fuel == EngineSpec.Fuel.AVGAS && v.running && v.load < -0.35 && random.nextDouble() < -0.16 * v.load) {
                double[] file = load(dir, "backfire_" + (1 + random.nextInt(SoundNames.BACKFIRES)));
                double loud = (0.35 + 0.45 * random.nextDouble()) * (1 - 0.7 * muffled);
                add(s, t * tick, Math.min(s.length, t * tick + file.length - 2), file, 0, 1, loud, loud);
            }
        }
        System.out.println(spec.id + "  " + when);
        s = java.util.Arrays.copyOf(s, Math.min(s.length, end * tick));
        double most = 0;
        for (double x : s) {
            most = Math.max(most, Math.abs(x));
        }
        for (int i = 0; i < s.length; i++) {
            s[i] *= 0.9 / most;
        }
        return s;
    }

    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args[0]);
        if (!args[1].equals("measure")) {
            double[] s = ride(dir, EngineSpec.byId(args[2]), args.length > 3 ? Double.parseDouble(args[3]) : 0, 1.6);
            Path out = Path.of(args[1]).toAbsolutePath();
            SoundGen.save(out.getParent(), out.getFileName().toString().replace(".wav", ""), s);
            return;
        }
        List<String> lines = EngineSpec.ALL.parallelStream().map(spec -> {
            StringBuilder loud = new StringBuilder(), high = new StringBuilder(), revs = new StringBuilder();
            double before = -99, least = 99, first = 0, last = 0;
            for (int signal = 1; signal <= 15; signal++) {
                EngineVoice.State v = new EngineVoice.State();
                double[] s = steady(dir, spec, signal, 0, 2.6, v);
                double l = lufs(s);
                least = signal > 1 ? Math.min(least, l - before) : least;
                before = l;
                first = signal == 1 ? l : first;
                last = l;
                loud.append(String.format(Locale.ROOT, "%6.1f", l));
                high.append(String.format(Locale.ROOT, "%6.0f", centre(s)));
                revs.append(String.format(Locale.ROOT, "%6.0f", 100 * EngineVoice.revs(v)));
            }
            return String.format(Locale.ROOT, "%-30s rises %.1f dB, smallest step %+.2f%n  LUFS   %s%n  centre %s%n  revs %% %s%n", spec.id, last - first, least, loud, high, revs);
        }).toList();
        lines.forEach(System.out::print);
    }
}
