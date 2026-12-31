/**
 * The assembly bench: a workshop table two blocks long, with drawers, a vice and a stand for the engine. It faces north,
 * that is, the worker stands to the north of it. The half with the drawers is the one that was placed; the other is to
 * the worker's right, one block to the west. Each half is a model of its own in its own block.
 */
class BenchModels extends Kit {
    /** Height of the top; the same as in AssemblyTableBlock. */
    private static final double TOP = 0.9375;

    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** What both halves share; outer is the side where the table ends (+1 east, -1 west). */
    private static EngineBuilder frame(int outer) {
        EngineBuilder b = new EngineBuilder();
        double end = outer > 0 ? 1 : 0, in = outer > 0 ? 0 : 1;
        double lo = Math.min(end, in), hi = Math.max(end, in);
        // the top: thick planks with a steel edge
        b.mat("bench", 1);
        for (int i = 0; i < 4; i++) {
            b.box(lo, TOP - 0.080, 0.045 + 0.2275 * i, hi, TOP, 0.045 + 0.2275 * (i + 1) - 0.003);
        }
        b.mat("steel", 0.4);
        b.box(lo, TOP - 0.095, 0.015, hi, TOP - 0.002, 0.045);
        b.box(lo, TOP - 0.095, 0.955, hi, TOP - 0.002, 0.985);
        double x = end == 1 ? 0.985 : 0.015;
        b.box(Math.min(x, x - outer * 0.030), TOP - 0.095, 0.045, Math.max(x, x - outer * 0.030), TOP - 0.002, 0.955);
        // legs of square tube with feet, and beams between them
        b.mat("engine_black", 0.4);
        double leg = end == 1 ? 0.915 : 0.085;
        for (double z : new double[]{0.080, 0.920}) {
            b.box(leg - 0.040, 0.030, z - 0.040, leg + 0.040, TOP - 0.080, z + 0.040);
            b.box(Math.min(leg, in), TOP - 0.170, z - 0.025, Math.max(leg, in), TOP - 0.080, z + 0.025);
        }
        b.box(leg - 0.025, TOP - 0.170, 0.120, leg + 0.025, TOP - 0.080, 0.880);
        b.box(leg - 0.025, 0.110, 0.120, leg + 0.025, 0.170, 0.880);
        b.mat("rubber", 0.2);
        for (double z : new double[]{0.080, 0.920}) {
            b.box(leg - 0.052, 0.0, z - 0.052, leg + 0.052, 0.030, z + 0.052);
        }
        // two rails along the middle and a saddle lined with rubber, on which the engine lies
        b.mat("steel_light", 0.3);
        for (double z : new double[]{0.380, 0.620}) {
            b.box(Math.min(in, end - outer * 0.12), TOP, z - 0.018, Math.max(in, end - outer * 0.12), TOP + 0.016, z + 0.018);
        }
        double s = in + outer * 0.36;
        b.mat("motor_red", 0.3);
        b.box(s - 0.045, TOP + 0.016, 0.330, s + 0.045, TOP + 0.040, 0.670);
        b.mat("rubber", 0.2);
        b.box(s - 0.036, TOP + 0.040, 0.350, s + 0.036, TOP + 0.052, 0.650);
        b.mat("steel", 0.1);
        for (double z : new double[]{0.345, 0.655}) {
            b.rod(v(s - 0.022, TOP + 0.040, z), v(s - 0.022, TOP + 0.048, z), 0.009, 6, true);
            b.rod(v(s + 0.022, TOP + 0.040, z), v(s + 0.022, TOP + 0.048, z), 0.009, 6, true);
        }
        return b;
    }

