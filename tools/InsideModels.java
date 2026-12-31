/**
 * What is inside the engines: shafts, pistons, compressor and turbine wheels. It is seen only on the assembly bench, before
 * the casings close over it, so it is a model of its own that the finished engine does not carry about. Sizes in metres.
 */
class InsideModels extends Kit {
    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** Null for the engines with nothing inside that their own model does not show. */
    static Mesh of(String id) {
        boolean shaft = switch (id) {
            case "boxer_engine", "inline_engine", "wankel_engine", "rotary_engine", "radial_engine", "large_radial_engine", "v12_engine", "diesel_engine",
                "electric_engine", "turboprop_engine", "turboshaft_engine" -> true;
            default -> false;
        };
        EngineBuilder b = shaft ? EngineBuilder.onShaft(id) : EngineBuilder.onAxis();
        switch (id) {
            case "boxer_engine" -> boxer(b);
            case "inline_engine" -> inline(b);
            case "wankel_engine" -> wankel(b);
            case "rotary_engine" -> star(b, 1, 9, 0.315, 0, 0, 0.066, 0.262, 0.049, 0.095, 0.430, 0.022, 0.240, 0.090);
            case "radial_engine" -> star(b, 1, 9, 0.460, 0, 0, 0.0873, 0.395, 0.074, 0.100, 0.640, 0.036, 0.350, 0.150);
            case "large_radial_engine" -> star(b, 4, 7, 0.760, 0.236, 360.0 / 28, 0.076, 0.500, 0.070, 0.300, 1.600, 0.050, 0.640, 0.170);
            case "v12_engine" -> v12(b);
            case "diesel_engine" -> diesel(b);
            case "electric_engine" -> motor(b);
            case "turboprop_engine" -> turboprop(b);
            case "turboshaft_engine" -> turboshaft(b);
            case "turbojet_engine" -> turbojet(b);
            case "fighter_turbofan_engine" -> fighter(b);
            case "turbofan_engine" -> turbofan(b);
            case "large_turbofan_engine" -> large(b);
            case "ramjet_engine" -> {
                // the outside of the hot liner, with rings that keep it round
                b.part("liner");
                b.mat("inconel", 0.6);
                b.shell(44, 0.400, 0.507, 0.900, 0.512, 1.500, 0.502, 2.100, 0.457, 2.330, 0.438);
                b.mat("steel", 0.3);
                for (double[] ring : new double[][]{{0.420, 0.507}, {0.900, 0.512}, {1.480, 0.503}, {2.080, 0.459}}) {
                    b.shell(44, ring[0] - 0.012, ring[1] - 0.004, ring[0] - 0.012, ring[1] + 0.008, ring[0] + 0.012, ring[1] + 0.008, ring[0] + 0.012, ring[1] - 0.004);
                }
            }
            case "pulsejet_engine" -> {
                // the short duct between the valves and the chamber
                b.part("chamber");
                b.mat("sheet", 0.5);
                b.shell(36, -0.476, 0.238, -0.470, 0.250, -0.450, 0.250, -0.450, 0.241, -0.300, 0.241, -0.120, 0.256, -0.016, 0.264);
                b.mat("burnt", 0.5);
                b.shell(32, -0.016, 0.262, -0.300, 0.238, -0.476, 0.234);
            }
            default -> {
                return null;
            }
        }
        return b.mesh;
    }

    // ------------------------------------------------------------------ pistons

