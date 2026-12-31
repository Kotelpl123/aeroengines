package com.aeroengines.block;

import com.aeroengines.ModRegistry;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.List;

/**
 * Pipistrel's 11 kWh aircraft battery. It feeds the engines it touches (electric ones run on it, others charge their
 * starters) and shares its charge with the batteries it touches, so a row of them works as one.
 */
public class BatteryBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** 11 kWh, with ten joules to an FE. */
    public static final int CAPACITY = 4_000_000;
    /** Most it takes or gives through one side in a tick [FE]. */
    private static final int RATE = 20_000;

    private int stored;
    private int sent = -1;
    private int comparator;
    public final IEnergyStorage energy = new Cells();

    public BatteryBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos next = worldPosition.relative(side);
            if (level.getBlockEntity(next) instanceof BatteryBlockEntity other) {
                // each pair is looked at once, from the side that has more
                int give = Math.min(RATE, (stored - other.stored) / 2);
                if (give > 0) {
                    set(stored - give);
                    other.set(other.stored + give);
                }
            } else if (stored > 0 && level.getBlockEntity(next) instanceof EngineHost host && host.core().energy != null
                && !host.core().isGenerating()) {
                set(stored - host.core().energy.receiveEnergy(Math.min(RATE, stored), false));
            }
        }
        if (level.getGameTime() % 10 == 0 && stored != sent) {
            sent = stored;
            sendData();
            if (comparator != signal()) {
                comparator = signal();
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    private void set(int value) {
        if (value != stored) {
            stored = value;
            setChanged();
        }
    }

    public int signal() {
        return Mth.ceil(stored * 15.0 / CAPACITY);
    }

    private final class Cells implements IEnergyStorage {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int taken = Mth.clamp(toReceive, 0, Math.min(RATE, CAPACITY - stored));
            if (!simulate) {
                set(stored + taken);
            }
            return taken;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            int given = Mth.clamp(toExtract, 0, Math.min(RATE, stored));
            if (!simulate) {
                set(stored - given);
            }
            return given;
        }

        @Override
        public int getEnergyStored() {
            return stored;
        }

        @Override
        public int getMaxEnergyStored() {
            return CAPACITY;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Energy", stored);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        stored = Mth.clamp(tag.getInt("Energy"), 0, CAPACITY);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (stored > 0) {
            components.set(ModRegistry.STORED_ENERGY.get(), stored);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        stored = Math.min(CAPACITY, input.getOrDefault(ModRegistry.STORED_ENERGY.get(), 0));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.builder().add(Component.translatable("block.aeroengines.aviation_battery")).forGoggles(tooltip);
        CreateLang.builder().add(Component.translatable("goggles.aeroengines.battery", String.format("%,d", stored), String.format("%,d", CAPACITY),
            Math.round(stored * 100.0 / CAPACITY)).withStyle(stored == 0 ? ChatFormatting.RED : ChatFormatting.AQUA)).forGoggles(tooltip, 1);
        return true;
    }
}
