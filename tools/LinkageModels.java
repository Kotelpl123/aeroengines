import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What joins gear levers to gearboxes that stand apart from them, in pieces that LinkageRenderer puts together. Their Z axis
 * stands out from what they are screwed to; a cable leaves a gearbox along their X axis, and runs through a clip along it.
 */
class LinkageModels extends Kit {
    /** The same as in gearbox/LinkageEnds. */
    static final double PIN = 0.045, ABOVE = 0.056, BRACKET = 0.118;
    /** The middle of a cable from the wall, as in gearbox/Laying; and how thick cables and rods are, as in sim/Linkage. */
    static final double OFF = 0.022, CABLE = 0.0085, ROD = 0.011;

    static Map<String, Mesh> all() {
        Map<String, Mesh> all = new LinkedHashMap<>();
        all.put("linkage_gland", make(LinkageModels::gland));
        all.put("linkage_socket", make(LinkageModels::socket));
        all.put("linkage_shaft", make(LinkageModels::shaft));
        all.put("linkage_arm", make(LinkageModels::arm));
        all.put("linkage_bracket", make(LinkageModels::bracket));
        all.put("linkage_joint", make(LinkageModels::joint));
        all.put("linkage_clip", make(LinkageModels::clip));
        return all;
    }

    private static Mesh make(java.util.function.Consumer<EngineBuilder> draw) {
        EngineBuilder b = new EngineBuilder();
        draw.accept(b);
        return b.mesh;
    }

    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** Where the cable comes out of the lever's box: a flange, a nut, and a sleeve that keeps it from kinking. */
    private static void gland(EngineBuilder b) {
        b.mat("engine_black", 0.2);
        b.turned(24, -0.004, 0.030, 0.004, 0.030, 0.0055, 0.028);
        b.bolts(0.0055, 0.0235, 4, 0.0035, 0.0025);
        b.mat("steel_light", 0.2);
        b.turned(6, 0.0055, 0.0185, 0.0175, 0.0185);
        b.turned(16, 0.0175, 0.0135, 0.0220, 0.0135);
        b.mat("rubber", 0.2);
        b.turned(16, 0.0215, 0.0125, 0.0300, 0.0120, 0.0320, 0.0110, 0.0345, 0.0118, 0.0370, 0.0106, 0.0395, 0.0113, 0.0420, 0.0100, 0.0560, 0.0088);
    }

    /** Where the rod comes out of the lever's box: a ball in a cup, under a rubber boot. */
    private static void socket(EngineBuilder b) {
        b.mat("engine_black", 0.2);
        b.turned(24, -0.004, 0.036, 0.004, 0.036, 0.0055, 0.034);
        b.bolts(0.0055, 0.0295, 4, 0.0035, 0.0025);
        b.mat("rubber", 0.2);
        b.turned(24, 0.0055, 0.0245, 0.0090, 0.0265, 0.0130, 0.0235, 0.0165, 0.0245, 0.0205, 0.0205, 0.0240, 0.0190, 0.0275, 0.0130, 0.0290, 0.0);
    }

    /** The shaft of the selector, that comes up out of the case through a cover with three bolts. */
    private static void shaft(EngineBuilder b) {
        b.mat("alu", 0.3);
        b.turned(28, -0.022, 0.0275, 0.0040, 0.0275, 0.0060, 0.0260);
        b.turned(24, 0.0060, 0.0180, 0.0220, 0.0150, 0.0245, 0.0135);
        b.bolts(0.0060, 0.0222, 3, 0.0036, 0.0035);
        b.mat("black", 0.1);
        b.turned(20, 0.0240, 0.0118, 0.0265, 0.0118, 0.0275, 0.0100);
        b.mat("steel_light", 0.2);
        b.turned(16, 0.0270, 0.0072, 0.0660, 0.0072, 0.0675, 0.0058);
    }

    /** On top of that shaft: clamped to it at one end, with a ball at the other. */
    private static void arm(EngineBuilder b) {
        b.mat("steel", 0.3);
        b.turned(20, 0.0380, 0.0125, 0.0395, 0.0135, 0.0505, 0.0135, 0.0520, 0.0125);
        b.casting(0, 0.5 * PIN, 0.0150, PIN + 0.004, 0.0040, 0.0415, 0.0475);
        b.push();
        b.translate(0, PIN, 0);
        b.turned(18, 0.0405, 0.0100, 0.0485, 0.0100);
        b.mat("steel_light", 0.1);
        b.turned(16, 0.0485, 0.0045, ABOVE - 0.0070, 0.0045, ABOVE - 0.0050, 0.0070, ABOVE, 0.0088, ABOVE + 0.0050, 0.0070, ABOVE + 0.0080, 0.0035, ABOVE + 0.0085, 0);
        b.pop();
        // the nut that holds it on the shaft
        b.turned(6, 0.0520, 0.0120, 0.0605, 0.0120);
    }

