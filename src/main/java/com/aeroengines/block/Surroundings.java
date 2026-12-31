package com.aeroengines.block;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.joml.Vector3d;

/**
 * The world as an engine sees it, whether its block stands on the ground or is part of a flying craft. Sable keeps the
 * blocks of a craft in a plot far away and only draws them where the craft is, so positions have to be converted.
 */
public final class Surroundings {
    /** Where the clouds of the overworld are. */
    private static final double CLOUDS = 192;

    private Surroundings() {
    }

    public static Vec3 toWorld(Level level, Vec3 pos) {
        return Sable.HELPER.projectOutOfSubLevel(level, pos);
    }

    /** From the world to where the blocks of the craft are that has this place in it. */
    public static Vec3 fromWorld(Level level, Vec3 inCraft, Vec3 world) {
        SubLevel craft = Sable.HELPER.getContaining(level, inCraft);
        return craft == null ? world : craft.logicalPose().transformPositionInverse(world);
    }

    /** Turns a direction in the craft's own frame into a world direction. */
    public static Vec3 directionToWorld(Level level, Vec3 pos, Vec3 direction) {
        SubLevel craft = Sable.HELPER.getContaining(level, pos);
        return craft == null ? direction : craft.logicalPose().transformNormal(direction);
    }

    /** Velocity of this point of the craft relative to the air, in world axes [m/s]. */
    public static Vec3 velocityInAir(Level level, Vec3 pos) {
        Vector3d v = Sable.HELPER.getVelocityRelativeToAir(level, new Vector3d(pos.x, pos.y, pos.z), new Vector3d());
        return new Vec3(v.x, v.y, v.z);
    }

    /** Velocity of this point of the craft over the ground, in world axes [m/s]; none for what stands on the ground. */
    public static Vec3 velocity(Level level, Vec3 pos) {
        Vector3d v = Sable.HELPER.getVelocity(level, new Vector3d(pos.x, pos.y, pos.z), new Vector3d());
        return new Vec3(v.x, v.y, v.z);
    }

    /** Air pressure from Sable's own atmosphere [atm]: Aeronautics' propellers and balloons use the same. */
    public static double pressure(Level level, Vec3 worldPos) {
        return Math.max(0, DimensionPhysicsData.getAirPressure(level, new Vector3d(worldPos.x, worldPos.y, worldPos.z)));
    }

    /** Rain or snow falls there, and there is no roof over it. */
    public static boolean isRainingOn(Level level, Vec3 world) {
        BlockPos pos = BlockPos.containing(world).above();
        return level.isRaining() && level.canSeeSky(pos) && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY()
            && level.getBiome(pos).value().getPrecipitationAt(pos) != Biome.Precipitation.NONE;
    }

    /** Water in the air, 0..1: little in a desert, much over a swamp, in rain and in the clouds. */
    public static double humidity(Level level, Vec3 world, boolean rain) {
        if (level.dimensionType().ultraWarm()) {
            return 0;
        }
        Biome biome = level.getBiome(BlockPos.containing(world)).value();
        double wet = (biome.hasPrecipitation() ? 0.25 : 0.05) + 0.6 * Mth.clamp(biome.getModifiedClimateSettings().downfall(), 0, 1);
        if (level.isRaining() && biome.hasPrecipitation()) {
            wet += 0.2;
        }
        if (level.dimensionType().natural() && world.y > CLOUDS - 3 && world.y < CLOUDS + 8) {
            wet += 0.5;
        }
        return Mth.clamp(rain ? wet + 0.15 : wet, 0, 1);
    }

    /** Sand, dust or ash that an engine stirs up and breathes here, 0..1. */
    public static double dust(Level level, Vec3 world, boolean rain) {
        BlockPos pos = BlockPos.containing(world);
        double ash = level.getBiome(pos).is(Biomes.BASALT_DELTAS) ? 0.8
            : level.getBiome(pos).is(Biomes.SOUL_SAND_VALLEY) ? 0.4 : 0;
        if (rain) {
            return ash;
        }
        for (int i = 1; i <= 5; i++) {
            BlockState ground = level.getBlockState(pos.below(i));
            if (!ground.isAir()) {
                return Math.max(ash, dustOf(ground) * (1 - (i - 1) / 6.0));
            }
        }
        return ash;
    }

    /** How much comes off this kind of ground when an engine blows over it. */
    public static double dustOf(BlockState ground) {
        return ground.is(BlockTags.SAND) || ground.is(BlockTags.CONCRETE_POWDER) ? 1
            : ground.is(Blocks.SOUL_SAND) || ground.is(Blocks.SOUL_SOIL) ? 0.7
            : ground.is(Tags.Blocks.GRAVELS) ? 0.45
            : ground.is(Blocks.DIRT) || ground.is(Blocks.COARSE_DIRT)
                || ground.is(Blocks.DIRT_PATH) || ground.is(Blocks.FARMLAND) ? 0.35 : 0;
    }

    /**
     * Outside air temperature [°C] from the biome, falling with height like the real one (6.5 °C per km). The height
     * comes from the pressure, as an altimeter does it, because the game squeezes the atmosphere into 300 blocks.
     */
    public static double airTemperature(Level level, Vec3 worldPos, double pressure) {
        if (level.dimensionType().ultraWarm()) {
            return 70;
        }
        BlockPos pos = BlockPos.containing(worldPos);
        double ground = 25 * Mth.clamp(level.getBiome(pos).value().getBaseTemperature(), -1.0, 2.0) - 5;
        double heightKm = pressure >= 1 ? 0 : 8.4 * Math.log(1 / Math.max(pressure, 0.05));
        return ground - 6.5 * heightKm;
    }
}
