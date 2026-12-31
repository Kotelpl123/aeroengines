import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Makes the engine models (OBJ), their textures and the model JSON files.
 *
 * <pre>
 * javac -d build/tools tools/*.java
 * java -cp build/tools ModelGen src/main/resources [folder for preview pictures] [only these engines]
 * </pre>
 *
 * One block is one metre. Engines point north (-Z), the shaft goes through the middle of the block and the block's front
 * face is z = 0. Sizes match {@code EngineGeometry}.
 */
public class ModelGen extends Kit {
    private static Path assets;

    public static void main(String[] args) throws Exception {
        assets = Path.of(args[0]).resolve("assets/aeroengines");
        Path previews = args.length > 1 ? Path.of(args[1]) : null;
        String only = args.length > 2 ? args[2] : "";
        Assembly.load(Path.of("tools/assembly.txt"));
        Textures.all(assets.resolve("textures/block/obj"));
        if (!Boolean.getBoolean("models")) { // -Dmodels=true: only those, while working on them
            ItemSprites.all(assets.resolve("textures/item"));
            Puffs.all(assets.resolve("textures/particle"));
        } else if (only.equals("gearbox_parts")) {
            ItemSprites.gearboxes(assets.resolve("textures/item"));
        } else if (only.equals("linkage")) {
            WorkshopSprites.linkages(assets.resolve("textures/item"));
        }
        for (String dir : new String[]{"models/obj", "models/block", "models/item", "blockstates", "engine_parts"}) {
            Files.createDirectories(assets.resolve(dir));
        }
        if (previews != null) {
            Files.createDirectories(previews);
        }

        if (only.isEmpty() || List.of(only.split(",")).contains("assembly_table")) {
            bench(previews);
            obj("fastener_screw", Fasteners.screw(), "steel");
            obj("fastener_bolt", Fasteners.bolt(), "steel");
            obj("fastener_stud", Fasteners.stud(), "steel");
            for (var hand : HandModels.all().entrySet()) {
                obj(hand.getKey(), hand.getValue(), "steel");
                System.out.println(hand.getKey() + ": " + hand.getValue().faceCount() + " faces");
                if (previews != null) {
                    Preview.render(hand.getValue(), previews.resolve(hand.getKey() + ".png"));
                }
            }
        }
        if (only.isEmpty() || List.of(only.split(",")).contains("engine_crane")) {
            crane(previews);
        }
        if (only.isEmpty() || List.of(only.split(",")).contains("exhaust")) {
            exhaust(previews);
        }
        if (only.isEmpty() || List.of(only.split(",")).contains("instrument_panel")) {
            panel(previews);
        }
        if (only.isEmpty() || List.of(only.split(",")).contains("gear_lever")) {
            gearLever(previews);
        }
        if (only.isEmpty() || List.of(only.split(",")).contains("linkage")) {
            linkage(previews);
        }
        shaft();
        for (var e : GearboxModels.all().entrySet()) {
            if (only.isEmpty() || List.of(only.split(",")).contains(e.getKey())) {
                gearbox(e.getKey(), e.getValue().get(), previews);
            }
        }
        Map<String, java.util.function.Supplier<Mesh[]>> engines = new LinkedHashMap<>();
        engines.put("boxer_engine", PistonModels::boxer);
        engines.put("radial_engine", PistonModels::radial);
        engines.put("v12_engine", PistonModels::v12);
        engines.put("rotary_engine", MorePistonModels::rotary);
        engines.put("inline_engine", MorePistonModels::inline);
        engines.put("diesel_engine", MorePistonModels::diesel);
        engines.put("wankel_engine", MorePistonModels::wankel);
        engines.put("large_radial_engine", MorePistonModels::wasp);
        engines.put("turboprop_engine", TurbineModels::turboprop);
        engines.put("turboshaft_engine", TurbineModels::turboshaft);
        engines.put("turbojet_engine", TurbineModels::turbojet);
        engines.put("turbofan_engine", TurbineModels::turbofan);
        engines.put("electric_engine", ElectricModels::motor);
        engines.put("fighter_turbofan_engine", MoreJetModels::fighter);
        engines.put("large_turbofan_engine", MoreJetModels::large);
        engines.put("pulsejet_engine", () -> new Mesh[]{MoreJetModels.pulsejet()});
        engines.put("ramjet_engine", () -> new Mesh[]{MoreJetModels.ramjet()});
        engines.put("solid_rocket_engine", () -> new Mesh[]{MoreRocketModels.bottle()});
        engines.put("hydrogen_rocket_engine", () -> new Mesh[]{MoreRocketModels.expander()});
        engines.put("large_hydrogen_rocket_engine", () -> new Mesh[]{MoreRocketModels.shuttle()});
        engines.put("heavy_rocket_engine", () -> new Mesh[]{MoreRocketModels.saturn()});
        engines.put("ion_engine", () -> new Mesh[]{ElectricModels.thruster()});
        engines.put("aviation_battery", () -> new Mesh[]{ElectricModels.battery()});
        engines.put("small_rocket_engine", () -> new Mesh[]{RocketModels.small()});
        engines.put("large_rocket_engine", () -> new Mesh[]{RocketModels.large()});
        for (var e : engines.entrySet()) {
            if (!only.isEmpty() && !List.of(only.split(",")).contains(e.getKey())) {
                continue;
            }
            Mesh[] m = e.getValue().get();
            AO.bake(0.20, null, m);
            write(e.getKey(), m);
            Mesh inside = InsideModels.of(e.getKey());
            if (inside != null) {
                AO.bake(0.10, null, inside);
                obj(e.getKey() + "_inside", inside, particle(e.getKey()));
            }
            if (!e.getKey().equals("aviation_battery")) {
                Mesh rotor = m.length > 1 ? m[1] : null;
                Assembly.check(e.getKey(), m[0], rotor, inside);
                Map<String, Fasteners.Row> rows = Fasteners.find(Assembly.steps(e.getKey()), m[0], rotor, inside);
                parts(e.getKey(), rows, m[0], rotor, inside);
                if (previews != null) {
                    Assembly.picture(e.getKey(), previews.resolve(e.getKey() + "_steps.png"), rows, m[0], rotor, inside);
                }
            }
            Mesh whole = Mesh.merge(m);
            double[] b = whole.bounds();
            System.out.printf(Locale.ROOT, "%-20s %6d faces, x %.2f..%.2f  y %.2f..%.2f  z %.2f..%.2f%n", e.getKey(), whole.faceCount(),
                b[0] - 0.5, b[3] - 0.5, b[1] - 0.5, b[4] - 0.5, b[2], b[5]);
            if (previews != null) {
                EngineBuilder shaft = EngineBuilder.onAxis();
                if (b[2] > 0.1) {
                    // the game puts a Create shaft here; this only shows where
                    shaft.mat("steel", 0.6);
                    shaft.box(-0.125, -0.125, 0, 0.125, 0.125, EngineBuilder.ROOM - 0.014);
                }
                Preview.render(Mesh.merge(whole, shaft.mesh), previews.resolve(e.getKey() + ".png"));
            }
        }
    }