    /**
     * A crankshaft along Z.
     *
     * @param zs     the middle of each crank pin
     * @param angles which way each pin stands out [degrees]
     * @param thr    how far, which is half the stroke
     * @param half   half the length of a pin
     * @param web    thickness of the arms on both sides of it
     */
    private static void crank(EngineBuilder b, double y, double z0, double z1, double[] zs, double[] angles, double thr, double r, double half, double web) {
        b.push();
        b.translate(0, y, 0);
        double from = z0;
        for (int i = 0; i < zs.length; i++) {
            b.mat("steel_light", 0.2);
            b.turned(16, from, r, zs[i] - half - web, r);
            b.around(angles[i]);
            for (double z : new double[]{zs[i] - half - web, zs[i] + half}) {
                b.mat("steel", 0.3);
                double back = 1.3 * r + 0.35 * thr, front = thr + 1.25 * r;
                b.casting((front - back) / 2, 0, front + back, 2.7 * r, 1.0 * r, z, z + web);
            }
            b.push();
            b.translate(thr, 0, 0);
            b.mat("steel_light", 0.2);
            b.turned(16, zs[i] - half, 0.85 * r, zs[i] + half, 0.85 * r);
            b.pop();
            b.pop();
            from = zs[i] + half + web;
        }
        b.mat("steel_light", 0.2);
        b.turned(16, from, r, z1, r);
        b.pop();
    }

    /**
     * A piston on its rod.
     *
     * @param dir where its cylinder points, seen from the shaft [degrees]
     * @param pin where the crank pin stands at the moment [degrees]
     * @param rod length of the rod between its two pins
     */
    private static void piston(EngineBuilder b, int i, double y, double z, double dir, double pin, double thr, double rod, double r) {
        b.part("piston", i);
        double lean = Math.toRadians(pin - dir), side = thr * Math.sin(lean), at = thr * Math.cos(lean) + Math.sqrt(rod * rod - side * side);
        b.push();
        b.translate(0, y, 0);
        b.rotateZ(dir);
        b.mat("steel", 0.3);
        b.push();
        b.translate(thr * Math.cos(lean), side, 0);
        b.turned(16, z - 0.18 * r, 0.52 * r, z + 0.18 * r, 0.52 * r);
        b.pop();
        b.rod(v(thr * Math.cos(lean), side, z), v(at, 0, z), 0.17 * r, 8, false);
        b.push();
        b.aim(v(at, 0, z), v(1, 0, 0), v(0, 1, 0));
        b.mat("alu_smooth", 0.3);
        double g = 0.90 * r;
        b.turned(22, -0.60 * r, 0.96 * r, 0.12 * r, 0.96 * r, 0.12 * r, g, 0.20 * r, g, 0.20 * r, 0.98 * r, 0.32 * r, 0.98 * r, 0.32 * r, g, 0.40 * r, g,
            0.40 * r, 0.98 * r, 0.52 * r, 0.98 * r, 0.52 * r, g, 0.60 * r, g, 0.60 * r, 0.98 * r, 0.78 * r, 0.98 * r, 0.82 * r, 0.92 * r);
        b.pop();
        b.mat("steel_light", 0.1);
        b.rod(v(at, 0, z - 0.97 * r), v(at, 0, z + 0.97 * r), 0.20 * r, 10, true);
        b.pop();
    }

    private static void camshaft(EngineBuilder b, int i, double x, double y, double z0, double z1, int lobes, double r) {
        b.part("camshaft", i);
        b.push();
        b.translate(x, y, 0);
        b.mat("steel_light", 0.2);
        b.turned(12, z0, r, z1, r);
        b.mat("steel", 0.2);
        for (int k = 0; k < lobes; k++) {
            double z = z0 + (z1 - z0) * (k + 0.5) / lobes;
            b.around(137.5 * k);
            b.casting(0.75 * r, 0, 3.6 * r, 2.5 * r, 1.2 * r, z - 0.55 * r, z + 0.55 * r);
            b.pop();
        }
        b.pop();
    }

    /** Lycoming O-320: opposite pistons move out and in together. */
    private static void boxer(EngineBuilder b) {
        double[] zs = {0.215, 0.260, 0.435, 0.480}, pins = {0, 180, 180, 0};
        b.part("crankshaft");
        crank(b, 0, 0.086, 0.620, zs, pins, 0.049, 0.026, 0.012, 0.010);
        camshaft(b, 0, 0, -0.082, 0.150, 0.610, 6, 0.013);
        for (int i = 0; i < 4; i++) {
            piston(b, i, 0, zs[i], i % 2 == 0 ? 0 : 180, pins[i], 0.049, 0.180, 0.060);
        }
    }

