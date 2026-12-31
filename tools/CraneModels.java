import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The workshop crane that carries heavy engines, in pieces that EngineCraneRenderer puts together, and the stand that
 * engines are bolted to. The crane's boom points north (-Z); the origin of the base is on the floor, in the middle. The
 * tubes that slide out of others are a metre long and get stretched.
 */
class CraneModels extends Kit {
    /** The same as in mount/CraneShape. */
    private static final double MAST_Z = 0.42, MAST_FOOT = 0.55;

    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    static Map<String, Mesh> all() {
        Map<String, Mesh> all = new LinkedHashMap<>();
        all.put("crane_base", make(CraneModels::base));
        all.put("crane_mast", make(b -> mast(b, 1)));
        all.put("crane_head", make(CraneModels::head));
        all.put("crane_sleeve", make(CraneModels::sleeve));
        all.put("crane_boom", make(b -> boom(b, 1)));
        all.put("crane_tip", make(CraneModels::tip));
        all.put("crane_barrel", make(CraneModels::barrel));
        all.put("crane_rod", make(b -> rod(b, 1)));
        all.put("crane_chain", make(CraneModels::chain));
        all.put("crane_hook", make(CraneModels::hook));
        return all;
    }

    private static Mesh make(java.util.function.Consumer<EngineBuilder> draw) {
        EngineBuilder b = new EngineBuilder();
        draw.accept(b);
        return b.mesh;
    }

    /** Two legs that go under what is lifted, on castors, with the outer tube of the mast and the handle at the back. */
    private static void base(EngineBuilder b) {
        b.mat("yellow", 0.5);
        for (int s : new int[]{-1, 1}) {
            b.box(s * 0.44 - 0.035, 0.125, -0.82, s * 0.44 + 0.035, 0.205, 0.56);
            b.mat("engine_black", 0.3);
            b.box(s * 0.44 - 0.030, 0.130, -0.832, s * 0.44 + 0.030, 0.200, -0.82);
            b.mat("yellow", 0.5);
            // struts from the legs to the mast
            b.push();
            b.aim(v(s * 0.42, 0.18, 0.50), v(-s * 0.36, 0.62, MAST_Z - 0.50), v(0, 0, 1));
            b.box(-0.022, -0.022, 0, 0.022, 0.022, 0.72);
            b.pop();
        }
        b.box(-0.44, 0.125, 0.49, 0.44, 0.205, 0.56);
        b.box(-0.07, 0.205, MAST_Z - 0.07, 0.07, 1.12, MAST_Z + 0.07);
        b.box(-0.12, 0.125, MAST_Z - 0.10, 0.12, 0.212, 0.50);
        // the collar at the top of the outer tube, with the pin that holds the inner one
        b.mat("steel", 0.3);
        b.box(-0.080, 1.085, MAST_Z - 0.080, 0.080, 1.125, MAST_Z + 0.080);
        b.rod(v(-0.115, 1.00, MAST_Z), v(0.115, 1.00, MAST_Z), 0.012, 10, true);
        b.mat("steel_light", 0.2);
        b.rod(v(0.100, 1.00, MAST_Z), v(0.120, 1.00, MAST_Z), 0.024, 12, true);
        // bracket for the foot of the ram
        b.mat("engine_black", 0.3);
        for (int s : new int[]{-1, 1}) {
            b.box(s * 0.048 - 0.008, 0.37, MAST_Z - 0.170, s * 0.048 + 0.008, 0.47, MAST_Z - 0.070);
        }
        // the pump beside the ram, with its lever
        b.mat("motor_red", 0.3);
        b.box(0.075, 0.42, MAST_Z - 0.055, 0.155, 0.66, MAST_Z + 0.055);
        b.mat("steel_light", 0.2);
        b.rod(v(0.115, 0.66, MAST_Z), v(0.115, 0.72, MAST_Z), 0.018, 12, true);
        b.mat("steel", 0.2);
        b.rod(v(0.115, 0.70, MAST_Z), v(0.115, 0.98, MAST_Z + 0.20), 0.011, 8, true);
        b.mat("rubber", 0.2);
        b.rod(v(0.115, 0.90, MAST_Z + 0.143), v(0.115, 1.00, MAST_Z + 0.214), 0.017, 10, true);
        b.mat("hose", 0.2);
        b.pipe(0.010, 8, false, v(0.115, 0.42, MAST_Z - 0.03), v(0.115, 0.34, MAST_Z - 0.06), v(0.05, 0.33, MAST_Z - 0.12), v(0.02, 0.40, MAST_Z - 0.12));
        // the handle to push it by
        b.mat("engine_black", 0.3);
        for (int s : new int[]{-1, 1}) {
            b.rod(v(s * 0.06, 0.86, MAST_Z + 0.06), v(s * 0.22, 1.02, MAST_Z + 0.28), 0.013, 10, false);
        }
        b.rod(v(-0.27, 1.02, MAST_Z + 0.28), v(0.27, 1.02, MAST_Z + 0.28), 0.014, 10, true);
        b.mat("rubber", 0.2);
        for (int s : new int[]{-1, 1}) {
            b.rod(v(s * 0.15, 1.02, MAST_Z + 0.28), v(s * 0.275, 1.02, MAST_Z + 0.28), 0.020, 12, true);
        }
        b.mat("data_plate", 1);
        b.box(-0.045, 0.74, MAST_Z + 0.070, 0.045, 0.80, MAST_Z + 0.073);
        // castors
        for (double[] at : new double[][]{{-0.44, -0.74, 0.050}, {0.44, -0.74, 0.050}, {-0.44, 0.50, 0.062}, {0.44, 0.50, 0.062}}) {
            double r = at[2], x = at[0], z = at[1];
            b.mat("steel", 0.2);
            b.box(x - 0.034, 0.108, z - 0.040, x + 0.034, 0.126, z + 0.040);
            for (int s : new int[]{-1, 1}) {
                b.box(x + s * 0.028 - 0.004, r - 0.010, z - 0.018, x + s * 0.028 + 0.004, 0.110, z + 0.018);
            }
            b.push();
            b.aim(v(x, r, z), v(1, 0, 0), v(0, 1, 0));
            b.mat("rubber", 0.2);
            b.turned(18, -0.020, r * 0.90, -0.016, r, 0.016, r, 0.020, r * 0.90);
            b.mat("steel_light", 0.2);
            b.turned(12, -0.023, r * 0.45, 0.023, r * 0.45);
            b.pop();
        }
    }

