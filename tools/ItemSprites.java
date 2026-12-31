import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** 32x32 inventory pictures of the parts, drawn from small 3D models so that they match the engines. */
class ItemSprites extends Kit {
    private static final int KEY = 0xFFFF00FF;

    static void all(Path dir) throws IOException {
        Files.createDirectories(dir);
        sprite(dir, "cylinder", cylinder(), -32, 24);
        sprite(dir, "crankshaft", crankshaft(), -66, 16);
        sprite(dir, "turbine_disc", disc(), 28, 16);
        sprite(dir, "combustion_chamber", chamber(), -40, 22);
        sprite(dir, "rocket_nozzle", nozzle(), -28, -14);
        sprite(dir, "starter_cartridge", cartridge(), -36, 26);
        sprite(dir, "repair_kit", toolbox(), 32, 24);
        sprite(dir, "propellant_grain", grain(), -34, 34);
        sprite(dir, "xenon_bottle", xenon(), -34, 16);
        sprite(dir, "torque_wrench", wrench(), 0, 12);
        parts(dir);
        gearboxes(dir);
        WorkshopSprites.all(dir);
    }

    /** The pictures of most parts are those very parts, taken out of the engine models. */
    private static void parts(Path dir) throws IOException {
        Mesh boxer = whole("boxer_engine", PistonModels.boxer());
        cut(dir, "engine_piston", boxer, 60, 18, 0, "piston#0");
        cut(dir, "oil_sump", boxer, 40, 30, 0, "sump");
        cut(dir, "magneto", boxer, 145, 20, 0, "magneto#0");
        cut(dir, "crankcase", whole("inline_engine", MorePistonModels.inline()), 145, 20, 0, "crankcase");
        Mesh radial = whole("radial_engine", PistonModels.radial());
        cut(dir, "intake_pipe", radial, 100, 15, 0, "intake#1");
        cut(dir, "supercharger", radial, 35, 18, 0, "supercharger");
        cut(dir, "reduction_gear", radial, 145, 18, 0, "nose", "crankshaft");
        Mesh v12 = whole("v12_engine", PistonModels.v12());
        Mesh wankel = whole("wankel_engine", MorePistonModels.wankel());
        cut(dir, "wankel_rotor", wankel, 155, 15, 0, "rotor");
        Mesh shaft = whole("turboshaft_engine", TurbineModels.turboshaft());
        cut(dir, "bearing", shaft, 145, 15, 0, "bearing#0");
        Mesh jet = whole("turbojet_engine", TurbineModels.turbojet());
        cut(dir, "compressor_disc", jet, 150, 15, 0, "compressor#3");
        cut(dir, "engine_casing", jet, 140, 20, 0, "casing");
        cut(dir, "air_intake", jet, 150, 15, 0, "intake");
        cut(dir, "afterburner", jet, 40, 20, 0, "afterburner");
        cut(dir, "jet_nozzle", jet, 40, 18, 0, "nozzle");
        Mesh fan = whole("turbofan_engine", TurbineModels.turbofan());
        cut(dir, "cowl_panel", fan, 60, 20, 0, "cowl");
        Mesh rocket = whole("large_rocket_engine", RocketModels.large());
        cut(dir, "injector_plate", rocket, 40, 25, 0, "injector");
        cut(dir, "turbopump", rocket, 130, 20, 0, "pump");
        cut(dir, "gimbal", rocket, 140, 25, 0, "gimbal");
        cut(dir, "motor_case", whole("solid_rocket_engine", MoreRocketModels.bottle()), 120, 25, 0, "case");
        cut(dir, "discharge_channel", whole("ion_engine", ElectricModels.thruster()), 30, 20, 0, "channel#1");
        cut(dir, "magnet_rotor", whole("electric_engine", ElectricModels.motor()), 145, 15, 0, "magnets#0");
        sprite(dir, "camshaft", camshaft(), -66, 16);
        sprite(dir, "carburetor", carburetor(), 30, 22);
        sprite(dir, "exhaust_pipe", exhaust(), 20, 20);
        sprite(dir, "electric_starter", starter(), 128, 20);
        sprite(dir, "accessory_case", gearCase(), 28, 18);
        sprite(dir, "valve_gear", valves(), 20, 12);
        sprite(dir, "engine_mount", mount(), 30, 24);
        sprite(dir, "cylinder_block", block(false), 35, 32);
        sprite(dir, "cylinder_head", block(true), 35, 30);
        sprite(dir, "rotor_housing", trochoid(), 28, 14);
        sprite(dir, "engine_shaft", shaft(), -58, 18);
        sprite(dir, "fan_blade", blade(), 24, 10);
        sprite(dir, "nose_cone", cone(), 142, 18);
        sprite(dir, "gas_generator", generator(), 30, 18);
        sprite(dir, "hydraulic_actuator", actuator(), 18, 14);
        sprite(dir, "flame_holder", flameHolder(), 28, 14);
        sprite(dir, "spark_plug", plug(), -28, 14);
        sprite(dir, "engine_pump", pump(), 35, 20);
        sprite(dir, "pipe_set", pipes(), 25, 20);
        sprite(dir, "cooler", cooler(), 30, 20);
        sprite(dir, "fuel_injector", injector(), -28, 14);
        sprite(dir, "igniter", igniter(), -28, 14);
        sprite(dir, "engine_computer", computer(), 32, 28);
        sprite(dir, "reed_valve", reeds(), 30, 25);
        sprite(dir, "propellant_valve", valve(), 28, 18);
        sprite(dir, "stator_coil", coil(), 30, 22);
        sprite(dir, "cathode", cathode(), -30, 18);
    }