    private static void write(String id, Mesh[] m) throws IOException {
        obj(id, m[0], particle(id));
        if (m.length > 1) {
            obj(id + "_rotor", m[1], particle(id));
        }
        if (id.equals("aviation_battery")) {
            horizontalBlockstate(id);
        } else {
            blockstate(id);
        }
        item(id, Mesh.merge(m), m.length > 1, particle(id), id);
    }

    /** The assembly bench: two halves, and both together in the hand. */
    private static void bench(Path previews) throws IOException {
        Mesh main = BenchModels.drawers(), other = BenchModels.vice(), beside = new Mesh();
        beside.append(other, -1, 0, 0);
        AO.bake(0.25, new double[]{0, 0}, main, beside);
        other = new Mesh();
        other.append(beside, 1, 0, 0);
        obj("assembly_table", main, "motor_red");
        obj("assembly_table_other", other, "bench");
        StringJoiner variants = new StringJoiner(",\n");
        String[] facings = {"north", "east", "south", "west"};
        for (int i = 0; i < 4; i++) {
            for (String half : new String[]{"main", "other"}) {
                variants.add(String.format("    \"facing=%s,half=%s\": { \"model\": \"aeroengines:block/assembly_table%s\"%s }", facings[i], half,
                    half.equals("main") ? "" : "_other", i == 0 ? "" : ", \"y\": " + 90 * i));
            }
        }
        text("blockstates/assembly_table.json", "{\n  \"variants\": {\n" + variants + "\n  }\n}\n");
        Mesh whole = Mesh.merge(main, beside);
        obj("assembly_table_whole", whole, "motor_red");
        item("assembly_table", whole, false, "motor_red", "assembly_table_whole");
        if (previews != null) {
            Preview.render(whole, previews.resolve("assembly_table.png"));
        }
    }

