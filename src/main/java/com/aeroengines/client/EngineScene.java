package com.aeroengines.client;

import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.assembly.Fastener;
import com.aeroengines.item.PartItem;
import com.aeroengines.sim.PartMaterial;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;

/** The engine on an assembly table as it is now, drawn alike in the world and on the table's screen. */
final class EngineScene {
    /** How long a part takes to its place [ticks], and from how far it comes [blocks]. */
    private static final float ARRIVAL = 7, FROM = 0.45f;

    /** How tight the fasteners of the current step are. */
    interface Torque {
        float at(int place, int hole);
    }

    final AssemblyTableBlockEntity table;
    final EngineAssembly assembly;
    final EngineParts parts;
    private final Map<String, Integer> steps = new HashMap<>();

    private EngineScene(AssemblyTableBlockEntity table, EngineAssembly assembly, EngineParts parts) {
        this.table = table;
        this.assembly = assembly;
        this.parts = parts;
        List<EngineAssembly.Step> all = assembly.steps();
        for (int i = 0; i < all.size(); i++) {
            for (String part : all.get(i).parts()) {
                steps.put(part, i);
            }
        }
    }

    /** Null if there is no engine on the table, or one whose parts are not known. */
    @Nullable
    static EngineScene of(AssemblyTableBlockEntity table) {
        EngineAssembly assembly = table.assembly();
        EngineParts parts = assembly == null ? null : EngineParts.of(assembly);
        return parts == null ? null : new EngineScene(table, assembly, parts);
    }

    /** Parts that no step names come with the last one. */
    int step(EngineParts.Piece piece) {
        return steps.getOrDefault(piece.part(), assembly.steps().size() - 1);
    }

    int place(EngineParts.Piece piece) {
        return piece.place(assembly.steps().get(step(piece)).places());
    }

    boolean isIn(EngineParts.Piece piece) {
        int when = step(piece);
        return when < table.step() || when == table.step() && table.isPartIn(place(piece));
    }

    /** How far from this point towards the eye the outermost of the parts that are in is; negative infinity if none is there. */
    float surface(Vector3f point, Vector3f eye) {
        float best = Float.NEGATIVE_INFINITY;
        for (EngineParts.Piece piece : parts.pieces) {
            if (EngineMesh.meets(point, eye, piece.box()) && isIn(piece)) {
                best = Math.max(best, piece.mesh().pick(point, eye, piece.from(), piece.to()));
            }
        }
        return best;
    }

    /** Where the fasteners of the step being done go; null if that is not known, as for upgrades. */
    @Nullable
    EngineParts.Row row() {
        EngineAssembly.Step now = table.current();
        EngineParts.Row row = now == null || !table.isWorkedOn() ? null : parts.fasteners.get(now.parts().getFirst());
        if (row == null || row.at().length != now.places()) {
            return null;
        }
        for (float[] place : row.at()) {
            if (place.length != 6 * now.fasteners()) {
                return null;
            }
        }
        return row;
    }

    /** The box round everything that belongs to a place of the current step; null if the model has nothing for it. */
    float @Nullable [] box(int place) {
        float[] box = {9, 9, 9, -9, -9, -9};
        for (EngineParts.Piece piece : parts.pieces) {
            if (step(piece) == table.step() && place(piece) == place) {
                for (int k = 0; k < 3; k++) {
                    box[k] = Math.min(box[k], piece.box()[k]);
                    box[k + 3] = Math.max(box[k + 3], piece.box()[k + 3]);
                }
            }
        }
        return box[0] > box[3] ? null : box;
    }

    /** How the part of a place of the current step gets there; null if that is not known. */
    @Nullable
    EngineParts.Fit fit(int place) {
        return table.isWorkedOn() ? parts.fit(assembly, table.step(), place) : null;
    }

    // ------------------------------------------------------------------ drawing

    private float[] tint(EngineParts.Piece piece) {
        int when = step(piece), place = place(piece);
        if (when < table.step()) {
            return tint(when, table.material(when, place));
        }
        return tint(when, PartItem.material(table.partAt(place)));
    }

    private float[] tint(int step, PartMaterial made) {
        return assembly.steps().get(step).example().getItem() instanceof PartItem item && item.role != null ? MaterialLook.tint(made, item.role.standard) : MaterialLook.PLAIN;
    }

    /** Something at a place of the current step that is not where it belongs, but this far out of it. */
    record Moved(int place, float away) {
    }

