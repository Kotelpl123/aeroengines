import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The mesh builder with the shapes engines are made of. The shaft runs along Z, the front is towards -Z. */
class EngineBuilder extends Kit.B {
    /** Puts the shaft in the middle of the block; z = 0 stays on the block's front face. */
    static EngineBuilder onAxis() {
        EngineBuilder b = new EngineBuilder();
        b.translate(0.5, 0.5, 0);
        return b;
    }

    /** How far back an engine stands that turns a shaft: that much of a Create shaft is seen in front of it. See HeaderShape. */
    static final double ROOM = 3 / 16.0;

    /**
     * Engines that would end in a block further back than they did without the shaft are a little shorter than the real ones,
     * most of it in what is bolted on behind. For each: a place along the engine and where it goes, then another.
     */
    private static final Map<String, double[]> SHORTER = Map.of(
        "inline_engine", new double[]{0, 0, 0.93, 0.856, 1.23, 1.042},
        "radial_engine", new double[]{0.84, 0.84, 1.20, 1.012},
        "rotary_engine", new double[]{0.52, 0.52, 0.93, 0.790},
        "v12_engine", new double[]{0, 0, 2.22, 2.032},
        "turboshaft_engine", new double[]{0, 0, 1.17, 0.982});

    /** The same for an engine that turns a shaft; its own front end is at z = 0, and the shaft before it. */
    static EngineBuilder onShaft(String id) {
        EngineBuilder b = onAxis();
        b.translate(0, 0, ROOM);
        double[] shorter = SHORTER.get(id);
        if (shorter != null) {
            b.along = shorter.clone();
            for (int i = 0; i < shorter.length; i++) {
                b.along[i] += ROOM;
            }
        }
        return b;
    }