    /** The instrument panel. On a wall it is as modelled; it lies on its back on the floor, and hangs face down from a ceiling. */
    private static void panel(Path previews) throws IOException {
        Mesh panel = PanelModels.panel();
        AO.bake(0.05, null, panel);
        obj("instrument_panel", panel, "paint_grey");
        obj("panel_switch", PanelModels.lever(), "steel_light");
        item("instrument_panel", PanelModels.picture(), false, "paint_grey", "instrument_panel");
        StringJoiner variants = new StringJoiner(",\n");
        String[] facings = {"north", "east", "south", "west"}, faces = {"wall", "floor", "ceiling"};
        for (int face = 0; face < 3; face++) {
            for (int i = 0; i < 4; i++) {
                variants.add(variant("face=" + faces[face] + ",facing=" + facings[i], "instrument_panel", new int[]{0, 270, 90}[face], 90 * i));
            }
        }
        text("blockstates/instrument_panel.json", "{\n  \"variants\": {\n" + variants + "\n  }\n}\n");
        System.out.println("instrument_panel: " + panel.faceCount() + " faces");
        if (previews != null) {
            Preview.render(panel, previews.resolve("instrument_panel.png"));
        }
    }

    /** A gearbox: its casing, the couplings (the game turns each at its own speed), and what is inside, for the bench. */
    private static void gearbox(String id, Mesh[] m, Path previews) throws IOException {
        AO.bake(0.055, null, m[0], m[1]);
        AO.bake(0.06, null, m[2]);
        obj(id, m[0], particle(id));
        obj(id + "_rotor", m[1], particle(id));
        obj(id + "_inside", m[2], particle(id));
        Mesh coupling = GearboxModels.coupling();
        AO.bake(0.06, null, coupling);
        obj("gearbox_coupling", coupling, "steel_light");
        blockstate(id);
        item(id, Mesh.merge(m[0], m[1]), true, particle(id), id);
        Assembly.check(id, m);
        Map<String, Fasteners.Row> rows = Fasteners.find(Assembly.steps(id), m);
        parts(id, rows, m[0], m[1], m[2]);
        double[] b = Mesh.merge(m[0], m[1]).bounds();
        System.out.printf(Locale.ROOT, "%-20s %6d faces, %6d inside, x %.2f..%.2f  y %.2f..%.2f  z %.2f..%.2f%n", id, m[0].faceCount() + m[1].faceCount(), m[2].faceCount(),
            b[0] - 0.5, b[3] - 0.5, b[1] - 0.5, b[4] - 0.5, b[2], b[5]);
        if (previews != null) {
            Assembly.picture(id, previews.resolve(id + "_steps.png"), rows, m);
            Preview.render(Mesh.merge(m[0], m[1]), previews.resolve(id + ".png"));
            Preview.render(Mesh.merge(m[1], m[2]), previews.resolve(id + "_inside.png"));
        }
    }

