/** The JATO bottle, both hydrogen engines and the F-1. Nothing on them turns where one could see it. Sizes in metres. */
class MoreRocketModels extends Kit {
    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    private static double[] at(double degrees, double radius, double z) {
        double a = Math.toRadians(degrees);
        return v(radius * Math.cos(a), radius * Math.sin(a), z);
    }

    /** Aerojet 15KS-1000: a steel bottle full of propellant with a small nozzle. */
    static Mesh bottle() {
        EngineBuilder b = EngineBuilder.onAxis();
        // threaded boss and igniter in the front end
        b.part("igniter");
        b.mat("steel", 0.3);
        b.turned(20, 0, 0.040, 0.004, 0.044, 0.030, 0.044, 0.036, 0.036);
        b.bolts(0.004, 0.034, 6, 0.005, -0.004);
        b.part("case");
        b.mat("olive", 0.5);
        b.turned(32, 0.030, 0.045, 0.040, 0.082, 0.060, 0.112, 0.088, 0.127, 0.110, 0.128, 0.640, 0.128, 0.664, 0.126, 0.695, 0.108, 0.712, 0.080);
        b.mat("yellow", 0.4);
        b.shell(32, 0.150, 0.1278, 0.150, 0.1292, 0.176, 0.1292, 0.176, 0.1278);
        b.mat("white", 0.4);
        b.shell(32, 0.190, 0.1278, 0.190, 0.1290, 0.196, 0.1290, 0.196, 0.1278);
        // welded bands with lugs that hook into the aircraft
        for (double z : new double[]{0.235, 0.560}) {
            b.mat("steel", 0.4);
            b.shell(32, z - 0.016, 0.127, z - 0.015, 0.1335, z + 0.015, 0.1335, z + 0.016, 0.127);
        }
        for (int s = -1; s <= 1; s += 2) {
            b.part("mount");
            b.mat("steel", 0.3);
            b.box(Math.min(s * 0.122, s * 0.140), -0.022, 0.222, Math.max(s * 0.122, s * 0.140), 0.022, 0.248);
            b.box(Math.min(s * 0.122, s * 0.140), -0.022, 0.547, Math.max(s * 0.122, s * 0.140), 0.022, 0.573);
        }
        // nozzle, and a plug that blows out should the pressure rise too high
        b.part("nozzle");
        b.mat("steel", 0.4);
        b.turned(24, 0.705, 0.082, 0.716, 0.078, 0.732, 0.056, 0.744, 0.050);
        b.mat("exhaust", 0.4);
        b.shell(26, 0.742, 0.048, 0.752, 0.043, 0.790, 0.055, 0.855, 0.078, 0.860, 0.078, 0.860, 0.071);
        b.mat("burnt", 0.3);
        b.shell(26, 0.860, 0.071, 0.790, 0.047, 0.752, 0.032, 0.735, 0.036);
        b.mat("bore", 0.2);
        b.shell(20, 0.735, 0.037, 0.735, 0.0);
        b.mat("brass", 0.1);
        b.rod(at(60, 0.090, 0.690), at(60, 0.100, 0.722), 0.014, 8, true);
        // firing cable along the bottle
        b.part("piping");
        b.mat("black", 0.2);
        b.pipe(0.0045, 5, false, v(0.012, 0.034, 0.006), v(0.018, 0.070, 0.024), v(0.022, 0.129, 0.100), v(0.022, 0.129, 0.600), v(0.026, 0.118, 0.690));
        b.plate(0.1285, -0.026, 0.340, 0.440, 0.052, 1);
        return b.mesh;
    }

