/** The instrument panel: a crackle-painted plate with six dials, and its switch. The game draws the scales and needles on it. */
class PanelModels extends Kit {
    /** Same as in InstrumentPanelBlock and InstrumentPanelRenderer. */
    static final double DEPTH = 3 / 16.0, DIAL = 0.140, SWITCH_Y = -0.345;
    static final double[] DIAL_X = {-0.315, 0, 0.315}, DIAL_Y = {0.265, -0.065}, SWITCH_X = {-0.385, -0.225};

    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** On a wall, facing north. In here x is to the pilot's right, y up, z towards them, and 0 on the face of the plate. */
    static Mesh panel() {
        EngineBuilder b = new EngineBuilder();
        b.translate(0.5, 0.5, 0.5);
        b.rotateY(180);
        b.translate(0, 0, DEPTH - 0.5);
        // the box behind it
        b.mat("dark", 0.5);
        b.box(-0.46, -0.46, -DEPTH, 0.46, 0.46, -0.030);
        // the plate stands on rubber feet and hangs a little over the box
        b.mat("paint_grey", 0.7);
        b.box(-0.495, -0.495, -0.030, 0.495, 0.495, 0);
        for (double x : DIAL_X) {
            for (double y : DIAL_Y) {
                b.push();
                b.translate(x, y, 0);
                b.mat("black", 0.4);
                b.turned(36, -0.004, DIAL, 0.0004, DIAL);
                b.mat("bore", 0.3);
                b.shell(40, 0, DIAL * 1.115, 0.010, DIAL * 1.10, 0.013, DIAL * 1.05, 0.011, DIAL * 0.99, 0, DIAL * 0.985);
                // each is held by four screws
                for (int i = 0; i < 4; i++) {
                    double a = Math.toRadians(45 + 90 * i);
                    screw(b, 0.152 * 1.02 * Math.cos(a), 0.152 * 1.02 * Math.sin(a), 0.0062);
                }
                b.pop();
            }
        }
        for (int sx : new int[]{-1, 1}) {
            for (int sy : new int[]{-1, 1}) {
                screw(b, sx * 0.474, sy * 0.474, 0.0105);
            }
        }
        for (double x : SWITCH_X) {
            b.push();
            b.translate(x, SWITCH_Y, 0);
            b.mat("steel_light", 0.1);
            b.turned(6, 0, 0.030, 0.008, 0.030);
            b.mat("steel", 0.1);
            b.turned(16, 0.008, 0.019, 0.018, 0.017);
            b.pop();
        }
        // the window of the hour meter, and the frame of the warning lights
        b.mat("bore", 0.2);
        frame(b, -0.0955, 0.1035, SWITCH_Y - 0.032, SWITCH_Y + 0.034, 0.007);
        frame(b, 0.186, 0.419, -0.408, -0.280, 0.006);
        return b.mesh;
    }

    /** The same with needles and scales on it, for its picture in the inventory. */
    static Mesh picture() {
        EngineBuilder b = new EngineBuilder();
        b.translate(0.5, 0.5, 0.5);
        b.rotateY(180);
        b.translate(0, 0, DEPTH - 0.5);
        int[] turns = {40, 75, 20, -10, 55, 80};
        for (int i = 0; i < 6; i++) {
            b.push();
            b.translate(DIAL_X[i % 3], DIAL_Y[i / 3], 0);
            b.mat("white", 0.2);
            for (int k = -2; k <= 2; k++) {
                b.push();
                b.rotateZ(-54 * k);
                b.box(-0.010, 0.095, 0.001, 0.010, 0.132, 0.004);
                b.pop();
            }
            b.rotateZ(-turns[i]);
            b.box(-0.011, -0.03, 0.004, 0.011, 0.118, 0.009);
            b.pop();
        }
        b.mat("motor_red", 0.2);
        b.box(0.196, -0.336, 0.001, 0.298, -0.288, 0.004);
        b.mat("yellow", 0.2);
        b.box(0.306, -0.398, 0.001, 0.408, -0.350, 0.004);
        return Mesh.merge(panel(), b.mesh);
    }

    /** A narrow raised edge round a rectangle. */
    private static void frame(EngineBuilder b, double x0, double x1, double y0, double y1, double high) {
        double w = 0.008;
        b.box(x0 - w, y0 - w, 0, x1 + w, y0, high);
        b.box(x0 - w, y1, 0, x1 + w, y1 + w, high);
        b.box(x0 - w, y0, 0, x0, y1, high);
        b.box(x1, y0, 0, x1 + w, y1, high);
    }

    private static void screw(EngineBuilder b, double x, double y, double r) {
        b.push();
        b.translate(x, y, 0);
        b.mat("steel", 0.1);
        b.turned(10, 0, r, 0.0030, r * 0.9, 0.0045, r * 0.5);
        b.mat("bore", 0.1);
        b.rotateZ(35 + 1000 * x + 700 * y);
        b.box(-r * 0.75, -r * 0.13, 0.0036, r * 0.75, r * 0.13, 0.0049);
        b.pop();
    }

    /** The bat handle of a switch, standing on 0 along +z. */
    static Mesh lever() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel_light", 0.1);
        b.turned(12, 0.004, 0.0075, 0.030, 0.0085, 0.062, 0.0125, 0.070, 0.0110, 0.074, 0.0060);
        return b.mesh;
    }
}
