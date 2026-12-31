import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Exhaust pipes, mufflers and what goes on their ends. Each is drawn round the middle of its block and points up (+Y); the
 * heater alone lies along X. All of them join with the same flanges.
 */
class ExhaustModels extends Kit {
    /** Radius of the pipe, and of its flanges. */
    static final double R = 0.150, FLANGE = 0.188;
    private static final int SEG = 28;

    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    /** What is drawn runs along local Z from -0.5 to 0.5, which is up in the block. */
    private static Mesh make(Consumer<EngineBuilder> draw) {
        EngineBuilder b = new EngineBuilder();
        b.translate(0.5, 0.5, 0.5);
        b.rotateX(-90);
        draw.accept(b);
        return b.mesh;
    }

    /** The pieces that a pipe is put together from, by the shape it has; bare, and bound with heat tape. */
    static Map<String, Mesh> tubes(boolean wrapped) {
        Map<String, Mesh> all = new LinkedHashMap<>();
        all.put("straight", make(b -> straight(b, wrapped)));
        all.put("elbow", make(b -> elbow(b, wrapped)));
        all.put("hub", make(b -> {
            skin(b, wrapped);
            double r = R + (wrapped ? 0.024 : 0.014);
            double[] profile = new double[22];
            for (int i = 0; i <= 10; i++) {
                double a = Math.PI * i / 10;
                profile[2 * i] = -r * Math.cos(a);
                profile[2 * i + 1] = r * Math.sin(a);
            }
            b.shell(SEG, profile);
        }));
        all.put("arm", make(b -> {
            skin(b, wrapped);
            double r = radius(wrapped);
            b.shell(SEG, 0.06, r, 0.38, r, 0.452, r);
            if (wrapped) {
                tie(b, 0.42, r);
            } else {
                weld(b, 0.10);
            }
            end(b, 1);
        }));
        return all;
    }

    private static double radius(boolean wrapped) {
        return wrapped ? R + 0.012 : R;
    }

    private static void skin(EngineBuilder b, boolean wrapped) {
        b.mat(wrapped ? "heat_wrap" : "exhaust", 0.5);
    }

    private static void straight(EngineBuilder b, boolean wrapped) {
        double r = radius(wrapped);
        skin(b, wrapped);
        b.shell(SEG, -0.452, r, -0.38, r, 0.38, r, 0.452, r);
        if (wrapped) {
            tie(b, -0.42, r);
            tie(b, 0.42, r);
        } else {
            // rolled from sheet and welded along its length, then two lengths together
            b.mat("steel", 0.2);
            b.around(-60);
            b.box(r - 0.003, -0.005, -0.44, r + 0.004, 0.005, 0.44);
            b.pop();
            weld(b, 0);
        }
        end(b, -1);
        end(b, 1);
    }

    /** From above to the right: a quarter turn welded from short pieces, as exhaust bends are made. */
    private static void elbow(EngineBuilder b, boolean wrapped) {
        double r = radius(wrapped);
        int pieces = wrapped ? 9 : 5;
        // local z is up, local x to the right
        double[][] at = new double[pieces + 1][];
        for (int i = 0; i <= pieces; i++) {
            double a = Math.PI / 2 * i / pieces;
            at[i] = v(0.5 - 0.5 * Math.cos(a), 0, 0.5 - 0.5 * Math.sin(a));
        }
        skin(b, wrapped);
        bend(b, r, at);
        for (int e = 0; e < 2; e++) {
            b.push();
            if (e == 1) {
                b.rotateY(90);
            }
            if (wrapped) {
                tie(b, 0.42, r);
            }
            end(b, 1);
            b.pop();
        }
    }

    /** Where the pieces of the elbow are welded; apart, because the shade under a bead would spread over the whole piece. */
    static Mesh elbowWelds() {
        return make(b -> {
            int pieces = 5;
            double r = R;
            double[][] at = new double[pieces + 1][];
            for (int i = 0; i <= pieces; i++) {
                double a = Math.PI / 2 * i / pieces;
                at[i] = v(0.5 - 0.5 * Math.cos(a), 0, 0.5 - 0.5 * Math.sin(a));
            }
            for (int i = 1; i < pieces; i++) {
                b.push();
                b.aim(at[i], sub(at[i + 1], at[i - 1]), v(0, 1, 0));
                b.mat("steel", 0.2);
                b.shell(SEG, -0.006, r - 0.002, -0.004, r + 0.005, 0.004, r + 0.005, 0.006, r - 0.002);
                b.pop();
            }
        });
    }

