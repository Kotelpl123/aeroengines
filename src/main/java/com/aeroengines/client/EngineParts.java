package com.aeroengines.client;

import com.aeroengines.AeroEngines;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.block.EngineBlock;
import com.aeroengines.gearbox.GearboxBlock;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Which faces of an engine's models are which part of it, so that the assembly table can show what has been put in. The
 * lists come from {@code assets/aeroengines/engine_parts}, which tools/ModelGen writes together with the models.
 */
final class EngineParts {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Map<String, EngineParts> LOADED = new HashMap<>();

    /**
     * One part, or one of several alike.
     *
     * @param unit  which of them, from 0
     * @param units how many there are
     * @param box   x0, y0, z0, x1, y1, z1
     * @param dx,dy which way it comes onto the engine: from the side it is on, seen from the shaft
     */
    record Piece(EngineMesh mesh, int from, int to, String part, int unit, int units, float[] box, float dx, float dy) {
        /** Which place of its step it belongs to: the same as in tools/Fasteners. */
        int place(int places) {
            return unit * places / units;
        }

        /**
         * How much of it is there when so many of the things that go into its place are in: either each of them is one of
         * the units there, or together they make up all of it.
         */
        float shown(int places, int count, int each) {
            int first = unit, last = unit;
            while (first > 0 && (first - 1) * places / units == place(places)) {
                first--;
            }
            while (last < units - 1 && (last + 1) * places / units == place(places)) {
                last++;
            }
            return Math.clamp((float) count / each * (last - first + 1) - (unit - first), 0, 1);
        }
    }

    /**
     * How the part of a place gets there, and how large it is, seen from where it goes in.
     *
     * @param in    which way it is pushed
     * @param u,v   across that; u, v and the way out are a right-handed set
     * @param along half its size in the direction "in", and
     * @param ru,rv in the other two
     */
    record Fit(Vector3f centre, Vector3f in, Vector3f u, Vector3f v, float along, float ru, float rv) {
        /** On the way in, this far from the middle of the part. */
        Vector3f at(float by) {
            return new Vector3f(in).mul(by).add(centre);
        }

        /** Turns the Z axis to point out, X to u and Y to v. */
        Quaternionf rotation() {
            return new Quaternionf().setFromUnnormalized(new Matrix3f(u, v, new Vector3f(in).negate()));
        }
    }

    /**
     * Where the screws or bolts of a step go.
     *
     * @param size radius of the head
     * @param at   for each place, six numbers for each fastener: its position and which way it sticks out
     */
    record Row(float size, float[][] at) {
    }

    final List<Piece> pieces = new ArrayList<>();
    /** By the first part of the step. */
    final Map<String, Row> fasteners = new HashMap<>();
    private final Map<Integer, Fit> fits = new HashMap<>();
    private final Map<Piece, int[]> orders = new IdentityHashMap<>();
    /** x0, y0, z0, x1, y1, z1 of the whole engine, facing north. */
    final float[] box = {9, 9, 9, -9, -9, -9};

    private EngineParts() {
    }

    /** For engines whose models are not the game's own. */
    static void know(String id, EngineParts parts) {
        LOADED.put(id, parts);
    }

    static void forget() {
        LOADED.clear();
    }

    /** Null if this is not one of the mod's engines. */
    @Nullable
    static EngineParts of(EngineAssembly assembly) {
        ResourceLocation item = assembly.result().getItemHolder().unwrapKey().orElseThrow().location();
        if (!item.getNamespace().equals(AeroEngines.MODID)) {
            return null;
        }
        return LOADED.computeIfAbsent(item.getPath(), id -> {
            Block block = BuiltInRegistries.BLOCK.get(item);
            return block instanceof EngineBlock || block instanceof GearboxBlock ? load(id, block.defaultBlockState()) : null;
        });
    }

