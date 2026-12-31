package com.aeroengines.client;

import com.aeroengines.AeroEngines;
import com.aeroengines.gearbox.GearLeverBlockEntity;
import com.aeroengines.gearbox.Laying;
import com.aeroengines.gearbox.LinkageEnds;
import com.aeroengines.sim.Linkage;
import com.aeroengines.sim.LinkageRoute;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The rod or cable between a gear lever and its gearbox, with what holds it at both ends and on the way. */
final class LinkageRenderer {
    private static final int SIDES = 8;
    /** Pieces of the line that are drawn with the same light. */
    private static final int TOGETHER = 6;
    /** How far the arm on the gearbox swings with the stick [degrees]. */
    private static final float SWING = 20;

    /** @param middle where its light is taken from */
    private record Piece(EngineMesh mesh, Vec3 middle) {
    }

    private record Drawn(LinkageRoute route, LinkageEnds.End lever, LinkageEnds.End gearbox, List<Piece> pieces) {
    }

    /** Render thread only. */
    private static final Map<GearLeverBlockEntity, Drawn> DRAWN = new WeakHashMap<>();

    private LinkageRenderer() {
    }

    static void forget() {
        DRAWN.clear();
    }

    /** @param arm how far the arm on the gearbox is pushed, -1 to 1 */
    static void draw(GearLeverBlockEntity be, float arm, PoseStack pose, MultiBufferSource buffers) {
        LinkageRoute route = be.route();
        if (route == null) {
            DRAWN.remove(be);
            return;
        }
        Drawn drawn = DRAWN.get(be);
        if (drawn == null || drawn.route != route) {
            drawn = new Drawn(route, be.leverEnd(), be.gearboxEnd(), route.kind == Linkage.CABLE ? tube(route.line, route.kind) : List.of());
            DRAWN.put(be, drawn);
        }
        Level level = be.getLevel();
        BlockPos pos = be.getBlockPos();
        VertexConsumer out = buffers.getBuffer(RenderType.cutout());
        for (Piece piece : drawn.pieces) {
            piece.mesh.draw(pose.last(), out, light(level, pos, piece.middle), true);
        }
        fitting(route.kind == Linkage.ROD ? "linkage_socket" : "linkage_gland", drawn.lever.foot(), drawn.lever.frame(), pose, out, light(level, pos, drawn.lever.at()));
        // the shaft of the selector with its arm
        LinkageEnds.End end = drawn.gearbox;
        int light = light(level, pos, end.at());
        fitting("linkage_shaft", end.foot(), end.frame(), pose, out, light);
        float angle = SWING * Mth.clamp(arm, -1.1f, 1.1f);
        fitting("linkage_arm", end.foot(), new Quaternionf(end.frame()).rotateZ((float) Math.toRadians(-angle)), pose, out, light);
        float moved = LinkageEnds.PIN * Mth.sin((float) Math.toRadians(angle));
        Vector3f pin = end.frame().transform(new Vector3f(moved, LinkageEnds.PIN * Mth.cos((float) Math.toRadians(angle)), LinkageEnds.ABOVE));
        Vec3 at = end.foot().add(pin.x, pin.y, pin.z);
        if (route.kind == Linkage.CABLE) {
            fitting("linkage_bracket", end.foot(), end.frame(), pose, out, light);
            straight(at, new Quaternionf(end.frame()).rotateY(Mth.HALF_PI), LinkageEnds.BRACKET - 0.010f - moved, 0.0030f, pose, out, light, light);
            for (int i = 0; i < be.clips().size(); i++) {
                Laying.Clip clip = be.clips().get(i);
                double[] along = route.along.get(i);
                Vector3f z = clip.face().step(), x = new Vector3f((float) along[0], (float) along[1], (float) along[2]), y = new Vector3f(z).cross(x);
                Vec3 off = clip.at().add(0.1 * z.x, 0.1 * z.y, 0.1 * z.z);
                fitting("linkage_clip", clip.at(), new Quaternionf().setFromNormalized(new Matrix3f(x, y, z)), pose, out, light(level, pos, off));
            }
        } else {
            Vec3 from = drawn.lever.foot(), way = from.subtract(at);
            Quaternionf along = new Quaternionf().rotationTo(new Vector3f(0, 0, 1), way.toVector3f().normalize());
            float length = (float) way.length();
            straight(at, along, length, (float) route.kind.radius, pose, out, light, light(level, pos, drawn.lever.at()));
            fitting("linkage_joint", at, along, pose, out, light);
        }
    }

    private static int light(Level level, BlockPos pos, Vec3 at) {
        return LevelRenderer.getLightColor(level, BlockPos.containing(at.x + pos.getX(), at.y + pos.getY(), at.z + pos.getZ()));
    }

    private static void fitting(String model, Vec3 at, Quaternionf turn, PoseStack pose, VertexConsumer out, int light) {
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(turn);
        AeroEnginesClient.workshop(model).draw(pose.last(), out, light, true);
        pose.popPose();
    }

    /** A smooth steel rod along +Z, in pieces of half a metre or less. */
    private static void straight(Vec3 at, Quaternionf turn, float length, float radius, PoseStack pose, VertexConsumer out, int light, int lightAtEnd) {
        int n = Math.max(1, Mth.ceil(length / 0.5f));
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(turn);
        pose.scale(radius, radius, length / n);
        for (int i = 0; i < n; i++) {
            ROD.get().draw(pose.last(), out, 2 * i < n ? light : lightAtEnd, true);
            pose.translate(0, 0, 1);
        }
        pose.popPose();
    }