    private static void inline(EngineBuilder b) {
        double[] zs = {0.262, 0.438, 0.614, 0.790}, pins = {-90, 90, 90, -90};
        b.part("crankshaft");
        crank(b, 0, 0.098, 0.950, zs, pins, 0.070, 0.027, 0.024, 0.018);
        camshaft(b, 0, -0.088, -0.050, 0.180, 0.940, 8, 0.012);
        for (int i = 0; i < 4; i++) {
            piston(b, i, 0, zs[i], -90, pins[i], 0.070, 0.235, 0.056);
        }
    }

    /** One crank pin for each star; every rod of the star sits on it. */
    private static void star(EngineBuilder b, int rows, int cylinders, double first, double pitch, double twist, double thr, double rod, double r,
                             double z0, double z1, double shaft, double camZ, double camR) {
        double[] zs = new double[rows], pins = new double[rows];
        for (int row = 0; row < rows; row++) {
            zs[row] = first + pitch * row;
            pins[row] = 90 + 180 * row + twist * row;
        }
        b.part("crankshaft");
        crank(b, 0, z0, z1, zs, pins, thr, shaft, 0.45 * r, 0.40 * r);
        for (int row = 0; row < rows; row++) {
            b.part("crankshaft");
            b.push();
            b.translate(thr * Math.cos(Math.toRadians(pins[row])), thr * Math.sin(Math.toRadians(pins[row])), 0);
            b.mat("steel", 0.3);
            b.turned(26, zs[row] - 0.30 * r, 1.05 * shaft + 0.45 * r, zs[row] + 0.30 * r, 1.05 * shaft + 0.45 * r);
            b.pop();
            for (int i = 0; i < cylinders; i++) {
                piston(b, cylinders * row + i, 0, zs[row], 90 + 360.0 / cylinders * i + twist * row, pins[row], thr, rod, r);
            }
        }
        // rings with humps in place of a camshaft: one in front, and between every two stars
        for (int k = 0; k < Math.max(1, rows / 2); k++) {
            double z = camZ + 2 * pitch * k;
            b.part("camshaft", k);
            b.mat("steel_light", 0.3);
            b.shell(36, z - 0.012, 0.78 * camR, z - 0.012, camR, z + 0.012, camR, z + 0.012, 0.78 * camR, z - 0.012, 0.78 * camR);
            b.mat("steel", 0.2);
            for (int i = 0; i < 4; i++) {
                b.around(90 * i + 20);
                b.casting(0.97 * camR, 0, 0.12 * camR, 0.42 * camR, 0.05 * camR, z - 0.010, z + 0.010);
                b.pop();
                b.around(90 * i + 65);
                b.box(0.05 * camR + shaft, -0.05 * camR, z - 0.006, 0.80 * camR, 0.05 * camR, z + 0.006);
                b.pop();
            }
        }
    }

    private static void v12(EngineBuilder b) {
        double[] zs = new double[6], pins = {90, 210, 330, 330, 210, 90};
        for (int i = 0; i < 6; i++) {
            zs[i] = 0.455 + 0.206 * i;
        }
        b.part("crankshaft");
        crank(b, -0.135, 0.260, 1.700, zs, pins, 0.076, 0.034, 0.036, 0.024);
        for (int s = -1; s <= 1; s += 2) {
            int bank = s > 0 ? 0 : 1;
            for (int i = 0; i < 6; i++) {
                piston(b, 6 * bank + i, -0.135, zs[i] + 0.017 * s, 90 - 30 * s, pins[i], 0.076, 0.257, 0.066);
            }
            double a = Math.toRadians(90 - 30 * s);
            camshaft(b, bank, 0.470 * Math.cos(a), -0.135 + 0.470 * Math.sin(a), 0.360, 1.600, 12, 0.014);
        }
    }

