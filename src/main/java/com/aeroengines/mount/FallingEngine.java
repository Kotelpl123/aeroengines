package com.aeroengines.mount;

import com.aeroengines.AeroEngines;
import com.aeroengines.EngineWear;
import com.aeroengines.ModRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** An engine that came off. It lands as a block again, or as an item where there is no room, and is the worse for it. */
public class FallingEngine extends FallingBlockEntity {
    /** Falls that do no harm [blocks], and what each block more costs of the engine's condition. */
    private static final float SAFE = 1.5f, HARM = 0.06f;
    private ItemStack engine = ItemStack.EMPTY;

    public FallingEngine(EntityType<? extends FallingEngine> type, Level level) {
        super(type, level);
        blocksBuilding = true;
    }

    static void drop(ServerLevel level, Vec3 middle, Vec3 speed, BlockState state, CompoundTag data, ItemStack engine) {
        FallingEngine falling = new FallingEngine(ModRegistry.FALLING_ENGINE.get(), level);
        CompoundTag tag = new CompoundTag();
        tag.put("BlockState", NbtUtils.writeBlockState(state));
        tag.putInt("Time", 1);
        tag.put("TileEntityData", data);
        falling.readAdditionalSaveData(tag);
        falling.engine = engine;
        falling.setHurtsEntities(3, 40);
        falling.setPos(middle.x, middle.y - 0.49, middle.z);
        falling.xo = falling.getX();
        falling.yo = falling.getY();
        falling.zo = falling.getZ();
        falling.setStartPos(falling.blockPosition());
        falling.setDeltaMovement(speed);
        level.addFreshEntity(falling);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        if (!level().isClientSide) {
            playSound(SoundEvents.ANVIL_LAND, 0.8f, 0.6f);
            float harm = Mth.clamp((distance - SAFE) * HARM, 0, 0.9f);
            if (harm > 0) {
                harm(harm);
            }
        }
        return super.causeFallDamage(distance, multiplier, source);
    }

    /** Never quite broken: a repair kit or two puts it right. */
    private void harm(float harm) {
        if (blockData != null && blockData.contains(AeroEngines.MODID)) {
            CompoundTag core = blockData.getCompound(AeroEngines.MODID);
            core.putDouble("Condition", Math.max(Math.min(0.05, core.getDouble("Condition")), core.getDouble("Condition") - harm));
        }
        EngineWear wear = engine.getOrDefault(ModRegistry.WEAR.get(), EngineWear.NEW);
        engine.set(ModRegistry.WEAR.get(), wear.withCondition(Math.max(Math.min(0.05, wear.condition()), wear.condition() - harm)));
    }

    /** With its wear and the way it was built. */
    @Override
    public ItemEntity spawnAtLocation(ItemLike item) {
        return spawnAtLocation(engine.isEmpty() ? new ItemStack(item) : engine.copy());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!engine.isEmpty()) {
            tag.put("Engine", engine.save(registryAccess()));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        engine = ItemStack.parseOptional(registryAccess(), tag.getCompound("Engine"));
    }
}