    /** The inner tube of the mast, up from its foot. */
    private static void mast(EngineBuilder b, double length) {
        b.mat("steel_light", 0.4);
        b.box(-0.052, 0, -0.052, 0.052, length, 0.052);
    }

    /** What the boom turns on: the origin is the pin. */
    private static void head(EngineBuilder b) {
        b.mat("yellow", 0.5);
        b.box(-0.062, -0.16, -0.062, 0.062, -0.075, 0.062);
        for (int s : new int[]{-1, 1}) {
            b.box(s * 0.078 - 0.010, -0.16, -0.070, s * 0.078 + 0.010, 0.050, 0.070);
        }
        b.mat("steel_light", 0.2);
        b.rod(v(-0.105, 0, 0), v(0.105, 0, 0), 0.020, 12, true);
    }

    /** The outer tube of the boom, with the eye for the ram; the origin is the pin it turns on. */
    private static void sleeve(EngineBuilder b) {
        b.mat("yellow", 0.5);
        b.box(-0.062, -0.052, -0.78, 0.062, 0.060, 0.12);
        b.mat("steel", 0.3);
        b.box(-0.070, -0.060, -0.80, 0.070, 0.068, -0.76);
        b.rod(v(0, 0.068, -0.70), v(0, 0.098, -0.70), 0.012, 6, true);
        b.mat("engine_black", 0.3);
        for (int s : new int[]{-1, 1}) {
            b.box(s * 0.040 - 0.008, -0.115, -0.565, s * 0.040 + 0.008, -0.050, -0.475);
        }
        b.mat("steel_light", 0.2);
        b.rod(v(-0.055, -0.085, -0.52), v(0.055, -0.085, -0.52), 0.013, 10, true);
    }

    private static void boom(EngineBuilder b, double length) {
        b.mat("steel_light", 0.4);
        b.box(-0.046, -0.036, -length, 0.046, 0.044, 0);
    }

    /** The end of the boom, with a pulley: the chain hangs from the origin. */
    private static void tip(EngineBuilder b) {
        b.mat("engine_black", 0.3);
        for (int s : new int[]{-1, 1}) {
            b.box(s * 0.052 - 0.007, -0.060, -0.050, s * 0.052 + 0.007, 0.055, 0.080);
        }
        b.mat("steel", 0.2);
        b.push();
        b.aim(v(0, 0, 0), v(1, 0, 0), v(0, 1, 0));
        b.turned(16, -0.028, 0.046, -0.010, 0.034, 0.010, 0.034, 0.028, 0.046);
        b.pop();
        b.mat("steel_light", 0.2);
        b.rod(v(-0.068, 0, 0), v(0.068, 0, 0), 0.012, 10, true);
    }