    /** Pratt & Whitney RL10A-5: the heat of its own nozzle boils the hydrogen that drives its pumps. */
    static Mesh expander() {
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("gimbal");
        b.mat("alu", 0.4);
        b.turned(24, 0, 0.110, 0.016, 0.110, 0.022, 0.095);
        b.bolts(0.016, 0.100, 8, 0.007, 0.009);
        b.mat("steel", 0.3);
        b.box(-0.055, -0.026, 0.020, 0.055, 0.026, 0.070);
        b.box(-0.026, -0.055, 0.056, 0.026, 0.055, 0.105);
        b.part("injector");
        b.mat("steel_light", 0.4);
        b.turned(28, 0.095, 0.060, 0.115, 0.105, 0.140, 0.128, 0.165, 0.132);
        b.flange(0.162, 0.152, 0.012, 24);
        // chamber and bell are one bundle of tubes
        b.part("chamber");
        b.mat("tubes", 1);
        b.wrapped(40, 0.174, 0.126, 0.300, 0.126, 0.340, 0.112, 0.390, 0.074, 0.415, 0.066, 0.440, 0.074, 0.500, 0.135, 0.580, 0.215);
        b.part("nozzle");
        b.wrapped(48, 0.580, 0.215, 0.680, 0.297, 0.800, 0.373, 0.940, 0.438, 1.080, 0.484);
        b.mat("steel_light", 0.4);
        b.torus(1.080, 0.488, 0.017, 48, 8);
        b.torus(0.186, 0.142, 0.020, 32, 8);
        for (double[] band : new double[][]{{0.250, 0.126}, {0.640, 0.266}, {0.760, 0.350}, {0.900, 0.421}}) {
            b.shell(44, band[0] - 0.012, band[1] - 0.008, band[0] - 0.010, band[1] + 0.006, band[0] + 0.010, band[1] + 0.013, band[0] + 0.012, band[1] + 0.004);
        }
        b.mat("burnt", 0.8);
        b.shell(44, 1.092, 0.470, 0.940, 0.428, 0.800, 0.362, 0.680, 0.286, 0.580, 0.204, 0.500, 0.124, 0.440, 0.064, 0.415, 0.056, 0.390, 0.062, 0.340, 0.100, 0.220, 0.112);
        b.part("injector");
        b.mat("bore", 0.4);
        b.shell(24, 0.220, 0.114, 0.220, 0.0);

        // turbine with the hydrogen pump, and geared to it the slower oxygen pump
        b.part("pump", 0);
        b.push();
        b.translate(0.235, 0, 0);
        b.mat("alu_smooth", 0.3);
        b.turned(22, 0.080, 0.052, 0.090, 0.082, 0.130, 0.095, 0.165, 0.088, 0.185, 0.070);
        b.turned(22, 0.185, 0.066, 0.205, 0.088, 0.245, 0.090, 0.262, 0.070);
        b.mat("steel_light", 0.3);
        b.turned(22, 0.262, 0.078, 0.272, 0.096, 0.330, 0.098, 0.350, 0.072, 0.372, 0.052);
        b.flange(0.258, 0.108, 0.010, 18);
        b.pop();
        b.part("pump", 1);
        b.push();
        b.translate(0.180, -0.165, 0);
        b.mat("alu", 0.3);
        b.turned(20, 0.085, 0.046, 0.095, 0.070, 0.150, 0.076, 0.175, 0.056, 0.240, 0.052);
        b.pop();
        b.mat("alu", 0.4);
        b.push();
        b.translate(0, 0, 0);
        double[][] gear = {{0.115, -0.210}, {0.240, -0.215}, {0.310, -0.060}, {0.300, 0.050}, {0.190, 0.060}, {0.130, -0.060}};
        b.loft(new double[][][]{gear, gear}, new double[]{0.176, 0.200}, true, true);
        b.pop();
        // propellants in from the front, hydrogen down to the lower ring, back up through the walls and into the turbine
        b.part("feed");
        b.mat("alu_smooth", 0.4);
        b.pipe(0.036, 11, true, v(0.235, 0, 0.085), v(0.235, 0.004, 0.046), v(0.290, 0.050, 0.046), v(0.330, 0.085, 0.040), v(0.335, 0.090, 0.002));
        b.pipe(0.030, 11, true, v(0.180, -0.165, 0.090), v(0.180, -0.165, 0.045), v(0.180, -0.250, 0.040), v(0.180, -0.255, 0.002));
        b.mat("steel_light", 0.4);
        b.pipe(0.025, 9, false, v(0.235, 0.086, 0.130), v(0.235, 0.150, 0.140), v(0.300, 0.170, 0.260), v(0.350, 0.200, 0.550), v(0.420, 0.240, 0.860), v(0.432, 0.250, 1.075));
        b.pipe(0.027, 9, false, v(0.140, 0.030, 0.190), v(0.185, 0.090, 0.215), v(0.235, 0.095, 0.270), v(0.235, 0.080, 0.300));
        b.pipe(0.030, 9, false, v(0.235, 0, 0.365), v(0.235, -0.010, 0.420), v(0.160, -0.100, 0.430), v(0.020, -0.190, 0.330), v(-0.060, -0.170, 0.160), v(-0.050, -0.080, 0.125));
        b.pipe(0.022, 9, false, v(0.120, -0.200, 0.120), v(0.060, -0.200, 0.110), v(0.000, -0.150, 0.090), v(0.000, -0.090, 0.105));
        // valves, igniter box, actuators
        for (double[] a : new double[][]{{0.335, 0.190, 0.450, 0.055}, {-0.045, -0.185, 0.235, 0.050}, {0.335, 0.090, 0.045, 0.046}}) {
            b.part("valve");
            b.push();
            b.translate(a[0], a[1], 0);
            b.mat("steel", 0.2);
            b.turned(14, a[2] - 0.034, a[3] * 0.7, a[2] - 0.026, a[3], a[2] + 0.026, a[3], a[2] + 0.034, a[3] * 0.7);
            b.pop();
            b.mat("black", 0.2);
            b.box(a[0] + a[3] * 0.7, a[1] - 0.022, a[2] - 0.024, a[0] + a[3] * 0.7 + 0.055, a[1] + 0.022, a[2] + 0.024);
        }
        b.part("controller");
        b.mat("electronics", 0.3);
        b.casting(-0.205, 0.040, 0.075, 0.130, 0.010, 0.180, 0.330);
        b.part("piping");
        b.mat("harness", 0.2);
        b.pipe(0.007, 6, false, v(-0.205, 0.040, 0.185), v(-0.205, 0.040, 0.140), v(-0.150, 0.060, 0.090), v(-0.090, 0.040, 0.020));
        b.pipe(0.005, 5, false, v(-0.170, 0.050, 0.200), v(-0.140, 0.050, 0.200), v(-0.110, 0.040, 0.150));
        for (int s = -1; s <= 1; s += 2) {
            b.part("actuator", s > 0 ? 0 : 1);
            double[] top = s > 0 ? v(-0.090, 0.050, 0.030) : v(-0.060, -0.085, 0.030), bottom = s > 0 ? at(125, 0.300, 0.660) : at(235, 0.300, 0.660);
            double[] middle = add(scale(top, 0.5), scale(bottom, 0.5));
            b.mat("steel", 0.2);
            b.rod(top, middle, 0.018, 9, true);
            b.mat("steel_light", 0.2);
            b.rod(middle, bottom, 0.010, 8, true);
        }
        b.part("piping");
        b.plate(-0.2425, 0.010, 0.215, 0.295, 0.050, -1);
        return b.mesh;
    }

