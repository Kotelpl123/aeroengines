package com.aeroengines.client;

import java.util.Locale;
import com.aeroengines.sim.PipeShape;
import com.aeroengines.sim.ExhaustPiece;
import com.aeroengines.exhaust.ExhaustTubeBlock;
import com.aeroengines.AeroEngines;
import com.aeroengines.ModFluids;
import com.aeroengines.ModRegistry;
import com.aeroengines.assembly.Fastener;
import com.aeroengines.assembly.Tool;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.GearboxSpec;
import com.google.common.collect.Iterables;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.Map;

/** Client-only setup, called on the physical client only. */
public final class AeroEnginesClient {
    /** Parts that turn, drawn apart from the block model. Keyed by engine id. */
    static final Map<String, ModelResourceLocation> ROTORS = new LinkedHashMap<>();

    static {
        for (EngineSpec spec : EngineSpec.ALL) {
            if (spec.family.drivesShaft() || spec.family == EngineSpec.Family.JET) {
                ROTORS.put(spec.id, ModelResourceLocation.standalone(AeroEngines.id("block/" + spec.id + "_rotor")));
            }
        }
        for (GearboxSpec spec : GearboxSpec.ALL) {
            ROTORS.put(spec.id, ModelResourceLocation.standalone(AeroEngines.id("block/" + spec.id + "_rotor")));
        }
    }

    /** Shafts, pistons and wheels: seen only while an engine is being put together. Keyed by engine id. */
    static final Map<String, ModelResourceLocation> INSIDES = new LinkedHashMap<>();

    static {
        for (EngineSpec spec : EngineSpec.ALL) {
            if (spec.family != EngineSpec.Family.ROCKET && spec.family != EngineSpec.Family.SOLID && spec.family != EngineSpec.Family.ION) {
                INSIDES.put(spec.id, ModelResourceLocation.standalone(AeroEngines.id("block/" + spec.id + "_inside")));
            }
        }
        for (GearboxSpec spec : GearboxSpec.ALL) {
            INSIDES.put(spec.id, ModelResourceLocation.standalone(AeroEngines.id("block/" + spec.id + "_inside")));
        }
    }

    /** What holds the shaft at each end of a gearbox. */
    static final ModelResourceLocation COUPLING = ModelResourceLocation.standalone(AeroEngines.id("block/gearbox_coupling"));
    /** The end of a Create shaft, in the pictures of Create (or of a resource pack that has its own). */
    static final ModelResourceLocation SHAFT = ModelResourceLocation.standalone(AeroEngines.id("block/shaft_end"));
    /** What holds the parts, one block wide at the head and sticking out along +Z. */
    static final Map<Fastener, ModelResourceLocation> FASTENERS = new EnumMap<>(Fastener.class);

    static {
        for (Fastener fastener : new Fastener[]{Fastener.SCREW, Fastener.BOLT, Fastener.STUD}) {
            FASTENERS.put(fastener, ModelResourceLocation.standalone(AeroEngines.id("block/fastener_" + fastener.getSerializedName())));
        }
    }

    /** What the hand holds while an engine is put together: see tools/HandModels. */
    private static final Map<String, ModelResourceLocation> HANDS = new HashMap<>();

    static {
        for (Tool tool : Tool.values()) {
            HANDS.put("hand_" + tool.id(), null);
        }
        HANDS.put("hand_gasket", null);
        HANDS.put("hand_piston_ring", null);
        HANDS.replaceAll((name, none) -> ModelResourceLocation.standalone(AeroEngines.id("block/" + name)));
    }

    /** Pieces of the engine crane, of what engines are bolted down with, and of what joins levers and gearboxes: see tools/CraneModels and tools/LinkageModels. */
    private static final Map<String, ModelResourceLocation> WORKSHOP = new HashMap<>();

    static {
        for (String name : List.of("crane_base", "crane_mast", "crane_head", "crane_sleeve", "crane_boom", "crane_tip", "crane_barrel", "crane_rod",
            "crane_chain", "crane_hook", "mount_plate", "mount_arm", "mount_bolt", "panel_switch", "gear_stick",
            "linkage_gland", "linkage_socket", "linkage_shaft", "linkage_arm", "linkage_bracket", "linkage_joint", "linkage_clip")) {
            WORKSHOP.put(name, ModelResourceLocation.standalone(AeroEngines.id("block/" + name)));
        }
    }

    static EngineMesh workshop(String model) {
        return EngineRendering.mesh(WORKSHOP.get(model));
    }

    static EngineMesh hand(String model) {
        return EngineRendering.mesh(HANDS.get(model));
    }

    private AeroEnginesClient() {
    }

