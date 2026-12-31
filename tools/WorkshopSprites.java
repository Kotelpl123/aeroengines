import java.io.IOException;
import java.nio.file.Path;

/** Pictures of what the assembly table needs: bolts, tools, other materials and upgrades. */
class WorkshopSprites extends Kit {
    static void all(Path dir) throws IOException {
        ItemSprites.sprite(dir, "engine_screw", big(Fasteners.screw(), 0.115, 0.30, 0.036), -40, 24);
        ItemSprites.sprite(dir, "engine_bolt", big(Fasteners.bolt(), 0.115, 0.34, 0.046), -40, 24);
        ItemSprites.sprite(dir, "engine_stud", big(Fasteners.stud(), 0.110, 0.40, 0.040), -40, 24);
        ItemSprites.sprite(dir, "gasket", gasket(), 25, 38);
        ItemSprites.sprite(dir, "piston_ring", rings(), 25, 30);
        ItemSprites.sprite(dir, "screwdriver", screwdriver(), 0, 12);
        ItemSprites.sprite(dir, "engine_spanner", spanner(), 0, 12);
        ItemSprites.sprite(dir, "impact_driver", driver(), 18, 14);
        ItemSprites.sprite(dir, "oil_can", oilCan(), 20, 18);
        for (String[] m : new String[][]{{"aluminium", "alu_smooth"}, {"titanium", "titanium"}, {"nickel_alloy", "inconel"}, {"magnesium", "magnesium"}}) {
            ItemSprites.sprite(dir, m[0] + "_ingot", ingot(m[1]), -38, 30);
            ItemSprites.sprite(dir, m[0] + "_sheet", sheet(m[1]), 32, 38);
        }
        ItemSprites.sprite(dir, "carbon_sheet", sheet("composite"), 32, 38);
        ItemSprites.sprite(dir, "ceramic_sheet", sheet("ceramic"), 32, 38);
        ItemSprites.sprite(dir, "turbocharger", turbo(), 28, 18);
        ItemSprites.sprite(dir, "intercooler", intercooler(), 28, 20);
        ItemSprites.sprite(dir, "water_injection", water(), 28, 20);
        ItemSprites.sprite(dir, "racing_camshaft", camshaft(), -66, 16);
        ItemSprites.sprite(dir, "oil_cooler", oilCooler(), 28, 20);
        ItemSprites.sprite(dir, "electronic_ignition", ignition(), 30, 26);
        ItemSprites.sprite(dir, "digital_control", control(), 30, 30);
        ItemSprites.sprite(dir, "blade_cooling", cooledBlade(), 22, 12);
        ItemSprites.sprite(dir, "chevron_nozzle", chevrons(), 40, 16);
        ItemSprites.sprite(dir, "nozzle_extension", extension(), -28, -14);
        ItemSprites.sprite(dir, "turbopump_boost", impeller(), 150, 18);
        ItemSprites.sprite(dir, "power_inverter", inverter(), 30, 26);
        ItemSprites.sprite(dir, "vibration_damper", damper(), 28, 16);
        ItemSprites.sprite(dir, "air_filter", filter(), 25, 28);
        ItemSprites.sprite(dir, "exhaust_wrap", tape(), 28, 32);
        ItemSprites.sprite(dir, "oil_canister", canister("yellow", "motor_red", false), 32, 18);
        ItemSprites.sprite(dir, "empty_canister", canister("alu", "steel", false), 32, 18);
        ItemSprites.sprite(dir, "used_oil_canister", canister("engine_black", "steel", true), 32, 18);
        ItemSprites.sprite(dir, "fire_extinguisher", extinguisher(), 24, 14);
        ItemSprites.sprite(dir, "lightening_kit", lightening(), 25, 30);
        linkages(dir);
    }

    static void linkages(Path dir) throws IOException {
        ItemSprites.sprite(dir, "shift_rod", LinkageModels.rodPicture(), 0, 0);
        ItemSprites.sprite(dir, "shift_cable", LinkageModels.cablePicture(), 20, 52);
    }

    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    private static EngineBuilder upright() {
        EngineBuilder b = new EngineBuilder();
        b.rotateX(-90);
        return b;
    }