    /** The half with a chest of drawers. */
    static Mesh drawers() {
        EngineBuilder b = frame(1);
        b.mat("motor_red", 0.8);
        b.box(0.080, 0.175, 0.090, 0.870, TOP - 0.170, 0.900);
        double[] edges = {0.190, 0.375, 0.510, 0.635, 0.752};
        for (int i = 0; i < 4; i++) {
            b.mat("motor_red", 0.8);
            b.box(0.095, edges[i] + 0.006, 0.066, 0.855, edges[i + 1] - 0.006, 0.092);
            b.mat("steel_light", 0.3);
            b.box(0.110, edges[i + 1] - 0.034, 0.046, 0.840, edges[i + 1] - 0.014, 0.067);
            b.mat("white", 0.1);
            b.box(0.130, edges[i + 1] - 0.080, 0.064, 0.230, edges[i + 1] - 0.046, 0.067);
        }
        b.mat("brass", 0.1);
        b.rod(v(0.800, 0.700, 0.050), v(0.800, 0.700, 0.068), 0.012, 10, true);
        // a rack of sockets and an oil can at the back of the top
        b.mat("engine_black", 0.2);
        b.box(0.560, TOP, 0.860, 0.880, TOP + 0.022, 0.930);
        b.mat("steel_light", 0.1);
        for (int i = 0; i < 6; i++) {
            double r = 0.013 + 0.0022 * i, x = 0.590 + 0.050 * i;
            b.rod(v(x, TOP + 0.022, 0.895), v(x, TOP + 0.066 + 0.003 * i, 0.895), r, 10, true);
            b.mat("bore", 0.1);
            b.rod(v(x, TOP + 0.066 + 0.003 * i, 0.895), v(x, TOP + 0.067 + 0.003 * i, 0.895), r * 0.65, 6, true);
            b.mat("steel_light", 0.1);
        }
        return b.mesh;
    }

    /** The half with a shelf below and a vice on the corner. */
    static Mesh vice() {
        EngineBuilder b = frame(-1);
        b.mat("bench", 1);
        b.box(0.115, 0.170, 0.070, 1.0, 0.195, 0.930);
        b.mat("engine_black", 0.4);
        for (double z : new double[]{0.080, 0.920}) {
            b.box(0.110, 0.115, z - 0.022, 1.0, 0.170, z + 0.022);
        }
        // on the shelf: a crate of bolts, a coil of hose and a can
        b.mat("bench", 0.6);
        b.box(0.560, 0.195, 0.200, 0.940, 0.215, 0.560);
        b.box(0.560, 0.215, 0.200, 0.940, 0.360, 0.222);
        b.box(0.560, 0.215, 0.538, 0.940, 0.360, 0.560);
        b.box(0.560, 0.215, 0.222, 0.582, 0.360, 0.538);
        b.box(0.918, 0.215, 0.222, 0.940, 0.360, 0.538);
        b.mat("steel", 0.2);
        b.box(0.582, 0.215, 0.222, 0.918, 0.315, 0.538);
        java.util.Random random = new java.util.Random(7);
        for (int i = 0; i < 22; i++) {
            double x = 0.605 + 0.290 * random.nextDouble(), z = 0.245 + 0.270 * random.nextDouble();
            b.mat(i % 3 == 0 ? "brass" : "steel_light", 0.1);
            b.rod(v(x, 0.314, z), v(x, 0.322 + 0.010 * random.nextDouble(), z), 0.013, 6, true);
        }
        b.push();
        b.translate(0.330, 0.195, 0.420);
        b.rotateX(-90);
        b.mat("hose", 0.2);
        b.torus(0.022, 0.125, 0.022, 22, 8);
        b.torus(0.064, 0.120, 0.022, 22, 8);
        b.pop();
        b.push();
        b.translate(0.330, 0.195, 0.760);
        b.rotateX(-90);
        b.mat("yellow", 0.3);
        b.turned(18, 0, 0.085, 0.210, 0.085, 0.225, 0.070);
        b.mat("engine_black", 0.2);
        b.turned(12, 0.225, 0.024, 0.255, 0.024);
        b.pop();
        // the vice
        double x = 0.150;
        b.mat("motor_blue", 0.3);
        b.box(x - 0.075, TOP, 0.090, x + 0.075, TOP + 0.030, 0.290);
        b.box(x - 0.045, TOP + 0.030, 0.150, x + 0.045, TOP + 0.085, 0.290);
        b.box(x - 0.070, TOP + 0.030, 0.150, x + 0.070, TOP + 0.150, 0.185);
        b.box(x - 0.070, TOP + 0.030, 0.050, x + 0.070, TOP + 0.150, 0.090);
        b.mat("steel_light", 0.2);
        b.box(x - 0.068, TOP + 0.108, 0.090, x + 0.068, TOP + 0.150, 0.098);
        b.box(x - 0.068, TOP + 0.108, 0.142, x + 0.068, TOP + 0.150, 0.150);
        b.rod(v(x, TOP + 0.060, -0.010), v(x, TOP + 0.060, 0.150), 0.016, 12, true);
        b.mat("steel", 0.2);
        b.rod(v(x, TOP + 0.060, -0.012), v(x, TOP + 0.060, 0.024), 0.024, 12, true);
        b.rod(v(x - 0.080, TOP + 0.075, 0.006), v(x + 0.080, TOP + 0.045, 0.006), 0.0065, 8, true);
        return b.mesh;
    }
}