    /** Junkers Jumo 205: two pistons in each cylinder run towards each other. */
    private static void diesel(EngineBuilder b) {
        double[] zs = new double[6], up = {90, 210, 330, 330, 210, 90}, down = {-90, 30, 150, 150, 30, -90};
        for (int i = 0; i < 6; i++) {
            zs[i] = 0.480 + 0.196 * i;
        }
        for (int k = 0; k < 2; k++) {
            b.part("crankshaft", k);
            crank(b, k == 0 ? -0.490 : 0.490, 0.240, 1.600, zs, k == 0 ? up : down, 0.080, 0.032, 0.032, 0.022);
            for (int i = 0; i < 6; i++) {
                piston(b, 6 * k + i, k == 0 ? -0.490 : 0.490, zs[i], k == 0 ? 90 : -90, k == 0 ? up[i] : down[i], 0.080, 0.250, 0.052);
            }
        }
        for (int i = 0; i < 6; i++) {
            b.part("liner", i);
            b.push();
            b.aim(v(0, 0, zs[i]), v(0, 1, 0), v(1, 0, 0));
            b.mat("steel_light", 0.4);
            b.shell(26, -0.320, 0.055, -0.320, 0.066, -0.130, 0.066, -0.125, 0.074, -0.095, 0.074, -0.090, 0.066, 0.090, 0.066, 0.095, 0.074, 0.125, 0.074,
                0.130, 0.066, 0.320, 0.066, 0.320, 0.055);
            for (int k = 0; k < 10; k++) {
                b.around(36 * k);
                b.mat("bore", 0.1);
                for (int s = -1; s <= 1; s += 2) {
                    b.box(0.0655, -0.007, s * 0.200 - 0.020, 0.0668, 0.007, s * 0.200 + 0.020);
                }
                b.pop();
            }
            b.pop();
        }
    }

    private static void wankel(EngineBuilder b) {
        double off = 0.0125, z = 0.264;
        b.part("crankshaft");
        b.mat("steel_light", 0.2);
        b.turned(18, 0.140, 0.019, z - 0.030, 0.019);
        b.turned(18, z + 0.030, 0.019, 0.395, 0.019);
        b.push();
        b.translate(0, off, 0);
        b.mat("steel", 0.2);
        b.turned(22, z - 0.030, 0.033, z + 0.030, 0.033);
        b.pop();
        // three bulging sides: each point lies between a corner of the triangle and the next, pushed out a little
        b.part("rotor");
        b.push();
        b.translate(0, off, 0);
        int per = 8;
        double[][] shape = new double[3 * per][];
        for (int k = 0; k < 3; k++) {
            double a0 = Math.toRadians(90 + 120 * k), a1 = a0 + Math.PI * 2 / 3;
            for (int i = 0; i < per; i++) {
                double t = i / (double) per, out = 1 + 0.42 * (4 * t * (1 - t)) * 0.68, r = 0.080;
                shape[k * per + i] = new double[]{r * (Math.cos(a0) * (1 - t) + Math.cos(a1) * t) * out, r * (Math.sin(a0) * (1 - t) + Math.sin(a1) * t) * out};
            }
        }
        b.mat("cylinder", 0.2);
        b.loft(new double[][][]{shape, shape}, new double[]{z - 0.038, z + 0.038}, true, true);
        b.mat("bore", 0.1);
        for (int s = -1; s <= 1; s += 2) {
            b.turned(24, Math.min(z + s * 0.0375, z + s * 0.0385), 0.040, Math.max(z + s * 0.0375, z + s * 0.0385), 0.040);
        }
        b.mat("steel_light", 0.1);
        for (int k = 0; k < 3; k++) {
            double a = Math.toRadians(90 + 120 * k);
            b.rod(v(0.0795 * Math.cos(a), 0.0795 * Math.sin(a), z - 0.038), v(0.0795 * Math.cos(a), 0.0795 * Math.sin(a), z + 0.038), 0.0030, 6, true);
        }
        b.pop();
    }

    // ------------------------------------------------------------------ what turns in a gas turbine

