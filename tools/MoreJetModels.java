/** The fighter's engine, the giant fan, the pulsejet and the ramjet. Sizes in metres. */
class MoreJetModels extends Kit {
    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** Pratt & Whitney F119: a thick round body that ends in a flat, wedge-shaped nozzle. {body, turning parts} */
    static Mesh[] fighter() {
        EngineBuilder r = EngineBuilder.onAxis();
        r.mat("blade", 0.4);
        r.each("fan_blade");
        r.blades(24, -0.560, 0.170, 0.472, 0.150, 0.210, 30, 60, 0.014, 4);
        r.part("shaft");
        r.each(null);
        r.mat("steel", 0.4);
        r.turned(26, -0.655, 0.150, -0.470, 0.185);

        EngineBuilder b = EngineBuilder.onAxis();
        b.part("intake");
        b.mat("alu_smooth", 0.6);
        b.shell(44, -0.450, 0.474, -0.850, 0.482, -0.890, 0.490, -0.900, 0.502, -0.885, 0.512, -0.840, 0.515, -0.320, 0.522);
        b.flange(-0.870, 0.534, 0.016, 36);
        b.part("casing");
        b.flange(-0.335, 0.542, 0.016, 40);
        // guide vanes and the bullet they hold
        b.part("intake");
        b.mat("titanium", 0.4);
        b.shell(26, -0.890, 0.0, -0.885, 0.040, -0.850, 0.095, -0.780, 0.138, -0.660, 0.152);
        b.blades(18, -0.755, 0.130, 0.480, 0.120, 0.120, 5, 5, 0.014, 1);
        b.part("casing");
        b.mat("bore", 0.4);
        b.shell(30, -0.440, 0.0, -0.440, 0.476);

        // fan case, compressor case, long smooth bypass duct
        b.mat("titanium", 0.8);
        b.shell(44, -0.318, 0.520, -0.250, 0.522, 0.180, 0.530, 0.200, 0.530);
        for (int row = 0; row < 3; row++) {
            double z = -0.220 + 0.135 * row;
            b.mat("steel_light", 0.4);
            b.shell(44, z - 0.012, 0.520, z - 0.010, 0.538, z + 0.010, 0.538, z + 0.012, 0.520);
        }
        b.flange(0.190, 0.552, 0.016, 40);
        b.part("bypass");
        b.mat("titanium", 1);
        b.shell(44, 0.206, 0.530, 0.320, 0.552, 0.500, 0.560, 1.700, 0.560, 1.790, 0.556, 1.800, 0.556);
        for (double z : new double[]{0.640, 1.060, 1.480}) {
            b.flange(z, 0.576, 0.014, 40);
        }
        b.flange(1.795, 0.580, 0.018, 44);
        // access panels on the duct
        for (int i = 0; i < 6; i++) {
            b.around(20 + 60 * i);
            b.mat("steel_light", 0.3);
            b.casting(0.562, 0, 0.012, 0.180, 0.003, 0.760, 0.960);
            b.mat("alu", 0.2);
            b.rod(v(0.556, 0.040, 1.250), v(0.578, 0.040, 1.250), 0.030, 12, true);
            b.pop();
        }

        // gearbox and everything it drives, under the belly
        b.part("accessory_case");
        b.mat("magnesium", 0.6);
        b.casting(0, -0.572, 0.560, 0.070, 0.028, -0.080, 0.170);
        b.casting(0, -0.565, 0.260, 0.090, 0.035, 0.170, 0.330);
        b.part("starter");
        b.unit(0.200, -0.560, -0.270, -0.075, 0.058, "black");
        b.part("oil_pump");
        b.unit(-0.200, -0.560, -0.250, -0.075, 0.056, "alu_smooth");
        b.part("fuel_pump");
        b.unit(0.205, -0.560, 0.165, 0.400, 0.055, "steel");
        b.unit(-0.205, -0.560, 0.165, 0.370, 0.057, "alu");
        b.part("starter");
        b.unit(0.000, -0.566, 0.330, 0.520, 0.052, "black");
        b.part("oil_pump");
        b.mat("primer", 0.5);
        b.casting(0.330, -0.450, 0.180, 0.090, 0.020, 0.470, 0.900);
        b.part("controller");
        b.mat("electronics", 0.4);
        b.casting(-0.330, -0.450, 0.200, 0.090, 0.015, 0.420, 0.820);
        b.part("piping");
        b.mat("steel_light", 0.3);
        for (int i = 0; i < 5; i++) {
            double a = Math.toRadians(-112 + 11 * i), rr = 0.584;
            b.pipe(0.0105 + 0.002 * (i % 2), 7, false, v(rr * Math.cos(a), rr * Math.sin(a), 0.360), v(rr * Math.cos(a), rr * Math.sin(a), 1.300 + 0.100 * i),
                v(rr * Math.cos(a + 0.35), rr * Math.sin(a + 0.35), 1.420 + 0.100 * i), v(rr * Math.cos(a + 0.35), rr * Math.sin(a + 0.35), 1.900));
        }
        b.mat("harness", 0.3);
        for (int s = -1; s <= 1; s += 2) {
            double c = 0.584 * Math.cos(Math.toRadians(-52)) * s, y = 0.584 * Math.sin(Math.toRadians(-52));
            b.pipe(0.012, 7, false, v(c, y, 0.920), v(c, y, 1.680), v(c * 1.25, y * 0.72, 1.780), v(c * 1.25, y * 0.72, 1.960));
        }

        // afterburner, then round turns into flat
        b.part("afterburner");
        b.mat("exhaust", 0.9);
        b.shell(44, 1.813, 0.545, 1.860, 0.556, 2.440, 0.556, 2.450, 0.550);
        b.mat("steel_light", 0.3);
        b.torus(1.905, 0.590, 0.012, 44, 6);
        for (int i = 0; i < 16; i++) {
            b.around(22.5 * i);
            b.mat("steel", 0.1);
            b.rod(v(0.552, 0, 1.905), v(0.584, 0, 1.905), 0.013, 7, true);
            b.pop();
        }
        for (double z : new double[]{2.080, 2.260}) {
            b.mat("steel", 0.5);
            b.shell(44, z - 0.012, 0.552, z - 0.010, 0.570, z + 0.010, 0.570, z + 0.012, 0.552);
        }
        b.flange(2.440, 0.582, 0.018, 44);
        b.part("nozzle");
        int n = 40;
        double[][][] outer = {EngineBuilder.oval(0, 0.552, 0.552, 2, n), EngineBuilder.oval(0, 0.560, 0.520, 2.8, n), EngineBuilder.oval(0, 0.575, 0.470, 5, n), EngineBuilder.oval(0, 0.580, 0.450, 12, n)};
        b.mat("titanium", 0.9);
        b.loft(outer, new double[]{2.458, 2.640, 2.850, 3.060}, false, false);
        b.part("afterburner");
        b.mat("burnt", 0.8);
        b.shell(40, 2.460, 0.520, 1.900, 0.520, 1.900, 0.0);
        b.part("nozzle");
        double[][][] inner = {EngineBuilder.oval(0, 0.520, 0.520, 2, n), EngineBuilder.oval(0, 0.530, 0.440, 4, n), EngineBuilder.oval(0, 0.545, 0.330, 14, n), EngineBuilder.oval(0, 0.545, 0.240, 14, n)};
        b.duct(inner, new double[]{2.460, 2.750, 3.060, 3.350});
        // side walls and the two flaps that steer the jet up and down
        for (int s = -1; s <= 1; s += 2) {
            b.push();
            b.translate(s * 0.562, 0, 0);
            b.mat("titanium", 0.7);
            b.plate(new double[][]{{-0.450, 3.030}, {0.450, 3.030}, {0.400, 3.420}, {0.240, 3.820}, {0.060, 3.960}, {-0.060, 3.960}, {-0.240, 3.820}, {-0.400, 3.420}},
                v(0, 1, 0), v(0, 0, 1), 0.036);
            b.pop();
            b.mat("steel", 0.3);
            b.rod(v(s * 0.545, 0.300, 3.350), v(s * 0.600, 0.300, 3.350), 0.045, 14, true);
            b.rod(v(s * 0.545, -0.300, 3.350), v(s * 0.600, -0.300, 3.350), 0.045, 14, true);
        }
        for (int s = -1; s <= 1; s += 2) {
            b.part("nozzle");
            double x = 0.535;
            // a flap is a wedge: outer skin, inner skin, a sawn edge
            double[][] skin = {{-x, 3.330}, {x, 3.330}, {x, 3.880}, {x * 0.5, 4.090}, {0, 3.940}, {-x * 0.5, 4.090}, {-x, 3.880}};
            b.push();
            b.translate(0, s * 0.355, 3.330);
            b.rotateX(s * 11.5);
            b.translate(0, 0, -3.330);
            b.mat("titanium", 0.7);
            b.plate(skin, v(1, 0, 0), v(0, 0, 1), 0.016);
            b.pop();
            b.push();
            b.translate(0, s * 0.215, 3.330);
            b.rotateX(s * 1.5);
            b.translate(0, 0, -3.330);
            b.mat("burnt", 0.6);
            b.plate(skin, v(1, 0, 0), v(0, 0, 1), 0.016);
            b.pop();
            // outer skin that joins the body to the flap
            b.mat("titanium", 0.7);
            b.push();
            b.translate(0, s * 0.450, 3.050);
            b.rotateX(s * 17);
            b.translate(0, 0, -3.050);
            b.plate(new double[][]{{-x, 3.040}, {x, 3.040}, {x, 3.360}, {-x, 3.360}}, v(1, 0, 0), v(0, 0, 1), 0.014);
            b.pop();
            for (int k = -1; k <= 1; k++) {
                b.part("actuator", (s > 0 ? 3 : 0) + k + 1);
                b.mat("steel", 0.3);
                b.rod(v(0.330 * k, s * 0.500, 2.780), v(0.330 * k, s * 0.470, 3.030), 0.022, 9, true);
                b.mat("steel_light", 0.2);
                b.rod(v(0.330 * k, s * 0.470, 3.030), v(0.330 * k, s * 0.385, 3.300), 0.012, 8, true);
            }
        }
        // rings that hold the flame, seen from behind
        b.part("afterburner");
        b.mat("exhaust", 0.4);
        for (double rr : new double[]{0.170, 0.340}) {
            b.shell(28, 2.020, rr, 2.060, rr + 0.026, 2.054, rr + 0.018, 2.026, rr, 2.054, rr - 0.018, 2.060, rr - 0.026, 2.020, rr);
        }
        b.blades(9, 2.015, 0.04, 0.518, 0.03, 0.03, 0, 0, 0.016, 1);
        b.mat("bore", 0.4);
        b.turned(20, 1.900, 0.200, 1.990, 0.140, 2.060, 0.0);
        b.part("piping");
        b.plate(0.566, -0.090, 1.120, 1.240, 0.070, 1);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** General Electric GE90-115B in its nacelle: 22 swept blades of carbon fibre, 3.3 m across. {body, turning parts} */
    static Mesh[] large() {
        EngineBuilder r = EngineBuilder.onAxis();
        r.mat("composite", 1);
        r.each("fan_blade");
        r.blades(22, -0.980, 0.420, 1.640, 0.340, 0.640, 22, 60, 0.050, 6);
        r.part("spinner");
        r.each(null);
        r.mat("spinner", 2);
        r.wrapped(40, -1.700, 0.0, -1.680, 0.050, -1.560, 0.160, -1.380, 0.280, -1.200, 0.372, -1.060, 0.420, -0.800, 0.450);

        EngineBuilder b = EngineBuilder.onAxis();
        b.part("intake");
        b.mat("lip", 1.6);
        b.shell(64, -1.640, 1.610, -1.820, 1.625, -1.930, 1.660, -1.990, 1.715, -1.985, 1.775, -1.920, 1.820, -1.800, 1.850, -1.640, 1.872);
        b.part("cowl");
        b.mat("cowl", 1);
        b.wrapped(64, -1.640, 1.872, -1.200, 1.895, -0.600, 1.900, 0.200, 1.885, 1.000, 1.830, 1.700, 1.735, 2.200, 1.640);
        b.mat("alu_smooth", 0.8);
        b.shell(64, 2.200, 1.640, 2.200, 1.622);
        b.mat("liner", 0.8);
        b.shell(64, 2.200, 1.622, 1.500, 1.690, 0.600, 1.720, -0.300, 1.680, -0.700, 1.655, -1.250, 1.655);
        b.shell(64, -1.250, 1.655, -1.640, 1.610);
        for (int s = -1; s <= 1; s += 2) {
            b.around(90 + 46 * s);
            b.mat("white", 0.8);
            b.plate(new double[][]{{1.880, -1.000}, {2.040, -0.420}, {2.050, -0.220}, {1.880, -0.080}}, v(1, 0, 0), v(0, 0, 1), 0.020);
            b.pop();
        }

        // the core: vanes, inner cowling, turbine exhaust and plug
        b.part("fan_case");
        b.mat("alu", 1);
        b.shell(48, -0.790, 0.460, -0.520, 0.640);
        b.part("casing");
        b.mat("bore", 0.8);
        b.shell(44, -0.300, 0.560, -0.300, 0.930);
        b.mat("alu_smooth", 0.8);
        b.shell(52, -0.300, 0.880, -0.480, 0.905, -0.505, 0.920, -0.480, 0.936, -0.300, 0.965);
        b.mat("steel", 0.6);
        b.blades(48, -0.420, 0.600, 0.915, 0.09, 0.09, -12, -12, 0.014, 1);
        b.part("fan_case");
        b.mat("alu", 0.8);
        b.blades(46, 0.050, 0.960, 1.690, 0.230, 0.230, -14, -10, 0.024, 2);
        b.blades(10, 0.520, 1.000, 1.700, 0.300, 0.300, 0, 0, 0.060, 1);
        b.part("casing");
        b.mat("core_cowl", 2.4);
        b.shell(56, -0.300, 0.965, 0.100, 1.040, 0.700, 1.110, 1.500, 1.110, 2.300, 1.010, 3.100, 0.850, 3.700, 0.700);
        b.part("nozzle");
        b.mat("exhaust", 1.4);
        b.shell(48, 3.690, 0.700, 3.710, 0.710, 4.250, 0.610, 4.250, 0.592);
        b.mat("burnt", 1);
        b.shell(48, 4.250, 0.592, 3.450, 0.640);
        b.mat("bore", 0.8);
        b.shell(44, 3.450, 0.650, 3.450, 0.0);
        b.mat("exhaust", 0.6);
        b.blades(30, 3.520, 0.400, 0.636, 0.10, 0.10, 20, 25, 0.018, 1);
        b.mat("exhaust", 1.4);
        b.shell(40, 3.470, 0.420, 3.800, 0.435, 4.200, 0.375, 4.600, 0.250, 4.950, 0.110, 5.200, 0.030, 5.250, 0.0);

        // pylon through the bypass duct and out over the top
        b.part("pylon");
        b.mat("white", 1.4);
        double[][][] pylon = {EngineBuilder.roundedRect(0, 1.380, 0.08, 0.76, 0.03), EngineBuilder.roundedRect(0, 1.380, 0.30, 0.76, 0.10),
            EngineBuilder.roundedRect(0, 1.350, 0.34, 0.86, 0.10), EngineBuilder.roundedRect(0, 1.290, 0.28, 1.00, 0.08), EngineBuilder.roundedRect(0, 1.260, 0.06, 1.04, 0.024)};
        b.loft(pylon, new double[]{0.900, 1.150, 1.900, 2.600, 3.300}, true, true);
        double[][][] mount = {EngineBuilder.roundedRect(0, 1.895, 0.20, 0.05, 0.02), EngineBuilder.roundedRect(0, 1.900, 0.34, 0.10, 0.04),
            EngineBuilder.roundedRect(0, 1.880, 0.34, 0.10, 0.04), EngineBuilder.roundedRect(0, 1.780, 0.34, 0.12, 0.04), EngineBuilder.roundedRect(0, 1.660, 0.34, 0.14, 0.04)};
        b.loft(mount, new double[]{-0.300, -0.050, 0.700, 1.500, 2.200}, true, true);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** Argus As 014: shutters in front, a fat chamber, a long pipe. No moving part but the shutters. */
    static Mesh pulsejet() {
        EngineBuilder b = EngineBuilder.onAxis();
        // round fairing in front with the shutter grid behind it
        b.part("intake");
        b.mat("sheet", 0.6);
        b.shell(36, -0.480, 0.240, -0.620, 0.246, -0.655, 0.255, -0.660, 0.264, -0.648, 0.271, -0.600, 0.273, -0.020, 0.273);
        b.part("grid");
        b.mat("steel", 0.3);
        b.shell(36, -0.480, 0.0, -0.480, 0.240);
        for (int i = -4; i <= 4; i++) {
            b.part("shutter", i + 4);
            double y = 0.052 * i, half = Math.sqrt(0.236 * 0.236 - y * y) - 0.004;
            b.mat("alu", 0.3);
            b.box(-half, y - 0.0075, -0.545, half, y + 0.0075, -0.476);
            b.mat("steel_light", 0.3);
            // the spring strips between the bars, slightly open
            if (i < 4) {
                double yy = y + 0.026, h2 = Math.sqrt(0.236 * 0.236 - Math.max(yy * yy, y * y)) - 0.012;
                b.box(-h2, yy - 0.0085, -0.520, h2, yy - 0.0060, -0.478);
                b.box(-h2, yy + 0.0060, -0.520, h2, yy + 0.0085, -0.478);
            }
        }
        for (int i = -1; i <= 1; i++) {
            b.part("shutter", 10 + i);
            b.mat("steel", 0.3);
            double x = 0.110 * i, half = Math.sqrt(0.236 * 0.236 - x * x) - 0.004;
            b.box(x - 0.005, -half, -0.560, x + 0.005, half, -0.500);
        }
        // hoops where the sheets are welded together
        b.part("chamber");
        b.mat("sheet", 0.7);
        b.flange(-0.030, 0.283, 0.014, 24);
        b.mat("exhaust", 0.9);
        b.shell(36, -0.016, 0.262, 0.000, 0.270, 0.780, 0.270, 0.900, 0.258, 1.250, 0.205, 1.350, 0.196, 2.980, 0.196, 3.000, 0.200, 3.000, 0.190);
        b.mat("burnt", 0.8);
        b.shell(32, 3.000, 0.190, 2.000, 0.188, 1.300, 0.188);
        b.mat("bore", 0.5);
        b.shell(28, 1.300, 0.190, 1.300, 0.0);
        for (double[] hoop : new double[][]{{0.260, 0.270}, {0.560, 0.270}, {1.700, 0.196}, {2.350, 0.196}, {2.900, 0.196}}) {
            b.mat("steel", 0.4);
            b.shell(36, hoop[0] - 0.014, hoop[1] - 0.002, hoop[0] - 0.012, hoop[1] + 0.008, hoop[0] + 0.012, hoop[1] + 0.008, hoop[0] + 0.014, hoop[1] - 0.002);
        }
        // yoke at the front, post at the back, a spark plug on top for the first bang
        for (int s = -1; s <= 1; s += 2) {
            b.part("mount");
            b.mat("steel", 0.3);
            b.rod(v(s * 0.262, 0, 0.120), v(s * 0.284, 0, 0.120), 0.040, 14, true);
            b.mat("sheet", 0.3);
            b.casting(s * 0.272, -0.060, 0.014, 0.160, 0.005, 0.085, 0.155);
        }
        b.mat("sheet", 0.4);
        b.loft(new double[][][]{EngineBuilder.oval(-0.225, 0.028, 0.045, 2.5, 16), EngineBuilder.oval(-0.225, 0.040, 0.050, 2.5, 16), EngineBuilder.oval(-0.225, 0.028, 0.045, 2.5, 16)},
            new double[]{1.560, 1.700, 1.840}, true, true);
        b.part("plug");
        b.mat("steel", 0.1);
        b.rod(v(0, 0.262, 0.420), v(0, 0.276, 0.420), 0.016, 7, true);
        b.mat("ceramic", 0.1);
        b.rod(v(0, 0.270, 0.420), v(0, 0.278, 0.420), 0.009, 7, true);
        b.part("piping");
        b.mat("harness", 0.2);
        b.pipe(0.0055, 5, false, v(0, 0.277, 0.420), v(0.030, 0.277, 0.380), v(0.060, 0.274, 0.100), v(0.060, 0.278, -0.200), v(0.060, 0.262, -0.260));
        // fuel comes to nine nozzles behind the grid
        b.part("injector");
        b.mat("steel_light", 0.2);
        b.pipe(0.009, 7, false, v(-0.080, 0.262, 0.000), v(-0.080, 0.270, -0.060), v(-0.080, 0.270, -0.260), v(-0.080, 0.250, -0.300));
        b.pipe(0.007, 7, false, v(0.080, -0.262, 0.030), v(0.080, -0.270, -0.050), v(0.080, -0.270, -0.330), v(0.080, -0.250, -0.360));
        b.mat("brass", 0.1);
        b.rod(v(-0.080, 0.258, -0.160), v(-0.080, 0.276, -0.160), 0.017, 8, true);
        b.part("piping");
        b.plate(0.274, 0.040, -0.300, -0.210, 0.050, 1);
        return b.mesh;
    }

    /** The ramjet of the Leduc 0.10: a pipe in a pipe, with five rings of burners one behind the other. */
    static Mesh ramjet() {
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("intake");
        b.mat("lip", 0.8);
        b.shell(48, -0.760, 0.420, -0.850, 0.426, -0.890, 0.440, -0.900, 0.455, -0.888, 0.470, -0.850, 0.482, -0.760, 0.498);
        b.part("casing");
        b.mat("alu_smooth", 0.9);
        b.shell(48, -0.760, 0.498, -0.500, 0.532, -0.100, 0.555, 0.500, 0.558, 1.100, 0.552, 1.650, 0.522, 2.100, 0.480, 2.320, 0.452);
        b.mat("steel", 0.5);
        for (double[] seam : new double[][]{{-0.500, 0.532}, {0.100, 0.557}, {0.700, 0.557}, {1.300, 0.543}, {1.850, 0.505}}) {
            b.shell(48, seam[0] - 0.008, seam[1] - 0.004, seam[0] - 0.007, seam[1] + 0.004, seam[0] + 0.007, seam[1] + 0.004, seam[0] + 0.008, seam[1] - 0.004);
        }
        // inlet widens: the air slows down and its pressure rises
        b.mat("alu", 0.8);
        b.shell(44, 0.400, 0.505, 0.000, 0.500, -0.400, 0.470, -0.760, 0.420);
        // the round body in the middle, where the first Leduc carried its pilot
        b.part("body");
        b.mat("alu_smooth", 0.6);
        b.shell(30, -0.820, 0.0, -0.800, 0.040, -0.700, 0.100, -0.500, 0.158, -0.250, 0.178, 0.050, 0.165, 0.300, 0.110, 0.420, 0.040, 0.440, 0.0);
        b.mat("alu", 0.4);
        b.blades(6, -0.250, 0.165, 0.485, 0.300, 0.260, 0, 0, 0.032, 1);
        // burner rings: gutters behind which the flame can stand
        b.mat("exhaust", 0.6);
        double[] radii = {0.090, 0.170, 0.250, 0.330, 0.410};
        for (int i = 0; i < radii.length; i++) {
            b.part("flame_holder", i);
            double z = 0.520 + 0.070 * i, rr = radii[i];
            b.shell(32, z, rr, z + 0.045, rr + 0.028, z + 0.038, rr + 0.019, z + 0.007, rr, z + 0.038, rr - 0.019, z + 0.045, rr - 0.028, z, rr);
        }
        b.part("flame_holder", 0);
        b.mat("exhaust", 0.4);
        b.blades(6, 0.560, 0.060, 0.500, 0.05, 0.05, 0, 0, 0.018, 1);
        b.mat("steel_light", 0.3);
        for (int i = 0; i < 6; i++) {
            b.part("injector", i);
            b.around(60 * i);
            b.rod(v(0.060, 0, 0.505), v(0.505, 0, 0.505), 0.009, 7, false);
            b.pop();
        }
        b.part("liner");
        b.mat("burnt", 1);
        b.shell(44, 2.330, 0.436, 2.100, 0.455, 1.500, 0.500, 0.900, 0.510, 0.400, 0.505);
        // nozzle
        b.part("nozzle");
        b.mat("exhaust", 0.8);
        b.shell(48, 2.310, 0.452, 2.325, 0.462, 2.440, 0.444, 2.450, 0.440, 2.450, 0.428);
        b.mat("burnt", 0.6);
        b.shell(44, 2.450, 0.428, 2.320, 0.438);
        // fuel pump and igniter in a small fairing underneath, mount on top
        b.part("fuel_pump");
        b.mat("alu_smooth", 0.4);
        b.loft(new double[][][]{EngineBuilder.oval(-0.530, 0.030, 0.012, 2.2, 20), EngineBuilder.oval(-0.525, 0.095, 0.034, 2.6, 20), EngineBuilder.oval(-0.525, 0.095, 0.034, 2.6, 20), EngineBuilder.oval(-0.530, 0.020, 0.010, 2.2, 20)},
            new double[]{0.050, 0.200, 0.750, 1.050}, true, true);
        b.part("mount");
        b.mat("alu", 0.4);
        b.casting(0, 0.545, 0.160, 0.030, 0.010, 0.050, 0.900);
        b.part("nozzle");
        b.bolts(2.3255, 0.4605, 20, 0.006, 0.006);
        b.part("piping");
        b.plate(0.556, 0.040, 0.800, 0.900, 0.055, 1);
        return b.mesh;
    }
}
