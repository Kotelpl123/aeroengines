package com.aeroengines.client;

import com.aeroengines.ClientConfig;
import com.aeroengines.ModRegistry;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.Incandescence;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Drawing helpers shared by the two engine renderers. */
final class EngineRendering {
    /** Render thread only. */
    private static final Map<ModelResourceLocation, EngineMesh> MESHES = new HashMap<>();

    private EngineRendering() {
    }

    /** The turn from north to the engine's facing. */
    static Quaternionf turnTo(Direction facing) {
        return switch (facing) {
            case NORTH -> new Quaternionf();
            case SOUTH -> Axis.YP.rotationDegrees(180);
            case EAST -> Axis.YP.rotationDegrees(-90);
            case WEST -> Axis.YP.rotationDegrees(90);
            case UP -> Axis.XP.rotationDegrees(90);
            case DOWN -> Axis.XP.rotationDegrees(-90);
        };
    }

    /** Draws a model that faces north in the given pose. */
    static void model(ModelResourceLocation location, BlockEntity of, PoseStack pose, MultiBufferSource buffers, int light) {
        mesh(location).draw(pose.last(), buffers.getBuffer(RenderType.cutout()), light, of.getLevel() == Minecraft.getInstance().level);
    }

    /** Draws a whole engine that faces north, with its rotor at rest: one that is not in a block. */
    static void engine(EngineSpec spec, PoseStack pose, MultiBufferSource buffers, int light) {
        BlockState north = ModRegistry.ENGINES.get(spec).get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH);
        VertexConsumer out = buffers.getBuffer(RenderType.cutout());
        mesh(BlockModelShaper.stateToModelLocation(north)).draw(pose.last(), out, light, true);
        ModelResourceLocation rotor = AeroEnginesClient.ROTORS.get(spec.id);
        if (rotor != null) {
            mesh(rotor).draw(pose.last(), out, light, true);
        }
    }

    static EngineMesh mesh(ModelResourceLocation location) {
        return MESHES.computeIfAbsent(location, l -> {
            BakedModel model = Minecraft.getInstance().getModelManager().getModel(l);
            return EngineMesh.of(model instanceof EngineModel engine ? engine.north()
                : model.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null));
        });
    }

    /** Faces that can get red-hot, and how hot each corner of them gets. */
    record Hot(EngineMesh mesh, float[] heat) {
        static Hot of(List<BakedQuad> quads, EngineMesh.Heat heat) {
            EngineMesh mesh = EngineMesh.of(quads.stream().filter(quad -> GLOWING.contains(quad.getSprite().contents().name().getPath())).toList());
            return new Hot(mesh, mesh.heat(heat));
        }

        void draw(PoseStack pose, MultiBufferSource buffers, int[] light) {
            mesh.glow(pose.last(), buffers.getBuffer(GlowRenderType.HOT), heat, light);
        }
    }

    /** The parts of an engine that its exhaust makes red-hot. */
    private static Hot hot(BlockState north, EngineSpec spec) {
        return HOT.computeIfAbsent(BlockModelShaper.stateToModelLocation(north), l -> {
            BakedModel model = Minecraft.getInstance().getModelManager().getModel(l);
            double rear = EngineGeometry.of(spec).rear();
            return Hot.of(model instanceof EngineModel engine ? engine.north() : List.of(), (x, y, z) -> along(spec, z, rear));
        });
    }

    /** How hot the outside of an engine gets there, between the air (0) and its exhaust (1). */
    private static double along(EngineSpec spec, double z, double rear) {
        return switch (spec.family) {
            // the casing round the turbine is cooled by the air that flows past the flame; the jet pipe behind it is not
            case JET, TURBOSHAFT -> 0.45 + 0.55 * Mth.clamp((z / rear - 0.30) / 0.42, 0, 1) - 0.08 * Mth.clamp((z / rear - 0.80) / 0.20, 0, 1);
            // hottest where it burns, less towards the open end
            case PULSEJET -> 0.72 + 0.28 * Mth.clamp(z / rear / 0.12, 0, 1) - 0.30 * Mth.clamp((z / rear - 0.45) / 0.55, 0, 1);
            case RAMJET -> 0.50 + 0.50 * Mth.clamp((z / rear - 0.20) / 0.35, 0, 1);
            default -> 1;
        };
    }

    private static final Set<String> GLOWING = Set.of("block/obj/exhaust", "block/obj/burnt", "block/obj/inconel", "block/obj/nozzle_leaf");
    /** Render thread only. */
    private static final Map<ModelResourceLocation, Hot> HOT = new HashMap<>();

    /** The turn of an engine that shakes on its mounts, round its shaft and a little to every side. The pose is that of a north-facing model. */
    static void shake(ClientEngine engine, PoseStack pose, float partialTick) {
        float much = engine.shaking(partialTick);
        if (much <= 0) {
            return;
        }
        double t = engine.shakeTime(partialTick);
        float rock = much * (float) (0.7 * Math.sin(t) + 0.45 * Math.sin(1.53 * t + 1) + 0.3 * Math.sin(2.71 * t + 2));
        pose.translate(0.010f * much * (float) Math.sin(1.53 * t), 0.012f * much * (float) Math.sin(0.93 * t + 0.6), 0.003f * much * (float) Math.sin(2.1 * t));
        pose.mulPose(Axis.ZP.rotationDegrees(1.1f * rock));
        pose.mulPose(Axis.XP.rotationDegrees(0.35f * much * (float) Math.sin(1.21 * t + 2)));
    }

    /** The engine's block model while it is not drawn with the world, and its glow. The pose is that of a north-facing model, with the middle of the block at 0. */
    static void body(BlockEntity be, EngineCore core, PoseStack pose, MultiBufferSource buffers, int light, boolean draw) {
        BlockState north = be.getBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH);
        pose.pushPose();
        pose.translate(-0.5f, -0.5f, -0.5f);
        if (draw) {
            model(BlockModelShaper.stateToModelLocation(north), be, pose, buffers, light);
        }
        int[] glow = glow(core.client().pipeHeat(), be.getLevel(), light);
        if (glow != null) {
            hot(north, core.spec).draw(pose, buffers, glow);
        }
        pose.popPose();
    }

    private static final int HEATS = 96;

    /** Light of metal between cold and that hot, in even steps; null if there is none to be seen. */
    @Nullable
    static int[] glow(double celsius, Level level, int light) {
        if (!ClientConfig.GLOW.get() || celsius <= Incandescence.FIRST) {
            return null;
        }
        // not Level.getSkyDarken(): a client works that out once, when it joins
        double sun = level instanceof ClientLevel client ? (client.getSkyDarken(1) - 0.2) / 0.8 : 1;
        double seen = Incandescence.seen(LightTexture.block(light) / 15.0, LightTexture.sky(light) / 15.0, sun);
        int[] all = new int[HEATS + 1];
        for (int i = 0; i <= HEATS; i++) {
            double t = COLD + (celsius - COLD) * i / HEATS, bright = seen * Incandescence.brightness(t);
            all[i] = bright < 0.01 ? 0 : argb(0.92 * bright, Incandescence.colour(t));
        }
        return all;
    }

    static final double COLD = 15;

    /** The models have been loaded again. */
    static void forget() {
        MESHES.clear();
        HOT.clear();
        EngineParts.forget();
        PipeRenderer.forget();
        LinkageRenderer.forget();
    }

    /**
     * A glowing tube along +Z (the exhaust direction of the north-facing model) round the origin, from one radius and
     * colour to another. Drawn from both sides, light adds up.
     */
    static void glow(PoseStack pose, VertexConsumer out, float r0, float z0, int argb0, float r1, float z1, int argb1) {
        Matrix4f m = pose.last().pose();
        int sides = 12;
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides, b = Math.PI * 2 * (i + 1) / sides;
            float ax = (float) Math.cos(a), ay = (float) Math.sin(a), bx = (float) Math.cos(b), by = (float) Math.sin(b);
            out.addVertex(m, ax * r0, ay * r0, z0).setColor(argb0);
            out.addVertex(m, bx * r0, by * r0, z0).setColor(argb0);
            out.addVertex(m, bx * r1, by * r1, z1).setColor(argb1);
            out.addVertex(m, ax * r1, ay * r1, z1).setColor(argb1);
            out.addVertex(m, ax * r1, ay * r1, z1).setColor(argb1);
            out.addVertex(m, bx * r1, by * r1, z1).setColor(argb1);
            out.addVertex(m, bx * r0, by * r0, z0).setColor(argb0);
            out.addVertex(m, ax * r0, ay * r0, z0).setColor(argb0);
        }
    }

    static int argb(double alpha, int rgb) {
        return (int) (Math.max(0, Math.min(1, alpha)) * 255) << 24 | rgb;
    }
}