    /** The head of a fastener as it is on the engines, with the shank that cannot be seen there. */
    private static Mesh big(Mesh head, double radius, double length, double shank) {
        EngineBuilder b = upright();
        b.mat("steel", 0.1);
        b.fins(-length, -0.35 * length, 9, shank * 0.82, shank, 12);
        b.turned(12, -0.35 * length, shank, 0.002, shank);
        double top = -1e9;
        for (var e : head.faces.entrySet()) {
            for (int[][] f : e.getValue()) {
                for (int[] c : f) {
                    top = Math.max(top, head.pos.get(c[0] - 1)[2]);
                }
            }
        }
        for (var e : head.faces.entrySet()) {
            for (int[][] f : e.getValue()) {
                double[][] p = new double[f.length][], t = new double[f.length][], n = new double[f.length][];
                boolean above = false;
                for (int i = 0; i < f.length; i++) {
                    double[] q = head.pos.get(f[i][0] - 1), m = head.nrm.get(f[i][2] - 1);
                    above |= q[2] > 0;
                    // upright: local z is up, so x, y, z become x, z, -y
                    double x = q[0] * radius, y = q[1] * radius, z = Math.max(0, q[2]) * radius;
                    p[i] = v(x, z, -y);
                    t[i] = head.uv.get(f[i][1] - 1);
                    n[i] = v(m[0], m[2], -m[1]);
                }
                if (above) {
                    b.mesh.add(e.getKey(), p, t, n);
                }
            }
        }
        return b.mesh;
    }