    /** The gear lever stands the same ways as the instrument panel. */
    private static void gearLever(Path previews) throws IOException {
        Mesh lever = GearboxModels.lever();
        AO.bake(0.08, null, lever);
        obj("gear_lever", lever, "paint_grey");
        obj("gear_stick", GearboxModels.stick(), "steel_light");
        item("gear_lever", GearboxModels.leverPicture(), false, "paint_grey", "gear_lever");
        StringJoiner variants = new StringJoiner(",\n");
        String[] facings = {"north", "east", "south", "west"}, faces = {"wall", "floor", "ceiling"};
        for (int face = 0; face < 3; face++) {
            for (int i = 0; i < 4; i++) {
                variants.add(variant("face=" + faces[face] + ",facing=" + facings[i], "gear_lever", new int[]{0, 270, 90}[face], 90 * i));
            }
        }
        text("blockstates/gear_lever.json", "{\n  \"variants\": {\n" + variants + "\n  }\n}\n");
        if (previews != null) {
            Preview.render(GearboxModels.leverPicture(), previews.resolve("gear_lever.png"));
        }
    }

    /** The rod and the cable between a gear lever and a gearbox that stands apart from it. */
    private static void linkage(Path previews) throws IOException {
        for (var piece : LinkageModels.all().entrySet()) {
            AO.bake(0.03, null, piece.getValue());
            obj(piece.getKey(), piece.getValue(), "steel");
            System.out.println(piece.getKey() + ": " + piece.getValue().faceCount() + " faces");
        }
        if (previews != null) {
            Preview.render(LinkageModels.clipped(), previews.resolve("linkage_clip.png"));
            Preview.render(LinkageModels.all().get("linkage_gland"), previews.resolve("linkage_gland.png"));
        }
    }

    /** The crane, the stand, and what an engine is bolted down with. */
    private static void crane(Path previews) throws IOException {
        for (var piece : CraneModels.all().entrySet()) {
            AO.bake(0.10, null, piece.getValue());
            obj(piece.getKey(), piece.getValue(), "yellow");
            System.out.println(piece.getKey() + ": " + piece.getValue().faceCount() + " faces");
        }
        obj("mount_plate", CraneModels.plate(), "engine_black");
        obj("mount_arm", CraneModels.arm(), "steel");
        obj("mount_bolt", CraneModels.mountBolt(), "steel_light");
        Mesh crane = CraneModels.whole(1.5, 1.15, 20, null, 0);
        AO.bake(0.15, null, crane);
        obj("engine_crane_whole", crane, "yellow");
        item("engine_crane", crane, false, "yellow", "engine_crane_whole");

        Mesh stand = CraneModels.stand(), whole = CraneModels.standWhole();
        AO.bake(0.25, null, stand);
        AO.bake(0.25, null, whole);
        obj("engine_stand", stand, "yellow");
        obj("engine_stand_whole", whole, "yellow");
        item("engine_stand", whole, false, "yellow", "engine_stand_whole");
        StringJoiner parts = new StringJoiner(",\n");
        // the model stands on the floor: up. BOLTS counts them going in, and then once more being tightened
        Map<String, String> turns = new LinkedHashMap<>();
        turns.put("up", "");
        turns.put("down", ", \"x\": 180");
        turns.put("north", ", \"x\": 90");
        turns.put("east", ", \"x\": 90, \"y\": 90");
        turns.put("south", ", \"x\": 90, \"y\": 180");
        turns.put("west", ", \"x\": 90, \"y\": 270");
        for (int i = 0; i < 4; i++) {
            obj("engine_stand_bolt_" + i, CraneModels.standBolt(i, true), "steel_light");
            obj("engine_stand_bolt_" + i + "_loose", CraneModels.standBolt(i, false), "steel_light");
        }
        for (var turn : turns.entrySet()) {
            String part = "    { \"when\": { \"facing\": \"" + turn.getKey() + "\"%s }, \"apply\": { \"model\": \"aeroengines:block/engine_stand%s\"" + turn.getValue() + " } }";
            parts.add(part.formatted("", ""));
            for (int i = 0; i < 4; i++) {
                StringJoiner loose = new StringJoiner("|"), tight = new StringJoiner("|");
                for (int k = 0; k <= 8; k++) {
                    if (k > 4 + i) {
                        tight.add("" + k);
                    } else if (k > i) {
                        loose.add("" + k);
                    }
                }
                parts.add(part.formatted(", \"bolts\": \"" + loose + "\"", "_bolt_" + i + "_loose"));
                parts.add(part.formatted(", \"bolts\": \"" + tight + "\"", "_bolt_" + i));
            }
        }
        text("blockstates/engine_stand.json", "{\n  \"multipart\": [\n" + parts + "\n  ]\n}\n");
        if (previews != null) {
            Preview.render(crane, previews.resolve("engine_crane.png"));
            Preview.render(whole, previews.resolve("engine_stand.png"));
            Mesh engine = Mesh.merge(PistonModels.radial()).centered();
            Preview.render(CraneModels.whole(2.35, 1.22, 35, engine, 0.70), previews.resolve("engine_crane_loaded.png"));
            Preview.render(CraneModels.plate(), previews.resolve("mount_plate.png"));
        }
    }

