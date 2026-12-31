/** The two rocket engines; nothing on them turns where one could see it. Sizes in metres. */
class RocketModels extends Kit {
    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** Rocket Lab Rutherford: printed in one piece, with battery-driven pumps. */
    static Mesh small() {
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("gimbal");
        b.mat("alu_smooth", 0.3);
        b.turned(18, 0, 0.075, 0.012, 0.075, 0.016, 0.060);
        b.bolts(0.012, 0.066, 8, 0.005, 0.006);
        b.box(-0.030, -0.030, 0.012, 0.030, 0.030, 0.055);
        b.part("frame");
        b.mat("alu", 0.3);
        b.turned(24, 0.055, 0.128, 0.060, 0.132, 0.072, 0.132, 0.077, 0.128);
        for (int i = 0; i < 4; i++) {
            b.around(45 + 90 * i);
            b.mat("steel_light", 0.2);
            b.rod(v(0.112, 0, 0.075), v(0.094, 0, 0.375), 0.0075, 7, false);
            b.pop();
        }

        // two electric motors over their pumps
        for (int s = -1; s <= 1; s += 2) {
            b.part("pump", s > 0 ? 0 : 1);
            b.push();
            b.translate(s * 0.108, 0, 0);
            b.mat(s > 0 ? "motor_blue" : "motor_red", 0.2);
            b.turned(16, 0.082, 0.034, 0.088, 0.044, 0.190, 0.044, 0.196, 0.038);
            b.mat("black", 0.2);
            for (int i = 0; i < 10; i++) {
                b.around(36 * i);
                b.box(0.042, -0.003, 0.098, 0.049, 0.003, 0.182);
                b.pop();
            }
            b.mat("printed", 0.25);
            b.turned(18, 0.194, 0.032, 0.206, 0.050, 0.236, 0.054, 0.262, 0.046, 0.280, 0.028);
            b.pop();
            b.part("piping");
            b.mat("cable", 0.2);
            for (int i = -1; i <= 1; i++) {
                b.pipe(0.0055, 5, false, v(s * 0.108 + 0.016 * i, -0.030, 0.090), v(s * 0.108 + 0.016 * i, -0.062, 0.095), v(s * 0.05 + 0.010 * i, -0.075, 0.120),
                    v(0.012 * i, -0.075, 0.14), v(0.012 * i, -0.060, 0.18));
            }
        }
        b.part("controller");
        b.mat("electronics", 0.2);
        b.casting(0, -0.055, 0.075, 0.045, 0.008, 0.165, 0.250);
        // propellant pipes: one into the injector, one down to the cooling jacket
        b.part("feed");
        b.mat("printed", 0.25);
        b.pipe(0.019, 9, false, v(0.108, 0, 0.27), v(0.108, 0, 0.315), v(0.050, 0, 0.330), v(0.025, 0, 0.345));
        b.pipe(0.015, 9, false, v(-0.108, 0, 0.27), v(-0.108, 0, 0.32), v(-0.115, 0, 0.45), v(-0.125, 0, 0.62), v(-0.098, 0, 0.665));
        b.pipe(0.014, 8, false, v(0.108, 0.050, 0.22), v(0.108, 0.080, 0.20), v(0.07, 0.095, 0.10), v(0.06, 0.095, 0.075));
        b.pipe(0.014, 8, false, v(-0.108, 0.050, 0.22), v(-0.108, 0.080, 0.20), v(-0.07, 0.095, 0.10), v(-0.06, 0.095, 0.075));

        // injector, chamber and nozzle
        b.part("injector");
        b.mat("printed", 0.3);
        b.turned(24, 0.325, 0.045, 0.340, 0.078, 0.360, 0.092, 0.374, 0.094);
        b.flange(0.372, 0.108, 0.010, 20);
        b.part("chamber");
        b.mat("printed", 0.35);
        b.shell(28, 0.382, 0.086, 0.480, 0.086, 0.520, 0.070, 0.550, 0.052, 0.565, 0.049, 0.580, 0.052, 0.620, 0.074, 0.660, 0.094);
        b.part("nozzle");
        b.torus(0.665, 0.099, 0.013, 28, 7);
        b.shell(28, 0.660, 0.094, 0.720, 0.115, 0.800, 0.134, 0.890, 0.149, 0.900, 0.152, 0.900, 0.145);
        b.mat("burnt", 0.4);
        b.shell(28, 0.900, 0.145, 0.800, 0.128, 0.720, 0.109, 0.660, 0.088, 0.580, 0.046, 0.560, 0.043, 0.480, 0.075, 0.400, 0.075);
        b.part("injector");
        b.mat("bore", 0.2);
        b.shell(20, 0.400, 0.075, 0.400, 0.0);
        b.part("igniter");
        b.mat("steel", 0.1);
        b.rod(v(0, 0.082, 0.41), v(0, 0.118, 0.40), 0.009, 7, true);
        b.part("piping");
        b.mat("harness", 0.1);
        b.pipe(0.0045, 5, false, v(0, 0.116, 0.401), v(0, 0.135, 0.38), v(0.02, 0.10, 0.25), v(0.02, 0.10, 0.075));
        return b.mesh;
    }

