package com.aeroengines.sim;

import java.util.ArrayList;
import java.util.List;

/**
 * The pipes between an engine's own exhaust stubs and the exhaust line that is joined to it, for whichever sides it is
 * joined on. Made on the spot, because an engine can be joined on any of its five sides, or on several of them. Drawn like
 * the engine models: pointing north, a block is a metre, the shaft goes through the middle of the block.
 */
public final class HeaderShape {
    /** Sides of the engine; the angle of the first four round the shaft is 90 degrees times the number. */
    public static final int RIGHT = 0, UP = 1, LEFT = 2, DOWN = 3, BACK = 4;
    /** Floats per corner: position, normal, texture. Four corners make a face. */
    public static final int STRIDE = 8;
    private static final int SEGMENTS = 12;
    /** How far back these engines stand from the front of their block, behind the Create shaft; as in tools/EngineBuilder. */
    public static final double ROOM = 3 / 16.0;
    /** Metres that one picture covers. */
    private static final double PICTURE = 0.5;

    /** Where gas leaves the engine: at a point, in a direction, through a pipe of this radius. */
    private record Stub(double[] at, double[] way, double r) {
    }

    private final EngineSpec spec;
    private final double halfWidth, halfHeight;
    private final List<double[]> corners = new ArrayList<>();
    private final List<Float> shades = new ArrayList<>();

    private HeaderShape(EngineSpec spec, double halfWidth, double halfHeight) {
        this.spec = spec;
        this.halfWidth = halfWidth;
        this.halfHeight = halfHeight;
    }

    /** @param shades how bright each face is, compared with its picture */
    public record Faces(float[] corners, float[] shades) {
    }

    /**
     * @param halfWidth  of the engine [m]
     * @param halfHeight of the engine [m]
     * @param sides      where pipes are joined: {side, blocks from the engine's own}
     */
    public static Faces of(EngineSpec spec, double halfWidth, double halfHeight, List<int[]> sides) {
        HeaderShape shape = new HeaderShape(spec, halfWidth, halfHeight);
        shape.draw(sides);
        float[] corners = new float[shape.corners.size() * STRIDE], shades = new float[shape.shades.size()];
        for (int i = 0; i < shape.corners.size(); i++) {
            for (int k = 0; k < STRIDE; k++) {
                corners[i * STRIDE + k] = (float) shape.corners.get(i)[k];
            }
        }
        for (int i = 0; i < shades.length; i++) {
            shades[i] = shape.shades.get(i);
        }
        return new Faces(corners, shades);
    }

    // ------------------------------------------------------------------ the engines