    /** Pipes, mufflers and the rest of what engines breathe out through. */
    private static void exhaust(Path previews) throws IOException {
        for (boolean wrapped : new boolean[]{false, true}) {
            for (var piece : ExhaustModels.tubes(wrapped).entrySet()) {
                AO.bake(0.08, null, piece.getValue());
                boolean welded = !wrapped && piece.getKey().equals("elbow");
                obj("exhaust_tube_" + piece.getKey() + (wrapped ? "_wrapped" : ""), welded ? Mesh.merge(piece.getValue(), ExhaustModels.elbowWelds()) : piece.getValue(), "exhaust");
            }
        }
        // the game puts pipes together from the other pieces: see ExhaustModel
        text("blockstates/exhaust_tube.json", "{\n  \"variants\": {\n" + variant("wrapped=false", "exhaust_tube_straight", 0, 0) + ",\n"
            + variant("wrapped=true", "exhaust_tube_straight_wrapped", 0, 0) + "\n  }\n}\n");
        Mesh tube = ExhaustModels.tubes(false).get("straight");
        AO.bake(0.08, null, tube);
        item("exhaust_tube", tube, false, "exhaust", "exhaust_tube_straight");

        Map<String, Mesh> devices = new LinkedHashMap<>();
        devices.put("straight_muffler", ExhaustModels.straightMuffler());
        devices.put("chamber_muffler", ExhaustModels.chamberMuffler());
        devices.put("catalytic_converter", ExhaustModels.catalyst());
        devices.put("flame_damper", ExhaustModels.flameDamper());
        devices.put("exhaust_heater", ExhaustModels.heater());
        devices.put("exhaust_tip", ExhaustModels.tip());
        devices.put("rain_flap", ExhaustModels.flap(false));
        for (var device : devices.entrySet()) {
            String id = device.getKey(), particle = id.equals("chamber_muffler") ? "sheet" : id.equals("exhaust_heater") ? "copper" : id.equals("straight_muffler") ? "steel_light" : "exhaust";
            AO.bake(0.12, null, device.getValue());
            obj(id, device.getValue(), particle);
            item(id, device.getValue(), false, particle, id);
            System.out.println(id + ": " + device.getValue().faceCount() + " faces");
            StringJoiner variants = new StringJoiner(",\n");
            switch (id) {
                case "exhaust_heater" -> {
                    for (int heat = 0; heat < 4; heat++) {
                        variants.add(variant("axis=x,heat=" + heat, id, 0, 0));
                        variants.add(variant("axis=z,heat=" + heat, id, 0, 90));
                    }
                }
                case "exhaust_tip", "rain_flap" -> {
                    for (String open : id.equals("rain_flap") ? new String[]{",open=false", ",open=true"} : new String[]{""}) {
                        String model = open.endsWith("true") ? id + "_open" : id;
                        int[][] turns = {{0, 0}, {180, 0}, {90, 0}, {90, 90}, {90, 180}, {90, 270}};
                        String[] facings = {"up", "down", "north", "east", "south", "west"};
                        for (int i = 0; i < 6; i++) {
                            variants.add(variant("facing=" + facings[i] + open, model, turns[i][0], turns[i][1]));
                        }
                    }
                }
                default -> {
                    variants.add(variant("axis=y", id, 0, 0));
                    variants.add(variant("axis=z", id, 90, 0));
                    variants.add(variant("axis=x", id, 90, 90));
                }
            }
            text("blockstates/" + id + ".json", "{\n  \"variants\": {\n" + variants + "\n  }\n}\n");
            if (previews != null) {
                Preview.render(device.getValue(), previews.resolve(id + ".png"));
            }
        }
        Mesh open = ExhaustModels.flap(true);
        AO.bake(0.12, null, open);
        obj("rain_flap_open", open, "exhaust");
        if (previews != null) {
            Mesh sample = ExhaustModels.sample();
            Preview.render(sample, previews.resolve("exhaust_line.png"));
        }
    }