    /** SpaceX Merlin 1D: turbopump beside the chamber, its exhaust pipe down along the nozzle. */
    static Mesh large() {
        EngineBuilder b = EngineBuilder.onAxis();
        // thrust plate and gimbal
        b.part("gimbal");
        b.mat("alu", 0.5);
        b.turned(28, 0, 0.230, 0.030, 0.230, 0.040, 0.210);
        b.bolts(0.030, 0.216, 16, 0.010, 0.012);
        b.mat("steel", 0.4);
        b.turned(16, 0.040, 0.095, 0.120, 0.085);
        b.box(-0.120, -0.050, 0.105, 0.120, 0.050, 0.200);
        b.box(-0.050, -0.120, 0.175, 0.050, 0.120, 0.270);
        b.turned(18, 0.265, 0.080, 0.330, 0.105, 0.420, 0.120);

        // injector dome and chamber
        b.part("injector");
        b.mat("inconel", 0.6);
        b.turned(32, 0.400, 0.110, 0.430, 0.165, 0.475, 0.205, 0.530, 0.225, 0.560, 0.228);
        b.flange(0.555, 0.262, 0.022, 32);
        b.part("chamber");
        b.mat("nozzle", 1);
        b.wrapped(40, 0.575, 0.215, 0.960, 0.215, 1.040, 0.200, 1.130, 0.155, 1.190, 0.128, 1.230, 0.122, 1.275, 0.130, 1.350, 0.170, 1.440, 0.215);
        b.part("nozzle");
        b.wrapped(40, 1.440, 0.215, 1.600, 0.280, 1.850, 0.350, 2.150, 0.412, 2.500, 0.462, 2.880, 0.497);
        b.mat("steel", 0.4);
        b.shell(40, 2.865, 0.495, 2.870, 0.510, 2.900, 0.512, 2.900, 0.488);
        for (double[] ring : new double[][]{{0.70, 0.215}, {0.90, 0.215}, {1.85, 0.350}, {2.30, 0.435}}) {
            b.shell(40, ring[0] - 0.014, ring[1] - 0.004, ring[0] - 0.012, ring[1] + 0.012, ring[0] + 0.012, ring[1] + 0.014, ring[0] + 0.014, ring[1]);
        }
        b.mat("burnt", 0.8);
        b.shell(40, 2.900, 0.488, 2.500, 0.452, 2.150, 0.402, 1.850, 0.340, 1.600, 0.270, 1.440, 0.205, 1.275, 0.120, 1.230, 0.112, 1.130, 0.140, 0.960, 0.200, 0.620, 0.200);
        b.part("injector");
        b.mat("bore", 0.5);
        b.shell(28, 0.620, 0.202, 0.620, 0.0);
        // fuel goes through this ring into the walls to cool them
        b.part("nozzle");
        b.mat("inconel", 0.5);
        b.torus(1.455, 0.262, 0.047, 40, 9);

        // turbopump: oxygen pump, fuel pump and turbine on one shaft
        b.part("pump");
        double x = 0.375, y = 0.0;
        b.push();
        b.translate(x, y, 0);
        b.mat("alu_smooth", 0.4);
        b.shell(20, 0.000, 0.108, 0.020, 0.108, 0.020, 0.092, 0.150, 0.092, 0.180, 0.105);
        b.inlet(0, 0.108, 0.082, 20);
        b.bolts(0.020, 0.100, 12, 0.006, 0.008);
        b.mat("inconel", 0.5);
        b.turned(26, 0.175, 0.105, 0.200, 0.150, 0.250, 0.170, 0.310, 0.165, 0.345, 0.125, 0.365, 0.110);
        b.flange(0.355, 0.135, 0.014, 20);
        b.turned(26, 0.375, 0.110, 0.400, 0.140, 0.445, 0.155, 0.500, 0.148, 0.530, 0.115, 0.550, 0.105);
        b.flange(0.545, 0.150, 0.016, 22);
        b.mat("exhaust", 0.5);
        b.turned(26, 0.560, 0.120, 0.580, 0.155, 0.660, 0.158, 0.700, 0.130, 0.760, 0.085, 0.780, 0.078);
        b.pop();
        // liquid oxygen over the top into the dome, fuel round to the ring
        b.part("feed");
        b.mat("alu_smooth", 0.5);
        b.pipe(0.062, 12, false, v(x - 0.05, 0.135, 0.255), v(x - 0.09, 0.225, 0.260), v(0.14, 0.255, 0.330), v(0.06, 0.185, 0.440), v(0.04, 0.10, 0.480));
        b.mat("inconel", 0.5);
        b.pipe(0.045, 10, false, v(x, -0.12, 0.455), v(x, -0.235, 0.480), v(0.285, -0.285, 0.72), v(0.235, -0.250, 1.10), v(0.185, -0.205, 1.430));
        b.mat("steel", 0.3);
        b.push();
        b.aim(v(0.205, 0.255, 0.30), v(-0.8, 0.1, 0.3), v(0, 1, 0));
        b.turned(14, -0.045, 0.082, 0.045, 0.082);
        b.pop();
        b.mat("black", 0.3);
        b.box(0.155, 0.325, 0.245, 0.255, 0.405, 0.345);

        // gas generator, turbine exhaust running down beside the nozzle
        b.part("gas_generator");
        b.mat("exhaust", 0.5);
        b.push();
        b.translate(0.25, 0.265, 0);
        b.turned(18, 0.480, 0.040, 0.500, 0.072, 0.640, 0.075, 0.680, 0.055);
        b.pop();
        b.pipe(0.050, 10, false, v(0.25, 0.265, 0.67), v(0.255, 0.265, 0.745), v(0.33, 0.13, 0.735), v(x, 0.05, 0.66));
        b.mat("steel_light", 0.3);
        b.pipe(0.016, 7, false, v(0.31, 0.150, 0.250), v(0.33, 0.230, 0.300), v(0.28, 0.290, 0.420), v(0.265, 0.275, 0.490));
        b.pipe(0.016, 7, false, v(0.42, 0.130, 0.450), v(0.41, 0.215, 0.450), v(0.29, 0.245, 0.440), v(0.245, 0.262, 0.490));
        b.part("exhaust");
        b.mat("exhaust", 0.7);
        b.pipe(0.066, 12, true, v(x, 0, 0.77), v(x, 0, 0.92), v(0.365, 0, 1.25), v(0.420, 0, 1.70), v(0.488, 0, 2.15), v(0.500, 0, 2.34));
        b.mat("steel", 0.2);
        for (double[] strap : new double[][]{{1.30, 0.16, 0.370}, {1.78, 0.34, 0.430}, {2.18, 0.42, 0.488}}) {
            b.box(strap[1], -0.012, strap[0] - 0.014, strap[2], 0.012, strap[0] + 0.014);
        }

        // two hydraulic jacks to steer it
        for (int s = -1; s <= 1; s += 2) {
            b.part("actuator", s > 0 ? 0 : 1);
            b.mat("steel", 0.3);
            double[] top = s > 0 ? v(-0.175, -0.10, 0.045) : v(0.05, -0.200, 0.045);
            double[] bottom = s > 0 ? v(-0.310, -0.13, 0.66) : v(0.03, -0.330, 0.66);
            double[] middle = add(scale(top, 0.45), scale(bottom, 0.55));
            b.rod(top, middle, 0.030, 10, true);
            b.mat("steel_light", 0.2);
            b.rod(middle, bottom, 0.016, 8, true);
            b.mat("steel", 0.3);
            double[] lug = s > 0 ? v(-0.200, -0.085, 0.66) : v(0.02, -0.205, 0.66);
            b.rod(lug, bottom, 0.022, 8, true);
        }
        b.part("controller");
        b.mat("electronics", 0.4);
        b.casting(-0.270, 0.130, 0.090, 0.170, 0.012, 0.470, 0.720);
        b.part("piping");
        b.mat("harness", 0.3);
        b.pipe(0.014, 6, false, v(-0.270, 0.130, 0.475), v(-0.270, 0.130, 0.400), v(-0.19, 0.12, 0.22), v(-0.16, 0.10, 0.04));
        b.pipe(0.010, 6, false, v(-0.250, 0.200, 0.480), v(-0.250, 0.220, 0.420), v(-0.05, 0.270, 0.40), v(0.14, 0.330, 0.36), v(0.18, 0.345, 0.34));
        b.mat("hose", 0.3);
        b.pipe(0.012, 6, false, v(-0.240, 0.080, 0.715), v(-0.245, 0.080, 0.80), v(-0.232, -0.02, 1.00), v(-0.180, -0.05, 1.20), v(-0.27, -0.04, 1.46));
        b.plate(-0.3165, 0.10, 0.55, 0.65, 0.055, -1);
        return b.mesh;
    }
}