    private void draw(List<int[]> sides) {
        if (sides.isEmpty()) {
            return;
        }
        double[] back = {0, 0, 1};
        if (spec == EngineSpec.ROTARY || spec == EngineSpec.LARGE_RADIAL) {
            // cylinders all round: a ring collects what comes out of them
            boolean rotary = spec == EngineSpec.ROTARY;
            double z = ROOM + (rotary ? 0.475 : 2.155), radius = rotary ? 0.425 : 0.575, r = rotary ? 0.036 : 0.056;
            ring(z, radius, r);
            for (int i = 0; rotary && i < 6; i++) {
                double a = Math.PI * (i + 0.5) / 3, c = Math.cos(a), s = Math.sin(a);
                tube(List.of(v(0.19 * c, 0.19 * s, ROOM + 0.52), v(radius * c, radius * s, z)), 0.010, 1.1);
            }
            for (int[] side : sides) {
                if (side[0] == BACK) {
                    for (int s = -1; s <= 1; s += 2) {
                        join(new Stub(v(s * radius, 0, z), back, r * 1.15), side);
                    }
                } else {
                    double a = angle(side[0]);
                    double[] out = {Math.cos(a), Math.sin(a), 0};
                    join(new Stub(v(radius * out[0], radius * out[1], z), rotary ? out : back, rotary ? 0.05 : 0.075), side);
                }
            }
            return;
        }
        List<Stub> stubs = new ArrayList<>();
        if (spec == EngineSpec.INLINE) {
            stubs.add(new Stub(v(0.176, -0.546, ROOM + 1.005), back, 0.038));
        } else if (spec == EngineSpec.WANKEL) {
            stubs.add(new Stub(v(0.140, -0.137, ROOM + 0.555), back, 0.025));
        } else if (spec == EngineSpec.TURBOSHAFT) {
            stubs.add(new Stub(v(0, 0, ROOM + 0.965), back, 0.14));
            cone(ROOM + 0.970, 0.205, ROOM + 1.115, 0.143);
        } else {
            for (int s = 1; s >= -1; s -= 2) {
                if (spec == EngineSpec.BOXER) {
                    stubs.add(new Stub(v(s * 0.251, -0.254, ROOM + 0.775), v(0, -0.12, 1), 0.034));
                } else if (spec == EngineSpec.RADIAL) {
                    stubs.add(new Stub(v(s * 0.344, -0.519, ROOM + 0.985), v(0, 0, 1), 0.067));
                } else if (spec == EngineSpec.DIESEL) {
                    stubs.add(new Stub(v(s * 0.232, 0.206, ROOM + 2.00), back, 0.059));
                } else if (spec == EngineSpec.TURBOPROP) {
                    stubs.add(new Stub(v(s * 0.325, 0, ROOM + 0.765), v(s * 0.26, 0, 0.97), 0.094));
                } else if (spec == EngineSpec.V12) {
                    // a log over the six stubs of each bank
                    double x = s * 0.402, y = 0.302 + V12_CRANK;
                    tube(List.of(v(x, y, ROOM + 0.455), v(x, y, ROOM + 1.538)), 0.046, 1);
                    ball(v(x, y, ROOM + 0.455), 0.046);
                    ball(v(x, y, ROOM + 1.538), 0.046);
                    stubs.add(new Stub(v(x, y, ROOM + 0.485), v(s, 0.1, 0), 0.055));
                }
            }
        }
        // each stub to the nearest side; then a branch to every side that has got none
        boolean[] served = new boolean[sides.size()];
        for (Stub stub : stubs) {
            int best = 0;
            for (int i = 1; i < sides.size(); i++) {
                best = way(stub, sides.get(i)) < way(stub, sides.get(best)) - 1e-6 ? i : best;
            }
            served[best] = true;
            join(stub, sides.get(best));
        }
        for (int i = 0; i < served.length; i++) {
            if (!served[i]) {
                Stub best = stubs.getFirst();
                for (Stub stub : stubs) {
                    best = way(stub, sides.get(i)) < way(best, sides.get(i)) - 1e-6 ? stub : best;
                }
                join(best, sides.get(i));
            }
        }
    }

    /** How far round the shaft its banks are turned. */
    private static final double V12_CRANK = -0.135;

    private static double angle(int side) {
        return Math.PI / 2 * side;
    }

    /** How far round the engine it is from a stub to a side [radians]; straight back is as good as a quarter turn. */
    private static double way(Stub stub, int[] side) {
        return side[0] == BACK || Math.hypot(stub.at[0], stub.at[1]) < 0.05 ? Math.PI / 2 : Math.abs(turn(Math.atan2(stub.at[1], stub.at[0]), angle(side[0])));
    }

    private static double turn(double from, double to) {
        double d = (to - from) % (2 * Math.PI);
        return d > Math.PI ? d - 2 * Math.PI : d < -Math.PI ? d + 2 * Math.PI : d;
    }

    // ------------------------------------------------------------------ one pipe

