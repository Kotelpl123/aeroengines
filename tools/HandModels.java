import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What is held while an engine is put together on the assembly table's screen. Tools stand on the head of a fastener: its
 * middle is the origin, its radius is 1, and local Z points out of it, as in {@link Fasteners}. The oil can hangs from the
 * tip of its spout.
 */
class HandModels extends Kit {
    static Map<String, Mesh> all() {
        Map<String, Mesh> all = new LinkedHashMap<>();
        all.put("hand_screwdriver", screwdriver());
        all.put("hand_engine_spanner", spanner());
        all.put("hand_torque_wrench", torqueWrench());
        all.put("hand_impact_driver", driver());
        all.put("hand_oil_can", oilCan());
        all.put("hand_gasket", gasket());
        all.put("hand_piston_ring", ring());
        return all;
    }

    private static EngineBuilder builder(String mat) {
        EngineBuilder b = new EngineBuilder();
        b.sub = 5; // nothing casts shadows on them
        b.mat(mat, 1);
        return b;
    }

    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    private static Mesh screwdriver() {
        EngineBuilder b = builder("steel_light");
        b.loft(new double[][][]{{{-0.70, -0.12}, {0.70, -0.12}, {0.70, 0.12}, {-0.70, 0.12}}, {{-0.42, -0.36}, {0.42, -0.36}, {0.42, 0.36}, {-0.42, 0.36}}}, new double[]{0.72, 2.0}, true, true);
        b.turned(12, 1.9, 0.44, 8.0, 0.44);
        b.mat("motor_red", 1);
        b.turned(18, 8.0, 0.70, 8.35, 1.10, 9.0, 1.20, 13.4, 1.36, 14.4, 1.30, 14.9, 0.80);
        b.mat("black", 1);
        for (int i = 0; i < 6; i++) {
            b.around(60 * i);
            b.box(1.12, -0.24, 9.2, 1.46, 0.24, 13.6);
            b.pop();
        }
        return b.mesh;
    }

    /** A ring round the head, and an open jaw at the far end, for the looks of it. */
    private static Mesh spanner() {
        EngineBuilder b = builder("steel_light");
        b.shell(12, 0.16, 1.0, 0.16, 1.62, 0.34, 1.72, 0.84, 1.72, 1.0, 1.62, 1.0, 1.0, 0.16, 1.0);
        double[][] neck = {{-0.50, -0.30}, {0.50, -0.30}, {0.50, 0.30}, {-0.50, 0.30}};
        b.push();
        b.aim(v(1.5, 0, 0.62), v(1, 0, 0.10), v(0, 1, 0));
        b.loft(new double[][][]{neck, neck, {{-0.62, -0.26}, {0.62, -0.26}, {0.62, 0.26}, {-0.62, 0.26}}}, new double[]{0, 1.0, 10.6}, true, true);
        b.mat("steel", 1);
        b.box(-0.30, 0.255, 1.6, 0.30, 0.275, 9.4);
        b.pop();
        b.push();
        b.translate(0, 0, 1.75);
        b.mat("steel_light", 1);
        double[][] jaw = {{11.6, -0.60}, {12.1, -1.45}, {13.2, -1.72}, {14.3, -1.30}, {14.5, -0.92}, {13.0, -0.88}, {12.75, 0}, {13.0, 0.88}, {14.5, 0.92}, {14.3, 1.30}, {13.2, 1.72}, {12.1, 1.45}, {11.6, 0.60}};
        b.loft(new double[][][]{jaw, jaw}, new double[]{-0.42, 0.42}, true, true);
        b.pop();
        return b.mesh;
    }

    private static Mesh torqueWrench() {
        EngineBuilder b = builder("steel");
        b.turned(14, 0.16, 1.22, 0.24, 1.32, 2.5, 1.32, 2.6, 1.10);
        b.mat("steel_light", 1);
        b.turned(4, 2.6, 0.55, 3.0, 0.55);
        b.mat("steel", 1);
        b.turned(20, 2.9, 1.35, 3.05, 1.60, 4.25, 1.60, 4.4, 1.35);
        b.mat("brass", 1);
        b.turned(12, 4.4, 0.62, 4.62, 0.62);
        b.push();
        b.aim(v(1.3, 0, 3.65), v(1, 0, 0), v(0, 1, 0));
        b.mat("steel_light", 1);
        b.turned(14, 0, 0.62, 0.9, 0.50, 9.0, 0.56);
        b.mat("motor_red", 1);
        b.turned(16, 9.0, 0.80, 10.4, 0.80);
        b.mat("rubber", 1);
        b.fins(10.4, 16.0, 7, 0.74, 0.88, 14);
        b.mat("steel", 1);
        b.turned(14, 16.0, 0.70, 16.5, 0.62);
        b.pop();
        return b.mesh;
    }

