package com.aeroengines.panel;

import com.aeroengines.block.EngineCore;
import com.aeroengines.block.EngineHost;
import com.aeroengines.block.EngineReadout;
import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.Gauge;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Knows where its engine is, counted from itself: that stays true when both become part of a craft. If the engine is not
 * there any more, it looks for the nearest one of the same kind.
 */
public class InstrumentPanelBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** How long the wires may be [blocks]. */
    public static final int REACH = 32;
    private static final int LOOK_EVERY = 40;

    /** From the panel to the engine; null while it is not connected. */
    @Nullable
    private BlockPos offset;
    /** Which engine it was made for; empty if any will do. */
    private String kind = "";
    private int age;
    private boolean warned;

    // ---- client only ----
    private List<Gauge> gauges = List.of();
    private EngineSpec shownSpec;
    /** Where the needles are, and were a tick ago. */
    public final float[] needles = new float[6], before = new float[6];

    public InstrumentPanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    /** The engine it is connected to; null if there is none. */
    @Nullable
    public EngineCore engine() {
        if (offset == null || level == null) {
            return null;
        }
        BlockPos at = worldPosition.offset(offset);
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof EngineHost host ? host.core() : null;
    }

    /** @return false if the wires are too short, or there is no engine there */
    public boolean connect(BlockPos engine) {
        if (!engine.closerThan(worldPosition, REACH + 0.5) || !(level.getBlockEntity(engine) instanceof EngineHost host)) {
            return false;
        }
        offset = engine.subtract(worldPosition);
        kind = host.core().spec.id;
        notifyUpdate();
        return true;
    }

    /** To the nearest engine, of its own kind if it has had one. */
    public boolean connectNearest() {
        BlockPos best = null;
        double least = REACH * REACH;
        int r = SectionPos.blockToSectionCoord(REACH + 15), x = SectionPos.blockToSectionCoord(worldPosition.getX()), z = SectionPos.blockToSectionCoord(worldPosition.getZ());
        for (int cx = x - r; cx <= x + r; cx++) {
            for (int cz = z - r; cz <= z + r; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    double far = be.getBlockPos().distSqr(worldPosition);
                    if (far <= least && be instanceof EngineHost host && !be.isRemoved() && (kind.isEmpty() || kind.equals(host.core().spec.id))) {
                        least = far;
                        best = be.getBlockPos();
                    }
                }
            }
        }
        return best != null && connect(best);
    }

    @Override
    public void tick() {
        super.tick();
        EngineCore engine = engine();
        if (level.isClientSide) {
            follow(engine);
            return;
        }
        if (age++ % LOOK_EVERY == 0 && engine == null) {
            connectNearest();
        }
        if (age % 10 == 0 && warned != warns()) {
            warned = !warned;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    public boolean warns() {
        EngineCore engine = engine();
        if (engine != null) {
            for (Gauge.Light light : Gauge.Light.values()) {
                if (light.isOn(engine.sim)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A pilot throws one of its two switches. */
    public void flip(Player player, boolean cock) {
        EngineCore engine = engine();
        if (engine == null) {
            player.displayClientMessage(Component.translatable("message.aeroengines.panel_no_engine"), true);
            return;
        }
        boolean on;
        if (cock) {
            if (engine.spec.fuelTankMb == 0) {
                player.displayClientMessage(Component.translatable("message.aeroengines.no_fuel_cock"), true);
                return;
            }
            engine.cutFuel(!engine.conditions.fuelCut);
            on = !engine.conditions.fuelCut;
        } else {
            if (!engine.spec.carburettor) {
                player.displayClientMessage(Component.translatable("message.aeroengines.no_carburettor"), true);
                return;
            }
            engine.setCarbHeat(!engine.conditions.carbHeat);
            on = engine.conditions.carbHeat;
        }
        level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, on ? 1.5f : 1.3f);
        player.displayClientMessage(Component.translatable("message.aeroengines." + (cock ? "fuel_cock_" : "carb_heat_") + (on ? "on" : "off")), true);
    }

    // ------------------------------------------------------------------ client

    public List<Gauge> gauges() {
        return gauges;
    }

    public static Gauge.Source source(EngineCore core) {
        return new Gauge.Source(core.sim, core.conditions, share(core.fuel.getFluidAmount(), core.fuel.getCapacity()),
            core.second == null ? 0 : share(core.second.getFluidAmount(), core.second.getCapacity()), share(core.storedEnergy(), core.sim.spec.bufferFe));
    }

    private static double share(double there, double most) {
        return most <= 0 ? 0 : there / most;
    }

    /** Needles have a weight: they swing to a new value, and tremble with the engine. */
    private void follow(@Nullable EngineCore engine) {
        EngineSpec spec = engine == null ? null : engine.sim.spec;
        if (spec != shownSpec) {
            shownSpec = spec;
            gauges = spec == null ? List.of() : Gauge.of(spec);
        }
        Gauge.Source source = engine == null ? null : source(engine);
        for (int i = 0; i < needles.length; i++) {
            before[i] = needles[i];
            double target = source == null || i >= gauges.size() ? -Gauge.SWEEP : gauges.get(i).angle(gauges.get(i).value().applyAsDouble(source));
            needles[i] += (float) (0.22 * (target - needles[i]));
            if (engine != null && engine.sim.isLit()) {
                needles[i] += (level.random.nextFloat() - 0.5f) * (0.5f + 5 * (float) engine.sim.running.roughness);
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        EngineCore engine = engine();
        if (engine == null) {
            return false;
        }
        EngineReadout.add(engine, tooltip, isPlayerSneaking);
        return true;
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (offset != null) {
            tag.putIntArray("Engine", new int[]{offset.getX(), offset.getY(), offset.getZ()});
        }
        tag.putString("Kind", kind);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        int[] to = tag.getIntArray("Engine");
        offset = to.length == 3 ? new BlockPos(to[0], to[1], to[2]) : null;
        kind = tag.getString("Kind");
    }
}