    /**
     * All parts that are in.
     *
     * @param scale how big the engine is drawn, for how far away new parts come from; 0 if they do not come by themselves
     */
    void parts(PoseStack pose, VertexConsumer out, int light, boolean inWorld, double now, float scale, Torque torque, @Nullable Moved moved) {
        EngineAssembly.Step current = table.current();
        for (EngineParts.Piece piece : parts.pieces) {
            int when = step(piece), place = place(piece);
            if (when > table.step()) {
                continue;
            }
            int size = piece.to() - piece.from();
            float shown = when < table.step() ? 1 : piece.shown(current.places(), table.partAt(place).getCount(), current.each());
            if (shown <= 0) {
                continue;
            }
            EngineParts.Fit fit = when == table.step() ? fit(place) : null;
            float age = (float) (now - table.arrivedAt(when, place));
            float away = scale > 0 && age >= 0 && age < ARRIVAL ? FROM / scale * Mth.square(1 - age / ARRIVAL) : 0;
            float turned = 0;
            if (fit != null && moved != null && moved.place == place) {
                away = moved.away;
            }
            if (fit != null && current.fastener() == Fastener.THREAD && table.isPartIn(place)) {
                // it is a bolt itself
                float tight = torque.at(place, 0);
                away += 1.2f * fit.along() * Math.max(0, 1 - tight / Fastener.HAND);
                turned = turned(tight, Fastener.THREAD);
            }
            pose.pushPose();
            if (fit != null) {
                pose.translate(-fit.in().x * away, -fit.in().y * away, -fit.in().z * away);
            } else {
                pose.translate(piece.dx() * away, piece.dy() * away, 0);
            }
            if (turned != 0) {
                float[] box = piece.box();
                pose.rotateAround(new Quaternionf().rotationAxis(turned, fit.in()), (box[0] + box[3]) / 2, (box[1] + box[4]) / 2, (box[2] + box[5]) / 2);
            }
            if (shown < 1) {
                piece.mesh().draw(pose.last(), out, light, inWorld, parts.order(piece), 0, Math.round(shown * size), 255, tint(piece));
            } else {
                piece.mesh().draw(pose.last(), out, light, inWorld, piece.from(), piece.to(), 255, tint(piece));
            }
            pose.popPose();
        }
    }

    /**
     * The one of the things for a place that would come next, where it belongs.
     *
     * @param made what it is made of
     */
    void coming(PoseStack pose, VertexConsumer out, int light, int place, PartMaterial made, int alpha) {
        EngineAssembly.Step now = table.current();
        int count = table.partAt(place).getCount();
        for (EngineParts.Piece piece : parts.pieces) {
            if (step(piece) == table.step() && place(piece) == place) {
                int size = piece.to() - piece.from(), from = Math.round(piece.shown(now.places(), count, now.each()) * size), to = Math.round(piece.shown(now.places(), count + 1, now.each()) * size);
                piece.mesh().draw(pose.last(), out, light, false, parts.order(piece), from, to, alpha, tint(table.step(), made));
            }
        }
    }

    /** What the parts of places that are not done yet are still short of, faintly. */
    void ghosts(PoseStack pose, VertexConsumer out, int light, boolean inWorld, IntPredicate places, int alpha) {
        for (EngineParts.Piece piece : parts.pieces) {
            int place = place(piece);
            if (step(piece) == table.step() && !isIn(piece) && places.test(place)) {
                int size = piece.to() - piece.from(), from = Math.round(piece.shown(table.places(), table.partAt(place).getCount(), table.current().each()) * size);
                piece.mesh().draw(pose.last(), out, light, inWorld, parts.order(piece), from, size, alpha, MaterialLook.PLAIN);
            }
        }
    }

    /**
     * Gaskets and piston rings that wait for their parts.
     *
     * @param moved  something that is not in its place yet
     * @param isPart whether that is the part itself, which has its rings on it, or else the last thing that lies under it
     */
    void under(PoseStack pose, VertexConsumer out, int light, boolean inWorld, @Nullable Moved moved, boolean isPart) {
        EngineAssembly.Step now = table.current();
        for (int place = 0; now != null && table.isWorkedOn() && place < now.places(); place++) {
            int count = table.partAt(place).isEmpty() ? Math.min(table.done(place), now.before().size()) : 0;
            for (int i = 0; i < count; i++) {
                ItemStack what = EngineAssembly.Step.example(now.before().get(i));
                boolean goes = moved != null && moved.place == place && (isPart ? isRing(what) : i == count - 1);
                pose.pushPose();
                EngineParts.Fit fit = goes ? fit(place) : null;
                if (fit != null) {
                    pose.translate(-fit.in().x * moved.away, -fit.in().y * moved.away, -fit.in().z * moved.away);
                }
                under(pose, out, light, inWorld, place, what, 0, 0, RINGS);
                pose.popPose();
            }
        }
    }