    /** A tube of straight pieces, each cut at an angle where it meets the next. */
    private static void bend(EngineBuilder b, double r, double[][] at) {
        int n = at.length;
        double[][][] ring = new double[n][SEG + 1][], normal = new double[n][SEG + 1][];
        for (int i = 0; i < n; i++) {
            double a = Math.PI / 2 * i / (n - 1);
            // out of the bend, and across it
            double[] out = v(-Math.cos(a), 0, -Math.sin(a)), side = v(0, 1, 0);
            for (int k = 0; k <= SEG; k++) {
                double t = 2 * Math.PI * k / SEG;
                normal[i][k] = add(scale(out, Math.cos(t)), scale(side, Math.sin(t)));
                ring[i][k] = add(at[i], scale(normal[i][k], r));
            }
        }
        double u = 0, piece = len(sub(at[1], at[0])) / 0.5;
        for (int i = 0; i < n - 1; i++) {
            double v0 = piece * i % 1, v1 = v0 + piece;
            if (v1 > 1) {
                v0 = 0;
                v1 = piece;
            }
            for (int k = 0; k < SEG; k++) {
                double ua = u + k / (double) SEG, ub = u + (k + 1) / (double) SEG;
                b.poly(new double[][]{ring[i][k], ring[i][k + 1], ring[i + 1][k + 1], ring[i + 1][k]}, new double[][]{{ua, v0}, {ub, v0}, {ub, v1}, {ua, v1}},
                    new double[][]{normal[i][k], normal[i][k + 1], normal[i + 1][k + 1], normal[i + 1][k]}, add(normal[i][k], normal[i][k + 1]));
            }
        }
    }

    private static void weld(EngineBuilder b, double z) {
        b.mat("steel", 0.2);
        b.shell(SEG, z - 0.007, R - 0.002, z - 0.004, R + 0.006, z + 0.004, R + 0.006, z + 0.007, R - 0.002);
    }

    /** A steel cable tie that holds the tape. */
    private static void tie(EngineBuilder b, double z, double r) {
        b.mat("steel_light", 0.2);
        b.shell(SEG, z - 0.010, r, z - 0.010, r + 0.005, z + 0.010, r + 0.005, z + 0.010, r);
        b.box(r - 0.002, -0.016, z - 0.013, r + 0.012, 0.016, z + 0.013);
    }

    /** A flange on the end at +0.5 or -0.5, half of a clamp round it, and the dark inside. */
    private static void end(EngineBuilder b, int s) {
        b.push();
        if (s < 0) {
            b.rotateX(180);
        }
        b.mat("steel", 0.3);
        b.shell(SEG, 0.4515, R - 0.002, 0.468, FLANGE - 0.012, 0.474, FLANGE, 0.5, FLANGE, 0.5, 0.128);
        b.bolts(0.474, FLANGE - 0.017, 6, 0.010, -0.014);
        // the ring that seals the joint, and the weld behind the flange
        b.mat("copper", 0.2);
        b.shell(SEG, 0.4965, FLANGE, 0.4965, FLANGE + 0.004, 0.5, FLANGE + 0.004, 0.5, FLANGE);
        b.mat("steel_light", 0.2);
        b.shell(SEG, 0.444, R, 0.448, R + 0.006, 0.456, R + 0.006);
        b.mat("burnt", 0.3);
        b.shell(SEG, 0.5, 0.128, 0.36, 0.128);
        b.mat("bore", 0.3);
        b.shell(SEG, 0.36, 0.128, 0.36, 0);
        b.pop();
    }

    // ------------------------------------------------------------------ in the line

