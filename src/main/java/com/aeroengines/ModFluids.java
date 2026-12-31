package com.aeroengines;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/** Aviation petrol, jet fuel, liquid oxygen and liquid hydrogen, plus the tags that say which other mods' fluids the engines take. */
public final class ModFluids {
    private static final DeferredRegister<FluidType> TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, AeroEngines.MODID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, AeroEngines.MODID);

    public static final TagKey<Fluid> PISTON_FUEL = tag("piston_fuel");
    public static final TagKey<Fluid> TURBINE_FUEL = tag("turbine_fuel");
    public static final TagKey<Fluid> ROCKET_FUEL = tag("rocket_fuel");
    public static final TagKey<Fluid> OXIDIZER = tag("oxidizer");
    public static final TagKey<Fluid> HYDROGEN = tag("hydrogen");
    /** What the liquid-cooled engines are cooled with. */
    public static final TagKey<Fluid> COOLANT = tag("coolant");

    public static final List<Entry> ALL = new ArrayList<>();
    /** 100/130 petrol was dyed green. */
    public static final Entry AVGAS = new Entry("avgas", 720, 288, 0xD04FAE6A);
    public static final Entry JET_FUEL = new Entry("jet_fuel", 800, 288, 0xC8E0CB86);
    public static final Entry LIQUID_OXYGEN = new Entry("liquid_oxygen", 1141, 90, 0xC08FC7F2);
    /** Fourteen times lighter than water. */
    public static final Entry LIQUID_HYDROGEN = new Entry("liquid_hydrogen", 71, 20, 0x90E4EEF4);

    private ModFluids() {
    }

    private static TagKey<Fluid> tag(String name) {
        return TagKey.create(Registries.FLUID, AeroEngines.id(name));
    }

    static void register(IEventBus modBus) {
        TYPES.register(modBus);
        FLUIDS.register(modBus);
    }

    /** One fluid with everything that goes with it. */
    public static final class Entry {
        public final String name;
        /** ARGB, multiplied with the vanilla water texture. */
        public final int tint;
        public final DeferredHolder<FluidType, FluidType> type;
        public final DeferredHolder<Fluid, FlowingFluid> source;
        public final DeferredHolder<Fluid, FlowingFluid> flowing;
        public final DeferredBlock<LiquidBlock> block;
        public final DeferredItem<Item> bucket;

        private Entry(String name, int density, int temperature, int tint) {
            this.name = name;
            this.tint = tint;
            type = TYPES.register(name, () -> new FluidType(FluidType.Properties.create()
                .density(density)
                .temperature(temperature)
                .viscosity(900)
                .canSwim(true)
                .canDrown(true)
                .supportsBoating(true)
                .sound(SoundActions.BUCKET_FILL, net.minecraft.sounds.SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, net.minecraft.sounds.SoundEvents.BUCKET_EMPTY)));
            source = FLUIDS.register(name, () -> new BaseFlowingFluid.Source(properties()));
            flowing = FLUIDS.register("flowing_" + name, () -> new BaseFlowingFluid.Flowing(properties()));
            block = ModRegistry.block(name, () -> new LiquidBlock(source.get(),
                BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable()));
            bucket = ModRegistry.bucket(name + "_bucket",
                () -> new BucketItem(source.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
            ALL.add(this);
        }

        private BaseFlowingFluid.Properties properties() {
            return new BaseFlowingFluid.Properties(type, source, flowing).block(block).bucket(bucket)
                .slopeFindDistance(3).levelDecreasePerBlock(2);
        }
    }

    /** Water of any kind (used to see whether an engine is under water). */
    static boolean isWater(net.minecraft.world.level.material.FluidState state) {
        return state.is(FluidTags.WATER);
    }
}