    public static void init(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(AeroEnginesClient::registerModels);
        modBus.addListener(AeroEnginesClient::wrapModels);
        modBus.addListener((ModelEvent.BakingCompleted event) -> EngineRendering.forget());
        modBus.addListener(AeroEnginesClient::registerRenderers);
        modBus.addListener(AeroEnginesClient::registerParticles);
        modBus.addListener(SoftParticles::register);
        modBus.addListener(AeroEnginesClient::registerExtensions);
        modBus.addListener(AeroEnginesClient::registerItemColors);
        modBus.addListener(AeroEnginesClient::clientSetup);
        modBus.addListener(TableHint::register);
        modBus.addListener(WorkHint::register);
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(ModRegistry.ASSEMBLY_MENU.get(), AssemblyScreen::new));
        modBus.addListener(AeroEnginesClient::registerItemDecorations);
        NeoForge.EVENT_BUS.addListener(LinkagePreview::render);
    }

    private static void registerModels(ModelEvent.RegisterAdditional event) {
        ROTORS.values().forEach(event::register);
        event.register(SHAFT);
        event.register(COUPLING);
        INSIDES.values().forEach(event::register);
        FASTENERS.values().forEach(event::register);
        HANDS.values().forEach(event::register);
        WORKSHOP.values().forEach(event::register);
        for (PipeShape.Kind kind : PipeShape.Kind.values()) {
            event.register(pipe(kind, false));
            event.register(pipe(kind, true));
        }
    }

    private static void wrapModels(ModelEvent.ModifyBakingResult event) {
        Map<BakedModel, EngineModel> wrapped = new IdentityHashMap<>();
        for (DeferredBlock<? extends Block> block : Iterables.concat(ModRegistry.ENGINES.values(), ModRegistry.GEARBOXES.values())) {
            for (BlockState state : block.get().getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                    (location, model) -> wrapped.computeIfAbsent(model, EngineModel::new));
            }
        }
        Map<BakedModel, ExhaustModel> smooth = new IdentityHashMap<>();
        ModRegistry.EXHAUST.forEach((piece, block) -> {
            for (BlockState state : block.get().getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (location, model) -> smooth.computeIfAbsent(model, m ->
                    new ExhaustModel(m, piece == ExhaustPiece.EXHAUST_TUBE ? pipes(event.getModels(), state.getValue(ExhaustTubeBlock.WRAPPED)) : null)));
            }
        });
    }

    private static ModelResourceLocation pipe(PipeShape.Kind kind, boolean wrapped) {
        return ModelResourceLocation.standalone(AeroEngines.id("block/exhaust_tube_" + kind.name().toLowerCase(Locale.ROOT) + (wrapped ? "_wrapped" : "")));
    }

    private static Map<PipeShape.Kind, BakedModel> pipes(Map<ModelResourceLocation, BakedModel> models, boolean wrapped) {
        Map<PipeShape.Kind, BakedModel> pieces = new EnumMap<>(PipeShape.Kind.class);
        for (PipeShape.Kind kind : PipeShape.Kind.values()) {
            pieces.put(kind, models.get(pipe(kind, wrapped)));
        }
        return pieces;
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.SHAFT_ENGINE_BE.get(), ShaftEngineRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.THRUST_ENGINE_BE.get(), ThrustEngineRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.ASSEMBLY_TABLE_BE.get(), AssemblyTableRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.INSTRUMENT_PANEL_BE.get(), InstrumentPanelRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.GEARBOX_BE.get(), GearboxRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.GEAR_LEVER_BE.get(), GearLeverRenderer::new);
        event.registerEntityRenderer(ModRegistry.ENGINE_CRANE.get(), EngineCraneRenderer::new);
        event.registerEntityRenderer(ModRegistry.FALLING_ENGINE.get(), FallingEngineRenderer::new);
    }

    private static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModRegistry.EXHAUST_SMOKE.get(), sprites -> new ExhaustSmoke.Provider(sprites, 1.6f));
        event.registerSpriteSet(ModRegistry.EXHAUST_SMOKE_SMALL.get(), sprites -> new ExhaustSmoke.Provider(sprites, 0.6f));
        event.registerSpriteSet(ModRegistry.HAZE.get(), sprites -> new Haze.Provider(sprites, Haze.Kind.SMOKE));
        event.registerSpriteSet(ModRegistry.DUST.get(), sprites -> new Haze.Provider(sprites, Haze.Kind.DUST));
        event.registerSpriteSet(ModRegistry.TRAIL.get(), sprites -> new Haze.Provider(sprites, Haze.Kind.TRAIL));
    }

    private static void registerExtensions(RegisterClientExtensionsEvent event) {
        ResourceLocation still = ResourceLocation.withDefaultNamespace("block/water_still");
        ResourceLocation flow = ResourceLocation.withDefaultNamespace("block/water_flow");
        for (ModFluids.Entry fluid : ModFluids.ALL) {
            event.registerFluidType(new IClientFluidTypeExtensions() {
                @Override
                public ResourceLocation getStillTexture() {
                    return still;
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return flow;
                }

                @Override
                public int getTintColor() {
                    return fluid.tint;
                }
            }, fluid.type.get());
        }
    }

    private static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        for (ModFluids.Entry fluid : ModFluids.ALL) {
            event.register(new DynamicFluidContainerModel.Colors(), fluid.bucket.get());
        }
        ModRegistry.PARTS.values().stream().filter(part -> part.get().role != null)
            .forEach(part -> event.register((stack, layer) -> layer == 0 ? MaterialLook.item(stack) : -1, part.get()));
    }

    private static void registerItemDecorations(RegisterItemDecorationsEvent event) {
        ModRegistry.PARTS.values().stream().filter(part -> part.get().role != null).forEach(part -> event.register(part.get(), MaterialLook.SIGN));
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (ModFluids.Entry fluid : ModFluids.ALL) {
                ItemBlockRenderTypes.setRenderLayer(fluid.source.get(), RenderType.translucent());
                ItemBlockRenderTypes.setRenderLayer(fluid.flowing.get(), RenderType.translucent());
            }
        });
    }
}