    /** A metre of a rod whose radius is a metre, too. */
    private static final java.util.function.Supplier<EngineMesh> ROD = new java.util.function.Supplier<>() {
        private EngineMesh mesh;
        private TextureAtlasSprite of;

        @Override
        public EngineMesh get() {
            TextureAtlasSprite sprite = sprite("steel_light");
            if (mesh == null || of != sprite) {
                of = sprite;
                mesh = mesh(List.of(new Vector3f(), new Vector3f(0, 0, 1)), 0, 1, 1, sprite, 0xFFD2D2D2, frames(List.of(new Vector3f(), new Vector3f(0, 0, 1))));
            }
            return mesh;
        }
    };

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(AeroEngines.id("block/obj/" + name));
    }

    // ------------------------------------------------------------------ a tube along a line

    private static List<Piece> tube(List<double[]> line, Linkage kind) {
        List<Vector3f> points = line.stream().map(p -> new Vector3f((float) p[0], (float) p[1], (float) p[2])).toList();
        List<Vector3f[]> frames = frames(points);
        TextureAtlasSprite sprite = sprite("rubber");
        List<Piece> pieces = new ArrayList<>();
        for (int from = 0; from < points.size() - 1; from += TOGETHER) {
            int to = Math.min(points.size() - 1, from + TOGETHER);
            Vector3f middle = points.get((from + to) / 2);
            pieces.add(new Piece(mesh(points, from, to, (float) kind.radius, sprite, 0xFFFFFFFF, frames), new Vec3(middle.x, middle.y, middle.z)));
        }
        return pieces;
    }

    /** All of a line in one piece, for whoever is still laying it. */
    static EngineMesh whole(List<Vector3f> points, float radius) {
        return mesh(points, 0, points.size() - 1, radius, sprite("steel_light"), 0xFFFFFFFF, frames(points));
    }

    /** Two directions across the line at each of its points, which turn no more than the line does. */
    private static List<Vector3f[]> frames(List<Vector3f> points) {
        List<Vector3f[]> frames = new ArrayList<>();
        Vector3f across = null;
        for (int i = 0; i < points.size(); i++) {
            Vector3f way = new Vector3f(points.get(Math.min(i + 1, points.size() - 1))).sub(points.get(Math.max(0, i - 1)));
            if (way.lengthSquared() < 1e-12f) {
                way.set(0, 0, 1);
            }
            way.normalize();
            if (across == null) {
                across = Math.abs(way.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
            }
            Vector3f a = new Vector3f(across).fma(-across.dot(way), way);
            if (a.lengthSquared() < 1e-6f) {
                a.set(way.z, way.x, way.y).fma(-new Vector3f(way.z, way.x, way.y).dot(way), way);
            }
            a.normalize();
            across = a;
            frames.add(new Vector3f[]{a, new Vector3f(way).cross(a)});
        }
        return frames;
    }

    private static EngineMesh mesh(List<Vector3f> points, int from, int to, float radius, TextureAtlasSprite sprite, int colour, List<Vector3f[]> frames) {
        float[] corners = new float[(to - from) * SIDES * 4 * 8];
        int[] colours = new int[corners.length / 8];
        java.util.Arrays.fill(colours, colour);
        int at = 0;
        for (int i = from; i < to; i++) {
            float v0 = i % 4 / 4f, v1 = v0 + 0.25f;
            for (int k = 0; k < SIDES; k++) {
                // seen from outside, anticlockwise
                int[][] order = {{i, k}, {i, k + 1}, {i + 1, k + 1}, {i + 1, k}};
                for (int[] c : order) {
                    float a = Mth.TWO_PI * c[1] / SIDES;
                    Vector3f[] frame = frames.get(c[0]);
                    Vector3f n = new Vector3f(frame[0]).mul(Mth.cos(a)).fma(Mth.sin(a), frame[1]), p = new Vector3f(points.get(c[0])).fma(radius, n);
                    corners[at++] = p.x;
                    corners[at++] = p.y;
                    corners[at++] = p.z;
                    corners[at++] = n.x;
                    corners[at++] = n.y;
                    corners[at++] = n.z;
                    corners[at++] = sprite.getU(0.1f + 0.8f * c[1] / SIDES);
                    corners[at++] = sprite.getV(c[0] == i ? v0 : v1);
                }
            }
        }
        return new EngineMesh(corners, colours);
    }

    /** All that is drawn, in the frame of the level. */
    static AABB bounds(GearLeverBlockEntity be) {
        AABB box = new AABB(be.getBlockPos()).inflate(0.5);
        LinkageRoute route = be.route();
        if (route != null) {
            BlockPos pos = be.getBlockPos();
            for (double[] p : route.line) {
                box = box.minmax(new AABB(pos.getX() + p[0] - 0.2, pos.getY() + p[1] - 0.2, pos.getZ() + p[2] - 0.2, pos.getX() + p[0] + 0.2, pos.getY() + p[1] + 0.2, pos.getZ() + p[2] + 0.2));
            }
        }
        return box;
    }
}
