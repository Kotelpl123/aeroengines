import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/**
 * Mesh kit shared with Aero Arms (same author): vectors, a mesh that is written as OBJ, a builder of simple solids,
 * baked ambient occlusion and a small software renderer for looking at the result without the game.
 */
class Kit {
    static final Map<String, BufferedImage> TEXTURES = new LinkedHashMap<>();

    static double[] sub(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    static double[] add(double[] a, double[] b) {
        return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    static double[] scale(double[] a, double s) {
        return new double[]{a[0] * s, a[1] * s, a[2] * s};
    }

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    static double len(double[] a) {
        return Math.sqrt(dot(a, a));
    }

    static double[] norm(double[] a) {
        double l = len(a);
        return l < 1e-12 ? new double[]{0, 1, 0} : scale(a, 1.0 / l);
    }

    static double[] ident() {
        return new double[]{1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
    }

    static double[] mul(double[] a, double[] b) {
        double[] r = new double[16];
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                double s = 0;
                for (int k = 0; k < 4; k++) {
                    s += a[i * 4 + k] * b[k * 4 + j];
                }
                r[i * 4 + j] = s;
            }
        }
        return r;
    }

    static final class Mesh {
        final List<double[]> pos = new ArrayList<>();
        final List<double[]> uv = new ArrayList<>();
        final List<double[]> nrm = new ArrayList<>();
        private final Map<String, Integer> posIdx = new HashMap<>();
        private final Map<String, Integer> uvIdx = new HashMap<>();
        private final Map<String, Integer> nrmIdx = new HashMap<>();
        final Map<String, List<int[][]>> faces = new LinkedHashMap<>();

        private static int index(List<double[]> list, Map<String, Integer> map, double[] value, double q) {
            StringBuilder key = new StringBuilder();
            for (double d : value) {
                key.append(Math.round(d * q)).append(',');
            }
            return map.computeIfAbsent(key.toString(), k -> {
                list.add(value.clone());
                return list.size();
            });
        }

        /** Baked ambient occlusion, one grey level per face corner (written as NeoForge "vc" vertex colours). */
        final List<double[]> col = new ArrayList<>();
        private final Map<String, Integer> colIdx = new HashMap<>();

        /** The part that new faces belong to, and the part of each face there is. */
        String part = "";
        final Map<int[][], String> partOf = new IdentityHashMap<>();

        void add(String mat, double[][] p, double[][] t, double[][] n) {
            addColored(mat, p, t, n, null);
        }

        void addColored(String mat, double[][] p, double[][] t, double[][] n, double[] shade) {
            int[][] f = new int[p.length][];
            for (int i = 0; i < p.length; i++) {
                f[i] = new int[]{index(pos, posIdx, p[i], 1e6), index(uv, uvIdx, t[i], 1e5), index(nrm, nrmIdx, n[i], 1e4),
                        shade == null ? 0 : colorIndex(shade[i])};
            }
            faces.computeIfAbsent(mat, k -> new ArrayList<>()).add(f);
            partOf.put(f, part);
        }

        /** The faces of each part, by material, in the order in which {@link #toObj} writes them. */
        Map<String, Map<String, List<int[][]>>> parts() {
            Map<String, Map<String, List<int[][]>>> parts = new TreeMap<>();
            for (var e : faces.entrySet()) {
                for (int[][] f : e.getValue()) {
                    parts.computeIfAbsent(partOf.get(f), k -> new LinkedHashMap<>()).computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(f);
                }
            }
            return parts;
        }

        int colorIndex(double shade) {
            return index(col, colIdx, new double[]{shade}, 1e3);
        }

        void append(Mesh other, double dx, double dy, double dz) {
            for (var e : other.faces.entrySet()) {
                for (int[][] f : e.getValue()) {
                    part = other.partOf.get(f);
                    double[][] p = new double[f.length][];
                    double[][] t = new double[f.length][];
                    double[][] n = new double[f.length][];
                    double[] c = new double[f.length];
                    boolean colored = false;
                    for (int i = 0; i < f.length; i++) {
                        double[] q = other.pos.get(f[i][0] - 1);
                        p[i] = new double[]{q[0] + dx, q[1] + dy, q[2] + dz};
                        t[i] = other.uv.get(f[i][1] - 1);
                        n[i] = other.nrm.get(f[i][2] - 1);
                        c[i] = f[i][3] > 0 ? other.col.get(f[i][3] - 1)[0] : 1.0;
                        colored |= f[i][3] > 0;
                    }
                    addColored(e.getKey(), p, t, n, colored ? c : null);
                }
            }
        }

        static Mesh merge(Mesh... meshes) {
            Mesh m = new Mesh();
            for (Mesh x : meshes) {
                m.append(x, 0, 0, 0);
            }
            return m;
        }

        /** Same geometry, own vertex colours (so it can be baked against other neighbours). */
        Mesh copy() {
            return merge(this);
        }

        double[] bounds() {
            double[] b = {1e9, 1e9, 1e9, -1e9, -1e9, -1e9};
            for (double[] p : pos) {
                for (int i = 0; i < 3; i++) {
                    b[i] = Math.min(b[i], p[i]);
                    b[i + 3] = Math.max(b[i + 3], p[i]);
                }
            }
            return b;
        }

        Mesh centered() {
            double[] b = bounds();
            Mesh m = new Mesh();
            m.append(this, 0.5 - (b[0] + b[3]) / 2, 0.5 - (b[1] + b[4]) / 2, 0.5 - (b[2] + b[5]) / 2);
            return m;
        }

        int faceCount() {
            int c = 0;
            for (List<int[][]> l : faces.values()) {
                c += l.size();
            }
            return c;
        }

        String toObj(String mtl, String name) {
            StringBuilder sb = new StringBuilder(1 << 20);
            sb.append("# Aero Engines - generated by tools/ModelGen.java (1 unit = 1 block = 1 m)\n");
            sb.append("mtllib ").append(mtl).append('\n');
            sb.append("o ").append(name).append('\n');
            for (double[] p : pos) {
                sb.append(String.format(Locale.ROOT, "v %.5f %.5f %.5f%n", p[0], p[1], p[2]));
            }
            for (double[] t : uv) {
                sb.append(String.format(Locale.ROOT, "vt %.5f %.5f%n", t[0], t[1]));
            }
            for (double[] n : nrm) {
                sb.append(String.format(Locale.ROOT, "vn %.4f %.4f %.4f%n", n[0], n[1], n[2]));
            }
            boolean colored = !col.isEmpty();
            int white = colored ? colorIndex(1.0) : 0;
            for (double[] c : col) {
                sb.append(String.format(Locale.ROOT, "vc %.3f %.3f %.3f 1%n", c[0], c[0], c[0]));
            }
            parts().values().forEach(part -> part.forEach((mat, list) -> {
                sb.append("usemtl ").append(mat).append('\n');
                for (int[][] f : list) {
                    sb.append('f');
                    for (int[] v : f) {
                        sb.append(' ').append(v[0]).append('/').append(v[1]).append('/').append(v[2]);
                        if (colored) {
                            sb.append('/').append(v[3] > 0 ? v[3] : white);
                        }
                    }
                    sb.append('\n');
                }
            }));
            return sb.toString();
        }

        double shadeOf(int[] v) {
            return v[3] > 0 ? col.get(v[3] - 1)[0] : 1.0;
        }
    }

    static class B {
        final Mesh mesh = new Mesh();
        double[] m = ident();
        private final Deque<double[]> stack = new ArrayDeque<>();
        String mat = "steel";
        double size = 0.3;
        final Random random = new Random(1234);

        B mat(String material, double textureSize) {
            mat = material;
            size = textureSize;
            return this;
        }

        void push() {
            stack.push(m.clone());
        }

        void pop() {
            m = stack.pop();
        }

        void translate(double x, double y, double z) {
            m = mul(m, new double[]{1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z, 0, 0, 0, 1});
        }

        void scaleBy(double s) {
            m = mul(m, new double[]{s, 0, 0, 0, 0, s, 0, 0, 0, 0, s, 0, 0, 0, 0, 1});
        }

        void rotateX(double deg) {
            double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
            m = mul(m, new double[]{1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0, 0, 0, 0, 1});
        }

        void rotateY(double deg) {
            double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
            m = mul(m, new double[]{c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0, 0, 0, 0, 1});
        }

        void rotateZ(double deg) {
            double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
            m = mul(m, new double[]{c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1});
        }

        /** Local X, Y, Z axes become the given (orthonormal, right-handed) directions. */
        void basis(double[] x, double[] y, double[] z) {
            m = mul(m, new double[]{x[0], y[0], z[0], 0, x[1], y[1], z[1], 0, x[2], y[2], z[2], 0, 0, 0, 0, 1});
        }

        private double[] tp(double[] p) {
            return new double[]{
                    m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + m[3],
                    m[4] * p[0] + m[5] * p[1] + m[6] * p[2] + m[7],
                    m[8] * p[0] + m[9] * p[1] + m[10] * p[2] + m[11]};
        }

        private double[] tn(double[] n) {
            return norm(new double[]{
                    m[0] * n[0] + m[1] * n[1] + m[2] * n[2],
                    m[4] * n[0] + m[5] * n[1] + m[6] * n[2],
                    m[8] * n[0] + m[9] * n[1] + m[10] * n[2]});
        }

        double offset(double span) {
            return random.nextDouble() * Math.max(0, 1 - span);
        }

        /** Emits a polygon given in local space; flips the winding if needed so it faces 'outward'. */
        void poly(double[][] p, double[][] t, double[][] n, double[] outward) {
            double[] c = cross(sub(p[1], p[0]), sub(p[2], p[0]));
            if (len(c) < 1e-14 && p.length > 3) {
                c = cross(sub(p[2], p[0]), sub(p[3], p[0]));
            }
            if (dot(c, outward) < 0) {
                p = reverse(p);
                t = reverse(t);
                n = reverse(n);
            }
            double[][] wp = new double[p.length][];
            double[][] wn = new double[p.length][];
            for (int i = 0; i < p.length; i++) {
                wp[i] = tp(p[i]);
                wp[i][2] = moved(wp[i][2]);
                wn[i] = tn(n[i]);
            }
            mesh.add(mat, wp, t, wn);
        }

        /** Places along Z and where they go, in pairs: what is between two of them is stretched or pressed together. Null for none. */
        double[] along;

        private double moved(double z) {
            if (along == null || z <= along[0]) {
                return z;
            }
            for (int i = 2; i < along.length; i += 2) {
                if (z <= along[i]) {
                    return along[i - 1] + (z - along[i - 2]) * (along[i + 1] - along[i - 1]) / (along[i] - along[i - 2]);
                }
            }
            return z + along[along.length - 1] - along[along.length - 2];
        }

        private static double[][] reverse(double[][] a) {
            double[][] r = new double[a.length][];
            for (int i = 0; i < a.length; i++) {
                r[i] = a[a.length - 1 - i];
            }
            return r;
        }

        // ---------- box ----------

        void box(double x0, double y0, double z0, double x1, double y1, double z1) {
            box(x0, y0, z0, x1, y1, z1, mat, false);
        }

        /** Edge chamfer of machined and sheet-metal parts [m]; catches the light like real broken edges. */
        static final double BEVEL = 0.005;
        /** Largest quad on flat faces and lathe bands, so the baked ambient occlusion has enough vertices. */
        static final double SUB = 0.10;
        /** No face is longer than this, so that shadows can lie across it. */
        double sub = SUB;

        /** Box with chamfered edges and corners (12 edge strips, 8 corner triangles). */
        void box(double x0, double y0, double z0, double x1, double y1, double z1, String capMat, boolean fit) {
            String side = mat;
            double r = Math.min(BEVEL, 0.2 * Math.min(x1 - x0, Math.min(y1 - y0, z1 - z0)));
            if (r < 0.0006 || Math.min(x1 - x0, Math.min(y1 - y0, z1 - z0)) < 0.035) {
                r = 0; // too small to see its edges
            }
            double[] lo = {x0, y0, z0}, hi = {x1, y1, z1};
            for (int a = 0; a < 3; a++) {
                for (int s = -1; s <= 1; s += 2) {
                    int b = (a + 1) % 3, c = (a + 2) % 3;
                    double[][] p = new double[4][];
                    double[][] bc = {{lo[b] + r, lo[c] + r}, {hi[b] - r, lo[c] + r}, {hi[b] - r, hi[c] - r}, {lo[b] + r, hi[c] - r}};
                    for (int k = 0; k < 4; k++) {
                        p[k] = new double[3];
                        p[k][a] = s > 0 ? hi[a] : lo[a];
                        p[k][b] = bc[k][0];
                        p[k][c] = bc[k][1];
                    }
                    double[] n = new double[3];
                    n[a] = s;
                    face(p, n, fit, a == 1 ? capMat : side);
                }
            }
            if (r == 0) {
                return;
            }
            double k2 = Math.sqrt(0.5), k3 = Math.sqrt(1.0 / 3.0);
            for (int a = 0; a < 3; a++) {
                for (int b = a + 1; b < 3; b++) {
                    int c = 3 - a - b;
                    for (int sa = -1; sa <= 1; sa += 2) {
                        for (int sb = -1; sb <= 1; sb += 2) {
                            double ea = sa > 0 ? hi[a] : lo[a], eb = sb > 0 ? hi[b] : lo[b];
                            double[][] p = new double[4][];
                            double[] cs = {lo[c] + r, hi[c] - r, hi[c] - r, lo[c] + r};
                            for (int k = 0; k < 4; k++) {
                                p[k] = new double[3];
                                boolean onA = k < 2;
                                p[k][a] = onA ? ea : ea - sa * r;
                                p[k][b] = onA ? eb - sb * r : eb;
                                p[k][c] = cs[k];
                            }
                            double[] n = new double[3];
                            n[a] = sa * k2;
                            n[b] = sb * k2;
                            projected(p, n, side);
                        }
                    }
                }
            }
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    for (int sz = -1; sz <= 1; sz += 2) {
                        double ex = sx > 0 ? x1 : x0, ey = sy > 0 ? y1 : y0, ez = sz > 0 ? z1 : z0;
                        double[][] p = {{ex, ey - sy * r, ez - sz * r}, {ex - sx * r, ey, ez - sz * r}, {ex - sx * r, ey - sy * r, ez}};
                        projected(p, new double[]{sx * k3, sy * k3, sz * k3}, side);
                    }
                }
            }
        }