    /** Straight through: a polished can with a seam and rolled ends. */
    static Mesh straightMuffler() {
        return make(b -> {
            stubs(b, 0.40);
            // the ends, blued by the heat, and the polished can between them
            b.mat("exhaust", 0.5);
            b.shell(36, -0.405, R, -0.388, 0.196, -0.352, 0.240, -0.332, 0.258);
            b.shell(36, 0.332, 0.258, 0.352, 0.240, 0.388, 0.196, 0.405, R);
            b.mat("steel_light", 0.6);
            b.shell(36, -0.332, 0.262, -0.20, 0.262, 0.20, 0.262, 0.332, 0.262);
            b.mat("steel", 0.3);
            for (double z : new double[]{-0.326, 0.326}) {
                b.shell(36, z - 0.014, 0.222, z - 0.013, 0.271, z + 0.013, 0.271, z + 0.014, 0.222);
                // rivets round each end
                b.mat("steel_light", 0.1);
                for (int i = 0; i < 24; i++) {
                    b.around(15 * i + 7.5);
                    b.rod(v(0.260, 0, 0.93 * z - Math.signum(z) * 0.006), v(0.267, 0, 0.93 * z - Math.signum(z) * 0.006), 0.0065, 6, true);
                    b.pop();
                }
                b.mat("steel", 0.3);
            }
            // two bands with a bolt through their ears, by which it hangs
            for (double z : new double[]{-0.17, 0.17}) {
                b.mat("steel", 0.3);
                b.shell(36, z - 0.020, 0.262, z - 0.018, 0.269, z + 0.018, 0.269, z + 0.020, 0.262);
                b.around(135);
                b.box(0.264, -0.016, z - 0.018, 0.300, -0.008, z + 0.018);
                b.box(0.264, 0.008, z - 0.018, 0.300, 0.016, z + 0.018);
                b.mat("steel_light", 0.1);
                b.rod(v(0.284, -0.028, z), v(0.284, 0.028, z), 0.008, 6, true);
                b.pop();
            }
            // the folded seam, spot welded, and the plate with its number
            b.box(-0.010, -0.270, -0.305, 0.010, -0.258, 0.305);
            for (int i = 0; i < 9; i++) {
                b.mat("steel_light", 0.1);
                b.rod(v(0, -0.268, -0.28 + 0.07 * i), v(0, -0.273, -0.28 + 0.07 * i), 0.006, 6, true);
            }
            b.push();
            b.rotateZ(-90);
            b.plate(-0.263, -0.030, -0.06, 0.06, 0.060, 0);
            b.pop();
            hanger(b, 0.262);
        });
    }

    /** Big and flat, of pressed sheet with ribs. */
    static Mesh chamberMuffler() {
        return make(b -> {
            stubs(b, 0.43);
            // the ribs are pressed into the same sheet
            b.mat("sheet", 0.9);
            double[] ribs = {-0.200, -0.075, 0.075, 0.200};
            double[][][] body = new double[2 + 4 * ribs.length][][];
            double[] along = new double[body.length];
            along[0] = -0.366;
            along[body.length - 1] = 0.366;
            body[0] = body[body.length - 1] = b.roundedRect(0, 0, 0.700, 0.560, 0.200);
            for (int i = 0; i < ribs.length; i++) {
                for (int k = 0; k < 4; k++) {
                    along[1 + 4 * i + k] = ribs[i] + new double[]{-0.030, -0.018, 0.018, 0.030}[k];
                    body[1 + 4 * i + k] = k == 0 || k == 3 ? b.roundedRect(0, 0, 0.700, 0.560, 0.200) : b.roundedRect(0, 0, 0.726, 0.586, 0.210);
                }
            }
            b.loft(body, along, false, false);
            b.loft(new double[][][]{b.roundedRect(0, 0, 0.700, 0.560, 0.200), b.roundedRect(0, 0, 0.44, 0.38, 0.170)}, new double[]{0.385, 0.430}, false, true);
            b.loft(new double[][][]{b.roundedRect(0, 0, 0.44, 0.38, 0.170), b.roundedRect(0, 0, 0.700, 0.560, 0.200)}, new double[]{-0.430, -0.385}, true, false);
            b.mat("steel", 0.4);
            for (double z : new double[]{-0.385, 0.385}) {
                b.casting(0, 0, 0.736, 0.596, 0.215, z - 0.0195, z + 0.0195);
            }
            // rivets along both rims
            for (double z : new double[]{-0.3655, 0.3655}) {
                b.studs(b.roundedRect(0, 0, 0.722, 0.582, 0.208), 32, z, 0.0085, z < 0 ? 0.008 : -0.008);
            }
            // straps that hold the wool jacket, with their screws
            for (double z : new double[]{-0.29, 0.29}) {
                b.mat("steel_light", 0.3);
                b.casting(0, 0, 0.712, 0.572, 0.204, z - 0.016, z + 0.016);
                b.box(-0.030, 0.284, z - 0.022, 0.030, 0.304, z + 0.022);
                b.rod(v(-0.045, 0.297, z), v(0.045, 0.297, z), 0.007, 6, true);
            }
            b.push();
            b.translate(0, 0.292, 0);
            b.mat("data_plate", 0.1);
            b.box(-0.075, -0.004, -0.045, 0.075, 0.002, 0.045, "data_plate", true);
            b.pop();
        });
    }

