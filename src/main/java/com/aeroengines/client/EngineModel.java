package com.aeroengines.client;

import com.aeroengines.block.EngineHost;
import com.aeroengines.gearbox.GearboxBlock;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.render.dynamic_shade.SableDynamicDirectionalShading;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The block model of an engine or a gearbox. It is kept in memory once, facing north, and turned when the game asks for it: these
 * models have up to 20 000 faces, and six copies of each would take a lot of memory.
 * <p>
 * It is also shaded here, corner by corner. The game shades a face by the side it looks to most, which leaves a hard
 * edge along everything round.
 */
final class EngineModel extends BakedModelWrapper<BakedModel> {
    /** Set on Sable's craft, whose shader does the same shading itself, and keeps it right while the craft turns. */
    static final ModelProperty<Boolean> SHADED_BY_SABLE = new ModelProperty<>();
    /** Set while the block entity renderer draws the engine, because it shakes. */
    static final ModelProperty<Boolean> LOOSE = new ModelProperty<>();
    /** Ints per corner in {@link BakedQuad#getVertices()}: position (3), colour, texture (2), light, normal. */
    static final int STRIDE = 8, COLOUR = 3, U = 4, V = 5, NORMAL = 7;

    EngineModel(BakedModel north) {
        super(north);
    }

    /** The faces as they were loaded: facing north, not shaded. */
    List<BakedQuad> north() {
        return originalModel.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        if (level.getBlockEntity(pos) instanceof EngineHost host && host.core().loose) {
            return data.derive().with(LOOSE, true).build();
        }
        return shadedBySable(pos) ? data.derive().with(SHADED_BY_SABLE, true).build() : data;
    }

    static boolean shadedBySable(BlockPos pos) {
        Level level = Minecraft.getInstance().level;
        if (level == null || !SableDynamicDirectionalShading.isEnabled()) {
            return false;
        }
        SubLevelContainer craft = SubLevelContainer.getContainer(level);
        return craft != null && craft.inBounds(pos);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType type) {
        if (side != null || Boolean.TRUE.equals(data.get(LOOSE))) {
            return List.of(); // nothing in these models is hidden by a neighbour
        }
        Quaternionf turn = turn(state);
        boolean shade = !Boolean.TRUE.equals(data.get(SHADED_BY_SABLE));
        List<BakedQuad> quads = originalModel.getQuads(state, null, random, data, type);
        if (!shade && turn.equals(new Quaternionf(), 1e-3f)) {
            return quads;
        }
        return turned(quads, new Matrix4f().rotation(turn), shade);
    }

    /** From facing north to how it stands. */
    private static Quaternionf turn(@Nullable BlockState state) {
        return state == null || !state.hasProperty(BlockStateProperties.FACING) ? new Quaternionf()
            : state.getBlock() instanceof GearboxBlock ? GearboxBlock.turnOf(state) : EngineRendering.turnTo(state.getValue(BlockStateProperties.FACING));
    }

    /** Turns faces round the middle of the block, and shades them. */
    static List<BakedQuad> turned(List<BakedQuad> quads, Matrix4f turn, boolean shade) {
        List<BakedQuad> out = new ArrayList<>(quads.size());
        Vector3f v = new Vector3f();
        for (BakedQuad quad : quads) {
            int[] corners = quad.getVertices().clone();
            for (int i = 0; i + STRIDE <= corners.length; i += STRIDE) {
                v.set(Float.intBitsToFloat(corners[i]) - 0.5f, Float.intBitsToFloat(corners[i + 1]) - 0.5f, Float.intBitsToFloat(corners[i + 2]) - 0.5f);
                turn.transformPosition(v);
                corners[i] = Float.floatToRawIntBits(v.x + 0.5f);
                corners[i + 1] = Float.floatToRawIntBits(v.y + 0.5f);
                corners[i + 2] = Float.floatToRawIntBits(v.z + 0.5f);
                normal(corners[i + NORMAL], quad.getDirection(), v);
                turn.transformDirection(v).normalize();
                corners[i + NORMAL] = pack(v);
                corners[i + COLOUR] = darken(corners[i + COLOUR], shade ? brightness(v.x, v.y, v.z) : Math.min(1, gloss(v.x, v.y, v.z)));
            }
            out.add(new BakedQuad(corners, quad.getTintIndex(), Direction.rotate(turn, quad.getDirection()), quad.getSprite(),
                !shade && quad.isShade(), quad.hasAmbientOcclusion()));
        }
        return out;
    }

    /** How bright a face is that looks this way: as the game has it, 1 up, 0.8 north and south, 0.6 east and west, 0.5 down, with a gloss on it. */
    static float brightness(float x, float y, float z) {
        return Math.min(1, (x * x * 0.6f + y * y * (3 + y) / 4 + z * z * 0.8f) * gloss(x, y, z));
    }

    /**
     * What makes round metal look like metal: a bright line along the top of what lies, and one down either side of what
     * stands, as if the sky were reflected in it. Flat faces along the axes are left nearly as they are. Same as in tools/Kit.
     */
    static float gloss(float x, float y, float z) {
        float off = (y - 0.76f) / 0.30f, top = Math.max(0, 1 - off * off), across = 1 - y * y, side = 0;
        if (across > 0.01f) {
            float s = (x + z) * (x + z) / (2 * across), s4 = s * s * s * s;
            side = across * across * s4 * s4 * s4;
        }
        float low = Math.max(0, 1 - (y + 0.25f) * (y + 0.25f) * 4);
        return 0.90f + 0.45f * top * top + 0.40f * side - 0.08f * low;
    }

    /** Unpacks a corner's normal; one that is missing is the direction of its face. */
    static void normal(int packed, Direction face, Vector3f to) {
        to.set((byte) packed, (byte) (packed >> 8), (byte) (packed >> 16));
        if (to.lengthSquared() < 1) {
            to.set(face.getStepX(), face.getStepY(), face.getStepZ());
        } else {
            to.normalize();
        }
    }

    private static int pack(Vector3f normal) {
        return Math.round(normal.x * 127) & 255 | (Math.round(normal.y * 127) & 255) << 8 | (Math.round(normal.z * 127) & 255) << 16;
    }

    /** Red, green and blue of a packed colour made darker; which of the three is which does not matter. */
    static int darken(int colour, float by) {
        int part = (int) (by * 256 + 0.5f); // of 256
        return colour & 0xFF000000 | ((colour & 0xFF00FF) * part >>> 8) & 0xFF00FF | ((colour & 0xFF00) * part >>> 8) & 0xFF00;
    }
}