    /** Rocketdyne RS-25: four pumps and two preburners crowded round a small, very hot chamber, over a huge bell. */
    static Mesh shuttle() {
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("gimbal");
        b.mat("steel_light", 0.8);
        b.turned(30, 0, 0.270, 0.040, 0.270, 0.055, 0.235);
        b.bolts(0.040, 0.250, 16, 0.014, 0.018);
        b.mat("steel", 0.6);
        b.turned(24, 0.050, 0.110, 0.110, 0.140, 0.190, 0.140, 0.240, 0.100);
        // hot-gas manifold in the middle with a preburner on either side
        b.part("injector");
        b.mat("inconel", 0.9);
        b.turned(34, 0.230, 0.140, 0.270, 0.250, 0.340, 0.300, 0.560, 0.300, 0.640, 0.270, 0.720, 0.265);
        b.flange(0.700, 0.300, 0.030, 32);
        for (int s = -1; s <= 1; s += 2) {
            b.part("preburner", s > 0 ? 0 : 1);
            b.push();
            b.translate(s * 0.480, 0.040 * s, 0);
            double big = s > 0 ? 1.0 : 0.88;
            b.mat("inconel", 0.7);
            // preburner on top, high-pressure pump underneath it
            b.turned(26, 0.060, 0.070, 0.085, 0.140 * big, 0.130, 0.165 * big, 0.250, 0.170 * big, 0.270, 0.170 * big);
            b.flange(0.265, 0.200 * big, 0.024, 22);
            b.turned(28, 0.290, 0.185 * big, 0.420, 0.200 * big, 0.560, 0.200 * big, 0.600, 0.185 * big);
            b.flange(0.590, 0.222 * big, 0.026, 24);
            b.part("pump", s > 0 ? 0 : 1);
            b.mat(s > 0 ? "steel_light" : "alu_smooth", 0.7);
            b.turned(28, 0.616, 0.180 * big, 0.660, 0.215 * big, 0.780, 0.215 * big, 0.830, 0.170 * big, 0.900, 0.160 * big, 0.940, 0.110 * big);
            b.mat("steel", 0.2);
            for (int i = 0; i < 6; i++) {
                b.around(60 * i + 20);
                b.rod(v(0.200 * big, 0, 0.700), v(0.235 * big, 0, 0.700), 0.022, 9, true);
                b.pop();
            }
            b.pop();
            // gas from the turbine into the main injector
            b.part("preburner", s > 0 ? 0 : 1);
            b.mat("inconel", 0.7);
            b.pipe(0.105, 14, false, v(s * 0.420, 0.080 * s, 0.470), v(s * 0.340, 0.070 * s, 0.440), v(s * 0.240, 0.050 * s, 0.440));
            b.pipe(0.090, 14, false, v(s * 0.420, -0.060, 0.400), v(s * 0.330, -0.100, 0.440), v(s * 0.220, -0.110, 0.460));
        }
        // the two slower pumps that feed them, with their fat foam-covered ducts
        for (int s = -1; s <= 1; s += 2) {
            double x = s * 0.330, y = s > 0 ? -0.500 : 0.500;
            b.part("pump", s > 0 ? 2 : 3);
            b.push();
            b.translate(x, y, 0);
            b.mat("steel_light", 0.6);
            b.shell(24, 0.000, 0.165, 0.030, 0.165, 0.030, 0.140, 0.110, 0.140);
            b.inlet(0, 0.165, 0.128, 24);
            b.bolts(0.030, 0.153, 14, 0.010, 0.012);
            b.turned(26, 0.105, 0.140, 0.150, 0.190, 0.260, 0.200, 0.320, 0.165, 0.350, 0.140);
            b.pop();
            b.mat(s > 0 ? "alu" : "cable", 0.8);
            b.pipe(0.105, 14, false, v(x, y, 0.340), v(x * 1.15, y * 1.02, 0.560), v(x * 1.75, y * 0.95, 0.760), v(s * 0.690, y * 0.45, 0.860), v(s * 0.500, 0.030 * s, 0.880));
        }
        // chamber, throat and the bell: 1080 tubes with nine bands round them
        b.part("chamber");
        b.mat("steel_light", 0.7);
        b.shell(36, 0.728, 0.255, 0.940, 0.255, 1.010, 0.225, 1.080, 0.160, 1.130, 0.145, 1.180, 0.165, 1.280, 0.270);
        b.flange(1.265, 0.320, 0.030, 36);
        b.part("nozzle");
        b.mat("tubes", 1);
        b.wrapped(64, 1.295, 0.275, 1.480, 0.450, 1.700, 0.605, 1.980, 0.745, 2.320, 0.865);
        b.wrapped(72, 2.320, 0.865, 2.760, 0.980, 3.260, 1.065, 3.800, 1.120, 4.270, 1.146);
        double[][] bell = {{1.295, 0.275}, {1.480, 0.450}, {1.700, 0.605}, {1.980, 0.745}, {2.320, 0.865}, {2.760, 0.980}, {3.260, 1.065}, {3.800, 1.120}, {4.270, 1.146}};
        b.mat("steel", 0.8);
        for (int i = 0; i < 9; i++) {
            double z = 1.720 + 0.290 * i, rr = radius(bell, z);
            b.shell(64, z - 0.030, rr - 0.012, z - 0.026, rr + 0.020, z + 0.026, rr + 0.028, z + 0.030, rr);
        }
        b.mat("steel_light", 0.8);
        b.torus(4.262, 1.168, 0.038, 72, 8);
        b.torus(1.350, 0.385, 0.060, 48, 9);
        // the "steer horn": one duct splits and feeds the ring at the bottom from both sides
        b.part("feed");
        for (int k = 0; k < 3; k++) {
            double a = -90 + 120 * k;
            double[][] feed = new double[9][];
            feed[0] = at(a, 0.420, 1.360);
            for (int i = 1; i < 9; i++) {
                double z = 1.480 + 0.345 * i;
                feed[i] = at(a, radius(bell, Math.min(4.250, z)) + 0.062, Math.min(4.240, z));
            }
            b.mat("steel_light", 0.6);
            b.pipe(0.040, 10, false, feed);
            b.mat("steel", 0.4);
            for (int i = 0; i < 4; i++) {
                double z = 2.010 + 0.580 * i;
                b.around(a);
                b.box(radius(bell, z) - 0.01, -0.052, z - 0.018, radius(bell, z) + 0.110, 0.052, z + 0.018);
                b.pop();
            }
        }
        b.mat("steel_light", 0.6);
        b.pipe(0.060, 12, false, v(-0.480, -0.140, 0.760), v(-0.500, -0.360, 0.850), v(-0.330, -0.480, 1.050), v(-0.120, -0.440, 1.280), v(0, -0.400, 1.350));
        // main propellant lines
        b.mat("steel_light", 0.6);
        b.pipe(0.062, 12, false, v(0.560, 0.180, 0.720), v(0.520, 0.360, 0.660), v(0.300, 0.420, 0.420), v(0.140, 0.260, 0.240), v(0.080, 0.120, 0.240));
        b.pipe(0.048, 11, false, v(0.600, -0.130, 0.700), v(0.700, -0.200, 0.560), v(0.640, -0.160, 0.240), v(0.540, -0.040, 0.120));
        b.pipe(0.048, 11, false, v(-0.570, 0.160, 0.700), v(-0.680, 0.220, 0.560), v(-0.620, 0.160, 0.240), v(-0.530, 0.020, 0.120));
        for (double[] a : new double[][]{{0.400, 0.400, 0.540}, {-0.660, 0.210, 0.480}, {0.690, -0.195, 0.470}, {-0.420, -0.420, 0.950}}) {
            b.part("valve");
            b.mat("steel", 0.3);
            b.push();
            b.translate(a[0], a[1], a[2]);
            b.turned(16, -0.070, 0.060, -0.058, 0.090, 0.058, 0.090, 0.070, 0.060);
            b.pop();
            b.mat("black", 0.4);
            double sx = Math.signum(a[0]), sy = Math.signum(a[1]);
            b.box(Math.min(a[0], a[0] + sx * 0.150), Math.min(a[1] + sy * 0.055, a[1] + sy * 0.185), a[2] - 0.055, Math.max(a[0], a[0] + sx * 0.150), Math.max(a[1] + sy * 0.055, a[1] + sy * 0.185), a[2] + 0.055);
        }
        // the computer, its cables, and the jacks
        b.part("controller");
        b.mat("electronics", 0.6);
        b.casting(-0.060, 0.560, 0.340, 0.230, 0.020, 0.620, 1.020);
        b.part("piping");
        b.mat("harness", 0.4);
        for (int i = 0; i < 4; i++) {
            b.pipe(0.014, 6, false, v(-0.180 + 0.080 * i, 0.560, 0.625), v(-0.180 + 0.080 * i, 0.560, 0.540), v(-0.160 + 0.080 * i, 0.420, 0.420 - 0.030 * i), v(-0.120 + 0.080 * i, 0.260, 0.200), v(-0.100 + 0.070 * i, 0.200, 0.050));
        }
        for (int s = -1; s <= 1; s += 2) {
            b.part("actuator", s > 0 ? 0 : 1);
            double[] top = at(-90 + 62 * s, 0.250, 0.060), bottom = at(-90 + 62 * s, 0.640, 1.640), middle = add(scale(top, 0.45), scale(bottom, 0.55));
            b.mat("steel", 0.4);
            b.rod(top, middle, 0.050, 12, true);
            b.mat("steel_light", 0.3);
            b.rod(middle, bottom, 0.028, 10, true);
        }
        b.part("nozzle");
        b.mat("burnt", 1.4);
        b.shell(64, 4.300, 1.130, 4.270, 1.125, 3.800, 1.098, 3.260, 1.042, 2.760, 0.956, 2.320, 0.842, 1.980, 0.722, 1.700, 0.582, 1.480, 0.426, 1.295, 0.252);
        b.shell(40, 1.295, 0.252, 1.180, 0.140, 1.130, 0.120, 1.080, 0.135, 1.010, 0.200, 0.800, 0.225);
        b.part("injector");
        b.mat("bore", 0.6);
        b.shell(30, 0.800, 0.228, 0.800, 0.0);
        b.part("piping");
        b.plate(0.1115, 0.500, 0.760, 0.880, 0.070, 1);
        return b.mesh;
    }

