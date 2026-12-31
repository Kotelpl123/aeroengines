package com.aeroengines;

import com.aeroengines.sim.EngineSpec;
import com.aeroengines.sim.Tuning;
import com.aeroengines.sim.Upgrade;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * How somebody built an engine on the assembly table: kept on its item and in its block. Engines without it are as in
 * the catalogue.
 *
 * @param materials for each part item with a choice of materials, a letter for every one that went in, in the order of the
 *                  steps (see {@link com.aeroengines.sim.PartMaterial#code}); parts that are all of the usual one are left out
 * @param quality   how well the bolts were tightened, 0 to 1
 * @param upgrades  their names, see {@link Upgrade}
 */
public record EngineBuild(Map<String, String> materials, float quality, List<String> upgrades) {
    public static final Codec<EngineBuild> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("materials", Map.of()).forGetter(EngineBuild::materials),
        Codec.floatRange(0, 1).fieldOf("quality").forGetter(EngineBuild::quality),
        Codec.STRING.listOf().optionalFieldOf("upgrades", List.of()).forGetter(EngineBuild::upgrades)
    ).apply(i, EngineBuild::new));
    public static final StreamCodec<ByteBuf, EngineBuild> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8), EngineBuild::materials,
        ByteBufCodecs.FLOAT, EngineBuild::quality,
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), EngineBuild::upgrades,
        EngineBuild::new);

    /** The quality is rounded, so that engines built alike stack. */
    public EngineBuild {
        materials = Map.copyOf(materials);
        quality = Math.round(quality * 50) / 50f;
        upgrades = List.copyOf(upgrades);
    }

    public List<Upgrade> known() {
        return upgrades.stream().map(Upgrade::byId).filter(Objects::nonNull).toList();
    }

    public Tuning tuning(EngineSpec spec) {
        return Tuning.of(spec, materials, quality, known());
    }

    /** What an engine from the catalogue can do when it is built like this. */
    public static EngineSpec tune(EngineSpec spec, @Nullable EngineBuild build) {
        return build == null ? spec.base : spec.base.tuned(build.tuning(spec.base));
    }
}