    private static EngineParts load(String id, BlockState state) {
        JsonObject lists = new JsonObject();
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(AeroEngines.id("engine_parts/" + id + ".json"))) {
            lists = GsonHelper.parse(reader);
        } catch (Exception e) {
            LOG.error("No list of the parts of {}", id, e);
        }
        ModelResourceLocation body = BlockModelShaper.stateToModelLocation(state);
        return load(id, lists, name -> {
            ModelResourceLocation location = switch (name) {
                case "rotor" -> AeroEnginesClient.ROTORS.get(id);
                case "inside" -> AeroEnginesClient.INSIDES.get(id);
                default -> body;
            };
            return location == null ? null : EngineRendering.mesh(location);
        });
    }

    /**
     * @param lists  what is in engine_parts for this engine
     * @param models its models: body, rotor and inside; null for those that it has not got
     */
    static EngineParts load(String id, JsonObject lists, Function<String, EngineMesh> models) {
        EngineParts parts = new EngineParts();
        for (String name : new String[]{"body", "rotor", "inside"}) {
            parts.add(id, models.apply(name), lists, name);
        }
        parts.count();
        GsonHelper.getAsJsonObject(lists, "fasteners", new JsonObject()).asMap().forEach((part, row) -> parts.fasteners.put(part, row(row.getAsJsonObject())));
        return parts;
    }

    /** The faces of a piece in the order in which it is put together from several things. */
    int[] order(Piece piece) {
        return orders.computeIfAbsent(piece, p -> p.mesh.sorted(p.from, p.to, p.box[0] < 0.5f && p.box[3] > 0.5f && p.box[1] < 0.5f && p.box[4] > 0.5f));
    }

    /** Null if the model has nothing for this place. */
    @Nullable
    Fit fit(EngineAssembly assembly, int step, int place) {
        return fits.computeIfAbsent(step << 10 | place, k -> {
            EngineAssembly.Step now = assembly.steps().get(step);
            List<Piece> here = pieces.stream().filter(p -> now.parts().contains(p.part) && p.place(now.places()) == place).toList();
            if (here.isEmpty()) {
                return null;
            }
            float[] own = {9, 9, 9, -9, -9, -9};
            here.forEach(p -> join(own, p.box));
            float x = (own[0] + own[3]) / 2 - 0.5f, y = (own[1] + own[4]) / 2 - 0.5f, r = (float) Math.sqrt(x * x + y * y);
            Vector3f in;
            if (step == 0) {
                in = new Vector3f(0, -1, 0); // onto the empty table
            } else if (r > 0.06f) {
                in = new Vector3f(-x / r, -y / r, 0);
            } else {
                // along the shaft, from the end that it is nearer to
                float[] before = {9, 9, 9, -9, -9, -9};
                for (int i = 0; i < step; i++) {
                    List<String> names = assembly.steps().get(i).parts();
                    pieces.stream().filter(p -> names.contains(p.part)).forEach(p -> join(before, p.box));
                }
                in = new Vector3f(0, 0, own[2] + own[5] <= before[2] + before[5] ? 1 : -1);
            }
            Vector3f out = new Vector3f(in).negate(), u = Math.abs(out.z) < 0.9f ? new Vector3f(0, 0, 1).cross(out).normalize() : new Vector3f(1, 0, 0), v = new Vector3f(out).cross(u);
            float[][] range = {{9, -9}, {9, -9}, {9, -9}};
            for (Piece p : here) {
                p.mesh.reach(p.from, p.to, u, range[0]);
                p.mesh.reach(p.from, p.to, v, range[1]);
                p.mesh.reach(p.from, p.to, in, range[2]);
            }
            Vector3f centre = new Vector3f(u).mul((range[0][0] + range[0][1]) / 2).add(new Vector3f(v).mul((range[1][0] + range[1][1]) / 2)).add(new Vector3f(in).mul((range[2][0] + range[2][1]) / 2));
            return new Fit(centre, in, u, v, (range[2][1] - range[2][0]) / 2, (range[0][1] - range[0][0]) / 2, (range[1][1] - range[1][0]) / 2);
        });
    }

    private static void join(float[] box, float[] with) {
        for (int k = 0; k < 3; k++) {
            box[k] = Math.min(box[k], with[k]);
            box[k + 3] = Math.max(box[k + 3], with[k + 3]);
        }
    }

    private static Row row(JsonObject row) {
        List<float[]> places = new ArrayList<>();
        for (JsonElement place : GsonHelper.getAsJsonArray(row, "at")) {
            float[] at = new float[place.getAsJsonArray().size()];
            for (int i = 0; i < at.length; i++) {
                at[i] = place.getAsJsonArray().get(i).getAsFloat();
            }
            places.add(at);
        }
        return new Row(GsonHelper.getAsFloat(row, "size"), places.toArray(float[][]::new));
    }

    private void add(String id, @Nullable EngineMesh mesh, JsonObject lists, String name) {
        if (mesh == null) {
            return;
        }
        if (!name.equals("inside")) {
            mesh.bounds(0, mesh.quads(), box);
        }
        int at = 0;
        List<Piece> found = new ArrayList<>();
        for (JsonElement entry : GsonHelper.getAsJsonArray(lists, name, new com.google.gson.JsonArray())) {
            String[] words = entry.getAsString().split(" "); // "cylinder#3 1296"
            int faces = Integer.parseInt(words[1]), hash = words[0].indexOf('#');
            float[] b = {9, 9, 9, -9, -9, -9};
            mesh.bounds(at, Math.min(at + faces, mesh.quads()), b);
            float x = (b[0] + b[3]) / 2 - 0.5f, y = (b[1] + b[4]) / 2 - 0.5f, r = (float) Math.sqrt(x * x + y * y);
            boolean aside = r > 0.06f;
            found.add(new Piece(mesh, at, at + faces, hash < 0 ? words[0] : words[0].substring(0, hash), hash < 0 ? 0 : Integer.parseInt(words[0].substring(hash + 1)),
                1, b, aside ? x / r : 0, aside ? y / r : 1));
            at += faces;
        }
        if (at != mesh.quads()) {
            // models from another resource pack: they cannot be taken apart, so they come with the last step
            LOG.warn("The {} of {} has {} faces, its list of parts {}", name, id, mesh.quads(), at);
            found = List.of(new Piece(mesh, 0, mesh.quads(), "", 0, 1, box.clone(), 0, 1));
        }
        pieces.addAll(found);
    }

    /** Numbers may have gaps, and the same part may be in two models: counts how many there really are. */
    private void count() {
        Map<String, TreeSet<Integer>> numbers = new HashMap<>();
        pieces.forEach(p -> numbers.computeIfAbsent(p.part, k -> new TreeSet<>()).add(p.unit));
        pieces.replaceAll(p -> {
            TreeSet<Integer> all = numbers.get(p.part);
            return new Piece(p.mesh, p.from, p.to, p.part, all.headSet(p.unit).size(), all.size(), p.box, p.dx, p.dy);
        });
    }
}
