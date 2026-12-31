package com.aeroengines.block;

import com.aeroengines.mount.EngineMount;
import com.aeroengines.sim.EngineSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Real size of each engine, 1 block = 1 metre. Drawn facing north: the front is towards -Z and the block's own front
 * face is z = 0, so an engine longer than a metre reaches out behind its block.
 *
 * @param halfWidth  half of the width across the shaft [m]
 * @param halfHeight half of the height [m]
 * @param front      z of the front end [m]
 * @param rear       z of the rear end [m]
 * @param rise       how much higher the middle of the engine is than its shaft [m]
 */
public record EngineGeometry(double halfWidth, double halfHeight, double front, double rear, double rise) {
    private static final Map<EngineSpec, EngineGeometry> ALL = Map.ofEntries(
        size(EngineSpec.BOXER, 0.41, 0.29, 0.0, 1.00),
        size(EngineSpec.INLINE, 0.26, 0.38, 0.0, 1.23, -0.20),
        size(EngineSpec.WANKEL, 0.17, 0.17, 0.0, 0.78),
        size(EngineSpec.ROTARY, 0.48, 0.48, 0.0, 0.98),
        size(EngineSpec.RADIAL, 0.70, 0.70, 0.0, 1.20),
        size(EngineSpec.LARGE_RADIAL, 0.76, 0.76, 0.0, 2.79),
        size(EngineSpec.V12, 0.41, 0.52, 0.0, 2.22),
        size(EngineSpec.DIESEL, 0.31, 0.67, 0.0, 2.24),
        size(EngineSpec.ELECTRIC, 0.15, 0.17, 0.0, 0.61),
        size(EngineSpec.TURBOPROP, 0.27, 0.27, 0.0, 1.78),
        size(EngineSpec.TURBOSHAFT, 0.28, 0.32, 0.0, 1.17),
        size(EngineSpec.TURBOJET, 0.27, 0.32, -0.46, 2.40),
        size(EngineSpec.FIGHTER, 0.61, 0.62, -0.90, 4.10),
        size(EngineSpec.TURBOFAN, 0.86, 0.86, -0.60, 1.76),
        size(EngineSpec.LARGE_TURBOFAN, 1.90, 1.95, -2.00, 5.25),
        size(EngineSpec.PULSEJET, 0.28, 0.28, -0.66, 3.00),
        size(EngineSpec.RAMJET, 0.56, 0.56, -0.90, 2.45),
        size(EngineSpec.SOLID, 0.14, 0.14, 0.0, 0.86),
        size(EngineSpec.SMALL_ROCKET, 0.16, 0.16, 0.0, 0.90),
        size(EngineSpec.LARGE_ROCKET, 0.55, 0.55, 0.0, 2.90),
        size(EngineSpec.HEAVY_ROCKET, 1.86, 1.86, 0.0, 5.60),
        size(EngineSpec.HYDROGEN_ROCKET, 0.50, 0.50, 0.0, 1.10),
        size(EngineSpec.LARGE_HYDROGEN_ROCKET, 1.20, 1.20, 0.0, 4.30),
        size(EngineSpec.ION, 0.42, 0.42, 0.0, 0.36));

    private static Map.Entry<EngineSpec, EngineGeometry> size(EngineSpec spec, double halfWidth, double halfHeight, double front, double rear) {
        return size(spec, halfWidth, halfHeight, front, rear, 0);
    }

    private static Map.Entry<EngineSpec, EngineGeometry> size(EngineSpec spec, double halfWidth, double halfHeight, double front, double rear, double rise) {
        return Map.entry(spec, new EngineGeometry(halfWidth, halfHeight, front, rear, rise));
    }

    private static final Map<EngineSpec, Map<Direction, VoxelShape>> SHAPES = new HashMap<>();
    private static final Map<EngineSpec, Map<Direction, VoxelShape>> UNIT_SHAPES = new HashMap<>();
    /** The plate with its bolts on each side of the block, a bit thicker than it is so that bolts are easy to point at. */
    private static final Map<Direction, VoxelShape> PLATES = new EnumMap<>(Map.of(
        Direction.DOWN, Block.box(1, 0, 1, 15, 1.75, 15), Direction.UP, Block.box(1, 14.25, 1, 15, 16, 15),
        Direction.NORTH, Block.box(1, 1, 0, 15, 15, 1.75), Direction.SOUTH, Block.box(1, 1, 14.25, 15, 15, 16),
        Direction.WEST, Block.box(0, 1, 1, 1.75, 15, 15), Direction.EAST, Block.box(14.25, 1, 1, 16, 15, 15)));
    private static final Map<Bolted, VoxelShape> BOLTED_SHAPES = new HashMap<>();

    private record Bolted(EngineSpec spec, Direction facing, Direction side) {
    }

    public static EngineGeometry of(EngineSpec spec) {
        return ALL.get(spec);
    }

    /** Room it takes, as a box [m³]. */
    public double volume() {
        return 4 * halfWidth * halfHeight * (rear - front);
    }

    /** How far it reaches above the middle of its block when it points this way [m]. */
    public double above(Direction facing) {
        return switch (facing) {
            case UP -> 0.5 - front;
            case DOWN -> rear - 0.5;
            default -> rise + halfHeight;
        };
    }

