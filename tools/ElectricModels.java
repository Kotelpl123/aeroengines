/** What runs on current: the motor, the ion thruster and the battery. Sizes in metres. */
class ElectricModels extends Kit {
    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** Pipistrel E-811: a motor as flat as a pancake, and the box that feeds it three-phase current. {body, turning parts} */
    static Mesh[] motor() {
        EngineBuilder r = EngineBuilder.onShaft("electric_engine");
        r.part("rotor");
        r.outputFlange(0.062, 0.050);

        EngineBuilder b = EngineBuilder.onShaft("electric_engine");
        b.part("housing");
        b.mat("anodized", 0.3);
        b.turned(40, 0.046, 0.070, 0.050, 0.108, 0.058, 0.122, 0.064, 0.126, 0.124, 0.126, 0.130, 0.122, 0.137, 0.100);
        for (int i = 0; i < 40; i++) {
            b.around(9 * i);
            b.box(0.120, -0.0024, 0.062, 0.134, 0.0024, 0.127);
            b.pop();
        }
        b.mat("alu_smooth", 0.2);
        b.shell(40, 0.088, 0.125, 0.088, 0.1345, 0.100, 0.1345, 0.100, 0.125);
        b.bolts(0.137, 0.088, 10, 0.005, 0.006);
        // bracket between the motor and the controller
        b.part("mount");
        b.mat("alu", 0.2);
        b.turned(30, 0.137, 0.066, 0.142, 0.072, 0.156, 0.072);
        b.casting(0, 0, 0.270, 0.270, 0.050, 0.156, 0.166);
        for (int i = 0; i < 4; i++) {
            b.around(45 + 90 * i);
            b.mat("steel", 0.1);
            b.rod(v(0.150, 0, 0.166), v(0.150, 0, 0.176), 0.008, 6, true);
            b.pop();
        }
        // controller: a cast box with cooling fins and a lid full of screws
        b.part("controller");
        b.mat("electronics", 0.4);
        b.casting(0, 0.012, 0.245, 0.120, 0.012, 0.182, 0.412);
        b.mat("black", 0.3);
        for (int i = 0; i < 12; i++) {
            b.box(-0.108 + 0.0185 * i, 0.070, 0.192, -0.100 + 0.0185 * i, 0.086, 0.402);
        }
        b.mat("alu", 0.2);
        b.casting(0, -0.050, 0.236, 0.010, 0.004, 0.188, 0.406);
        for (int i = 0; i < 6; i++) {
            for (int s = -1; s <= 1; s += 2) {
                b.mat("steel", 0.1);
                b.rod(v(s * 0.108, -0.055, 0.202 + 0.038 * i), v(s * 0.108, -0.060, 0.202 + 0.038 * i), 0.0045, 6, true);
            }
        }
        // three phases to the motor, two cables from the battery
        for (int i = -1; i <= 1; i++) {
            b.part("piping");
            b.mat("black", 0.1);
            b.rod(v(0.032 * i, -0.028, 0.183), v(0.032 * i, -0.028, 0.172), 0.0125, 9, true);
            b.mat("cable", 0.2);
            b.pipe(0.0085, 8, false, v(0.032 * i, -0.028, 0.175), v(0.032 * i, -0.095, 0.172), v(0.036 * i, -0.148, 0.150), v(0.036 * i, -0.148, 0.110), v(0.034 * i, -0.122, 0.094));
        }
        for (int s = -1; s <= 1; s += 2) {
            b.mat("black", 0.1);
            b.rod(v(s * 0.070, -0.010, 0.410), v(s * 0.070, -0.010, 0.424), 0.016, 10, true);
            b.mat("cable", 0.2);
            b.pipe(0.011, 9, true, v(s * 0.070, -0.010, 0.420), v(s * 0.070, -0.070, 0.420), v(s * 0.070, -0.165, 0.400));
        }
        b.mat("black", 0.1);
        b.rod(v(0, 0.030, 0.410), v(0, 0.030, 0.422), 0.013, 10, true);
        // coolant goes through the box and round the motor
        b.mat("motor_blue", 0.2);
        b.pipe(0.0095, 8, false, v(-0.118, 0.040, 0.230), v(-0.142, 0.044, 0.225), v(-0.146, 0.052, 0.170), v(-0.138, 0.055, 0.110), v(-0.112, 0.048, 0.096));
        b.mat("motor_red", 0.2);
        b.pipe(0.0095, 8, false, v(0.118, 0.040, 0.230), v(0.142, 0.044, 0.225), v(0.146, 0.052, 0.170), v(0.138, 0.055, 0.110), v(0.112, 0.048, 0.096));
        b.mat("rubber", 0.2);
        for (int s = -1; s <= 1; s += 2) {
            b.pipe(0.0095, 8, true, v(s * 0.118, 0.040, 0.370), v(s * 0.143, 0.040, 0.372), v(s * 0.143, 0.010, 0.400), v(s * 0.140, -0.050, 0.418));
        }
        b.plate(0.1235, -0.015, 0.270, 0.330, 0.034, 1);
        return new Mesh[]{b.mesh, r.mesh};
    }