    private static void shaft(EngineBuilder b, int i, double z0, double z1, double r) {
        b.part("shaft", i);
        b.mat("steel_light", 0.3);
        double step = 0.30 * r;
        b.turned(20, z0, 0.80 * r, z0 + step, r, z1 - step, r, z1, 0.80 * r);
        b.mat("steel", 0.2);
        for (double z : new double[]{z0 + 0.12 * (z1 - z0), z0 + 0.88 * (z1 - z0)}) {
            b.turned(20, z - 0.25 * r, 1.25 * r, z + 0.25 * r, 1.25 * r);
        }
    }

    private static void bearing(EngineBuilder b, int i, double z, double in, double out) {
        b.part("bearing", i);
        double half = 0.22 * out;
        b.mat("steel_light", 0.2);
        b.shell(24, z - half, 0.86 * out, z - half, out, z + half, out, z + half, 0.86 * out, z - half, 0.86 * out);
        b.shell(24, z - half, in, z - half, 1.12 * in, z + half, 1.12 * in, z + half, in, z - half, in);
        b.mat("brass", 0.1);
        double mid = (0.86 * out + 1.12 * in) / 2, r = 0.46 * (0.86 * out - 1.12 * in);
        for (int k = 0; k < 10; k++) {
            b.around(36 * k);
            b.rod(v(mid, 0, z - half * 0.8), v(mid, 0, z + half * 0.8), r, 8, true);
            b.pop();
        }
    }

    /** Wheels one behind the other; the last sizes are those of the last wheel. */
    private static void wheels(EngineBuilder b, String part, int from, int count, double z, double pitch, double hub0, double hub1, double tip0, double tip1,
                               int blades, double chord, double angle) {
        boolean hot = part.equals("turbine");
        for (int i = 0; i < count; i++) {
            double t = count == 1 ? 0 : i / (count - 1.0), hub = hub0 + (hub1 - hub0) * t, tip = tip0 + (tip1 - tip0) * t, at = z + pitch * i;
            b.part(part, from + i);
            b.mat(hot ? "inconel" : "steel_light", 0.4);
            b.turned(28, at - 0.55 * chord, 0.45 * hub, at - 0.50 * chord, 0.93 * hub, at - 0.45 * chord, hub, at + 0.45 * chord, hub, at + 0.50 * chord, 0.93 * hub, at + 0.55 * chord, 0.45 * hub);
            b.mat(hot ? "exhaust" : "blade", 0.3);
            b.blades(blades, at, 0.98 * hub, tip, chord, chord, hot ? -angle : 0.75 * angle, hot ? -1.25 * angle : 1.2 * angle, 0.12 * chord, 1);
        }
    }

    /** The wheel that flings the air outwards, last in a small compressor. */
    private static void impeller(EngineBuilder b, int i, double front, double back, double eye, double r) {
        b.part("compressor", i);
        b.mat("alu_smooth", 0.3);
        double l = back - front;
        b.shell(30, front, 0.0, front, 0.45 * eye, front + 0.45 * l, 0.62 * eye, front + 0.75 * l, 0.60 * r, back, r, back + Math.signum(l) * 0.008, r, back + Math.signum(l) * 0.008, 0.0);
        for (int k = 0; k < 16; k++) {
            b.around(22.5 * k);
            double[][] vane = {{0.44 * eye, front}, {eye, front}, {eye * 1.04, front + 0.45 * l}, {0.72 * r, front + 0.74 * l}, {r, front + 0.93 * l}, {r, back}, {0.60 * r, front + 0.77 * l}, {0.60 * eye, front + 0.45 * l}};
            b.plate(vane, v(1, 0, 0), v(0, 0, 1), 0.0035);
            b.pop();
        }
    }

