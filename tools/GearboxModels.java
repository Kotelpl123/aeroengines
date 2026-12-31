import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The gearboxes, and the gear lever. The output is at z = 0 (north), the engine at z = 1; a bevel box has its input below,
 * a helicopter's its mast on top. Each is {body, couplings, inside}. Sizes in metres.
 */
class GearboxModels extends Kit {
    private static final double ROOM = EngineBuilder.ROOM, BACK = 1 - ROOM;

    static Map<String, Supplier<Mesh[]>> all() {
        Map<String, Supplier<Mesh[]>> all = new LinkedHashMap<>();
        all.put("manual_gearbox", GearboxModels::manual);
        all.put("sequential_gearbox", GearboxModels::sequential);
        all.put("automatic_gearbox", GearboxModels::automatic);
        all.put("cvt_gearbox", GearboxModels::cvt);
        all.put("planetary_gearbox", GearboxModels::planetary);
        all.put("bevel_gearbox", GearboxModels::bevel);
        all.put("rotor_gearbox", GearboxModels::rotor);
        return all;
    }

    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    // ------------------------------------------------------------------ teeth

    /**
     * A gear along Z with every tooth cut.
     *
     * @param tip    radius over the teeth at z0
     * @param teeth  how many
     * @param helix  how far the teeth turn from one end to the other [degrees]
     * @param hole   radius of the bore
     * @param shrink size at z1 for that at z0: 1 for a spur gear, less for a bevel gear
     */
    static void gear(EngineBuilder b, double z0, double z1, double tip, int teeth, double helix, double hole, double shrink) {
        double depth = Math.min(0.3 * tip, 2.1 * Math.PI * tip / teeth / 2.4), root = tip - depth, step = 2 * Math.PI / teeth;
        int slices = Math.abs(helix) > 12 ? 3 : Math.abs(helix) > 1 ? 2 : 1;
        // half the width of a tooth at its foot and at its top, and where the next one begins
        double foot = 0.30 * step, top = 0.15 * step;
        for (int i = 0; i < teeth; i++) {
            double at = i * step;
            double[] angle = {at - foot, at - top, at + top, at + foot, at + step - foot}, radius = {root, tip, tip, root, root};
            for (int s = 0; s < slices; s++) {
                double a = s / (double) slices, c = (s + 1) / (double) slices;
                for (int k = 0; k < 4; k++) {
                    double[][] p = {point(angle[k], radius[k], z0, z1, a, helix, shrink), point(angle[k + 1], radius[k + 1], z0, z1, a, helix, shrink),
                        point(angle[k + 1], radius[k + 1], z0, z1, c, helix, shrink), point(angle[k], radius[k], z0, z1, c, helix, shrink)};
                    double mid = (angle[k] + angle[k + 1]) / 2 + Math.toRadians(helix) * (a + c) / 2;
                    double[] normal = norm(cross(sub(p[2], p[0]), sub(p[3], p[1])));
                    // outwards: away from the middle of the tooth for its flanks, from the shaft for the rest
                    double lean = k == 0 ? -1 : k == 2 ? 1 : 0;
                    double[] out = lean == 0 ? v(Math.cos(mid), Math.sin(mid), 0) : v(-Math.sin(mid) * lean, Math.cos(mid) * lean, 0);
                    if (dot(normal, out) < 0) {
                        normal = scale(normal, -1);
                    }
                    double u = 0.11 * k + 0.28 * (i % 3); // each tooth shows another piece, and all lie in the picture
                    b.poly(p, new double[][]{{u, 0.3 * a}, {u + 0.1, 0.3 * a}, {u + 0.1, 0.3 * c}, {u, 0.3 * c}}, new double[][]{normal, normal, normal, normal}, normal);
                }
            }
            for (int end = 0; end < 2; end++) {
                double[][] p = new double[4][], t = new double[4][], n = new double[4][];
                for (int k = 0; k < 4; k++) {
                    p[k] = point(angle[k], radius[k], z0, z1, end, helix, shrink);
                    t[k] = new double[]{0.5 + p[k][0] / 0.4, 0.5 + p[k][1] / 0.4};
                    n[k] = v(0, 0, end == 0 ? -1 : 1);
                }
                b.poly(p, t, n, n[0]);
            }
        }
        int seg = Math.min(32, Math.max(16, teeth));
        double w = z1 - z0, dish = Math.abs(w) * 0.22 * Math.signum(w), hub = hole + 0.30 * (root - hole), rim = hole + 0.78 * (root - hole);
        double end = root * shrink;
        if (root - hole > 0.016 && shrink > 0.9) {
            face(b, seg, w > 0, z0, hole, z0, hub, z0 + dish, hub, z0 + dish, rim, z0, rim, z0, root);
            face(b, seg, w > 0, z1, root, z1, rim, z1 - dish, rim, z1 - dish, hub, z1, hub, z1, hole);
        } else {
            face(b, seg, w > 0, z0, hole, z0, root);
            face(b, seg, w > 0, z1, end, z1, Math.min(hole, 0.8 * end));
        }
    }

    private static void face(EngineBuilder b, int seg, boolean forwards, double... zr) {
        if (!forwards) { // it was described from its other end
            double[] back = new double[zr.length];
            for (int i = 0; i < zr.length; i += 2) {
                back[i] = zr[zr.length - 2 - i];
                back[i + 1] = zr[zr.length - 1 - i];
            }
            zr = back;
        }
        b.shell(seg, zr);
    }

    private static double[] point(double angle, double radius, double z0, double z1, double t, double helix, double shrink) {
        double a = angle + Math.toRadians(helix) * t, r = radius * (1 + (shrink - 1) * t);
        return v(r * Math.cos(a), r * Math.sin(a), z0 + (z1 - z0) * t);
    }

    /** A ring with its teeth inside. */
    static void ring(EngineBuilder b, double z0, double z1, double inner, double outer, int teeth) {
        double step = 2 * Math.PI / teeth, root = inner + Math.min(0.012, 1.5 * step * inner / 2);
        for (int i = 0; i < teeth; i++) {
            double at = i * step;
            double[] angle = {at - 0.30 * step, at - 0.15 * step, at + 0.15 * step, at + 0.30 * step, at + 0.70 * step}, radius = {root, inner, inner, root, root};
            for (int k = 0; k < 4; k++) {
                double[][] p = {v(radius[k] * Math.cos(angle[k]), radius[k] * Math.sin(angle[k]), z0), v(radius[k + 1] * Math.cos(angle[k + 1]), radius[k + 1] * Math.sin(angle[k + 1]), z0),
                    v(radius[k + 1] * Math.cos(angle[k + 1]), radius[k + 1] * Math.sin(angle[k + 1]), z1), v(radius[k] * Math.cos(angle[k]), radius[k] * Math.sin(angle[k]), z1)};
                double mid = (angle[k] + angle[k + 1]) / 2, lean = k == 0 ? -1 : k == 2 ? 1 : 0;
                double[] normal = norm(cross(sub(p[2], p[0]), sub(p[3], p[1]))), out = lean == 0 ? v(-Math.cos(mid), -Math.sin(mid), 0) : v(-Math.sin(mid) * lean, Math.cos(mid) * lean, 0);
                if (dot(normal, out) < 0) {
                    normal = scale(normal, -1);
                }
                double u = 0.11 * k + 0.28 * (i % 3); // each tooth shows another piece, and all lie in the picture
                b.poly(p, new double[][]{{u, 0}, {u + 0.1, 0}, {u + 0.1, 0.2}, {u, 0.2}}, new double[][]{normal, normal, normal, normal}, normal);
            }
        }
        b.shell(40, z0, root, z0, outer, z1, outer, z1, root);
    }

    /** Sun, planets on their carrier, and the ring round them. */
    private static void planets(EngineBuilder b, double z0, double z1, double sun, double ringAt, int count, int teeth, double hole) {
        double planet = (ringAt - sun) / 2, orbit = sun + planet;
        b.mat("steel_light", 0.2);
        gear(b, z0, z1, sun, teeth, 0, hole, 1);
        int own = (int) Math.max(9, Math.round(teeth * planet / sun));
        for (int i = 0; i < count; i++) {
            b.around(360.0 / count * i + 20);
            b.push();
            b.translate(orbit, 0, 0);
            b.mat("steel_light", 0.2);
            gear(b, z0, z1, planet, own, 0, 0.35 * planet, 1);
            b.mat("steel", 0.1);
            b.turned(12, z0 - 0.010, 0.33 * planet, z1 + 0.010, 0.33 * planet);
            b.pop();
            b.pop();
        }
        b.mat("steel", 0.3);
        b.shell(32, z1 + 0.004, orbit - 0.7 * planet, z1 + 0.004, orbit + 0.55 * planet, z1 + 0.012, orbit + 0.55 * planet, z1 + 0.012, orbit - 0.7 * planet, z1 + 0.004, orbit - 0.7 * planet);
        ring(b, z0, z1, ringAt - 0.002, ringAt + 0.017, (int) Math.round(teeth * ringAt / sun));
    }

    /** A ball bearing. */
    private static void bearing(EngineBuilder b, double z, double bore, double outer) {
        double w = 0.007, step = (outer - bore) / 3;
        b.mat("steel_light", 0.2);
        b.shell(28, z - w, bore, z - w, bore + step, z + w, bore + step, z + w, bore);
        b.shell(28, z - w, outer, z - w, outer - step, z + w, outer - step, z + w, outer);
        b.shell(28, z - w, outer - step, z - w, outer, z + w, outer, z + w, outer - step);
        b.mat("brass", 0.1);
        b.shell(24, z - 0.3 * w, bore + step, z - 0.3 * w, outer - step, z + 0.3 * w, outer - step, z + 0.3 * w, bore + step);
    }

    // ------------------------------------------------------------------ what they have in common

    private static Mesh couplings(boolean below, boolean mast) {
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("coupling", 0);
        b.push();
        b.translate(0, 0, ROOM);
        b.outputFlange(0.050, 0.050);
        b.pop();
        b.part("coupling", 1);
        b.push();
        if (below) {
            b.aim(v(0, -0.5 + ROOM, 0.5), v(0, 1, 0), v(1, 0, 0));
        } else {
            b.aim(v(0, 0, BACK), v(0, 0, -1), v(-1, 0, 0));
        }
        b.outputFlange(0.050, 0.050);
        b.pop();
        if (mast) {
            b.part("coupling", 2);
            b.push();
            b.aim(v(0, 0.5 - ROOM, 0.5), v(0, -1, 0), v(1, 0, 0));
            b.outputFlange(0.050, 0.050);
            b.pop();
        }
        return b.mesh;
    }

    /** One of them, as the game turns it at each end of a gearbox. */
    static Mesh coupling() {
        EngineBuilder b = EngineBuilder.onAxis();
        b.translate(0, 0, ROOM);
        b.outputFlange(0.050, 0.050);
        return b.mesh;
    }