    /** A folded plate that stands beside the shaft and holds the sheath, so that only the wire in it moves. */
    private static void bracket(EngineBuilder b) {
        b.mat("engine_black", 0.3);
        b.box(-0.0280, 0.0200, -0.0005, BRACKET + 0.0025, 0.0640, 0.0040);
        b.box(-0.0280, -0.0200, -0.0005, -0.0215, 0.0640, 0.0040);
        b.box(BRACKET - 0.0025, 0.0260, 0.0040, BRACKET + 0.0025, 0.0640, ABOVE + 0.0180);
        // its edge is folded over, that it does not give
        b.box(0.0200, 0.0605, 0.0040, BRACKET - 0.0025, 0.0640, 0.0150);
        b.mat("steel_light", 0.1);
        for (double x : new double[]{-0.0180, 0.0300}) {
            b.push();
            b.translate(x, 0.0520, 0);
            b.turned(6, 0.0040, 0.0058, 0.0085, 0.0058);
            b.pop();
        }
        b.push();
        b.aim(v(BRACKET, PIN, ABOVE), v(1, 0, 0), v(0, 1, 0));
        b.turned(6, -0.0095, 0.0140, -0.0025, 0.0140);
        b.turned(6, 0.0025, 0.0140, 0.0095, 0.0140);
        b.turned(16, -0.0190, 0.0065, -0.0175, 0.0090, 0.0220, 0.0090);
        b.mat("rubber", 0.2);
        b.turned(16, 0.0200, 0.0115, 0.0270, 0.0112, 0.0290, 0.0102, 0.0315, 0.0108, 0.0400, 0.0090);
        b.pop();
    }

    /** The eye at the end of a rod, with its lock nut; the rod runs along Z from the middle of the ball. */
    private static void joint(EngineBuilder b) {
        b.mat("steel", 0.2);
        b.turned(20, -0.0155, 0, -0.0150, 0.0060, -0.0110, 0.0115, -0.0050, 0.0150, 0, 0.0158, 0.0050, 0.0150, 0.0110, 0.0118, 0.0180, 0.0098, 0.0300, 0.0098);
        b.mat("brass", 0.1);
        b.turned(6, 0.0300, 0.0165, 0.0390, 0.0165);
        b.mat("steel_light", 0.1);
        b.turned(16, 0.0390, 0.0130, 0.0560, 0.0130, 0.0580, ROD);
    }

    /** A rubber-lined clip with one screw. */
    private static void clip(EngineBuilder b) {
        double inner = CABLE - 0.0004, lining = inner + 0.0030, outer = lining + 0.0014;
        b.push();
        b.aim(v(0, 0, OFF), v(1, 0, 0), v(0, 1, 0));
        b.mat("rubber", 0.1);
        b.shell(20, -0.0095, inner, -0.0095, lining, 0.0095, lining, 0.0095, inner);
        b.mat("steel_light", 0.2);
        b.shell(20, -0.0075, lining, -0.0075, outer, 0.0075, outer, 0.0075, lining);
        b.pop();
        // both ends of the strap lie on top of each other under the screw
        b.box(-0.0075, 0.0060, OFF - outer - 0.0002, 0.0075, 0.0440, OFF - outer + 0.0030);
        b.mat("engine_black", 0.2);
        b.box(-0.0095, -0.0120, 0, 0.0095, 0.0450, OFF - outer);
        b.mat("steel", 0.1);
        b.push();
        b.translate(0, 0.0330, OFF - outer + 0.0030);
        b.turned(16, 0, 0.0070, 0.0012, 0.0070);
        b.turned(6, 0.0012, 0.0052, 0.0060, 0.0052);
        b.pop();
    }

    // ------------------------------------------------------------------ pictures