        /** Maps the texture as seen from outside the face (never mirrored), v = 0 at the top; big faces are split. */
        private void face(double[][] p, double[] n, boolean fit, String material) {
            double[] up = Math.abs(n[1]) > 0.5 ? new double[]{0, 0, -1} : new double[]{0, 1, 0};
            double[] right = cross(up, n);
            double minU = 1e9, maxU = -1e9, minV = 1e9, maxV = -1e9;
            for (double[] q : p) {
                minU = Math.min(minU, dot(q, right));
                maxU = Math.max(maxU, dot(q, right));
                minV = Math.min(minV, dot(q, up));
                maxV = Math.max(maxV, dot(q, up));
            }
            double su = fit ? 1 / Math.max(maxU - minU, 1e-9) : 1 / Math.max(maxU - minU, size);
            double sv = fit ? 1 / Math.max(maxV - minV, 1e-9) : 1 / Math.max(maxV - minV, size);
            double ou = fit ? 0 : offset((maxU - minU) * su);
            double ov = fit ? 0 : offset((maxV - minV) * sv);
            double fMinU = minU, fMaxV = maxV;
            java.util.function.Function<double[], double[]> uvOf =
                    q -> new double[]{ou + (dot(q, right) - fMinU) * su, ov + (fMaxV - dot(q, up)) * sv};
            double[] e1 = sub(p[1], p[0]), e3 = sub(p[3], p[0]);
            int nu = Math.max(1, (int) Math.ceil(len(e1) / sub - 1e-9));
            int nv = Math.max(1, (int) Math.ceil(len(e3) / sub - 1e-9));
            String keep = mat;
            mat = material;
            for (int i = 0; i < nu; i++) {
                for (int j = 0; j < nv; j++) {
                    double[][] q = {
                            add(p[0], add(scale(e1, i / (double) nu), scale(e3, j / (double) nv))),
                            add(p[0], add(scale(e1, (i + 1) / (double) nu), scale(e3, j / (double) nv))),
                            add(p[0], add(scale(e1, (i + 1) / (double) nu), scale(e3, (j + 1) / (double) nv))),
                            add(p[0], add(scale(e1, i / (double) nu), scale(e3, (j + 1) / (double) nv)))};
                    double[][] t = {uvOf.apply(q[0]), uvOf.apply(q[1]), uvOf.apply(q[2]), uvOf.apply(q[3])};
                    poly(q, t, new double[][]{n, n, n, n}, n);
                }
            }
            mat = keep;
        }