    /** A ring round a casing of this outline: a joint with its bolts, or a stiffening rib. */
    private static void band(EngineBuilder b, double[][] outline, double z0, double z1, int bolts) {
        // long ones in several lengths, so that a shadow at their ends stays there
        int n = z1 - z0 < 0.05 ? 1 : 2 + (int) Math.ceil((z1 - z0 - 0.024) / 0.045);
        double[][][] all = new double[n + 1][][];
        double[] zs = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            all[i] = outline;
            zs[i] = i == 0 ? z0 : i == n ? z1 : z0 + 0.012 + (z1 - z0 - 0.024) * (i - 1) / (n - 2);
        }
        b.loft(all, zs, true, true);
        if (bolts > 0) {
            b.studs(within(outline, 0.005), bolts, z1, 0.0050, 0.006);
        }
    }

    /** A plug with a hexagon on it, on the side of a casing. */
    private static void plug(EngineBuilder b, double[] at, double[] way, double r) {
        b.mat("steel_light", 0.1);
        b.rod(at, add(at, scale(way, 0.4 * r)), 1.35 * r, 14, true);
        b.mat("steel", 0.1);
        b.rod(add(at, scale(way, 0.4 * r)), add(at, scale(way, 1.2 * r)), r, 6, true);
    }

    /** A sensor or switch with its plug and cable. */
    private static void sensor(EngineBuilder b, double[] at, double[] way, double[]... cable) {
        b.mat("brass", 0.1);
        b.rod(at, add(at, scale(way, 0.014)), 0.012, 6, true);
        b.mat("black", 0.1);
        b.rod(add(at, scale(way, 0.014)), add(at, scale(way, 0.036)), 0.0095, 10, true);
        double[][] path = new double[cable.length + 1][];
        path[0] = add(at, scale(way, 0.034));
        System.arraycopy(cable, 0, path, 1, cable.length);
        b.mat("cable", 0.1);
        loose(b, 0.0045, path);
    }

    /** A cable that ends in a plug. */
    private static void loose(EngineBuilder b, double r, double[]... path) {
        b.pipe(r, r > 0.008 ? 9 : 6, false, path);
        double[] end = path[path.length - 1], way = norm(sub(end, path[path.length - 2]));
        b.mat("black", 0.1);
        b.rod(add(end, scale(way, -0.6 * r)), add(end, scale(way, 3.0 * r)), 1.7 * r, 10, true);
        b.mat("steel_light", 0.1);
        b.rod(add(end, scale(way, 3.0 * r)), add(end, scale(way, 4.2 * r)), 1.35 * r, 10, true);
    }

    /** A bell housing: from the outline of the gearbox to the round flange that is bolted to an engine, open behind. */
    private static void bell(EngineBuilder b, String mat, double[][] from, double y, double r, double z0, double z1, int bolts) {
        double[][] round = pill(y - 5e-5, r, y + 5e-5, r);
        double mid = z0 + 0.58 * (z1 - z0);
        b.mat(mat, 0.4);
        b.loft(new double[][][]{from, round, round}, new double[]{z0, mid, z1 - 0.014}, true, false);
        b.push();
        b.translate(0, y, 0);
        b.shell(36, z1 - 0.014, r - 0.004, z1 - 0.014, r + 0.014, z1, r + 0.014, z1, r - 0.012, mid + 0.01, r - 0.014, z0 + 0.012, 0.55 * r, z0 + 0.012, 0.03);
        b.bolts(z1 - 0.014, r + 0.0065, bolts, 0.0066, -0.008);
        // ribs that carry the weight of the box
        for (int i = 0; i < 12; i++) {
            b.around(30 * i + 15);
            b.plate(new double[][]{{0.62 * r, z0 + 0.012}, {r + 0.004, z1 - 0.016}, {r - 0.012, z1 - 0.016}, {0.52 * r, z0 + 0.012}}, v(1, 0, 0), v(0, 0, 1), 0.007);
            b.pop();
        }
        b.pop();
    }

    // ------------------------------------------------------------------ manual

    /** Getrag 265: input and output on one line, the layshaft below them, fifth and reverse in the tail. */
    private static Mesh[] manual() {
        double lay = -0.098, scale = 0.098 / 0.085;
        EngineBuilder b = EngineBuilder.onAxis();
        double[][] body = pill(lay, 0.090, 0.006, 0.096), rib = pill(lay, 0.0955, 0.006, 0.1015), joint = pill(lay, 0.100, 0.006, 0.106);
        b.part("gearcase");
        b.mat("alu", 0.4);
        band(b, body, 0.318, 0.632, 0);
        band(b, joint, 0.310, 0.322, 14);
        band(b, joint, 0.624, 0.636, 0);
        for (double z : new double[]{0.385, 0.450, 0.515, 0.575}) {
            band(b, rib, z - 0.0035, z + 0.0035, 0);
        }
        for (int s = -1; s <= 1; s += 2) {
            for (double y : new double[]{0.030, -0.045, -0.118}) {
                b.box(s > 0 ? 0.080 : -0.1015, y - 0.0035, 0.322, s > 0 ? 0.1015 : -0.080, y + 0.0035, 0.624);
            }
        }
        // the turret over the selector rods
        b.casting(0, 0.108, 0.092, 0.050, 0.014, 0.350, 0.580);
        b.mat("alu_smooth", 0.3);
        b.casting(0, 0.136, 0.104, 0.010, 0.004, 0.344, 0.586);
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 4; i++) {
                b.mat("steel", 0.1);
                b.rod(v(s * 0.045, 0.141, 0.356 + 0.0727 * i), v(s * 0.045, 0.147, 0.356 + 0.0727 * i), 0.0055, 6, true);
            }
        }
        plug(b, v(0.088, -0.080, 0.480), v(1, 0, 0), 0.014);
        plug(b, v(0, lay - 0.088, 0.480), v(0, -1, 0), 0.014);
        b.plate(-0.1005, -0.030, 0.525, 0.565, 0.026, -1);

        b.part("tail");
        double[][] end = pill(-1e-4, 0.066, 1e-4, 0.066), mid = pill(lay + 0.002, 0.082, 0.002, 0.086);
        b.mat("alu", 0.4);
        b.loft(new double[][][]{end, end, mid, body}, new double[]{0.200, 0.218, 0.250, 0.302}, true, false);
        band(b, joint, 0.298, 0.310, 0);
        b.mat("alu_smooth", 0.2);
        b.shell(28, 0.192, 0.050, 0.192, 0.070, 0.206, 0.072, 0.206, 0.060);
        b.mat("rubber", 0.1);
        b.shell(24, 0.191, 0.049, 0.191, 0.058, 0.196, 0.058);
        // where the lever's rod comes out
        b.mat("alu", 0.3);
        b.casting(0, 0.088, 0.060, 0.050, 0.012, 0.232, 0.306);
        b.mat("steel_light", 0.1);
        b.rod(v(0, 0.092, 0.196), v(0, 0.092, 0.240), 0.0085, 10, true);
        b.mat("rubber", 0.1);
        b.turned(12, 0.220, 0.012, 0.233, 0.018);
        b.push();
        b.translate(0, 0.092, 0);
        b.shell(14, 0.214, 0.010, 0.218, 0.017, 0.223, 0.012, 0.227, 0.018, 0.233, 0.020);
        b.pop();

        b.part("bell");
        bell(b, "alu", body, -0.012, 0.188, 0.636, 0.806, 10);
        // the arm that lifts the clutch, and its cylinder
        b.mat("steel", 0.2);
        b.box(-0.205, -0.045, 0.684, -0.150, -0.025, 0.692);
        b.mat("engine_black", 0.2);
        b.rod(v(-0.198, -0.035, 0.600), v(-0.198, -0.035, 0.665), 0.014, 12, true);
        b.mat("steel_light", 0.1);
        b.rod(v(-0.198, -0.035, 0.665), v(-0.198, -0.035, 0.686), 0.005, 8, true);
        b.mat("alu", 0.2);
        b.box(-0.190, -0.055, 0.618, -0.120, -0.015, 0.632);

        b.part("piping");
        sensor(b, v(0.052, 0.045, 0.262), norm(v(0.8, 0.6, 0)), v(0.120, 0.095, 0.275), v(0.118, 0.110, 0.400), v(0.125, 0.105, 0.560), v(0.150, 0.080, 0.600));
        b.mat("steel_light", 0.1);
        b.pipe(0.0045, 7, true, v(-0.030, 0.135, 0.560), v(-0.030, 0.172, 0.560), v(-0.030, 0.176, 0.540), v(-0.030, 0.160, 0.532));
        b.mat("rubber", 0.1);
        b.pipe(0.0055, 7, true, v(-0.198, -0.035, 0.602), v(-0.198, -0.035, 0.575), v(-0.150, 0.020, 0.540), v(-0.122, 0.060, 0.420), v(-0.120, 0.070, 0.330));

        b.part("mount");
        b.mat("engine_black", 0.3);
        b.box(-0.135, -0.172, 0.236, 0.135, -0.160, 0.276);
        b.box(-0.030, -0.160, 0.240, 0.030, -0.118, 0.272);
        for (int s = -1; s <= 1; s += 2) {
            b.mat("rubber", 0.1);
            b.rod(v(s * 0.105, -0.200, 0.256), v(s * 0.105, -0.172, 0.256), 0.021, 14, true);
            b.mat("steel", 0.1);
            b.rod(v(s * 0.105, -0.206, 0.256), v(s * 0.105, -0.200, 0.256), 0.026, 14, true);
        }
        b.part("flywheel");
        flywheel(b, 0.735, 0.165, -0.000);

        EngineBuilder n = EngineBuilder.onAxis();
        n.part("mainshaft");
        n.mat("steel_light", 0.2);
        n.turned(18, 0.235, 0.024, 0.330, 0.024, 0.330, 0.029, 0.480, 0.029, 0.480, 0.025, 0.592, 0.025);
        n.turned(18, 0.594, 0.026, 0.640, 0.026, 0.640, 0.021, 0.700, 0.021, 0.700, 0.016, 0.728, 0.016);
        bearing(n, 0.244, 0.024, 0.052);
        bearing(n, 0.628, 0.026, 0.054);
        n.part("layshaft");
        n.push();
        n.translate(0, lay, 0);
        n.mat("steel_light", 0.2);
        n.turned(16, 0.248, 0.016, 0.262, 0.016, 0.262, 0.020, 0.612, 0.020, 0.612, 0.015, 0.630, 0.015);
        bearing(n, 0.254, 0.016, 0.036);
        bearing(n, 0.624, 0.015, 0.036);
        n.pop();
        // the wheel on the mainshaft and that on the layshaft of each gear: their radii make the real ratios
        double[] at = {0.598, 0.372, 0.440, 0.520, 0.274, 0.330}, own = {0.0340, 0.0611, 0.0505, 0.0410, 0.0298, 0.0570};
        for (int i = 0; i < 6; i++) {
            n.part("gears", i);
            boolean reverse = i == 5;
            double w = 0.0115, other = reverse ? 0.0200 : 0.085 - own[i], teeth = 380;
            n.mat("steel", 0.2);
            gear(n, at[i] - w, at[i] + w, own[i] * scale, (int) (teeth * own[i]) + 8, reverse ? 0 : 14 / (own[i] / 0.045), 0.024, 1);
            n.push();
            n.translate(0, lay, 0);
            n.rotateZ(4);
            n.mat("steel_light", 0.2);
            gear(n, at[i] - w, at[i] + w, other * scale, (int) (teeth * other) + 8, reverse ? 0 : -14 / (other / 0.045), 0.018, 1);
            n.pop();
            if (reverse) { // turned the other way round by a wheel between them
                n.push();
                n.translate(0.052, -0.066, 0);
                n.mat("steel_light", 0.2);
                gear(n, at[i] - w, at[i] + w, 0.022, 14, 0, 0.009, 1);
                n.pop();
            } else {
                // the fine teeth and the cone that a synchroniser takes hold of
                double side = i == 0 || i == 2 ? -1 : 1;
                n.mat("steel_light", 0.1);
                n.shell(28, at[i] + (side > 0 ? w : -w - 0.004), 0.026, at[i] + (side > 0 ? w : -w - 0.004), 0.038, at[i] + (side > 0 ? w + 0.004 : -w), 0.038, at[i] + (side > 0 ? w + 0.004 : -w), 0.026);
            }
        }
        double[] hubs = {0.406, 0.560, 0.302};
        for (int i = 0; i < 3; i++) {
            n.part("synchro", i);
            double z = hubs[i];
            n.mat("steel_light", 0.2);
            n.shell(32, z - 0.010, 0.029, z - 0.010, 0.046, z - 0.004, 0.046, z - 0.004, 0.041, z + 0.004, 0.041, z + 0.004, 0.046, z + 0.010, 0.046, z + 0.010, 0.029);
            n.mat("brass", 0.1);
            n.shell(32, z - 0.015, 0.034, z - 0.015, 0.0425, z - 0.011, 0.0425, z - 0.011, 0.034);
            n.shell(32, z + 0.011, 0.034, z + 0.011, 0.0425, z + 0.015, 0.0425, z + 0.015, 0.034);
        }
        for (int i = 0; i < 3; i++) {
            n.part("fork", i);
            fork(n, (i - 1) * 0.024, 0.098, hubs[i], 0.0425, 0.262, 0.585);
        }
        n.part("clutch");
        clutch(n, 0.712, 0.112);
        return new Mesh[]{b.mesh, couplings(false, false), n.mesh};
    }

    /** A fork in the groove of its sleeve, and the rail that it slides on. */
    private static void fork(EngineBuilder n, double x, double y, double z, double r, double z0, double z1) {
        n.mat("steel_light", 0.1);
        n.rod(v(x, y, z0), v(x, y, z1), 0.0065, 10, true);
        n.mat("brass", 0.2);
        n.rod(v(x, y, z - 0.012), v(x, y, z + 0.012), 0.0115, 12, true);
        n.box(x * 0.6 - 0.007, r + 0.004, z - 0.0032, x * 0.6 + 0.007, y - 0.006, z + 0.0032);
        for (int i = 0; i < 9; i++) {
            double a = Math.toRadians(0 + 180.0 * i / 9), c = Math.toRadians(180.0 * (i + 1) / 9);
            n.beam(v((r + 0.004) * Math.cos(a), (r + 0.004) * Math.sin(a), 0), v((r + 0.004) * Math.cos(c), (r + 0.004) * Math.sin(c), 0), 0.009, z - 0.0032, z + 0.0032, 0.003);
        }
    }

    /** The plate with its two linings, on springs. */
    private static void clutch(EngineBuilder n, double z, double r) {
        n.mat("steel", 0.2);
        n.shell(36, z - 0.0015, 0.018, z - 0.0015, r - 0.01, z + 0.0015, r - 0.01, z + 0.0015, 0.018);
        n.mat("copper", 0.2);
        for (int s = -1; s <= 1; s += 2) {
            double a = z + s * 0.0015, c = z + s * 0.0055;
            n.shell(36, Math.min(a, c), 0.62 * r, Math.min(a, c), r, Math.max(a, c), r, Math.max(a, c), 0.62 * r, Math.min(a, c), 0.62 * r);
        }
        n.mat("bore", 0.1);
        for (int i = 0; i < 20; i++) {
            n.around(18 * i);
            n.box(0.63 * r, -0.0011, z - 0.0058, 0.99 * r, 0.0011, z + 0.0058);
            n.pop();
        }
        n.mat("steel_light", 0.1);
        n.turned(18, z - 0.014, 0.023, z + 0.012, 0.023);
        for (int i = 0; i < 6; i++) {
            n.around(60 * i);
            n.mat("engine_black", 0.1);
            n.rod(v(0.044, -0.011, z), v(0.044, 0.011, z), 0.0072, 8, true);
            n.pop();
        }
    }

    /** With the teeth for the starter, and the cover that presses the clutch against it. */
    private static void flywheel(EngineBuilder b, double z, double r, double y) {
        b.push();
        b.translate(0, y, 0);
        b.mat("steel", 0.3);
        gear(b, z + 0.004, z + 0.014, r, 78, 0, 0.6 * r, 1);
        b.turned(40, z - 0.010, 0.86 * r, z + 0.004, 0.90 * r, z + 0.018, 0.90 * r, z + 0.022, 0.84 * r, z + 0.022, 0.3 * r);
        for (int i = 0; i < 6; i++) {
            b.around(60 * i);
            b.mat("bore", 0.1);
            b.rod(v(0.62 * r, 0, z + 0.0215), v(0.62 * r, 0, z + 0.0226), 0.012, 12, true);
            b.pop();
        }
        // the cover, with the fingers of its spring
        b.mat("engine_black", 0.3);
        b.shell(32, z - 0.048, 0.045, z - 0.046, 0.40 * r, z - 0.040, 0.74 * r, z - 0.012, 0.80 * r, z - 0.010, 0.84 * r);
        b.mat("steel_light", 0.2);
        for (int i = 0; i < 18; i++) {
            b.around(20 * i);
            b.box(0.026, -0.0035, z - 0.053, 0.068, 0.0035, z - 0.050);
            b.pop();
        }
        b.pop();
    }

    // ------------------------------------------------------------------ sequential

    /** A Hewland: a magnesium box with straight-cut gears, whose cluster comes out behind one cover, and the barrel that moves the dogs. */
    private static Mesh[] sequential() {
        double lay = -0.112;
        double[][] box = roundedRect(0, -0.050, 0.270, 0.345, 0.045), rim = roundedRect(0, -0.050, 0.290, 0.365, 0.052), rib = roundedRect(0, -0.050, 0.282, 0.357, 0.049);
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("gearcase");
        b.mat("magnesium", 0.4);
        band(b, box, 0.330, 0.640, 0);
        band(b, rim, 0.322, 0.336, 0);
        band(b, rim, 0.632, 0.644, 0);
        for (int s = -1; s <= 1; s += 2) {
            double x0 = s > 0 ? 0.130 : -0.143, x1 = s > 0 ? 0.143 : -0.130;
            for (int i = 0; i < 6; i++) {
                b.box(x0, -0.200, 0.372 + 0.046 * i, x1, 0.100, 0.377 + 0.046 * i);
            }
            for (double y : new double[]{-0.130, -0.050, 0.030}) {
                b.box(x0, y - 0.003, 0.336, x1, y + 0.003, 0.632);
            }
        }
        // the lid over the barrel
        b.mat("magnesium", 0.3);
        b.casting(0.060, 0.135, 0.120, 0.034, 0.012, 0.350, 0.600);
        for (int s = 0; s < 2; s++) {
            for (int i = 0; i < 4; i++) {
                b.mat("steel", 0.1);
                b.rod(v(0.012 + 0.096 * s, 0.152, 0.362 + 0.0753 * i), v(0.012 + 0.096 * s, 0.158, 0.362 + 0.0753 * i), 0.0052, 6, true);
            }
        }
        // where it is bolted into the frame
        for (int s = -1; s <= 1; s += 2) {
            for (double z : new double[]{0.350, 0.612}) {
                b.mat("magnesium", 0.2);
                b.casting(s * 0.082, 0.132, 0.036, 0.034, 0.008, z - 0.014, z + 0.014);
                b.mat("steel_light", 0.1);
                b.rod(v(s * 0.082, 0.146, z), v(s * 0.082, 0.156, z), 0.0085, 12, true);
            }
        }
        plug(b, v(-0.136, -0.150, 0.490), v(-1, 0, 0), 0.013);
        b.plate(0.1435, 0.045, 0.450, 0.500, 0.030, 1);

        b.part("cover");
        double[][] end = pill(-1e-4, 0.070, 1e-4, 0.070), wide = pill(lay, 0.105, 0.030, 0.108);
        b.mat("magnesium", 0.4);
        band(b, rim, 0.306, 0.322, 0);
        b.studs(within(rim, 0.007), 22, 0.306, 0.0060, -0.007);
        b.loft(new double[][][]{end, end, wide, wide}, new double[]{0.200, 0.226, 0.276, 0.308}, true, false);
        b.mat("alu_smooth", 0.2);
        b.shell(28, 0.192, 0.050, 0.192, 0.070, 0.204, 0.074, 0.204, 0.060);
        for (int i = 0; i < 8; i++) {
            b.around(45 * i + 22);
            b.mat("magnesium", 0.2);
            b.plate(new double[][]{{0.066, 0.212}, {0.112, 0.290}, {0.112, 0.306}, {0.060, 0.306}}, v(1, 0, 0), v(0, 0, 1), 0.006);
            b.pop();
        }

        // the ratchet: every pull turns the barrel by one gear
        b.part("ratchet");
        b.mat("alu_smooth", 0.2);
        b.push();
        b.translate(0.100, 0.092, 0);
        b.turned(24, 0.268, 0.034, 0.272, 0.038, 0.306, 0.038);
        b.bolts(0.268, 0.029, 5, 0.0042, -0.005);
        b.mat("steel", 0.1);
        b.turned(12, 0.240, 0.011, 0.268, 0.011);
        b.mat("steel_light", 0.2);
        b.beam(v(0, 0, 0), v(0.055, 0.050, 0), 0.018, 0.244, 0.253, 0.016);
        b.mat("steel", 0.1);
        b.rod(v(0.055, 0.050, 0.236), v(0.055, 0.050, 0.258), 0.0075, 10, true);
        b.mat("motor_red", 0.1);
        b.rod(v(0.055, 0.050, 0.224), v(0.055, 0.050, 0.237), 0.0120, 12, true);
        b.pop();

        b.part("bell");
        bell(b, "magnesium", pill(lay, 0.105, 0.010, 0.120), -0.010, 0.186, 0.644, 0.806, 12);

        b.part("oil_pump");
        b.mat("alu", 0.2);
        b.push();
        b.translate(-0.085, -0.150, 0);
        b.turned(20, 0.222, 0.030, 0.228, 0.036, 0.270, 0.036, 0.276, 0.044, 0.306, 0.044);
        b.bolts(0.276, 0.0405, 6, 0.0038, -0.005);
        b.pop();
        b.mat("engine_black", 0.2);
        b.rod(v(0.080, -0.150, 0.215), v(0.080, -0.150, 0.300), 0.033, 20, true);
        b.mat("alu_smooth", 0.1);
        b.rod(v(0.080, -0.150, 0.294), v(0.080, -0.150, 0.310), 0.038, 20, true);

        // hoses of the oil cooler: red fittings in, blue ones out, as on any racing car
        b.part("piping");
        for (int s = 0; s < 2; s++) {
            double y = s == 0 ? -0.165 : -0.095;
            b.mat(s == 0 ? "motor_blue" : "motor_red", 0.1);
            b.rod(v(-0.134, y, 0.560), v(-0.156, y, 0.560), 0.0145, 6, true);
            b.rod(v(-0.156, y, 0.560), v(-0.168, y, 0.560), 0.0120, 12, true);
            b.mat("harness", 0.2);
            b.pipe(0.0095, 9, true, v(-0.164, y, 0.560), v(-0.190, y, 0.555), v(-0.188, y + 0.020, 0.480), v(-0.182, y + 0.060, 0.380), v(-0.176, y + 0.085, 0.300));
        }
        sensor(b, v(0.100, 0.130, 0.602), v(0, 0, 1), v(0.100, 0.140, 0.650), v(0.040, 0.176, 0.640), v(-0.040, 0.168, 0.560), v(-0.050, 0.166, 0.400), v(-0.052, 0.140, 0.320));
        b.part("flywheel");
        flywheel(b, 0.735, 0.160, 0);

        EngineBuilder n = EngineBuilder.onAxis();
        n.part("mainshaft");
        n.mat("steel_light", 0.2);
        n.turned(18, 0.235, 0.024, 0.300, 0.024, 0.300, 0.030, 0.586, 0.030);
        n.turned(18, 0.588, 0.028, 0.650, 0.028, 0.650, 0.021, 0.700, 0.021, 0.700, 0.016, 0.728, 0.016);
        bearing(n, 0.292, 0.024, 0.058);
        bearing(n, 0.638, 0.028, 0.060);
        n.part("layshaft");
        n.push();
        n.translate(0, lay, 0);
        n.mat("steel_light", 0.2);
        n.turned(18, 0.284, 0.018, 0.300, 0.018, 0.300, 0.024, 0.626, 0.024, 0.626, 0.018, 0.642, 0.018);
        bearing(n, 0.291, 0.018, 0.044);
        bearing(n, 0.636, 0.018, 0.044);
        n.pop();
        double[] at = {0.606, 0.322, 0.370, 0.418, 0.466, 0.514, 0.562}, own = {0.0448, 0.0740, 0.0656, 0.0586, 0.0531, 0.0484, 0.0448};
        for (int i = 0; i < 7; i++) {
            n.part("gears", i);
            double w = 0.0095, other = 0.112 - own[i];
            n.mat("steel", 0.2);
            gear(n, at[i] - w, at[i] + w, own[i], (int) (330 * own[i]) + 5, 0, 0.028, 1);
            n.push();
            n.translate(0, lay, 0);
            n.rotateZ(5);
            n.mat("steel_light", 0.2);
            gear(n, at[i] - w, at[i] + w, other, (int) (330 * other) + 5, 0, 0.022, 1);
            n.pop();
        }
        double[] rings = {0.346, 0.442, 0.538};
        for (int i = 0; i < 3; i++) {
            n.part("dog", i);
            double z = rings[i];
            n.mat("steel_light", 0.2);
            n.shell(32, z - 0.0085, 0.032, z - 0.0085, 0.046, z - 0.0035, 0.046, z - 0.0035, 0.041, z + 0.0035, 0.041, z + 0.0035, 0.046, z + 0.0085, 0.046, z + 0.0085, 0.032);
            for (int k = 0; k < 6; k++) { // the dogs: square teeth on both faces
                n.around(60 * k);
                n.mat("steel", 0.1);
                n.box(0.034, -0.0055, z - 0.0125, 0.044, 0.0055, z + 0.0125);
                n.pop();
            }
        }
        for (int i = 0; i < 3; i++) {
            n.part("fork", i);
            fork(n, 0.030 - 0.022 * i, 0.088, rings[i], 0.0425, 0.312, 0.632);
        }
        // the barrel, with the winding grooves that move the forks to and fro
        n.part("barrel");
        n.push();
        n.translate(0.100, 0.092, 0);
        n.mat("alu_smooth", 0.2);
        n.turned(26, 0.306, 0.012, 0.314, 0.012, 0.314, 0.026, 0.600, 0.026, 0.600, 0.012, 0.632, 0.012);
        n.mat("bore", 0.1);
        for (double z : rings) {
            for (int k = 0; k < 24; k++) {
                double a = 15 * k, shift = 0.009 * Math.signum(Math.sin(Math.toRadians(2 * a))) * (k % 3 == 0 ? 0.5 : 1);
                n.around(a);
                n.box(0.0245, -0.0040, z + shift - 0.0035, 0.0266, 0.0040, z + shift + 0.0035);
                n.pop();
            }
        }
        n.pop();
        n.part("clutch");
        clutch(n, 0.712, 0.100);
        return new Mesh[]{b.mesh, couplings(false, false), n.mesh};
    }

    // ------------------------------------------------------------------ automatic

    /** ZF 6HP26: the converter in its bell, planetary sets and clutches in one line, and the brains in the oil below. */
    private static Mesh[] automatic() {
        EngineBuilder b = EngineBuilder.onAxis();
        double[][] body = pill(-0.045, 0.142, 0.0, 0.140), rib = pill(-0.045, 0.1475, 0.0, 0.1455), small = pill(-0.030, 0.105, 0, 0.108);
        b.part("gearcase");
        b.mat("alu", 0.4);
        b.loft(new double[][][]{small, body, body}, new double[]{0.290, 0.350, 0.640}, true, true);
        for (int i = 0; i < 7; i++) {
            band(b, rib, 0.366 + 0.038 * i, 0.372 + 0.038 * i, 0);
        }
        for (int a : new int[]{8, 40, 72, 108, 140, 172}) {
            b.around(a);
            b.box(0.130, -0.0035, 0.352, 0.1465, 0.0035, 0.636);
            b.pop();
        }
        // the rail that the pan is bolted to
        b.casting(0, -0.178, 0.330, 0.030, 0.012, 0.300, 0.632);
        b.plate(-0.1490, -0.040, 0.500, 0.545, 0.030, -1);

        b.part("tail");
        b.mat("alu", 0.4);
        double[][] end = pill(-1e-4, 0.070, 1e-4, 0.070);
        b.loft(new double[][][]{end, end, small}, new double[]{0.200, 0.228, 0.286}, true, true);
        band(b, pill(-0.030, 0.115, 0, 0.118), 0.278, 0.291, 0);
        b.studs(pill(-0.030, 0.111, 0, 0.114), 12, 0.278, 0.0060, -0.007);
        b.mat("rubber", 0.1);
        b.shell(24, 0.193, 0.049, 0.193, 0.060, 0.201, 0.062);
        b.part("bell");
        bell(b, "alu", body, -0.010, 0.205, 0.640, 0.806, 12);

        b.part("sump");
        b.mat("black", 0.4);
        b.casting(0, -0.200, 0.336, 0.014, 0.010, 0.296, 0.636);
        double[][] top = roundedRect(0, -0.215, 0.300, 0.030, 0.014);
        b.loft(new double[][][]{top, top}, new double[]{0.310, 0.622}, true, true);
        b.casting(0, -0.245, 0.270, 0.046, 0.016, 0.330, 0.560);
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 7; i++) {
                b.mat("steel", 0.1);
                b.rod(v(s * 0.158, -0.207, 0.316 + 0.050 * i), v(s * 0.158, -0.214, 0.316 + 0.050 * i), 0.0058, 6, true);
            }
        }
        for (int i = 0; i < 6; i++) {
            b.mat("black", 0.2);
            b.box(-0.110 + 0.044 * i - 0.003, -0.272, 0.340, -0.110 + 0.044 * i + 0.003, -0.266, 0.550);
        }
        b.mat("steel_light", 0.1);
        b.rod(v(0.080, -0.266, 0.590), v(0.080, -0.226, 0.590), 0.011, 6, true);

        b.part("piping");
        // the plug of the harness, and the two pipes to the cooler
        b.mat("black", 0.1);
        b.rod(v(0.138, -0.105, 0.585), v(0.178, -0.105, 0.585), 0.024, 18, true);
        b.rod(v(0.178, -0.105, 0.585), v(0.196, -0.105, 0.585), 0.019, 16, true);
        b.mat("harness", 0.2);
        loose(b, 0.0125, v(0.192, -0.105, 0.585), v(0.212, -0.105, 0.580), v(0.206, -0.050, 0.520), v(0.190, 0.020, 0.420), v(0.170, 0.060, 0.330));
        for (int s = 0; s < 2; s++) {
            b.mat("brass", 0.1);
            b.rod(v(-0.140, -0.075 - 0.045 * s, 0.360), v(-0.162, -0.075 - 0.045 * s, 0.360), 0.0115, 6, true);
            b.mat("steel_light", 0.2);
            b.pipe(0.0075, 8, true, v(-0.158, -0.075 - 0.045 * s, 0.360), v(-0.182, -0.075 - 0.045 * s, 0.362), v(-0.184, -0.070 - 0.040 * s, 0.450),
                v(-0.186, -0.060 - 0.030 * s, 0.600), v(-0.205, -0.040 - 0.030 * s, 0.640));
        }
        // the lever of the parking lock
        b.part("park_lever");
        b.mat("steel_light", 0.2);
        b.rod(v(-0.134, 0.030, 0.455), v(-0.166, 0.030, 0.455), 0.0085, 10, true);
        b.mat("steel", 0.2);
        b.box(-0.166, -0.030, 0.447, -0.160, 0.040, 0.463);
        b.rod(v(-0.176, -0.022, 0.455), v(-0.158, -0.022, 0.455), 0.0062, 8, true);
        b.mat("cable", 0.1);
        b.pipe(0.0050, 7, true, v(-0.176, -0.022, 0.455), v(-0.178, -0.022, 0.400), v(-0.170, 0.010, 0.330), v(-0.140, 0.040, 0.262));

        b.part("mount");
        b.mat("engine_black", 0.3);
        b.box(-0.170, -0.172, 0.232, 0.170, -0.160, 0.276);
        b.box(-0.035, -0.160, 0.238, 0.035, -0.108, 0.270);
        for (int s = -1; s <= 1; s += 2) {
            b.mat("rubber", 0.1);
            b.rod(v(s * 0.135, -0.200, 0.254), v(s * 0.135, -0.172, 0.254), 0.022, 14, true);
            b.mat("steel", 0.1);
            b.rod(v(s * 0.135, -0.206, 0.254), v(s * 0.135, -0.200, 0.254), 0.027, 14, true);
        }

        EngineBuilder n = EngineBuilder.onAxis();
        n.part("mainshaft");
        n.mat("steel_light", 0.2);
        n.turned(18, 0.235, 0.026, 0.300, 0.026, 0.300, 0.040, 0.310, 0.040, 0.310, 0.022, 0.640, 0.022, 0.640, 0.016, 0.700, 0.016);
        bearing(n, 0.246, 0.026, 0.056);
        // the wheel with the big teeth that the pawl of P falls into
        n.mat("steel", 0.2);
        gear(n, 0.268, 0.282, 0.068, 9, 0, 0.028, 1);
        double[] sets = {0.350, 0.430, 0.470};
        for (int i = 0; i < 3; i++) {
            n.part("planets", i);
            planets(n, sets[i] - 0.010, sets[i] + 0.010, i == 1 ? 0.042 : 0.036, 0.092, i == 0 ? 4 : 3, i == 1 ? 24 : 20, 0.023);
        }
        double[] packs = {0.385, 0.505, 0.530, 0.555, 0.580};
        for (int i = 0; i < 5; i++) {
            n.part("clutch", i);
            double r = i == 0 ? 0.118 : 0.120 - 0.006 * (i % 2);
            for (int k = 0; k < 4; k++) { // steel and lined plates in turn
                double z = packs[i] - 0.0085 + 0.0050 * k;
                n.mat(k % 2 == 0 ? "copper" : "steel_light", 0.2);
                n.shell(32, z, 0.070, z, k % 2 == 0 ? r - 0.006 : r, z + 0.0030, k % 2 == 0 ? r - 0.006 : r, z + 0.0030, 0.070, z, 0.070);
            }
            n.mat("steel", 0.2);
            for (int k = 0; k < 12; k++) {
                n.around(30 * k);
                n.box(r - 0.001, -0.007, packs[i] - 0.011, r + 0.003, 0.007, packs[i] + 0.012);
                n.pop();
            }
        }
        n.part("oil_pump");
        n.mat("alu_smooth", 0.2);
        n.shell(36, 0.606, 0.024, 0.606, 0.120, 0.618, 0.130, 0.632, 0.130, 0.632, 0.060, 0.660, 0.046, 0.660, 0.024);
        n.bolts(0.632, 0.120, 10, 0.0055, 0.006);
        n.part("converter");
        n.mat("steel", 0.3);
        n.shell(40, 0.660, 0.034, 0.668, 0.040, 0.668, 0.075, 0.672, 0.120, 0.688, 0.158, 0.706, 0.170, 0.724, 0.172);
        n.mat("steel_light", 0.3);
        n.shell(40, 0.724, 0.172, 0.727, 0.175, 0.730, 0.172);
        n.mat("steel", 0.3);
        n.shell(40, 0.730, 0.172, 0.748, 0.164, 0.758, 0.140, 0.762, 0.060, 0.762, 0.0);
        for (int i = 0; i < 6; i++) {
            n.around(60 * i);
            n.mat("steel_light", 0.1);
            n.box(0.128, -0.018, 0.752, 0.158, 0.018, 0.768);
            n.pop();
        }
        n.part("valve_body");
        n.mat("alu", 0.3);
        n.casting(0, -0.196, 0.220, 0.016, 0.004, 0.350, 0.600);
        n.mat("alu_smooth", 0.3);
        n.casting(0, -0.214, 0.206, 0.018, 0.004, 0.358, 0.592);
        for (int i = 0; i < 7; i++) {
            n.mat(i % 2 == 0 ? "motor_blue" : "black", 0.1);
            n.rod(v(0.100, -0.212, 0.376 + 0.033 * i), v(0.128, -0.212, 0.376 + 0.033 * i), 0.0105, 12, true);
            n.mat("bore", 0.1);
            n.box(-0.090, -0.2236, 0.374 + 0.033 * i, 0.070, -0.2228, 0.380 + 0.033 * i);
        }
        n.part("control_unit");
        n.mat("electronics", 0.3);
        n.casting(-0.030, -0.232, 0.130, 0.016, 0.004, 0.380, 0.545);
        n.mat("black", 0.1);
        n.casting(-0.030, -0.243, 0.060, 0.010, 0.003, 0.400, 0.470);
        return new Mesh[]{b.mesh, couplings(false, false), n.mesh};
    }

    // ------------------------------------------------------------------ belt

    /** Jatco JF011E: a belt of steel links between two pairs of cones. */
    private static Mesh[] cvt() {
        double px = 0.060, py = 0.085, lean = Math.toDegrees(Math.atan2(px, py)), half = Math.hypot(px, py), belt = 0.455;
        EngineBuilder b = EngineBuilder.onAxis();
        double[][] body = pill(-half, 0.112, half, 0.112), rib = pill(-half, 0.118, half, 0.118), joint = pill(-half, 0.124, half, 0.124);
        b.part("gearcase");
        b.push();
        b.rotateZ(-lean);
        b.mat("alu", 0.4);
        band(b, body, 0.372, 0.620, 0);
        band(b, joint, 0.366, 0.379, 0);
        band(b, joint, 0.612, 0.624, 0);
        for (double z : new double[]{0.420, 0.466, 0.512, 0.558}) {
            band(b, rib, z - 0.003, z + 0.003, 0);
        }
        b.pop();
        b.mat("alu", 0.3);
        b.casting(-0.020, -0.150, 0.250, 0.110, 0.020, 0.385, 0.606);
        b.casting(-0.020, -0.200, 0.290, 0.016, 0.008, 0.376, 0.616);
        b.plate(0.1520, 0.125, 0.470, 0.515, 0.030, 1);

        b.part("cover");
        b.mat("alu", 0.4);
        b.push();
        b.rotateZ(-lean);
        band(b, joint, 0.352, 0.366, 0);
        b.studs(pill(-half, 0.118, half, 0.118), 18, 0.352, 0.0060, -0.007);
        double[][] dome = pill(-half, 0.092, half, 0.092);
        b.loft(new double[][][]{dome, body}, new double[]{0.292, 0.354}, true, false);
        for (int s = -1; s <= 1; s += 2) { // the ends of the two shafts stand out
            b.push();
            b.translate(0, s * half, 0);
            b.mat("alu_smooth", 0.2);
            b.turned(24, 0.276, 0.036, 0.281, 0.042, 0.296, 0.044);
            b.bolts(0.281, 0.037, 5, 0.0038, -0.004);
            b.mat("alu", 0.2);
            for (int i = 0; i < 10; i++) {
                b.around(36 * i);
                b.box(0.043, -0.0028, 0.285, 0.088, 0.0028, 0.297);
                b.pop();
            }
            b.pop();
        }
        b.pop();
        b.mat("alu", 0.3);
        b.turned(28, 0.198, 0.066, 0.204, 0.070, 0.255, 0.074, 0.296, 0.092);
        b.mat("rubber", 0.1);
        b.shell(24, 0.192, 0.049, 0.192, 0.060, 0.199, 0.062);

        b.part("bell");
        double[][] from = pill(-0.030, 0.150, 0.030, 0.150);
        bell(b, "alu", from, 0, 0.200, 0.624, 0.806, 12);

        b.part("sump");
        b.mat("engine_black", 0.4);
        b.casting(-0.020, -0.214, 0.296, 0.010, 0.004, 0.372, 0.620);
        b.casting(-0.020, -0.234, 0.250, 0.036, 0.016, 0.396, 0.596);
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 5; i++) {
                b.mat("steel", 0.1);
                b.rod(v(-0.020 + s * 0.139, -0.219, 0.388 + 0.054 * i), v(-0.020 + s * 0.139, -0.226, 0.388 + 0.054 * i), 0.0056, 6, true);
            }
        }
        plug(b, v(-0.020, -0.252, 0.500), v(0, -1, 0), 0.010);

        b.part("cooler");
        b.mat("alu_smooth", 0.2);
        for (int i = 0; i < 8; i++) {
            b.casting(-0.115, 0.080 + 0.0115 * i, 0.105, 0.0085, 0.003, 0.440, 0.560);
        }
        b.casting(-0.115, 0.118, 0.090, 0.085, 0.006, 0.446, 0.554);
        b.mat("alu", 0.2);
        b.casting(-0.110, 0.062, 0.110, 0.030, 0.008, 0.450, 0.550);

        b.part("piping");
        for (int s = 0; s < 2; s++) {
            b.mat("steel_light", 0.1);
            b.rod(v(-0.115 + 0.040 * s, 0.158, 0.470), v(-0.115 + 0.040 * s, 0.180, 0.470), 0.0090, 10, true);
            b.mat("rubber", 0.1);
            b.pipe(0.0105, 9, true, v(-0.115 + 0.040 * s, 0.172, 0.470), v(-0.115 + 0.040 * s, 0.212, 0.470), v(-0.105 + 0.040 * s, 0.216, 0.560), v(-0.120 + 0.040 * s, 0.205, 0.640));
        }
        b.mat("black", 0.1);
        b.rod(v(0.150, 0.010, 0.560), v(0.182, 0.004, 0.560), 0.021, 16, true);
        b.mat("harness", 0.2);
        loose(b, 0.0110, v(0.178, 0.005, 0.560), v(0.205, 0.000, 0.555), v(0.212, 0.030, 0.480), v(0.205, 0.080, 0.390), v(0.180, 0.110, 0.330));

        EngineBuilder n = EngineBuilder.onAxis();
        n.part("mainshaft", 0);
        n.mat("steel_light", 0.2);
        n.turned(16, 0.235, 0.026, 0.280, 0.026, 0.280, 0.020, 0.340, 0.020);
        bearing(n, 0.250, 0.026, 0.054);
        n.part("mainshaft", 1);
        n.mat("steel_light", 0.2);
        n.turned(16, 0.570, 0.020, 0.660, 0.020, 0.660, 0.016, 0.700, 0.016);
        bearing(n, 0.572, 0.020, 0.044);
        double[] first = {px, py}, second = {-px, -py};
        double[][] places = {first, second};
        double[] radius = {0.050, 0.062};
        for (int i = 0; i < 2; i++) {
            n.part("variator", i);
            n.push();
            n.translate(places[i][0], places[i][1], 0);
            n.mat("steel_light", 0.3);
            n.turned(16, 0.300, 0.019, 0.606, 0.019);
            double r = radius[i], gap = 0.0125, slope = 0.194;
            for (int s = -1; s <= 1; s += 2) {
                double inner = belt + s * (gap + (0.026 - r) * slope), outer = belt + s * (gap + (0.090 - r) * slope), back = belt + s * 0.040;
                if (s < 0) {
                    n.shell(36, back - 0.012, 0.026, back - 0.012, 0.056, back, 0.066, back + 0.002, 0.090, outer, 0.090, inner, 0.026);
                } else {
                    n.shell(36, inner, 0.026, outer, 0.090, back - 0.002, 0.090, back, 0.066, back + 0.012, 0.056, back + 0.012, 0.026);
                }
            }
            // the cylinder whose oil presses one cone towards the other
            double z = i == 0 ? belt - 0.082 : belt + 0.052;
            n.mat("steel", 0.3);
            n.turned(32, z, 0.060, z + 0.004, 0.076, z + 0.026, 0.078, z + 0.030, 0.070);
            n.pop();
        }
        n.part("belt");
        link(n, first, second, radius[0], radius[1], belt);
        for (int i = 0; i < 2; i++) { // to the first pair of cones and from the second
            n.part("gears", i);
            double z = i == 0 ? 0.592 : 0.318, own = i == 0 ? 0.0505 : 0.0610;
            n.push();
            n.translate(places[i][0], places[i][1], 0);
            n.mat("steel_light", 0.2);
            gear(n, z - 0.011, z + 0.011, half + 0.0025 - own, i == 0 ? 25 : 21, 12, 0.019, 1);
            n.pop();
            n.mat("steel", 0.2);
            gear(n, z - 0.011, z + 0.011, own, i == 0 ? 25 : 29, -12, 0.020, 1);
        }
        n.part("planets");
        planets(n, 0.612, 0.628, 0.030, 0.074, 4, 20, 0.021);
        n.part("oil_pump");
        n.mat("alu_smooth", 0.2);
        n.shell(32, 0.642, 0.024, 0.642, 0.110, 0.654, 0.110, 0.654, 0.050, 0.664, 0.040, 0.664, 0.024);
        n.bolts(0.654, 0.100, 8, 0.0052, 0.006);
        n.part("converter");
        n.mat("steel", 0.3);
        n.shell(40, 0.668, 0.034, 0.672, 0.075, 0.676, 0.115, 0.690, 0.145, 0.706, 0.156, 0.722, 0.158);
        n.mat("steel_light", 0.3);
        n.shell(40, 0.722, 0.158, 0.725, 0.161, 0.728, 0.158);
        n.mat("steel", 0.3);
        n.shell(40, 0.728, 0.158, 0.746, 0.150, 0.758, 0.128, 0.762, 0.055, 0.762, 0.0);
        for (int i = 0; i < 4; i++) {
            n.around(90 * i);
            n.mat("steel_light", 0.1);
            n.box(0.116, -0.018, 0.750, 0.145, 0.018, 0.768);
            n.pop();
        }
        n.part("valve_body");
        n.mat("alu", 0.3);
        n.casting(-0.020, -0.212, 0.190, 0.030, 0.004, 0.405, 0.588);
        for (int i = 0; i < 5; i++) {
            n.mat(i % 2 == 0 ? "motor_blue" : "black", 0.1);
            n.rod(v(0.070, -0.214, 0.424 + 0.036 * i), v(0.098, -0.214, 0.424 + 0.036 * i), 0.0100, 12, true);
        }
        return new Mesh[]{b.mesh, couplings(false, false), n.mesh};
    }

    /** The belt: hundreds of steel links on two bands, round a small circle and a large one. */
    private static void link(EngineBuilder n, double[] a, double[] c, double ra, double rc, double z) {
        double dx = c[0] - a[0], dy = c[1] - a[1], d = Math.hypot(dx, dy), to = Math.atan2(dy, dx), open = Math.acos((ra - rc) / d);
        java.util.List<double[]> path = new java.util.ArrayList<>();
        double pitch = 0.0052;
        // round a, over to c, round it, and back
        double wrapA = 2 * Math.PI - 2 * open, wrapC = 2 * open, straight = Math.sqrt(d * d - (ra - rc) * (ra - rc));
        walk(path, wrapA * ra, pitch, s -> new double[]{a[0] + ra * Math.cos(to + open + s / ra), a[1] + ra * Math.sin(to + open + s / ra), to + open + s / ra});
        double from = to - open;
        walk(path, straight, pitch, s -> new double[]{a[0] + ra * Math.cos(from) - s * Math.sin(from), a[1] + ra * Math.sin(from) + s * Math.cos(from), from});
        walk(path, wrapC * rc, pitch, s -> new double[]{c[0] + rc * Math.cos(from + s / rc), c[1] + rc * Math.sin(from + s / rc), from + s / rc});
        double back = to + open;
        walk(path, straight, pitch, s -> new double[]{c[0] + rc * Math.cos(back) - s * Math.sin(back), c[1] + rc * Math.sin(back) + s * Math.cos(back), back});
        int i = 0;
        for (double[] p : path) {
            n.push();
            n.translate(p[0], p[1], 0);
            n.rotateZ(Math.toDegrees(p[2]));
            n.mat(i++ % 2 == 0 ? "steel" : "steel_light", 0.1);
            n.box(-0.0045, -0.0024, z - 0.0125, 0.0035, 0.0024, z + 0.0125);
            n.pop();
        }
    }

    private static void walk(java.util.List<double[]> path, double length, double pitch, java.util.function.DoubleFunction<double[]> at) {
        int count = (int) Math.round(length / pitch);
        for (int i = 0; i < count; i++) {
            path.add(at.apply(length * (i + 0.5) / count));
        }
    }

    // ------------------------------------------------------------------ planetary

    /** The nose case of a Double Wasp: wheels that run round a fixed one between the crankshaft and the propeller. */
    private static Mesh[] planetary() {
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("gearcase");
        b.mat("paint_grey", 0.5);
        b.shell(44, 0.214, 0.050, 0.214, 0.078, 0.236, 0.090, 0.290, 0.112, 0.350, 0.152, 0.410, 0.196, 0.470, 0.224, 0.540, 0.234, 0.548, 0.234);
        for (int i = 0; i < 12; i++) {
            b.around(30 * i);
            b.plate(new double[][]{{0.080, 0.222}, {0.124, 0.286}, {0.164, 0.346}, {0.206, 0.406}, {0.232, 0.466}, {0.240, 0.536}, {0.220, 0.536}, {0.200, 0.440}, {0.100, 0.290}},
                v(1, 0, 0), v(0, 0, 1), 0.007);
            b.pop();
        }
        b.shell(44, 0.536, 0.230, 0.536, 0.256, 0.550, 0.256, 0.550, 0.230);
        b.bolts(0.536, 0.247, 20, 0.0068, -0.009);
        b.push();
        b.around(15);
        b.plate(0.2050, -0.018, 0.440, 0.490, 0.036, 1);
        b.pop();
        b.pop();

        b.part("front_bearing");
        b.mat("alu_smooth", 0.3);
        b.shell(36, 0.194, 0.052, 0.194, 0.076, 0.202, 0.088, 0.214, 0.090, 0.222, 0.086);
        b.bolts(0.203, 0.081, 10, 0.0055, -0.007);
        b.mat("rubber", 0.1);
        b.shell(24, 0.193, 0.049, 0.193, 0.058, 0.198, 0.058);

        b.part("cover");
        b.mat("paint_grey", 0.5);
        b.shell(44, 0.550, 0.230, 0.550, 0.256, 0.562, 0.256, 0.562, 0.236, 0.600, 0.226, 0.650, 0.180, 0.700, 0.120, 0.740, 0.100, 0.800, 0.096, 0.804, 0.090, 0.804, 0.052);
        for (int i = 0; i < 10; i++) {
            b.around(36 * i + 18);
            b.plate(new double[][]{{0.240, 0.566}, {0.232, 0.606}, {0.186, 0.660}, {0.126, 0.712}, {0.104, 0.752}, {0.090, 0.752}, {0.110, 0.690}, {0.220, 0.566}}, v(1, 0, 0), v(0, 0, 1), 0.007);
            b.pop();
        }
        b.bolts(0.562, 0.247, 20, 0.0068, 0.008);

        // the governor of the propeller stands on top, the pump that takes the oil away hangs below
        b.part("governor");
        b.push();
        b.aim(v(0, 0.110, 0.330), norm(v(0, 1, -0.35)), v(1, 0, 0));
        b.mat("alu", 0.2);
        b.casting(0, 0, 0.080, 0.080, 0.012, 0.0, 0.045);
        b.turned(22, 0.045, 0.034, 0.105, 0.034, 0.110, 0.028);
        b.mat("alu_smooth", 0.1);
        b.casting(0, 0, 0.062, 0.062, 0.010, 0.045, 0.053);
        b.mat("engine_black", 0.1);
        b.turned(18, 0.108, 0.022, 0.136, 0.022, 0.140, 0.015);
        b.mat("steel_light", 0.1);
        b.beam(v(0, 0, 0), v(0.050, 0.012, 0), 0.010, 0.122, 0.127, 0.01);
        b.pop();
        b.part("oil_pump");
        b.mat("alu", 0.2);
        b.push();
        b.aim(v(0, -0.170, 0.420), norm(v(0, -1, -0.45)), v(1, 0, 0));
        b.casting(0, 0, 0.096, 0.070, 0.016, 0.0, 0.058);
        b.mat("alu_smooth", 0.2);
        b.casting(0, 0, 0.104, 0.078, 0.018, 0.058, 0.068);
        b.pop();
        plug(b, v(0, -0.241, 0.398), norm(v(0, -1, -0.45)), 0.010);

        b.part("piping");
        b.mat("steel_light", 0.2);
        b.pipe(0.0085, 9, false, v(0.045, -0.215, 0.405), v(0.105, -0.236, 0.392), v(0.176, -0.176, 0.390), v(0.226, -0.080, 0.440), v(0.262, -0.050, 0.520), v(0.264, -0.040, 0.590), v(0.224, -0.030, 0.612));
        b.pipe(0.0060, 8, false, v(-0.030, 0.165, 0.300), v(-0.075, 0.175, 0.300), v(-0.160, 0.150, 0.360), v(-0.222, 0.115, 0.440), v(-0.246, 0.104, 0.520), v(-0.246, 0.100, 0.590), v(-0.206, 0.086, 0.612));
        b.mat("steel", 0.1);
        for (double[] p : new double[][]{{0.224, -0.030, 0.612}, {-0.206, 0.086, 0.612}}) {
            double[] in = norm(v(-p[0], -p[1], 0));
            b.rod(add(p, scale(in, 0.026)), add(p, scale(in, -0.010)), 0.0130, 6, true);
        }

        EngineBuilder n = EngineBuilder.onAxis();
        n.part("mainshaft", 0);
        n.mat("steel_light", 0.3);
        n.turned(20, 0.235, 0.038, 0.330, 0.038, 0.345, 0.044, 0.352, 0.130, 0.360, 0.130, 0.360, 0.040, 0.420, 0.040);
        bearing(n, 0.252, 0.038, 0.076);
        bearing(n, 0.318, 0.038, 0.080);
        n.part("mainshaft", 1);
        n.mat("steel_light", 0.3);
        n.turned(20, 0.430, 0.040, 0.590, 0.040, 0.600, 0.052, 0.640, 0.044, 0.765, 0.044);
        bearing(n, 0.690, 0.044, 0.084);
        n.part("planets", 0);
        planets(n, 0.392, 0.418, 0.062, 0.146, 6, 24, 0.041);
        n.part("planets", 1);
        planets(n, 0.476, 0.508, 0.108, 0.196, 10, 42, 0.041);
        return new Mesh[]{b.mesh, couplings(false, false), n.mesh};
    }

    // ------------------------------------------------------------------ bevel

    /** A bevel gear on the axis that 'dir' points along, its teeth towards the middle of the box, where the axes meet. */
    private static void bevelGear(EngineBuilder n, double[] middle, double[] dir, double own, double other, double width, int teeth, double spiral, double hole) {
        n.push();
        n.aim(middle, dir, Math.abs(dir[0]) < 0.9 ? v(1, 0, 0) : v(0, 1, 0));
        n.mat("steel_light", 0.2);
        double shrink = 1 - width / Math.hypot(own, other);
        gear(n, other, other * shrink, own, teeth, spiral, hole, shrink);
        n.mat("steel", 0.2);
        n.turned(24, other, 0.80 * own, other + 0.010, 0.62 * own, other + 0.022, 1.25 * hole);
        n.pop();
    }

    /** The box at the end of a Bell 206's tail boom: the drive comes up from below here, and leaves in front. */
    private static Mesh[] bevel() {
        double[] middle = v(0, 0, 0.5);
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("gearcase");
        b.mat("magnesium", 0.3);
        b.turned(32, 0.352, 0.112, 0.400, 0.122, 0.470, 0.126, 0.560, 0.122, 0.596, 0.104, 0.612, 0.070);
        b.push();
        b.aim(middle, v(0, -1, 0), v(1, 0, 0));
        b.shell(30, 0.040, 0.092, 0.120, 0.090, 0.146, 0.082, 0.160, 0.082);
        b.pop();
        for (int i = 0; i < 7; i++) { // fins that carry the heat off
            double z = 0.392 + 0.028 * i;
            b.shell(32, z, 0.110, z, 0.141 - 0.0025 * Math.abs(i - 2), z + 0.005, 0.141 - 0.0025 * Math.abs(i - 2), z + 0.005, 0.110);
        }
        b.shell(30, 0.344, 0.100, 0.344, 0.128, 0.356, 0.128, 0.356, 0.100);
        // the glass that shows its oil, and the filler
        b.mat("steel_light", 0.1);
        b.rod(v(0, -0.020, 0.606), v(0, -0.020, 0.622), 0.030, 20, true);
        b.mat("screen", 0.1);
        b.rod(v(0, -0.020, 0.620), v(0, -0.020, 0.6232), 0.022, 20, true);
        b.mat("magnesium", 0.1);
        b.rod(v(0, 0.120, 0.470), v(0, 0.150, 0.470), 0.024, 16, true);
        b.mat("yellow", 0.1);
        b.rod(v(0, 0.150, 0.470), v(0, 0.166, 0.470), 0.026, 12, true);
        b.plate(0.1235, 0.018, 0.446, 0.470, 0.016, 1);

        b.part("quill", 0);
        b.mat("magnesium", 0.3);
        b.shell(30, 0.198, 0.050, 0.198, 0.068, 0.206, 0.074, 0.270, 0.078, 0.326, 0.100, 0.332, 0.128, 0.344, 0.128, 0.344, 0.100);
        for (int i = 0; i < 8; i++) {
            b.around(45 * i + 22.5);
            b.plate(new double[][]{{0.074, 0.214}, {0.120, 0.330}, {0.090, 0.330}, {0.072, 0.300}}, v(1, 0, 0), v(0, 0, 1), 0.006);
            b.pop();
        }
        b.bolts(0.332, 0.119, 8, 0.0062, -0.007);
        b.mat("rubber", 0.1);
        b.shell(24, 0.193, 0.049, 0.193, 0.058, 0.199, 0.058);
        b.part("quill", 1);
        b.push();
        b.aim(v(0, -0.5, 0.5), v(0, 1, 0), v(1, 0, 0));
        b.mat("magnesium", 0.3);
        b.shell(30, 0.198, 0.050, 0.198, 0.068, 0.206, 0.074, 0.262, 0.078, 0.300, 0.092, 0.306, 0.112, 0.320, 0.112, 0.342, 0.108, 0.342, 0.080);
        for (int i = 0; i < 8; i++) {
            b.around(45 * i + 22.5);
            b.plate(new double[][]{{0.074, 0.214}, {0.104, 0.304}, {0.080, 0.304}, {0.072, 0.280}}, v(1, 0, 0), v(0, 0, 1), 0.006);
            b.pop();
        }
        b.bolts(0.306, 0.104, 8, 0.0060, -0.007);
        b.mat("rubber", 0.1);
        b.shell(24, 0.193, 0.049, 0.193, 0.058, 0.199, 0.058);
        b.pop();

        b.part("mount");
        for (int s = -1; s <= 1; s += 2) {
            b.mat("magnesium", 0.2);
            b.box(s > 0 ? 0.100 : -0.180, -0.075, 0.560, s > 0 ? 0.180 : -0.100, -0.060, 0.600);
            b.box(s > 0 ? 0.090 : -0.110, -0.075, 0.520, s > 0 ? 0.110 : -0.090, 0.010, 0.600);
            b.mat("steel", 0.1);
            b.rod(v(s * 0.160, -0.086, 0.580), v(s * 0.160, -0.050, 0.580), 0.0085, 6, true);
        }
        b.part("piping"); // the magnet that catches chips, and its wire
        sensor(b, v(0.080, -0.072, 0.520), norm(v(0.75, -0.6, 0.2)), v(0.135, -0.120, 0.545), v(0.115, -0.170, 0.580), v(0.060, -0.200, 0.600), v(0.030, -0.250, 0.606));

        EngineBuilder n = EngineBuilder.onAxis();
        n.part("mainshaft", 0);
        n.mat("steel_light", 0.2);
        n.turned(18, 0.235, 0.030, 0.360, 0.030, 0.360, 0.036, 0.455, 0.036);
        bearing(n, 0.250, 0.030, 0.062);
        bearing(n, 0.330, 0.030, 0.066);
        n.part("mainshaft", 1);
        n.push();
        n.aim(v(0, -0.5, 0.5), v(0, 1, 0), v(1, 0, 0));
        n.mat("steel_light", 0.2);
        n.turned(18, 0.235, 0.028, 0.330, 0.028, 0.330, 0.032, 0.415, 0.032);
        bearing(n, 0.250, 0.028, 0.062);
        bearing(n, 0.318, 0.028, 0.066);
        n.pop();
        n.part("bevels");
        bevelGear(n, middle, v(0, 0, -1), 0.086, 0.054, 0.034, 35, 16, 0.026);
        bevelGear(n, middle, v(0, -1, 0), 0.054, 0.086, 0.034, 22, -25, 0.020);
        return new Mesh[]{b.mesh, couplings(true, false), n.mesh};
    }

    // ------------------------------------------------------------------ rotor

    /** Bell 206: the shaft from the engine goes on to the tail; bevel gears and planets turn the mast. */
    private static Mesh[] rotor() {
        double[] middle = v(0, 0, 0.5), up = v(0, 1, 0);
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("gearcase");
        b.push();
        b.aim(v(0, 0, 0.5), up, v(1, 0, 0));
        b.mat("magnesium", 0.4);
        b.shell(40, -0.205, 0.0, -0.205, 0.130, -0.190, 0.150, -0.120, 0.172, -0.030, 0.176, 0.050, 0.192, 0.094, 0.214, 0.100, 0.214);
        b.shell(40, 0.094, 0.200, 0.094, 0.246, 0.108, 0.246, 0.108, 0.200);
        for (int i = 0; i < 12; i++) {
            b.around(30 * i + 15);
            b.plate(new double[][]{{0.156, -0.180}, {0.182, -0.110}, {0.186, -0.030}, {0.204, 0.045}, {0.242, 0.092}, {0.190, 0.092}, {0.160, 0.0}, {0.140, -0.180}}, v(1, 0, 0), v(0, 0, 1), 0.008);
            b.pop();
        }
        b.pop();
        b.plate(0.1790, -0.060, 0.480, 0.520, 0.028, 1);

        for (int i = 0; i < 2; i++) { // the engine's shaft comes in behind, the tail's leaves in front
            b.part("quill", i);
            b.push();
            if (i == 0) {
                b.aim(v(0, 0, 0), v(0, 0, 1), v(1, 0, 0));
            } else {
                b.aim(v(0, 0, 1), v(0, 0, -1), v(-1, 0, 0));
            }
            b.mat("magnesium", 0.3);
            b.shell(30, 0.198, 0.050, 0.198, 0.070, 0.206, 0.076, 0.270, 0.080, 0.312, 0.098, 0.316, 0.118, 0.332, 0.118, 0.350, 0.112);
            b.bolts(0.316, 0.110, 8, 0.0062, -0.007);
            for (int k = 0; k < 8; k++) {
                b.around(45 * k + 22.5);
                b.plate(new double[][]{{0.076, 0.214}, {0.112, 0.314}, {0.084, 0.314}, {0.072, 0.290}}, v(1, 0, 0), v(0, 0, 1), 0.006);
                b.pop();
            }
            b.mat("rubber", 0.1);
            b.shell(24, 0.193, 0.049, 0.193, 0.060, 0.199, 0.060);
            b.pop();
        }

        b.part("top");
        b.push();
        b.aim(v(0, 0, 0.5), up, v(1, 0, 0));
        b.mat("magnesium", 0.4);
        b.shell(40, 0.108, 0.200, 0.108, 0.246, 0.120, 0.246, 0.124, 0.222, 0.180, 0.208, 0.212, 0.150, 0.234, 0.106, 0.270, 0.092, 0.300, 0.088, 0.304, 0.080, 0.304, 0.052);
        for (int i = 0; i < 10; i++) {
            b.around(36 * i);
            b.plate(new double[][]{{0.226, 0.124}, {0.214, 0.186}, {0.160, 0.222}, {0.114, 0.246}, {0.100, 0.286}, {0.084, 0.286}, {0.090, 0.230}, {0.190, 0.170}, {0.200, 0.124}}, v(1, 0, 0), v(0, 0, 1), 0.008);
            b.pop();
        }
        b.bolts(0.120, 0.236, 20, 0.0066, 0.009);
        b.mat("alu_smooth", 0.2);
        b.shell(30, 0.300, 0.050, 0.300, 0.092, 0.306, 0.092, 0.306, 0.050);
        b.pop();

        b.part("mount"); // four rods carry the whole helicopter
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(45 + 90 * i), c = Math.cos(a), s = Math.sin(a);
            b.mat("steel_light", 0.2);
            b.rod(v(0.215 * c, 0.150, 0.5 + 0.215 * s), v(0.310 * c, -0.285, 0.5 + 0.310 * s), 0.0110, 10, false);
            b.mat("steel", 0.2);
            for (double[] p : new double[][]{{0.215, 0.150}, {0.310, -0.285}}) {
                b.push();
                b.translate(p[0] * c, p[1], 0.5 + p[0] * s);
                b.rotateY(-Math.toDegrees(a) + 90);
                b.rod(v(-0.017, 0, 0), v(0.017, 0, 0), 0.019, 14, true);
                b.pop();
            }
        }

        b.part("oil_pump");
        b.push();
        b.aim(v(0.105, -0.150, 0.590), norm(v(0.75, -0.35, 0.65)), up);
        b.mat("alu", 0.2);
        b.casting(0, 0, 0.074, 0.074, 0.014, 0.030, 0.090);
        b.mat("alu_smooth", 0.2);
        b.turned(18, 0.090, 0.036, 0.100, 0.036, 0.105, 0.028);
        b.pop();
        b.part("filter");
        b.mat("alu", 0.2);
        b.box(-0.222, -0.100, 0.545, -0.150, -0.060, 0.605);
        b.mat("steel_light", 0.2);
        b.rod(v(-0.194, -0.205, 0.575), v(-0.194, -0.100, 0.575), 0.0280, 18, true);
        b.mat("steel", 0.1);
        b.rod(v(-0.194, -0.217, 0.575), v(-0.194, -0.205, 0.575), 0.0110, 6, true);

        b.part("piping");
        b.mat("steel_light", 0.2);
        b.pipe(0.0090, 9, false, v(0.165, -0.180, 0.650), v(0.150, -0.235, 0.650), v(0.020, -0.252, 0.640), v(-0.120, -0.240, 0.630), v(-0.214, -0.150, 0.640), v(-0.206, -0.080, 0.602));
        b.pipe(0.0070, 8, false, v(-0.200, -0.066, 0.548), v(-0.236, -0.030, 0.520), v(-0.240, 0.050, 0.440), v(-0.238, 0.120, 0.400), v(-0.180, 0.160, 0.420));
        sensor(b, v(0.040, -0.204, 0.440), v(0, -1, 0), v(0.040, -0.262, 0.440), v(0.090, -0.262, 0.410), v(0.180, -0.180, 0.380), v(0.198, -0.080, 0.360));

        EngineBuilder n = EngineBuilder.onAxis();
        n.part("mainshaft", 0); // straight through
        n.mat("steel_light", 0.2);
        n.turned(18, 0.235, 0.030, 0.330, 0.030, 0.330, 0.035, 0.670, 0.035, 0.670, 0.030, 0.765, 0.030);
        bearing(n, 0.250, 0.030, 0.064);
        bearing(n, 0.750, 0.030, 0.064);
        bearing(n, 0.345, 0.035, 0.074);
        n.part("mainshaft", 1); // the mast
        n.push();
        n.aim(v(0, 0, 0.5), up, v(1, 0, 0));
        n.mat("steel_light", 0.2);
        n.turned(20, 0.052, 0.036, 0.270, 0.036);
        bearing(n, 0.222, 0.036, 0.078);
        bearing(n, 0.262, 0.036, 0.078);
        n.pop();
        n.part("bevels");
        bevelGear(n, middle, v(0, 0, 1), 0.056, 0.128, 0.038, 19, 25, 0.034);
        bevelGear(n, middle, up, 0.128, 0.056, 0.038, 44, -14, 0.036);
        n.part("planets");
        n.push();
        n.aim(v(0, 0, 0.5), up, v(1, 0, 0));
        planets(n, 0.112, 0.144, 0.070, 0.170, 5, 28, 0.038);
        n.pop();
        return new Mesh[]{b.mesh, couplings(false, true), n.mesh};
    }

    // ------------------------------------------------------------------ the lever in the cockpit

    static final double LEVER_DEPTH = 4 / 16.0, HALF_WIDTH = 4.5 / 16, HALF_LENGTH = 6 / 16.0;

    /** As the instrument panel: on a wall, facing north; x to the right, y up and z towards whoever looks at it. */
    static Mesh lever() {
        EngineBuilder b = new EngineBuilder();
        b.translate(0.5, 0.5, 0.5);
        b.rotateY(180);
        b.translate(0, 0, LEVER_DEPTH - 0.5);
        b.mat("paint_grey", 0.6);
        b.casting(0, 0, 2 * HALF_WIDTH - 0.030, 2 * HALF_LENGTH - 0.030, 0.030, -LEVER_DEPTH + 0.012, -0.012);
        b.mat("engine_black", 0.4);
        b.casting(0, 0, 2 * HALF_WIDTH, 2 * HALF_LENGTH, 0.036, -LEVER_DEPTH, -LEVER_DEPTH + 0.014);
        // the plate, held by four screws
        b.casting(0, 0, 2 * HALF_WIDTH - 0.012, 2 * HALF_LENGTH - 0.012, 0.030, -0.014, -0.004);
        b.mat("black", 0.4);
        b.casting(0, 0, 2 * HALF_WIDTH - 0.070, 2 * HALF_LENGTH - 0.070, 0.020, -0.006, 0);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                b.push();
                b.translate(sx * (HALF_WIDTH - 0.022), sy * (HALF_LENGTH - 0.022), 0);
                b.mat("steel_light", 0.1);
                b.turned(12, -0.005, 0.0095, 0.0010, 0.0095, 0.0018, 0.0070);
                b.mat("bore", 0.1);
                b.box(-0.0060, -0.0011, 0.0015, 0.0060, 0.0011, 0.0022);
                b.box(-0.0011, -0.0060, 0.0015, 0.0011, 0.0060, 0.0022);
                b.pop();
            }
        }
        return b.mesh;
    }

    /** The stick with its knob, standing up along Z from the plate; the game moves it. */
    static Mesh stick() {
        EngineBuilder b = new EngineBuilder();
        b.mat("rubber", 0.2);
        b.shell(20, 0.001, 0.034, 0.004, 0.034, 0.010, 0.026, 0.014, 0.027, 0.020, 0.020, 0.024, 0.021, 0.032, 0.013);
        b.mat("steel_light", 0.2);
        b.shell(14, 0.020, 0.0095, 0.200, 0.0080);
        b.mat("alu_smooth", 0.1);
        b.shell(18, 0.176, 0.0080, 0.176, 0.0150, 0.186, 0.0165, 0.192, 0.0150);
        b.mat("black", 0.2);
        b.turned(22, 0.190, 0.0150, 0.200, 0.0215, 0.216, 0.0275, 0.234, 0.0300, 0.250, 0.0285, 0.262, 0.0225, 0.268, 0.0120, 0.269, 0.0);
        return b.mesh;
    }

    /** With an H on it, for its picture in the inventory. */
    static Mesh leverPicture() {
        EngineBuilder b = new EngineBuilder();
        b.translate(0.5, 0.5, 0.5);
        b.rotateY(180);
        b.translate(0, 0, LEVER_DEPTH - 0.5);
        b.mat("bore", 0.1);
        b.box(-0.137, -0.007, 0, 0.137, 0.007, 0.0012);
        for (int i = -1; i <= 1; i++) {
            b.box(0.13 * i - 0.007, -0.17, 0, 0.13 * i + 0.007, 0.17, 0.0012);
        }
        EngineBuilder at = new EngineBuilder();
        at.translate(0.5, 0.5, 0.5);
        at.rotateY(180);
        at.translate(-0.13, 0.17, LEVER_DEPTH - 0.5);
        at.rotateX(-8);
        moved(at, stick());
        // leaning back, so that both the plate and the stick are seen
        EngineBuilder leaning = new EngineBuilder();
        leaning.rotateX(42);
        moved(leaning, Mesh.merge(lever(), b.mesh, at.mesh));
        return leaning.mesh;
    }

    /** Draws a finished mesh again where the builder is. */
    static void moved(EngineBuilder to, Mesh mesh) {
        for (var e : mesh.faces.entrySet()) {
            to.mat = e.getKey();
            for (int[][] f : e.getValue()) {
                double[][] p = new double[f.length][], t = new double[f.length][], n = new double[f.length][];
                double[] out = new double[3];
                for (int i = 0; i < f.length; i++) {
                    p[i] = mesh.pos.get(f[i][0] - 1);
                    t[i] = mesh.uv.get(f[i][1] - 1);
                    n[i] = mesh.nrm.get(f[i][2] - 1);
                    out = add(out, n[i]);
                }
                to.poly(p, t, n, out);
            }
        }
    }

    /** As {@link EngineBuilder#pill}, but rounder. */
    private static double[][] pill(double y0, double r0, double y1, double r1) {
        int n = 17;
        double[][] p = new double[2 * n][];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * i / (n - 1);
            p[i] = new double[]{r1 * Math.cos(a), y1 + r1 * Math.sin(a)};
            p[n + i] = new double[]{-r0 * Math.cos(a), y0 - r0 * Math.sin(a)};
        }
        return p;
    }

    /** A little inside an outline: where the bolts of its joint go. */
    private static double[][] within(double[][] outline, double by) {
        double x = 0, y = 0;
        for (double[] p : outline) {
            x += p[0] / outline.length;
            y += p[1] / outline.length;
        }
        double[][] out = new double[outline.length][];
        for (int i = 0; i < out.length; i++) {
            double dx = outline[i][0] - x, dy = outline[i][1] - y, l = Math.hypot(dx, dy);
            out[i] = new double[]{outline[i][0] - dx / l * by, outline[i][1] - dy / l * by};
        }
        return out;
    }

    private static double[][] roundedRect(double x, double y, double w, double h, double r) {
        return B.roundedRect(x, y, w, h, r);
    }
}