    /** From a stub round the engine, clear of it, to the middle of the block where the line begins. */
    private void join(Stub stub, int[] side) {
        double[] way = unit(stub.way);
        double r = stub.r, lead = 0.07 + 1.3 * r;
        if (spec == EngineSpec.V12 && side[0] == BACK) {
            stub = new Stub(v(stub.at[0], stub.at[1], ROOM + 1.50), v(0, 0, 1), r);
            way = stub.way;
        }
        double[] first = add(stub.at, way, lead);
        List<double[]> path = new ArrayList<>(List.of(stub.at, first));
        if (side[0] == BACK) {
            double end = side[1] + 0.5, room = end - 0.20 - first[2];
            if (Math.hypot(first[0], first[1]) > 0.02) {
                path.add(v(first[0] * 0.80, first[1] * 0.80, first[2] + 0.30 * room));
                path.add(v(first[0] * 0.25, first[1] * 0.25, first[2] + 0.78 * room));
            }
            path.add(v(0, 0, end - 0.10));
            path.add(v(0, 0, end + 0.05));
        } else {
            double to = angle(side[0]), out = Math.hypot(first[0], first[1]), from = out < 0.05 ? to : Math.atan2(first[1], first[0]);
            double round = turn(from, to), z = first[2];
            double clear = Math.min(0.90, halfWidth * Math.abs(Math.cos(to)) + halfHeight * Math.abs(Math.sin(to)) + r + 0.03);
            double near = Math.max(out, Math.min(clear, 0.62));
            if (Math.abs(round) > 0.9) {
                // a long way round, behind the engine
                int steps = (int) Math.ceil(Math.abs(round) / 0.6);
                for (int i = 1; i < steps; i++) {
                    path.add(polar(near + (Math.max(near, 0.74) - near) * i * i / (steps * steps), from + round * i / steps, z + 0.02));
                }
            }
            if (z > 1.35) {
                // back along the side of a long engine
                path.add(polar(clear, to, z - 0.02));
                path.add(polar(clear, to, z - 0.28));
                path.add(polar(clear, to, 1.02));
                path.add(polar(0.5 * (clear + 1), to, 0.76));
            } else if (z > 0.62) {
                path.add(polar(Math.max(near + 0.08, 0.72), to - round * 0.12, z + 0.01));
                path.add(polar(0.95, to, 0.5 + 0.62 * (z - 0.5)));
            }
            path.add(polar(1.0, to, 0.5));
        }
        tube(smooth(path), r, 1);
        // the clamp that holds it on the stub
        tube(List.of(add(stub.at, way, 0.004), add(stub.at, way, 0.004 + 0.030)), r * 1.16 + 0.004, 1.45);
        lid(add(stub.at, way, 0.004), scale(way, -1), r * 1.16 + 0.004, 1.2);
        lid(add(stub.at, way, 0.034), way, r * 1.16 + 0.004, 1.2);
    }

    /** A curve through all the points. */
    private static List<double[]> smooth(List<double[]> points) {
        List<double[]> out = new ArrayList<>();
        int n = points.size();
        for (int i = 0; i < n - 1; i++) {
            double[] a = points.get(Math.max(0, i - 1)), b = points.get(i), c = points.get(i + 1), d = points.get(Math.min(n - 1, i + 2));
            // centripetal: does not swing out where near points follow far ones
            double t1 = Math.sqrt(Math.max(1e-4, distance(a, b))), t2 = Math.sqrt(Math.max(1e-4, distance(b, c))), t3 = Math.sqrt(Math.max(1e-4, distance(c, d)));
            int steps = Math.max(1, (int) Math.ceil(distance(b, c) / 0.055));
            for (int k = 0; k < steps; k++) {
                double t = k / (double) steps;
                double[] p = new double[3];
                for (int q = 0; q < 3; q++) {
                    double m1 = i == 0 ? c[q] - b[q] : t2 * ((b[q] - a[q]) / t1 - (c[q] - a[q]) / (t1 + t2) + (c[q] - b[q]) / t2);
                    double m2 = i == n - 2 ? c[q] - b[q] : t2 * ((c[q] - b[q]) / t2 - (d[q] - b[q]) / (t2 + t3) + (d[q] - c[q]) / t3);
                    p[q] = (2 * t * t * t - 3 * t * t + 1) * b[q] + (t * t * t - 2 * t * t + t) * m1 + (3 * t * t - 2 * t * t * t) * c[q] + (t * t * t - t * t) * m2;
                }
                out.add(p);
            }
        }
        out.add(points.get(n - 1));
        return out;
    }

    // ------------------------------------------------------------------ faces