    /** A can with a ceramic honeycomb in it, rings that shield what is near from its heat, and a probe that measures the gas. */
    static Mesh catalyst() {
        return make(b -> {
            stubs(b, 0.40);
            b.mat("exhaust", 0.5);
            b.shell(28, -0.41, R, -0.27, 0.235, -0.25, 0.245, 0.25, 0.245, 0.27, 0.235, 0.41, R);
            b.mat("steel", 0.3);
            for (double z : new double[]{-0.265, 0.265}) {
                b.shell(28, z - 0.014, 0.238, z - 0.010, 0.254, z + 0.010, 0.254, z + 0.014, 0.238);
            }
            // the shield: rings that overlap
            for (int k = 0; k < 4; k++) {
                double z = -0.226 + 0.113 * k;
                b.mat("alu_smooth", 0.5);
                b.shell(36, z + 0.122, 0.2530, z, 0.2790, z, 0.2845, z + 0.004, 0.2845, z + 0.122, 0.2580, z + 0.122, 0.2530);
                // slots for the air
                b.mat("bore", 0.1);
                for (int i = 0; i < 18; i++) {
                    b.around(20 * i + 10 * (k % 2));
                    b.push();
                    b.translate(0.2712, 0, z + 0.066);
                    b.rotateY(-12.6);
                    b.box(-0.002, -0.024, -0.009, 0.0022, 0.024, 0.009);
                    b.pop();
                    b.pop();
                }
            }
            b.mat("steel_light", 0.2);
            for (double z : new double[]{-0.235, 0.235}) {
                b.shell(28, z - 0.012, 0.246, z - 0.012, 0.288, z + 0.012, 0.288, z + 0.012, 0.246);
            }
            // the probe
            b.push();
            b.rotateZ(-90);
            b.push();
            b.aim(v(0.200, 0, -0.335), v(0.86, 0, -0.51), v(0, 1, 0));
            b.mat("steel", 0.2);
            b.rod(v(0, 0, -0.02), v(0, 0, 0.022), 0.026, 14, true);
            b.mat("brass", 0.2);
            b.rod(v(0, 0, 0.022), v(0, 0, 0.044), 0.021, 6, true);
            b.mat("steel_light", 0.2);
            b.rod(v(0, 0, 0.044), v(0, 0, 0.090), 0.014, 12, true);
            b.pop();
            b.mat("cable", 0.1);
            b.pipe(0.0065, 6, false, v(0.270, 0, -0.378), v(0.300, 0, -0.360), v(0.306, 0.02, -0.29), v(0.296, 0.05, -0.20), v(0.296, 0.05, 0.10), v(0.292, 0.05, 0.24));
            b.pop();
        });
    }

    /** A drum round the pipe that lets in cool air through its slots: nothing glows when it comes out. */
    static Mesh flameDamper() {
        return make(b -> {
            stubs(b, 0.42);
            b.mat("burnt", 0.5);
            b.shell(28, -0.43, R, -0.38, 0.215, -0.36, 0.250, 0.36, 0.250, 0.38, 0.215, 0.43, R);
            for (double z : new double[]{-0.36, 0, 0.36}) {
                b.mat("steel", 0.4);
                b.shell(36, z - 0.022, 0.205, z - 0.021, 0.270, z + 0.021, 0.270, z + 0.022, 0.205);
                b.mat("steel_light", 0.1);
                for (int i = 0; i < 14; i++) {
                    b.around(360.0 / 14 * (i + 0.5));
                    b.rod(v(0.268, 0, z), v(0.276, 0, z), 0.008, 6, true);
                    b.pop();
                }
            }
            for (int i = 0; i < 14; i++) {
                b.around(360.0 / 14 * i);
                for (int s = -1; s <= 1; s += 2) {
                    b.mat("bore", 0.2);
                    b.box(0.246, -0.017, s * 0.18 - 0.115, 0.2515, 0.017, s * 0.18 + 0.115);
                    // the lip that turns the air inwards
                    b.mat("exhaust", 0.3);
                    b.push();
                    b.translate(0.250, 0.019, s * 0.18);
                    b.rotateZ(28);
                    b.box(-0.003, -0.004, -0.118, 0.026, 0.003, 0.118);
                    b.pop();
                }
                b.pop();
            }
        });
    }