    /** The ram that lifts the boom: up from its lower pin. */
    private static void barrel(EngineBuilder b) {
        b.mat("engine_black", 0.3);
        b.rod(v(0, -0.01, 0), v(0, 0.52, 0), 0.036, 16, true);
        b.mat("steel", 0.2);
        b.rod(v(0, 0.50, 0), v(0, 0.535, 0), 0.041, 16, true);
        b.rod(v(-0.062, 0, 0), v(0.062, 0, 0), 0.014, 10, true);
    }

    private static void rod(EngineBuilder b, double length) {
        b.mat("lip", 0.2);
        b.rod(v(0, 0, 0), v(0, length, 0), 0.019, 14, true);
    }

    /** Two links, down from the origin: a tenth of a metre. */
    private static void chain(EngineBuilder b) {
        b.mat("steel", 0.15);
        for (int i = 0; i < 2; i++) {
            b.push();
            b.translate(0, -0.05 * i - 0.025, 0);
            b.rotateY(90 * i + 45);
            for (int s : new int[]{-1, 1}) {
                b.box(s * 0.014 - 0.0045, -0.026, -0.0045, s * 0.014 + 0.0045, 0.026, 0.0045);
                b.box(-0.0095, s * 0.0285 - 0.0045, -0.0045, 0.0095, s * 0.0285 + 0.0045, 0.0045);
            }
            b.pop();
        }
    }

    /** A swivel and a hook with its latch, down from the origin; what it carries hangs 0.16 below. */
    private static void hook(EngineBuilder b) {
        b.mat("steel", 0.2);
        b.rod(v(0, 0.010, 0), v(0, -0.030, 0), 0.026, 12, true);
        b.mat("motor_red", 0.2);
        b.pipe(0.013, 10, false, v(0, -0.020, 0), v(0, -0.070, 0), v(0.045, -0.095, 0), v(0.045, -0.150, 0), v(0, -0.175, 0), v(-0.045, -0.150, 0), v(-0.048, -0.110, 0));
        b.plug(0.013, 10, v(-0.048, -0.110, 0), v(-0.05, 1, 0));
        b.mat("steel_light", 0.1);
        b.box(-0.048, -0.098, -0.006, 0.012, -0.090, 0.006);
    }

    /** The whole crane, put together as in the game, for a look at it. */
    static Mesh whole(double height, double length, double angle, Mesh load, double loadHalf) {
        EngineBuilder b = new EngineBuilder();
        base(b);
        b.push();
        b.translate(0, MAST_FOOT, MAST_Z);
        mast(b, height - MAST_FOOT - 0.1);
        b.pop();
        b.push();
        b.translate(0, height, MAST_Z);
        head(b);
        b.rotateX(angle);
        sleeve(b);
        boom(b, length);
        b.translate(0, 0, -length);
        tip(b);
        b.pop();
        double a = Math.toRadians(angle), y = height + length * Math.sin(a), z = MAST_Z - length * Math.cos(a);
        double[] foot = v(0, 0.42, MAST_Z - 0.12), eye = v(0, height - 0.085 * Math.cos(a) + 0.52 * Math.sin(a), MAST_Z - 0.52 * Math.cos(a) - 0.085 * Math.sin(a));
        double[] way = sub(eye, foot);
        b.push();
        b.aim(foot, way, v(1, 0, 0));
        b.rotateX(90); // up is along the ram
        barrel(b);
        rod(b, len(way));
        b.pop();
        b.push();
        b.translate(0, y, z);
        for (int i = 0; i < 3; i++) {
            chain(b);
            b.translate(0, -0.1, 0);
        }
        hook(b);
        b.pop();
        if (load != null) {
            b.mesh.append(load, 0, y - 0.30 - 0.16 - 0.25 - loadHalf, z);
        }
        return b.mesh;
    }

    // ------------------------------------------------------------------ the stand