    private static String variant(String when, String model, int x, int y) {
        return "    \"" + when + "\": { \"model\": \"aeroengines:block/" + model + "\"" + (x == 0 ? "" : ", \"x\": " + x) + (y == 0 ? "" : ", \"y\": " + y) + " }";
    }

    /** Which faces of each model belong to which part, in the order of the OBJ file: "part#number faces". */
    private static void parts(String id, Map<String, Fasteners.Row> rows, Mesh body, Mesh rotor, Mesh inside) throws IOException {
        StringJoiner models = new StringJoiner(",\n", "{\n", "\n}\n");
        Mesh[] all = {body, rotor, inside};
        for (int i = 0; i < 3; i++) {
            if (all[i] == null) {
                continue;
            }
            StringJoiner parts = new StringJoiner(", ");
            all[i].parts().forEach((part, faces) -> {
                if (part.isEmpty()) {
                    throw new IllegalStateException(id + ": faces that belong to no part");
                }
                parts.add("\"" + part + " " + faces.values().stream().mapToInt(List::size).sum() + "\"");
            });
            models.add("  \"" + new String[]{"body", "rotor", "inside"}[i] + "\": [" + parts + "]");
        }
        // where the fasteners are: for each step the size of the head, then position and direction of each, place by place
        StringJoiner fasteners = new StringJoiner(",\n", "  \"fasteners\": {\n", "\n  }");
        rows.forEach((part, row) -> {
            StringJoiner places = new StringJoiner(", ");
            for (List<double[][]> place : row.at()) {
                StringJoiner numbers = new StringJoiner(", ", "[", "]");
                for (double[][] f : place) {
                    for (int i = 0; i < 6; i++) {
                        numbers.add(String.format(Locale.ROOT, i < 3 ? "%.4f" : "%.3f", f[i / 3][i % 3]));
                    }
                }
                places.add(numbers.toString());
            }
            fasteners.add(String.format(Locale.ROOT, "    \"%s\": { \"size\": %.4f, \"at\": [%s] }", part, row.size(), places));
        });
        models.add(fasteners.toString());
        text("engine_parts/" + id + ".json", models.toString());
    }

