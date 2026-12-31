package com.aeroengines.client;

import com.aeroengines.exhaust.ExhaustTubeBlock;
import com.aeroengines.exhaust.ExhaustTubeBlock.Arm;
import com.aeroengines.sim.PipeShape;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pieces of an exhaust line, shaded corner by corner like the engines, so that what is round looks round. A pipe is put
 * together here from its bent and straight pieces. A blockstate file could do that too, but the game would keep a copy of
 * all its conditions for each of the 1458 states.
 */
final class ExhaustModel extends BakedModelWrapper<BakedModel> {
    /** What pipes are made of; null for everything else, which is one model as it is. */
    @Nullable
    private final Map<PipeShape.Kind, BakedModel> pieces;
    /** The faces that have been asked for, by the arms of the pipe; chunks are built on several threads. */
    private final Map<Integer, List<BakedQuad>> made = new ConcurrentHashMap<>();

    ExhaustModel(BakedModel model, @Nullable Map<PipeShape.Kind, BakedModel> pieces) {
        super(model);
        this.pieces = pieces;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return EngineModel.shadedBySable(pos) ? data.derive().with(EngineModel.SHADED_BY_SABLE, true).build() : data;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType type) {
        if (side != null) {
            return List.of(); // nothing in these models is hidden by a neighbour
        }
        boolean shade = !Boolean.TRUE.equals(data.get(EngineModel.SHADED_BY_SABLE)), engine = false;
        int pipes = 0;
        if (pieces != null && state != null) {
            for (Direction d : Direction.values()) {
                Arm arm = ExhaustTubeBlock.arm(state, d);
                pipes |= arm == Arm.PIPE ? 1 << d.get3DDataValue() : 0;
                engine |= arm == Arm.ENGINE;
            }
        } else {
            pipes = 1 << PipeShape.UP | 1 << PipeShape.DOWN;
        }
        boolean toEngine = engine;
        int arms = pipes;
        return made.computeIfAbsent(arms | (engine ? 64 : 0) | (shade ? 128 : 0), key -> make(arms, toEngine, shade));
    }

    private List<BakedQuad> make(int pipes, boolean engine, boolean shade) {
        if (pieces == null) {
            return EngineModel.turned(faces(originalModel), new Matrix4f(), shade);
        }
        List<BakedQuad> all = new ArrayList<>();
        for (PipeShape.Piece piece : PipeShape.of(pipes, engine)) {
            Quaternionf turn = new Quaternionf().rotateYXZ((float) Math.toRadians(-piece.y()), (float) Math.toRadians(-piece.x()), 0);
            all.addAll(EngineModel.turned(faces(pieces.get(piece.kind())), new Matrix4f().rotation(turn), shade));
        }
        return all;
    }

    private static List<BakedQuad> faces(BakedModel model) {
        return model.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null);
    }
}