    /** One end on a gearbox and one at a lever, to look at while working on them. */
    static Mesh scene(Mesh gearbox, double[] foot, boolean rod) {
        EngineBuilder b = new EngineBuilder();
        GearboxModels.moved(b, gearbox);
        b.push();
        // as LinkageEnds.gearbox on the side towards the front of the box
        b.translate(foot[0] + 0.5, foot[1] + 0.5, foot[2] + 0.5);
        b.basis(v(0, 0, -1), v(-1, 0, 0), v(0, 1, 0));
        GearboxModels.moved(b, all().get("linkage_shaft"));
        GearboxModels.moved(b, all().get("linkage_arm"));
        if (rod) {
            b.push();
            b.aim(v(0, PIN, ABOVE), v(1, 0.1, 0.25), v(0, 1, 0));
            GearboxModels.moved(b, all().get("linkage_joint"));
            b.mat("steel_light", 0.2);
            b.turned(14, 0.02, ROD, 0.6, ROD);
            b.pop();
        } else {
            GearboxModels.moved(b, all().get("linkage_bracket"));
            b.mat("steel_light", 0.2);
            b.rod(v(0, PIN, ABOVE), v(BRACKET - 0.01, PIN, ABOVE), 0.0030, 8, true);
            b.mat("rubber", 0.2);
            b.pipe(CABLE, 10, false, v(BRACKET, PIN, ABOVE), v(0.42, PIN, ABOVE), v(0.52, PIN, -0.30));
        }
        b.pop();
        return b.mesh;
    }

    /** A cable in a clip on a wall. */
    static Mesh clipped() {
        EngineBuilder b = new EngineBuilder();
        GearboxModels.moved(b, all().get("linkage_clip"));
        b.mat("rubber", 0.2);
        b.rod(v(-0.06, 0, OFF), v(0.06, 0, OFF), CABLE, 12, true);
        return b.mesh;
    }

    /** For the inventory: a rod with an eye at each end. */
    static Mesh rodPicture() {
        EngineBuilder b = new EngineBuilder();
        for (int s : new int[]{-1, 1}) {
            b.push();
            b.aim(v(s * 0.115, s * 0.115, 0), v(-s, -s, 0), v(0, 0, 1));
            b.mat("steel", 0.2);
            b.turned(20, -0.026, 0, -0.024, 0.014, -0.012, 0.024, 0, 0.027, 0.012, 0.024, 0.026, 0.016, 0.050, 0.016);
            b.mat("bore", 0.1);
            b.push();
            b.aim(v(0, 0, 0), v(1, 0, 0), v(0, 1, 0));
            b.turned(14, -0.0275, 0.011, 0.0275, 0.011);
            b.pop();
            b.mat("brass", 0.1);
            b.turned(6, 0.050, 0.026, 0.066, 0.026);
            b.mat("steel_light", 0.2);
            b.turned(14, 0.060, 0.0165, 0.17, 0.0165);
            b.pop();
        }
        return b.mesh;
    }

    /** For the inventory: a coil of cable whose wire looks out at both ends. */
    static Mesh cablePicture() {
        EngineBuilder b = new EngineBuilder();
        b.rotateX(-90);
        double r = 0.0125;
        b.mat("rubber", 0.3);
        for (int i = 0; i < 3; i++) {
            b.torus(0.024 * i, 0.105 + (i == 1 ? 0.006 : 0), r, 30, 10);
        }
        b.mat("brass", 0.2);
        for (double a : new double[]{0.7, 2.8, 4.9}) {
            b.push();
            b.basis(v(Math.cos(a), Math.sin(a), 0), v(-Math.sin(a), Math.cos(a), 0), v(0, 0, 1));
            b.box(0.086, -0.008, -0.016, 0.128, 0.008, 0.064);
            b.pop();
        }
        for (int s : new int[]{-1, 1}) {
            double z = s < 0 ? 0 : 0.048;
            b.mat("rubber", 0.3);
            b.pipe(r, 10, false, v(0.02, s * 0.105, z), v(0.09, s * 0.110, z), v(0.125, s * 0.130, z));
            b.push();
            b.aim(v(0.125, s * 0.130, z), v(0.035, s * 0.020, 0), v(0, 0, 1));
            b.mat("steel_light", 0.2);
            b.turned(6, -0.004, 0.0190, 0.014, 0.0190);
            b.turned(12, 0.014, 0.0135, 0.036, 0.0135);
            b.turned(8, 0.036, 0.0050, 0.064, 0.0050);
            b.turned(12, 0.060, 0.0115, 0.076, 0.0115);
            b.pop();
        }
        return b.mesh;
    }
}
