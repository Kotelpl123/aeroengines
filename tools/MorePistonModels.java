/** The rotary, the inverted four, the diesel, the Wankel and the four-row star. {body, turning parts}; sizes in metres. */
class MorePistonModels extends Kit {
    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** Le Rhône 9C. Nearly all of it turns: only the crankshaft and what is bolted to it stands still. */
    static Mesh[] rotary() {
        EngineBuilder r = EngineBuilder.onShaft("rotary_engine");
        r.part("crankcase");
        r.outputFlange(0.046, 0.13);
        r.mat("steel", 0.3);
        r.turned(28, 0.115, 0.050, 0.125, 0.085, 0.160, 0.100, 0.200, 0.150, 0.215, 0.165);
        r.flange(0.215, 0.180, 0.012, 18);
        r.mat("steel_light", 0.4);
        r.turned(36, 0.227, 0.165, 0.405, 0.165, 0.425, 0.150, 0.440, 0.080);
        r.bolts(0.425, 0.115, 9, 0.007, 0.008);
        for (int i = 0; i < 9; i++) {
            r.around(90 + 40 * i);
            r.part("cylinder", i);
            r.push();
            r.aim(v(0, 0, 0.315), v(1, 0, 0), v(0, 1, 0));
            r.mat("steel", 0.3);
            r.turned(14, 0.155, 0.072, 0.174, 0.072);
            r.mat("cylinder", 0.3);
            r.fins(0.174, 0.386, 13, 0.056, 0.068, 14);
            r.mat("steel", 0.3);
            r.turned(14, 0.384, 0.062, 0.402, 0.058, 0.410, 0.040);
            r.pop();
            // two valves in the head, worked by one rocker and one rod that pushes and pulls
            for (int k = -1; k <= 1; k += 2) {
                r.part("valves", i);
                double z = 0.315 + 0.030 * k;
                r.mat("steel_light", 0.1);
                r.rod(v(0.400, 0, z), v(0.446, 0, z), 0.005, 6, true);
                r.mat("steel", 0.1);
                r.rod(v(0.412, 0, z), v(0.436, 0, z), 0.013, 8, true);
            }
            r.mat("steel_light", 0.2);
            r.box(0.446, -0.008, 0.240, 0.458, 0.008, 0.356);
            r.box(0.428, -0.012, 0.307, 0.472, 0.012, 0.323);
            r.rod(v(0.180, 0.012, 0.236), v(0.450, 0.004, 0.247), 0.0055, 7, true);
            // the copper induction pipe up the front of each cylinder
            r.part("intake", i);
            r.mat("copper", 0.2);
            r.pipe(0.0185, 8, false, v(0.155, -0.050, 0.262), v(0.215, -0.062, 0.232), v(0.350, -0.062, 0.232), v(0.408, -0.034, 0.255), v(0.412, -0.010, 0.285));
            // a spark plug at the back, fed by a bare brass wire
            r.part("plug", i);
            r.mat("ceramic", 0.1);
            r.rod(v(0.366, 0, 0.372), v(0.370, 0, 0.405), 0.009, 7, true);
            r.part("piping");
            r.mat("brass", 0.1);
            r.rod(v(0.140, 0.010, 0.432), v(0.370, 0, 0.404), 0.0022, 4, false);
            r.pop();
        }

        EngineBuilder b = EngineBuilder.onShaft("rotary_engine");
        b.part("crankshaft");
        b.mat("steel", 0.3);
        b.turned(20, 0.440, 0.070, 0.455, 0.078, 0.500, 0.078);
        // the plate it hangs on
        b.part("mount");
        b.mat("black", 0.4);
        b.turned(36, 0.500, 0.200, 0.506, 0.236, 0.518, 0.236, 0.524, 0.200);
        for (int i = 0; i < 6; i++) {
            b.around(60 * i);
            b.mat("black", 0.3);
            b.box(0.070, -0.012, 0.524, 0.215, 0.012, 0.560);
            b.mat("bore", 0.1);
            b.rod(v(0.150 * Math.cos(Math.PI / 6), 0.075, 0.521), v(0.150 * Math.cos(Math.PI / 6), 0.075, 0.5255), 0.030, 14, true);
            b.pop();
        }
        b.bolts(0.524, 0.218, 12, 0.008, 0.009);
        b.part("crankshaft");
        b.mat("steel", 0.3);
        b.turned(18, 0.520, 0.064, 0.690, 0.056, 0.780, 0.050);
        // magneto and air pump below the shaft, oil pump beside it, all driven off one big gear
        b.part("magneto");
        b.mat("alu", 0.3);
        b.turned(30, 0.565, 0.090, 0.575, 0.135, 0.600, 0.135, 0.610, 0.090);
        b.unit(-0.085, -0.115, 0.600, 0.735, 0.044, "black");
        b.part("oil_pump");
        b.unit(0.085, -0.115, 0.600, 0.720, 0.040, "brass");
        b.unit(0.0, 0.125, 0.600, 0.690, 0.030, "brass");
        b.part("piping");
        b.mat("copper", 0.2);
        b.pipe(0.007, 6, false, v(0.085, -0.150, 0.690), v(0.085, -0.185, 0.690), v(0.150, -0.185, 0.660), v(0.200, -0.120, 0.600), v(0.205, -0.060, 0.530));
        b.pipe(0.007, 6, false, v(0.0, 0.125, 0.690), v(0.0, 0.125, 0.720), v(0.090, 0.150, 0.720), v(0.160, 0.140, 0.660), v(0.170, 0.130, 0.530));
        b.mat("harness", 0.2);
        b.pipe(0.005, 5, false, v(-0.085, -0.075, 0.700), v(-0.085, -0.040, 0.710), v(-0.130, 0.020, 0.640), v(-0.120, 0.060, 0.530));
        // second bearer, then the carburettor: a sliding valve with a needle, fed from both sides
        b.part("mount");
        b.mat("black", 0.4);
        b.turned(30, 0.765, 0.140, 0.769, 0.152, 0.779, 0.152, 0.783, 0.140);
        for (int i = 0; i < 4; i++) {
            b.around(45 + 90 * i);
            b.mat("steel", 0.2);
            b.rod(v(0.205, 0, 0.520), v(0.138, 0, 0.770), 0.010, 7, true);
            b.pop();
        }
        b.part("carburetor");
        b.mat("brass", 0.2);
        b.turned(18, 0.780, 0.052, 0.795, 0.058, 0.880, 0.058, 0.892, 0.046);
        b.rod(v(0, 0.045, 0.835), v(0, 0.115, 0.835), 0.015, 9, true);
        b.mat("steel", 0.1);
        b.rod(v(0, 0.105, 0.835), v(0.070, 0.115, 0.835), 0.005, 6, true);
        for (int s = -1; s <= 1; s += 2) {
            b.mat("alu_smooth", 0.3);
            b.pipe(0.034, 12, true, v(s * 0.040, 0, 0.845), v(s * 0.120, 0, 0.850), v(s * 0.190, -0.010, 0.870), v(s * 0.240, -0.020, 0.905));
        }
        b.part("piping");
        b.mat("hose", 0.1);
        b.pipe(0.007, 6, false, v(0, -0.050, 0.860), v(0, -0.095, 0.865), v(-0.060, -0.150, 0.800), v(-0.140, -0.170, 0.640), v(-0.160, -0.150, 0.530));
        b.plate(0.0005, 0.060, 0.62, 0.66, 0.030, 1);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** De Havilland Gipsy Major: four in line, the cylinders hanging down so that the pilot can see over the engine. */
    static Mesh[] inline() {
        EngineBuilder r = EngineBuilder.onShaft("inline_engine");
        r.part("crankshaft");
        r.outputFlange(0.050, 0.10);

        EngineBuilder b = EngineBuilder.onShaft("inline_engine");
        // crankcase with its cover on top
        double[][][] nose = {EngineBuilder.oval(0, 0.080, 0.080, 2, 20), EngineBuilder.oval(-0.005, 0.105, 0.110, 2.4, 20),
            EngineBuilder.oval(-0.010, 0.118, 0.128, 4, 20), EngineBuilder.oval(-0.010, 0.118, 0.128, 5, 20)};
        b.part("crankcase");
        b.mat("alu", 0.4);
        b.loft(nose, new double[]{0.075, 0.110, 0.170, 0.930}, true, true);
        b.box(-0.135, -0.004, 0.165, 0.135, 0.010, 0.935);
        b.mat("alu_smooth", 0.4);
        b.casting(0, 0.125, 0.170, 0.060, 0.028, 0.185, 0.915);
        for (int i = 0; i < 10; i++) {
            b.box(-0.062, 0.153, 0.222 + 0.070 * i, 0.062, 0.160, 0.232 + 0.070 * i);
        }
        b.mat("alu", 0.4);
        for (int s = -1; s <= 1; s += 2) {
            b.box(Math.min(s * 0.070, s * 0.100), 0.092, 0.185, Math.max(s * 0.070, s * 0.100), 0.101, 0.915);
            for (int i = 0; i < 9; i++) {
                b.mat("steel", 0.1);
                b.rod(v(s * 0.092, 0.101, 0.215 + 0.084 * i), v(s * 0.092, 0.109, 0.215 + 0.084 * i), 0.006, 6, true);
                b.mat("alu", 0.4);
                b.box(Math.min(s * 0.114, s * 0.124), -0.112, 0.236 + 0.084 * i, Math.max(s * 0.114, s * 0.124), -0.010, 0.245 + 0.084 * i);
            }
        }
        b.bolts(0.110, 0.092, 8, 0.0065, -0.008);
        b.mat("alu_smooth", 0.4);
        for (int i = 0; i < 9; i++) {
            for (int s = -1; s <= 1; s += 2) {
                b.mat("steel", 0.1);
                b.rod(v(s * 0.127, 0.010, 0.195 + 0.088 * i), v(s * 0.127, 0.020, 0.195 + 0.088 * i), 0.007, 6, true);
            }
        }
        b.mat("brass", 0.1);

        b.rod(v(0, 0.150, 0.300), v(0, 0.176, 0.300), 0.022, 12, true);

        for (int i = 0; i < 4; i++) {
            double z = 0.262 + 0.176 * i;
            b.part("cylinder", i);
            b.push();
            b.aim(v(0, 0, z), v(0, -1, 0), v(1, 0, 0));
            b.mat("steel", 0.3);
            b.casting(0, 0, 0.165, 0.165, 0.03, 0.130, 0.146);
            b.mat("black", 0.3);
            b.fins(0.150, 0.345, 9, 0.066, 0.084, 16);
            b.mat("alu", 0.3);
            for (int k = 0; k < 6; k++) {
                b.casting(0, 0, 0.180, 0.164, 0.03, 0.350 + 0.022 * k, 0.360 + 0.022 * k);
            }
            b.casting(0, 0, 0.140, 0.130, 0.02, 0.345, 0.492);
            b.part("valves", i);
            b.mat("black", 0.3);
            b.casting(0, 0, 0.150, 0.112, 0.022, 0.490, 0.560);
            b.mat("steel", 0.1);
            b.rod(v(0, 0, 0.555), v(0, 0, 0.572), 0.016, 8, true);
            b.pop();
            // push rods behind the left side, plugs front and rear
            b.mat("black", 0.2);
            for (int k = -1; k <= 1; k += 2) {
                b.rod(v(-0.095, -0.125, z + 0.028 * k), v(-0.072, -0.495, z + 0.028 * k), 0.0085, 7, false);
            }
            for (int s = -1; s <= 1; s += 2) {
                b.part("plug", 2 * i + (s > 0 ? 1 : 0));
                b.mat("steel", 0.1);
                b.rod(v(s * 0.066, -0.375, z + 0.052), v(s * 0.112, -0.368, z + 0.056), 0.009, 6, true);
                b.part("piping");
                b.mat("harness", 0.2);
                b.pipe(0.005, 5, false, v(s * 0.110, -0.368, z + 0.056), v(s * 0.138, -0.350, z + 0.056), v(s * 0.138, -0.180, z + 0.050), v(s * 0.128, -0.070, z + 0.050));
            }
            // induction and exhaust on the right
            b.part("intake", i);
            b.mat("alu_smooth", 0.3);
            b.pipe(0.020, 9, false, v(0.060, -0.440, z - 0.045), v(0.150, -0.440, z - 0.045), v(0.178, -0.400, z - 0.045), v(0.180, -0.300, z - 0.045));
            b.part("exhaust", i);
            b.mat("exhaust", 0.4);
            b.pipe(0.021, 9, false, v(0.060, -0.440, z + 0.040), v(0.135, -0.445, z + 0.040), v(0.180, -0.480, z + 0.052), v(0.186, -0.520, z + 0.066));
        }
        b.part("piping");
        b.mat("harness", 0.3);
        for (int s = -1; s <= 1; s += 2) {
            b.pipe(0.011, 7, false, v(s * 0.130, -0.064, 0.300), v(s * 0.130, -0.064, 0.920), v(s * 0.110, -0.040, 1.010), v(s * 0.095, 0.010, 1.060));
        }
        b.part("carburetor");
        b.mat("alu_smooth", 0.4);
        b.pipe(0.030, 10, false, v(0.182, -0.290, 0.190), v(0.182, -0.290, 0.780));
        b.plug(0.030, 10, v(0.182, -0.290, 0.190), v(0, 0, -1));
        b.plug(0.030, 10, v(0.182, -0.290, 0.780), v(0, 0, 1));
        b.pipe(0.034, 10, false, v(0.182, -0.290, 0.480), v(0.190, -0.205, 0.480), v(0.190, -0.160, 0.480));
        b.mat("alu", 0.3);
        b.casting(0.186, -0.120, 0.090, 0.085, 0.015, 0.420, 0.540);
        b.mat("brass", 0.1);
        b.rod(v(0.190, -0.080, 0.450), v(0.190, -0.060, 0.450), 0.012, 7, true);
        b.mat("screen", 0.1);
        b.rod(v(0.190, -0.120, 0.420), v(0.190, -0.120, 0.360), 0.036, 14, true);
        b.part("collector");
        b.mat("exhaust", 0.5);
        b.pipe(0.032, 11, true, v(0.188, -0.520, 0.250), v(0.188, -0.520, 0.930), v(0.180, -0.540, 1.060), v(0.176, -0.546, 1.225));
        b.plug(0.032, 11, v(0.188, -0.520, 0.250), v(0, 0, -1));
        // the scoop that leads air down the left side of the cylinders
        b.part("cowl");
        b.mat("alu_smooth", 0.5);
        double[][] side = {{-0.150, 0.150}, {-0.150, 0.960}, {-0.300, 0.960}, {-0.470, 0.860}, {-0.470, 0.150}};
        b.push();
        b.translate(-0.205, 0, 0);
        b.plate(side, v(0, 1, 0), v(0, 0, 1), 0.004);
        b.pop();
        b.box(-0.205, -0.154, 0.150, -0.120, -0.150, 0.960);
        b.box(-0.205, -0.474, 0.150, -0.090, -0.470, 0.860);
        b.mat("steel", 0.2);
        for (int i = 0; i < 5; i++) {
            b.box(-0.2085, -0.465, 0.185 + 0.165 * i, -0.2065, -0.155, 0.197 + 0.165 * i);
        }

        // timing case, magnetos, pumps and the starter at the back
        b.part("accessory_case");
        b.mat("alu", 0.4);
        b.casting(0, -0.050, 0.250, 0.300, 0.05, 0.930, 1.010);
        b.casting(0, -0.350, 0.150, 0.340, 0.04, 0.905, 0.965);
        b.part("magneto", 0);
        b.unit(-0.085, 0.020, 1.010, 1.150, 0.044, "black");
        b.part("magneto", 1);
        b.unit(0.085, 0.020, 1.010, 1.150, 0.044, "black");
        b.part("starter");
        b.unit(0, -0.085, 1.010, 1.225, 0.052, "steel");
        b.part("oil_pump");
        b.unit(-0.090, -0.130, 1.010, 1.090, 0.032, "brass");
        b.part("fuel_pump");
        b.mat("alu_smooth", 0.2);

        b.casting(0.090, -0.140, 0.070, 0.060, 0.012, 1.010, 1.090);
        b.part("piping");
        b.mat("hose", 0.2);
        b.pipe(0.0095, 6, false, v(-0.090, -0.130, 1.090), v(-0.090, -0.135, 1.125), v(-0.150, -0.110, 1.100), v(-0.165, -0.060, 0.900), v(-0.125, -0.040, 0.860));
        b.pipe(0.0085, 6, false, v(0.090, -0.140, 1.090), v(0.095, -0.145, 1.125), v(0.170, -0.120, 1.060), v(0.200, -0.110, 0.700), v(0.195, -0.115, 0.540));
        for (int s = -1; s <= 1; s += 2) {
            for (double z : new double[]{0.330, 0.800}) {
                b.part("mount");
                b.mat("steel", 0.2);
                b.rod(v(s * 0.115, -0.060, z), v(s * 0.172, -0.060, z), 0.020, 9, true);
                b.mat("rubber", 0.2);
                b.rod(v(s * 0.165, -0.060, z), v(s * 0.205, -0.060, z), 0.034, 12, true);
            }
        }
        b.part("piping");
        b.plate(-0.1195, 0.030, 0.50, 0.59, 0.050, -1);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** Junkers Jumo 205: a crankshaft at the top, one at the bottom, and gears between them that turn the propeller. */
    static Mesh[] diesel() {
        EngineBuilder r = EngineBuilder.onShaft("diesel_engine");
        r.part("gear");
        r.outputFlange(0.070, 0.10);

        EngineBuilder b = EngineBuilder.onShaft("diesel_engine");
        // gear case, spreading from the shaft up and down to both crankshafts
        b.part("gear");
        b.mat("engine_black", 0.6);
        b.loft(new double[][][]{
            EngineBuilder.pill(0, 0.095, 0, 0.095), EngineBuilder.pill(-0.10, 0.130, 0.10, 0.130), EngineBuilder.pill(-0.32, 0.165, 0.32, 0.165),
            EngineBuilder.pill(-0.480, 0.175, 0.480, 0.175), EngineBuilder.pill(-0.490, 0.178, 0.490, 0.178)},
            new double[]{0.075, 0.110, 0.170, 0.235, 0.360}, true, true);
        b.mat("alu", 0.5);
        b.loft(new double[][][]{EngineBuilder.pill(-0.490, 0.192, 0.490, 0.192), EngineBuilder.pill(-0.490, 0.192, 0.490, 0.192)}, new double[]{0.300, 0.318}, true, true);
        b.studs(EngineBuilder.pill(-0.490, 0.1855, 0.490, 0.1855), 40, 0.300, 0.0065, -0.008);
        // webs over the gears, a cover on each side of the shaft, and the maker's plate
        b.mat("engine_black", 0.4);
        for (int s = -1; s <= 1; s += 2) {
            for (int k = -1; k <= 1; k++) {
                b.rod(v(0.055 * k, s * 0.175, k == 0 ? 0.094 : 0.100), v(0.075 * k, s * 0.330, k == 0 ? 0.133 : 0.138), 0.010, 6, true);
                b.rod(v(0.075 * k, s * 0.330, k == 0 ? 0.133 : 0.138), v(0.085 * k, s * 0.405, k == 0 ? 0.150 : 0.158), 0.010, 6, true);
            }
            for (int k = -1; k <= 1; k += 2) {
                b.rod(v(0, s * 0.215, 0.104), v(0.120 * k, s * 0.215, 0.140), 0.009, 6, true);
                b.rod(v(0, s * 0.345, 0.137), v(0.140 * k, s * 0.345, 0.160), 0.009, 6, true);
            }
        }
        b.mat("brass", 0.1);
        b.push();
        b.aim(v(0, 0.280, 0.120), v(0, 0.229, -0.973), v(1, 0, 0));
        b.casting(0, 0, 0.094, 0.062, 0.008, -0.004, 0.012);
        b.pop();
        for (int s = -1; s <= 1; s += 2) {
            b.push();
            b.translate(0, s * 0.490, 0);
            b.mat("alu", 0.3);
            b.turned(24, 0.190, 0.060, 0.205, 0.100, 0.240, 0.100);
            b.bolts(0.205, 0.086, 8, 0.008, -0.010);
            b.pop();
        }

        // the block: one casting from crankcase to crankcase
        double[][] section = {{-0.120, -0.640}, {0.120, -0.640}, {0.182, -0.560}, {0.188, -0.440}, {0.150, -0.330}, {0.150, 0.330}, {0.188, 0.440},
            {0.182, 0.560}, {0.120, 0.640}, {-0.120, 0.640}, {-0.182, 0.560}, {-0.188, 0.440}, {-0.150, 0.330}, {-0.150, -0.330}, {-0.188, -0.440}, {-0.182, -0.560}};
        b.part("block");
        b.mat("engine_black", 0.8);
        b.loft(new double[][][]{section, section}, new double[]{0.360, 1.560}, true, true);
        b.mat("alu", 0.5);
        for (int s = -1; s <= 1; s += 2) {
            b.casting(0, s * 0.648, 0.200, 0.030, 0.012, 0.380, 1.540);
            for (int i = 0; i < 6; i++) {
                // a cover over each big end, held by a yoke
                double z = 0.480 + 0.196 * i;
                b.mat("alu", 0.4);
                b.casting(0, s * 0.665, 0.150, 0.014, 0.004, z - 0.075, z + 0.075);
                b.mat("steel", 0.2);
                for (int k = -1; k <= 1; k += 2) {
                    for (int e = -1; e <= 1; e += 2) {
                        b.rod(v(k * 0.062, s * 0.670, z + 0.062 * e), v(k * 0.062, s * 0.680, z + 0.062 * e), 0.007, 6, true);
                    }
                }
                b.mat("engine_black", 0.4);
                for (int side = -1; side <= 1; side += 2) {
                    b.rod(v(side * 0.186, s * 0.480, z), v(side * 0.180, s * 0.565, z), 0.010, 6, true);
                    b.rod(v(side * 0.180, s * 0.565, z), v(side * 0.122, s * 0.638, z), 0.010, 6, true);
                }
                b.mat("alu", 0.5);
            }
            for (int side = -1; side <= 1; side += 2) {
                b.box(Math.min(side * 0.184, side * 0.206), s * 0.462 - 0.010, 0.365, Math.max(side * 0.184, side * 0.206), s * 0.462 + 0.010, 1.555);
                for (int i = 0; i < 12; i++) {
                    b.mat("steel", 0.2);
                    b.rod(v(side * 0.197, s * 0.462 + 0.010, 0.410 + 0.100 * i), v(side * 0.197, s * 0.462 + 0.020, 0.410 + 0.100 * i), 0.0075, 6, true);
                }
                b.mat("alu", 0.5);
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            // lower half: air from the blower to the inlet slots
            b.part("blower");
            b.mat("alu", 0.6);
            b.casting(side * 0.205, -0.235, 0.115, 0.170, 0.035, 0.400, 1.640);
            for (int i = 0; i < 6; i++) {
                double z = 0.480 + 0.196 * i;
                b.part("blower");
                b.mat("alu_smooth", 0.3);
                b.box(Math.min(side * 0.150, side * 0.268), -0.326, z - 0.012, Math.max(side * 0.150, side * 0.268), -0.144, z + 0.012);
                // middle: injection pumps, two to a side for each cylinder, with their steel pipes
                b.part("injector", (side > 0 ? 6 : 0) + i);
                b.mat("steel", 0.2);
                b.casting(side * 0.185, -0.040, 0.075, 0.110, 0.012, z - 0.040, z + 0.040);
                b.mat("steel_light", 0.1);
                for (int k = -1; k <= 1; k += 2) {
                    b.rod(v(side * 0.190, 0.010, z + 0.020 * k), v(side * 0.190, 0.052, z + 0.020 * k), 0.012, 8, true);
                    b.pipe(0.0048, 5, false, v(side * 0.190, 0.050, z + 0.020 * k), v(side * 0.190, 0.092, z + 0.022 * k), v(side * 0.178, 0.108, z + 0.040 * k), v(side * 0.146, 0.098, z + 0.050 * k));
                }
                // upper half: exhaust stubs into a collector
                b.part("exhaust", (side > 0 ? 6 : 0) + i);
                b.mat("steel", 0.2);
                b.box(Math.min(side * 0.148, side * 0.160), 0.170, z - 0.062, Math.max(side * 0.148, side * 0.160), 0.300, z + 0.062);
                b.mat("exhaust", 0.4);
                b.pipe(0.036, 10, false, v(side * 0.150, 0.235, z), v(side * 0.200, 0.235, z), v(side * 0.232, 0.240, z + 0.050));
            }
            b.part("collector", side > 0 ? 1 : 0);
            b.mat("exhaust", 0.6);
            b.pipe(0.052, 12, true, v(side * 0.240, 0.240, 0.420), v(side * 0.240, 0.240, 1.700), v(side * 0.236, 0.225, 1.850), v(side * 0.232, 0.205, 2.040));
            b.plug(0.052, 12, v(side * 0.240, 0.240, 0.420), v(0, 0, -1));
            b.part("injector_rod");
            b.mat("steel", 0.2);
            b.rod(v(side * 0.165, -0.060, 0.400), v(side * 0.165, -0.060, 1.560), 0.018, 8, true);
            // cooling water
            b.part("cooling");
            b.mat("alu_smooth", 0.3);
            b.pipe(0.026, 9, false, v(side * 0.165, 0.375, 0.420), v(side * 0.185, 0.375, 0.440), v(side * 0.185, 0.375, 1.500), v(side * 0.150, 0.375, 1.640), v(side * 0.090, 0.330, 1.720));
            b.joint(v(side * 0.185, 0.375, 0.560), v(side * 0.185, 0.375, 0.680), 0.026);
            b.joint(v(side * 0.185, 0.375, 1.270), v(side * 0.185, 0.375, 1.390), 0.026);
        }

        // scavenge blower and the drives at the back
        b.part("blower");
        b.mat("alu", 0.6);
        b.casting(0, 0, 0.360, 1.080, 0.10, 1.560, 1.625);
        b.push();
        b.translate(0, -0.200, 0);
        b.turned(36, 1.625, 0.220, 1.640, 0.262, 1.670, 0.285, 1.770, 0.285, 1.800, 0.240, 1.830, 0.130, 1.850, 0.120);
        b.flange(1.712, 0.298, 0.014, 26);
        b.pop();
        b.mat("alu_smooth", 0.4);
        b.pipe(0.100, 14, false, v(0, -0.200, 1.840), v(0, -0.205, 1.930), v(0, -0.340, 1.945), v(0, -0.470, 1.945));
        b.mat("screen", 0.2);

        b.push();
        b.aim(v(0, -0.460, 1.945), v(0, -1, 0), v(1, 0, 0));
        b.turned(18, 0, 0.098, 0.090, 0.098, 0.100, 0.080);
        b.pop();
        b.part("starter");
        b.unit(-0.100, 0.240, 1.625, 1.800, 0.060, "black");
        b.part("fuel_pump");
        b.unit(0.100, 0.240, 1.625, 1.760, 0.055, "steel");
        b.part("starter");
        b.unit(0, 0.430, 1.625, 1.900, 0.075, "engine_black");
        b.part("oil_pump");
        b.unit(0, 0.115, 1.625, 1.720, 0.042, "brass");
        b.part("coolant_pump");
        b.unit(0.130, 0.500, 1.560, 1.680, 0.040, "alu_smooth");
        b.part("piping");
        b.mat("hose", 0.3);
        b.pipe(0.013, 6, false, v(0, 0.115, 1.720), v(0, 0.110, 1.780), v(-0.170, 0.080, 1.760), v(-0.260, 0.020, 1.600), v(-0.260, 0.000, 0.560), v(-0.200, -0.020, 0.500));
        b.pipe(0.013, 6, false, v(0.130, 0.500, 1.680), v(0.130, 0.500, 1.740), v(0.250, 0.450, 1.700), v(0.255, 0.400, 1.200), v(0.200, 0.400, 0.900));
        for (int side = -1; side <= 1; side += 2) {
            for (double z : new double[]{0.560, 1.380}) {
                b.part("mount");
                b.mat("steel", 0.3);
                b.casting(side * 0.245, -0.440, 0.110, 0.060, 0.010, z - 0.060, z + 0.060);
                b.rod(v(side * 0.275, -0.468, z), v(side * 0.275, -0.412, z), 0.018, 8, true);
            }
        }
        b.part("piping");
        b.plate(0.1545, 0.070, 0.62, 0.72, 0.055, 1);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** Outline of a Wankel's housing: the path of a three-cornered rotor's corners, moved out by the wall's thickness. */
    private static double[][] trochoid(double wall) {
        int n = 36;
        double radius = 0.082, throwOf = 0.0125;
        double[][] p = new double[n][];
        for (int i = 0; i < n; i++) {
            double t = 2 * Math.PI * i / n;
            double x = throwOf * Math.cos(3 * t) + radius * Math.cos(t), y = throwOf * Math.sin(3 * t) + radius * Math.sin(t);
            double dx = -3 * throwOf * Math.sin(3 * t) - radius * Math.sin(t), dy = 3 * throwOf * Math.cos(3 * t) + radius * Math.cos(t);
            double l = Math.hypot(dx, dy);
            // stood on end, as the engine is
            p[i] = new double[]{-(y - wall * dx / l), x + wall * dy / l};
        }
        return p;
    }

    /** Austro Engine AE50R: a sandwich of plates held together by a ring of long bolts. */
    static Mesh[] wankel() {
        EngineBuilder r = EngineBuilder.onShaft("wankel_engine");
        r.part("gear");
        r.outputFlange(0.045, 0.075);

        EngineBuilder b = EngineBuilder.onShaft("wankel_engine");
        // reduction gear
        b.part("gear");
        b.mat("alu", 0.3);
        b.turned(28, 0.055, 0.060, 0.062, 0.095, 0.075, 0.112, 0.120, 0.116, 0.150, 0.116);
        b.flange(0.128, 0.128, 0.012, 14);
        for (int i = 0; i < 10; i++) {
            b.around(36 * i);
            b.box(0.110, -0.003, 0.076, 0.122, 0.003, 0.128);
            b.pop();
        }
        b.loft(new double[][][]{EngineBuilder.oval(0, 0.105, 0.110, 2, 36), trochoid(0.030)}, new double[]{0.150, 0.185}, true, true);

        double[][] end = trochoid(0.034), middle = trochoid(0.026), rim = trochoid(0.024);
        b.part("housing", 0);
        b.mat("alu", 0.3);
        b.loft(new double[][][]{end, end}, new double[]{0.185, 0.222}, true, true);
        b.part("housing", 1);
        b.mat("alu_smooth", 0.3);
        b.loft(new double[][][]{middle, middle}, new double[]{0.222, 0.306}, false, false);
        b.part("housing", 2);
        b.mat("alu", 0.3);
        b.loft(new double[][][]{end, end}, new double[]{0.306, 0.350}, true, true);
        for (int i = 1; i < 36; i += 3) {
            b.part("housing", 2);
            b.mat("steel", 0.1);
            b.rod(v(rim[i][0], rim[i][1], 0.172), v(rim[i][0], rim[i][1], 0.185), 0.0065, 6, true);
            b.rod(v(rim[i][0], rim[i][1], 0.350), v(rim[i][0], rim[i][1], 0.362), 0.0065, 6, true);
            if (Math.abs(rim[i][0]) < 0.095) {
                b.part("housing", 1);
                b.mat("alu", 0.2);
                b.rod(v(rim[i][0] * 1.02, rim[i][1] * 1.02, 0.222), v(rim[i][0] * 1.02, rim[i][1] * 1.02, 0.306), 0.011, 7, false);
            }
        }
        // two plugs on the left where the flame starts, inlet and exhaust on the right
        for (int k = -1; k <= 1; k += 2) {
            b.part("plug", k > 0 ? 1 : 0);
            b.mat("steel", 0.1);
            b.rod(v(-0.090, 0.022 * k, 0.264), v(-0.122, 0.028 * k, 0.264), 0.0105, 6, true);
            b.mat("motor_red", 0.1);
            b.rod(v(-0.118, 0.027 * k, 0.264), v(-0.146, 0.032 * k, 0.264), 0.0095, 8, true);
            b.part("piping");
            b.mat("cable", 0.1);
            b.pipe(0.0042, 5, false, v(-0.145, 0.032 * k, 0.264), v(-0.164, 0.040 * k, 0.270), v(-0.160, 0.070 * k, 0.370), v(-0.095, 0.085, 0.440 + 0.012 * k));
        }
        b.part("carburetor");
        b.mat("alu_smooth", 0.2);
        b.pipe(0.021, 11, false, v(0.088, 0.040, 0.264), v(0.130, 0.052, 0.264), v(0.140, 0.075, 0.330), v(0.138, 0.080, 0.390));
        b.mat("alu", 0.2);
        b.push();
        b.translate(0.138, 0.080, 0);
        b.turned(14, 0.385, 0.028, 0.440, 0.028);
        b.mat("black", 0.2);
        b.turned(16, 0.440, 0.031, 0.455, 0.031, 0.530, 0.029, 0.540, 0.022);
        b.pop();
        b.part("exhaust");
        b.mat("steel", 0.2);
        b.casting(0.103, -0.045, 0.016, 0.062, 0.008, 0.234, 0.294);
        b.mat("exhaust", 0.3);
        b.pipe(0.019, 11, true, v(0.095, -0.045, 0.264), v(0.140, -0.050, 0.264), v(0.147, -0.090, 0.310), v(0.140, -0.130, 0.420), v(0.140, -0.138, 0.585));

        // alternator on the shaft at the back, coolant pump, oil pump
        b.part("starter");
        b.mat("alu", 0.3);
        b.turned(26, 0.350, 0.085, 0.362, 0.092, 0.372, 0.092);
        b.mat("black", 0.3);
        b.turned(26, 0.372, 0.086, 0.380, 0.092, 0.455, 0.092, 0.465, 0.080);
        b.mat("copper", 0.1);
        for (int i = 0; i < 12; i++) {
            b.around(30 * i);
            b.box(0.0915, -0.009, 0.392, 0.0935, 0.009, 0.444);
            b.pop();
        }
        b.mat("alu_smooth", 0.2);
        b.turned(18, 0.465, 0.050, 0.490, 0.046, 0.500, 0.034);
        b.part("coolant_pump");
        b.unit(-0.055, -0.120, 0.350, 0.440, 0.030, "alu_smooth");
        b.part("oil_pump");
        b.unit(0.045, -0.128, 0.350, 0.415, 0.024, "brass");
        b.part("piping");
        b.mat("rubber", 0.2);
        b.pipe(0.013, 8, false, v(-0.055, -0.120, 0.440), v(-0.055, -0.122, 0.480), v(-0.120, -0.110, 0.470), v(-0.135, -0.080, 0.360), v(-0.118, -0.066, 0.320), v(-0.080, -0.060, 0.300));
        b.pipe(0.013, 8, false, v(0, 0.112, 0.328), v(0, 0.146, 0.328), v(-0.030, 0.152, 0.400), v(-0.070, 0.130, 0.520), v(-0.080, 0.110, 0.580));
        b.mat("hose", 0.1);
        b.pipe(0.006, 6, false, v(0.045, -0.128, 0.415), v(0.045, -0.130, 0.445), v(0.095, -0.150, 0.430), v(0.100, -0.140, 0.200), v(0.070, -0.105, 0.150));
        b.part("controller");
        b.mat("electronics", 0.2);
        b.casting(-0.115, 0.095, 0.070, 0.055, 0.008, 0.430, 0.550);
        // rubber feet
        for (int s = -1; s <= 1; s += 2) {
            b.part("mount");
            b.mat("alu", 0.2);
            b.box(Math.min(s * 0.060, s * 0.150), -0.155, 0.196, Math.max(s * 0.060, s * 0.150), -0.140, 0.216);
            b.mat("rubber", 0.1);
            b.rod(v(s * 0.138, -0.168, 0.206), v(s * 0.138, -0.154, 0.206), 0.018, 10, true);
        }
        b.part("piping");
        b.plate(0.1305, 0.004, 0.375, 0.425, 0.026, 1);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** Pratt & Whitney R-4360: four stars of seven, each turned a little further, like the grains on a corn cob. */
    static Mesh[] wasp() {
        EngineBuilder r = EngineBuilder.onShaft("large_radial_engine");
        r.part("nose");
        r.outputFlange(0.095, 0.13);

        EngineBuilder b = EngineBuilder.onShaft("large_radial_engine");
        b.part("nose");
        b.mat("paint_grey", 0.6);
        b.turned(34, 0.100, 0.105, 0.112, 0.140, 0.180, 0.160, 0.290, 0.215, 0.360, 0.262, 0.440, 0.278, 0.600, 0.278);
        b.flange(0.430, 0.296, 0.018, 28);
        b.flange(0.590, 0.296, 0.018, 28);
        b.part("crankcase");
        b.mat("alu", 0.6);
        b.shell(40, 0.608, 0.262, 0.620, 0.285, 1.600, 0.285, 1.615, 0.260);
        // seven magnetos round the nose
        for (int i = 0; i < 7; i++) {
            b.around(90 + 360.0 / 7 * (i + 0.5));
            b.part("magneto", i);
            b.push();
            b.translate(0.262, 0, 0);
            b.mat("black", 0.2);
            b.turned(14, 0.180, 0.034, 0.192, 0.046, 0.300, 0.046, 0.318, 0.036);
            b.mat("alu_smooth", 0.2);
            b.turned(12, 0.318, 0.028, 0.345, 0.028);
            b.pop();
            b.pop();
        }
        int rows = 4;
        double twist = 360.0 / 28, pitch = 0.236, first = 0.760;
        for (int row = 0; row < rows; row++) {
            double z = first + pitch * row;
            for (int i = 0; i < 7; i++) {
                b.around(90 + 360.0 / 7 * i + twist * row);
                b.part("cylinder", 7 * row + i);
                b.push();
                b.aim(v(0, 0, z), v(1, 0, 0), v(0, 1, 0));
                b.mat("steel", 0.3);
                b.shell(10, 0.270, 0.108, 0.296, 0.108, 0.296, 0.080);
                b.mat("cylinder", 0.3);
                b.fins(0.300, 0.455, 4, 0.080, 0.097, 10);
                b.mat("alu", 0.3);
                b.fins(0.455, 0.655, 4, 0.088, 0.114, 10);
                b.turned(10, 0.652, 0.102, 0.684, 0.070);
                b.pop();
                for (int k = -1; k <= 1; k += 2) {
                    b.part("valves", 7 * row + i);
                    b.push();
                    b.translate(0.690, 0.012 * k, z + 0.070 * k);
                    b.rotateY(18 * k);
                    b.mat("alu", 0.3);
                    b.casting(0, 0, 0.080, 0.086, 0.018, -0.045, 0.045);
                    b.mat("black", 0.3);
                    b.box(0.040, -0.036, -0.038, 0.049, 0.036, 0.038);
                    b.pop();
                    b.mat("black", 0.2);
                    b.rod(v(0.280, 0.072 * k, z + 0.030 * k), v(0.665, 0.046 * k, z + 0.075 * k), 0.010, 4, false);
                }
                b.part("plug", 7 * row + i);
                b.mat("steel", 0.1);
                b.rod(v(0.600, -0.085, z - 0.030), v(0.612, -0.125, z - 0.038), 0.010, 6, true);
                b.part("piping");
                b.mat("harness", 0.2);
                b.pipe(0.0055, 3, false, v(0.612, -0.123, z - 0.038), v(0.600, -0.150, z - 0.040), v(0.420, -0.140, z - 0.050), v(0.310, -0.110, z - 0.085));
                // stiff sheet that presses the air through the fins
                b.mat("alu_smooth", 0.4);
                b.box(0.420, 0.108, z - 0.070, 0.650, 0.112, z + 0.080);
                b.pop();
            }
            b.part("piping");
            b.mat("harness", 0.3);
            b.torus(z - 0.100, 0.300, 0.012, 36, 6);
        }
        // between the columns: induction pipes outwards from the blower, exhaust stacks collecting four cylinders each
        for (int i = 0; i < 7; i++) {
            b.push();
            for (int row = 0; row < rows; row++) {
                double at = 90 + 360.0 / 7 * i + twist * row, z = first + pitch * row;
                double next = Math.toRadians(at + 25), here = Math.toRadians(at + 9);
                double c = Math.cos(next), s = Math.sin(next);
                b.part("exhaust", 4 * i + row);
                b.mat("exhaust", 0.4);
                b.pipe(0.029, 8, false, v(0.610 * Math.cos(here), 0.610 * Math.sin(here), z + 0.030), v(0.625 * Math.cos((next + here) / 2), 0.625 * Math.sin((next + here) / 2), z + 0.070),
                    v(0.590 * c, 0.590 * s, z + 0.120));
            }
            b.pop();
            double[][] stack = new double[6][], feed = new double[6][];
            for (int k = 0; k < 6; k++) {
                double along = Math.min(k, 4.4), at = Math.toRadians(90 + 360.0 / 7 * i + twist * along + 27), bt = at - Math.toRadians(3);
                stack[k] = v(0.575 * Math.cos(at), 0.575 * Math.sin(at), first + 0.060 + pitch * k + (k == 5 ? 0.12 : 0));
                feed[k] = v(0.400 * Math.cos(bt), 0.400 * Math.sin(bt), first - 0.080 + pitch * k + (k == 5 ? -0.02 : 0));
            }
            b.part("collector", i);
            b.mat("exhaust", 0.6);
            b.pipe(0.044, 10, true, stack);
            b.plug(0.044, 10, stack[0], sub(stack[0], stack[1]));
            b.part("intake", i);
            b.mat("black", 0.4);
            b.pipe(0.036, 8, false, feed);
            b.plug(0.036, 8, feed[0], sub(feed[0], feed[1]));
        }
        // blower, accessories, carburettor
        b.part("supercharger");
        b.mat("alu", 0.6);
        b.turned(38, 1.600, 0.260, 1.625, 0.360, 1.670, 0.432, 1.780, 0.440, 1.840, 0.400, 1.900, 0.330, 1.935, 0.315);
        b.flange(1.720, 0.456, 0.018, 34);
        b.mat("paint_grey", 0.6);
        b.turned(34, 1.935, 0.330, 1.955, 0.345, 2.170, 0.330, 2.200, 0.290);
        b.flange(1.930, 0.352, 0.018, 28);
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(22.5 + 45 * i);
            String[] looks = {"black", "alu_smooth", "steel", "black", "brass", "alu", "black", "alu_smooth"};
            b.part(new String[]{"oil_pump", "fuel_pump", "starter", "starter"}[i % 4], i / 4);
            b.unit(0.195 * Math.cos(a), 0.195 * Math.sin(a), 2.195, 2.330 + 0.045 * (i * 5 % 4), 0.056, looks[i]);
        }
        b.part("starter");
        b.unit(0, 0, 2.195, 2.590, 0.080, "black");
        b.part("carburetor");
        b.mat("alu_smooth", 0.4);
        b.casting(0, 0.420, 0.230, 0.190, 0.04, 1.960, 2.130);
        b.casting(0, 0.565, 0.300, 0.130, 0.03, 1.910, 2.240);
        b.casting(0, 0.650, 0.330, 0.050, 0.012, 1.890, 2.260);
        b.mat("bore", 0.2);
        b.box(-0.145, 0.675, 1.910, 0.145, 0.678, 2.240);
        b.part("piping");
        b.mat("hose", 0.3);
        b.pipe(0.015, 7, false, v(0.180, 0.075, 2.440), v(0.240, 0.140, 2.460), v(0.330, 0.260, 2.300), v(0.290, 0.480, 2.200), v(0.150, 0.560, 2.200));
        b.pipe(0.015, 7, false, v(-0.180, -0.075, 2.440), v(-0.260, -0.120, 2.460), v(-0.390, -0.180, 2.250), v(-0.410, -0.200, 1.900));
        b.part("mount");
        b.mat("primer", 0.4);
        b.torus(2.060, 0.500, 0.020, 40, 8);
        for (int i = 0; i < 7; i++) {
            b.around(90 + 360.0 / 7 * (i + 0.5));
            b.rod(v(0.440, 0, 1.760), v(0.500, 0, 2.060), 0.016, 7, false);
            b.rod(v(0.335, 0, 2.060), v(0.500, 0, 2.060), 0.012, 7, false);
            b.pop();
        }
        return new Mesh[]{b.mesh, r.mesh};
    }
}