    /** The X3: three ring-shaped channels of boron nitride one inside the other, with magnets between them. */
    static Mesh thruster() {
        EngineBuilder b = EngineBuilder.onAxis();
        b.part("mount");
        b.mat("alu", 0.5);
        b.turned(24, 0, 0.140, 0.014, 0.140, 0.020, 0.120);
        b.bolts(0.014, 0.128, 12, 0.006, 0.008);
        for (int i = 0; i < 6; i++) {
            b.around(60 * i);
            b.mat("steel_light", 0.2);
            b.rod(v(0.105, 0, 0.018), v(0.270, 0, 0.165), 0.011, 8, false);
            b.pop();
        }
        b.part("body");
        b.mat("steel_light", 0.6);
        b.shell(44, 0.150, 0.0, 0.150, 0.300, 0.160, 0.390, 0.175, 0.405, 0.325, 0.405, 0.3352, 0.398);
        b.mat("steel", 0.3);
        b.shell(44, 0.215, 0.404, 0.215, 0.415, 0.232, 0.415, 0.232, 0.404);
        for (int i = 0; i < 12; i++) {
            b.around(30 * i + 15);
            b.part("coil", i);
            b.mat("copper", 0.1);
            b.rod(v(0.404, 0, 0.274), v(0.412, 0, 0.274), 0.028, 12, true);
            b.pop();
        }
        // the face, looking back: dark channels between white ceramic walls
        double z = 0.3352;
        b.part("body");
        b.mat("steel", 0.5);
        for (double[] ring : new double[][]{{0.398, 0.386}, {0.304, 0.276}, {0.194, 0.166}, {0.084, 0.0}}) {
            b.shell(44, z, ring[0], z, ring[1]);
        }
        int channel = 0;
        for (double[] ch : new double[][]{{0.386, 0.304}, {0.276, 0.194}, {0.166, 0.084}}) {
            b.part("channel", channel++);
            double w = 0.013;
            b.mat("ceramic", 0.3);
            b.shell(44, z, ch[0], 0.350, ch[0], 0.350, ch[0] - w, 0.270, ch[0] - w);
            b.shell(44, 0.270, ch[1] + w, 0.350, ch[1] + w, 0.350, ch[1], z, ch[1]);
            b.mat("copper", 0.3);
            b.shell(44, 0.272, ch[0] - w, 0.272, ch[1] + w);
            b.mat("bore", 0.2);
            for (int i = 0; i < 24; i++) {
                b.around(15 * i);
                double mid = (ch[0] + ch[1]) / 2;
                b.box(mid - 0.004, -0.004, 0.271, mid + 0.004, 0.004, 0.2735);
                b.pop();
            }
        }
        b.part("body");
        b.bolts(z, 0.290, 16, 0.005, 0.005);
        b.bolts(z, 0.180, 12, 0.005, 0.005);
        // the cathode in the middle gives back the electrons
        b.part("cathode");
        b.mat("ceramic", 0.1);
        b.turned(16, z, 0.030, 0.350, 0.026, 0.358, 0.020);
        b.mat("cable", 0.1);
        b.rod(v(0, 0, 0.356), v(0, 0, 0.3595), 0.007, 8, true);
        // xenon lines and cables on the back
        for (int i = 0; i < 3; i++) {
            b.part("piping");
            b.around(20 + 120 * i);
            b.mat("steel_light", 0.1);
            b.pipe(0.006, 6, false, v(0.060, 0, 0.020), v(0.060, 0, 0.080), v(0.200, 0, 0.100), v(0.330, 0, 0.125), v(0.340, 0, 0.158));
            b.mat("steel", 0.1);
            b.rod(v(0.185, 0, 0.098), v(0.215, 0, 0.102), 0.014, 8, true);
            b.pop();
            b.around(75 + 120 * i);
            b.mat("cable", 0.1);
            b.pipe(0.009, 7, false, v(0.070, 0, 0.020), v(0.070, 0, 0.070), v(0.180, 0, 0.110), v(0.240, 0, 0.155));
            b.mat("harness", 0.1);
            b.pipe(0.007, 6, false, v(0.075, 0.03, 0.020), v(0.075, 0.03, 0.065), v(0.200, 0.05, 0.090), v(0.310, 0.05, 0.158));
            b.pop();
        }
        b.part("controller");
        b.mat("electronics", 0.3);
        b.casting(0, -0.250, 0.150, 0.080, 0.010, 0.088, 0.152);
        b.part("piping");
        b.plate(0.0755, -0.268, 0.100, 0.142, 0.026, 1);
        return b.mesh;
    }

