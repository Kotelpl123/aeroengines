package com.aeroengines;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.aeroengines.assembly.Tool;
import com.aeroengines.sim.Effect;
import com.aeroengines.sim.EngineSim;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.GearboxSim;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.Linkage;
import com.aeroengines.sim.PartMaterial;
import com.aeroengines.sim.PartRole;
import com.aeroengines.sim.SoundNames;
import com.aeroengines.sim.Upgrade;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Follows every reference between the resource files, and from the code to them, without starting Minecraft. */
class ResourcesTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final Path ASSETS = RES.resolve("assets/aeroengines");
    private static final Path CODE = Path.of("src/main/java/com/aeroengines");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(\\d+\\$)?[sd]|%%");

    private static final Set<String> HORSEPOWER = Set.of("goggles.aeroengines.horsepower", "tooltip.aeroengines.power");

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return fail("cannot read " + file + ": " + e);
        }
    }

    private static JsonObject json(Path file) {
        assertTrue(Files.isRegularFile(file), "missing " + file);
        return JsonParser.parseString(read(file)).getAsJsonObject();
    }

    private static List<Path> files(Path dir, String ending) throws IOException {
        try (Stream<Path> all = Files.walk(dir)) {
            return all.filter(p -> p.toString().endsWith(ending)).toList();
        }
    }

    private static Path asset(String kind, String id, String ending) {
        assertTrue(id.startsWith("aeroengines:"), id);
        return ASSETS.resolve(kind).resolve(id.substring("aeroengines:".length()) + ending);
    }

    /** Checks a model file and everything it leans on; vanilla and Create parents are taken on trust. */
    private static void checkModel(String id) throws IOException {
        if (id.startsWith("aeroengines:")) {
            checkModel(asset("models", id, ".json"), json(asset("models", id, ".json")));
        }
    }

    private static void checkModel(Path file, JsonObject model) throws IOException {
        if (model.has("parent")) {
            checkModel(model.get("parent").getAsString());
        }
        if (model.has("textures")) {
            for (var e : model.getAsJsonObject("textures").entrySet()) {
                String t = e.getValue().getAsString();
                if (t.startsWith("aeroengines:")) {
                    assertTrue(Files.isRegularFile(asset("textures", t, ".png")), file + " wants texture " + t);
                }
            }
        }
        if (model.has("model")) { // neoforge:obj
            String id = model.get("model").getAsString();
            Path obj = ASSETS.resolve(id.substring("aeroengines:".length()));
            assertTrue(Files.isRegularFile(obj), file + " wants " + id);
            checkObj(obj);
        }
        if (model.has("base")) { // neoforge:separate_transforms
            checkModel(file, model.getAsJsonObject("base"));
            for (var e : model.getAsJsonObject("perspectives").entrySet()) {
                checkModel(file, e.getValue().getAsJsonObject());
            }
        }
        if (model.has("children")) {
            for (var e : model.getAsJsonObject("children").entrySet()) {
                checkModel(file, e.getValue().getAsJsonObject());
            }
        }
    }

    private static void checkObj(Path obj) throws IOException {
        Set<String> used = new TreeSet<>(), defined = new TreeSet<>();
        int v = 0, vt = 0, vn = 0, faces = 0;
        Path mtl = null;
        for (String line : Files.readAllLines(obj)) {
            String[] w = line.trim().split("\\s+");
            switch (w[0]) {
                case "v" -> v++;
                case "vt" -> {
                    vt++;
                    double tu = Double.parseDouble(w[1]), tv = Double.parseDouble(w[2]);
                    assertTrue(tu > -1e-4 && tu < 1.0001 && tv > -1e-4 && tv < 1.0001, obj + " shows a piece of another texture: " + line);
                }
                case "vn" -> vn++;
                case "usemtl" -> used.add(w[1]);
                case "mtllib" -> mtl = obj.resolveSibling(w[1].substring(w[1].lastIndexOf('/') + 1));
                case "f" -> {
                    faces++;
                    assertTrue(w.length == 4 || w.length == 5, obj + ": a face with " + (w.length - 1) + " corners");
                    for (int i = 1; i < w.length; i++) {
                        String[] n = w[i].split("/");
                        assertTrue(Integer.parseInt(n[0]) <= v && Integer.parseInt(n[1]) <= vt && Integer.parseInt(n[2]) <= vn, obj + ": " + line);
                    }
                }
                default -> { }
            }
        }
        assertTrue(faces > 40, obj + " has " + faces + " faces");
        assertNotNull(mtl, obj + " names no mtl");
        assertTrue(Files.isRegularFile(mtl), "missing " + mtl);
        for (String line : Files.readAllLines(mtl)) {
            String[] w = line.trim().split("\\s+");
            if (w[0].equals("newmtl")) {
                defined.add(w[1]);
            } else if (w[0].equals("map_Kd") && w[1].startsWith("aeroengines:")) {
                assertTrue(Files.isRegularFile(asset("textures", w[1], ".png")), mtl + " wants " + w[1]);
            }
        }
        assertTrue(defined.containsAll(used), obj + " uses " + used + ", the mtl has " + defined);
    }

    @Test
    void blockstatesAndModelsLeadToFilesThatExist() throws IOException {
        for (String id : enginesAndGearboxes()) {
            // one for every facing and not turned: EngineModel turns it
            JsonObject variants = json(ASSETS.resolve("blockstates/" + id + ".json")).getAsJsonObject("variants");
            assertEquals(Set.of(""), variants.keySet(), id);
            assertEquals(Set.of("model"), variants.getAsJsonObject("").keySet(), id);
        }
        for (Path state : files(ASSETS.resolve("blockstates"), ".json")) {
            JsonObject json = json(state);
            if (json.has("multipart")) {
                for (JsonElement part : json.getAsJsonArray("multipart")) {
                    checkModel(part.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString());
                }
                continue;
            }
            for (var e : json.getAsJsonObject("variants").entrySet()) {
                JsonElement one = e.getValue().isJsonArray() ? e.getValue().getAsJsonArray().get(0) : e.getValue();
                checkModel(one.getAsJsonObject().get("model").getAsString());
            }
        }
        for (Path model : files(ASSETS.resolve("models"), ".json")) {
            checkModel(model, json(model));
        }
    }

    @Test
    void everyItemHasAModelAndAName() throws IOException {
        JsonObject lang = json(ASSETS.resolve("lang/en_us.json"));
        String registry = read(CODE.resolve("ModRegistry.java"));
        Set<String> items = new TreeSet<>(List.of("jet_fuel_bucket", "avgas_bucket", "liquid_oxygen_bucket", "liquid_hydrogen_bucket", "aviation_battery", "assembly_table", "engine_stand", "engine_crane", "instrument_panel", "gear_lever"));
        for (com.aeroengines.sim.ExhaustPiece piece : com.aeroengines.sim.ExhaustPiece.values()) {
            items.add(piece.id());
            assertTrue(lang.has("block.aeroengines." + piece.id()) && lang.has("block.aeroengines." + piece.id() + ".hint"), piece.id());
            assertTrue(Files.isRegularFile(RES.resolve("data/aeroengines/recipe/" + piece.id() + ".json")), "no recipe for " + piece.id());
            JsonObject body = json(RES.resolve("data/aeroengines/physics_block_properties/" + piece.id() + ".json")).getAsJsonObject("properties");
            assertEquals(piece.massKg / 1000, body.get("sable:mass").getAsDouble(), 1e-6, piece.id());
        }
        for (EngineSpec spec : EngineSpec.ALL) {
            items.add(spec.id);
            assertTrue(lang.has("block.aeroengines." + spec.id), spec.id);
        }
        for (GearboxSpec spec : GearboxSpec.ALL) {
            items.add(spec.id);
            assertTrue(lang.has("block.aeroengines." + spec.id) && lang.has("block.aeroengines." + spec.id + ".hint"), spec.id);
        }
        assertTrue(lang.has("block.aeroengines.gear_lever") && lang.has("item.aeroengines.gear_lever.hint"));
        Set<String> named = new TreeSet<>();
        for (Tool tool : Tool.values()) {
            named.add(tool.id());
        }
        for (Upgrade upgrade : Upgrade.values()) {
            named.add(upgrade.id());
        }
        for (Linkage linkage : Linkage.values()) {
            named.add(linkage.id);
            assertTrue(lang.has("item.aeroengines." + linkage.id) && lang.has("item.aeroengines." + linkage.id + ".hint"), linkage.id);
        }
        named.forEach(name -> assertTrue(Files.isRegularFile(ASSETS.resolve("textures/item/" + name + ".png")), "no picture of " + name));
        for (Path icon : files(ASSETS.resolve("textures/item"), ".png")) {
            String name = icon.getFileName().toString().replace(".png", "");
            if (icon.getParent().endsWith("icon")) {
                assertTrue(items.contains(name), "a picture of " + name + ", which is not a block");
                continue;
            }
            assertTrue(registry.contains('"' + name + '"') || named.contains(name), name + " has a picture but is not registered");
            items.add(name);
            assertTrue(lang.has("item.aeroengines." + name), name);
            if (Pattern.compile('"' + name + "\"[^;]*(HintItem|OilCanisterItem|FireExtinguisherItem|InstrumentPanelItem)::new").matcher(registry).find()) {
                assertTrue(lang.has("item.aeroengines." + name + ".hint"), "no hint for " + name);
            }
        }
        for (String item : items) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/item/" + item + ".json")), "no model for " + item);
            if (Files.isRegularFile(ASSETS.resolve("blockstates/" + item + ".json"))) {
                assertTrue(Files.isRegularFile(ASSETS.resolve("textures/item/icon/" + item + ".png")), "no inventory picture for " + item);
            }
        }
    }

    @Test
    void bothLanguagesSayTheSameThings() {
        JsonObject en = json(ASSETS.resolve("lang/en_us.json")), pl = json(ASSETS.resolve("lang/pl_pl.json"));
        assertEquals(en.keySet(), pl.keySet());
        for (String key : en.keySet()) {
            List<String> english = placeholders(en.get(key).getAsString()), polish = placeholders(pl.get(key).getAsString());
            if (HORSEPOWER.contains(key)) {
                // English gives mechanical horsepower, Polish metric (KM), which the code passes right after it
                String hp = english.getLast();
                english.set(english.size() - 1, "%" + (hp.charAt(1) - '0' + 1) + "$s");
            }
            assertEquals(english, polish, key);
        }
    }

    private static List<String> placeholders(String text) {
        List<String> found = new ArrayList<>();
        Matcher m = PLACEHOLDER.matcher(text);
        while (m.find()) {
            found.add(m.group());
        }
        found.sort(null);
        return found;
    }

    @Test
    void everythingTheCodeSaysIsTranslated() throws IOException {
        JsonObject en = json(ASSETS.resolve("lang/en_us.json"));
        Set<String> wanted = new TreeSet<>();
        for (EngineSim.Phase phase : EngineSim.Phase.values()) {
            wanted.add("goggles.aeroengines.phase." + phase.name().toLowerCase(Locale.ROOT));
        }
        for (EngineSim.Trouble trouble : EngineSim.Trouble.values()) {
            if (trouble != EngineSim.Trouble.NONE) {
                wanted.add("goggles.aeroengines.trouble." + trouble.name().toLowerCase(Locale.ROOT));
            }
        }
        for (PartMaterial material : PartMaterial.values()) {
            wanted.add("material.aeroengines." + material.id());
        }
        for (Effect effect : Effect.values()) {
            wanted.add("effect.aeroengines." + effect.name().toLowerCase(Locale.ROOT));
        }
        for (GearboxSim.Trouble trouble : GearboxSim.Trouble.values()) {
            if (trouble != GearboxSim.Trouble.NONE) {
                wanted.add("goggles.aeroengines.gearbox.trouble." + trouble.name().toLowerCase(Locale.ROOT));
            }
        }
        for (GearboxSim.Answer answer : GearboxSim.Answer.values()) {
            if (answer != GearboxSim.Answer.DONE && answer != GearboxSim.Answer.ALREADY_THERE && answer != GearboxSim.Answer.NO_SUCH_GEAR) {
                wanted.add("message.aeroengines.gear_" + answer.name().toLowerCase(Locale.ROOT));
            }
        }
        for (String gear : List.of("park", "reverse", "neutral", "forward", "drive", "low")) {
            wanted.add("gear.aeroengines." + gear);
        }
        for (Upgrade upgrade : Upgrade.values()) {
            wanted.add("item.aeroengines." + upgrade.id() + ".hint");
        }
        for (Tool tool : Tool.values()) {
            wanted.add("item.aeroengines." + tool.id() + ".hint");
        }
        for (String need : List.of("before", "oil", "part", "fastener", "spin", "tighten")) {
            wanted.add("message.aeroengines.need_" + need);
        }
        // whole keys, and those put together as KEY + "..." or text("...") in one class
        for (Path file : files(CODE, ".java")) {
            if (file.toString().contains("test")) {
                continue;
            }
            String code = read(file);
            Matcher whole = Pattern.compile("\"((?:goggles|tooltip|message|screen|itemGroup|item|death|config|effect)\\.?aeroengines[\\w.]*[\\w])\"").matcher(code);
            while (whole.find()) {
                wanted.add(whole.group(1));
            }
            Matcher prefix = Pattern.compile("String KEY = \"([^\"]+)\"").matcher(code);
            if (prefix.find()) {
                Matcher part = Pattern.compile("(?:KEY \\+ |KEY \\+ \\([\\w ().<]+\\? |text\\(|stat\\([^\"()]*|add\\(tooltip, )\"([\\w.]*\\w)\"").matcher(code);
                while (part.find()) {
                    if (!part.group(1).endsWith("_")) { // the beginning of a key, see below
                        wanted.add(prefix.group(1) + part.group(1));
                    }
                }
            }
        }
        // the table's screen: what the hand has to do, and what goes wrong
        String screen = read(CODE.resolve("client/AssemblyScreen.java")), hands = read(CODE.resolve("client/Hands.java"));
        int hints = 0;
        for (Matcher hint = Pattern.compile("hint\\(Gesture\\.\\w+, (?:[^\";\n]*\\? )?\"(\\w+)\"(?: : \"(\\w+)\")?").matcher(screen); hint.find(); hints++) {
            for (String key : hint.group(2) == null ? List.of(hint.group(1)) : List.of(hint.group(1), hint.group(2))) {
                wanted.add("screen.aeroengines.do_" + key);
                wanted.add("screen.aeroengines.how_" + key);
            }
        }
        for (Matcher warning = Pattern.compile("warn\\((?:[^\"()]*\\? )?\"(\\w+)\"(?: : \"(\\w+)\")?").matcher(hands); warning.find(); hints++) {
            wanted.add("screen.aeroengines." + warning.group(1));
            if (warning.group(2) != null) {
                wanted.add("screen.aeroengines." + warning.group(2));
            }
        }
        // what the bolts and the crane say
        int said = 0;
        List<Path> talking = new ArrayList<>(files(CODE.resolve("mount"), ".java"));
        talking.addAll(files(CODE.resolve("gearbox"), ".java"));
        for (Path file : talking) {
            for (Matcher call = Pattern.compile("(?:\\b(?:tell|say)\\(|whyNone\\(\\) \\{)([^;]*);").matcher(read(file)); call.find(); ) {
                for (Matcher key = Pattern.compile("\"([a-z_]+)\"").matcher(call.group(1)); key.find(); said++) {
                    if (!key.group(1).endsWith("_")) {
                        wanted.add("message.aeroengines." + key.group(1));
                    }
                }
            }
        }
        for (String line : read(CODE.resolve("client/WorkHint.java")).split("\n")) {
            for (Matcher key = Pattern.compile("text\\(.*").matcher(line); key.find(); ) {
                for (Matcher word = Pattern.compile("\"([a-z_]+[a-z])\"").matcher(key.group()); word.find(); said++) {
                    wanted.add("hint.aeroengines." + word.group(1));
                }
            }
        }
        for (Matcher jobs = Pattern.compile("enum Job \\{\\s*NOTHING, ([A-Z_, ]+)").matcher(read(CODE.resolve("mount/EngineCrane.java"))); jobs.find(); said += 100) {
            for (String job : jobs.group(1).trim().split(", ")) {
                wanted.add("hint.aeroengines.crane_" + job.toLowerCase(Locale.ROOT));
            }
        }
        assertTrue(said > 140 && wanted.contains("message.aeroengines.fell_off") && wanted.contains("hint.aeroengines.crane_put_on_table"), "found only " + said);
        for (Matcher option = Pattern.compile("\\.define(?:InRange)?\\(\"(\\w+)\"").matcher(read(CODE.resolve("Config.java"))); option.find(); ) {
            wanted.add("aeroengines.configuration." + option.group(1));
            wanted.add("aeroengines.configuration." + option.group(1) + ".tooltip");
        }
        for (String group : List.of("all", "piston", "jet", "shaft", "rocket", "gearbox")) {
            wanted.add("screen.aeroengines.group_" + group);
        }
        enginesAndGearboxes().forEach(id -> wanted.add("screen.aeroengines.short_" + id));
        assertTrue(hints > 25, "found only " + hints + " hints and warnings");
        assertTrue(wanted.contains("screen.aeroengines.how_carry_tool") && wanted.contains("screen.aeroengines.fingers_first"));
        assertTrue(wanted.size() > 30, "found only " + wanted);
        wanted.removeIf(en::has);
        assertEquals(Set.of(), wanted, "not translated");
    }

    /** What tools/ModelGen says about the models, and the order in which the assembly table puts them together. */
    @Test
    void everyPartOfEveryEngineIsPutInOnce() throws IOException {
        JsonObject en = json(ASSETS.resolve("lang/en_us.json"));
        String registry = read(CODE.resolve("ModRegistry.java"));
        for (String id : enginesAndGearboxes()) {
            Set<String> onModels = new TreeSet<>(), inSteps = new TreeSet<>();
            JsonObject lists = json(ASSETS.resolve("engine_parts/" + id + ".json"));
            JsonObject holes = lists.remove("fasteners").getAsJsonObject();
            for (var e : lists.entrySet()) {
                int faces = 0;
                for (JsonElement part : e.getValue().getAsJsonArray()) {
                    Matcher m = Pattern.compile("([a-z_]+)(#\\d+)? (\\d+)").matcher(part.getAsString());
                    assertTrue(m.matches(), id + ": " + part);
                    onModels.add(m.group(1));
                    faces += Integer.parseInt(m.group(3));
                }
                Path obj = ASSETS.resolve("models/obj/" + id + (e.getKey().equals("body") ? "" : "_" + e.getKey()) + ".obj");
                assertEquals(Files.readAllLines(obj).stream().filter(l -> l.startsWith("f ")).count(), faces, obj.toString());
            }
            for (JsonElement element : json(RES.resolve("data/aeroengines/recipe/engine_assembly/" + id + ".json")).getAsJsonArray("steps")) {
                JsonObject step = element.getAsJsonObject();
                for (JsonElement part : step.getAsJsonArray("parts")) {
                    assertTrue(inSteps.add(part.getAsString()), id + " puts in twice: " + part);
                }
                String name = "assembly.aeroengines." + step.getAsJsonArray("parts").get(0).getAsString();
                assertTrue(en.has(name), name);
                String item = step.getAsJsonObject("ingredient").get("item").getAsString().substring("aeroengines:".length());
                assertTrue(registry.contains('"' + item + '"'), item);
                int fasteners = step.has("fasteners") ? step.get("fasteners").getAsInt() : 0;
                JsonObject row = holes.getAsJsonObject(step.getAsJsonArray("parts").get(0).getAsString());
                assertEquals(fasteners > 0, row != null, name + " of " + id);
                if (row != null) {
                    JsonArray places = row.getAsJsonArray("at");
                    assertEquals(step.has("places") ? step.get("places").getAsInt() : 1, places.size(), name + " of " + id);
                    places.forEach(place -> assertEquals(6 * fasteners, place.getAsJsonArray().size(), name + " of " + id));
                    assertTrue(row.get("size").getAsDouble() > 0.002, name + " of " + id);
                }
            }
            assertEquals(onModels, inSteps, id);
        }
    }

    private static List<String> enginesAndGearboxes() {
        return Stream.concat(EngineSpec.ALL.stream().map(spec -> spec.id), GearboxSpec.ALL.stream().map(spec -> spec.id)).toList();
    }

    /** Each part can be made of each material that the engine model knows for it, and only of those. */
    @Test
    void everyMaterialHasItsRecipe() throws IOException {
        Set<String> wanted = new TreeSet<>(), there = new TreeSet<>();
        for (PartRole role : PartRole.values()) {
            role.others.forEach(material -> wanted.add(role.item() + " " + material.id()));
        }
        for (Path file : files(RES.resolve("data/aeroengines/recipe/material"), ".json")) {
            JsonObject result = json(file).getAsJsonObject("result");
            there.add(result.get("id").getAsString().substring("aeroengines:".length()) + " " + result.getAsJsonObject("components").get("aeroengines:material").getAsString());
        }
        assertEquals(wanted, there);
    }

    @Test
    void everyWeightHasItsMass() {
        for (EngineSpec spec : EngineSpec.ALL) {
            JsonObject physics = json(RES.resolve("data/aeroengines/physics_block_properties/" + spec.id + ".json"));
            assertEquals(spec.massKg / 1000, physics.getAsJsonObject("properties").get("sable:mass").getAsDouble(), 1e-6, spec.id);
            JsonObject states = physics.getAsJsonObject("overrides");
            assertEquals(6 * 13, states.size(), spec.id);
            for (int weight = 0; weight < 13; weight++) {
                JsonObject one = states.getAsJsonObject("facing=up,weight=" + weight);
                assertEquals(spec.massKg / 1000 * (0.6 + 0.05 * weight), one.get("sable:mass").getAsDouble(), 2e-5, spec.id + " " + weight);
                assertEquals(3, one.getAsJsonArray("sable:inertia").size());
            }
        }
        for (GearboxSpec spec : GearboxSpec.ALL) {
            JsonObject physics = json(RES.resolve("data/aeroengines/physics_block_properties/" + spec.id + ".json"));
            assertEquals(spec.massKg / 1000, physics.getAsJsonObject("properties").get("sable:mass").getAsDouble(), 1e-6, spec.id);
            boolean turns = spec.kind == GearboxSpec.Kind.BEVEL;
            JsonObject states = physics.getAsJsonObject("overrides");
            assertEquals(6 * 13 * (turns ? 4 : 1), states.size(), spec.id);
            for (int weight = 0; weight < 13; weight++) {
                JsonObject one = states.getAsJsonObject("facing=up," + (turns ? "turn=3," : "") + "weight=" + weight);
                assertEquals(spec.massKg / 1000 * (0.6 + 0.05 * weight), one.get("sable:mass").getAsDouble(), 2e-5, spec.id + " " + weight);
            }
        }
    }

    @Test
    void soundsMatchTheRegistry() throws IOException {
        JsonObject sounds = json(ASSETS.resolve("sounds.json"));
        Set<String> played = new TreeSet<>();
        assertEquals(new TreeSet<>(SoundNames.all()), new TreeSet<>(sounds.keySet()));
        JsonObject en = json(ASSETS.resolve("lang/en_us.json"));
        for (var e : sounds.entrySet()) {
            JsonObject sound = e.getValue().getAsJsonObject();
            assertTrue(!sound.has("subtitle") || en.has(sound.get("subtitle").getAsString()), e.getKey() + " has no subtitle");
            JsonArray list = sound.getAsJsonArray("sounds");
            for (JsonElement s : list) {
                String id = s.isJsonObject() ? s.getAsJsonObject().get("name").getAsString() : s.getAsString();
                Path ogg = asset("sounds", id, ".ogg");
                assertTrue(Files.isRegularFile(ogg), "missing " + ogg);
                byte[] head = Files.readAllBytes(ogg);
                assertEquals("OggS", new String(head, 0, 4, StandardCharsets.US_ASCII), ogg.toString());
                assertEquals(1, head[39], ogg + " must be mono, or it cannot be placed in the world");
                played.add(ogg.getFileName().toString());
            }
        }
        for (Path ogg : files(ASSETS.resolve("sounds"), ".ogg")) {
            assertTrue(played.contains(ogg.getFileName().toString()), ogg + " is never played");
        }
    }

    @Test
    void everyParticleHasItsPictures() {
        Matcher m = Pattern.compile("PARTICLES\\.register\\(\"(\\w+)\"").matcher(read(CODE.resolve("ModRegistry.java")));
        int found = 0;
        while (m.find()) {
            var textures = json(ASSETS.resolve("particles/" + m.group(1) + ".json")).getAsJsonArray("textures");
            assertFalse(textures.isEmpty(), m.group(1));
            for (var texture : textures) {
                String name = texture.getAsString();
                assertTrue(name.startsWith("aeroengines:") && Files.isRegularFile(ASSETS.resolve("textures/particle/" + name.substring(12) + ".png")), m.group(1) + " wants " + name);
            }
            found++;
        }
        assertTrue(found > 0);
    }

    /** The shaft is drawn with Create's own pictures, starts at the edge of the block, and ends inside the socket of every engine. */
    @Test
    void theShaftOfCreateSitsInEveryEngine() throws IOException {
        JsonObject shaft = json(ASSETS.resolve("models/block/shaft_end.json"));
        for (var e : shaft.getAsJsonObject("textures").entrySet()) {
            assertTrue(e.getValue().getAsString().startsWith("create:block/axis"), e.toString());
        }
        assertFalse(Files.exists(RES.resolve("assets/create")), "Create's pictures stay in Create");
        JsonObject box = shaft.getAsJsonArray("elements").get(0).getAsJsonObject();
        assertEquals(0, box.getAsJsonArray("from").get(2).getAsDouble());
        double end = box.getAsJsonArray("to").get(2).getAsDouble() / 16;
        int engines = 0;
        for (Path rotor : files(ASSETS.resolve("models/block"), "_rotor.json")) {
            String id = rotor.getFileName().toString().replace("_rotor.json", "");
            EngineSpec spec = EngineSpec.ALL.stream().filter(s -> s.id.equals(id)).findFirst().orElse(null);
            if (spec == null || !spec.family.drivesShaft()) {
                continue;
            }
            engines++;
            double front = 1, floor = 1;
            for (String line : Files.readAllLines(ASSETS.resolve("models/obj/" + id + "_rotor.obj"))) {
                String[] w = line.split("\\s+");
                if (w[0].equals("v")) {
                    double z = Double.parseDouble(w[3]);
                    front = Math.min(front, z);
                    if (Math.abs(Double.parseDouble(w[1]) - 0.5) < 0.12 && Math.abs(Double.parseDouble(w[2]) - 0.5) < 0.12) {
                        floor = Math.min(floor, z);
                    }
                }
            }
            assertTrue(front > 0.1 && front < end - 0.02, id + ": the socket starts at " + front + ", the shaft ends at " + end);
            // it stands in the plate at the bottom of the socket, 0.002 thick, so that no gap shows
            assertTrue(floor < end && floor > end - 0.002, id + ": the bottom of the socket is at " + floor + ", the shaft ends at " + end);
        }
        assertEquals(EngineSpec.ALL.stream().filter(s -> s.family.drivesShaft()).count(), engines);
    }

    @Test
    void theModFileNamesALogoThatExists() {
        Matcher logo = Pattern.compile("logoFile = \"([^\"]+)\"").matcher(read(RES.resolve("META-INF/neoforge.mods.toml")));
        assertTrue(logo.find() && Files.isRegularFile(RES.resolve(logo.group(1))));
    }
}