    private void tube(List<double[]> path, double r, double shade) {
        int n = path.size();
        double[][][] ring = new double[n][SEGMENTS + 1][], normal = new double[n][SEGMENTS + 1][];
        double[] x = null;
        for (int i = 0; i < n; i++) {
            double[] way = unit(sub(path.get(Math.min(n - 1, i + 1)), path.get(Math.max(0, i - 1))));
            x = x == null ? unit(cross(Math.abs(way[1]) < 0.9 ? v(0, 1, 0) : v(1, 0, 0), way)) : unit(add(x, way, -dot(x, way)));
            double[] y = cross(way, x);
            for (int k = 0; k <= SEGMENTS; k++) {
                double a = 2 * Math.PI * k / SEGMENTS;
                normal[i][k] = add(scale(x, Math.cos(a)), y, Math.sin(a));
                ring[i][k] = add(path.get(i), normal[i][k], r);
            }
        }
        double around = Math.min(1, 2 * Math.PI * r / PICTURE), at = 0;
        for (int i = 0; i < n - 1; i++) {
            double v0 = there(at);
            at += distance(path.get(i), path.get(i + 1)) / PICTURE;
            double v1 = there(at);
            for (int k = 0; k < SEGMENTS; k++) {
                double u0 = around * k / SEGMENTS, u1 = around * (k + 1) / SEGMENTS;
                corner(ring[i][k], normal[i][k], u0, v0);
                corner(ring[i][k + 1], normal[i][k + 1], u1, v0);
                corner(ring[i + 1][k + 1], normal[i + 1][k + 1], u1, v1);
                corner(ring[i + 1][k], normal[i + 1][k], u0, v1);
                shades.add((float) shade);
            }
        }
    }

    /** The picture runs there and back again along a pipe. */
    private static double there(double x) {
        double f = x % 2;
        return f < 1 ? f : 2 - f;
    }

    private void ring(double z, double radius, double r) {
        List<double[]> path = new ArrayList<>();
        for (int i = 0; i <= 36; i++) {
            path.add(polar(radius, 2 * Math.PI * i / 36, z));
        }
        tube(path, r, 1);
    }

    private void ball(double[] at, double r) {
        for (int half = -1; half <= 1; half += 2) {
            lid(add(at, v(0, 0, half), 0.6 * r), v(0, 0, half), r * 0.8, 1);
            tube(List.of(at, add(at, v(0, 0, half), 0.35 * r)), r * 0.95, 1);
        }
    }

    /** From one radius to another round the shaft. */
    private void cone(double z0, double r0, double z1, double r1) {
        for (int k = 0; k < 24; k++) {
            double a = 2 * Math.PI * k / 24, b = 2 * Math.PI * (k + 1) / 24, lean = (r0 - r1) / (z1 - z0);
            double[] na = unit(v(Math.cos(a), Math.sin(a), lean)), nb = unit(v(Math.cos(b), Math.sin(b), lean));
            corner(polar(r0, a, z0), na, there(a / 2), 0);
            corner(polar(r0, b, z0), nb, there(b / 2), 0);
            corner(polar(r1, b, z1), nb, there(b / 2), (z1 - z0) / PICTURE);
            corner(polar(r1, a, z1), na, there(a / 2), (z1 - z0) / PICTURE);
            shades.add(1f);
        }
    }

    private void lid(double[] at, double[] way, double r, double shade) {
        double[] x = unit(cross(Math.abs(way[1]) < 0.9 ? v(0, 1, 0) : v(1, 0, 0), way)), y = cross(way, x);
        for (int k = 0; k < SEGMENTS; k += 2) {
            corner(at, way, 0.2, 0.2);
            for (int j = 0; j <= 2; j++) {
                double a = 2 * Math.PI * (k + j) / SEGMENTS;
                corner(add(add(at, x, r * Math.cos(a)), y, r * Math.sin(a)), way, 0.2 + 0.1 * Math.cos(a), 0.2 + 0.1 * Math.sin(a));
            }
            shades.add((float) shade);
        }
    }

    private void corner(double[] p, double[] n, double u, double v) {
        corners.add(new double[]{p[0] + 0.5, p[1] + 0.5, p[2], n[0], n[1], n[2], u, v});
    }

    // ------------------------------------------------------------------ vectors

    private static double[] v(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    private static double[] polar(double r, double a, double z) {
        return new double[]{r * Math.cos(a), r * Math.sin(a), z};
    }

    private static double[] add(double[] a, double[] b, double times) {
        return new double[]{a[0] + b[0] * times, a[1] + b[1] * times, a[2] + b[2] * times};
    }

    private static double[] sub(double[] a, double[] b) {
        return add(a, b, -1);
    }

    private static double[] scale(double[] a, double by) {
        return new double[]{a[0] * by, a[1] * by, a[2] * by};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double distance(double[] a, double[] b) {
        return Math.sqrt(Math.max(0, dot(sub(a, b), sub(a, b))));
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double[] unit(double[] a) {
        return scale(a, 1 / Math.max(1e-9, Math.sqrt(dot(a, a))));
    }
}
