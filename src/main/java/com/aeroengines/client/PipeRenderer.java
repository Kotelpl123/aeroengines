package com.aeroengines.client;

import com.aeroengines.AeroEngines;
import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineGeometry;
import com.aeroengines.exhaust.ExhaustLine;
import com.aeroengines.exhaust.ExhaustPart;
import com.aeroengines.exhaust.ExhaustPorts;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.HeaderShape;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The pipes from an engine's own exhaust stubs to the exhaust line that is joined to it. */
final class PipeRenderer {
    private record Key(EngineSpec spec, List<ExhaustPorts.Port> ports) {
    }

    /** Render thread only. */
    private static final Map<Key, EngineMesh> MESHES = new HashMap<>();

    private PipeRenderer() {
    }

    static void forget() {
        MESHES.clear();
        PIPES.clear();
        HEAT.clear();
    }

    /** @param pose the engine's block, not turned */
    static void draw(EngineCore core, Direction facing, PoseStack pose, MultiBufferSource buffers, int light, boolean inWorld) {
        if (!core.line.isConnected()) {
            return;
        }
        EngineMesh mesh = MESHES.computeIfAbsent(new Key(core.spec, core.line.ports), PipeRenderer::make);
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.mulPose(EngineRendering.turnTo(facing));
        pose.translate(-0.5f, -0.5f, -0.5f);
        mesh.draw(pose.last(), buffers.getBuffer(RenderType.cutout()), light, inWorld);
        int[] glow = EngineRendering.glow(core.client().pipeHeat(), Minecraft.getInstance().level, light);
        if (glow != null) {
            mesh.glow(pose.last(), buffers.getBuffer(GlowRenderType.HOT), HEAT.computeIfAbsent(mesh, m -> m.heat((x, y, z) -> FIRST)), glow);
        }
        pose.popPose();
        if (glow != null) {
            pipes(core, pose, buffers, glow);
        }
    }

    /** The pipes behind it glow too, less and less the farther the gas has come. */
    private static void pipes(EngineCore core, PoseStack pose, MultiBufferSource buffers, int[] glow) {
        Level level = Minecraft.getInstance().level;
        BlockPos engine = core.pos();
        for (ExhaustLine.Step step : core.line.steps) {
            if (glow[(int) (heat(step.behind()) * (glow.length - 1))] == 0) {
                continue;
            }
            BlockState state = level.getBlockState(step.at());
            if (!(state.getBlock() instanceof ExhaustPart)) {
                continue;
            }
            pose.pushPose();
            pose.translate(step.at().getX() - engine.getX(), step.at().getY() - engine.getY(), step.at().getZ() - engine.getZ());
            PIPES.computeIfAbsent(new Pipe(state, step.back(), step.behind()), PipeRenderer::pipe).draw(pose, buffers, glow);
            pose.popPose();
        }
    }

    private record Pipe(BlockState state, Direction back, int behind) {
    }

    /** Render thread only. */
    private static final Map<Pipe, EngineRendering.Hot> PIPES = new HashMap<>();
    private static final Map<EngineMesh, float[]> HEAT = new HashMap<>();
    private static final double FIRST = 0.94;

    /** How hot a pipe is after so many metres, between the air (0) and the gas in the engine (1). */
    private static double heat(double metres) {
        return FIRST * Math.exp(-metres / 7);
    }

    private static EngineRendering.Hot pipe(Pipe pipe) {
        List<BakedQuad> quads = Minecraft.getInstance().getBlockRenderer().getBlockModel(pipe.state).getQuads(pipe.state, null, RandomSource.create(0), ModelData.EMPTY, null);
        List<Direction> out = Arrays.stream(Direction.values()).filter(d -> d != pipe.back && ExhaustPart.opensTo(pipe.state, d)).toList();
        return EngineRendering.Hot.of(quads, (x, y, z) -> {
            // from the side the gas comes in on, 0, to the sides it leaves on, 1
            double in = -way(pipe.back, x, y, z), on = out.stream().mapToDouble(d -> way(d, x, y, z)).max().orElse(-0.5);
            return heat(pipe.behind + (on > -in ? 0.5 + Math.max(0, on) : 0.5 + Math.min(0, in)));
        });
    }

    private static double way(Direction d, float x, float y, float z) {
        return (x - 0.5) * d.getStepX() + (y - 0.5) * d.getStepY() + (z - 0.5) * d.getStepZ();
    }

    private static EngineMesh make(Key key) {
        EngineGeometry size = EngineGeometry.of(key.spec);
        List<int[]> sides = new ArrayList<>();
        for (ExhaustPorts.Port port : key.ports) {
            sides.add(new int[]{side(port.side()), port.distance()});
        }
        HeaderShape.Faces faces = HeaderShape.of(key.spec, size.halfWidth(), size.halfHeight(), sides);
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(AeroEngines.id("block/obj/exhaust"));
        float[] corners = faces.corners().clone();
        int[] colours = new int[corners.length / HeaderShape.STRIDE];
        for (int i = 0; i < colours.length; i++) {
            int c = i * HeaderShape.STRIDE;
            corners[c + 6] = sprite.getU(corners[c + 6]);
            corners[c + 7] = sprite.getV(corners[c + 7]);
            int grey = Math.min(255, Math.round(178 * faces.shades()[i / 4]));
            colours[i] = 0xFF000000 | grey << 16 | grey << 8 | grey;
        }
        return new EngineMesh(corners, colours);
    }

    private static int side(Direction side) {
        return switch (side) {
            case EAST -> HeaderShape.RIGHT;
            case WEST -> HeaderShape.LEFT;
            case UP -> HeaderShape.UP;
            case DOWN -> HeaderShape.DOWN;
            case SOUTH, NORTH -> HeaderShape.BACK;
        };
    }
}