    /** The ring-shaped flame tube, full of holes for the air. */
    private static void liner(EngineBuilder b, double z0, double z1, double in, double out) {
        b.part("liner");
        double l = z1 - z0, h = out - in;
        b.mat("inconel", 0.4);
        b.shell(36, z0 + 0.10 * l, in, z0, in + 0.30 * h, z0, out - 0.30 * h, z0 + 0.10 * l, out, z0 + 0.75 * l, out, z1, out - 0.25 * h, z1, in + 0.25 * h, z0 + 0.75 * l, in, z0 + 0.10 * l, in);
        b.mat("bore", 0.1);
        for (int row = 0; row < 3; row++) {
            for (int i = 0; i < 18; i++) {
                b.around(20 * i + 10 * (row & 1));
                double z = z0 + l * (0.22 + 0.20 * row), r = (row == 1 ? 0.030 : 0.018) * l + 0.002;
                b.rod(v(out - 0.004, 0, z), v(out + 0.0012, 0, z), r, 8, true);
                b.pop();
            }
        }
        for (int i = 0; i < 12; i++) {
            b.around(30 * i);
            b.mat("steel", 0.1);
            b.rod(v((in + out) / 2, 0, z0 - 0.03 * l), v((in + out) / 2, 0, z0 + 0.05 * l), 0.17 * h, 10, true);
            b.pop();
        }
    }

    private static void injectors(EngineBuilder b, int count, double z, double r, double height, double thick) {
        for (int i = 0; i < count; i++) {
            b.part("injector", i);
            b.around(360.0 / count * i);
            b.mat("steel", 0.1);
            b.rod(v(r, 0, z), v(r + height, 0, z), thick, 8, true);
            b.mat("steel_light", 0.1);
            b.rod(v(r + height * 0.7, 0, z), v(r + height * 0.7, 0, z - 2.5 * height), thick * 0.45, 6, true);
            b.pop();
        }
    }

    private static void turboprop(EngineBuilder b) {
        shaft(b, 0, 0.270, 0.700, 0.030);
        shaft(b, 1, 0.725, 1.330, 0.034);
        bearing(b, 0, 0.330, 0.031, 0.070);
        bearing(b, 1, 1.200, 0.035, 0.075);
        wheels(b, "compressor", 0, 3, 1.165, -0.036, 0.100, 0.105, 0.148, 0.142, 20, 0.024, 40);
        impeller(b, 3, 1.075, 0.985, 0.120, 0.185);
        wheels(b, "turbine", 0, 1, 0.780, 0, 0.095, 0.095, 0.140, 0.140, 30, 0.026, 35);
        wheels(b, "turbine", 1, 1, 0.715, 0, 0.100, 0.100, 0.165, 0.165, 28, 0.028, 35);
        liner(b, 0.935, 0.755, 0.148, 0.215);
    }

    private static void turboshaft(EngineBuilder b) {
        shaft(b, 1, 0.080, 0.900, 0.024);
        bearing(b, 0, 0.215, 0.025, 0.060);
        bearing(b, 1, 0.670, 0.025, 0.060);
        wheels(b, "compressor", 0, 5, 0.262, 0.030, 0.088, 0.104, 0.140, 0.134, 22, 0.020, 42);
        impeller(b, 5, 0.408, 0.455, 0.112, 0.142);
        liner(b, 0.500, 0.650, 0.095, 0.172);
        wheels(b, "turbine", 0, 4, 0.690, 0.045, 0.100, 0.095, 0.150, 0.166, 30, 0.026, 35);
    }

    private static void turbojet(EngineBuilder b) {
        shaft(b, 0, -0.340, 0.950, 0.045);
        bearing(b, 0, -0.262, 0.046, 0.085);
        bearing(b, 1, 0.330, 0.046, 0.085);
        wheels(b, "compressor", 1, 8, -0.215, 0.066, 0.115, 0.165, 0.230, 0.208, 30, 0.036, 44);
        liner(b, 0.350, 0.745, 0.120, 0.215);
        wheels(b, "turbine", 0, 2, 0.800, 0.090, 0.140, 0.140, 0.222, 0.230, 36, 0.045, 36);
    }

