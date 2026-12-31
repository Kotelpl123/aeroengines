package com.aeroengines;

import com.aeroengines.assembly.AssemblyTableBlock;
import com.aeroengines.assembly.AssemblyTableBlockEntity;
import com.aeroengines.assembly.EngineAssembly;
import com.aeroengines.assembly.AssemblyMenu;
import com.aeroengines.assembly.TableAction;
import com.aeroengines.assembly.Tool;
import com.aeroengines.assembly.ToolItem;
import com.aeroengines.block.BatteryBlock;
import com.aeroengines.block.BatteryBlockEntity;
import com.aeroengines.block.EngineBlock;
import com.aeroengines.block.EngineHost;
import com.aeroengines.block.ShaftEngineBlock;
import com.aeroengines.block.ShaftEngineBlockEntity;
import com.aeroengines.block.ThrustEngineBlock;
import com.aeroengines.block.ThrustEngineBlockEntity;
import com.aeroengines.exhaust.ExhaustDeviceBlock;
import com.aeroengines.exhaust.ExhaustEndBlock;
import com.aeroengines.exhaust.ExhaustHeaterBlock;
import com.aeroengines.exhaust.ExhaustItem;
import com.aeroengines.exhaust.ExhaustTubeBlock;
import com.aeroengines.gearbox.GearLeverBlock;
import com.aeroengines.gearbox.GearLeverBlockEntity;
import com.aeroengines.gearbox.GearLeverItem;
import com.aeroengines.gearbox.GearboxBlock;
import com.aeroengines.gearbox.GearboxBlockEntity;
import com.aeroengines.gearbox.GearboxItem;
import com.aeroengines.gearbox.Laying;
import com.aeroengines.gearbox.LinkageItem;
import com.aeroengines.item.BatteryItem;
import com.aeroengines.item.EngineItem;
import com.aeroengines.item.FireExtinguisherItem;
import com.aeroengines.item.HintItem;
import com.aeroengines.item.OilCanisterItem;
import com.aeroengines.item.PartItem;
import com.aeroengines.item.UpgradeItem;
import com.aeroengines.mount.EngineCrane;
import com.aeroengines.mount.EngineCraneItem;
import com.aeroengines.mount.EngineStandBlock;
import com.aeroengines.mount.FallingEngine;
import com.aeroengines.panel.InstrumentPanelBlock;
import com.aeroengines.panel.InstrumentPanelBlockEntity;
import com.aeroengines.panel.InstrumentPanelItem;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.ExhaustPiece;
import com.aeroengines.sim.GearboxSpec;
import com.aeroengines.sim.Linkage;
import com.aeroengines.sim.PartMaterial;
import com.aeroengines.sim.SoundNames;
import com.aeroengines.sim.Upgrade;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ModRegistry {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AeroEngines.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AeroEngines.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AeroEngines.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AeroEngines.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
        DeferredRegister.create(Registries.SOUND_EVENT, AeroEngines.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, AeroEngines.MODID);

    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, AeroEngines.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, AeroEngines.MODID);

    // ---- where engines are built ----
    public static final DeferredBlock<AssemblyTableBlock> ASSEMBLY_TABLE = BLOCKS.register("assembly_table", () -> new AssemblyTableBlock(
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f, 6.0f).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
            .pushReaction(PushReaction.BLOCK).isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false)));
    public static final DeferredItem<BlockItem> ASSEMBLY_TABLE_ITEM = ITEMS.registerSimpleBlockItem(ASSEMBLY_TABLE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AssemblyTableBlockEntity>> ASSEMBLY_TABLE_BE =
        BLOCK_ENTITIES.register("assembly_table", () -> BlockEntityType.Builder
            .of((pos, state) -> new AssemblyTableBlockEntity(ModRegistry.ASSEMBLY_TABLE_BE.get(), pos, state), ASSEMBLY_TABLE.get()).build(null));
    public static final Map<Tool, DeferredItem<ToolItem>> TOOLS = new EnumMap<>(Tool.class);

    static {
        for (Tool tool : Tool.values()) {
            Item.Properties properties = tool == Tool.OIL_CAN ? new Item.Properties().durability(128).setNoRepair() : new Item.Properties().stacksTo(1);
            TOOLS.put(tool, ITEMS.register(tool.id(), () -> new ToolItem(tool, properties)));
        }
    }

    public static final DeferredItem<Item> ENGINE_SCREW = ITEMS.register("engine_screw", () -> new HintItem(new Item.Properties()));
    public static final DeferredItem<Item> ENGINE_BOLT = ITEMS.register("engine_bolt", () -> new HintItem(new Item.Properties()));
    public static final DeferredItem<Item> ENGINE_STUD = ITEMS.register("engine_stud", () -> new HintItem(new Item.Properties()));
    public static final DeferredItem<Item> GASKET = ITEMS.register("gasket", () -> new HintItem(new Item.Properties()));
    public static final DeferredItem<Item> PISTON_RING = ITEMS.register("piston_ring", () -> new HintItem(new Item.Properties()));

    // ---- what heavy engines hang on, and what engines stand on ----
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, AeroEngines.MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<EngineCrane>> ENGINE_CRANE = ENTITIES.register("engine_crane", () -> EntityType.Builder
        .<EngineCrane>of(EngineCrane::new, MobCategory.MISC).sized(1.1f, 1.9f).clientTrackingRange(8).updateInterval(1).build("engine_crane"));
    public static final DeferredHolder<EntityType<?>, EntityType<FallingEngine>> FALLING_ENGINE = ENTITIES.register("falling_engine", () -> EntityType.Builder
        .<FallingEngine>of(FallingEngine::new, MobCategory.MISC).sized(0.98f, 0.98f).clientTrackingRange(10).updateInterval(20).build("falling_engine"));
    public static final DeferredItem<EngineCraneItem> ENGINE_CRANE_ITEM = ITEMS.register("engine_crane", () -> new EngineCraneItem(new Item.Properties().stacksTo(1)));
    public static final DeferredBlock<EngineStandBlock> ENGINE_STAND = BLOCKS.register("engine_stand", () -> new EngineStandBlock(engineProperties()));
    public static final DeferredItem<BlockItem> ENGINE_STAND_ITEM = ITEMS.registerSimpleBlockItem(ENGINE_STAND);

    // ---- what engines breathe out through ----
    public static final Map<ExhaustPiece, DeferredBlock<? extends Block>> EXHAUST = new EnumMap<>(ExhaustPiece.class);

    static {
        for (ExhaustPiece piece : ExhaustPiece.values()) {
            DeferredBlock<? extends Block> block = BLOCKS.register(piece.id(), () -> switch (piece) {
                case EXHAUST_TUBE -> new ExhaustTubeBlock(exhaustProperties());
                case STRAIGHT_MUFFLER, FLAME_DAMPER -> new ExhaustDeviceBlock(piece, 4.5, exhaustProperties());
                case CATALYTIC_CONVERTER -> new ExhaustDeviceBlock(piece, 5, exhaustProperties());
                case CHAMBER_MUFFLER -> new ExhaustDeviceBlock(piece, 6, exhaustProperties());
                case EXHAUST_HEATER -> new ExhaustHeaterBlock(exhaustProperties());
                case EXHAUST_TIP -> new ExhaustEndBlock(piece, exhaustProperties());
                case RAIN_FLAP -> new ExhaustEndBlock.Flap(exhaustProperties());
            });
            EXHAUST.put(piece, block);
            ITEMS.register(piece.id(), () -> new ExhaustItem(block.get(), new Item.Properties()));
        }
    }

    /** Glass fibre tape that is wound round exhaust pipes. */
    public static final DeferredItem<Item> EXHAUST_WRAP = ITEMS.register("exhaust_wrap", () -> new HintItem(new Item.Properties()));

    /** What does not come back when an engine is taken apart. */
    public static final TagKey<Item> USED_ONCE = TagKey.create(Registries.ITEM, AeroEngines.id("used_once"));
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, AeroEngines.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<AssemblyMenu>> ASSEMBLY_MENU =
        MENUS.register("assembly_table", () -> IMenuTypeExtension.create(AssemblyMenu::new));
    public static final DeferredHolder<RecipeType<?>, RecipeType<EngineAssembly>> ENGINE_ASSEMBLY =
        RECIPE_TYPES.register(EngineAssembly.TYPE, () -> RecipeType.simple(AeroEngines.id(EngineAssembly.TYPE)));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<EngineAssembly>> ENGINE_ASSEMBLY_SERIALIZER =
        RECIPE_SERIALIZERS.register(EngineAssembly.TYPE, EngineAssembly.Serializer::new);

    // ---- engines ----
    public static final Map<EngineSpec, DeferredBlock<? extends Block>> ENGINES = new LinkedHashMap<>();

    static {
        for (EngineSpec spec : EngineSpec.ALL) {
            DeferredBlock<? extends Block> block = spec.family.drivesShaft()
                ? BLOCKS.register(spec.id, () -> new ShaftEngineBlock(spec, engineProperties()))
                : BLOCKS.register(spec.id, () -> new ThrustEngineBlock(spec, engineProperties()));
            ENGINES.put(spec, block);
            ITEMS.register(spec.id, () -> new EngineItem((Block & EngineBlock) block.get(), new Item.Properties().stacksTo(1)));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShaftEngineBlockEntity>> SHAFT_ENGINE_BE =
        BLOCK_ENTITIES.register("shaft_engine", () -> BlockEntityType.Builder
            .of((pos, state) -> new ShaftEngineBlockEntity(ModRegistry.SHAFT_ENGINE_BE.get(), pos, state), blocks(true))
            .build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThrustEngineBlockEntity>> THRUST_ENGINE_BE =
        BLOCK_ENTITIES.register("thrust_engine", () -> BlockEntityType.Builder
            .of((pos, state) -> new ThrustEngineBlockEntity(ModRegistry.THRUST_ENGINE_BE.get(), pos, state), blocks(false))
            .build(null));

    // ---- battery ----
    public static final DeferredBlock<BatteryBlock> BATTERY = BLOCKS.register("aviation_battery", () -> new BatteryBlock(engineProperties()));
    public static final DeferredItem<BatteryItem> BATTERY_ITEM =
        ITEMS.register("aviation_battery", () -> new BatteryItem(BATTERY.get(), new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BatteryBlockEntity>> BATTERY_BE =
        BLOCK_ENTITIES.register("aviation_battery", () -> BlockEntityType.Builder
            .of((pos, state) -> new BatteryBlockEntity(ModRegistry.BATTERY_BE.get(), pos, state), BATTERY.get()).build(null));
    /** Energy left in a battery that was picked up [FE]. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED_ENERGY =
        COMPONENTS.registerComponentType("stored_energy", b -> b.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    // ---- instrument panel ----
    /** Where the engine is that a panel in somebody's hand is wired to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> WIRED_TO =
        COMPONENTS.registerComponentType("wired_to", b -> b.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC));
    public static final DeferredBlock<InstrumentPanelBlock> INSTRUMENT_PANEL = BLOCKS.register("instrument_panel", () -> new InstrumentPanelBlock(engineProperties()));
    public static final DeferredItem<InstrumentPanelItem> INSTRUMENT_PANEL_ITEM =
        ITEMS.register("instrument_panel", () -> new InstrumentPanelItem(INSTRUMENT_PANEL.get(), new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InstrumentPanelBlockEntity>> INSTRUMENT_PANEL_BE =
        BLOCK_ENTITIES.register("instrument_panel", () -> BlockEntityType.Builder
            .of((pos, state) -> new InstrumentPanelBlockEntity(ModRegistry.INSTRUMENT_PANEL_BE.get(), pos, state), INSTRUMENT_PANEL.get()).build(null));

    // ---- gearboxes ----
    public static final Map<GearboxSpec, DeferredBlock<GearboxBlock>> GEARBOXES = new LinkedHashMap<>();

    static {
        for (GearboxSpec spec : GearboxSpec.ALL) {
            DeferredBlock<GearboxBlock> block = BLOCKS.register(spec.id, () -> GearboxBlock.of(spec, engineProperties()));
            GEARBOXES.put(spec, block);
            ITEMS.register(spec.id, () -> new GearboxItem(block.get(), new Item.Properties().stacksTo(1)));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GearboxBlockEntity>> GEARBOX_BE =
        BLOCK_ENTITIES.register("gearbox", () -> BlockEntityType.Builder
            .of((pos, state) -> new GearboxBlockEntity(ModRegistry.GEARBOX_BE.get(), pos, state), GEARBOXES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    /** Which of its ratios a reduction gearbox was put together with, from 1. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> GEAR_CHOICE =
        COMPONENTS.registerComponentType("gear_choice", b -> b.persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredBlock<GearLeverBlock> GEAR_LEVER = BLOCKS.register("gear_lever", () -> new GearLeverBlock(engineProperties()));
    public static final DeferredItem<GearLeverItem> GEAR_LEVER_ITEM = ITEMS.register("gear_lever", () -> new GearLeverItem(GEAR_LEVER.get(), new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GearLeverBlockEntity>> GEAR_LEVER_BE =
        BLOCK_ENTITIES.register("gear_lever", () -> BlockEntityType.Builder
            .of((pos, state) -> new GearLeverBlockEntity(ModRegistry.GEAR_LEVER_BE.get(), pos, state), GEAR_LEVER.get()).build(null));
    /** The rod or cable between a lever and a gearbox that somebody is laying. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Laying>> LAYING =
        COMPONENTS.registerComponentType("laying", b -> b.persistent(Laying.CODEC).networkSynchronized(Laying.STREAM_CODEC));
    public static final Map<Linkage, DeferredItem<LinkageItem>> LINKAGES = new EnumMap<>(Linkage.class);

    static {
        for (Linkage linkage : Linkage.values()) {
            LINKAGES.put(linkage, ITEMS.register(linkage.id, () -> new LinkageItem(linkage, new Item.Properties())));
        }
    }

    /** Wear and starter charge of an engine that was used and picked up again. New engines don't have it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<EngineWear>> WEAR =
        COMPONENTS.registerComponentType("engine_wear", b -> b.persistent(EngineWear.CODEC).networkSynchronized(EngineWear.STREAM_CODEC));

    /** How an engine was built on the assembly table; see {@link EngineBuild}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<EngineBuild>> BUILD =
        COMPONENTS.registerComponentType("engine_build", b -> b.persistent(EngineBuild.CODEC).networkSynchronized(EngineBuild.STREAM_CODEC));
    /** What a part is made of, if it is not the usual. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PartMaterial>> MATERIAL =
        COMPONENTS.registerComponentType("material", b -> b.persistent(Codec.STRING.comapFlatMap(ModRegistry::material, PartMaterial::id))
            .networkSynchronized(ByteBufCodecs.idMapper(i -> PartMaterial.values()[Math.floorMod(i, PartMaterial.values().length)], PartMaterial::ordinal)));

    private static DataResult<PartMaterial> material(String id) {
        for (PartMaterial m : PartMaterial.values()) {
            if (m.id().equals(id)) {
                return DataResult.success(m);
            }
        }
        return DataResult.error(() -> "no material " + id);
    }

    // ---- parts and supplies ----
    /** What engines are put together from, in the order of the creative tab. */
    public static final Map<String, DeferredItem<PartItem>> PARTS = new LinkedHashMap<>();

    static {
        for (String part : List.of(
            // piston engines
            "crankcase", "crankshaft", "camshaft", "engine_piston", "cylinder", "valve_gear", "cylinder_block", "cylinder_head", "oil_sump",
            "wankel_rotor", "rotor_housing", "magneto", "spark_plug", "carburetor", "intake_pipe", "exhaust_pipe", "supercharger", "cooler",
            // most engines
            "reduction_gear", "accessory_case", "engine_pump", "electric_starter", "engine_computer", "pipe_set", "engine_mount",
            // turbines and jets
            "engine_shaft", "bearing", "compressor_disc", "turbine_disc", "combustion_chamber", "fuel_injector", "igniter", "engine_casing",
            "air_intake", "fan_blade", "nose_cone", "cowl_panel", "afterburner", "flame_holder", "jet_nozzle", "reed_valve",
            // rockets
            "injector_plate", "rocket_nozzle", "turbopump", "gas_generator", "propellant_valve", "gimbal", "hydraulic_actuator", "motor_case",
            // electric ones
            "stator_coil", "magnet_rotor", "discharge_channel", "cathode",
            // gearboxes
            "gearbox_case", "gear_shaft", "shaft_coupling", "gear_set", "synchroniser", "dog_ring", "shift_fork", "selector_barrel", "clutch_disc", "flywheel",
            "planetary_set", "bevel_gears", "torque_converter", "valve_body", "variator", "push_belt")) {
            PARTS.put(part, ITEMS.register(part, () -> new PartItem(part, new Item.Properties())));
        }
    }

    public static final DeferredItem<Item> STARTER_CARTRIDGE =
        ITEMS.register("starter_cartridge", () -> new HintItem(new Item.Properties()));
    /** Loads a solid rocket once. */
    public static final DeferredItem<Item> PROPELLANT_GRAIN =
        ITEMS.register("propellant_grain", () -> new HintItem(new Item.Properties().stacksTo(16)));
    /** An hour of work for an ion engine. */
    public static final DeferredItem<Item> XENON_BOTTLE =
        ITEMS.register("xenon_bottle", () -> new HintItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> REPAIR_KIT =
        ITEMS.register("repair_kit", () -> new HintItem(new Item.Properties().stacksTo(16)));

    // ---- oil, and what to put out a fire with ----
    public static final DeferredItem<OilCanisterItem> OIL_CANISTER = ITEMS.register("oil_canister", () -> new OilCanisterItem(new Item.Properties()));
    public static final DeferredItem<Item> EMPTY_CANISTER = ITEMS.register("empty_canister", () -> new HintItem(new Item.Properties().stacksTo(16)));
    /** Black from soot. Burns well, or is made good again with charcoal. */
    public static final DeferredItem<Item> USED_OIL_CANISTER = ITEMS.register("used_oil_canister",
        () -> new HintItem(new Item.Properties().stacksTo(16).craftRemainder(EMPTY_CANISTER.get())));
    public static final DeferredItem<FireExtinguisherItem> FIRE_EXTINGUISHER = ITEMS.register("fire_extinguisher",
        () -> new FireExtinguisherItem(new Item.Properties()));

    // ---- other materials, and what is screwed onto finished engines ----
    /** Raw and in sheets, from which parts are made. */
    public static final Map<String, DeferredItem<Item>> MATERIALS = new LinkedHashMap<>();

    static {
        for (String name : List.of("aluminium_ingot", "titanium_ingot", "nickel_alloy_ingot", "magnesium_ingot",
            "aluminium_sheet", "titanium_sheet", "nickel_alloy_sheet", "magnesium_sheet", "carbon_sheet", "ceramic_sheet")) {
            MATERIALS.put(name, ITEMS.registerSimpleItem(name));
        }
    }

    public static final Map<Upgrade, DeferredItem<UpgradeItem>> UPGRADES = new EnumMap<>(Upgrade.class);

    static {
        for (Upgrade upgrade : Upgrade.values()) {
            UPGRADES.put(upgrade, ITEMS.register(upgrade.id(), () -> new UpgradeItem(upgrade, new Item.Properties().stacksTo(16))));
        }
    }

    // ---- sounds ----
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> SOUND_EVENTS = new LinkedHashMap<>();

    static {
        for (String name : SoundNames.all()) {
            SOUND_EVENTS.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(AeroEngines.id(name))));
        }
    }

    /** A sound by its name in {@link SoundNames}. */
    public static SoundEvent sound(String name) {
        return SOUND_EVENTS.get(name).get();
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.aeroengines"))
        .icon(() -> ENGINES.get(EngineSpec.RADIAL).get().asItem().getDefaultInstance())
        .displayItems((parameters, output) -> ITEMS.getEntries().stream().filter(item -> !isForTuning(item.get())).forEach(item -> output.accept(item.get())))
        .build());
    /** Other materials, the parts made of them, and the upgrades. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TUNING_TAB = TABS.register("tuning", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.aeroengines.tuning"))
        .withTabsBefore(TAB.getKey())
        .icon(() -> UPGRADES.get(Upgrade.TURBOCHARGER).toStack())
        .displayItems((parameters, output) -> {
            UPGRADES.values().forEach(output::accept);
            MATERIALS.values().forEach(output::accept);
            for (DeferredItem<PartItem> part : PARTS.values()) {
                if (part.get().role != null) {
                    for (PartMaterial material : part.get().role.others) {
                        ItemStack stack = part.toStack();
                        PartItem.setMaterial(stack, material);
                        output.accept(stack);
                    }
                }
            }
        }).build());

    private static boolean isForTuning(Item item) {
        return item instanceof UpgradeItem || MATERIALS.values().stream().anyMatch(m -> m.get() == item);
    }

    private ModRegistry() {
    }

    static DeferredItem<Item> bucket(String name, java.util.function.Supplier<? extends Item> item) {
        return ITEMS.register(name, item);
    }

    static <T extends Block> DeferredBlock<T> block(String name, java.util.function.Supplier<T> block) {
        return BLOCKS.register(name, block);
    }

    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, AeroEngines.MODID);
    /** Rocket smoke; seen from far away, whatever the particle setting. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EXHAUST_SMOKE =
        PARTICLES.register("exhaust_smoke", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EXHAUST_SMOKE_SMALL =
        PARTICLES.register("exhaust_smoke_small", () -> new SimpleParticleType(true));
    /** Clouds in any colour: hot ones that rise, heavy ones that sink, and trails of ice high up. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> HAZE = cloud("haze"), DUST = cloud("dust"), TRAIL = cloud("trail");

    /** @param alpha how thick, 0..1 */
    public static ColorParticleOption cloud(DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> kind, double alpha, int rgb) {
        return ColorParticleOption.create(kind.get(), (int) (Math.max(0, Math.min(1, alpha)) * 255) << 24 | rgb);
    }

    private static DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> cloud(String name) {
        return PARTICLES.register(name, () -> new ParticleType<ColorParticleOption>(true) {
            @Override
            public MapCodec<ColorParticleOption> codec() {
                return ColorParticleOption.codec(this);
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                return ColorParticleOption.streamCodec(this);
            }
        });
    }

    private static Block[] blocks(boolean shaft) {
        return ENGINES.entrySet().stream().filter(e -> e.getKey().family.drivesShaft() == shaft)
            .map(e -> (Block) e.getValue().get()).toArray(Block[]::new);
    }

    private static BlockBehaviour.Properties engineProperties() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 8.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.NETHERITE_BLOCK)
            .noOcclusion()
            .isRedstoneConductor((state, level, pos) -> false)
            .isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false);
    }

    private static BlockBehaviour.Properties exhaustProperties() {
        return engineProperties().strength(1.5f, 6.0f).sound(SoundType.COPPER);
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        SOUNDS.register(modBus);
        PARTICLES.register(modBus);
        COMPONENTS.register(modBus);
        MENUS.register(modBus);
        ENTITIES.register(modBus);
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        modBus.addListener(TableAction::register);
        modBus.addListener(ModRegistry::registerCapabilities);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> ExhaustHeaterBlock.registerHeat(EXHAUST.get(ExhaustPiece.EXHAUST_HEATER).get())));
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SHAFT_ENGINE_BE.get(), (be, side) -> ((EngineHost) be).core().fluids);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, THRUST_ENGINE_BE.get(), (be, side) -> ((EngineHost) be).core().fluids);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, SHAFT_ENGINE_BE.get(), (be, side) -> ((EngineHost) be).core().energy);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, THRUST_ENGINE_BE.get(), (be, side) -> ((EngineHost) be).core().energy);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, BATTERY_BE.get(), (be, side) -> be.energy);
    }
}