    /** The box round the engine when it points this way, in its block's coordinates. */
    public AABB box(Direction facing) {
        return new AABB(rotate(0.5 - halfWidth, 0.5 + rise - halfHeight, front, facing), rotate(0.5 + halfWidth, 0.5 + rise + halfHeight, rear, facing));
    }

    /** Blocks behind the engine's own block that have to be free: those its body reaches into and the one right behind it. */
    public int blocksBehind() {
        return Math.max(1, (int) Math.floor(rear + 0.2));
    }

    /** Blocks in front of an intake that have to be free. */
    public int blocksAhead() {
        return Math.max(1, (int) Math.ceil(-front - 0.1));
    }

    /** How far a body has to reach into a block to count: along the shaft a little is enough, a bulge at the side is not. */
    private static final double INTO_LENGTHWISE = 0.15, INTO_SIDEWAYS = 0.3;
    private static final Map<EngineSpec, Map<Direction, BlockPos[]>> BODIES = new HashMap<>();

    /** The blocks its body fills besides its own, seen from that one. Most engines are longer than the one block they are. */
    public static synchronized BlockPos[] body(EngineSpec spec, Direction facing) {
        return BODIES.computeIfAbsent(spec, s -> new EnumMap<>(Direction.class)).computeIfAbsent(facing, d -> {
            EngineGeometry g = of(spec);
            List<BlockPos> blocks = new ArrayList<>();
            for (int x = -3; x <= 3; x++) {
                for (int y = -3; y <= 3; y++) {
                    for (int z = -3; z <= 6; z++) {
                        boolean own = x == 0 && y == 0 && z == 0;
                        if (!own && reach(0.5 - g.halfWidth, 0.5 + g.halfWidth, x) > INTO_SIDEWAYS
                            && reach(0.5 + g.rise - g.halfHeight, 0.5 + g.rise + g.halfHeight, y) > INTO_SIDEWAYS
                            && reach(g.front, g.rear, z) > INTO_LENGTHWISE) {
                            blocks.add(BlockPos.containing(rotate(x + 0.5, y + 0.5, z + 0.5, d)));
                        }
                    }
                }
            }
            return blocks.toArray(BlockPos[]::new);
        });
    }

    /** How much of the block from {@code block} to {@code block + 1} lies between the two ends. */
    private static double reach(double from, double to, int block) {
        return Math.min(to, block + 1) - Math.max(from, block);
    }

    /**
     * Too long to be drawn with the block's own chunk section, which the game leaves out as soon as the section itself
     * is off the screen. The block entity renderer draws the whole engine then.
     */
    public boolean drawnWhole() {
        return rear - front > 3.4;
    }

    public static synchronized VoxelShape shape(EngineSpec spec, Direction facing) {
        return SHAPES.computeIfAbsent(spec, s -> build(of(s), false)).get(facing);
    }

    /** What the crosshair finds: the engine, and the plate that it is being bolted down with. */
    public static VoxelShape shape(EngineSpec spec, Direction facing, BlockGetter level, BlockPos pos) {
        EngineMount mount = level.getBlockEntity(pos) instanceof EngineHost host ? host.core().mount : null;
        return mount == null || mount.side() == null || mount.work() == 0 ? shape(spec, facing) : withPlate(spec, facing, mount.side());
    }

    private static synchronized VoxelShape withPlate(EngineSpec spec, Direction facing, Direction side) {
        Bolted key = new Bolted(spec, facing, side);
        VoxelShape shape = BOLTED_SHAPES.get(key);
        if (shape == null) {
            shape = Shapes.or(shape(spec, facing), PLATES.get(side));
            BOLTED_SHAPES.put(key, shape);
        }
        return shape;
    }

    /** The part of the shape inside the block itself, for Sable's block-by-block colliders. */
    public static synchronized VoxelShape unitShape(EngineSpec spec, Direction facing) {
        return UNIT_SHAPES.computeIfAbsent(spec, s -> build(of(s), true)).get(facing);
    }

    private static Map<Direction, VoxelShape> build(EngineGeometry g, boolean clip) {
        Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
        for (Direction d : Direction.values()) {
            // a shape may reach one block out of its own, and no further
            Vec3 a = rotate(Math.max(0.5 - g.halfWidth, -1), Math.max(0.5 + g.rise - g.halfHeight, -1), Math.max(g.front, -1), d);
            Vec3 b = rotate(Math.min(0.5 + g.halfWidth, 2), Math.min(0.5 + g.rise + g.halfHeight, 2), Math.min(g.rear, 2), d);
            VoxelShape shape = Block.box(
                Math.min(a.x, b.x) * 16, Math.min(a.y, b.y) * 16, Math.min(a.z, b.z) * 16,
                Math.max(a.x, b.x) * 16, Math.max(a.y, b.y) * 16, Math.max(a.z, b.z) * 16);
            map.put(d, clip ? Shapes.join(shape, Shapes.block(), BooleanOp.AND) : shape);
        }
        return map;
    }

    /** Turns a point of the north-facing model (in block units) the way the blockstate turns the model. */
    public static Vec3 rotate(double x, double y, double z, Direction dir) {
        return switch (dir) {
            case NORTH -> new Vec3(x, y, z);
            case SOUTH -> new Vec3(1 - x, y, 1 - z);
            case EAST -> new Vec3(1 - z, y, x);
            case WEST -> new Vec3(z, y, 1 - x);
            case UP -> new Vec3(x, 1 - z, y);
            case DOWN -> new Vec3(x, z, 1 - y);
        };
    }
}