    private static Mesh driver() {
        EngineBuilder b = builder("steel_light");
        b.loft(new double[][][]{{{-0.70, -0.12}, {0.70, -0.12}, {0.70, 0.12}, {-0.70, 0.12}}, {{-0.40, -0.40}, {0.40, -0.40}, {0.40, 0.40}, {-0.40, 0.40}}}, new double[]{0.72, 1.8}, true, true);
        b.turned(6, 1.8, 0.46, 3.4, 0.46);
        b.mat("steel", 1);
        b.turned(18, 3.4, 0.80, 3.7, 1.00, 5.2, 1.60, 6.2, 1.85);
        b.mat("yellow", 1);
        b.turned(20, 6.2, 1.90, 6.5, 2.05, 11.6, 2.05, 12.2, 1.55);
        b.mat("black", 1);
        b.box(1.2, -0.75, 8.6, 6.6, 0.75, 10.6);
        b.mat("motor_red", 1);
        b.box(2.2, -0.32, 8.0, 3.6, 0.32, 8.7);
        b.mat("brass", 1);
        b.rod(v(6.6, 0, 9.6), v(7.6, 0, 9.6), 0.42, 10, true);
        return b.mesh;
    }

    /** Upside down: it is pouring. X is to the right, Y up, Z towards whoever looks. */
    private static Mesh oilCan() {
        EngineBuilder b = builder("steel_light");
        b.pipe(0.17, 8, true, v(4.6, 4.4, 0), v(3.0, 3.6, 0), v(0.0, 0.0, 0));
        b.push();
        b.aim(v(4.3, 4.25, 0), v(0.88, 0.47, 0), v(0, 0, 1));
        b.mat("brass", 1);
        b.turned(14, 0, 0.55, 0.5, 0.62, 0.9, 0.62);
        b.mat("motor_red", 1);
        b.turned(22, 0.9, 0.62, 1.2, 0.95, 2.6, 1.90, 5.2, 2.00, 5.45, 1.80);
        b.mat("black", 1);
        b.pipe(0.24, 8, false, v(0, 1.75, 2.2), v(0, 3.4, 2.2), v(0, 3.5, 4.6), v(0, 1.9, 4.9));
        b.pop();
        return b.mesh;
    }

    /** Outer radius 1; the tab that shows how it has to lie is at +X. */
    private static Mesh gasket() {
        EngineBuilder b = builder("copper");
        b.size = 2;
        b.shell(36, -0.03, 0.66, -0.03, 1.0, 0.03, 1.0, 0.03, 0.66, -0.03, 0.66);
        double[][] tab = {{0.94, -0.17}, {1.22, -0.11}, {1.28, 0}, {1.22, 0.11}, {0.94, 0.17}};
        b.loft(new double[][][]{tab, tab}, new double[]{-0.03, 0.03}, true, true);
        b.mat("motor_red", 1);
        b.shell(36, 0.031, 0.72, 0.045, 0.72, 0.045, 0.78, 0.031, 0.78);
        b.rod(v(1.12, 0, 0.03), v(1.12, 0, 0.05), 0.07, 10, true);
        b.mat("bore", 1);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * (i + 0.5) / 4;
            b.rod(v(0.89 * Math.cos(a), 0.89 * Math.sin(a), 0.03), v(0.89 * Math.cos(a), 0.89 * Math.sin(a), 0.04), 0.06, 8, true);
        }
        return b.mesh;
    }

    /** Outer radius 1, open at +X. */
    private static Mesh ring() {
        EngineBuilder b = builder("steel_light");
        b.size = 2;
        int n = 30;
        double gap = Math.toRadians(7);
        for (int i = 0; i < n; i++) {
            double a = gap + (2 * Math.PI - 2 * gap) * i / n, c = gap + (2 * Math.PI - 2 * gap) * (i + 1) / n;
            double[][] piece = {{0.86 * Math.cos(a), 0.86 * Math.sin(a)}, {Math.cos(a), Math.sin(a)}, {Math.cos(c), Math.sin(c)}, {0.86 * Math.cos(c), 0.86 * Math.sin(c)}};
            b.loft(new double[][][]{piece, piece}, new double[]{-0.055, 0.055}, true, true);
        }
        return b.mesh;
    }
}
