package com.aeroengines;

import com.aeroengines.sim.EngineSim;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What an engine item remembers of its life: condition, starter charge, what is left of a propellant grain or xenon, how much
 * oil is in it and how old that is, all 0..1, and how long it has run [h].
 */
public record EngineWear(float condition, float starter, float charge, float oil, float oilAge, float hours) {
    public static final Codec<EngineWear> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.floatRange(0, 1).fieldOf("condition").forGetter(EngineWear::condition),
        Codec.floatRange(0, 1).fieldOf("starter").forGetter(EngineWear::starter),
        Codec.floatRange(0, 1).optionalFieldOf("charge", 0f).forGetter(EngineWear::charge),
        // engines from before there was oil are full of it
        Codec.floatRange(0, 1).optionalFieldOf("oil", 1f).forGetter(EngineWear::oil),
        Codec.floatRange(0, 1).optionalFieldOf("oil_age", 0f).forGetter(EngineWear::oilAge),
        Codec.floatRange(0, Float.MAX_VALUE).optionalFieldOf("hours", 0f).forGetter(EngineWear::hours)
    ).apply(i, EngineWear::new));
    public static final StreamCodec<ByteBuf, EngineWear> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.FLOAT, EngineWear::condition,
        ByteBufCodecs.FLOAT, EngineWear::starter,
        ByteBufCodecs.FLOAT, EngineWear::charge,
        ByteBufCodecs.FLOAT, EngineWear::oil,
        ByteBufCodecs.FLOAT, EngineWear::oilAge,
        ByteBufCodecs.FLOAT, EngineWear::hours,
        EngineWear::new);
    public static final EngineWear NEW = new EngineWear(1, 1, 0, 1, 0, 0);

    /** Rounded to whole percent, so that engines used alike are alike. */
    public static EngineWear of(double condition, double starter, double charge) {
        return new EngineWear(percent(condition), percent(starter), percent(charge), 1, 0, 0);
    }

    public static EngineWear of(EngineSim sim) {
        return of(sim.condition, sim.starter, sim.charge).withOil(sim.oil.level, sim.oil.age).withHours(sim.seconds / 3600);
    }

    public EngineWear withOil(double level, double age) {
        return new EngineWear(condition, starter, charge, percent(level), percent(age), hours);
    }

    public EngineWear withHours(double hours) {
        return new EngineWear(condition, starter, charge, oil, oilAge, Math.round(hours * 100) / 100f);
    }

    public EngineWear withCondition(double condition) {
        return new EngineWear(percent(condition), starter, charge, oil, oilAge, hours);
    }

    private static float percent(double share) {
        return Math.round(share * 100) / 100f;
    }

    public boolean isNew() {
        return equals(NEW);
    }

    public void applyTo(EngineSim sim) {
        sim.condition = condition;
        sim.starter = starter;
        sim.charge = charge;
        sim.oil.level = oil;
        sim.oil.age = oilAge;
        sim.seconds = hours * 3600.0;
        if (condition <= 0) {
            sim.phase = EngineSim.Phase.FAILED;
        }
    }
}