    /** On the floor, the engine above it: a plate, four legs with rubber feet, and a plate for the engine. */
    static Mesh stand() {
        EngineBuilder b = new EngineBuilder();
        b.translate(0.5, 0, 0.5);
        b.mat("engine_black", 0.5);
        b.box(-0.46, 0, -0.46, 0.46, 0.045, 0.46);
        b.mat("yellow", 0.5);
        for (int x : new int[]{-1, 1}) {
            for (int z : new int[]{-1, 1}) {
                b.push();
                b.aim(v(x * 0.31, 0.05, z * 0.31), v(-x * 0.09, 0.76, -z * 0.09), v(1, 0, 0));
                b.box(-0.040, -0.040, 0, 0.040, 0.040, 0.77);
                b.pop();
                b.box(x * 0.31 - 0.065, 0.045, z * 0.31 - 0.065, x * 0.31 + 0.065, 0.062, z * 0.31 + 0.065);
            }
        }
        // braces between the legs
        for (int s : new int[]{-1, 1}) {
            b.box(-0.27, 0.40, s * 0.268 - 0.020, 0.27, 0.46, s * 0.268 + 0.020);
            b.box(s * 0.268 - 0.020, 0.40, -0.27, s * 0.268 + 0.020, 0.46, 0.27);
            b.push();
            b.aim(v(-0.28, 0.12, s * 0.300), v(0.55, 0.28, -s * 0.030), v(0, 0, 1));
            b.box(-0.012, -0.018, 0, 0.012, 0.018, 0.62);
            b.pop();
            b.push();
            b.aim(v(s * 0.300, 0.12, 0.28), v(-s * 0.030, 0.28, -0.55), v(1, 0, 0));
            b.box(-0.012, -0.018, 0, 0.012, 0.018, 0.62);
            b.pop();
        }
        // rubber between the legs and the top plate, against vibration
        b.mat("steel", 0.3);
        b.box(-0.30, 0.800, -0.30, 0.30, 0.830, 0.30);
        for (int x : new int[]{-1, 1}) {
            for (int z : new int[]{-1, 1}) {
                b.mat("rubber", 0.3);
                b.push();
                b.translate(x * 0.22, 0, z * 0.22);
                b.rotateX(-90);
                b.turned(16, 0.830, 0.066, 0.850, 0.078, 0.900, 0.078, 0.920, 0.066);
                b.pop();
            }
        }
        b.mat("steel_light", 0.4);
        b.box(-0.36, 0.920, -0.36, 0.36, 0.960, 0.36);
        b.mat("engine_black", 0.3);
        for (int s : new int[]{-1, 1}) {
            b.box(-0.36, 0.960, s * 0.33 - 0.030, 0.36, 1.0, s * 0.33 + 0.030);
        }
        return b.mesh;
    }

    /** One of the stand's bolts, at its first corner; up is how far it still sticks out. */
    static Mesh standBolt(int corner, boolean tight) {
        EngineBuilder b = new EngineBuilder();
        int x = corner % 2 == 0 ? -1 : 1, z = corner < 2 ? -1 : 1;
        b.translate(0.5 + x * 0.405, tight ? 0.045 : 0.085, 0.5 + z * 0.405);
        bolt(b, tight ? 0.05 : 0.09, 0.032);
        return b.mesh;
    }

    /** Head up; the origin is under it. */
    private static void bolt(EngineBuilder b, double shank, double r) {
        b.mat("steel_light", 0.15);
        b.rod(v(0, 0, 0), v(0, 0.007, 0), r * 1.25, 16, true);
        b.rod(v(0, 0.007, 0), v(0, 0.030, 0), r, 6, true);
        b.mat("steel", 0.1);
        b.rod(v(0, -shank, 0), v(0, 0, 0), r * 0.5, 8, false);
    }

    // ------------------------------------------------------------------ what holds the engine itself

    /** The plate that is bolted to a block, on the floor of the engine's own block; the middle is the origin. */
    static Mesh plate() {
        EngineBuilder b = new EngineBuilder();
        b.mat("engine_black", 0.4);
        for (int s : new int[]{-1, 1}) {
            b.box(-0.42, 0, s * 0.33 - 0.075, 0.42, 0.030, s * 0.33 + 0.075);
            b.box(s * 0.33 - 0.055, 0, -0.255, s * 0.33 + 0.055, 0.024, 0.255);
        }
        for (int x : new int[]{-1, 1}) {
            for (int z : new int[]{-1, 1}) {
                b.mat("steel", 0.2);
                b.box(x * 0.255 - 0.030, 0.024, z * 0.300 - 0.030, x * 0.255 + 0.030, 0.075, z * 0.300 + 0.030);
            }
        }
        return b.mesh;
    }

    /** One arm between plate and engine, a metre long, up from the origin; it gets stretched. */
    static Mesh arm() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel", 0.3);
        b.rod(v(0, 0, 0), v(0, 1, 0), 0.024, 12, true);
        return b.mesh;
    }

    static Mesh mountBolt() {
        EngineBuilder b = new EngineBuilder();
        bolt(b, 0.06, 0.030);
        return b.mesh;
    }

    static Mesh standWhole() {
        Mesh all = new Mesh();
        all.append(stand(), 0, 0, 0);
        for (int i = 0; i < 4; i++) {
            all.append(standBolt(i, true), 0, 0, 0);
        }
        return all;
    }
}