    /** Colour of the bits that fly off when it is broken. */
    private static String particle(String id) {
        return switch (id) {
            case "boxer_engine", "radial_engine", "large_radial_engine" -> "paint_grey";
            case "v12_engine", "diesel_engine" -> "engine_black";
            case "inline_engine", "wankel_engine" -> "alu";
            case "rotary_engine" -> "cylinder";
            case "electric_engine" -> "anodized";
            case "turbofan_engine", "large_turbofan_engine", "aviation_battery" -> "white";
            case "fighter_turbofan_engine" -> "titanium";
            case "pulsejet_engine" -> "sheet";
            case "manual_gearbox", "automatic_gearbox", "cvt_gearbox" -> "alu";
            case "planetary_gearbox" -> "paint_grey";
            case "sequential_gearbox", "bevel_gearbox", "rotor_gearbox" -> "magnesium";
            case "ramjet_engine" -> "alu_smooth";
            case "solid_rocket_engine" -> "olive";
            case "hydrogen_rocket_engine", "large_hydrogen_rocket_engine", "ion_engine" -> "steel_light";
            case "small_rocket_engine" -> "printed";
            case "turboprop_engine", "turboshaft_engine" -> "magnesium";
            default -> "inconel";
        };
    }

    private static void obj(String name, Mesh mesh, String particle) throws IOException {
        text("models/obj/" + name + ".obj", mesh.toObj(name + ".mtl", name).replace("\r\n", "\n"));
        text("models/obj/" + name + ".mtl", mesh.faces.keySet().stream()
            .map(mat -> "newmtl " + mat + "\nKd 1.0 1.0 1.0\nmap_Kd aeroengines:block/obj/" + mat + "\n").collect(Collectors.joining("\n")));
        text("models/block/" + name + ".json", """
            {
              "loader": "neoforge:obj",
              "model": "aeroengines:models/obj/%s.obj",
              "flip_v": false,
              "automatic_culling": false,
              "shade_quads": true,
              "emissive_ambient": false,
              "ambientocclusion": false,
              "render_type": "minecraft:cutout",
              "textures": {
                "particle": "aeroengines:block/obj/%s"
              }
            }
            """.formatted(name, particle));
    }

    /** One model for every facing, so that it is in memory once: the mod's EngineModel turns it. */
    private static void blockstate(String id) throws IOException {
        text("blockstates/" + id + ".json", """
            {
              "variants": {
                "": { "model": "aeroengines:block/%s" }
              }
            }
            """.formatted(id));
    }

    private static void horizontalBlockstate(String id) throws IOException {
        String model = "\"model\": \"aeroengines:block/" + id + "\"";
        text("blockstates/" + id + ".json", """
            {
              "variants": {
                "facing=north": { %1$s },
                "facing=east": { %1$s, "y": 90 },
                "facing=south": { %1$s, "y": 180 },
                "facing=west": { %1$s, "y": 270 }
              }
            }
            """.formatted(model));
    }

    /** The end of a Create shaft that an engine turns: Create's own pictures, on a box as thick as its shafts. North is its open end. */
    private static void shaft() throws IOException {
        double length = 16 * EngineBuilder.ROOM - 0.2;
        StringBuilder faces = new StringBuilder("\"north\": { \"texture\": \"#end\", \"uv\": [6, 6, 10, 10] }");
        String[] sides = {"up", "down", "east", "west"};
        int[] turns = {0, 180, 90, 270};
        for (int i = 0; i < 4; i++) {
            faces.append(String.format(Locale.ROOT, ",%n        \"%s\": { \"texture\": \"#side\", \"uv\": [6, 0, 10, %.2f]%s }", sides[i], length,
                turns[i] == 0 ? "" : ", \"rotation\": " + turns[i]));
        }
        text("models/block/shaft_end.json", String.format(Locale.ROOT, """
            {
              "textures": {
                "particle": "create:block/axis",
                "side": "create:block/axis",
                "end": "create:block/axis_top"
              },
              "elements": [
                {
                  "from": [6, 6, 0],
                  "to": [10, 10, %.2f],
                  "faces": {
                    %s
                  }
                }
              ]
            }
            """, length, faces).replace("\r", ""));
    }

    // ------------------------------------------------------------------ item models