        /** A small flat polygon (chamfer strip, corner) with texture projected along its normal. */
        private void projected(double[][] p, double[] n, String material) {
            double[] up = Math.abs(n[1]) > 0.7 ? new double[]{0, 0, -1} : new double[]{0, 1, 0};
            double[] right = norm(cross(up, n));
            double[] upv = cross(n, right);
            double minU = 1e9, maxU = -1e9, minV = 1e9, maxV = -1e9;
            for (double[] q : p) {
                minU = Math.min(minU, dot(q, right));
                maxU = Math.max(maxU, dot(q, right));
                minV = Math.min(minV, dot(q, upv));
                maxV = Math.max(maxV, dot(q, upv));
            }
            double su = 1 / Math.max(maxU - minU, size), sv = 1 / Math.max(maxV - minV, size);
            double ou = offset((maxU - minU) * su), ov = offset((maxV - minV) * sv);
            double[][] t = new double[p.length][];
            double[][] nn = new double[p.length][];
            for (int k = 0; k < p.length; k++) {
                t[k] = new double[]{ou + (dot(p[k], right) - minU) * su, ov + (maxV - dot(p[k], upv)) * sv};
                nn[k] = n;
            }
            String keep = mat;
            mat = material;
            poly(p, t, nn, n);
            mat = keep;
        }

        // ---------- surfaces of revolution around local Z ----------

        void cylinder(double r, double z0, double z1, int seg, boolean capStart, boolean capEnd) {
            lathe(new double[][]{{z0, r}, {z1, r}}, seg, capStart, capEnd, false, 0);
        }

        /** Hollow tube with both ring faces. */
        void tube(double rOut, double rIn, double z0, double z1, int seg) {
            lathe(new double[][]{{z0, rIn}, {z0, rOut}, {z1, rOut}, {z1, rIn}, {z0, rIn}}, seg, false, false, false, 0);
        }