    private static Mesh gasket() {
        EngineBuilder b = upright();
        b.mat("copper", 0.2);
        b.shell(34, 0, 0.115, 0, 0.215, 0.012, 0.215, 0.012, 0.115, 0, 0.115);
        b.mat("bore", 0.1);
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * i / 3;
            b.rod(v(0.185 * Math.cos(a), 0.185 * Math.sin(a), 0.011), v(0.185 * Math.cos(a), 0.185 * Math.sin(a), 0.0135), 0.017, 10, true);
        }
        b.mat("motor_red", 0.1);
        b.shell(34, 0.0121, 0.126, 0.0135, 0.126, 0.0135, 0.142, 0.0121, 0.142);
        return b.mesh;
    }

    private static Mesh rings() {
        EngineBuilder b = upright();
        for (int i = 0; i < 3; i++) {
            b.mat(i == 1 ? "steel" : "steel_light", 0.2);
            b.shell(34, 0.085 * i, 0.165, 0.085 * i, 0.195, 0.085 * i + 0.030, 0.195, 0.085 * i + 0.030, 0.165, 0.085 * i, 0.165);
        }
        return b.mesh;
    }

    private static Mesh screwdriver() {
        EngineBuilder b = new EngineBuilder();
        b.rotateZ(45);
        b.rotateY(90);
        b.mat("motor_red", 0.1);
        b.turned(16, -0.32, 0.030, -0.305, 0.046, -0.24, 0.050, -0.10, 0.044, -0.075, 0.030);
        b.mat("black", 0.1);
        for (int i = 0; i < 6; i++) {
            b.around(60 * i);
            b.box(0.040, -0.009, -0.29, 0.054, 0.009, -0.12);
            b.pop();
        }
        b.mat("steel_light", 0.1);
        b.turned(12, -0.075, 0.018, 0.23, 0.018, 0.24, 0.020);
        b.loft(new double[][][]{{{-0.020, -0.012}, {0.020, -0.012}, {0.020, 0.012}, {-0.020, 0.012}}, {{-0.030, -0.004}, {0.030, -0.004}, {0.030, 0.004}, {-0.030, 0.004}}}, new double[]{0.235, 0.30}, true, true);
        return b.mesh;
    }

    private static Mesh spanner() {
        EngineBuilder b = new EngineBuilder();
        b.rotateZ(45);
        b.mat("steel_light", 0.2);
        b.box(-0.21, -0.026, -0.012, 0.19, 0.026, 0.012);
        b.mat("steel", 0.2);
        // the ring at one end, the open jaw at the other
        b.push();
        b.translate(-0.25, 0, 0);
        b.shell(22, -0.022, 0.034, -0.022, 0.066, 0.022, 0.066, 0.022, 0.034, -0.022, 0.034);
        b.pop();
        double[][] jaw = {{0.17, -0.040}, {0.21, -0.078}, {0.28, -0.082}, {0.325, -0.052}, {0.325, -0.036}, {0.245, -0.036}, {0.235, 0.0}, {0.245, 0.036}, {0.325, 0.036}, {0.325, 0.052}, {0.28, 0.082}, {0.21, 0.078}, {0.17, 0.040}};
        b.loft(new double[][][]{jaw, jaw}, new double[]{-0.020, 0.020}, true, true);
        return b.mesh;
    }

    /** A pneumatic screwdriver with a grip like a pistol's. */
    private static Mesh driver() {
        EngineBuilder b = new EngineBuilder();
        b.push();
        b.rotateY(90);
        b.mat("yellow", 0.2);
        b.turned(18, -0.17, 0.055, -0.155, 0.072, 0.02, 0.072, 0.035, 0.066);
        b.mat("steel", 0.2);
        b.turned(18, 0.035, 0.064, 0.11, 0.050, 0.12, 0.030);
        b.mat("steel_light", 0.1);
        b.turned(6, 0.12, 0.030, 0.19, 0.030);
        b.turned(4, 0.19, 0.016, 0.27, 0.016);
        b.pop();
        b.mat("black", 0.2);
        b.box(-0.155, -0.235, -0.036, -0.075, -0.05, 0.036);
        b.mat("motor_red", 0.1);
        b.box(-0.076, -0.125, -0.014, -0.050, -0.070, 0.014);
        b.mat("brass", 0.1);
        b.rod(v(-0.115, -0.235, 0), v(-0.115, -0.275, 0), 0.020, 10, true);
        return b.mesh;
    }

    /** Twenty litres, with a handle over the top, a pressed cross in its side and a cap. */
    private static Mesh canister(String paint, String cap, boolean dirty) {
        EngineBuilder b = new EngineBuilder();
        b.mat(paint, 0.3);
        b.box(-0.165, -0.27, -0.085, 0.165, 0.17, 0.085);
        b.box(-0.145, 0.17, -0.070, 0.145, 0.195, 0.070);
        for (int s : new int[]{-1, 1}) {
            // ribs, on both wide sides
            b.beam(v(-0.115, -0.21, 0), v(0.115, 0.11, 0), 0.022, s > 0 ? 0.080 : -0.093, s > 0 ? 0.093 : -0.080, 0);
            b.beam(v(-0.115, 0.11, 0), v(0.115, -0.21, 0), 0.022, s > 0 ? 0.080 : -0.093, s > 0 ? 0.093 : -0.080, 0);
            b.box(s * 0.150 - 0.018, -0.275, -0.092, s * 0.150 + 0.018, 0.175, 0.092);
        }
        b.mat(cap, 0.1);
        b.push();
        b.translate(0.095, 0.195, 0);
        b.rotateX(-90);
        b.turned(16, 0, 0.042, 0.035, 0.042, 0.045, 0.034);
        b.pop();
        b.mat("black", 0.1);
        b.pipe(0.015, 8, false, v(-0.125, 0.185, 0), v(-0.125, 0.265, 0), v(0.030, 0.265, 0), v(0.030, 0.185, 0));
        if (dirty) {
            b.mat("bore", 0.1);
            b.box(0.070, -0.10, 0.0935, 0.095, 0.17, 0.0955);
            b.box(0.105, -0.02, 0.0935, 0.122, 0.17, 0.0955);
            b.box(0.166, -0.16, -0.020, 0.1695, 0.17, 0.012);
        }
        return b.mesh;
    }

    private static Mesh extinguisher() {
        EngineBuilder b = upright();
        b.mat("enamel_red", 0.3);
        b.turned(26, -0.30, 0.100, -0.285, 0.112, 0.10, 0.112, 0.15, 0.092, 0.18, 0.045);
        b.mat("black", 0.1);
        b.shell(26, -0.315, 0.104, -0.315, 0.116, -0.270, 0.116, -0.270, 0.111);
        b.mat("white", 0.1);
        b.shell(26, -0.12, 0.1125, -0.12, 0.1135, 0.03, 0.1135, 0.03, 0.1125);
        b.mat("brass", 0.1);
        b.turned(12, 0.18, 0.034, 0.225, 0.034);
        b.mat("steel", 0.1);
        b.box(-0.030, -0.020, 0.215, 0.135, 0.020, 0.232);
        b.push();
        b.rotateY(-14);
        b.box(-0.050, -0.018, 0.255, 0.115, 0.018, 0.272);
        b.pop();
        b.mat("black", 0.1);
        b.pipe(0.016, 9, false, v(-0.03, 0, 0.205), v(-0.155, 0, 0.19), v(-0.155, 0, -0.10));
        b.turned(4, 0, 0.001, 0.001, 0.001);
        b.push();
        b.translate(-0.155, 0, 0);
        b.turned(12, -0.20, 0.034, -0.10, 0.018);
        b.pop();
        return b.mesh;
    }

    private static Mesh oilCan() {
        EngineBuilder b = upright();
        b.mat("motor_red", 0.2);
        b.turned(24, 0, 0.125, 0.015, 0.135, 0.12, 0.130, 0.20, 0.060, 0.215, 0.040);
        b.mat("brass", 0.1);
        b.turned(14, 0.215, 0.046, 0.245, 0.046);
        b.mat("steel_light", 0.1);
        b.pipe(0.013, 8, true, v(0, 0, 0.24), v(0.03, 0, 0.30), v(0.22, 0, 0.42));
        b.mat("black", 0.1);
        b.pipe(0.016, 8, false, v(-0.05, 0, 0.19), v(-0.17, 0, 0.20), v(-0.17, 0, 0.06), v(-0.12, 0, 0.05));
        return b.mesh;
    }

    private static Mesh ingot(String metal) {
        EngineBuilder b = upright();
        b.mat(metal, 0.4);
        double[][] foot = {{-0.21, -0.10}, {0.21, -0.10}, {0.21, 0.10}, {-0.21, 0.10}}, top = {{-0.17, -0.062}, {0.17, -0.062}, {0.17, 0.062}, {-0.17, 0.062}};
        b.loft(new double[][][]{foot, top}, new double[]{0, 0.115}, true, true);
        return b.mesh;
    }

    private static Mesh sheet(String metal) {
        EngineBuilder b = upright();
        b.mat(metal, 0.6);
        double[][] plate = {{-0.20, -0.17}, {0.20, -0.17}, {0.20, 0.17}, {-0.20, 0.17}};
        b.loft(new double[][][]{plate, plate}, new double[]{0, 0.022}, true, true);
        return b.mesh;
    }

    private static void snail(EngineBuilder b, String body, double z0, double z1, double side) {
        b.mat(body, 0.2);
        b.turned(24, z0, 0.120, z0 + 0.02, 0.150, z1 - 0.02, 0.150, z1, 0.120);
        b.rod(v(side * 0.105, 0, (z0 + z1) / 2), v(side * 0.105, 0.200, (z0 + z1) / 2), 0.044, 14, true);
        b.mat("bore", 0.1);
        b.rod(v(side * 0.105, 0.200, (z0 + z1) / 2), v(side * 0.105, 0.2015, (z0 + z1) / 2), 0.032, 12, true);
    }

    private static Mesh turbo() {
        EngineBuilder b = new EngineBuilder();
        b.rotateY(-50);
        snail(b, "alu_smooth", -0.17, -0.05, 1);
        snail(b, "burnt", 0.05, 0.17, -1);
        b.mat("steel", 0.1);
        b.turned(18, -0.05, 0.075, 0.05, 0.075);
        b.mat("steel_light", 0.1);
        b.shell(22, -0.17, 0.085, -0.215, 0.085, -0.215, 0.070, -0.17, 0.070);
        b.blades(9, 0, 0.018, 0.068, -0.185, 0.03, 30, 50, 0.010, 1);
        b.mat("steel", 0.1);
        b.turned(10, -0.205, 0.004, -0.19, 0.020, -0.165, 0.020);
        return b.mesh;
    }

    private static Mesh intercooler() {
        EngineBuilder b = new EngineBuilder();
        b.mat("alu_smooth", 0.3);
        b.box(-0.165, -0.10, -0.045, 0.165, -0.085, 0.045);
        b.box(-0.165, 0.085, -0.045, 0.165, 0.10, 0.045);
        for (int i = 0; i < 7; i++) {
            b.mat(i % 2 == 0 ? "alu" : "alu_smooth", 0.2);
            b.box(-0.165, -0.080 + 0.024 * i, i % 2 == 0 ? -0.040 : -0.030, 0.165, -0.064 + 0.024 * i, i % 2 == 0 ? 0.040 : 0.030);
        }
        b.mat("bore", 0.2);
        b.box(-0.165, -0.085, -0.018, 0.165, 0.085, 0.018);
        for (int s = -1; s <= 1; s += 2) {
            b.mat("alu_smooth", 0.2);
            b.box(Math.min(s * 0.165, s * 0.215), -0.10, -0.05, Math.max(s * 0.165, s * 0.215), 0.10, 0.05);
            b.mat("motor_blue", 0.1);
            b.rod(v(s * 0.19, 0.10, 0), v(s * 0.19, 0.165, 0), 0.036, 14, true);
        }
        return b.mesh;
    }

    private static Mesh water() {
        EngineBuilder b = upright();
        b.mat("motor_blue", 0.2);
        b.turned(22, 0, 0.09, 0.015, 0.105, 0.21, 0.105, 0.235, 0.080, 0.245, 0.040);
        b.mat("steel", 0.1);
        b.turned(14, 0.245, 0.034, 0.275, 0.034);
        b.shell(22, 0.05, 0.105, 0.05, 0.112, 0.065, 0.112, 0.065, 0.105);
        b.shell(22, 0.16, 0.105, 0.16, 0.112, 0.175, 0.112, 0.175, 0.105);
        b.mat("copper", 0.1);
        b.pipe(0.013, 8, true, v(0, 0, 0.27), v(0, 0, 0.32), v(0.17, 0, 0.32), v(0.17, 0, 0.12));
        b.mat("brass", 0.1);
        b.rod(v(0.17, 0, 0.12), v(0.17, 0, 0.06), 0.024, 8, true);
        return b.mesh;
    }

    /** Sharper cams than the usual ones, on a shaft of bluish titanium, with a gold wheel. */
    private static Mesh camshaft() {
        EngineBuilder b = new EngineBuilder();
        b.mat("titanium", 0.2);
        b.turned(14, -0.30, 0.030, 0.30, 0.030);
        b.mat("brass", 0.2);
        b.turned(18, -0.30, 0.085, -0.262, 0.085);
        for (int i = 0; i < 5; i++) {
            b.around(new int[]{90, 210, -30, 150, 60}[i]);
            b.mat("motor_red", 0.2);
            b.casting(0.040, 0, 0.180, 0.070, 0.034, -0.205 + 0.105 * i, -0.155 + 0.105 * i);
            b.pop();
        }
        return b.mesh;
    }

    private static Mesh oilCooler() {
        EngineBuilder b = new EngineBuilder();
        b.mat("black", 0.2);
        b.shell(28, -0.05, 0.150, -0.05, 0.185, 0.05, 0.185, 0.05, 0.150, -0.05, 0.150);
        b.mat("bore", 0.1);
        b.turned(24, -0.02, 0.150, 0.02, 0.150);
        b.mat("brass", 0.1);
        for (int i = -4; i <= 4; i++) {
            double y = 0.033 * i, half = Math.sqrt(0.0225 - y * y);
            b.box(-half, y - 0.007, 0.02, half, y + 0.007, 0.040);
        }
        b.mat("yellow", 0.1);
        b.rod(v(-0.07, 0.165, 0), v(-0.07, 0.235, 0), 0.026, 12, true);
        b.rod(v(0.07, 0.165, 0), v(0.07, 0.235, 0), 0.026, 12, true);
        return b.mesh;
    }

    private static Mesh ignition() {
        EngineBuilder b = new EngineBuilder();
        b.mat("motor_red", 0.3);
        b.box(-0.17, 0, -0.10, 0.17, 0.10, 0.10);
        b.mat("white", 0.1);
        b.box(-0.12, 0.10, -0.06, 0.05, 0.103, 0.04);
        b.mat("black", 0.1);
        for (int i = 0; i < 4; i++) {
            double x = -0.12 + 0.08 * i;
            b.rod(v(x, 0.05, 0.10), v(x, 0.05, 0.135), 0.026, 12, true);
            b.pipe(0.014, 8, false, v(x, 0.05, 0.13), v(x, 0.05, 0.18), v(x, -0.06, 0.18));
        }
        b.mat("brass", 0.1);
        b.rod(v(0.11, 0.10, -0.03), v(0.11, 0.135, -0.03), 0.026, 6, true);
        return b.mesh;
    }

    private static Mesh control() {
        EngineBuilder b = new EngineBuilder();
        b.mat("motor_blue", 0.3);
        b.box(-0.19, 0, -0.12, 0.19, 0.07, 0.12);
        b.mat("printed", 0.3);
        b.box(-0.16, 0.07, -0.09, 0.16, 0.078, 0.09);
        b.mat("black", 0.1);
        b.box(-0.05, 0.078, -0.045, 0.05, 0.096, 0.045);
        for (int i = 0; i < 3; i++) {
            b.box(0.085, 0.078, -0.07 + 0.05 * i, 0.135, 0.090, -0.040 + 0.05 * i);
        }
        b.mat("brass", 0.1);
        b.box(-0.14, 0.078, -0.07, -0.10, 0.086, 0.07);
        b.mat("steel", 0.1);
        b.rod(v(-0.10, 0.035, 0.12), v(-0.10, 0.035, 0.165), 0.030, 14, true);
        b.rod(v(0.10, 0.035, 0.12), v(0.10, 0.035, 0.165), 0.030, 14, true);
        return b.mesh;
    }

    private static Mesh cooledBlade() {
        EngineBuilder b = upright();
        b.rotateY(20);
        b.mat("steel", 0.2);
        b.box(-0.09, -0.06, -0.02, 0.09, 0.06, 0.03);
        b.mat("inconel", 0.2);
        int n = 9;
        double[][][] s = new double[n][][];
        double[] z = new double[n];
        for (int i = 0; i < n; i++) {
            double t = i / (n - 1.0), a = Math.toRadians(-10 + 16 * t);
            double[][] flat = {{-0.075, 0.015}, {-0.055, -0.022}, {0, -0.030}, {0.085, 0.012}, {0.010, 0.006}, {-0.045, 0.030}};
            s[i] = new double[flat.length][];
            for (int k = 0; k < flat.length; k++) {
                s[i][k] = new double[]{flat[k][0] * Math.cos(a) - flat[k][1] * Math.sin(a), flat[k][0] * Math.sin(a) + flat[k][1] * Math.cos(a)};
            }
            z[i] = 0.03 + 0.34 * t;
        }
        b.loft(s, z, true, true);
        b.mat("bore", 0.1);
        for (int i = 0; i < 6; i++) {
            for (int k = 0; k < 2; k++) {
                b.rod(v(-0.030 + 0.045 * k, -0.026 - 0.001 * k, 0.07 + 0.052 * i), v(-0.030 + 0.045 * k, -0.034, 0.07 + 0.052 * i), 0.009, 8, true);
            }
        }
        b.mat("motor_blue", 0.1);
        b.rod(v(0, 0, -0.02), v(0, 0, -0.07), 0.030, 12, true);
        return b.mesh;
    }

    private static Mesh chevrons() {
        EngineBuilder b = new EngineBuilder();
        b.mat("nozzle", 0.5);
        b.shell(36, -0.13, 0.215, 0.08, 0.180);
        b.mat("bore", 0.3);
        b.shell(36, 0.08, 0.176, -0.13, 0.205);
        b.mat("titanium", 0.2);
        b.shell(36, -0.15, 0.212, -0.15, 0.226, -0.12, 0.226, -0.12, 0.212);
        b.mat("nozzle", 0.5);
        for (int i = 0; i < 12; i++) {
            b.around(30 * i);
            b.push();
            b.translate(0.178, 0, 0.08);
            double[][] foot = {{-0.004, -0.046}, {0.004, -0.046}, {0.004, 0.046}, {-0.004, 0.046}}, tip = {{-0.016, -0.004}, {-0.010, -0.004}, {-0.010, 0.004}, {-0.016, 0.004}};
            b.loft(new double[][][]{foot, tip}, new double[]{0, 0.085}, true, true);
            b.pop();
            b.pop();
        }
        return b.mesh;
    }

    private static Mesh extension() {
        EngineBuilder b = upright();
        b.rotateX(180);
        b.translate(0, 0, -0.3);
        b.mat("composite", 0.5);
        b.wrapped(30, 0.0, 0.110, 0.08, 0.145, 0.18, 0.180, 0.30, 0.210);
        b.mat("steel", 0.2);
        b.shell(30, -0.02, 0.108, -0.02, 0.132, 0.01, 0.132, 0.01, 0.108);
        b.shell(30, 0.29, 0.206, 0.29, 0.218, 0.305, 0.218, 0.305, 0.204);
        b.mat("bore", 0.4);
        b.shell(30, 0.305, 0.204, 0.15, 0.150, 0.0, 0.0);
        return b.mesh;
    }

    private static Mesh impeller() {
        EngineBuilder b = new EngineBuilder();
        b.mat("brass", 0.2);
        b.turned(28, 0.02, 0.200, 0.045, 0.200);
        b.turned(18, -0.12, 0.020, -0.10, 0.040, 0.0, 0.055, 0.02, 0.090);
        b.mat("copper", 0.2);
        b.blades(10, 0, 0.045, 0.195, -0.02, 0.09, 15, 55, 0.014, 1);
        b.mat("steel_light", 0.1);
        b.turned(6, -0.155, 0.026, -0.12, 0.026);
        return b.mesh;
    }

    private static Mesh inverter() {
        EngineBuilder b = new EngineBuilder();
        b.mat("yellow", 0.3);
        b.box(-0.18, 0, -0.10, 0.18, 0.08, 0.10);
        b.mat("alu", 0.2);
        for (int i = 0; i < 8; i++) {
            b.box(-0.165 + 0.044 * i, 0.08, -0.09, -0.147 + 0.044 * i, 0.135, 0.09);
        }
        b.mat("copper", 0.1);
        for (int i = -1; i <= 1; i++) {
            b.box(0.10 * i - 0.018, 0.030, 0.10, 0.10 * i + 0.018, 0.045, 0.165);
        }
        return b.mesh;
    }

    private static Mesh damper() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel", 0.2);
        b.turned(26, -0.05, 0.095, 0.05, 0.095);
        b.mat("rubber", 0.1);
        b.shell(28, -0.042, 0.095, -0.042, 0.130, 0.042, 0.130, 0.042, 0.095);
        b.mat("steel_light", 0.2);
        b.shell(30, -0.055, 0.130, -0.055, 0.205, 0.055, 0.205, 0.055, 0.130, -0.055, 0.130);
        b.mat("bore", 0.1);
        b.turned(16, -0.052, 0.036, 0.052, 0.036);
        for (int i = 0; i < 5; i++) {
            double a = 2 * Math.PI * i / 5;
            b.rod(v(0.066 * Math.cos(a), 0.066 * Math.sin(a), -0.0515), v(0.066 * Math.cos(a), 0.066 * Math.sin(a), 0.0515), 0.011, 8, true);
        }
        b.mat("yellow", 0.1);
        b.box(-0.008, 0.196, -0.056, 0.008, 0.2065, 0.056);
        return b.mesh;
    }

    private static Mesh filter() {
        EngineBuilder b = upright();
        b.mat("black", 0.2);
        b.turned(28, 0, 0.180, 0.03, 0.180);
        b.turned(28, 0.16, 0.180, 0.19, 0.180);
        b.mat("white", 0.1);
        for (int i = 0; i < 36; i++) {
            b.around(10 * i);
            b.box(0.120, -0.007, 0.03, 0.172, 0.007, 0.16);
            b.pop();
        }
        b.mat("bore", 0.1);
        b.turned(24, 0.03, 0.125, 0.16, 0.125);
        b.turned(20, 0.19, 0.090, 0.1915, 0.090);
        return b.mesh;
    }

    /** A roll of heat tape with its end hanging down. */
    private static Mesh tape() {
        EngineBuilder b = upright();
        b.mat("heat_wrap", 0.4);
        b.shell(32, 0, 0.075, 0, 0.190, 0.120, 0.190, 0.120, 0.075, 0, 0.075);
        b.mat("engine_black", 0.2);
        for (int i = 0; i < 4; i++) {
            double r = 0.098 + 0.024 * i;
            b.shell(32, 0.1202, r, 0.1202, r + 0.004);
        }
        b.mat("heat_wrap", 0.4);
        b.box(0.185, -0.17, 0, 0.196, 0.02, 0.120);
        b.mat("steel_light", 0.1);
        b.box(0.180, -0.185, -0.004, 0.201, -0.165, 0.124);
        return b.mesh;
    }

    /** A thinned bracket with round holes, and titanium bolts to go with it. */
    private static Mesh lightening() {
        EngineBuilder b = upright();
        b.mat("titanium", 0.3);
        b.shell(30, 0, 0.055, 0, 0.205, 0.022, 0.205, 0.022, 0.055, 0, 0.055);
        b.mat("bore", 0.1);
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * i / 3;
            b.rod(v(0.130 * Math.cos(a), 0.130 * Math.sin(a), 0.0215), v(0.130 * Math.cos(a), 0.130 * Math.sin(a), 0.0235), 0.042, 14, true);
        }
        b.mat("composite", 0.2);
        b.shell(30, 0.0222, 0.180, 0.030, 0.180, 0.030, 0.200, 0.0222, 0.200);
        return b.mesh;
    }
}