    static double[] v(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    /** What is drawn from here on belongs to this part of the engine: the assembly bench shows it part by part. */
    void part(String name) {
        mesh.part = name;
    }

    /** One of several alike, such as a cylinder. */
    void part(String name, int index) {
        mesh.part = name + "#" + index;
    }

    /** From here on each blade of a row is a part of its own; null for whole rows again. */
    void each(String blade) {
        eachBlade = blade;
    }

    private String eachBlade;

    /** Local Z then points along 'dir' from 'origin'; local X stays as close as it can to 'xHint'. */
    void aim(double[] origin, double[] dir, double[] xHint) {
        double[] z = Kit.norm(dir);
        double[] x = Kit.norm(Kit.sub(xHint, Kit.scale(z, Kit.dot(xHint, z))));
        translate(origin[0], origin[1], origin[2]);
        basis(x, Kit.cross(z, x), z);
    }

    /** A tube bent smoothly round its corner points. An open one shows a dark bore at its end. */
    void pipe(double r, int seg, boolean open, double[]... corners) {
        List<double[]> path = split(rounded(corners, 3.2 * r), 0.8 * size);
        int n = path.size();
        double[][] dir = new double[n][];
        for (int i = 0; i < n; i++) {
            double[] before = i > 0 ? Kit.norm(Kit.sub(path.get(i), path.get(i - 1))) : null;
            double[] after = i < n - 1 ? Kit.norm(Kit.sub(path.get(i + 1), path.get(i))) : null;
            dir[i] = before == null ? after : after == null ? before : Kit.norm(Kit.add(before, after));
        }
        double[] x = Kit.norm(Kit.cross(Math.abs(dir[0][1]) < 0.9 ? v(0, 1, 0) : v(1, 0, 0), dir[0]));
        double[][][] ring = new double[n][seg + 1][], normal = new double[n][seg + 1][];
        for (int i = 0; i < n; i++) {
            x = Kit.norm(Kit.sub(x, Kit.scale(dir[i], Kit.dot(x, dir[i]))));
            double[] y = Kit.cross(dir[i], x);
            for (int k = 0; k <= seg; k++) {
                double a = 2 * Math.PI * k / seg;
                normal[i][k] = Kit.add(Kit.scale(x, Math.cos(a)), Kit.scale(y, Math.sin(a)));
                ring[i][k] = Kit.add(path.get(i), Kit.scale(normal[i][k], r));
            }
        }
        double around = Math.min(1, 2 * Math.PI * r / size), u0 = offset(around), at = random.nextDouble();
        for (int i = 0; i < n - 1; i++) {
            // the texture runs on along the pipe, forwards and back again
            double v0 = backAndForth(at);
            at += Kit.len(Kit.sub(path.get(i + 1), path.get(i))) / size;
            double v1 = backAndForth(at);
            for (int k = 0; k < seg; k++) {
                double ua = u0 + around * k / seg, ub = u0 + around * (k + 1) / seg;
                poly(new double[][]{ring[i][k], ring[i][k + 1], ring[i + 1][k + 1], ring[i + 1][k]},
                    new double[][]{{ua, v0}, {ub, v0}, {ub, v1}, {ua, v1}},
                    new double[][]{normal[i][k], normal[i][k + 1], normal[i + 1][k + 1], normal[i + 1][k]},
                    Kit.add(normal[i][k], normal[i][k + 1]));
            }
        }
        if (open) {
            push();
            aim(path.get(n - 1), dir[n - 1], x);
            lathe(new double[][]{{0, r}, {0, 0.84 * r}}, seg, false, false, false, 0);
            String keep = mat;
            mat = "bore";
            lathe(new double[][]{{0, 0.84 * r}, {-1.2 * r, 0.8 * r}, {-1.2 * r, 0}}, seg, false, false, false, 0);
            mat = keep;
            pop();
        }
    }

    /** A rounded end for a pipe that is closed; 'dir' points out of the pipe. */
    void plug(double r, int seg, double[] at, double[] dir) {
        push();
        aim(at, dir, Math.abs(Kit.norm(dir)[0]) < 0.9 ? v(1, 0, 0) : v(0, 1, 0));
        lathe(new double[][]{{-0.02 * r, r}, {0.32 * r, 0.72 * r}, {0.42 * r, 0}}, seg, false, false, false, 0);
        pop();
    }

    private static double backAndForth(double x) {
        double f = x % 2;
        return f < 1 ? f : 2 - f;
    }

    private static List<double[]> split(List<double[]> path, double longest) {
        List<double[]> out = new ArrayList<>();
        out.add(path.get(0));
        for (int i = 1; i < path.size(); i++) {
            double[] a = path.get(i - 1), b = path.get(i);
            int parts = Math.max(1, (int) Math.ceil(Kit.len(Kit.sub(b, a)) / longest));
            for (int k = 1; k <= parts; k++) {
                out.add(Kit.add(a, Kit.scale(Kit.sub(b, a), k / (double) parts)));
            }
        }
        return out;
    }

    private static List<double[]> rounded(double[][] c, double bend) {
        List<double[]> out = new ArrayList<>();
        out.add(c[0]);
        for (int i = 1; i < c.length - 1; i++) {
            double[] a = Kit.sub(c[i - 1], c[i]), b = Kit.sub(c[i + 1], c[i]);
            double d = Math.min(bend, 0.48 * Math.min(Kit.len(a), Kit.len(b)));
            double[] from = Kit.add(c[i], Kit.scale(Kit.norm(a), d)), to = Kit.add(c[i], Kit.scale(Kit.norm(b), d));
            int steps = 3;
            for (int k = 0; k <= steps; k++) {
                double t = k / (double) steps;
                out.add(Kit.add(Kit.scale(from, (1 - t) * (1 - t)), Kit.add(Kit.scale(c[i], 2 * t * (1 - t)), Kit.scale(to, t * t))));
            }
        }
        out.add(c[c.length - 1]);
        return out;
    }

    /** A ring of round tube round the shaft. */
    void torus(double z, double radius, double r, int seg, int sides) {
        double[][] p = new double[sides + 1][];
        for (int i = 0; i <= sides; i++) {
            double a = 2 * Math.PI * i / sides;
            p[i] = new double[]{z - r * Math.cos(a), radius + r * Math.sin(a)};
        }
        lathe(p, seg, false, false, false, 0);
    }

    /** Solid of revolution, both ends closed. Points are {z, r}. */
    void turned(int seg, double... zr) {
        lathe(pairs(zr), seg, true, true, false, 0);
    }

    /** Surface of revolution, open at both ends; stretches where z falls face inwards. */
    void shell(int seg, double... zr) {
        lathe(pairs(zr), seg, false, false, false, 0);
    }

    /** Like {@link #shell}, with one texture wrapped once round and once along the whole profile. */
    void wrapped(int seg, double... zr) {
        double[][] p = pairs(zr);
        double total = 0;
        for (int i = 1; i < p.length; i++) {
            total += Math.hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]);
        }
        lathe(p, seg, false, false, true, total);
    }

    private static double[][] pairs(double... zr) {
        double[][] p = new double[zr.length / 2][];
        for (int i = 0; i < p.length; i++) {
            p[i] = new double[]{zr[2 * i], zr[2 * i + 1]};
        }
        return p;
    }

    /** A joint between two casings: a raised ring with bolt heads on its rear (or front) face. */
    void flange(double z, double r, double width, int bolts) {
        shell(28, z, r - 0.03, z, r, z + width, r, z + width, r - 0.03);
        bolts(z + width, r - 0.011, bolts, 0.0065, 0.008);
    }

    private static double clamp(double x, double by) {
        return Math.max(-by, Math.min(by, x));
    }

    /** Bolt heads evenly along an outline, on a face at z; a negative height puts them on a face that looks forward. */
    void studs(double[][] outline, int count, double z, double r, double height) {
        double[] at = new double[outline.length + 1];
        for (int i = 0; i < outline.length; i++) {
            double[] a = outline[i], c = outline[(i + 1) % outline.length];
            at[i + 1] = at[i] + Math.hypot(c[0] - a[0], c[1] - a[1]);
        }
        String keep = mat;
        mat = "steel";
        for (int k = 0, i = 0; k < count; k++) {
            double want = at[outline.length] * (k + 0.5) / count;
            while (at[i + 1] < want) {
                i++;
            }
            double t = (want - at[i]) / (at[i + 1] - at[i]);
            double[] a = outline[i], c = outline[(i + 1) % outline.length];
            double x = a[0] + (c[0] - a[0]) * t, y = a[1] + (c[1] - a[1]) * t;
            rod(v(x, y, Math.min(z, z + height)), v(x, y, Math.max(z, z + height)), r, 6, true);
        }
        mat = keep;
    }

    /** A rubber hose that joins two pipes, with a clamp on each end. */
    void joint(double[] from, double[] to, double r) {
        String keep = mat;
        double[] way = Kit.norm(Kit.sub(to, from));
        double length = Kit.len(Kit.sub(to, from));
        mat = "rubber";
        rod(from, to, 1.16 * r, 12, true);
        mat = "steel_light";
        for (double t : new double[]{0.16, 0.84}) {
            double[] c = Kit.add(from, Kit.scale(way, t * length));
            rod(Kit.add(c, Kit.scale(way, -0.12 * r - 0.003)), Kit.add(c, Kit.scale(way, 0.12 * r + 0.003)), 1.27 * r, 12, true);
        }
        mat = keep;
    }

    /** Bolt heads round the shaft on a face at z; a negative height puts them on a face that looks forward. */
    void bolts(double z, double radius, int count, double r, double height) {
        String keep = mat;
        mat = "steel";
        for (int i = 0; i < count; i++) {
            double a = 2 * Math.PI * (i + 0.5) / count;
            push();
            translate(radius * Math.cos(a), radius * Math.sin(a), 0);
            if (height > 0) {
                lathe(new double[][]{{z, r}, {z + height, r}}, 5, false, true, false, 0);
            } else {
                lathe(new double[][]{{z + height, r}, {z, r}}, 5, true, false, false, 0);
            }
            pop();
        }
        mat = keep;
    }

    /** Cooling fins on a cylinder standing along local Z. */
    void fins(double z0, double z1, int count, double core, double rim, int seg) {
        double pitch = (z1 - z0) / count;
        List<double[]> p = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double z = z0 + i * pitch;
            p.add(new double[]{z, core});
            p.add(new double[]{z + pitch * 0.38, core});
            p.add(new double[]{z + pitch * 0.38, rim});
            p.add(new double[]{z + pitch * 0.92, rim});
            p.add(new double[]{z + pitch * 0.92, core});
        }
        lathe(p.toArray(new double[0][]), seg, false, true, false, 0);
    }

    /**
     * A row of blades or vanes. Angles are between the chord and the shaft [degrees]; the sign says which way the row
     * would turn.
     */
    void blades(int count, double z, double hub, double tip, double chordHub, double chordTip, double angleHub, double angleTip,
                double thickness, int spans) {
        for (int i = 0; i < count; i++) {
            if (eachBlade != null) {
                part(eachBlade, i);
            }
            push();
            rotateZ(360.0 * i / count);
            double[][][] s = new double[spans + 1][][];
            for (int k = 0; k <= spans; k++) {
                double t = k / (double) spans;
                double radius = hub + (tip - hub) * t, chord = chordHub + (chordTip - chordHub) * t;
                double angle = Math.toRadians(angleHub + (angleTip - angleHub) * t);
                double half = thickness * (1 - 0.55 * t) / 2, camber = 0.05 * chord * Math.signum(angleHub + angleTip);
                double c = Math.cos(angle), n = Math.sin(angle);
                double[][] flat = {{-chord / 2, 0}, {-0.05 * chord, camber + half}, {chord / 2, 0}, {-0.05 * chord, camber - half}};
                s[k] = new double[4][];
                for (int q = 0; q < 4; q++) {
                    double along = flat[q][0] * c - flat[q][1] * n, side = flat[q][0] * n + flat[q][1] * c;
                    s[k][q] = v(Math.sqrt(Math.max(0, radius * radius - side * side)), side, z + along);
                }
            }
            for (int k = 0; k < spans; k++) {
                double[] centre = v(0, 0, 0);
                for (int q = 0; q < 4; q++) {
                    centre = Kit.add(centre, Kit.scale(Kit.add(s[k][q], s[k + 1][q]), 0.125));
                }
                for (int q = 0; q < 4; q++) {
                    int w = (q + 1) % 4;
                    double[][] p = {s[k][q], s[k][w], s[k + 1][w], s[k + 1][q]};
                    double[] normal = Kit.norm(Kit.cross(Kit.sub(p[2], p[0]), Kit.sub(p[3], p[1])));
                    if (Kit.dot(normal, Kit.sub(Kit.scale(Kit.add(p[0], p[2]), 0.5), centre)) < 0) {
                        normal = Kit.scale(normal, -1);
                    }
                    double u0 = q == 0 || q == 3 ? 0 : 0.45, u1 = q == 0 || q == 3 ? 0.45 : 1;
                    if (q >= 2) {
                        double t = u0;
                        u0 = u1;
                        u1 = t;
                    }
                    double v0 = 1 - k / (double) spans, v1 = 1 - (k + 1) / (double) spans;
                    poly(p, new double[][]{{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}}, new double[][]{normal, normal, normal, normal}, normal);
                }
            }
            pop();
        }
    }

    /** Pushes the frame round the shaft: local X then points outwards at this angle. */
    void around(double degrees) {
        push();
        rotateZ(degrees);
    }

    /** A box whose corners along Z are rounded. */
    void casting(double x, double y, double w, double h, double corner, double z0, double z1) {
        double[][] s = roundedRect(x, y, w, h, corner);
        loft(new double[][][]{s, s}, new double[]{z0, z1}, true, true);
    }

    /** Outline of two circles one above the other with straight sides between them. */
    static double[][] pill(double y0, double r0, double y1, double r1) {
        int n = 9;
        double[][] p = new double[2 * n][];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * i / (n - 1);
            p[i] = new double[]{r1 * Math.cos(a), y1 + r1 * Math.sin(a)};
            p[n + i] = new double[]{-r0 * Math.cos(a), y0 - r0 * Math.sin(a)};
        }
        return p;
    }

    /** The open end of a duct that a tank is bolted to, facing forward: a ring and darkness behind it. */
    void inlet(double z, double r, double hole, int seg) {
        String keep = mat;
        shell(seg, z, hole, z, r);
        mat("bore", size);
        shell(seg, z + 1.2 * hole, 0, z + 1.2 * hole, hole, z, hole);
        mat(keep, size);
    }

    /** What a Create shaft, four pixels square, is clamped in: a brass socket on a flange bolted to the engine's own shaft. */
    void outputFlange(double neck, double depth) {
        double hole = 2.02 / 16, wall = 0.152, front = -0.056, floor = -0.012, edge = 0.006;
        mat("brass", 0.3);
        double[][] outside = roundedRect(0, 0, 2 * wall, 2 * wall, 0.052), lip = roundedRect(0, 0, 2 * (wall - edge), 2 * (wall - edge), 0.048);
        loft(new double[][][]{lip, outside, outside}, new double[]{front, front + edge, floor}, false, true);
        for (int i = 0; i < lip.length; i++) {
            double[] a = lip[i], c = lip[(i + 1) % lip.length];
            double[][] p = {v(a[0], a[1], front), v(c[0], c[1], front), v(clamp(c[0], hole), clamp(c[1], hole), front), v(clamp(a[0], hole), clamp(a[1], hole), front)};
            double[][] t = new double[4][], n = new double[4][];
            for (int k = 0; k < 4; k++) {
                t[k] = new double[]{0.5 + p[k][0] / 0.4, 0.5 + p[k][1] / 0.4};
                n[k] = v(0, 0, -1);
            }
            poly(p, t, n, v(0, 0, -1));
        }
        for (int i = 0; i < 4; i++) {
            around(90 * i);
            poly(new double[][]{v(hole, -hole, front), v(hole, hole, front), v(hole, hole, floor), v(hole, -hole, floor)}, new double[][]{{0, 0}, {0.8, 0}, {0.8, 0.15}, {0, 0.15}},
                new double[][]{v(-1, 0, 0), v(-1, 0, 0), v(-1, 0, 0), v(-1, 0, 0)}, v(-1, 0, 0));
            pop();
        }
        mat("bore", 0.2);
        box(-hole, -hole, floor - 0.002, hole, hole, floor);
        // a set screw in each of its walls
        for (int i = 0; i < 4; i++) {
            around(90 * i);
            mat("steel", 0.1);
            rod(v(wall - 0.004, 0, 0.5 * (front + floor)), v(wall + 0.009, 0, 0.5 * (front + floor)), 0.011, 6, true);
            pop();
        }
        mat("steel_light", 0.3);
        shell(28, floor, 0, floor, 0.158, -0.006, 0.165, 0.010, 0.165, 0.016, 0.156, 0.016, neck, depth, neck);
        bolts(0.016, 0.132, 8, 0.011, 0.012);
    }

    /** Round electric or hydraulic unit along Z with a cooling fan end and a terminal. */
    void unit(double x, double y, double z0, double z1, double r, String body) {
        push();
        translate(x, y, 0);
        mat(body, 0.3);
        turned(14, z0, r * 0.8, z0 + r * 0.2, r, z1 - r * 0.3, r, z1, r * 0.7);
        mat("steel", 0.2);
        shell(14, z0 + (z1 - z0) * 0.32, r, z0 + (z1 - z0) * 0.32, r * 1.06, z0 + (z1 - z0) * 0.4, r * 1.06, z0 + (z1 - z0) * 0.4, r);
        pop();
    }

    /** Outline between an ellipse (power 2) and a rectangle (a high power), always with the same number of points. */
    static double[][] oval(double cy, double halfWidth, double halfHeight, double power, int points) {
        double[][] p = new double[points][];
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * (i + 0.5) / points, c = Math.cos(a), s = Math.sin(a);
            p[i] = new double[]{halfWidth * Math.signum(c) * Math.pow(Math.abs(c), 2 / power),
                cy + halfHeight * Math.signum(s) * Math.pow(Math.abs(s), 2 / power)};
        }
        return p;
    }

    /** The inside of a duct with outlines of the same number of points, seen from its middle. */
    void duct(double[][][] sections, double[] zs) {
        int n = sections[0].length;
        double long_ = 0;
        for (int s = 0; s < sections.length - 1; s++) {
            double v0 = Math.min(1, long_ / size), v1 = Math.min(1, (long_ + Math.abs(zs[s + 1] - zs[s])) / size);
            long_ += Math.abs(zs[s + 1] - zs[s]);
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                double[] a = v(sections[s][i][0], sections[s][i][1], zs[s]), b = v(sections[s][j][0], sections[s][j][1], zs[s]);
                double[] c = v(sections[s + 1][j][0], sections[s + 1][j][1], zs[s + 1]), d = v(sections[s + 1][i][0], sections[s + 1][i][1], zs[s + 1]);
                double[] normal = Kit.norm(Kit.cross(Kit.sub(c, a), Kit.sub(d, b)));
                if (Kit.dot(normal, v(-(a[0] + b[0]) / 2, -(a[1] + b[1]) / 2, 0)) < 0) {
                    normal = Kit.scale(normal, -1);
                }
                double u0 = i / (double) n, u1 = (i + 1) / (double) n;
                poly(new double[][]{a, b, c, d}, new double[][]{{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}},
                    new double[][]{normal, normal, normal, normal}, normal);
            }
        }
    }

    void plate(double x, double y, double z0, double z1, double height, int side) {
        mat("data_plate", 0.1);
        box(x - 0.002, y, z0, x + 0.002, y + height, z1, "data_plate", true);
    }
}