    private static void fighter(EngineBuilder b) {
        shaft(b, 1, -0.500, 1.400, 0.055);
        shaft(b, 2, 0.050, 1.180, 0.085);
        bearing(b, 0, -0.420, 0.057, 0.120);
        bearing(b, 1, 0.560, 0.087, 0.150);
        bearing(b, 2, 1.340, 0.057, 0.120);
        wheels(b, "compressor", 0, 2, -0.280, 0.190, 0.215, 0.255, 0.500, 0.480, 28, 0.090, 46);
        wheels(b, "compressor", 2, 6, 0.120, 0.072, 0.230, 0.275, 0.375, 0.335, 32, 0.045, 44);
        liner(b, 0.630, 0.950, 0.200, 0.345);
        injectors(b, 16, 0.660, 0.345, 0.045, 0.012);
        wheels(b, "turbine", 0, 2, 1.050, 0.170, 0.230, 0.230, 0.360, 0.420, 40, 0.070, 36);
    }

    /** The casing of the core, which the smooth cowling hides later. Points are {z, r}. */
    private static void core(EngineBuilder b, double... zr) {
        b.part("core_case");
        b.mat("titanium", 0.8);
        b.shell(40, zr);
        for (int i = 2; i < zr.length - 2; i += 4) {
            b.flange(zr[i], zr[i + 1] + 0.022, 0.014, 32);
        }
    }

    private static void turbofan(EngineBuilder b) {
        shaft(b, 0, -0.180, 1.080, 0.045);
        shaft(b, 1, 0.280, 0.990, 0.075);
        bearing(b, 0, -0.080, 0.047, 0.110);
        bearing(b, 1, 0.720, 0.077, 0.130);
        bearing(b, 2, 1.030, 0.047, 0.100);
        wheels(b, "compressor", 0, 3, 0.075, 0.070, 0.275, 0.265, 0.400, 0.385, 34, 0.040, 44);
        wheels(b, "compressor", 3, 9, 0.315, 0.043, 0.165, 0.190, 0.262, 0.225, 30, 0.028, 44);
        liner(b, 0.745, 0.915, 0.150, 0.285);
        injectors(b, 20, 0.780, 0.290, 0.045, 0.010);
        wheels(b, "turbine", 0, 1, 0.945, 0, 0.190, 0.190, 0.292, 0.292, 40, 0.035, 36);
        wheels(b, "turbine", 1, 4, 0.978, 0.030, 0.190, 0.200, 0.298, 0.312, 40, 0.022, 36);
        core(b, 0.020, 0.415, 0.255, 0.405, 0.290, 0.275, 0.705, 0.240, 0.735, 0.300, 0.930, 0.305, 0.950, 0.318, 1.075, 0.328);
        accessories(b, 0.40, 1.0);
        b.part("piping");
        pipes(b, 0.330, 0.300, 0.960, 0.010);
    }

    private static void large(EngineBuilder b) {
        shaft(b, 0, -1.000, 3.430, 0.110);
        shaft(b, 1, 0.260, 2.260, 0.180);
        bearing(b, 0, -0.700, 0.114, 0.260);
        bearing(b, 1, 1.380, 0.186, 0.330);
        bearing(b, 2, 3.380, 0.114, 0.240);
        wheels(b, "compressor", 0, 4, -0.230, 0.110, 0.640, 0.620, 0.870, 0.840, 36, 0.065, 44);
        wheels(b, "compressor", 4, 9, 0.330, 0.112, 0.390, 0.450, 0.655, 0.550, 32, 0.070, 44);
        liner(b, 1.450, 1.880, 0.360, 0.680);
        injectors(b, 20, 1.520, 0.690, 0.090, 0.022);
        wheels(b, "turbine", 0, 2, 1.980, 0.140, 0.440, 0.440, 0.660, 0.680, 44, 0.080, 36);
        wheels(b, "turbine", 2, 6, 2.330, 0.170, 0.440, 0.420, 0.700, 0.700, 44, 0.080, 36);
        core(b, -0.290, 0.900, 0.150, 0.880, 0.230, 0.690, 1.370, 0.590, 1.430, 0.720, 1.900, 0.730, 2.260, 0.725, 3.420, 0.735);
        accessories(b, 0.55, 2.15);
        b.part("piping");
        pipes(b, 0.790, 0.300, 2.250, 0.020);
    }