    /** Item models show the body and the turning parts together, sized to fit and centred; in the inventory, a picture. */
    private static void item(String id, Mesh whole, boolean rotor, String particle, String model) throws IOException {
        double[] b = whole.bounds();
        double[] centre = {(b[0] + b[3]) / 2 - 0.5, (b[1] + b[4]) / 2 - 0.5, (b[2] + b[5]) / 2 - 0.5};
        double longest = Math.max(b[3] - b[0], Math.max(b[4] - b[1], b[5] - b[2]));
        double[] gui = {24, 145, 0};
        ItemSprites.icon(assets.resolve("textures/item/icon"), id, whole, -gui[1], gui[0]);
        StringJoiner display = new StringJoiner(",\n");
        display.add(transform("ground", new double[]{0, 0, 0}, 3, Math.min(0.5, 0.6 / longest), centre));
        display.add(transform("fixed", new double[]{0, 90, 0}, 0, 0.95 / longest, centre));
        display.add(transform("thirdperson_righthand", new double[]{75, 45, 0}, 2.5, Math.min(0.4, 0.62 / longest), centre));
        display.add(transform("thirdperson_lefthand", new double[]{75, 45, 0}, 2.5, Math.min(0.4, 0.62 / longest), centre));
        display.add(transform("firstperson_righthand", new double[]{0, 45, 0}, 0, Math.min(0.4, 0.6 / longest), centre));
        display.add(transform("firstperson_lefthand", new double[]{0, 225, 0}, 0, Math.min(0.4, 0.6 / longest), centre));
        String base = rotor ? """
                "loader": "neoforge:composite",
                "children": {
                  "body": { "parent": "aeroengines:block/%1$s" },
                  "rotor": { "parent": "aeroengines:block/%1$s_rotor" }
                },
                "item_render_order": [ "body", "rotor" ],
                "textures": {
                  "particle": "aeroengines:block/obj/%2$s"
                },
            """.formatted(id, particle) : """
                "parent": "aeroengines:block/%s",
            """.formatted(model);
        text("models/item/" + id + ".json", """
            {
              "loader": "neoforge:separate_transforms",
              "gui_light": "front",
              "textures": {
                "particle": "aeroengines:block/obj/%s"
              },
              "perspectives": {
                "gui": {
                  "parent": "minecraft:item/generated",
                  "textures": { "layer0": "aeroengines:item/icon/%s" }
                }
              },
              "base": {
            """.formatted(particle, id) + base + "    \"display\": {\n" + display + "\n    }\n  }\n}\n");
    }

    /** The rotation of an item display transform: X, then Y, then Z, applied to the model in reverse. */
    private static double[] turn(double[] p, double[] degrees) {
        double x = Math.toRadians(degrees[0]), y = Math.toRadians(degrees[1]), z = Math.toRadians(degrees[2]);
        double[] a = {p[0] * Math.cos(z) - p[1] * Math.sin(z), p[0] * Math.sin(z) + p[1] * Math.cos(z), p[2]};
        double[] c = {a[0] * Math.cos(y) + a[2] * Math.sin(y), a[1], -a[0] * Math.sin(y) + a[2] * Math.cos(y)};
        return new double[]{c[0], c[1] * Math.cos(x) - c[2] * Math.sin(x), c[1] * Math.sin(x) + c[2] * Math.cos(x)};
    }

    /** Moves the middle of the engine, not of its block, to the middle of the slot or hand; 'up' is in pixels. */
    private static String transform(String name, double[] rotation, double up, double scale, double[] centre) {
        double[] c = turn(centre, rotation);
        return String.format(Locale.ROOT,
            "      \"%s\": { \"rotation\": [%.0f, %.0f, %.0f], \"translation\": [%.3f, %.3f, %.3f], \"scale\": [%.3f, %.3f, %.3f] }",
            name, rotation[0], rotation[1], rotation[2], -c[0] * scale * 16, up - c[1] * scale * 16, -c[2] * scale * 16, scale, scale, scale);
    }

    private static void text(String path, String content) throws IOException {
        Files.write(assets.resolve(path), content.getBytes(StandardCharsets.UTF_8));
    }
}
