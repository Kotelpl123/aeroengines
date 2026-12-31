package com.aeroengines.block;

import com.aeroengines.AeroEngines;
import com.aeroengines.Config;
import com.aeroengines.sim.EngineSpec;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/** What a jet or rocket does to creatures behind it, and a jet intake to those in front. */
public final class Exhaust {
    private static final ResourceKey<DamageType> BLAST = ResourceKey.create(Registries.DAMAGE_TYPE, AeroEngines.id("exhaust"));
    private static final ResourceKey<DamageType> INTAKE = ResourceKey.create(Registries.DAMAGE_TYPE, AeroEngines.id("intake"));

    private Exhaust() {
    }

    /** How far the exhaust reaches behind the nozzle [m]. */
    public static double length(EngineSpec spec, double thrustFraction, double boost) {
        return switch (spec.family) {
            case ROCKET -> thrustFraction * (spec == EngineSpec.HEAVY_ROCKET ? 45 : spec == EngineSpec.LARGE_HYDROGEN_ROCKET ? 32
                : spec == EngineSpec.LARGE_ROCKET ? 26 : spec == EngineSpec.HYDROGEN_ROCKET ? 13 : 9);
            case SOLID -> 6 * thrustFraction;
            case JET -> spec == EngineSpec.LARGE_TURBOFAN ? 8 + 20 * thrustFraction : spec == EngineSpec.TURBOFAN ? 4 + 10 * thrustFraction
                : spec == EngineSpec.FIGHTER ? 5 + 10 * thrustFraction + 9 * boost : 3 + 6 * thrustFraction + 5 * boost;
            case PULSEJET -> 5 * thrustFraction;
            case RAMJET -> 2 + 8 * thrustFraction;
            case ION -> 2 * thrustFraction;
            case PISTON, TURBOSHAFT, ELECTRIC -> 0;
        };
    }

    /** The air of a big fan goes round the fire, not through it. */
    private static boolean burns(EngineSpec spec) {
        return spec != EngineSpec.TURBOFAN && spec != EngineSpec.LARGE_TURBOFAN;
    }

    /** Width of the jet where it leaves the engine [m]. */
    private static double radius(EngineSpec spec) {
        return spec == EngineSpec.PULSEJET ? 0.2 : EngineGeometry.of(spec).halfWidth();
    }

    static void affectCreatures(ServerLevel level, EngineCore core, Vec3 centre, Direction facing) {
        EngineSpec spec = core.spec;
        double fraction = Math.min(1, core.sim.thrustKn / spec.thrustKn);
        if (fraction < 0.04) {
            return;
        }
        EngineGeometry size = EngineGeometry.of(spec);
        Vec3 forward = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 nozzle = Surroundings.toWorld(level, centre.add(forward.scale(0.5 - size.rear())));
        Vec3 back = Surroundings.directionToWorld(level, centre, forward).scale(-1);
        double length = length(spec, fraction, core.sim.boost);
        double radius = radius(spec);
        boolean hot = burns(spec);

        AABB box = new AABB(nozzle, nozzle.add(back.scale(length))).inflate(radius + 1 + length * 0.12);
        for (Entity entity : level.getEntities((Entity) null, box, e -> e.isAlive() && !e.isPassenger() && !e.isSpectator())) {
            Vec3 to = entity.getBoundingBox().getCenter().subtract(nozzle);
            double along = to.dot(back);
            double aside = to.subtract(back.scale(along)).length();
            if (along < 0 || along > length || aside > radius + along * 0.12 + entity.getBbWidth() / 2 || !canReach(level, nozzle, entity)) {
                continue;
            }
            double strength = fraction * (1 - along / length);
            push(entity, back.scale(0.25 * strength * (1 + core.sim.boost)));
            if (hot && entity instanceof LivingEntity && along < length * 0.7) {
                entity.igniteForSeconds(2);
                entity.hurt(source(level, BLAST), (float) (2 + 8 * strength));
            }
        }

        if (spec.family == EngineSpec.Family.JET && fraction > 0.3) { // the others have nothing in front that pulls
            suckIn(level, core, centre, forward, back, size, fraction);
        }
    }

    private static void suckIn(ServerLevel level, EngineCore core, Vec3 centre, Vec3 forward, Vec3 back, EngineGeometry size,
                               double fraction) {
        Vec3 mouth = Surroundings.toWorld(level, centre.add(forward.scale(0.5 - size.front())));
        double reach = 1.0 + 3.5 * size.halfWidth() * fraction;
        for (Entity entity : level.getEntities((Entity) null, new AABB(mouth, mouth).inflate(reach + 1),
            e -> e.isAlive() && !e.isPassenger() && !e.isSpectator())) {
            Vec3 to = entity.getBoundingBox().getCenter().subtract(mouth);
            double ahead = -to.dot(back);
            double distance = to.length();
            if (ahead < -0.2 || distance > reach || !canReach(level, mouth, entity)) {
                continue;
            }
            push(entity, to.scale(-0.12 * (1 - distance / reach) / Math.max(distance, 0.3)));
            if (distance < size.halfWidth() + 0.5) {
                swallow(level, core, entity);
            }
        }
    }

    /** Whatever gets as far as the blades. Small birds and things go through, the rest is hacked at. */
    private static void swallow(ServerLevel level, EngineCore core, Entity entity) {
        // what ruins a small jet only shakes a big one
        double tough = Math.pow(core.spec.massKg / 180, 0.4), harm;
        if (entity instanceof ItemEntity item) {
            harm = (item.getItem().is(Tags.Items.FEATHERS) ? 0.004 : 0.025) * Math.min(4, 1 + item.getItem().getCount() / 8.0);
            shred(level, core, item.getItem());
            item.discard();
        } else if (entity instanceof LivingEntity living) {
            boolean small = living.getBbWidth() * living.getBbWidth() * living.getBbHeight() < 0.35;
            if (!living.hurt(source(level, INTAKE), small ? 1000 : 6)) {
                return;
            }
            harm = small ? 0.16 : 0.07;
            if (small) {
                shred(level, core, new ItemStack(living instanceof Chicken || living instanceof Parrot ? Items.FEATHER : Items.LEATHER));
            }
        } else {
            return;
        }
        if (Config.SWALLOWING.get()) {
            core.sim.ingest(harm / tough, Config.OVERHEATING.get());
        }
    }

    /** What is left of it comes out at the back. */
    private static void shred(ServerLevel level, EngineCore core, ItemStack of) {
        Direction facing = ((EngineHost) level.getBlockEntity(core.pos())).facing();
        Vec3 centre = Vec3.atCenterOf(core.pos()), forward = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 nozzle = Surroundings.toWorld(level, centre.add(forward.scale(0.3 - EngineGeometry.of(core.spec).rear())));
        Vec3 back = Surroundings.directionToWorld(level, centre, forward).scale(-0.5);
        for (int i = 0; i < 18; i++) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, of), nozzle.x, nozzle.y, nozzle.z, 0,
                back.x + 0.15 * level.random.nextGaussian(), back.y + 0.15 * level.random.nextGaussian(), back.z + 0.15 * level.random.nextGaussian(), 1);
        }
    }

    private static void push(Entity entity, Vec3 change) {
        entity.push(change.x, change.y, change.z);
        entity.hurtMarked = true;
    }

    private static boolean canReach(ServerLevel level, Vec3 from, Entity entity) {
        return level.clip(new ClipContext(from, entity.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, entity)).getType() == HitResult.Type.MISS;
    }

    private static DamageSource source(ServerLevel level, ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type));
    }
}