    /** Those that gearboxes are made of. */
    static void gearboxes(Path dir) throws IOException {
        Mesh manual = Mesh.merge(GearboxModels.all().get("manual_gearbox").get()), racing = Mesh.merge(GearboxModels.all().get("sequential_gearbox").get());
        cut(dir, "gearbox_case", manual, 50, 24, 0, "gearcase");
        sprite(dir, "gear_set", gears(), 28, 16);
        cut(dir, "gear_shaft", manual, 90, 14, 40, "mainshaft");
        cut(dir, "clutch_disc", manual, 28, 14, 0, "clutch");
        cut(dir, "flywheel", manual, 148, 16, 0, "flywheel");
        cut(dir, "synchroniser", manual, 35, 18, 0, "synchro#0");
        sprite(dir, "shift_fork", fork(), 40, 16);
        cut(dir, "shaft_coupling", manual, 40, 22, 0, "coupling#0");
        cut(dir, "dog_ring", racing, 35, 18, 0, "dog#0");
        cut(dir, "selector_barrel", racing, 70, 22, 35, "barrel");
        sprite(dir, "planetary_set", planets(), 24, 14);
        sprite(dir, "bevel_gears", bevels(), 118, 24);
        Mesh automatic = Mesh.merge(GearboxModels.all().get("automatic_gearbox").get()), belt = Mesh.merge(GearboxModels.all().get("cvt_gearbox").get());
        cut(dir, "torque_converter", automatic, 40, 18, 0, "converter");
        cut(dir, "valve_body", automatic, 35, -30, 0, "valve_body");
        cut(dir, "variator", belt, 65, 18, 0, "variator#0");
        cut(dir, "push_belt", belt, 30, 20, 0, "belt");
    }

    // with fewer and larger teeth than in the gearboxes, or nothing would be left of them in a picture this small

