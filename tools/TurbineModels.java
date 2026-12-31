/** The four gas turbines. Each method returns {body, turning parts}; sizes in metres. */
class TurbineModels extends Kit {
    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** Pratt & Whitney Canada PT6A: the air goes in at the back and the exhaust leaves near the front. */
    static Mesh[] turboprop() {
        EngineBuilder r = EngineBuilder.onShaft("turboprop_engine");
        r.part("gear");
        r.outputFlange(0.055, 0.075);

        EngineBuilder b = EngineBuilder.onShaft("turboprop_engine");
        b.part("gear");
        b.mat("magnesium", 0.5);
        b.turned(26, 0.055, 0.070, 0.062, 0.092, 0.110, 0.105, 0.125, 0.125, 0.175, 0.135, 0.235, 0.165, 0.262, 0.172);
        b.flange(0.262, 0.196, 0.014, 26);
        b.turned(28, 0.276, 0.176, 0.300, 0.182, 0.400, 0.198, 0.420, 0.203);
        b.flange(0.420, 0.222, 0.012, 28);
        // propeller governor and its oil pipe
        b.unit(0, 0.165, 0.085, 0.225, 0.040, "alu_smooth");
        b.part("piping");
        b.mat("steel_light", 0.2);
        b.pipe(0.008, 6, false, v(0.035, 0.17, 0.15), v(0.075, 0.18, 0.16), v(0.085, 0.19, 0.30), v(0.06, 0.20, 0.36));
        b.part("gear");
        b.mat("alu_smooth", 0.2);
        b.box(-0.028, -0.185, 0.13, 0.028, -0.12, 0.20);

        // exhaust duct with a stack on each side, turned to the back
        b.part("exhaust");
        b.mat("exhaust", 0.6);
        b.shell(30, 0.432, 0.18, 0.440, 0.202, 0.700, 0.206, 0.710, 0.18);
        b.flange(0.700, 0.226, 0.012, 28);
        for (int s = -1; s <= 1; s += 2) {
            b.mat("exhaust", 0.6);
            b.pipe(0.088, 14, true, v(s * 0.14, 0, 0.575), v(s * 0.275, 0, 0.575), v(s * 0.335, 0, 0.80));
            b.push();
            b.aim(v(0, 0, 0.575), v(s, 0, 0), v(0, 1, 0));
            b.mat("steel", 0.3);
            b.shell(16, 0.196, 0.08, 0.196, 0.104, 0.210, 0.104, 0.210, 0.086);
            b.bolts(0.210, 0.096, 10, 0.005, 0.006);
            b.pop();
        }

        // gas generator: combustor round the turbine, then the centrifugal stage
        b.part("combustor");
        b.mat("inconel", 0.6);
        b.turned(32, 0.712, 0.200, 0.722, 0.222, 0.740, 0.232, 0.930, 0.232, 0.960, 0.222, 0.980, 0.222);
        b.flange(0.980, 0.244, 0.012, 32);
        b.part("casing");
        b.mat("alu", 0.5);
        b.turned(30, 0.992, 0.226, 1.030, 0.222, 1.080, 0.190, 1.120, 0.172, 1.135, 0.172);
        b.part("injector_ring");
        b.mat("steel_light", 0.3);
        b.torus(0.765, 0.262, 0.0065, 42, 6);
        for (int i = 0; i < 14; i++) {
            b.around(360.0 / 14 * i + 8);
            b.part("injector", i);
            b.mat("steel", 0.1);
            b.rod(v(0.226, 0, 0.765), v(0.256, 0, 0.765), 0.011, 7, true);
            b.pop();
        }
        for (int s = -1; s <= 1; s += 2) {
            b.around(s > 0 ? -38 : 218);
            b.part("igniter", s > 0 ? 0 : 1);
            b.mat("steel", 0.1);
            b.rod(v(0.228, 0, 0.86), v(0.268, 0, 0.86), 0.011, 7, true);
            b.part("piping");
            b.mat("harness", 0.2);
            b.pipe(0.0065, 5, false, v(0.264, 0, 0.86), v(0.282, 0, 0.88), v(0.268, 0, 1.0), v(0.24, 0.03 * s, 1.20), v(0.22, 0.05 * s, 1.35));
            b.pop();
        }

        // the air comes in through this screen
        b.part("intake");
        b.mat("dark", 0.3);
        b.shell(26, 1.135, 0.150, 1.330, 0.150);
        b.mat("screen", 0.16);
        b.shell(26, 1.135, 0.168, 1.330, 0.168);
        b.mat("alu", 0.4);
        b.shell(28, 1.128, 0.165, 1.128, 0.190, 1.142, 0.190, 1.142, 0.165);
        for (int i = 0; i < 6; i++) {
            b.around(60 * i + 30);
            b.box(0.160, -0.008, 1.14, 0.174, 0.008, 1.33);
            b.pop();
        }

        // accessory gearbox on the very back
        b.part("accessory_case");
        b.mat("magnesium", 0.5);
        b.turned(30, 1.325, 0.170, 1.335, 0.215, 1.350, 0.226, 1.425, 0.226, 1.440, 0.212, 1.452, 0.200);
        b.bolts(1.440, 0.206, 20, 0.0065, 0.008);
        b.part("starter");
        b.unit(0, 0.075, 1.45, 1.590, 0.062, "black");
        b.part("oil_pump");
        b.unit(0.125, 0.040, 1.45, 1.530, 0.040, "alu_smooth");
        b.part("fuel_pump");
        b.unit(-0.125, 0.030, 1.45, 1.545, 0.042, "steel");
        b.mat("alu_smooth", 0.3);
        b.casting(0.055, -0.090, 0.125, 0.105, 0.015, 1.45, 1.565);
        b.mat("alu", 0.3);
        b.casting(-0.085, -0.105, 0.080, 0.080, 0.02, 1.45, 1.530);
        b.mat("brass", 0.1);
        b.rod(v(0.055, -0.090, 1.565), v(0.055, -0.090, 1.580), 0.022, 8, true);

        // air and oil pipes that run the length of the engine
        b.part("piping");
        b.mat("steel_light", 0.2);
        b.pipe(0.0085, 6, false, v(0.09, 0.215, 1.00), v(0.10, 0.25, 1.02), v(0.10, 0.235, 1.30), v(0.13, 0.19, 1.47), v(0.10, -0.03, 1.55), v(0.08, -0.05, 1.54));
        b.pipe(0.0105, 7, false, v(0.045, -0.185, 0.33), v(0.045, -0.235, 0.36), v(0.045, -0.262, 0.70), v(0.045, -0.262, 1.02), v(0.045, -0.20, 1.12), v(0.045, -0.20, 1.34));
        b.pipe(0.0105, 7, false, v(-0.045, -0.185, 0.33), v(-0.045, -0.235, 0.36), v(-0.045, -0.262, 0.70), v(-0.045, -0.262, 1.02), v(-0.045, -0.20, 1.12), v(-0.045, -0.20, 1.34));
        b.mat("hose", 0.2);
        b.pipe(0.0095, 6, false, v(0.0, -0.10, 1.55), v(0.0, -0.225, 1.52), v(0.03, -0.27, 1.20), v(0.03, -0.272, 0.80), v(0.0, -0.264, 0.765));
        b.plate(0.2325, -0.03, 0.80, 0.875, 0.045, 1);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** General Electric T700: a helicopter turboshaft with a sand separator round the intake. */
    static Mesh[] turboshaft() {
        EngineBuilder r = EngineBuilder.onShaft("turboshaft_engine");
        r.part("shaft");
        r.outputFlange(0.042, 0.10);

        EngineBuilder b = EngineBuilder.onShaft("turboshaft_engine");
        // intake: outer lip, swirl vanes and the body in the middle
        b.part("intake");
        b.mat("magnesium", 0.5);
        b.shell(30, 0.230, 0.150, 0.110, 0.166, 0.070, 0.180, 0.055, 0.192, 0.062, 0.204, 0.085, 0.210, 0.225, 0.210);
        b.flange(0.215, 0.224, 0.014, 26);
        b.mat("alu", 0.4);
        b.turned(22, 0.072, 0.050, 0.085, 0.078, 0.120, 0.096, 0.230, 0.102);
        b.mat("alu_smooth", 0.2);
        b.blades(12, 0.145, 0.092, 0.170, 0.085, 0.085, 24, 24, 0.006, 1);
        b.mat("bore", 0.4);
        b.shell(24, 0.190, 0.09, 0.190, 0.165);

        // accessory gearbox on top
        b.part("accessory_case");
        b.mat("magnesium", 0.5);
        b.casting(0, 0.250, 0.380, 0.100, 0.03, 0.200, 0.330);
        b.casting(0, 0.215, 0.22, 0.10, 0.02, 0.215, 0.320);
        b.part("starter");
        b.unit(0.125, 0.258, 0.06, 0.205, 0.046, "black");
        b.part("oil_pump");
        b.unit(-0.130, 0.258, 0.09, 0.205, 0.042, "alu_smooth");
        b.unit(0.0, 0.265, 0.12, 0.205, 0.036, "steel");
        b.part("fuel_pump");
        b.mat("alu_smooth", 0.3);
        b.casting(0.080, 0.255, 0.130, 0.110, 0.015, 0.325, 0.470);
        b.unit(-0.065, 0.258, 0.325, 0.455, 0.048, "alu");
        b.part("starter");
        b.unit(-0.150, 0.250, 0.325, 0.410, 0.032, "black");

        // five axial stages and the centrifugal one
        b.part("casing");
        b.mat("alu", 0.5);
        b.shell(28, 0.228, 0.200, 0.250, 0.165, 0.270, 0.152, 0.440, 0.146, 0.455, 0.150);
        b.flange(0.445, 0.186, 0.013, 24);
        for (int row = 0; row < 3; row++) {
            double z = 0.285 + 0.045 * row, rr = 0.162 - 0.002 * row;
            b.mat("steel", 0.3);
            b.torus(z + 0.016, rr + 0.004, 0.0045, 30, 5);
            for (int i = 0; i < 18; i++) {
                b.around(20 * i + 4 * row);
                b.mat("steel_light", 0.1);
                b.box(rr - 0.014, -0.004, z - 0.006, rr + 0.003, 0.004, z + 0.018);
                b.pop();
            }
        }
        // combustor
        b.part("combustor");
        b.mat("inconel", 0.5);
        b.turned(30, 0.458, 0.150, 0.470, 0.178, 0.520, 0.194, 0.690, 0.194, 0.705, 0.186);
        b.flange(0.700, 0.208, 0.013, 30);
        b.part("injector_ring");
        b.mat("steel_light", 0.3);
        b.torus(0.545, 0.222, 0.006, 36, 6);
        for (int i = 0; i < 12; i++) {
            b.around(30 * i + 15);
            b.part("injector", i);
            b.mat("steel", 0.1);
            b.rod(v(0.188, 0, 0.545), v(0.218, 0, 0.545), 0.010, 7, true);
            b.pop();
        }
        // turbines and the exhaust frame
        b.part("turbine_case");
        b.mat("exhaust", 0.5);
        b.shell(30, 0.713, 0.175, 0.725, 0.170, 0.870, 0.176, 0.880, 0.180);
        b.flange(0.875, 0.200, 0.013, 30);
        b.mat("harness", 0.3);
        b.torus(0.850, 0.196, 0.006, 32, 5);
        b.part("exhaust");
        b.mat("exhaust", 0.6);
        b.shell(30, 0.888, 0.182, 0.930, 0.184, 1.150, 0.196, 1.170, 0.200, 1.170, 0.190);
        b.mat("burnt", 0.5);
        b.shell(30, 1.170, 0.190, 0.930, 0.170);
        b.turned(20, 0.930, 0.100, 0.980, 0.096, 1.080, 0.060, 1.130, 0.022);
        b.mat("exhaust", 0.3);
        b.blades(7, 0.985, 0.085, 0.176, 0.085, 0.085, 0, 0, 0.018, 1);
        b.mat("bore", 0.4);
        b.shell(24, 0.932, 0.172, 0.932, 0.0);

        // electronics under the engine, cables and pipes
        b.part("controller");
        b.mat("electronics", 0.4);
        b.casting(0, -0.255, 0.290, 0.110, 0.015, 0.320, 0.560);
        b.mat("steel_light", 0.2);
        for (int i = 0; i < 4; i++) {
            b.rod(v(-0.105 + 0.07 * i, -0.255, 0.300), v(-0.105 + 0.07 * i, -0.255, 0.322), 0.018, 9, true);
        }
        b.part("piping");
        b.mat("harness", 0.2);
        b.pipe(0.0105, 6, false, v(-0.105, -0.255, 0.305), v(-0.105, -0.255, 0.275), v(-0.225, -0.15, 0.285), v(-0.245, 0.05, 0.30), v(-0.20, 0.215, 0.28));
        b.pipe(0.0085, 6, false, v(0.105, -0.255, 0.305), v(0.105, -0.255, 0.275), v(0.215, -0.17, 0.33), v(0.232, -0.06, 0.60), v(0.20, 0.0, 0.850));
        b.mat("hose", 0.2);
        b.pipe(0.0105, 6, false, v(0.105, 0.21, 0.42), v(0.17, 0.19, 0.44), v(0.215, 0.10, 0.50), v(0.222, 0.03, 0.545));
        b.mat("steel_light", 0.2);
        b.pipe(0.0095, 6, false, v(-0.06, 0.21, 0.42), v(-0.10, 0.205, 0.50), v(-0.13, 0.195, 0.72), v(-0.135, 0.165, 0.92));
        b.pipe(0.018, 8, false, v(-0.14, 0.055, 0.44), v(-0.19, 0.075, 0.42), v(-0.225, 0.13, 0.30), v(-0.21, 0.09, 0.20), v(-0.17, 0.06, 0.16));
        b.plate(0.195, -0.06, 0.59, 0.67, 0.045, 1);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** General Electric J85-21: a thin turbojet, more than half of it afterburner. */
    static Mesh[] turbojet() {
        EngineBuilder r = EngineBuilder.onAxis();
        r.part("compressor", 0);
        r.mat("blade", 0.2);
        r.blades(31, -0.315, 0.095, 0.236, 0.055, 0.060, 32, 58, 0.007, 3);
        r.mat("steel", 0.3);
        r.turned(20, -0.345, 0.092, -0.285, 0.100);

        EngineBuilder b = EngineBuilder.onAxis();
        b.part("intake");
        b.mat("alu", 0.5);
        b.shell(34, -0.210, 0.236, -0.420, 0.240, -0.450, 0.247, -0.460, 0.256, -0.450, 0.264, -0.420, 0.267, -0.250, 0.267);
        b.flange(-0.262, 0.280, 0.013, 30);
        // nose bullet held by the inlet guide vanes
        b.mat("alu_smooth", 0.4);
        b.shell(22, -0.455, 0.0, -0.450, 0.028, -0.430, 0.058, -0.395, 0.084, -0.355, 0.095);
        b.part("casing");
        b.mat("bore", 0.3);
        b.shell(20, -0.250, 0.0, -0.250, 0.236);
        b.part("intake");
        b.mat("alu", 0.2);
        b.blades(16, -0.385, 0.082, 0.240, 0.045, 0.045, 4, 4, 0.008, 1);

        // compressor: split casing, levers of the variable vanes
        b.part("casing");
        b.mat("steel_light", 0.6);
        b.shell(34, -0.249, 0.250, -0.230, 0.244, 0.100, 0.230, 0.300, 0.220, 0.315, 0.220);
        for (int s = -1; s <= 1; s += 2) {
            b.mat("steel", 0.3);
            b.box(Math.min(s * 0.215, s * 0.262), -0.011, -0.245, Math.max(s * 0.215, s * 0.262), 0.011, 0.305);
        }
        for (int row = 0; row < 4; row++) {
            double z = -0.190 + 0.082 * row, rr = 0.2445 - 0.0035 * row;
            b.mat("steel", 0.3);
            b.torus(z + 0.022, rr + 0.020, 0.0055, 36, 5);
            for (int i = 0; i < 24; i++) {
                b.around(15 * i + 3 * row);
                b.mat("steel", 0.1);
                b.box(rr - 0.006, -0.0045, z - 0.007, rr + 0.021, 0.0045, z + 0.026);
                b.pop();
            }
        }
        b.mat("steel", 0.3);
        b.rod(v(0.185, 0.195, -0.20), v(0.180, 0.185, 0.12), 0.009, 7, true);
        b.flange(0.305, 0.256, 0.013, 32);

        // gearbox and accessories underneath
        b.part("accessory_case");
        b.mat("magnesium", 0.5);
        b.casting(0, -0.262, 0.300, 0.080, 0.03, -0.080, 0.110);
        b.part("starter");
        b.unit(0.085, -0.268, -0.230, -0.075, 0.046, "black");
        b.part("oil_pump");
        b.unit(-0.085, -0.268, -0.200, -0.075, 0.042, "alu_smooth");
        b.part("fuel_pump");
        b.unit(0.090, -0.268, 0.105, 0.260, 0.044, "alu");
        b.mat("alu_smooth", 0.3);
        b.casting(-0.060, -0.270, 0.130, 0.090, 0.015, 0.105, 0.290);
        b.part("oil_pump");
        b.mat("primer", 0.4);
        b.casting(0.175, -0.205, 0.060, 0.120, 0.02, 0.05, 0.30);

        // combustor
        b.part("combustor");
        b.mat("inconel", 0.7);
        b.shell(34, 0.318, 0.20, 0.330, 0.226, 0.350, 0.236, 0.760, 0.236, 0.775, 0.230);
        b.flange(0.768, 0.256, 0.013, 34);
        b.part("injector_ring");
        b.mat("steel_light", 0.3);
        b.torus(0.395, 0.262, 0.0065, 40, 6);
        for (int i = 0; i < 12; i++) {
            b.around(30 * i + 15);
            b.part("injector", i);
            b.mat("steel", 0.1);
            b.rod(v(0.230, 0, 0.395), v(0.257, 0, 0.395), 0.011, 7, true);
            b.pop();
        }
        b.around(-50);
        b.part("igniter");
        b.mat("steel", 0.1);
        b.rod(v(0.232, 0, 0.52), v(0.275, 0, 0.52), 0.013, 7, true);
        b.part("piping");
        b.mat("harness", 0.2);
        b.pipe(0.0075, 5, false, v(0.272, 0, 0.52), v(0.288, 0, 0.50), v(0.285, -0.02, 0.30), v(0.275, -0.06, 0.20));
        b.pop();

        // turbine and the start of the afterburner
        b.part("turbine_case");
        b.mat("exhaust", 0.7);
        b.shell(34, 0.780, 0.232, 0.800, 0.238, 0.950, 0.240, 0.962, 0.240);
        b.flange(0.955, 0.262, 0.013, 34);
        b.mat("harness", 0.3);
        b.torus(0.915, 0.258, 0.007, 36, 5);
        b.part("afterburner");
        b.mat("exhaust", 0.8);
        b.shell(34, 0.968, 0.236, 1.050, 0.250, 1.200, 0.254, 1.930, 0.254, 1.945, 0.250);
        b.flange(1.935, 0.274, 0.014, 34);
        for (double z : new double[]{1.30, 1.52, 1.74}) {
            b.mat("steel", 0.4);
            b.shell(34, z - 0.010, 0.252, z - 0.008, 0.262, z + 0.008, 0.262, z + 0.010, 0.252);
        }
        b.mat("steel_light", 0.3);
        b.torus(1.115, 0.277, 0.008, 40, 6);
        for (int i = 0; i < 10; i++) {
            b.around(36 * i);
            b.mat("steel", 0.1);
            b.rod(v(0.248, 0, 1.115), v(0.272, 0, 1.115), 0.011, 7, true);
            b.pop();
        }
        b.part("piping");
        b.mat("steel_light", 0.2);
        b.pipe(0.0125, 7, false, v(-0.10, -0.262, 0.28), v(-0.12, -0.262, 0.36), v(-0.135, -0.252, 0.80), v(-0.135, -0.252, 1.08), v(-0.14, -0.240, 1.115));
        b.pipe(0.0105, 7, false, v(0.02, -0.262, 0.27), v(0.02, -0.285, 0.31), v(0.02, -0.268, 0.395));

        // variable nozzle: three jacks push a ring of leaves
        b.part("nozzle");
        for (int i = 0; i < 3; i++) {
            b.around(90 + 120 * i);
            b.mat("steel", 0.3);
            b.rod(v(0.272, 0, 1.46), v(0.272, 0, 1.72), 0.017, 9, true);
            b.mat("steel_light", 0.2);
            b.rod(v(0.272, 0, 1.72), v(0.268, 0, 1.955), 0.0085, 7, true);
            b.pop();
        }
        int leaves = 12;
        b.mat("nozzle_leaf", 0.4);
        for (int i = 0; i < leaves; i++) {
            b.around(360.0 / leaves * i);
            leaf(b, 1.955, 0.268, 2.180, 0.262, 0.066, 0.064);
            leaf(b, 2.170, 0.258, 2.400, 0.202, 0.064, 0.050);
            b.pop();
            b.around(360.0 / leaves * (i + 0.5));
            leaf(b, 1.965, 0.273, 2.185, 0.267, 0.020, 0.019);
            leaf(b, 2.175, 0.263, 2.390, 0.208, 0.019, 0.016);
            b.pop();
        }
        // what you see looking up the tailpipe
        b.part("nozzle");
        b.mat("burnt", 0.6);
        b.shell(30, 2.395, 0.194, 2.170, 0.238, 1.950, 0.240, 1.300, 0.240, 1.300, 0.0);
        b.part("afterburner");
        b.mat("exhaust", 0.4);
        for (double rr : new double[]{0.075, 0.150}) {
            b.shell(24, 1.420, rr, 1.450, rr + 0.018, 1.446, rr + 0.012, 1.426, rr, 1.446, rr - 0.012, 1.450, rr - 0.018, 1.420, rr);
        }
        b.blades(6, 1.415, 0.02, 0.238, 0.02, 0.02, 0, 0, 0.012, 1);
        b.mat("bore", 0.4);
        b.turned(18, 1.300, 0.09, 1.400, 0.045, 1.440, 0.0);
        b.part("piping");
        b.plate(0.2365, -0.06, 0.60, 0.70, 0.055, 1);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** One nozzle leaf: a slightly thick sheet from one radius to another. */
    private static void leaf(EngineBuilder b, double z0, double r0, double z1, double r1, double half0, double half1) {
        double t = 0.006;
        double[][] front = {{r0 - t, -half0}, {r0, -half0}, {r0, half0}, {r0 - t, half0}};
        double[][] back = {{r1 - t, -half1}, {r1, -half1}, {r1, half1}, {r1 - t, half1}};
        double[] zs = {z0, z1};
        double[][][] s = {front, back};
        double length = Math.hypot(z1 - z0, r1 - r0);
        double[] out = norm(v(z1 - z0, 0, r0 - r1));
        double u = Math.min(1, 2 * half0 / b.size), w = Math.min(1, length / b.size);
        double u0 = b.offset(u), w0 = b.offset(w);
        double[][] uv = {{u0, w0}, {u0 + u, w0}, {u0 + u, w0 + w}, {u0, w0 + w}};
        b.poly(new double[][]{p(s, zs, 0, 1), p(s, zs, 0, 2), p(s, zs, 1, 2), p(s, zs, 1, 1)}, uv, all(out), out);
        double[] in = scale(out, -1);
        b.poly(new double[][]{p(s, zs, 0, 0), p(s, zs, 0, 3), p(s, zs, 1, 3), p(s, zs, 1, 0)}, uv, all(in), in);
        b.poly(new double[][]{p(s, zs, 0, 0), p(s, zs, 0, 1), p(s, zs, 1, 1), p(s, zs, 1, 0)}, uv, all(v(0, -1, 0)), v(0, -1, 0));
        b.poly(new double[][]{p(s, zs, 0, 2), p(s, zs, 0, 3), p(s, zs, 1, 3), p(s, zs, 1, 2)}, uv, all(v(0, 1, 0)), v(0, 1, 0));
        b.poly(new double[][]{p(s, zs, 1, 0), p(s, zs, 1, 1), p(s, zs, 1, 2), p(s, zs, 1, 3)}, uv, all(v(0, 0, 1)), v(0, 0, 1));
        b.poly(new double[][]{p(s, zs, 0, 0), p(s, zs, 0, 1), p(s, zs, 0, 2), p(s, zs, 0, 3)}, uv, all(v(0, 0, -1)), v(0, 0, -1));
    }

    private static double[] p(double[][][] s, double[] zs, int end, int k) {
        return v(s[end][k][0], s[end][k][1], zs[end]);
    }

    private static double[][] all(double[] n) {
        return new double[][]{n, n, n, n};
    }

    /** CFM International CFM56-3 with its cowling. */
    static Mesh[] turbofan() {
        EngineBuilder r = EngineBuilder.onAxis();
        r.mat("blade", 0.4);
        r.each("fan_blade");
        r.blades(38, -0.165, 0.185, 0.757, 0.120, 0.175, 28, 62, 0.018, 4);
        r.part("spinner");
        r.each(null);
        r.mat("steel_light", 0.3);
        r.shell(38, -0.195, 0.540, -0.165, 0.552, -0.135, 0.544, -0.165, 0.536, -0.195, 0.540);
        r.mat("spinner", 1);
        r.wrapped(28, -0.470, 0.0, -0.455, 0.028, -0.400, 0.085, -0.330, 0.142, -0.260, 0.180, -0.215, 0.192, -0.105, 0.200);

        EngineBuilder b = EngineBuilder.onAxis();
        // cowling: polished lip, white panels, noise liner inside
        b.part("intake");
        b.mat("lip", 0.8);
        b.shell(48, -0.480, 0.745, -0.540, 0.750, -0.580, 0.768, -0.600, 0.792, -0.590, 0.814, -0.555, 0.832, -0.480, 0.846);
        b.part("cowl");
        b.mat("cowl", 1);
        b.wrapped(48, -0.480, 0.846, -0.300, 0.858, -0.050, 0.860, 0.300, 0.852, 0.600, 0.826, 0.900, 0.784);
        b.mat("liner", 0.4);
        b.shell(48, 0.900, 0.776, 0.600, 0.790, 0.300, 0.780, -0.020, 0.764, -0.250, 0.764);
        b.shell(48, -0.250, 0.764, -0.480, 0.745);
        b.mat("alu_smooth", 0.4);
        b.shell(48, 0.900, 0.784, 0.900, 0.776);
        // strakes that keep the air on the wing
        for (int s = -1; s <= 1; s += 2) {
            b.around(90 + 48 * s);
            b.mat("white", 0.5);
            b.plate(new double[][]{{0.845, -0.30}, {0.935, -0.02}, {0.940, 0.06}, {0.845, 0.10}}, v(1, 0, 0), v(0, 0, 1), 0.010);
            b.pop();
        }

        // core: splitter, vanes behind the fan, inner cowling, turbine and plug
        b.part("fan_case");
        b.mat("alu", 0.6);
        b.shell(40, -0.100, 0.205, 0.000, 0.300);
        b.part("casing");
        b.mat("bore", 0.5);
        b.shell(36, 0.060, 0.255, 0.060, 0.430);
        b.mat("alu_smooth", 0.6);
        b.shell(44, 0.060, 0.400, 0.000, 0.418, -0.012, 0.424, 0.000, 0.431, 0.060, 0.445);
        b.mat("steel", 0.4);
        b.blades(40, 0.012, 0.270, 0.424, 0.05, 0.05, -12, -12, 0.008, 1);
        b.part("fan_case");
        b.mat("alu", 0.4);
        b.blades(44, 0.150, 0.440, 0.772, 0.110, 0.110, -14, -10, 0.012, 1);
        b.blades(12, 0.330, 0.460, 0.785, 0.130, 0.130, 0, 0, 0.030, 1);
        b.part("casing");
        b.mat("core_cowl", 1.2);
        b.shell(44, 0.060, 0.445, 0.200, 0.480, 0.400, 0.505, 0.700, 0.490, 1.000, 0.430, 1.260, 0.350);
        b.part("nozzle");
        b.mat("exhaust", 0.8);
        b.shell(40, 1.255, 0.350, 1.265, 0.354, 1.420, 0.318, 1.420, 0.308);
        b.mat("burnt", 0.6);
        b.shell(40, 1.420, 0.308, 1.080, 0.315);
        b.mat("bore", 0.5);
        b.shell(36, 1.080, 0.318, 1.080, 0.0);
        b.mat("exhaust", 0.3);
        b.blades(30, 1.115, 0.200, 0.313, 0.05, 0.05, 20, 25, 0.010, 1);
        b.mat("exhaust", 0.8);
        b.shell(32, 1.090, 0.205, 1.250, 0.212, 1.400, 0.185, 1.560, 0.120, 1.700, 0.045, 1.755, 0.012, 1.760, 0.0);

        // the pylon closes the top of the bypass duct
        b.part("pylon");
        b.mat("white", 0.8);
        double[][][] pylon = {EngineBuilder.roundedRect(0, 0.62, 0.05, 0.36, 0.02), EngineBuilder.roundedRect(0, 0.62, 0.15, 0.36, 0.05),
            EngineBuilder.roundedRect(0, 0.605, 0.16, 0.43, 0.05), EngineBuilder.roundedRect(0, 0.580, 0.12, 0.48, 0.04), EngineBuilder.roundedRect(0, 0.560, 0.03, 0.50, 0.012)};
        b.loft(pylon, new double[]{0.30, 0.42, 0.80, 1.15, 1.45}, true, true);
        double[][][] mount = {EngineBuilder.roundedRect(0, 0.855, 0.10, 0.03, 0.012), EngineBuilder.roundedRect(0, 0.858, 0.16, 0.05, 0.02),
            EngineBuilder.roundedRect(0, 0.850, 0.16, 0.05, 0.02), EngineBuilder.roundedRect(0, 0.822, 0.16, 0.05, 0.02), EngineBuilder.roundedRect(0, 0.785, 0.16, 0.05, 0.02)};
        b.loft(mount, new double[]{-0.08, 0.02, 0.30, 0.60, 0.90}, true, true);
        return new Mesh[]{b.mesh, r.mesh};
    }
}