    /** The battery box; its bottom stands on the floor of the block. */
    static Mesh battery() {
        EngineBuilder b = new EngineBuilder();
        b.translate(0.5, 0, 0);
        b.mat("white", 0.6);
        b.casting(0, 0.335, 0.720, 0.590, 0.035, 0.030, 0.970);
        // lid with its screws, belts that hold it down
        b.mat("alu_smooth", 0.4);
        b.casting(0, 0.636, 0.735, 0.030, 0.012, 0.022, 0.978);
        b.casting(0, 0.026, 0.735, 0.052, 0.015, 0.022, 0.978);
        for (int i = 0; i < 8; i++) {
            for (int s = -1; s <= 1; s += 2) {
                b.mat("steel", 0.1);
                b.rod(v(s * 0.340, 0.650, 0.080 + 0.120 * i), v(s * 0.340, 0.657, 0.080 + 0.120 * i), 0.008, 6, true);
            }
        }
        b.mat("black", 0.3);
        for (double z : new double[]{0.260, 0.740}) {
            b.box(-0.372, 0.040, z - 0.022, 0.372, 0.660, z + 0.022);
            b.mat("steel", 0.1);
            b.box(-0.045, 0.659, z - 0.030, 0.045, 0.672, z + 0.030);
            b.mat("black", 0.3);
        }
        // grooves for the cooling air between the cells
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 9; i++) {
                b.mat("dark", 0.2);
                double z = 0.320 + 0.045 * i;
                b.box(Math.min(s * 0.358, s * 0.3625), 0.150, z - 0.010, Math.max(s * 0.358, s * 0.3625), 0.530, z + 0.010);
            }
        }
        // front: two orange plugs, a service switch, lights and a label
        b.mat("electronics", 0.3);
        b.casting(0, 0.430, 0.560, 0.200, 0.020, 0.012, 0.032);
        for (int s = -1; s <= 1; s += 2) {
            b.mat("black", 0.1);
            b.rod(v(s * 0.190, 0.430, 0.014), v(s * 0.190, 0.430, 0.000), 0.052, 16, true);
            b.mat("cable", 0.2);
            b.rod(v(s * 0.190, 0.430, 0.006), v(s * 0.190, 0.430, -0.012), 0.038, 16, true);
        }
        b.mat("motor_red", 0.1);
        b.rod(v(0, 0.455, 0.013), v(0, 0.455, -0.006), 0.030, 14, true);
        b.box(-0.006, 0.425, -0.014, 0.006, 0.485, -0.004);
        b.mat("yellow", 0.2);
        b.box(-0.300, 0.150, 0.026, 0.300, 0.190, 0.031);
        b.mat("black", 0.2);
        for (int i = 0; i < 8; i++) {
            b.box(-0.285 + 0.075 * i, 0.150, 0.0245, -0.250 + 0.075 * i, 0.190, 0.0305);
        }
        b.mat("data_plate", 0.1);
        b.box(-0.080, 0.215, 0.026, 0.080, 0.290, 0.031, "data_plate", true);
        // handles at both ends
        for (int s = -1; s <= 1; s += 2) {
            double z = s < 0 ? 0.030 : 0.970;
            b.mat("steel", 0.2);
            b.pipe(0.011, 7, false, v(-0.110, 0.575, z), v(-0.110, 0.575, z + 0.028 * s), v(0.110, 0.575, z + 0.028 * s), v(0.110, 0.575, z));
        }
        return b.mesh;
    }
}
