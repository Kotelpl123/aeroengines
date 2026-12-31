package com.aeroengines.sim;

import java.util.ArrayList;
import java.util.List;

/** How a {@link Linkage} runs from a gear lever to its gearbox: how long it is, how much it bends, and how it hangs. */
public final class LinkageRoute {
    /**
     * Where it is held, and what it is clipped to: the clip stands out this way. At its two ends, the way it leaves.
     *
     * @param fixed where it ends, if it first runs straight from there to where it is free to bend; null if that is the same
     */
    public record Held(double[] at, double[] out, double[] fixed) {
        public Held(double[] at, double[] out) {
            this(at, out, null);
        }
    }

    /** Pieces of the drawn line for each metre between two clips, and at least. */
    private static final int FINE = 8, LEAST = 6;
    /** How far a free metre hangs through; and the most [m]. */
    private static final double SAG = 0.008, MOST_SAG = 0.30;
    /** The most that one hangs through which goes up from a floor, for each metre it goes up. */
    private static final double LIFTED = 0.15;
    /** How long the wire takes for each metre, and for each radian it is bent [ticks]. */
    private static final double DRAG = 0.3, BENT = 1.2;

    public final Linkage kind;
    /** The line it runs along, from the lever to the gearbox. */
    public final List<double[]> line;
    /** Which way it runs at each clip, in the order of the clips. */
    public final List<double[]> along;
    /** [m] */
    public final double length;
    /** How far round it is bent altogether [rad]. */
    public final double bent;

    /** @param held the end at the lever, the clips, and the end at the gearbox */
    public LinkageRoute(Linkage kind, List<Held> held) {
        this.kind = kind;
        int n = held.size();
        if (n < 2) {
            throw new IllegalArgumentException("a linkage has two ends");
        }
        double[][] tangent = new double[n][];
        List<double[]> clips = new ArrayList<>();
        double round = 0;
        double[] before = held.getFirst().out;
        for (int i = 0; i < n - 1; i++) {
            double[] to = way(held.get(i).at, held.get(i + 1).at, before);
            round += angle(before, to);
            before = to;
        }
        double[] in = scale(held.getLast().out, -1);
        bent = kind == Linkage.ROD ? 0 : round + angle(before, in);
        tangent[0] = held.getFirst().out;
        tangent[n - 1] = in;
        for (int i = 1; i < n - 1; i++) {
            Held clip = held.get(i);
            tangent[i] = flat(way(held.get(i - 1).at, held.get(i + 1).at, tangent[i - 1]), clip.out, way(held.get(i - 1).at, clip.at, tangent[i - 1]));
            clips.add(tangent[i]);
        }
        along = List.copyOf(clips);
        List<double[]> points = new ArrayList<>();
        if (held.getFirst().fixed != null) {
            points.add(held.getFirst().fixed);
        }
        points.add(held.getFirst().at);
        for (int i = 0; i < n - 1; i++) {
            if (kind == Linkage.ROD) {
                points.add(held.get(i + 1).at);
            } else {
                double[] a = held.get(i).at, b = held.get(i + 1).at;
                double chord = distance(a, b), sag = Math.min(MOST_SAG, SAG * chord * chord);
                // what lies on a floor cannot hang through it
                if (i > 0 && held.get(i).out[1] > 0.5) {
                    sag = Math.min(sag, LIFTED * Math.max(0, b[1] - a[1]));
                }
                if (i + 1 < n - 1 && held.get(i + 1).out[1] > 0.5) {
                    sag = Math.min(sag, LIFTED * Math.max(0, a[1] - b[1]));
                }
                hang(points, a, tangent[i], b, tangent[i + 1], chord, sag);
            }
        }
        if (held.getLast().fixed != null) {
            points.add(held.getLast().fixed);
        }
        line = List.copyOf(points);
        double sum = 0;
        for (int i = 1; i < line.size(); i++) {
            sum += distance(line.get(i - 1), line.get(i));
        }
        length = sum;
    }

    /** How many pieces of a metre it takes. */
    public int metres() {
        return Math.max(1, (int) Math.ceil(length - 0.05));
    }

    /** How much later than the hand the gear goes in [ticks]. */
    public int delay() {
        return kind == Linkage.ROD ? 0 : Math.max(1, (int) Math.round(DRAG * length + BENT * bent));
    }

    /** From one clip to the next: a smooth line that keeps the way it has at both, and hangs through in between. */
    private static void hang(List<double[]> points, double[] a, double[] wayA, double[] b, double[] wayB, double chord, double sag) {
        double pull = Math.max(0.12, Math.min(1.4, 0.8 * chord));
        int n = Math.max(LEAST, (int) Math.ceil(FINE * chord));
        for (int i = 1; i <= n; i++) {
            double t = (double) i / n, s = 1 - t;
            double h0 = s * s * (1 + 2 * t), h1 = t * s * s * pull, h2 = t * t * (3 - 2 * t), h3 = -t * t * s * pull;
            double[] p = new double[3];
            for (int k = 0; k < 3; k++) {
                p[k] = h0 * a[k] + h1 * wayA[k] + h2 * b[k] + h3 * wayB[k];
            }
            p[1] -= sag * 16 * t * t * s * s;
            points.add(p);
        }
    }

    // ------------------------------------------------------------------ vectors

    /** What is left of a way along the face that a clip sits on. */
    private static double[] flat(double[] way, double[] out, double[] otherwise) {
        for (double[] v : new double[][]{way, otherwise}) {
            double d = dot(v, out);
            double[] f = {v[0] - d * out[0], v[1] - d * out[1], v[2] - d * out[2]};
            double l = Math.sqrt(dot(f, f));
            if (l > 0.05) {
                return scale(f, 1 / l);
            }
        }
        // straight at the wall: any way along it
        double[] side = Math.abs(out[1]) < 0.9 ? new double[]{-out[2], 0, out[0]} : new double[]{1, 0, 0};
        return scale(side, 1 / Math.sqrt(dot(side, side)));
    }

    private static double[] way(double[] from, double[] to, double[] otherwise) {
        double[] v = {to[0] - from[0], to[1] - from[1], to[2] - from[2]};
        double l = Math.sqrt(dot(v, v));
        return l < 1e-4 ? otherwise : scale(v, 1 / l);
    }

    private static double angle(double[] a, double[] b) {
        return Math.acos(Math.max(-1, Math.min(1, dot(a, b))));
    }

    private static double distance(double[] a, double[] b) {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] scale(double[] a, double s) {
        return new double[]{a[0] * s, a[1] * s, a[2] * s};
    }
}