    /** Pipe through a box of copper fins under a thick plate. Lies along X, the plate is on top. */
    static Mesh heater() {
        EngineBuilder b = new EngineBuilder();
        b.translate(0.5, 0.5, 0.5);
        b.push();
        b.rotateY(90);
        stubs(b, 0.42);
        b.pop();
        b.mat("engine_black", 0.5);
        b.box(-0.43, -0.43, -0.43, 0.43, -0.37, 0.43);
        for (int x = -1; x <= 1; x += 2) {
            b.mat("sheet", 0.5);
            b.box(x * 0.415 - 0.015, -0.37, -0.40, x * 0.415 + 0.015, 0.40, 0.40);
            b.mat("engine_black", 0.3);
            for (int z = -1; z <= 1; z += 2) {
                b.box(x * 0.40 - 0.035, -0.37, z * 0.40 - 0.030, x * 0.40 + 0.035, 0.40, z * 0.40 + 0.030);
            }
        }
        b.mat("copper", 0.8);
        double sub = b.sub;
        b.sub = 0.4;
        for (int i = 0; i < 15; i++) {
            double x = -0.350 + 0.050 * i;
            b.box(x - 0.006, -0.35, -0.385, x + 0.006, 0.395, 0.385);
        }
        b.sub = sub;
        // tubes that carry the heat up into the plate
        b.mat("brass", 0.3);
        for (int z = -1; z <= 1; z += 2) {
            for (int k = 0; k < 2; k++) {
                b.rod(v(-0.40, -0.18 + 0.36 * k, z * 0.392), v(0.40, -0.18 + 0.36 * k, z * 0.392), 0.022, 10, false);
            }
        }
        b.mat("steel", 0.5);
        b.box(-0.4375, 0.40, -0.4375, 0.4375, 0.47, 0.4375);
        b.mat("copper", 0.5);
        b.box(-0.39, 0.47, -0.39, 0.39, 0.5, 0.39);
        b.mat("steel_light", 0.1);
        for (int i = 0; i < 4; i++) {
            double x = i % 2 == 0 ? -0.415 : 0.415, z = i < 2 ? -0.415 : 0.415;
            b.rod(v(x, 0.47, z), v(x, 0.484, z), 0.014, 6, true);
        }
        return b.mesh;
    }

    private static void stubs(EngineBuilder b, double from) {
        b.mat("exhaust", 0.5);
        b.shell(SEG, -0.452, R, -from, R);
        b.shell(SEG, from, R, 0.452, R);
        end(b, -1);
        end(b, 1);
    }

    /** Two eyes with rubber in them, by which it hangs. */
    private static void hanger(EngineBuilder b, double r) {
        for (int s = -1; s <= 1; s += 2) {
            b.push();
            b.translate(s * (r + 0.004), 0, 0);
            b.mat("steel", 0.2);
            b.box(-0.006, -0.05, -0.05, 0.006, 0.05, 0.05);
            b.pop();
        }
    }

    // ------------------------------------------------------------------ ends

    static Mesh tip() {
        return make(b -> {
            b.mat("exhaust", 0.5);
            b.shell(SEG, -0.452, R, -0.38, R, -0.22, R);
            end(b, -1);
            weld(b, -0.22);
            b.mat("alu", 0.5);
            b.shell(32, -0.225, 0.156, -0.15, 0.157, 0.00, 0.176, 0.12, 0.214, 0.160, 0.232, 0.172, 0.234, 0.180, 0.228, 0.176, 0.216);
            b.mat("burnt", 0.4);
            b.shell(32, 0.176, 0.216, 0.12, 0.200, 0.00, 0.162, -0.12, 0.140);
            b.mat("bore", 0.3);
            b.shell(32, -0.12, 0.140, -0.12, 0);
            b.mat("steel_light", 0.2);
            b.shell(28, -0.200, 0.156, -0.200, 0.165, -0.175, 0.165, -0.175, 0.156);
            b.box(-0.022, 0.160, -0.200, 0.022, 0.186, -0.175);
            b.rod(v(-0.034, 0.175, -0.1875), v(0.034, 0.175, -0.1875), 0.006, 6, true);
        });
    }