        /**
         * Surface of revolution of profile points {z, r}. Bands where z decreases face inwards (bores).
         * fitU maps one texture once around; vTotal > 0 maps v = arc length / vTotal.
         */
        void lathe(double[][] prof, int seg, boolean capStart, boolean capEnd, boolean fitU, double vTotal) {
            prof = densify(prof);
            int bands = prof.length - 1;
            double[][] bn = new double[bands][];
            double[] arc = new double[prof.length];
            double rMax = 0;
            for (int b = 0; b < bands; b++) {
                double dz = prof[b + 1][0] - prof[b][0];
                double dr = prof[b + 1][1] - prof[b][1];
                double l = Math.hypot(dz, dr);
                bn[b] = l < 1e-12 ? new double[]{1, 0} : new double[]{dz / l, -dr / l};
                arc[b + 1] = arc[b] + l;
            }
            for (double[] q : prof) {
                rMax = Math.max(rMax, q[1]);
            }
            double total = arc[bands];
            double uSpan = fitU ? 1 : Math.min(1, 2 * Math.PI * rMax / size);
            double vScale = vTotal > 0 ? 1 / vTotal : 1 / Math.max(total, size);
            double ou = fitU ? 0 : offset(uSpan);
            double ov = vTotal > 0 ? 0 : offset(total * vScale);
            for (int b = 0; b < bands; b++) {
                double z0 = prof[b][0], r0 = prof[b][1], z1 = prof[b + 1][0], r1 = prof[b + 1][1];
                if (r0 < 1e-9 && r1 < 1e-9) {
                    continue;
                }
                double[] n0 = ringNormal(bn, b, true);
                double[] n1 = ringNormal(bn, b, false);
                double v0 = ov + arc[b] * vScale, v1 = ov + arc[b + 1] * vScale;
                for (int i = 0; i < seg; i++) {
                    double a0 = 2 * Math.PI * i / seg, a1 = 2 * Math.PI * (i + 1) / seg, am = (a0 + a1) / 2;
                    double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);
                    double u0 = ou + uSpan * i / seg, u1 = ou + uSpan * (i + 1) / seg;
                    double[] out = {bn[b][0] * Math.cos(am), bn[b][0] * Math.sin(am), bn[b][1]};
                    double[] pa = {r0 * c0, r0 * s0, z0}, pb = {r0 * c1, r0 * s1, z0};
                    double[] pc = {r1 * c1, r1 * s1, z1}, pd = {r1 * c0, r1 * s0, z1};
                    double[] na = {n0[0] * c0, n0[0] * s0, n0[1]}, nb = {n0[0] * c1, n0[0] * s1, n0[1]};
                    double[] nc = {n1[0] * c1, n1[0] * s1, n1[1]}, nd = {n1[0] * c0, n1[0] * s0, n1[1]};
                    if (r0 < 1e-9) {
                        poly(new double[][]{pa, pc, pd}, new double[][]{{(u0 + u1) / 2, v0}, {u1, v1}, {u0, v1}},
                                new double[][]{{0, 0, n0[1] >= 0 ? 1 : -1}, nc, nd}, out);
                    } else if (r1 < 1e-9) {
                        poly(new double[][]{pa, pb, pc}, new double[][]{{u0, v0}, {u1, v0}, {(u0 + u1) / 2, v1}},
                                new double[][]{na, nb, {0, 0, n1[1] >= 0 ? 1 : -1}}, out);
                    } else {
                        poly(new double[][]{pa, pb, pc, pd}, new double[][]{{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}},
                                new double[][]{na, nb, nc, nd}, out);
                    }
                }
            }
            if (capStart && prof[0][1] > 1e-9) {
                disc(prof[0][0], prof[0][1], seg, -1);
            }
            if (capEnd && prof[bands][1] > 1e-9) {
                disc(prof[bands][0], prof[bands][1], seg, 1);
            }
        }

        /** Splits long profile bands so big surfaces get enough vertices for the baked shading. */
        private double[][] densify(double[][] prof) {
            List<double[]> out = new ArrayList<>();
            out.add(prof[0]);
            for (int i = 0; i < prof.length - 1; i++) {
                double[] a = prof[i], b = prof[i + 1];
                double l = Math.hypot(b[0] - a[0], b[1] - a[1]);
                int k = Math.max(1, (int) Math.ceil(l / sub - 1e-9));
                for (int j = 1; j < k; j++) {
                    double t = j / (double) k;
                    out.add(new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t});
                }
                out.add(b);
            }
            return out.toArray(new double[0][]);
        }

        private static double[] ringNormal(double[][] bn, int b, boolean start) {
            int other = start ? b - 1 : b + 1;
            if (other < 0 || other >= bn.length) {
                return bn[b];
            }
            double d = bn[b][0] * bn[other][0] + bn[b][1] * bn[other][1];
            if (d < Math.cos(Math.toRadians(32))) {
                return bn[b];
            }
            double x = bn[b][0] + bn[other][0], y = bn[b][1] + bn[other][1];
            double l = Math.hypot(x, y);
            return new double[]{x / l, y / l};
        }

        private void disc(double z, double r, int seg, int dir) {
            double[] n = {0, 0, dir};
            double span = Math.min(1, 2 * r / size);
            double ou = offset(span), ov = offset(span);
            for (int i = 0; i < seg; i++) {
                double a0 = 2 * Math.PI * i / seg, a1 = 2 * Math.PI * (i + 1) / seg;
                double[] c = {0, 0, z}, p0 = {r * Math.cos(a0), r * Math.sin(a0), z}, p1 = {r * Math.cos(a1), r * Math.sin(a1), z};
                poly(new double[][]{c, p0, p1},
                        new double[][]{uvDisc(c, r, span, ou, ov), uvDisc(p0, r, span, ou, ov), uvDisc(p1, r, span, ou, ov)},
                        new double[][]{n, n, n}, n);
            }
        }

        private static double[] uvDisc(double[] p, double r, double span, double ou, double ov) {
            return new double[]{ou + (p[0] / r * 0.5 + 0.5) * span, ov + (0.5 - p[1] / r * 0.5) * span};
        }

        /** Cylinder rod between two points (in the current local frame). */
        void rod(double[] p0, double[] p1, double r, int seg, boolean caps) {
            double[] d = sub(p1, p0);
            double l = len(d);
            double[] z = scale(d, 1 / l);
            double[] ref = Math.abs(z[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
            double[] x = norm(cross(ref, z));
            double[] y = cross(z, x);
            push();
            translate(p0[0], p0[1], p0[2]);
            basis(x, y, z);
            lathe(new double[][]{{0, r}, {l, r}}, seg, caps, caps, false, 0);
            pop();
        }

        /** Box running from p0 to p1 in the local XY plane (width along local Z from z0 to z1). */
        void beam(double[] p0, double[] p1, double thickness, double z0, double z1, double overlap) {
            double dx = p1[0] - p0[0], dy = p1[1] - p0[1];
            double l = Math.hypot(dx, dy) + overlap;
            push();
            translate((p0[0] + p1[0]) / 2, (p0[1] + p1[1]) / 2, 0);
            rotateZ(Math.toDegrees(Math.atan2(dy, dx)));
            box(-l / 2, -thickness / 2, z0, l / 2, thickness / 2, z1);
            pop();
        }

        /** Plate with lightly chamfered edges (mounts, brackets): polygon as (a, b) on local axes A and B. */
        void plate(double[][] poly, double[] axisA, double[] axisB, double thickness) {
            plate(poly, axisA, axisB, thickness, Math.min(0.0022, thickness * 0.3));
        }

        /** Fin or wing: the edges are ground to a knife edge all round, like real fins. */
        void fin(double[][] poly, double[] axisA, double[] axisB, double thickness) {
            plate(poly, axisA, axisB, thickness, thickness / 2);
        }

        /**
         * Extruded polygon (convex or concave, no holes) with chamfered edges. A chamfer of half the thickness or
         * more makes a knife edge: the faces slope from an inset top/bottom outline down to the full outline.
         */
        void plate(double[][] poly, double[] axisA, double[] axisB, double thickness, double chamfer) {
            if (signedArea(poly) < 0) {
                poly = reverse(poly);
            }
            int n = poly.length;
            double[] nrm = norm(cross(axisA, axisB));
            boolean knife = chamfer >= thickness / 2 - 1e-9;
            double minEdge = 1e9;
            for (int i = 0; i < n; i++) {
                double[] a = poly[i], b = poly[(i + 1) % n];
                minEdge = Math.min(minEdge, Math.hypot(b[0] - a[0], b[1] - a[1]));
            }
            double inset = knife ? Math.min(2.5 * thickness, 0.22 * minEdge) : Math.min(chamfer, 0.22 * minEdge);
            double[][] in = insetPolygon(poly, inset);
            double minA = 1e9, maxA = -1e9, minB = 1e9, maxB = -1e9;
            for (double[] q : poly) {
                minA = Math.min(minA, q[0]);
                maxA = Math.max(maxA, q[0]);
                minB = Math.min(minB, q[1]);
                maxB = Math.max(maxB, q[1]);
            }
            double span = Math.max(maxA - minA, maxB - minB);
            double h = thickness / 2;
            double ring = knife ? 0 : h - Math.min(chamfer, h * 0.9);
            double[][] top = new double[n][], bot = new double[n][], rTop = new double[n][], rBot = new double[n][];
            double[][] tuvIn = new double[n][];
            for (int i = 0; i < n; i++) {
                double[] baseIn = add(scale(axisA, in[i][0]), scale(axisB, in[i][1]));
                double[] base = add(scale(axisA, poly[i][0]), scale(axisB, poly[i][1]));
                top[i] = add(baseIn, scale(nrm, h));
                bot[i] = add(baseIn, scale(nrm, -h));
                rTop[i] = add(base, scale(nrm, ring));
                rBot[i] = add(base, scale(nrm, -ring));
                tuvIn[i] = new double[]{(in[i][0] - minA) / span, (maxB - in[i][1]) / span};
            }
            double[] down = scale(nrm, -1);
            for (int[] tri : triangulate(in)) {
                poly(new double[][]{top[tri[0]], top[tri[1]], top[tri[2]]},
                        new double[][]{tuvIn[tri[0]], tuvIn[tri[1]], tuvIn[tri[2]]}, new double[][]{nrm, nrm, nrm}, nrm);
                poly(new double[][]{bot[tri[0]], bot[tri[2]], bot[tri[1]]},
                        new double[][]{tuvIn[tri[0]], tuvIn[tri[2]], tuvIn[tri[1]]}, new double[][]{down, down, down}, down);
            }
            double[] centre = add(scale(axisA, (minA + maxA) / 2), scale(axisB, (minB + maxB) / 2));
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                double l = Math.hypot(poly[j][0] - poly[i][0], poly[j][1] - poly[i][1]) / Math.max(span, 1e-6);
                band(new double[][]{top[i], top[j], rTop[j], rTop[i]}, centre, l);
                if (!knife) {
                    band(new double[][]{rTop[i], rTop[j], rBot[j], rBot[i]}, centre, l);
                }
                band(new double[][]{rBot[i], rBot[j], bot[j], bot[i]}, centre, l);
            }
        }

        /** One flat edge strip of a plate, facing away from the plate centre. */
        private void band(double[][] q, double[] centre, double l) {
            double[] gn = cross(sub(q[1], q[0]), sub(q[3], q[0]));
            if (len(gn) < 1e-14) {
                gn = cross(sub(q[2], q[1]), sub(q[0], q[1]));
            }
            gn = norm(gn);
            double[] mid = scale(add(add(q[0], q[1]), add(q[2], q[3])), 0.25);
            double[] away = sub(mid, centre);
            if (dot(gn, away) < 0) {
                gn = scale(gn, -1);
            }
            l = Math.min(1, l);
            poly(q, new double[][]{{0, 0}, {l, 0}, {l, 0.04}, {0, 0.04}}, new double[][]{gn, gn, gn, gn}, gn);
        }

        static double signedArea(double[][] poly) {
            double area = 0;
            for (int i = 0; i < poly.length; i++) {
                double[] p = poly[i], q = poly[(i + 1) % poly.length];
                area += p[0] * q[1] - q[0] * p[1];
            }
            return area / 2;
        }

        /** Moves every edge of a counter-clockwise polygon inwards by d (mitred corners, clamped at sharp tips). */
        static double[][] insetPolygon(double[][] poly, double d) {
            int n = poly.length;
            double[][] out = new double[n][];
            for (int i = 0; i < n; i++) {
                double[] prev = poly[(i + n - 1) % n], cur = poly[i], next = poly[(i + 1) % n];
                double e0x = cur[0] - prev[0], e0y = cur[1] - prev[1], e1x = next[0] - cur[0], e1y = next[1] - cur[1];
                double l0 = Math.hypot(e0x, e0y), l1 = Math.hypot(e1x, e1y);
                double n0x = -e0y / l0, n0y = e0x / l0, n1x = -e1y / l1, n1y = e1x / l1;
                double denom = 1 + n0x * n1x + n0y * n1y;
                double mx, my;
                if (denom < 1e-6) {
                    mx = n0x;
                    my = n0y;
                } else {
                    mx = (n0x + n1x) / denom;
                    my = (n0y + n1y) / denom;
                }
                double ml = Math.hypot(mx, my) * d;
                double limit = 0.45 * Math.min(l0, l1);
                double k = ml > limit && ml > 0 ? limit / ml : 1.0;
                out[i] = new double[]{cur[0] + mx * d * k, cur[1] + my * d * k};
            }
            return out;
        }

        /** Ear-clipping triangulation of a simple counter-clockwise polygon. */
        static List<int[]> triangulate(double[][] poly) {
            List<Integer> idx = new ArrayList<>();
            for (int i = 0; i < poly.length; i++) {
                idx.add(i);
            }
            List<int[]> tris = new ArrayList<>();
            int guard = 0;
            while (idx.size() > 3 && guard++ < 10000) {
                boolean clipped = false;
                for (int k = 0; k < idx.size(); k++) {
                    int a = idx.get((k + idx.size() - 1) % idx.size()), b = idx.get(k), c = idx.get((k + 1) % idx.size());
                    double[] pa = poly[a], pb = poly[b], pc = poly[c];
                    double cr = (pb[0] - pa[0]) * (pc[1] - pa[1]) - (pb[1] - pa[1]) * (pc[0] - pa[0]);
                    if (cr <= 1e-14) {
                        continue; // reflex corner
                    }
                    boolean inside = false;
                    for (int m : idx) {
                        if (m != a && m != b && m != c && inTriangle(poly[m], pa, pb, pc)) {
                            inside = true;
                            break;
                        }
                    }
                    if (!inside) {
                        tris.add(new int[]{a, b, c});
                        idx.remove(k);
                        clipped = true;
                        break;
                    }
                }
                if (!clipped) {
                    break;
                }
            }
            for (int k = 1; k + 1 < idx.size(); k++) {
                tris.add(new int[]{idx.get(0), idx.get(k), idx.get(k + 1)});
            }
            return tris;
        }

        private static boolean inTriangle(double[] p, double[] a, double[] b, double[] c) {
            double d1 = (p[0] - b[0]) * (a[1] - b[1]) - (a[0] - b[0]) * (p[1] - b[1]);
            double d2 = (p[0] - c[0]) * (b[1] - c[1]) - (b[0] - c[0]) * (p[1] - c[1]);
            double d3 = (p[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (p[1] - a[1]);
            boolean neg = d1 < 0 || d2 < 0 || d3 < 0, pos = d1 > 0 || d2 > 0 || d3 > 0;
            return !(neg && pos);
        }

        /**
         * Loft through cross-sections (x, y polygons with the same point count, counter-clockwise seen from +Z)
         * placed at the given z stations; smooth normals around and along, flat end caps.
         */
        void loft(double[][][] sections, double[] zs, boolean capStart, boolean capEnd) {
            int ns = sections.length, np = sections[0].length;
            double[][][] p = new double[ns][np][];
            for (int s = 0; s < ns; s++) {
                for (int i = 0; i < np; i++) {
                    p[s][i] = new double[]{sections[s][i][0], sections[s][i][1], zs[s]};
                }
            }
            double[][][] vn = new double[ns][np][];
            for (int s = 0; s < ns; s++) {
                for (int i = 0; i < np; i++) {
                    double[] acc = {0, 0, 0};
                    for (int ds = -1; ds <= 0; ds++) {
                        for (int di = -1; di <= 0; di++) {
                            int s0 = s + ds, i0 = (i + di + np) % np;
                            if (s0 < 0 || s0 >= ns - 1) {
                                continue;
                            }
                            double[] a = p[s0][i0], b = p[s0][(i0 + 1) % np], c = p[s0 + 1][i0];
                            double[] qn = norm(cross(sub(b, a), sub(c, a)));
                            double[] centre = {0, 0, a[2]};
                            for (double[] q : sections[s0]) {
                                centre[0] += q[0] / np;
                                centre[1] += q[1] / np;
                            }
                            if (dot(qn, sub(a, centre)) < 0) {
                                qn = scale(qn, -1);
                            }
                            acc = add(acc, qn);
                        }
                    }
                    vn[s][i] = norm(acc);
                }
            }
            // the longest way round: with any shorter one the wider sections would reach into the next texture of the atlas
            double perimeter = 0;
            for (double[][] section : p) {
                double round = 0;
                for (int i = 0; i < np; i++) {
                    round += len(sub(section[(i + 1) % np], section[i]));
                }
                perimeter = Math.max(perimeter, round);
            }
            double length = Math.abs(zs[ns - 1] - zs[0]);
            double su = 1 / Math.max(perimeter, size), sv = 1 / Math.max(length, size);
            double ou = offset(perimeter * su), ov = offset(length * sv);
            for (int s = 0; s < ns - 1; s++) {
                double u = 0;
                for (int i = 0; i < np; i++) {
                    int j = (i + 1) % np;
                    double du = len(sub(p[s][j], p[s][i])) * su;
                    double v0 = ov + Math.abs(zs[s] - zs[0]) * sv, v1 = ov + Math.abs(zs[s + 1] - zs[0]) * sv;
                    double[] out = scale(add(add(vn[s][i], vn[s][j]), add(vn[s + 1][i], vn[s + 1][j])), 0.25);
                    poly(new double[][]{p[s][i], p[s][j], p[s + 1][j], p[s + 1][i]},
                            new double[][]{{ou + u, v0}, {ou + u + du, v0}, {ou + u + du, v1}, {ou + u, v1}},
                            new double[][]{vn[s][i], vn[s][j], vn[s + 1][j], vn[s + 1][i]}, out);
                    u += du;
                }
            }
            for (int end = 0; end < 2; end++) {
                if (end == 0 ? !capStart : !capEnd) {
                    continue;
                }
                int s = end == 0 ? 0 : ns - 1;
                double dir = (zs[ns - 1] > zs[0]) == (end == 1) ? 1 : -1;
                double[] cn = {0, 0, dir};
                double[][] sec = sections[s];
                double minX = 1e9, maxX = -1e9, minY = 1e9, maxY = -1e9;
                for (double[] q : sec) {
                    minX = Math.min(minX, q[0]);
                    maxX = Math.max(maxX, q[0]);
                    minY = Math.min(minY, q[1]);
                    maxY = Math.max(maxY, q[1]);
                }
                double sp = Math.max(Math.max(maxX - minX, maxY - minY), 1e-6);
                for (int[] tri : triangulate(sec)) {
                    double[][] q = new double[3][], t = new double[3][];
                    for (int k = 0; k < 3; k++) {
                        q[k] = p[s][tri[k]];
                        t[k] = new double[]{(sec[tri[k]][0] - minX) / sp, (maxY - sec[tri[k]][1]) / sp};
                    }
                    poly(q, t, new double[][]{cn, cn, cn}, cn);
                }
            }
        }

        /** Rounded rectangle cross-section centred on (cx, cy), counter-clockwise, 4 points per corner. */
        static double[][] roundedRect(double cx, double cy, double w, double h, double r) {
            r = Math.min(r, Math.min(w, h) / 2 - 1e-6);
            List<double[]> pts = new ArrayList<>();
            double[][] corners = {{w / 2 - r, -h / 2 + r, -90}, {w / 2 - r, h / 2 - r, 0}, {-w / 2 + r, h / 2 - r, 90},
                    {-w / 2 + r, -h / 2 + r, 180}};
            for (double[] c : corners) {
                for (int k = 0; k <= 3; k++) {
                    double a = Math.toRadians(c[2] + 30 * k);
                    pts.add(new double[]{cx + c[0] + r * Math.cos(a), cy + c[1] + r * Math.sin(a)});
                }
            }
            return pts.toArray(new double[0][]);
        }
    }

    /** Noise and colour helpers for the painted textures. */
    static class Tex {
        /** Texture pixels per 1/64 of a texture: keeps noise the same size on bigger textures. */
        static double PX = 1.0;

        // ---- noise ----

        static double hash(int x, int y, int seed) {
            int h = x * 374761393 + y * 668265263 + seed * 1442695041;
            h = (h ^ (h >>> 13)) * 1274126177;
            return ((h ^ (h >>> 16)) & 0xFFFFFF) / (double) 0xFFFFFF;
        }

        static double vnoise(double x, double y, int seed) {
            int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
            double fx = x - xi, fy = y - yi;
            fx = fx * fx * (3 - 2 * fx);
            fy = fy * fy * (3 - 2 * fy);
            double a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed), c = hash(xi, yi + 1, seed), d = hash(xi + 1, yi + 1, seed);
            return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
        }

        static double fbm(double x, double y, int seed) {
            double sum = 0, amp = 0.5, f = 1;
            for (int i = 0; i < 4; i++) {
                sum += amp * vnoise(x * f, y * f, seed + i * 17);
                amp *= 0.5;
                f *= 2;
            }
            return sum;
        }

        static int clamp(double v) {
            return (int) Math.max(0, Math.min(255, Math.round(v)));
        }

        static int rgb(double r, double g, double b) {
            return 0xFF000000 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
        }

        static int shade(int c, double d) {
            return rgb(((c >> 16) & 255) + d, ((c >> 8) & 255) + d, (c & 255) + d);
        }

        static int mix(int c, double r, double g, double b, double t) {
            return rgb(((c >> 16) & 255) * (1 - t) + r * t, ((c >> 8) & 255) * (1 - t) + g * t, (c & 255) * (1 - t) + b * t);
        }

        // ---- materials ----

        /**
         * Matte phosphate / machined steel: soft mottling of the finish, a fine brushed grain running one way (the
         * machining marks), a faintly bluish or brownish cast that drifts across the part, and fine grain.
         */
        static int metal(int x, int y, double r, double g, double b, double contrast, int seed) {
            double mottle = (fbm(x / (9.0 * PX), y / (9.0 * PX), seed) - 0.5) * 2 * contrast
                    + (vnoise(x / (40.0 * PX), y / (40.0 * PX), seed + 3) - 0.5) * contrast;
            double brushed = (vnoise(x / (48.0 * PX), y / (0.9 * PX), seed + 9) - 0.5) * contrast * 0.9
                    + (vnoise(x / (14.0 * PX), y / (0.6 * PX), seed + 13) - 0.5) * contrast * 0.4;
            double grain = (hash(x, y, seed + 5) - 0.5) * contrast * 0.5;
            double cast = (vnoise(x / (60.0 * PX), y / (60.0 * PX), seed + 17) - 0.5) * contrast * 0.6;
            double d = mottle + brushed + grain;
            return rgb(r + d + cast * 0.4, g + d, b + d - cast * 0.4);
        }
    }

    static final class AO {
        static final double[] FLOOR = {0, 0};   // block below (gun mounts sit on it)
        static final double[] CEILING = {1, 1}; // block above (stores hang from it)
        private static final int RAYS = 64;
        private static final double[][] DIRS = hemisphere(RAYS);

        private final double[] tris;
        private final int triCount;
        private final double minX, minY, minZ, cell;
        private final int nx, ny, nz;
        private final int[][] cells;
        private final int[] stamp;
        private final int meshTris;
        private int ray;
        private int lastHit;

        /** Bakes all targets together: every mesh shades the others (gun and its belt, pod and rockets...). */
        static void bake(double maxDist, double[] plane, Mesh... targets) {
            AO ao = new AO(targets, plane);
            for (Mesh m : targets) {
                Map<String, Double> cache = new HashMap<>();
                for (List<int[][]> list : m.faces.values()) {
                    for (int[][] f : list) {
                        for (int[] v : f) {
                            String key = v[0] + "/" + v[2];
                            double shade = cache.computeIfAbsent(key,
                                    k -> ao.shade(m.pos.get(v[0] - 1), m.nrm.get(v[2] - 1), maxDist));
                            v[3] = m.colorIndex(shade);
                        }
                    }
                }
            }
        }

        AO(Mesh[] meshes, double[] plane) {
            List<double[]> list = new ArrayList<>();
            for (Mesh m : meshes) {
                for (List<int[][]> faces : m.faces.values()) {
                    for (int[][] f : faces) {
                        for (int k = 1; k + 1 < f.length; k++) {
                            double[] a = m.pos.get(f[0][0] - 1), b = m.pos.get(f[k][0] - 1), c = m.pos.get(f[k + 1][0] - 1);
                            list.add(new double[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2]});
                        }
                    }
                }
            }
            meshTris = list.size();
            if (plane != null) {
                double y = plane[0];
                list.add(new double[]{0, y, 0, 1, y, 0, 1, y, 1});
                list.add(new double[]{0, y, 0, 1, y, 1, 0, y, 1});
            }
            triCount = list.size();
            tris = new double[triCount * 9];
            double[] lo = {1e9, 1e9, 1e9}, hi = {-1e9, -1e9, -1e9};
            for (int t = 0; t < triCount; t++) {
                double[] tr = list.get(t);
                System.arraycopy(tr, 0, tris, t * 9, 9);
                for (int k = 0; k < 9; k++) {
                    lo[k % 3] = Math.min(lo[k % 3], tr[k]);
                    hi[k % 3] = Math.max(hi[k % 3], tr[k]);
                }
            }
            double maxDim = Math.max(hi[0] - lo[0], Math.max(hi[1] - lo[1], hi[2] - lo[2]));
            cell = Math.max(0.012, maxDim / 110.0);
            minX = lo[0] - cell;
            minY = lo[1] - cell;
            minZ = lo[2] - cell;
            nx = (int) ((hi[0] - minX) / cell) + 2;
            ny = (int) ((hi[1] - minY) / cell) + 2;
            nz = (int) ((hi[2] - minZ) / cell) + 2;
            List<List<Integer>> tmp = new ArrayList<>(nx * ny * nz);
            for (int i = 0; i < nx * ny * nz; i++) {
                tmp.add(null);
            }
            for (int t = 0; t < triCount; t++) {
                double x0 = 1e9, y0 = 1e9, z0 = 1e9, x1 = -1e9, y1 = -1e9, z1 = -1e9;
                for (int k = 0; k < 3; k++) {
                    x0 = Math.min(x0, tris[t * 9 + k * 3]);
                    x1 = Math.max(x1, tris[t * 9 + k * 3]);
                    y0 = Math.min(y0, tris[t * 9 + k * 3 + 1]);
                    y1 = Math.max(y1, tris[t * 9 + k * 3 + 1]);
                    z0 = Math.min(z0, tris[t * 9 + k * 3 + 2]);
                    z1 = Math.max(z1, tris[t * 9 + k * 3 + 2]);
                }
                for (int i = cx(x0); i <= cx(x1); i++) {
                    for (int j = cy(y0); j <= cy(y1); j++) {
                        for (int k = cz(z0); k <= cz(z1); k++) {
                            int c = (i * ny + j) * nz + k;
                            if (tmp.get(c) == null) {
                                tmp.set(c, new ArrayList<>());
                            }
                            tmp.get(c).add(t);
                        }
                    }
                }
            }
            cells = new int[nx * ny * nz][];
            for (int c = 0; c < cells.length; c++) {
                List<Integer> l = tmp.get(c);
                if (l != null) {
                    cells[c] = l.stream().mapToInt(Integer::intValue).toArray();
                }
            }
            stamp = new int[triCount];
        }

        private int cx(double x) {
            return Math.max(0, Math.min(nx - 1, (int) ((x - minX) / cell)));
        }

        private int cy(double y) {
            return Math.max(0, Math.min(ny - 1, (int) ((y - minY) / cell)));
        }

        private int cz(double z) {
            return Math.max(0, Math.min(nz - 1, (int) ((z - minZ) / cell)));
        }

        /** Cosine-weighted directions on the +Z hemisphere (Hammersley points). */
        private static double[][] hemisphere(int count) {
            double[][] d = new double[count][];
            for (int i = 0; i < count; i++) {
                double u = (i + 0.5) / count;
                double v = Integer.reverse(i) / 4294967296.0;
                if (v < 0) {
                    v += 1;
                }
                double r = Math.sqrt(u), phi = 2 * Math.PI * v;
                d[i] = new double[]{r * Math.cos(phi), r * Math.sin(phi), Math.sqrt(Math.max(0, 1 - u))};
            }
            return d;
        }

        double shade(double[] p, double[] n, double maxDist) {
            double[] ref = Math.abs(n[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
            double[] t1 = norm(cross(ref, n));
            double[] t2 = cross(n, t1);
            double rot = (Tex.hash((int) Math.round(p[0] * 9973), (int) Math.round(p[1] * 7919 + p[2] * 6011), 5) * 2 * Math.PI);
            double cr = Math.cos(rot), sr = Math.sin(rot);
            double occ = 0;
            for (double[] l : DIRS) {
                double lx = l[0] * cr - l[1] * sr, ly = l[0] * sr + l[1] * cr;
                double[] dir = add(add(scale(t1, lx), scale(t2, ly)), scale(n, l[2]));
                double[] o = add(p, add(scale(n, 2.5e-4), scale(dir, 1e-4)));
                double hit = trace(o, dir, maxDist);
                if (hit >= 0) {
                    // the neighbouring block only shades softly (the store may also be seen in the air)
                    occ += (1 - hit / maxDist) * (lastHit >= meshTris ? 0.45 : 1.0);
                }
            }
            occ /= DIRS.length;
            return Math.max(0.42, Math.min(1.0, 1.0 - 1.1 * occ));
        }

        /** Distance to the nearest triangle along the ray within maxDist, or -1 (3D DDA through the grid). */
        double trace(double[] o, double[] d, double maxDist) {
            ray++;
            int ix = (int) Math.floor((o[0] - minX) / cell), iy = (int) Math.floor((o[1] - minY) / cell),
                    iz = (int) Math.floor((o[2] - minZ) / cell);
            int sx = d[0] >= 0 ? 1 : -1, sy = d[1] >= 0 ? 1 : -1, sz = d[2] >= 0 ? 1 : -1;
            double tdx = Math.abs(d[0]) < 1e-12 ? 1e30 : cell / Math.abs(d[0]);
            double tdy = Math.abs(d[1]) < 1e-12 ? 1e30 : cell / Math.abs(d[1]);
            double tdz = Math.abs(d[2]) < 1e-12 ? 1e30 : cell / Math.abs(d[2]);
            double tmx = Math.abs(d[0]) < 1e-12 ? 1e30 : ((sx > 0 ? (ix + 1) * cell + minX : ix * cell + minX) - o[0]) / d[0];
            double tmy = Math.abs(d[1]) < 1e-12 ? 1e30 : ((sy > 0 ? (iy + 1) * cell + minY : iy * cell + minY) - o[1]) / d[1];
            double tmz = Math.abs(d[2]) < 1e-12 ? 1e30 : ((sz > 0 ? (iz + 1) * cell + minZ : iz * cell + minZ) - o[2]) / d[2];
            double best = 1e30, tEnter = 0;
            while (tEnter <= maxDist && tEnter <= best) {
                if (ix < 0 || iy < 0 || iz < 0 || ix >= nx || iy >= ny || iz >= nz) {
                    break;
                }
                int[] list = cells[(ix * ny + iy) * nz + iz];
                if (list != null) {
                    for (int t : list) {
                        if (stamp[t] == ray) {
                            continue;
                        }
                        stamp[t] = ray;
                        double h = hit(t, o, d);
                        if (h > 1e-5 && h < best) {
                            best = h;
                            lastHit = t;
                        }
                    }
                }
                if (tmx < tmy && tmx < tmz) {
                    tEnter = tmx;
                    tmx += tdx;
                    ix += sx;
                } else if (tmy < tmz) {
                    tEnter = tmy;
                    tmy += tdy;
                    iy += sy;
                } else {
                    tEnter = tmz;
                    tmz += tdz;
                    iz += sz;
                }
            }
            return best <= maxDist ? best : -1;
        }

        /** Moller-Trumbore ray / triangle intersection, both sides. */
        private double hit(int t, double[] o, double[] d) {
            int b = t * 9;
            double e1x = tris[b + 3] - tris[b], e1y = tris[b + 4] - tris[b + 1], e1z = tris[b + 5] - tris[b + 2];
            double e2x = tris[b + 6] - tris[b], e2y = tris[b + 7] - tris[b + 1], e2z = tris[b + 8] - tris[b + 2];
            double px = d[1] * e2z - d[2] * e2y, py = d[2] * e2x - d[0] * e2z, pz = d[0] * e2y - d[1] * e2x;
            double det = e1x * px + e1y * py + e1z * pz;
            if (Math.abs(det) < 1e-14) {
                return -1;
            }
            double inv = 1 / det;
            double tx = o[0] - tris[b], ty = o[1] - tris[b + 1], tz = o[2] - tris[b + 2];
            double u = (tx * px + ty * py + tz * pz) * inv;
            if (u < 0 || u > 1) {
                return -1;
            }
            double qx = ty * e1z - tz * e1y, qy = tz * e1x - tx * e1z, qz = tx * e1y - ty * e1x;
            double v = (d[0] * qx + d[1] * qy + d[2] * qz) * inv;
            if (v < 0 || u + v > 1) {
                return -1;
            }
            return (e2x * qx + e2y * qy + e2z * qz) * inv;
        }
    }

    static final class Preview {
        static void render(Mesh mesh, Path out) throws IOException {
            int vw = 640, vh = 520;
            double[][] views = {{145, 20}, {35, 20}, {90, 0}, {180, 0}};
            BufferedImage img = new BufferedImage(vw * 2, vh * 2, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < img.getHeight(); y++) {
                for (int x = 0; x < img.getWidth(); x++) {
                    int g = 200 - y % vh / 8;
                    img.setRGB(x, y, Tex.rgb(g - 18, g - 8, g + 10));
                }
            }
            double[] b = mesh.bounds();
            double[] center = {(b[0] + b[3]) / 2, (b[1] + b[4]) / 2, (b[2] + b[5]) / 2};
            double radius = 0.5 * Math.sqrt(Math.pow(b[3] - b[0], 2) + Math.pow(b[4] - b[1], 2) + Math.pow(b[5] - b[2], 2));
            for (int i = 0; i < views.length; i++) {
                renderView(mesh, img, (i % 2) * vw, (i / 2) * vh, vw, vh, views[i][0], views[i][1], center, radius);
            }
            ImageIO.write(img, "png", out.toFile());
        }

        static void renderView(Mesh mesh, BufferedImage img, int ox, int oy, int w, int h, double yaw, double pitch,
                               double[] center, double radius) {
            double[] zbuf = new double[w * h];
            Arrays.fill(zbuf, -1e9);
            double cy = Math.cos(Math.toRadians(yaw)), sy = Math.sin(Math.toRadians(yaw));
            double cp = Math.cos(Math.toRadians(pitch)), sp = Math.sin(Math.toRadians(pitch));
            double s = Math.min(w, h) * 0.60 / radius;
            double[] light = norm(new double[]{-0.45, 0.75, 0.55});
            for (var e : mesh.faces.entrySet()) {
                BufferedImage tex = TEXTURES.get(e.getKey());
                for (int[][] f : e.getValue()) {
                    int n = f.length;
                    double[][] sp3 = new double[n][];
                    double[][] uv = new double[n][];
                    double[][] nr = new double[n][];
                    double[] sh = new double[n];
                    for (int k = 0; k < n; k++) {
                        double[] p = sub(mesh.pos.get(f[k][0] - 1), center);
                        double[] q = rot(p, cy, sy, cp, sp);
                        sp3[k] = new double[]{ox + w / 2.0 + q[0] * s, oy + h / 2.0 - q[1] * s, q[2]};
                        uv[k] = mesh.uv.get(f[k][1] - 1);
                        sh[k] = mesh.shadeOf(f[k]);
                        nr[k] = mesh.nrm.get(f[k][2] - 1);
                    }
                    for (int k = 1; k < n - 1; k++) {
                        SH = new double[]{sh[0], sh[k], sh[k + 1]};
                        tri(img, zbuf, ox, oy, w, h, sp3[0], sp3[k], sp3[k + 1], uv[0], uv[k], uv[k + 1],
                                nr[0], nr[k], nr[k + 1], tex, light);
                    }
                }
            }
        }

        static double[] rot(double[] p, double cy, double sy, double cp, double sp) {
            double x = p[0] * cy - p[2] * sy, z = p[0] * sy + p[2] * cy;
            double y = p[1] * cp - z * sp, z2 = p[1] * sp + z * cp;
            return new double[]{x, y, z2};
        }

        static double[] SH = {1, 1, 1};

        /** As the game shows it, by day and out of the shadow: EngineModel.brightness. */
        static double brightness(double x, double y, double z) {
            double off = (y - 0.76) / 0.30, top = Math.max(0, 1 - off * off), across = 1 - y * y, side = 0;
            if (across > 0.01) {
                side = across * across * Math.pow((x + z) * (x + z) / (2 * across), 12);
            }
            double low = Math.max(0, 1 - (y + 0.25) * (y + 0.25) * 4);
            double gloss = 0.90 + 0.45 * top * top + 0.40 * side - 0.08 * low;
            return Math.min(1, (x * x * 0.6 + y * y * (3 + y) / 4 + z * z * 0.8) * gloss);
        }

        static void tri(BufferedImage img, double[] zbuf, int ox, int oy, int w, int h, double[] a, double[] b, double[] c,
                        double[] ta, double[] tb, double[] tc, double[] na, double[] nb, double[] nc,
                        BufferedImage tex, double[] light) {
            // screen y grows downwards, so a front face (CCW seen by the viewer) has negative area here
            double area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
            if (area >= 0) {
                return;
            }
            int minX = (int) Math.max(ox, Math.floor(Math.min(a[0], Math.min(b[0], c[0]))));
            int maxX = (int) Math.min(ox + w - 1, Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
            int minY = (int) Math.max(oy, Math.floor(Math.min(a[1], Math.min(b[1], c[1]))));
            int maxY = (int) Math.min(oy + h - 1, Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    double px = x + 0.5, py = y + 0.5;
                    double w0 = ((b[0] - px) * (c[1] - py) - (c[0] - px) * (b[1] - py)) / area;
                    double w1 = ((c[0] - px) * (a[1] - py) - (a[0] - px) * (c[1] - py)) / area;
                    double w2 = 1 - w0 - w1;
                    if (w0 < 0 || w1 < 0 || w2 < 0) {
                        continue;
                    }
                    double z = w0 * a[2] + w1 * b[2] + w2 * c[2];
                    int zi = (y - oy) * w + (x - ox);
                    if (z <= zbuf[zi]) {
                        continue;
                    }
                    zbuf[zi] = z;
                    double u = w0 * ta[0] + w1 * tb[0] + w2 * tc[0];
                    double v = w0 * ta[1] + w1 * tb[1] + w2 * tc[1];
                    int col = tex.getRGB(Math.max(0, Math.min(tex.getWidth() - 1, (int) (u * tex.getWidth()))),
                            Math.max(0, Math.min(tex.getHeight() - 1, (int) (v * tex.getHeight()))));
                    double[] nrm = norm(new double[]{w0 * na[0] + w1 * nb[0] + w2 * nc[0], w0 * na[1] + w1 * nb[1] + w2 * nc[1],
                            w0 * na[2] + w1 * nb[2] + w2 * nc[2]});
                    double ao = w0 * SH[0] + w1 * SH[1] + w2 * SH[2];
                    double lit = brightness(nrm[0], nrm[1], nrm[2]) * ao;
                    img.setRGB(x, y, Tex.rgb(((col >> 16) & 255) * lit, ((col >> 8) & 255) * lit, (col & 255) * lit));
                }
            }
        }
    }
}