    private static double radius(double[][] profile, double z) {
        for (int i = 1; i < profile.length; i++) {
            if (z <= profile[i][0]) {
                double t = (z - profile[i - 1][0]) / (profile[i][0] - profile[i - 1][0]);
                return profile[i - 1][1] + t * (profile[i][1] - profile[i - 1][1]);
            }
        }
        return profile[profile.length - 1][1];
    }

    /** Rocketdyne F-1: one pump the size of a car, a ring that wraps the turbine's exhaust round the bell, and a skirt. */
    static Mesh saturn() {
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("gimbal");
        b.mat("steel_light", 1);
        b.turned(32, 0, 0.400, 0.070, 0.400, 0.090, 0.350);
        b.bolts(0.070, 0.370, 18, 0.022, 0.028);
        b.mat("steel", 0.8);
        b.box(-0.300, -0.110, 0.080, 0.300, 0.110, 0.260);
        b.box(-0.110, -0.300, 0.210, 0.110, 0.300, 0.390);
        // oxygen dome with its two inlets, and the ring of fuel below it
        b.part("injector");
        b.mat("alu", 1.2);
        b.turned(40, 0.360, 0.200, 0.420, 0.400, 0.520, 0.560, 0.640, 0.610, 0.700, 0.610);
        b.flange(0.690, 0.700, 0.050, 40);
        b.mat("inconel", 1);
        b.torus(0.830, 0.660, 0.105, 48, 10);
        // tube-walled chamber and bell down to the exhaust ring
        double[][] bell = {{0.740, 0.500}, {1.250, 0.500}, {1.450, 0.470}, {1.640, 0.440}, {1.820, 0.480}, {2.050, 0.640}, {2.350, 0.850}, {2.700, 1.030}, {3.100, 1.190}, {3.560, 1.330}};
        b.part("chamber");
        b.mat("tubes", 1);
        b.wrapped(56, 0.740, 0.520, 1.250, 0.520, 1.450, 0.485, 1.640, 0.450, 1.820, 0.490, 2.050, 0.650);
        b.part("nozzle");
        b.wrapped(72, 2.050, 0.650, 2.350, 0.860, 2.700, 1.040, 3.100, 1.200, 3.560, 1.340);
        b.mat("steel", 1);
        for (int i = 0; i < 11; i++) {
            double z = 0.980 + 0.225 * i, rr = radius(bell, z) + 0.012;
            b.shell(60, z - 0.028, rr - 0.010, z - 0.024, rr + 0.026, z + 0.024, rr + 0.034, z + 0.028, rr);
        }
        // the ring: thick where the gas comes in, thin on the far side
        b.part("manifold");
        b.mat("exhaust", 1.6);
        int parts = 40;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < parts / 2; i++) {
                double a0 = side * 180.0 * i / (parts / 2), a1 = side * 180.0 * (i + 1) / (parts / 2);
                double t0 = 0.260 - 0.150 * i / (parts / 2.0), t1 = 0.260 - 0.150 * (i + 1) / (parts / 2.0);
                taper(b, a0, t0, a1, t1, 3.300, 1.300, 16);
            }
        }
        b.part("nozzle");
        b.mat("steel", 1);
        b.flange(3.560, 1.440, 0.050, 60);
        // the skirt, cooled by that same gas, made of overlapping shingles
        double[][] skirt = {{3.610, 1.390}, {4.000, 1.510}, {4.500, 1.640}, {5.000, 1.745}, {5.560, 1.835}};
        for (int i = 0; i < 6; i++) {
            b.part("skirt", i);
            double z0 = 3.610 + 0.325 * i, z1 = z0 + 0.335;
            b.mat("exhaust", 2);
            b.shell(72, z0, radius(skirt, z0) + 0.016, z1, radius(skirt, Math.min(5.560, z1)) + 0.004);
            b.mat("steel", 1);
            b.shell(72, z0 - 0.012, radius(skirt, z0), z0 - 0.010, radius(skirt, z0) + 0.026, z0 + 0.022, radius(skirt, z0) + 0.030, z0 + 0.024, radius(skirt, z0));
        }
        b.shell(72, 5.545, 1.834, 5.550, 1.858, 5.600, 1.860, 5.600, 1.815);
        b.mat("burnt", 2);
        b.shell(72, 5.600, 1.815, 5.000, 1.720, 4.500, 1.615, 4.000, 1.485, 3.610, 1.365, 3.580, 1.300);
        b.part("nozzle");
        b.shell(64, 3.580, 1.300, 3.100, 1.165, 2.700, 1.005, 2.350, 0.825, 2.050, 0.615, 1.820, 0.455, 1.640, 0.415, 1.450, 0.450, 0.800, 0.480);
        b.part("injector");
        b.mat("bore", 1);
        b.shell(40, 0.800, 0.485, 0.800, 0.0);

        // turbopump beside the chamber: oxygen pump, fuel pump, turbine
        double px = 1.080, py = 0;
        b.part("pump");
        b.push();
        b.translate(px, py, 0);
        b.mat("alu_smooth", 1);
        b.shell(28, 0.000, 0.330, 0.050, 0.330, 0.050, 0.280, 0.300, 0.280, 0.360, 0.310);
        b.inlet(0, 0.330, 0.255, 28);
        b.bolts(0.050, 0.305, 18, 0.016, 0.020);
        b.mat("alu", 1.2);
        b.turned(36, 0.350, 0.310, 0.420, 0.450, 0.560, 0.500, 0.720, 0.490, 0.820, 0.400, 0.860, 0.360);
        b.flange(0.840, 0.420, 0.034, 28);
        b.turned(36, 0.874, 0.360, 0.940, 0.440, 1.080, 0.470, 1.230, 0.450, 1.310, 0.370, 1.340, 0.330);
        b.flange(1.325, 0.440, 0.036, 28);
        b.mat("inconel", 1.2);
        b.turned(36, 1.360, 0.360, 1.420, 0.460, 1.620, 0.480, 1.720, 0.420, 1.780, 0.360);
        b.flange(1.600, 0.510, 0.030, 32);
        b.pop();
        // two oxygen ducts over the top of the dome, two fuel ducts to the ring
        for (int s = -1; s <= 1; s += 2) {
            b.part("feed", s > 0 ? 0 : 1);
            b.mat("alu_smooth", 1);
            b.pipe(0.150, 14, false, v(px - 0.080, s * 0.400, 0.560), v(px - 0.160, s * 0.640, 0.540), v(0.480, s * 0.720, 0.500), v(0.060, s * 0.620, 0.520), v(-0.060, s * 0.440, 0.580));
            b.mat("inconel", 1);
            b.pipe(0.125, 14, false, v(px, s * 0.380, 1.080), v(px - 0.060, s * 0.660, 1.080), v(0.660, s * 0.860, 1.000), v(0.180, s * 0.900, 0.860), v(-0.040, s * 0.680, 0.830));
            b.part("valve", s > 0 ? 0 : 1);
            b.mat("steel", 0.6);
            b.push();
            b.aim(v(0.300, s * 0.690, 0.504), v(1, 0, 0), v(0, 1, 0));
            b.turned(20, -0.130, 0.170, -0.110, 0.205, 0.110, 0.205, 0.130, 0.170);
            b.pop();
            b.mat("black", 0.5);
            b.box(0.200, Math.min(s * 0.880, s * 1.060), 0.410, 0.400, Math.max(s * 0.880, s * 1.060), 0.600);
            b.mat("steel", 0.5);
            b.box(0.230, Math.min(s * 0.780, s * 0.900), 0.440, 0.370, Math.max(s * 0.780, s * 0.900), 0.570);
        }
        // gas generator on top of the turbine, its exhaust through the heat exchanger into the ring
        b.part("gas_generator");
        b.mat("exhaust", 1);
        b.push();
        b.translate(1.420, 0.460, 0);
        b.turned(24, 0.980, 0.100, 1.010, 0.170, 1.250, 0.180, 1.330, 0.140);
        b.pop();
        b.pipe(0.120, 14, false, v(1.420, 0.460, 1.310), v(1.420, 0.450, 1.430), v(1.340, 0.330, 1.510), v(1.240, 0.200, 1.520));
        b.part("exhaust");
        b.mat("exhaust", 1.4);
        b.push();
        b.translate(px, 0, 0);
        b.turned(30, 1.770, 0.360, 1.860, 0.330, 1.950, 0.330, 2.050, 0.245);
        b.pop();
        // it keeps outside the bell all the way and ends inside the ring
        b.pipe(0.245, 18, false, v(px, 0, 2.030), v(px + 0.060, 0, 2.250), v(px + 0.280, 0, 2.680), v(px + 0.420, 0, 3.020), v(1.560, 0, 3.320));
        // small pipes, cables and the electric box
        b.part("piping");
        b.mat("steel_light", 0.6);
        b.pipe(0.034, 9, false, v(0.780, -0.420, 1.200), v(0.700, -0.620, 1.240), v(0.560, -0.700, 1.500), v(0.640, -0.660, 1.900), v(0.900, -0.700, 2.350));
        b.pipe(0.030, 9, false, v(1.420, 0.300, 0.620), v(1.520, 0.340, 0.700), v(1.530, 0.440, 0.900), v(1.440, 0.460, 0.990));
        b.pipe(0.030, 9, false, v(1.400, 0.250, 1.100), v(1.560, 0.260, 1.080), v(1.580, 0.420, 1.040), v(1.500, 0.470, 1.060));
        b.part("controller");
        b.mat("electronics", 0.8);
        b.casting(-0.760, 0.160, 0.260, 0.420, 0.030, 0.950, 1.420);
        b.part("piping");
        b.mat("harness", 0.6);
        b.pipe(0.028, 7, false, v(-0.760, 0.160, 0.960), v(-0.760, 0.160, 0.700), v(-0.600, 0.200, 0.400), v(-0.340, 0.160, 0.110));
        b.pipe(0.022, 7, false, v(-0.720, 0.280, 0.960), v(-0.700, 0.420, 0.720), v(-0.300, 0.900, 0.600), v(0.200, 0.980, 0.520));
        // jacks
        for (int s = -1; s <= 1; s += 2) {
            b.part("actuator", s > 0 ? 0 : 1);
            double[] top = at(180 + 50 * s, 0.380, 0.110), bottom = at(180 + 50 * s, 1.080, 2.420), middle = add(scale(top, 0.45), scale(bottom, 0.55));
            b.mat("steel", 0.6);
            b.rod(top, middle, 0.075, 14, true);
            b.mat("steel_light", 0.4);
            b.rod(middle, bottom, 0.042, 11, true);
        }
        b.part("piping");
        b.plate(-0.892, 0.080, 1.080, 1.300, 0.120, -1);
        return b.mesh;
    }

    /** One stretch of a ring whose thickness changes on the way round. */
    private static void taper(EngineBuilder b, double a0, double t0, double a1, double t1, double z, double inner, int sides) {
        double[][] p0 = new double[sides + 1][], p1 = new double[sides + 1][], n0 = new double[sides + 1][], n1 = new double[sides + 1][];
        for (int i = 0; i <= sides; i++) {
            double q = 2 * Math.PI * i / sides, c = Math.cos(q), s = Math.sin(q);
            double ra = Math.toRadians(a0), rb = Math.toRadians(a1);
            p0[i] = v((inner + t0 * (1 + c)) * Math.cos(ra), (inner + t0 * (1 + c)) * Math.sin(ra), z + t0 * s);
            p1[i] = v((inner + t1 * (1 + c)) * Math.cos(rb), (inner + t1 * (1 + c)) * Math.sin(rb), z + t1 * s);
            n0[i] = v(c * Math.cos(ra), c * Math.sin(ra), s);
            n1[i] = v(c * Math.cos(rb), c * Math.sin(rb), s);
        }
        for (int i = 0; i < sides; i++) {
            double u0 = i / (double) sides, u1 = (i + 1) / (double) sides, w0 = Math.abs(a0) / 90 % 1, w1 = w0 + Math.abs(a1 - a0) / 90;
            b.poly(new double[][]{p0[i], p0[i + 1], p1[i + 1], p1[i]}, new double[][]{{w0, u0}, {w0, u1}, {w1, u1}, {w1, u0}},
                new double[][]{n0[i], n0[i + 1], n1[i + 1], n1[i]}, add(n0[i], n1[i + 1]));
        }
    }
}