    /** Gearbox under the core with what it drives, and the computer on its side. */
    private static void accessories(EngineBuilder b, double z, double s) {
        double y = -0.385 * s;
        b.part("accessory_case");
        b.mat("magnesium", 0.5);
        b.casting(0, y, 0.310 * s, 0.085 * s, 0.03 * s, z, z + 0.090 * s);
        b.rod(v(0, y, z + 0.045 * s), v(0, -0.200 * s, z + 0.045 * s), 0.022 * s, 10, false);
        b.part("starter");
        b.unit(0.100 * s, y, z + 0.090 * s, z + 0.240 * s, 0.040 * s, "black");
        b.part("oil_pump");
        b.unit(-0.100 * s, y, z + 0.090 * s, z + 0.210 * s, 0.038 * s, "alu_smooth");
        b.part("fuel_pump");
        b.unit(0, y, z + 0.090 * s, z + 0.260 * s, 0.042 * s, "steel");
        b.part("controller");
        b.mat("electronics", 0.4);
        b.casting(0.355 * s, 0.080 * s, 0.050 * s, 0.170 * s, 0.010 * s, z - 0.040 * s, z + 0.200 * s);
    }

    private static void pipes(EngineBuilder b, double r, double z0, double z1, double thick) {
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(-60 + 45 * i), c = a + 0.35, turn = z0 + (z1 - z0) * (0.35 + 0.05 * i);
            b.mat(i % 3 == 0 ? "harness" : "steel_light", 0.3);
            b.pipe(thick * (i % 2 == 0 ? 1 : 0.7), 7, false, v(r * Math.cos(a), r * Math.sin(a), z0), v(r * Math.cos(a), r * Math.sin(a), turn),
                v(r * Math.cos(c), r * Math.sin(c), turn + 3 * thick), v(r * Math.cos(c), r * Math.sin(c), z1));
        }
    }

    // ------------------------------------------------------------------ the electric motor

    /** Two wheels full of magnets, and between them the coils that stand still. */
    private static void motor(EngineBuilder b) {
        double z = 0.091;
        b.part("stator");
        b.mat("black", 0.2);
        b.shell(36, z - 0.012, 0.106, z - 0.012, 0.119, z + 0.012, 0.119, z + 0.012, 0.106, z - 0.012, 0.106);
        b.shell(30, z - 0.012, 0.044, z - 0.012, 0.052, z + 0.012, 0.052, z + 0.012, 0.044, z - 0.012, 0.044);
        for (int i = 0; i < 18; i++) {
            b.part("coil", i);
            b.around(20 * i);
            b.mat("copper", 0.1);
            b.casting(0.079, 0, 0.056, 0.022, 0.006, z - 0.012, z + 0.012);
            b.mat("black", 0.1);
            b.box(0.060, -0.003, z - 0.0125, 0.098, 0.003, z + 0.0125);
            b.pop();
        }
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? -1 : 1;
            b.part("magnets", k);
            double at = z + s * 0.022;
            b.mat("steel_light", 0.2);
            b.turned(36, at - 0.004, 0.110, at + 0.004, 0.110);
            for (int i = 0; i < 20; i++) {
                b.around(18 * i);
                b.mat(i % 2 == 0 ? "steel" : "cylinder", 0.1);
                b.box(0.056, -0.010, at - 0.0055, 0.104, 0.010, at + 0.0055);
                b.pop();
            }
            b.mat("steel", 0.1);
            b.turned(18, Math.min(z + s * 0.004, z + s * 0.036), 0.036, Math.max(z + s * 0.004, z + s * 0.036), 0.036);
            bearing(b, k, z + s * 0.035, 0.026, 0.050);
        }
    }
}