    private static Mesh gears() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel_light", 0.3);
        b.push();
        b.translate(-0.07, 0.07, 0);
        GearboxModels.gear(b, -0.035, 0.035, 0.205, 14, 0, 0.055, 1);
        b.pop();
        b.mat("steel", 0.3);
        b.push();
        b.translate(0.135, -0.135, 0);
        b.rotateZ(10);
        GearboxModels.gear(b, -0.035, 0.035, 0.125, 9, 0, 0.040, 1);
        b.pop();
        return b.mesh;
    }

    private static Mesh planets() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel", 0.3);
        GearboxModels.ring(b, -0.035, 0.035, 0.225, 0.275, 24);
        b.mat("steel_light", 0.3);
        GearboxModels.gear(b, -0.035, 0.035, 0.095, 10, 0, 0.035, 1);
        for (int i = 0; i < 3; i++) {
            b.around(120 * i + 90);
            b.translate(0.153, 0, 0);
            b.mat("brass", 0.3);
            GearboxModels.gear(b, -0.030, 0.030, 0.078, 8, 0, 0.022, 1);
            b.pop();
        }
        return b.mesh;
    }

    private static Mesh bevels() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel_light", 0.3);
        GearboxModels.gear(b, 0.13, 0.055, 0.22, 16, 12, 0.060, 0.62);
        b.turned(18, 0.13, 0.15, 0.17, 0.10, 0.22, 0.06);
        b.push();
        b.aim(v(0, 0, 0), v(0, -1, 0), v(1, 0, 0));
        b.mat("steel", 0.3);
        GearboxModels.gear(b, 0.22, 0.14, 0.13, 10, -16, 0.040, 0.62);
        b.turned(14, 0.22, 0.05, 0.32, 0.05);
        b.pop();
        return b.mesh;
    }

    private static Mesh fork() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel_light", 0.2);
        b.rod(v(0, 0.21, -0.26), v(0, 0.21, 0.26), 0.030, 12, true);
        b.mat("brass", 0.3);
        b.rod(v(0, 0.21, -0.055), v(0, 0.21, 0.055), 0.056, 14, true);
        b.box(-0.030, 0.10, -0.022, 0.030, 0.18, 0.022);
        for (int i = 0; i < 9; i++) {
            double a = Math.toRadians(-10 + 200.0 * i / 9), c = Math.toRadians(-10 + 200.0 * (i + 1) / 9), r = 0.165;
            b.beam(v(r * Math.cos(a), r * Math.sin(a) - 0.06, 0), v(r * Math.cos(c), r * Math.sin(c) - 0.06, 0), 0.042, -0.022, 0.022, 0.012);
        }
        return b.mesh;
    }

    private static Mesh whole(String id, Mesh... models) {
        Mesh inside = InsideModels.of(id), m = Mesh.merge(models);
        return inside == null ? m : Mesh.merge(m, inside);
    }

    /** @param roll turns the part in the plane of the picture first, to lie along its diagonal */
    private static void cut(Path dir, String name, Mesh engine, double yaw, double pitch, double roll, String... units) throws IOException {
        Mesh part = Assembly.only(engine, java.util.Set.of(units)).centered();
        if (part.faceCount() == 0) {
            throw new IllegalStateException("no " + String.join(" ", units) + " for " + name);
        }
        for (var list : part.faces.values()) {
            for (int[][] f : list) {
                for (int[] v : f) {
                    v[3] = 0;
                }
            }
        }
        if (roll != 0) {
            // about the line of sight, near enough
            double c = Math.cos(Math.toRadians(roll)), s = Math.sin(Math.toRadians(roll)), a = Math.toRadians(yaw);
            double[] k = {Math.sin(a), 0, -Math.cos(a)};
            for (var list : java.util.List.of(part.pos, part.nrm)) {
                double[] mid = list == part.pos ? new double[]{0.5, 0.5, 0.5} : new double[3];
                for (double[] p : list) {
                    double[] q = sub(p, mid), x = cross(k, q);
                    double d = dot(k, q) * (1 - c);
                    for (int i = 0; i < 3; i++) {
                        p[i] = mid[i] + q[i] * c + x[i] * s + k[i] * d;
                    }
                }
            }
        }
        double[] b = part.bounds();
        double size = Math.max(b[3] - b[0], Math.max(b[4] - b[1], b[5] - b[2]));
        AO.bake(0.15 * size, null, part);
        draw(dir, name, part, yaw, pitch, 32, 0.45);
    }

    private static double[] v(double x, double y, double z) {
        return EngineBuilder.v(x, y, z);
    }

    private static Mesh camshaft() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel_light", 0.2);
        b.turned(14, -0.30, 0.030, 0.30, 0.030);
        b.turned(18, -0.30, 0.075, -0.262, 0.075);
        for (int i = 0; i < 5; i++) {
            b.around(new int[]{90, 210, -30, 150, 60}[i]);
            b.mat("steel", 0.2);
            b.casting(0.026, 0, 0.140, 0.082, 0.040, -0.205 + 0.105 * i, -0.155 + 0.105 * i);
            b.pop();
        }
        return b.mesh;
    }

    private static Mesh carburetor() {
        EngineBuilder b = new EngineBuilder();
        b.mat("alu", 0.3);
        b.box(-0.10, -0.12, -0.08, 0.10, 0.04, 0.08);
        b.mat("alu_smooth", 0.3);
        b.push();
        b.rotateX(-90);
        b.turned(20, 0.04, 0.070, 0.13, 0.070, 0.135, 0.100, 0.165, 0.100);
        b.mat("bore", 0.1);
        b.turned(18, 0.165, 0.066, 0.167, 0.066);
        b.pop();
        b.mat("alu", 0.3);
        b.box(-0.13, -0.155, -0.10, 0.13, -0.12, 0.10);
        b.mat("brass", 0.1);
        b.rod(v(0.10, -0.03, 0.02), v(0.175, -0.03, 0.02), 0.030, 6, true);
        b.rod(v(-0.05, -0.05, 0.08), v(-0.05, -0.05, 0.12), 0.026, 12, true);
        b.mat("steel", 0.1);
        b.rod(v(0.05, 0.0, 0.08), v(0.05, 0.0, 0.10), 0.016, 8, true);
        b.beam(v(0.05, 0.0, 0), v(0.05, -0.10, 0), 0.022, 0.095, 0.108, 0.01);
        return b.mesh;
    }

    private static Mesh exhaust() {
        EngineBuilder b = new EngineBuilder();
        b.mat("exhaust", 0.3);
        b.pipe(0.042, 14, true, v(-0.17, 0.16, 0), v(-0.17, -0.09, 0), v(0.26, -0.09, 0));
        b.pipe(0.036, 12, false, v(0.03, 0.16, 0), v(0.03, -0.07, 0));
        b.mat("steel", 0.2);
        for (double x : new double[]{-0.17, 0.03}) {
            b.box(x - 0.075, 0.155, -0.050, x + 0.075, 0.180, 0.050);
        }
        b.mat("burnt", 0.2);
        b.rod(v(0.06, -0.09, 0), v(0.09, -0.09, 0), 0.052, 14, true);
        return b.mesh;
    }

    private static Mesh starter() {
        EngineBuilder b = new EngineBuilder();
        b.mat("engine_black", 0.3);
        b.turned(20, 0.0, 0.080, 0.20, 0.080, 0.215, 0.060);
        b.mat("alu", 0.2);
        b.turned(18, -0.10, 0.045, -0.045, 0.090, 0.0, 0.090);
        b.mat("steel_light", 0.1);
        b.turned(10, -0.155, 0.040, -0.10, 0.040);
        b.mat("steel", 0.2);
        b.push();
        b.translate(0, 0.105, 0);
        b.turned(16, -0.01, 0.040, 0.13, 0.040);
        b.mat("copper", 0.1);
        b.turned(8, 0.13, 0.014, 0.165, 0.014);
        b.pop();
        b.mat("brass", 0.1);
        b.shell(20, 0.050, 0.080, 0.050, 0.084, 0.075, 0.084, 0.075, 0.080);
        return b.mesh;
    }

    private static Mesh gearCase() {
        EngineBuilder b = new EngineBuilder();
        b.mat("magnesium", 0.4);
        b.casting(0, 0, 0.44, 0.26, 0.10, -0.06, 0.02);
        double[][] gears = {{-0.125, 0.015, 0.090}, {0.030, -0.030, 0.070}, {0.150, 0.025, 0.058}};
        for (double[] g : gears) {
            b.push();
            b.translate(g[0], g[1], 0);
            b.mat("bore", 0.1);
            b.turned(20, 0.020, g[2] + 0.004, 0.0215, g[2] + 0.004);
            b.mat("steel_light", 0.1);
            b.turned(18, 0.021, g[2] - 0.016, 0.050, g[2] - 0.016);
            int teeth = (int) (g[2] * 170);
            for (int i = 0; i < teeth; i++) {
                b.around(360.0 * i / teeth);
                b.box(g[2] - 0.020, -0.008, 0.022, g[2] - 0.001, 0.008, 0.049);
                b.pop();
            }
            b.mat("steel", 0.1);
            b.turned(12, 0.050, 0.022, 0.075, 0.022);
            b.pop();
        }
        return b.mesh;
    }

    /** Two valves with their springs under a rocker. */
    private static Mesh valves() {
        EngineBuilder b = upright();
        for (int s = -1; s <= 1; s += 2) {
            b.push();
            b.translate(0.090 * s, 0, 0);
            b.mat("steel_light", 0.1);
            b.turned(18, 0, 0.070, 0.012, 0.070, 0.045, 0.016, 0.34, 0.016);
            b.mat("steel", 0.1);
            b.fins(0.170, 0.310, 4, 0.024, 0.046, 14);
            b.mat("brass", 0.1);
            b.turned(16, 0.310, 0.050, 0.328, 0.050);
            b.pop();
            b.mat("steel", 0.2);
            b.beam(v(0.090 * s, 0, 0.350), v(0.012 * s, 0, 0.385), 0.034, -0.026, 0.026, 0.012);
        }
        b.mat("steel_light", 0.1);
        b.rod(v(0, -0.055, 0.385), v(0, 0.055, 0.385), 0.034, 14, true);
        return b.mesh;
    }

    private static Mesh mount() {
        EngineBuilder b = new EngineBuilder();
        b.mat("primer", 0.3);
        double[][] near = {{-0.16, -0.12}, {0.16, -0.12}, {0.16, 0.12}, {-0.16, 0.12}};
        for (int i = 0; i < 4; i++) {
            double[] p = near[i], q = near[(i + 1) % 4];
            b.rod(v(p[0], p[1], 0.12), v(q[0], q[1], 0.12), 0.019, 8, true);
            b.rod(v(p[0], p[1], 0.12), v(p[0] * 1.35, p[1] * 1.35, -0.16), 0.019, 8, true);
            b.rod(v(p[0], p[1], 0.12), v(q[0] * 1.35, q[1] * 1.35, -0.16), 0.013, 8, true);
        }
        b.mat("rubber", 0.1);
        for (double[] p : near) {
            b.rod(v(p[0], p[1], 0.10), v(p[0], p[1], 0.165), 0.044, 12, true);
        }
        b.mat("steel", 0.1);
        for (double[] p : near) {
            b.rod(v(p[0], p[1], 0.165), v(p[0], p[1], 0.180), 0.022, 6, true);
        }
        return b.mesh;
    }

    /** Three cylinders in one casting; as a head, with the camshaft covers on. */
    private static Mesh block(boolean head) {
        EngineBuilder b = new EngineBuilder();
        double h = head ? 0.09 : 0.20;
        b.mat(head ? "alu" : "paint_grey", 0.4);
        b.box(-0.25, 0, -0.10, 0.25, h, 0.10);
        if (head) {
            b.mat("engine_black", 0.3);
            for (int s = -1; s <= 1; s += 2) {
                b.push();
                b.translate(0, h, 0.052 * s);
                b.rotateY(90);
                b.casting(0, 0.018, 0.076, 0.062, 0.028, -0.235, 0.235);
                b.pop();
            }
            b.mat("brass", 0.1);
            for (int i = -1; i <= 1; i++) {
                b.rod(v(0.15 * i, 0.045, 0.10), v(0.15 * i, 0.045, 0.118), 0.026, 10, true);
            }
            return b.mesh;
        }
        for (int i = -1; i <= 1; i++) {
            b.mat("steel_light", 0.1);
            b.rod(v(0.158 * i, h, 0), v(0.158 * i, h + 0.012, 0), 0.075, 20, true);
            b.mat("bore", 0.1);
            b.rod(v(0.158 * i, h + 0.012, 0), v(0.158 * i, h + 0.0135, 0), 0.060, 18, true);
        }
        b.mat("steel", 0.1);
        for (int i = 0; i < 5; i++) {
            b.rod(v(-0.20 + 0.10 * i, 0.10, 0.10), v(-0.20 + 0.10 * i, 0.10, 0.112), 0.016, 6, true);
        }
        return b.mesh;
    }

    /** The housing of a Wankel engine: a ring round a hole with a narrow waist. */
    private static Mesh trochoid() {
        EngineBuilder b = new EngineBuilder();
        int n = 40;
        double[][] out = new double[n][], in = new double[n][];
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            in[i] = new double[]{(0.150 + 0.026 * Math.cos(2 * a)) * Math.cos(a), (0.150 + 0.026 * Math.cos(2 * a)) * Math.sin(a)};
            out[i] = new double[]{0.235 * Math.cos(a), 0.215 * Math.sin(a)};
        }
        b.mat("alu", 0.3);
        b.loft(new double[][][]{out, out}, new double[]{-0.05, 0.05}, true, true);
        b.mat("bore", 0.1);
        b.loft(new double[][][]{in, in}, new double[]{0.0495, 0.0510}, false, true);
        b.mat("steel", 0.1);
        for (int i = 0; i < 12; i++) {
            double a = 2 * Math.PI * (i + 0.5) / 12;
            b.rod(v(0.207 * Math.cos(a), 0.191 * Math.sin(a), 0.05), v(0.207 * Math.cos(a), 0.191 * Math.sin(a), 0.060), 0.015, 8, true);
        }
        return b.mesh;
    }

    private static Mesh shaft() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel_light", 0.3);
        b.turned(18, -0.32, 0.030, -0.22, 0.030, -0.22, 0.046, -0.05, 0.046, -0.05, 0.060, 0.12, 0.060, 0.12, 0.044, 0.27, 0.044);
        b.mat("steel", 0.2);
        b.turned(20, 0.265, 0.095, 0.295, 0.095);
        b.turned(18, -0.075, 0.074, -0.045, 0.074);
        for (int i = 0; i < 9; i++) {
            b.around(40 * i);
            b.box(0.026, -0.006, -0.318, 0.039, 0.006, -0.235);
            b.pop();
        }
        return b.mesh;
    }

    private static Mesh blade() {
        EngineBuilder b = upright();
        b.rotateY(28);
        b.mat("steel", 0.2);
        b.box(-0.045, -0.055, -0.03, 0.045, 0.055, 0.02);
        double[][][] s = new double[7][][];
        double[] z = new double[7];
        for (int i = 0; i < 7; i++) {
            double t = i / 6.0, chord = 0.080 + 0.055 * t, a = Math.toRadians(-14 + 38 * t), th = 0.012 * (1 - 0.6 * t);
            double[][] flat = {{-chord, 0}, {-0.3 * chord, -th - 0.010}, {0.4 * chord, -th - 0.008}, {chord, 0}, {0.4 * chord, th - 0.008}, {-0.3 * chord, th - 0.010}};
            s[i] = new double[6][];
            for (int k = 0; k < 6; k++) {
                s[i][k] = new double[]{flat[k][0] * Math.cos(a) - flat[k][1] * Math.sin(a) + 0.030 * t * t, flat[k][0] * Math.sin(a) + flat[k][1] * Math.cos(a)};
            }
            z[i] = 0.02 + 0.46 * t;
        }
        b.mat("titanium", 0.3);
        b.loft(s, z, true, true);
        return b.mesh;
    }

    private static Mesh cone() {
        EngineBuilder b = new EngineBuilder();
        b.mat("spinner", 1);
        b.wrapped(28, -0.24, 0.004, -0.225, 0.040, -0.18, 0.090, -0.10, 0.150, 0.0, 0.195, 0.05, 0.200);
        b.mat("steel", 0.2);
        b.shell(28, 0.05, 0.200, 0.05, 0.215, 0.085, 0.215, 0.085, 0.0);
        return b.mesh;
    }

    private static Mesh generator() {
        EngineBuilder b = upright();
        b.mat("inconel", 0.3);
        b.turned(20, -0.02, 0.070, 0.02, 0.110, 0.20, 0.110, 0.25, 0.070);
        b.mat("steel", 0.2);
        b.shell(20, 0.090, 0.110, 0.090, 0.126, 0.115, 0.126, 0.115, 0.110);
        b.mat("exhaust", 0.2);
        b.pipe(0.048, 14, true, v(0, 0, 0.0), v(0, 0, -0.10), v(0.17, 0, -0.10));
        b.mat("steel_light", 0.1);
        b.pipe(0.020, 8, false, v(-0.05, 0, 0.24), v(-0.05, 0, 0.32), v(-0.18, 0, 0.32));
        b.pipe(0.020, 8, false, v(0.05, 0, 0.24), v(0.05, 0, 0.32), v(0.18, 0, 0.32));
        b.mat("motor_red", 0.1);
        b.rod(v(0.10, 0, 0.165), v(0.170, 0, 0.165), 0.026, 10, true);
        return b.mesh;
    }

    private static Mesh actuator() {
        EngineBuilder b = new EngineBuilder();
        b.rotateZ(40);
        b.mat("alu_smooth", 0.2);
        b.rod(v(-0.24, 0, 0), v(0.04, 0, 0), 0.052, 16, true);
        b.mat("steel", 0.2);
        b.rod(v(0.04, 0, 0), v(0.065, 0, 0), 0.062, 16, true);
        b.rod(v(-0.255, 0, 0), v(-0.23, 0, 0), 0.060, 16, true);
        b.mat("steel_light", 0.1);
        b.rod(v(0.065, 0, 0), v(0.27, 0, 0), 0.024, 12, true);
        b.mat("steel", 0.1);
        for (double x : new double[]{-0.295, 0.300}) {
            b.rod(v(x, 0, -0.022), v(x, 0, 0.022), 0.046, 14, true);
            b.mat("bore", 0.1);
            b.rod(v(x, 0, 0.022), v(x, 0, 0.0235), 0.022, 10, true);
            b.mat("steel", 0.1);
        }
        b.mat("hose", 0.1);
        b.pipe(0.016, 8, false, v(-0.18, 0.05, 0), v(-0.18, 0.10, 0), v(0.00, 0.10, 0), v(0.00, 0.05, 0));
        return b.mesh;
    }

    private static Mesh flameHolder() {
        EngineBuilder b = new EngineBuilder();
        b.mat("burnt", 0.3);
        for (double r : new double[]{0.085, 0.160, 0.235}) {
            b.shell(28, 0.022, r - 0.022, -0.018, r, 0.022, r + 0.022, 0.018, r, 0.022, r - 0.022);
        }
        b.mat("exhaust", 0.2);
        for (int i = 0; i < 6; i++) {
            b.around(60 * i + 15);
            b.box(0.02, -0.011, -0.012, 0.250, 0.011, 0.012);
            b.pop();
        }
        b.turned(14, -0.02, 0.030, 0.026, 0.030);
        return b.mesh;
    }

    private static Mesh plug() {
        EngineBuilder b = upright();
        b.rotateY(32);
        b.mat("steel", 0.1);
        b.rod(v(0.022, 0, -0.045), v(0.022, 0, 0.0), 0.008, 6, true);
        b.rod(v(0.022, 0, -0.045), v(-0.004, 0, -0.045), 0.008, 6, true);
        b.rod(v(0, 0, -0.028), v(0, 0, 0.02), 0.009, 8, true);
        b.fins(0.0, 0.115, 6, 0.030, 0.037, 14);
        b.mat("steel_light", 0.1);
        b.turned(6, 0.115, 0.062, 0.165, 0.062);
        b.turned(16, 0.165, 0.050, 0.200, 0.044);
        b.mat("ceramic", 0.1);
        b.turned(16, 0.200, 0.036, 0.350, 0.027);
        b.mat("brass", 0.1);
        b.turned(12, 0.350, 0.018, 0.395, 0.018);
        return b.mesh;
    }

    private static Mesh pump() {
        EngineBuilder b = new EngineBuilder();
        b.unit(0, 0, 0, 0.20, 0.085, "alu_smooth");
        b.mat("steel", 0.2);
        b.casting(0, 0, 0.23, 0.10, 0.03, -0.025, 0.0);
        b.turned(14, -0.090, 0.018, -0.025, 0.018);
        b.mat("alu", 0.2);
        b.rod(v(0, 0.05, 0.07), v(0, 0.150, 0.07), 0.034, 14, true);
        b.rod(v(0.05, 0, 0.13), v(0.140, 0, 0.13), 0.030, 14, true);
        b.mat("steel_light", 0.1);
        b.rod(v(0, 0.130, 0.07), v(0, 0.160, 0.07), 0.044, 6, true);
        b.rod(v(0.120, 0, 0.13), v(0.150, 0, 0.13), 0.040, 6, true);
        return b.mesh;
    }

    private static Mesh pipes() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel_light", 0.2);
        b.pipe(0.020, 10, true, v(-0.20, 0.16, 0), v(-0.02, 0.16, 0), v(-0.02, -0.04, 0), v(0.20, -0.04, 0));
        b.mat("copper", 0.2);
        b.pipe(0.018, 10, true, v(-0.20, 0.08, 0.05), v(-0.09, 0.08, 0.05), v(-0.09, -0.12, 0.05), v(0.20, -0.12, 0.05));
        b.mat("cable", 0.2);
        b.pipe(0.015, 8, false, v(-0.20, 0.00, 0.09), v(-0.15, 0.00, 0.09), v(-0.15, -0.19, 0.09), v(0.20, -0.19, 0.09));
        b.mat("steel", 0.1);
        for (double[] at : new double[][]{{-0.19, 0.16, 0}, {0.19, -0.04, 0}, {-0.19, 0.08, 0.05}, {0.19, -0.12, 0.05}}) {
            b.rod(v(at[0] - 0.018, at[1], at[2]), v(at[0] + 0.018, at[1], at[2]), 0.032, 6, true);
        }
        return b.mesh;
    }

    private static Mesh cooler() {
        EngineBuilder b = new EngineBuilder();
        b.mat("alu", 0.3);
        b.box(-0.20, 0.12, -0.045, 0.20, 0.17, 0.045);
        b.box(-0.20, -0.17, -0.045, 0.20, -0.12, 0.045);
        b.box(-0.20, -0.12, -0.040, -0.18, 0.12, 0.040);
        b.box(0.18, -0.12, -0.040, 0.20, 0.12, 0.040);
        b.mat("bore", 0.3);
        b.box(-0.18, -0.12, -0.010, 0.18, 0.12, 0.010);
        for (int i = 0; i < 9; i++) {
            b.mat(i % 2 == 0 ? "copper" : "alu_smooth", 0.3);
            b.box(-0.172 + 0.0405 * i, -0.12, -0.034, -0.152 + 0.0405 * i, 0.12, 0.034);
        }
        b.mat("steel_light", 0.1);
        b.rod(v(-0.13, 0.145, 0.04), v(-0.13, 0.145, 0.10), 0.026, 12, true);
        b.rod(v(0.13, -0.145, 0.04), v(0.13, -0.145, 0.10), 0.026, 12, true);
        return b.mesh;
    }

    private static Mesh injector() {
        EngineBuilder b = upright();
        b.rotateY(32);
        b.mat("steel_light", 0.1);
        b.turned(16, -0.02, 0.014, 0.02, 0.026, 0.10, 0.026);
        b.mat("steel", 0.1);
        b.turned(16, 0.10, 0.046, 0.19, 0.046);
        b.turned(6, 0.19, 0.064, 0.235, 0.064);
        b.mat("motor_blue", 0.1);
        b.turned(14, 0.235, 0.040, 0.30, 0.040);
        b.mat("brass", 0.1);
        b.turned(14, 0.30, 0.020, 0.37, 0.020);
        b.rod(v(0.04, 0, 0.145), v(0.115, 0, 0.145), 0.020, 10, true);
        return b.mesh;
    }

    private static Mesh igniter() {
        EngineBuilder b = upright();
        b.rotateY(32);
        b.mat("burnt", 0.1);
        b.turned(16, 0, 0.026, 0.11, 0.026);
        b.mat("bore", 0.1);
        b.turned(12, -0.003, 0.016, 0.0, 0.016);
        b.mat("steel_light", 0.1);
        b.turned(6, 0.11, 0.058, 0.155, 0.058);
        b.mat("motor_red", 0.1);
        b.turned(16, 0.155, 0.046, 0.27, 0.046, 0.285, 0.034);
        b.mat("harness", 0.1);
        b.pipe(0.018, 8, false, v(0, 0, 0.28), v(0, 0, 0.345), v(0.10, 0, 0.375), v(0.16, 0, 0.345));
        return b.mesh;
    }

    private static Mesh computer() {
        EngineBuilder b = new EngineBuilder();
        b.mat("electronics", 0.4);
        b.box(-0.20, 0, -0.13, 0.20, 0.11, 0.13);
        for (int i = 0; i < 7; i++) {
            b.box(-0.17 + 0.05 * i, 0.11, -0.12, -0.155 + 0.05 * i, 0.145, 0.12);
        }
        b.mat("steel", 0.1);
        for (int i = -1; i <= 1; i++) {
            b.rod(v(0.12 * i, 0.055, 0.12), v(0.12 * i, 0.055, 0.170), 0.036, 14, true);
        }
        b.mat("brass", 0.1);
        for (int i = -1; i <= 1; i++) {
            b.rod(v(0.12 * i, 0.055, 0.165), v(0.12 * i, 0.055, 0.174), 0.022, 12, true);
        }
        return b.mesh;
    }

    private static Mesh reeds() {
        EngineBuilder b = new EngineBuilder();
        b.mat("alu", 0.3);
        b.box(-0.20, -0.14, -0.03, 0.20, -0.11, 0.03);
        b.box(-0.20, 0.11, -0.03, 0.20, 0.14, 0.03);
        b.box(-0.20, -0.11, -0.03, -0.17, 0.11, 0.03);
        b.box(0.17, -0.11, -0.03, 0.20, 0.11, 0.03);
        b.mat("bore", 0.3);
        b.box(-0.17, -0.11, -0.025, 0.17, 0.11, -0.015);
        for (int i = 0; i < 4; i++) {
            double x = -0.13 + 0.087 * i;
            b.mat("steel_light", 0.2);
            b.plate(new double[][]{{x - 0.034, -0.10}, {x + 0.034, -0.10}, {x + 0.034, 0.10}, {x - 0.034, 0.10}}, v(1, 0, 0), v(0, 1, 0.12), 0.008);
        }
        return b.mesh;
    }

    private static Mesh valve() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel_light", 0.3);
        b.rod(v(-0.17, 0, 0), v(0.17, 0, 0), 0.052, 18, true);
        b.mat("steel", 0.3);
        b.rod(v(-0.20, 0, 0), v(-0.165, 0, 0), 0.085, 18, true);
        b.rod(v(0.165, 0, 0), v(0.20, 0, 0), 0.085, 18, true);
        b.mat("bore", 0.1);
        b.rod(v(0.200, 0, 0), v(0.202, 0, 0), 0.045, 16, true);
        b.mat("alu_smooth", 0.3);
        b.rod(v(0, -0.075, 0), v(0, 0.075, 0), 0.078, 18, true);
        b.mat("motor_blue", 0.2);
        b.rod(v(0, 0.075, 0), v(0, 0.20, 0), 0.055, 16, true);
        b.mat("black", 0.1);
        b.rod(v(0, 0.20, 0), v(0, 0.225, 0), 0.040, 14, true);
        return b.mesh;
    }

    private static Mesh coil() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel", 0.3);
        b.box(-0.055, -0.17, -0.055, 0.055, 0.17, 0.055);
        b.mat("copper", 0.1);
        b.push();
        b.rotateX(-90);
        for (int i = 0; i < 7; i++) {
            b.casting(0, 0, 0.200, 0.200, 0.05, -0.120 + 0.035 * i, -0.090 + 0.035 * i);
        }
        b.pop();
        b.mat("cable", 0.1);
        b.pipe(0.013, 8, false, v(0.08, -0.10, 0.09), v(0.17, -0.10, 0.09), v(0.17, 0.10, 0.09));
        return b.mesh;
    }

    private static Mesh cathode() {
        EngineBuilder b = upright();
        b.mat("steel_light", 0.2);
        b.turned(18, 0, 0.095, 0.022, 0.095);
        b.mat("ceramic", 0.2);
        b.turned(18, 0.022, 0.066, 0.100, 0.066);
        b.mat("titanium", 0.2);
        b.turned(18, 0.100, 0.052, 0.290, 0.052, 0.310, 0.042);
        b.mat("motor_blue", 0.2);
        b.turned(14, 0.310, 0.026, 0.330, 0.012);
        b.mat("cable", 0.1);
        b.pipe(0.014, 8, false, v(0.07, 0, 0.06), v(0.13, 0, 0.06), v(0.13, 0, -0.04));
        return b.mesh;
    }

    /** A torque wrench: a long handle with a ring that sets the force, and a ratchet head. */
    private static Mesh wrench() {
        EngineBuilder b = new EngineBuilder();
        b.rotateZ(45);
        b.push();
        b.rotateY(90);
        b.mat("rubber", 0.1);
        b.fins(-0.30, -0.12, 6, 0.036, 0.042, 14);
        b.mat("motor_red", 0.1);
        b.turned(16, -0.12, 0.040, -0.075, 0.040);
        b.mat("steel_light", 0.2);
        b.turned(14, -0.075, 0.030, 0.19, 0.026);
        b.pop();
        b.mat("steel", 0.2);
        b.rod(v(0.235, 0, -0.035), v(0.235, 0, 0.035), 0.066, 18, true);
        b.mat("steel_light", 0.1);
        b.rod(v(0.235, 0, 0.030), v(0.235, 0, 0.075), 0.036, 6, true);
        return b.mesh;
    }

    /** Local Z points up from here on. */
    private static EngineBuilder upright() {
        EngineBuilder b = new EngineBuilder();
        b.rotateX(-90);
        return b;
    }

    private static Mesh cylinder() {
        EngineBuilder b = upright();
        b.mat("steel", 0.3);
        b.turned(20, 0, 0.115, 0.02, 0.115);
        b.mat("cylinder", 0.3);
        b.fins(0.02, 0.19, 4, 0.080, 0.100, 20);
        b.mat("alu_smooth", 0.3);
        b.fins(0.19, 0.37, 4, 0.095, 0.130, 20);
        b.casting(0, 0, 0.17, 0.13, 0.03, 0.37, 0.42);
        b.mat("brass", 0.1);
        b.rod(EngineBuilder.v(0.07, -0.07, 0.36), EngineBuilder.v(0.12, -0.15, 0.40), 0.018, 8, true);
        return b.mesh;
    }

    private static Mesh crankshaft() {
        EngineBuilder b = new EngineBuilder();
        double z = 0;
        int[] throwSide = {1, -1, 1};
        for (int side : throwSide) {
            b.mat("steel_light", 0.3);
            b.push();
            b.translate(0, 0, z);
            b.turned(14, 0, 0.032, 0.075, 0.032);
            b.pop();
            b.push();
            b.translate(0, side * 0.095, z + 0.10);
            b.turned(14, 0, 0.028, 0.06, 0.028);
            b.pop();
            b.mat("steel", 0.3);
            for (double at : new double[]{0.070, 0.155}) {
                b.casting(0, side * 0.030, 0.085, 0.225, 0.04, z + at, z + at + 0.032);
            }
            z += 0.182;
        }
        b.mat("steel_light", 0.3);
        b.push();
        b.translate(0, 0, z);
        b.turned(14, 0, 0.032, 0.05, 0.032, 0.055, 0.075, 0.08, 0.075);
        b.pop();
        return b.mesh;
    }

    private static Mesh disc() {
        EngineBuilder b = new EngineBuilder();
        b.mat("steel_light", 0.3);
        b.turned(30, -0.030, 0.030, -0.030, 0.050, -0.012, 0.060, -0.012, 0.115, -0.022, 0.125, -0.022, 0.150, 0.022, 0.150, 0.022, 0.125,
            0.012, 0.115, 0.012, 0.060, 0.030, 0.050, 0.030, 0.030);
        b.mat("bore", 0.1);
        b.turned(14, -0.032, 0.026, 0.032, 0.026);
        b.mat("blade", 0.2);
        b.blades(22, 0, 0.145, 0.232, 0.050, 0.055, 24, 44, 0.012, 1);
        return b.mesh;
    }

    private static Mesh chamber() {
        EngineBuilder b = upright();
        b.mat("exhaust", 0.4);
        b.turned(24, 0, 0.075, 0.03, 0.115, 0.07, 0.125, 0.30, 0.125);
        b.mat("inconel", 0.4);
        b.shell(24, 0.30, 0.125, 0.31, 0.140, 0.335, 0.140, 0.335, 0.105);
        b.mat("bore", 0.1);
        b.shell(24, 0.334, 0.105, 0.334, 0.0);
        for (int row = 0; row < 3; row++) {
            for (int i = 0; i < 9; i++) {
                b.around(40 * i + 20 * (row & 1));
                b.rod(EngineBuilder.v(0.11, 0, 0.095 + 0.075 * row), EngineBuilder.v(0.128, 0, 0.095 + 0.075 * row), row == 1 ? 0.020 : 0.013, 8, true);
                b.pop();
            }
        }
        return b.mesh;
    }

    private static Mesh nozzle() {
        EngineBuilder b = upright();
        b.rotateX(180);
        b.translate(0, 0, -0.4);
        b.mat("inconel", 0.4);
        b.turned(24, -0.02, 0.085, 0.01, 0.085);
        b.mat("nozzle", 1);
        b.wrapped(28, 0.01, 0.065, 0.05, 0.052, 0.08, 0.050, 0.12, 0.060, 0.20, 0.100, 0.30, 0.135, 0.40, 0.158);
        b.mat("steel", 0.3);
        b.shell(28, 0.39, 0.155, 0.39, 0.168, 0.41, 0.168, 0.41, 0.150);
        b.shell(28, 0.205, 0.100, 0.205, 0.118, 0.225, 0.126, 0.225, 0.106);
        b.mat("bore", 0.4);
        b.shell(28, 0.41, 0.150, 0.20, 0.085, 0.05, 0.0);
        return b.mesh;
    }

    private static Mesh cartridge() {
        EngineBuilder b = upright();
        b.mat("brass", 0.3);
        b.turned(20, 0, 0.090, 0.018, 0.090, 0.018, 0.076, 0.030, 0.080, 0.11, 0.080);
        b.mat("motor_red", 0.3);
        b.turned(20, 0.11, 0.078, 0.30, 0.078);
        b.mat("white", 0.3);
        b.shell(20, 0.185, 0.078, 0.185, 0.080, 0.235, 0.080, 0.235, 0.078);
        b.mat("black", 0.3);
        b.turned(20, 0.30, 0.074, 0.312, 0.060);
        return b.mesh;
    }

    /** A block of solid propellant with a star-shaped hole, wrapped in cloth. */
    private static Mesh grain() {
        EngineBuilder b = upright();
        b.mat("white", 0.3);
        b.shell(26, 0.02, 0.130, 0.03, 0.135, 0.33, 0.135, 0.34, 0.130);
        b.mat("cable", 0.3);
        b.shell(26, 0.10, 0.1355, 0.10, 0.138, 0.13, 0.138, 0.13, 0.1355);
        b.shell(26, 0.24, 0.1355, 0.24, 0.138, 0.27, 0.138, 0.27, 0.1355);
        b.mat("rubber", 0.3);
        b.shell(26, 0.34, 0.130, 0.355, 0.120, 0.355, 0.0);
        b.mat("bore", 0.1);
        double[][] star = new double[12][];
        for (int i = 0; i < 12; i++) {
            double r = i % 2 == 0 ? 0.078 : 0.032, a = Math.PI * i / 6;
            star[i] = new double[]{r * Math.cos(a), r * Math.sin(a)};
        }
        b.mat("steel", 0.1);
        b.loft(new double[][][]{star, star}, new double[]{0.352, 0.3565}, false, true);
        return b.mesh;
    }

    /** A high-pressure bottle wound from carbon fibre, with a blue collar. */
    private static Mesh xenon() {
        EngineBuilder b = upright();
        b.mat("black", 0.3);
        b.turned(24, 0, 0.060, 0.015, 0.095, 0.050, 0.125, 0.090, 0.132, 0.250, 0.132, 0.290, 0.125, 0.325, 0.095, 0.345, 0.055);
        b.mat("motor_blue", 0.3);
        b.shell(24, 0.125, 0.132, 0.125, 0.136, 0.215, 0.136, 0.215, 0.132);
        b.mat("white", 0.2);
        b.shell(24, 0.155, 0.136, 0.155, 0.138, 0.185, 0.138, 0.185, 0.136);
        b.mat("steel_light", 0.2);
        b.turned(16, 0.340, 0.050, 0.365, 0.046, 0.370, 0.030, 0.400, 0.030);
        b.mat("brass", 0.1);
        b.rod(EngineBuilder.v(-0.075, 0, 0.415), EngineBuilder.v(0.075, 0, 0.415), 0.022, 10, true);
        b.turned(12, 0.420, 0.030, 0.445, 0.030);
        return b.mesh;
    }

    private static Mesh toolbox() {
        EngineBuilder b = new EngineBuilder();
        b.mat("motor_red", 0.4);
        b.box(-0.20, 0, -0.10, 0.20, 0.15, 0.10);
        b.mat("steel", 0.3);
        b.box(-0.203, 0.140, -0.103, 0.203, 0.155, 0.103);
        b.mat("motor_red", 0.4);
        b.box(-0.195, 0.155, -0.095, 0.195, 0.195, 0.095);
        b.mat("steel_light", 0.3);
        for (int s = -1; s <= 1; s += 2) {
            b.box(s * 0.12 - 0.022, 0.115, 0.10, s * 0.12 + 0.022, 0.175, 0.116);
        }
        b.mat("black", 0.3);
        b.pipe(0.015, 8, false, EngineBuilder.v(-0.09, 0.19, 0), EngineBuilder.v(-0.09, 0.255, 0), EngineBuilder.v(0.09, 0.255, 0), EngineBuilder.v(0.09, 0.19, 0));
        return b.mesh;
    }

    static void sprite(Path dir, String name, Mesh mesh, double yaw, double pitch) throws IOException {
        AO.bake(0.06, null, mesh);
        draw(dir, name, mesh, yaw, pitch, 32, 0.45);
    }

    /** The picture of a whole engine for the inventory: the model itself has too many faces to be drawn in every slot. */
    static void icon(Path dir, String name, Mesh mesh, double yaw, double pitch) throws IOException {
        Files.createDirectories(dir);
        draw(dir, name, mesh, yaw, pitch, 64, 0.30);
    }

    private static void draw(Path dir, String name, Mesh mesh, double yaw, double pitch, int size, double rimDepth) throws IOException {
        int over = 10, big = size * over;
        double cy = Math.cos(Math.toRadians(yaw)), sy = Math.sin(Math.toRadians(yaw));
        double cp = Math.cos(Math.toRadians(pitch)), sp = Math.sin(Math.toRadians(pitch));
        double[] lo = {1e9, 1e9}, hi = {-1e9, -1e9};
        for (double[] p : mesh.pos) {
            double[] q = Preview.rot(p, cy, sy, cp, sp);
            for (int i = 0; i < 2; i++) {
                lo[i] = Math.min(lo[i], q[i]);
                hi[i] = Math.max(hi[i], q[i]);
            }
        }
        // the point that lands in the middle of the picture, turned back into the model
        double mx = (lo[0] + hi[0]) / 2, my = (lo[1] + hi[1]) / 2;
        double[] centre = {mx * cy - my * sp * sy, my * cp, -mx * sy - my * sp * cy};
        double half = Math.max(hi[0] - lo[0], hi[1] - lo[1]) / 2;
        BufferedImage image = new BufferedImage(big, big, BufferedImage.TYPE_INT_RGB);
        int[] fill = new int[big * big];
        Arrays.fill(fill, KEY);
        image.setRGB(0, 0, big, big, fill, 0, big);
        Preview.renderView(mesh, image, 0, 0, big, big, yaw, pitch, centre, half * 0.60 / 0.47);

        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double r = 0, g = 0, b = 0;
                int n = 0;
                for (int j = 0; j < over; j++) {
                    for (int i = 0; i < over; i++) {
                        int c = image.getRGB(x * over + i, y * over + j);
                        if (c != KEY) {
                            r += (c >> 16) & 255;
                            g += (c >> 8) & 255;
                            b += c & 255;
                            n++;
                        }
                    }
                }
                if (n >= over * over * 0.45) {
                    out.setRGB(x, y, Tex.rgb(r / n * 1.12 + 6, g / n * 1.12 + 6, b / n * 1.12 + 6));
                }
            }
        }
        // darker rim, as on hand-drawn item pictures
        BufferedImage rim = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int c = out.getRGB(x, y);
                if (c >>> 24 != 0) {
                    boolean edge = x == 0 || y == 0 || x == size - 1 || y == size - 1 || out.getRGB(x - 1, y) >>> 24 == 0
                        || out.getRGB(x + 1, y) >>> 24 == 0 || out.getRGB(x, y - 1) >>> 24 == 0 || out.getRGB(x, y + 1) >>> 24 == 0;
                    c = edge ? Tex.mix(c, 14, 14, 18, rimDepth) : c;
                }
                rim.setRGB(x, y, c);
            }
        }
        ImageIO.write(rim, "png", dir.resolve(name + ".png").toFile());
    }
}
