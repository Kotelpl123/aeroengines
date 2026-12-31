package com.aeroengines.block;

import com.aeroengines.EngineBuild;
import com.aeroengines.ModRegistry;
import com.aeroengines.sim.EngineSpec;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** A block that is one of the engines. */
public interface EngineBlock {
    /**
     * How heavy this engine is compared with the catalogue, in steps of 5%, from 60% to 120%. In the block state, because
     * Sable looks up masses by it: see tools/gen_data.py.
     */
    IntegerProperty WEIGHT = IntegerProperty.create("weight", 0, 12);
    int USUAL_WEIGHT = 8;

    EngineSpec spec();

    static double weightFactor(int weight) {
        return 0.6 + 0.05 * weight;
    }

    default int weightOf(ItemStack stack) {
        EngineBuild build = stack.get(ModRegistry.BUILD.get());
        return build == null ? USUAL_WEIGHT : Mth.clamp((int) Math.round((EngineBuild.tune(spec(), build).massKg / spec().massKg - 0.6) / 0.05), 0, 12);
    }
}