    private static boolean isRing(ItemStack what) {
        return what.is(ModRegistry.PISTON_RING.get());
    }

    /** How many rings a piston has. */
    static final int RINGS = 3;

    /**
     * Something that goes in under a part.
     *
     * @param away  how far out it still is
     * @param turn  how far round a gasket still has to go [rad]
     * @param rings how many of them are on the piston; the next one is the one that is "away", if it is not 0
     */
    void under(PoseStack pose, VertexConsumer out, int light, boolean inWorld, int place, ItemStack what, float away, float turn, int rings) {
        EngineParts.Fit fit = fit(place);
        if (fit == null) {
            return;
        }
        if (isRing(what)) {
            for (int i = 0; i < Math.min(RINGS, rings + (away > 0 ? 1 : 0)); i++) {
                float r = 1.02f * Math.min(fit.ru(), fit.rv());
                flat(pose, out, light, inWorld, "hand_piston_ring", fit, (0.72f - 0.55f * (RINGS - 1 - i) / RINGS) * -fit.along() - (i == rings ? away : 0), i * 2.1f, r, r);
            }
        } else {
            flat(pose, out, light, inWorld, "hand_gasket", fit, fit.along() - away, turn, 0.94f * fit.ru(), 0.94f * fit.rv());
        }
    }

    private static void flat(PoseStack pose, VertexConsumer out, int light, boolean inWorld, String model, EngineParts.Fit fit, float in, float turn, float ru, float rv) {
        EngineMesh mesh = AeroEnginesClient.hand(model);
        Vector3f at = fit.at(in);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(fit.rotation());
        pose.scale(ru, rv, Math.min(ru, rv));
        pose.mulPose(Axis.ZP.rotation(turn));
        mesh.draw(pose.last(), out, light, inWorld, 0, mesh.quads(), 255, MaterialLook.PLAIN);
        pose.popPose();
    }

    /** All screws, bolts and nuts; those that are not tight stick out. */
    void fasteners(PoseStack pose, VertexConsumer out, int light, boolean inWorld, Torque torque) {
        for (int s = 0; s <= table.step() && s < assembly.steps().size(); s++) {
            EngineAssembly.Step step = assembly.steps().get(s);
            EngineParts.Row row = step.fastener().item() == null ? null : parts.fasteners.get(step.parts().getFirst());
            if (row == null) {
                continue;
            }
            EngineMesh mesh = EngineRendering.mesh(AeroEnginesClient.FASTENERS.get(step.fastener()));
            for (int place = 0; place < Math.min(step.places(), row.at().length); place++) {
                float[] at = row.at()[place];
                for (int hole = 0; hole < Math.min(step.fasteners(), at.length / 6); hole++) {
                    float tight = s < table.step() ? 1 : torque.at(place, hole);
                    if (tight >= 0) {
                        int i = hole * 6;
                        float high = row.size() * outside(tight, step.fastener());
                        pose.pushPose();
                        pose.translate(at[i] + at[i + 3] * high, at[i + 1] + at[i + 4] * high, at[i + 2] + at[i + 5] * high);
                        pose.mulPose(new Quaternionf().rotationTo(0, 0, 1, at[i + 3], at[i + 4], at[i + 5]).rotateZ(-turned(tight, step.fastener())));
                        pose.scale(row.size(), row.size(), row.size());
                        mesh.draw(pose.last(), out, light, inWorld, 0, mesh.quads(), 255, MaterialLook.PLAIN);
                        pose.popPose();
                    }
                }
            }
        }
    }

    /** How far the head of a fastener is from where it will be when it is tight [radii of the head]. */
    static float outside(float torque, Fastener kind) {
        return torque < Fastener.HAND ? 3.1f - 2.8f * torque / Fastener.HAND : 0.3f * Math.max(0, 1 - (torque - Fastener.HAND) / (kind.low - Fastener.HAND));
    }

    /** How far it has been turned to be that tight, clockwise [rad]. */
    static float turned(float torque, Fastener kind) {
        return Mth.TWO_PI * (Fastener.HAND_TURNS * Math.min(1, torque / Fastener.HAND) + kind.turns * Math.max(0, torque - Fastener.HAND) / (1 - Fastener.HAND));
    }
}