    /** A lid on a hinge, with a weight that shuts it when nothing blows from below. */
    static Mesh flap(boolean open) {
        return make(b -> {
            b.mat("exhaust", 0.5);
            b.shell(SEG, -0.452, R, -0.38, R, -0.06, R);
            b.shell(SEG, 0.0, R, 0.029, R);
            end(b, -1);
            b.mat("steel", 0.3);
            b.shell(SEG, 0.03, R, 0.03, R + 0.010, 0.05, R + 0.010, 0.05, 0.132);
            b.mat("burnt", 0.3);
            b.shell(SEG, 0.05, 0.132, -0.12, 0.132);
            b.mat("bore", 0.3);
            b.shell(SEG, -0.12, 0.132, -0.12, 0);
            // the clamp with the hinge
            b.mat("steel_light", 0.3);
            b.shell(SEG, -0.055, R, -0.055, R + 0.012, 0.000, R + 0.012, 0.000, R);
            for (int s = -1; s <= 1; s += 2) {
                b.box(0.150, s * 0.028 - 0.005, -0.045, 0.200, s * 0.028 + 0.005, 0.080);
            }
            b.rod(v(0.188, -0.045, 0.066), v(0.188, 0.045, 0.066), 0.009, 8, true);
            b.push();
            b.translate(0.188, 0, 0.066);
            b.rotateY(open ? 58 : 0);
            b.mat("steel", 0.3);
            b.push();
            b.translate(-0.188, 0, 0);
            b.turned(24, -0.010, 0.166, 0.002, 0.168, 0.006, 0.150, 0.010, 0.06);
            b.pop();
            b.box(-0.300, -0.018, 0.000, 0.012, 0.018, 0.016);
            // the weight sticks out on the other side
            b.box(0.0, -0.010, -0.004, 0.060, 0.010, 0.010);
            b.mat("engine_black", 0.2);
            b.rod(v(0.062, -0.030, 0.002), v(0.062, 0.030, 0.002), 0.024, 14, true);
            b.pop();
        });
    }

    // ------------------------------------------------------------------ for pictures

    /** A line put together the way it is in the game: up to look at. */
    static Mesh sample() {
        Mesh all = new Mesh();
        Map<String, Mesh> bare = tubes(false), bound = tubes(true);
        for (Mesh piece : bare.values()) {
            AO.bake(0.08, null, piece);
        }
        for (Mesh piece : bound.values()) {
            AO.bake(0.08, null, piece);
        }
        all.append(bare.get("straight"), 0, 0, 0);
        all.append(chamberMuffler(), 0, 1, 0);
        all.append(bare.get("elbow"), 0, -1, 0);
        all.append(turn(straightMuffler()), 1, -1, 0);
        all.append(turn(bound.get("straight")), 2, -1, 0);
        all.append(turn(catalyst()), 3, -1, 0);
        all.append(turn(bare.get("hub")), 4, -1, 0);
        all.append(bare.get("arm"), 4, -1, 0);
        all.append(turn(bare.get("arm")), 4, -1, 0);
        all.append(turnBack(bare.get("arm")), 4, -1, 0);
        all.append(flameDamper(), 4, 0, 0);
        all.append(tip(), 4, 1, 0);
        all.append(heater(), 5, -1, 0);
        all.append(turn(bound.get("straight")), 6, -1, 0);
        all.append(turn(flap(true)), 7, -1, 0);
        all.append(flap(false), 0, 2, 0);
        return all;
    }

    /** From up to the right (+X). */
    static Mesh turn(Mesh m) {
        return turned(m, 1);
    }

    static Mesh turnBack(Mesh m) {
        return turned(m, -1);
    }

    private static Mesh turned(Mesh m, int s) {
        Mesh out = new Mesh();
        for (var e : m.faces.entrySet()) {
            for (int[][] f : e.getValue()) {
                double[][] p = new double[f.length][], t = new double[f.length][], n = new double[f.length][];
                double[] c = new double[f.length];
                for (int i = 0; i < f.length; i++) {
                    double[] q = m.pos.get(f[i][0] - 1), w = m.nrm.get(f[i][2] - 1);
                    p[i] = v(0.5 + s * (q[1] - 0.5), 0.5 - s * (q[0] - 0.5), q[2]);
                    n[i] = v(s * w[1], -s * w[0], w[2]);
                    t[i] = m.uv.get(f[i][1] - 1);
                    c[i] = m.shadeOf(f[i]);
                }
                out.addColored(e.getKey(), p, t, n, c);
            }
        }
        return out;
    }
}
