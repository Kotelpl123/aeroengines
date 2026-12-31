/** The three piston engines. Each method returns {body, turning parts}; sizes in metres. */
class PistonModels extends Kit {
    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** Lycoming O-320: a flat four. */
    static Mesh[] boxer() {
        EngineBuilder r = EngineBuilder.onShaft("boxer_engine");
        r.part("crankshaft");
        r.outputFlange(0.055, 0.09);
        r.mat("steel", 0.3);
        r.shell(40, 0.05, 0.05, 0.05, 0.150, 0.044, 0.152, 0.044, 0.168, 0.066, 0.168, 0.066, 0.152, 0.058, 0.150, 0.058, 0.05);
        for (int i = 0; i < 40; i++) {
            r.around(9 * i);
            r.box(0.166, -0.0055, 0.046, 0.176, 0.0055, 0.064);
            r.pop();
        }
        r.mat("alu", 0.3);
        r.turned(24, 0.066, 0.105, 0.070, 0.105, 0.075, 0.094, 0.080, 0.094, 0.085, 0.105, 0.088, 0.105);

        EngineBuilder b = EngineBuilder.onShaft("boxer_engine");
        b.part("crankcase");
        b.mat("paint_grey", 0.4);
        b.loft(new double[][][]{
            EngineBuilder.roundedRect(0, 0, 0.15, 0.15, 0.07), EngineBuilder.roundedRect(0, 0, 0.17, 0.18, 0.07),
            EngineBuilder.roundedRect(0, 0, 0.20, 0.235, 0.05), EngineBuilder.roundedRect(0, 0, 0.20, 0.235, 0.05)},
            new double[]{0.092, 0.115, 0.15, 0.60}, true, true);
        b.box(-0.007, 0.10, 0.12, 0.007, 0.132, 0.59);
        for (int i = 0; i < 6; i++) {
            b.mat("steel", 0.2);
            b.rod(v(-0.014, 0.123, 0.155 + 0.08 * i), v(0.014, 0.123, 0.155 + 0.08 * i), 0.006, 6, true);
        }
        b.mat("steel", 0.2);
        b.pipe(0.006, 5, false, v(0, 0.12, 0.335), v(0, 0.165, 0.335), v(0, 0.165, 0.365), v(0, 0.12, 0.365));

        double[][] cylinders = {{1, 0.215}, {-1, 0.26}, {1, 0.435}, {-1, 0.48}};
        int n = 0;
        for (double[] c : cylinders) {
            double s = c[0], z = c[1];
            b.part("cylinder", n);
            b.push();
            b.aim(v(0, 0, z), v(s, 0, 0), v(0, 1, 0));
            b.mat("steel", 0.3);
            b.casting(0, 0, 0.165, 0.165, 0.03, 0.098, 0.112);
            b.mat("cylinder", 0.3);
            b.fins(0.112, 0.235, 11, 0.068, 0.085, 18);
            b.mat("alu", 0.3);
            b.fins(0.235, 0.35, 9, 0.070, 0.099, 18);
            b.casting(0, 0, 0.125, 0.150, 0.03, 0.345, 0.372);
            b.mat("enamel_red", 0.3);
            b.casting(0, 0, 0.140, 0.165, 0.035, 0.372, 0.379);
            b.loft(new double[][][]{EngineBuilder.roundedRect(0, 0, 0.116, 0.140, 0.032), EngineBuilder.roundedRect(0, 0, 0.112, 0.136, 0.030),
                EngineBuilder.roundedRect(0, 0, 0.096, 0.120, 0.026)}, new double[]{0.379, 0.398, 0.406}, false, true);
            b.mat("alu_smooth", 0.2);
            for (int k = -1; k <= 1; k++) {
                b.box(-0.040, 0.026 * k - 0.005, 0.404, 0.040, 0.026 * k + 0.005, 0.411);
            }
            b.studs(EngineBuilder.roundedRect(0, 0, 0.128, 0.153, 0.03), 8, 0.379, 0.0055, 0.006);
            b.pop();
            for (int k = -1; k <= 1; k += 2) {
                b.part("valves", n);
                b.mat("steel_light", 0.2);
                b.rod(v(s * 0.09, 0.09, z + 0.032 * k), v(s * 0.36, 0.055, z + 0.032 * k), 0.010, 7, false);
                // spark plugs above and below the head, and the leads to the magnetos
                b.part("plug", 2 * n + (k > 0 ? 1 : 0));
                b.mat("steel", 0.1);
                b.rod(v(s * 0.30, 0.085 * k, z - 0.03), v(s * 0.315, 0.128 * k, z - 0.03), 0.009, 6, true);
            }
            b.part("piping");
            b.mat("harness", 0.2);
            b.pipe(0.0055, 5, false, v(s * 0.315, 0.126, z - 0.03), v(s * 0.32, 0.15, z - 0.03), v(s * 0.13, 0.155, z), v(s * 0.075, 0.145, 0.60),
                v(s * 0.062, 0.10, 0.76), v(s * 0.062, 0.075, 0.775));
            // induction and exhaust under the cylinder
            b.part("carburetor");
            b.mat("alu_smooth", 0.3);
            b.pipe(0.021, 9, false, v(s * 0.08, -0.175, z + 0.01), v(s * 0.24, -0.185, z + 0.01), v(s * 0.315, -0.15, z + 0.04), v(s * 0.315, -0.07, z + 0.04));
            b.part("exhaust", s > 0 ? 0 : 1);
            b.mat("exhaust", 0.4);
            b.pipe(0.021, 9, false, v(s * 0.305, -0.07, z - 0.045), v(s * 0.305, -0.215, z - 0.045), v(s * 0.29, -0.235, z + 0.06), v(s * 0.255, -0.235, 0.62));
            n++;
        }
        for (int s = -1; s <= 1; s += 2) {
            b.part("exhaust", s > 0 ? 0 : 1);
            b.mat("exhaust", 0.4);
            b.pipe(0.027, 10, true, v(s * 0.262, -0.235, 0.52), v(s * 0.255, -0.235, 0.67), v(s * 0.25, -0.258, 0.805));
        }

        // oil sump with the carburettor under it
        b.part("sump");
        b.mat("alu", 0.4);
        b.casting(0, -0.165, 0.20, 0.105, 0.03, 0.14, 0.60);
        b.part("carburetor");
        b.mat("alu_smooth", 0.3);
        b.casting(0, -0.245, 0.105, 0.065, 0.015, 0.31, 0.43);
        b.casting(0, -0.275, 0.085, 0.030, 0.01, 0.30, 0.42);
        b.mat("brass", 0.1);
        b.rod(v(0.052, -0.235, 0.36), v(0.068, -0.235, 0.36), 0.010, 6, true);

        // accessory case at the back
        b.part("accessory_case");
        b.mat("paint_grey", 0.4);
        b.casting(0, -0.02, 0.21, 0.27, 0.05, 0.60, 0.67);
        b.mat("alu", 0.3);
        b.casting(0, -0.02, 0.222, 0.282, 0.055, 0.598, 0.608);
        b.studs(EngineBuilder.roundedRect(0, -0.02, 0.190, 0.250, 0.045), 14, 0.670, 0.006, 0.006);
        // webs of the casting, and where the oil goes in
        b.part("crankcase");
        b.mat("paint_grey", 0.4);
        for (int s = -1; s <= 1; s += 2) {
            for (double z : new double[]{0.165, 0.335, 0.372, 0.555}) {
                b.box(Math.min(s * 0.098, s * 0.107), -0.105, z - 0.005, Math.max(s * 0.098, s * 0.107), 0.095, z + 0.005);
            }
        }
        b.mat("alu", 0.2);
        b.rod(v(0.050, 0.105, 0.500), v(0.062, 0.152, 0.500), 0.017, 12, true);
        b.mat("yellow", 0.1);
        b.rod(v(0.062, 0.150, 0.500), v(0.066, 0.166, 0.500), 0.022, 12, true);
        b.part("magneto", 0);
        b.unit(0.062, 0.062, 0.67, 0.775, 0.043, "black");
        b.part("magneto", 1);
        b.unit(-0.062, 0.062, 0.67, 0.775, 0.043, "black");
        b.part("fuel_pump");
        b.unit(0.0, -0.075, 0.67, 0.79, 0.042, "white");
        b.unit(-0.075, -0.045, 0.67, 0.72, 0.026, "alu");
        b.mat("alu_smooth", 0.2);
        b.box(0.055, -0.115, 0.67, 0.105, -0.06, 0.72);
        b.part("piping");
        b.mat("hose", 0.2);
        b.pipe(0.009, 6, false, v(0.08, -0.09, 0.72), v(0.08, -0.09, 0.75), v(0.09, -0.20, 0.74), v(0.055, -0.245, 0.55), v(0.045, -0.245, 0.40));
        b.pipe(0.009, 6, false, v(-0.075, -0.045, 0.72), v(-0.075, -0.05, 0.78), v(-0.13, -0.14, 0.76), v(-0.12, -0.18, 0.55));

        // starter and alternator at the ring gear
        b.part("starter");
        b.unit(-0.135, -0.150, 0.075, 0.245, 0.036, "black");
        b.unit(0.135, -0.150, 0.092, 0.195, 0.056, "alu_smooth");
        b.push();
        b.translate(0.135, -0.150, 0);
        b.mat("steel", 0.2);
        b.turned(14, 0.070, 0.036, 0.074, 0.036, 0.078, 0.030, 0.084, 0.036, 0.088, 0.036);
        b.pop();
        b.mat("rubber", 0.2);
        b.beam(new double[]{-0.058, -0.084}, new double[]{0.113, -0.178}, 0.007, 0.073, 0.083, 0);
        b.beam(new double[]{0.101, 0.012}, new double[]{0.169, -0.140}, 0.007, 0.073, 0.083, 0);

        b.part("mount");
        for (int s = -1; s <= 1; s += 2) {
            for (int t = -1; t <= 1; t += 2) {
                b.mat("steel", 0.2);
                b.rod(v(s * 0.09, 0.09 * t, 0.60), v(s * 0.15, 0.135 * t, 0.69), 0.014, 7, true);
                b.mat("rubber", 0.2);
                b.rod(v(s * 0.146, 0.132 * t, 0.684), v(s * 0.170, 0.150 * t, 0.720), 0.028, 10, true);
            }
        }
        b.part("piping");
        b.plate(0.101, 0.02, 0.32, 0.40, 0.05, 1);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** Wright R-1820 Cyclone: nine cylinders in a star. */
    static Mesh[] radial() {
        EngineBuilder r = EngineBuilder.onShaft("radial_engine");
        r.part("crankshaft");
        r.outputFlange(0.075, 0.10);

        EngineBuilder b = EngineBuilder.onShaft("radial_engine");
        b.part("nose");
        b.mat("paint_grey", 0.5);
        b.turned(30, 0.080, 0.085, 0.088, 0.115, 0.105, 0.125, 0.150, 0.140, 0.215, 0.205, 0.255, 0.232, 0.285, 0.236);
        b.flange(0.285, 0.252, 0.016, 27);
        b.bolts(0.105, 0.108, 9, 0.007, -0.008);
        for (int i = 0; i < 9; i++) {
            // webs that carry the pull of the propeller
            b.around(20 + 40 * i);
            b.mat("paint_grey", 0.3);
            b.rod(v(0.134, 0, 0.140), v(0.205, 0, 0.212), 0.0085, 6, true);
            b.rod(v(0.205, 0, 0.212), v(0.234, 0, 0.258), 0.0085, 6, true);
            b.pop();
        }
        b.mat("brass", 0.1);
        b.push();
        b.aim(v(0, 0.176, 0.182), v(0, 0.72, -0.69), v(1, 0, 0));
        b.casting(0, 0, 0.060, 0.034, 0.008, -0.002, 0.004);
        b.pop();
        b.part("crankcase");
        b.mat("alu", 0.5);
        b.shell(36, 0.30, 0.235, 0.31, 0.262, 0.62, 0.262, 0.63, 0.235);
        for (int i = 0; i < 9; i++) {
            double angle = 90 + 40 * i;
            b.around(angle);
            b.part("cylinder", i);
            b.push();
            b.aim(v(0, 0, 0.46), v(1, 0, 0), v(0, 1, 0));
            b.mat("steel", 0.3);
            b.turned(16, 0.240, 0.112, 0.262, 0.112);
            b.bolts(0.262, 0.101, 8, 0.006, 0.008);
            b.mat("cylinder", 0.3);
            b.fins(0.270, 0.420, 8, 0.084, 0.098, 12);
            b.mat("alu", 0.3);
            b.fins(0.420, 0.590, 6, 0.095, 0.134, 14);
            b.turned(14, 0.588, 0.115, 0.612, 0.098, 0.622, 0.06);
            b.pop();
            for (int k = -1; k <= 1; k += 2) {
                // rocker boxes lean over the front and the back of the head
                b.part("valves", i);
                b.push();
                b.translate(0.615, 0, 0.46 + 0.088 * k);
                b.rotateY(24 * k);
                b.mat("alu", 0.3);
                b.casting(0, 0, 0.085, 0.092, 0.02, -0.055, 0.055);
                b.mat("black", 0.3);
                b.box(0.0425, -0.040, -0.046, 0.052, 0.040, 0.046);
                b.pop();
                b.mat("black", 0.2);
                b.rod(v(0.225, 0.036 * k, 0.325), v(0.600, 0.026 * k, 0.375), 0.0115, 7, false);
                b.mat("steel_light", 0.2);
                b.rod(v(0.222, 0.036 * k, 0.324), v(0.262, 0.036 * k, 0.330), 0.017, 8, true);
            }
            b.part("plug", i);
            b.mat("steel", 0.1);
            b.rod(v(0.52, 0.06, 0.355), v(0.525, 0.062, 0.305), 0.010, 6, true);
            b.part("piping");
            b.mat("harness", 0.2);
            b.pipe(0.006, 5, false, v(0.29, 0.085, 0.292), v(0.36, 0.095, 0.29), v(0.50, 0.085, 0.29), v(0.524, 0.062, 0.306));
            // induction pipe from the supercharger, exhaust stub into the collector
            b.part("intake", i);
            b.mat("black", 0.3);
            b.pipe(0.030, 9, false, v(0.30, 0.10, 0.715), v(0.40, 0.09, 0.715), v(0.555, 0.075, 0.67), v(0.565, 0.055, 0.57));
            b.part("exhaust", i);
            b.mat("exhaust", 0.4);
            b.pipe(0.030, 9, false, v(0.575, -0.05, 0.56), v(0.585, -0.06, 0.66), v(0.575, -0.10, 0.735));
            // sheet metal that keeps the air on the fins
            b.pop();
            b.around(angle + 20);
            b.part("piping");
            b.mat("alu_smooth", 0.3);
            b.box(0.33, -0.055, 0.512, 0.52, 0.055, 0.517);
            b.pop();
        }
        b.mat("harness", 0.3);
        b.torus(0.292, 0.29, 0.013, 36, 7);
        b.part("collector");
        b.mat("exhaust", 0.6);
        b.torus(0.745, 0.565, 0.046, 48, 14);
        b.pipe(0.060, 12, true, v(0.30, -0.47, 0.745), v(0.33, -0.50, 0.86), v(0.345, -0.52, 1.20));
        b.pipe(0.060, 12, true, v(-0.30, -0.47, 0.745), v(-0.33, -0.50, 0.86), v(-0.345, -0.52, 1.20));

        // supercharger and the accessories behind it
        b.part("supercharger");
        b.mat("alu", 0.5);
        b.turned(32, 0.62, 0.25, 0.63, 0.31, 0.665, 0.345, 0.765, 0.345, 0.800, 0.30, 0.830, 0.235, 0.840, 0.235);
        b.flange(0.840, 0.250, 0.016, 24);
        b.turned(28, 0.856, 0.225, 0.945, 0.215, 0.960, 0.19);
        b.part("starter");
        b.unit(0, 0, 0.95, 1.18, 0.066, "black");
        b.part("magneto", 0);
        b.unit(0.125, 0.115, 0.95, 1.10, 0.052, "alu_smooth");
        b.part("magneto", 1);
        b.unit(-0.125, 0.115, 0.95, 1.10, 0.052, "alu_smooth");
        b.part("starter");
        b.unit(0.02, -0.135, 0.95, 1.13, 0.055, "black");
        b.part("oil_pump");
        b.unit(-0.13, -0.075, 0.95, 1.04, 0.036, "steel");
        b.part("fuel_pump");
        b.mat("alu", 0.3);
        b.casting(0.135, -0.075, 0.075, 0.085, 0.015, 0.95, 1.06);
        b.part("piping");
        b.mat("harness", 0.2);
        b.pipe(0.016, 7, false, v(0.125, 0.150, 1.03), v(0.13, 0.27, 1.03), v(0.13, 0.41, 0.72), v(0.125, 0.40, 0.55), v(0.115, 0.27, 0.36), v(0.10, 0.265, 0.292));
        b.pipe(0.016, 7, false, v(-0.125, 0.150, 1.03), v(-0.13, 0.27, 1.03), v(-0.13, 0.41, 0.72), v(-0.125, 0.40, 0.55), v(-0.115, 0.27, 0.36), v(-0.10, 0.265, 0.292));
        // carburettor on top
        b.part("carburetor");
        b.mat("alu_smooth", 0.3);
        b.casting(0, 0.33, 0.20, 0.10, 0.02, 0.86, 1.05);
        b.casting(0, 0.265, 0.14, 0.09, 0.03, 0.84, 0.98);
        b.mat("bore", 0.2);
        b.box(-0.085, 0.3805, 0.875, 0.085, 0.383, 1.035);
        b.part("piping");
        b.mat("hose", 0.2);
        b.pipe(0.012, 6, false, v(0.135, -0.075, 1.06), v(0.14, -0.08, 1.10), v(0.20, 0.02, 1.08), v(0.17, 0.25, 1.05), v(0.09, 0.32, 1.0));
        // mounting ring
        b.part("mount");
        b.mat("primer", 0.4);
        b.torus(0.905, 0.42, 0.017, 36, 8);
        for (int i = 0; i < 9; i++) {
            b.around(110 + 40 * i);
            b.rod(v(0.33, 0, 0.745), v(0.42, 0, 0.905), 0.013, 7, false);
            b.pop();
        }
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** Packard V-1650-7 Merlin: a liquid-cooled V12 with the propeller shaft above the crankshaft. */
    static Mesh[] v12() {
        EngineBuilder r = EngineBuilder.onShaft("v12_engine");
        r.part("gear");
        r.outputFlange(0.070, 0.10);

        double crank = -0.135;
        EngineBuilder b = EngineBuilder.onShaft("v12_engine");
        // reduction gear: two gears one above the other in one casing
        b.part("gear");
        b.mat("engine_black", 0.6);
        b.loft(new double[][][]{
            EngineBuilder.pill(-0.02, 0.10, 0, 0.10), EngineBuilder.pill(-0.06, 0.145, 0, 0.145), EngineBuilder.pill(-0.11, 0.185, 0, 0.180),
            EngineBuilder.pill(crank, 0.200, 0, 0.195), EngineBuilder.pill(crank, 0.200, 0, 0.195)},
            new double[]{0.070, 0.095, 0.150, 0.205, 0.330}, true, true);
        b.mat("alu", 0.4);
        b.loft(new double[][][]{EngineBuilder.pill(crank, 0.214, 0, 0.209), EngineBuilder.pill(crank, 0.214, 0, 0.209)},
            new double[]{0.232, 0.250}, true, true);
        b.studs(EngineBuilder.pill(crank, 0.2065, 0, 0.2015), 22, 0.232, 0.0065, -0.008);
        // webs from the propeller shaft to the edge, and the maker's plate
        b.mat("engine_black", 0.4);
        for (double a : new double[]{20, 55, 90, 125, 160, 200, 340}) {
            double c = Math.cos(Math.toRadians(a)), s = Math.sin(Math.toRadians(a));
            b.rod(v(0.112 * c, 0.112 * s, 0.103), v(0.180 * c, 0.180 * s, 0.158), 0.009, 6, true);
            b.rod(v(0.180 * c, 0.180 * s, 0.158), v(0.196 * c, 0.196 * s, 0.215), 0.009, 6, true);
        }
        b.mat("alu", 0.2);
        b.push();
        b.translate(0, -0.190, 0);
        b.turned(24, 0.128, 0.050, 0.136, 0.062, 0.165, 0.062);
        b.bolts(0.136, 0.050, 6, 0.006, -0.012);
        b.pop();
        b.part("oil_pump");
        b.mat("alu", 0.3);
        b.unit(0, -0.27, 0.10, 0.17, 0.045, "alu");

        double[][] crankcase = {{-0.085, -0.455}, {0.085, -0.455}, {0.175, -0.36}, {0.205, -0.20}, {0.195, -0.10}, {0.095, 0.045},
            {-0.095, 0.045}, {-0.195, -0.10}, {-0.205, -0.20}, {-0.175, -0.36}};
        b.part("crankcase");
        b.mat("engine_black", 0.8);
        b.loft(new double[][][]{crankcase, crankcase}, new double[]{0.330, 1.640}, true, true);
        b.mat("alu", 0.4);
        for (int s = -1; s <= 1; s += 2) {
            b.part("crankcase");
            b.box(Math.min(s * 0.198, s * 0.222), -0.215, 0.345, Math.max(s * 0.198, s * 0.222), -0.190, 1.625);
            for (int i = 0; i < 12; i++) {
                b.mat("steel", 0.2);
                b.rod(v(s * 0.212, -0.190, 0.395 + 0.107 * i), v(s * 0.212, -0.180, 0.395 + 0.107 * i), 0.0075, 6, true);
                b.mat("alu", 0.4);
            }
            // the lower half: webs down to the sump, and the bolts of the sump
            b.mat("engine_black", 0.4);
            for (int i = 0; i < 8; i++) {
                double z = 0.4485 + 0.1605 * i;
                b.rod(v(s * 0.203, -0.215, z), v(s * 0.176, -0.355, z), 0.010, 6, true);
                b.rod(v(s * 0.176, -0.355, z), v(s * 0.098, -0.440, z), 0.010, 6, true);
            }
            b.mat("alu", 0.4);
            b.push();
            b.translate(s * 0.176, -0.358, 0);
            b.box(-0.012, -0.007, 0.345, 0.012, 0.007, 1.625);
            b.pop();
            for (int i = 0; i < 15; i++) {
                b.mat("steel", 0.2);
                b.rod(v(s * 0.186, -0.360, 0.380 + 0.086 * i), v(s * 0.197, -0.364, 0.380 + 0.086 * i), 0.0065, 6, true);
            }
            b.part("mount");
            for (int i = 0; i < 2; i++) {
                b.mat("steel", 0.3);
                b.box(Math.min(s * 0.195, s * 0.255), -0.255, 0.55 + 0.75 * i, Math.max(s * 0.195, s * 0.255), -0.215, 0.66 + 0.75 * i);
            }
            // cooling pipe along the block
            b.part("cooling", s > 0 ? 0 : 1);
            b.mat("alu_smooth", 0.3);
            b.pipe(0.026, 9, false, v(s * 0.13, -0.40, 1.68), v(s * 0.245, -0.33, 1.66), v(s * 0.262, -0.10, 1.60), v(s * 0.262, -0.075, 0.50), v(s * 0.255, -0.075, 0.435), v(s * 0.180, -0.075, 0.405));
            b.joint(v(s * 0.262, -0.0965, 1.490), v(s * 0.262, -0.0935, 1.370), 0.026);
            b.joint(v(s * 0.262, -0.0790, 0.670), v(s * 0.262, -0.0760, 0.550), 0.026);
        }

        for (int s = -1; s <= 1; s += 2) {
            int bank = s > 0 ? 0 : 1;
            b.push();
            b.translate(0, crank, 0);
            b.rotateZ(-30 * s);
            b.part("bank", bank);
            b.mat("engine_black", 0.6);
            b.box(-0.092, 0.155, 0.355, 0.092, 0.415, 1.600);
            b.mat("alu", 0.5);
            b.box(-0.100, 0.415, 0.345, 0.100, 0.428, 1.610);
            b.part("head", bank);
            b.mat("engine_black", 0.6);
            b.box(-0.096, 0.428, 0.350, 0.096, 0.515, 1.605);
            b.mat("alu", 0.5);
            b.box(-0.086, 0.515, 0.340, 0.086, 0.524, 1.610);
            b.mat("engine_black", 0.6);
            b.casting(0, 0.545, 0.150, 0.058, 0.026, 0.338, 1.615);
            // ribs along the cover, the plate with the maker's name, and the nuts that hold it
            b.mat("alu_smooth", 0.3);
            for (int k = -1; k <= 1; k += 2) {
                b.box(k * 0.030 - 0.004, 0.572, 0.380, k * 0.030 + 0.004, 0.580, 1.575);
            }
            b.mat("enamel_red", 0.2);
            b.box(-0.024, 0.572, 0.800, 0.024, 0.5765, 1.160);
            b.mat("brass", 0.1);
            for (int k = 0; k < 7; k++) {
                b.box(-0.014, 0.576, 0.835 + 0.044 * k, 0.014, 0.579, 0.861 + 0.044 * k);
            }
            for (int k = 0; k < 4; k++) {
                b.rod(v(0, 0.571, 0.430 + (k < 2 ? 0.27 * k : 0.27 * k + 0.28)), v(0, 0.584, 0.430 + (k < 2 ? 0.27 * k : 0.27 * k + 0.28)), 0.012, 6, true);
            }
            for (int i = 0; i < 7; i++) {
                b.mat("steel_light", 0.2);
                for (int e = -1; e <= 1; e += 2) {
                    b.rod(v(e * 0.078, 0.522, 0.375 + 0.2 * i), v(e * 0.078, 0.534, 0.375 + 0.2 * i), 0.007, 6, true);
                }
            }
            for (int i = 0; i < 6; i++) {
                double z = 0.455 + 0.206 * i;
                // ejector stubs on the outside
                b.part("exhaust", 6 * bank + i);
                b.mat("steel", 0.2);
                b.box(Math.min(s * 0.095, s * 0.104), 0.438, z - 0.050, Math.max(s * 0.095, s * 0.104), 0.500, z + 0.050);
                b.mat("exhaust", 0.4);
                b.push();
                b.translate(0, 0.470, 0);
                b.pipe(0.027, 9, true, v(s * 0.100, 0, z - 0.012), v(s * 0.150, -0.004, z - 0.008), v(s * 0.176, -0.010, z + 0.035), v(s * 0.186, -0.014, z + 0.120));
                b.pop();
                // induction branches on the inside
                b.part("intake", 6 * bank + i);
                b.mat("alu_smooth", 0.3);
                b.rod(v(-s * 0.185, 0.405, z), v(-s * 0.094, 0.470, z), 0.027, 9, false);
                // two plugs for each cylinder
                b.part("plug", 6 * bank + i);
                b.mat("steel", 0.1);
                b.rod(v(s * 0.092, 0.360, z + 0.045), v(s * 0.118, 0.366, z + 0.045), 0.010, 6, true);
                b.part("piping");
                b.mat("harness", 0.2);
                b.pipe(0.0055, 5, false, v(s * 0.116, 0.366, z + 0.045), v(s * 0.138, 0.362, z + 0.045), v(s * 0.128, 0.318, z + 0.05));
            }
            b.part("piping");
            b.mat("harness", 0.4);
            b.pipe(0.015, 7, false, v(s * 0.120, 0.312, 0.44), v(s * 0.120, 0.312, 1.56), v(s * 0.120, 0.30, 1.66), v(s * 0.11, 0.24, 1.70));
            b.part("cooling", bank);
            b.mat("alu_smooth", 0.3);
            b.pipe(0.022, 9, false, v(-s * 0.05, 0.475, 0.36), v(-s * 0.05, 0.475, 0.315), v(-s * 0.13, 0.42, 0.305), v(-s * 0.19, 0.36, 0.36), v(-s * 0.19, 0.36, 0.42));
            b.pop();
        }

        // intake trunk between the banks
        b.part("intake_trunk");
        b.mat("alu", 0.6);
        b.casting(0, 0.262, 0.150, 0.130, 0.05, 0.400, 1.640);
        b.mat("alu_smooth", 0.3);
        for (int i = 0; i < 5; i++) {
            b.box(-0.077, 0.255, 0.555 + 0.206 * i, 0.077, 0.331, 0.563 + 0.206 * i);
        }

        // two-stage supercharger, aftercooler on top, carburettor underneath
        b.part("supercharger");
        b.push();
        b.translate(0, -0.095, 0);
        b.mat("alu", 0.6);
        b.turned(34, 1.635, 0.24, 1.650, 0.29, 1.690, 0.318, 1.780, 0.318, 1.815, 0.27, 1.850, 0.255);
        b.turned(34, 1.840, 0.25, 1.860, 0.285, 1.895, 0.298, 1.965, 0.298, 2.000, 0.25, 2.030, 0.18, 2.045, 0.14);
        b.flange(1.690, 0.332, 0.016, 30);
        b.flange(1.905, 0.312, 0.014, 28);
        b.pop();
        b.part("aftercooler");
        b.mat("engine_black", 0.5);
        b.casting(0, 0.325, 0.300, 0.190, 0.03, 1.660, 1.960);
        b.mat("alu", 0.5);
        b.casting(0, 0.265, 0.24, 0.10, 0.03, 1.600, 1.690);
        b.casting(0, 0.425, 0.315, 0.012, 0.004, 1.650, 1.970);
        b.part("supercharger");
        b.mat("alu", 0.4);
        b.pipe(0.075, 12, false, v(0, 0.05, 2.02), v(0, 0.06, 2.095), v(0, 0.24, 2.085), v(0, 0.30, 1.94));
        b.part("carburetor");
        b.mat("alu_smooth", 0.4);
        b.casting(0, -0.445, 0.230, 0.130, 0.02, 1.750, 2.020);
        b.mat("alu", 0.4);
        b.pipe(0.080, 12, false, v(0, -0.42, 1.98), v(0, -0.41, 2.105), v(0, -0.20, 2.105), v(0, -0.12, 2.02));
        b.mat("bore", 0.2);
        b.box(-0.095, -0.5125, 1.770, 0.095, -0.510, 1.990);
        b.part("starter");
        b.unit(0.10, -0.02, 2.03, 2.22, 0.052, "steel");
        b.unit(-0.105, -0.02, 2.03, 2.17, 0.045, "black");
        b.part("magneto", 0);
        b.unit(0.215, 0.090, 1.640, 1.800, 0.055, "alu_smooth");
        b.part("magneto", 1);
        b.unit(-0.215, 0.090, 1.640, 1.800, 0.055, "alu_smooth");
        b.part("starter");
        b.unit(-0.275, -0.205, 0.90, 1.18, 0.062, "black");
        b.part("fuel_pump");
        b.unit(0.270, -0.215, 1.42, 1.62, 0.052, "steel");
        b.part("coolant_pump");
        b.unit(0.130, -0.40, 1.640, 1.735, 0.062, "alu");
        b.unit(-0.130, -0.40, 1.640, 1.735, 0.062, "alu");
        b.part("piping");
        b.mat("hose", 0.3);
        b.pipe(0.013, 6, false, v(-0.105, -0.06, 2.12), v(-0.20, -0.12, 2.16), v(-0.31, -0.20, 1.95), v(-0.26, -0.33, 1.60), v(-0.19, -0.36, 1.2));
        b.pipe(0.013, 6, false, v(0.10, -0.07, 2.16), v(0.18, -0.16, 2.19), v(0.31, -0.24, 1.95), v(0.24, -0.38, 1.70), v(0.15, -0.44, 1.80));
        b.plate(0.2205, -0.15, 0.95, 1.05, 0.055, 1);
        return new Mesh[]{b.mesh, r.mesh};
    }
}
