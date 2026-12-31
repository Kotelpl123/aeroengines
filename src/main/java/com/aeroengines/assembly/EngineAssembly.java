package com.aeroengines.assembly;

import com.aeroengines.ModRegistry;
import com.aeroengines.sim.Upgrade;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * How an engine is put together on the {@link AssemblyTableBlock assembly table}: which part goes in after which, and
 * what holds it. A recipe, so that data packs can change it and the game sends it to the players.
 */
public record EngineAssembly(List<Step> steps, ItemStack result) implements Recipe<RecipeInput> {
    public static final String TYPE = "engine_assembly";

    /**
     * What is done at each place of a step, in this order: first come the things under the part, then oil, then the part,
     * then what holds it.
     *
     * @param parts      what appears on the engine: names of parts of its model, see {@code assets/aeroengines/engine_parts};
     *                   the first one also names the step
     * @param ingredient the part to put in
     * @param places     in how many places
     * @param each       how many go into each
     * @param before     what goes in under the part, such as a gasket
     * @param oil        whether the place has to be oiled
     * @param fastener   what holds the part, and how many of them in each place
     */
    public record Step(List<String> parts, Ingredient ingredient, int places, int each, List<Ingredient> before, boolean oil, Fastener fastener, int fasteners) {
        private static final Codec<Step> CODEC = RecordCodecBuilder.<Step>create(i -> i.group(
            Codec.STRING.listOf(1, 16).fieldOf("parts").forGetter(Step::parts),
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Step::ingredient),
            ExtraCodecs.intRange(1, 99).optionalFieldOf("places", 1).forGetter(Step::places),
            ExtraCodecs.intRange(1, 64).optionalFieldOf("each", 1).forGetter(Step::each),
            Ingredient.CODEC_NONEMPTY.listOf(0, 4).optionalFieldOf("before", List.of()).forGetter(Step::before),
            Codec.BOOL.optionalFieldOf("oil", false).forGetter(Step::oil),
            Fastener.CODEC.optionalFieldOf("fastener", Fastener.NONE).forGetter(Step::fastener),
            ExtraCodecs.intRange(0, 32).optionalFieldOf("fasteners", 0).forGetter(Step::fasteners)).apply(i, Step::new))
            .validate(step -> (step.fastener == Fastener.NONE) != (step.fasteners == 0) || step.fastener == Fastener.THREAD && step.fasteners != 1
                ? DataResult.error(() -> "step " + step.parts + ": " + step.fasteners + " fasteners of kind " + step.fastener.getSerializedName()) : DataResult.success(step));
        private static final StreamCodec<RegistryFriendlyByteBuf, List<Ingredient>> INGREDIENTS = Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list());
        private static final StreamCodec<RegistryFriendlyByteBuf, List<String>> NAMES = ByteBufCodecs.STRING_UTF8.<RegistryFriendlyByteBuf>cast().apply(ByteBufCodecs.list());
        private static final StreamCodec<RegistryFriendlyByteBuf, Step> STREAM_CODEC = StreamCodec.of((out, step) -> {
            NAMES.encode(out, step.parts);
            Ingredient.CONTENTS_STREAM_CODEC.encode(out, step.ingredient);
            out.writeVarInt(step.places);
            out.writeVarInt(step.each);
            INGREDIENTS.encode(out, step.before);
            out.writeBoolean(step.oil);
            out.writeEnum(step.fastener);
            out.writeVarInt(step.fasteners);
        }, in -> new Step(NAMES.decode(in), Ingredient.CONTENTS_STREAM_CODEC.decode(in), in.readVarInt(), in.readVarInt(), INGREDIENTS.decode(in),
            in.readBoolean(), in.readEnum(Fastener.class), in.readVarInt()));
        /** What a finished engine still has room for. */
        public static final Step UPGRADES = new Step(List.of("upgrade"), Ingredient.EMPTY, Upgrade.MOST, 1, List.of(), false, Fastener.SCREW, 4);
        /** What is finished and takes no upgrades, such as a gearbox. */
        public static final Step DONE = new Step(List.of("upgrade"), Ingredient.EMPTY, 0, 1, List.of(), false, Fastener.NONE, 0);

        public Component name() {
            return Component.translatable("assembly.aeroengines." + parts.getFirst());
        }

        /** The part to put in, as the player should look for it. */
        public ItemStack example() {
            return example(ingredient);
        }

        public static ItemStack example(Ingredient ingredient) {
            ItemStack[] items = ingredient.getItems();
            return items.length == 0 ? ItemStack.EMPTY : items[0];
        }
    }

    /** All screws, bolts and nuts, without parts that are screwed in themselves. */
    public int fasteners() {
        return steps.stream().filter(s -> s.fastener != Fastener.THREAD).mapToInt(s -> s.places * s.fasteners).sum();
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false; // never made from a grid
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> all = NonNullList.create();
        steps.forEach(step -> all.add(step.ingredient));
        return all;
    }

    /** Not for the recipe book. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRegistry.ENGINE_ASSEMBLY_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRegistry.ENGINE_ASSEMBLY.get();
    }

    public static final class Serializer implements RecipeSerializer<EngineAssembly> {
        private static final MapCodec<EngineAssembly> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Step.CODEC.listOf().validate(steps -> steps.isEmpty() ? DataResult.error(() -> "an engine needs at least one step") : DataResult.success(steps))
                .fieldOf("steps").forGetter(EngineAssembly::steps),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(EngineAssembly::result)).apply(i, EngineAssembly::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, EngineAssembly> STREAM_CODEC = StreamCodec.composite(
            Step.STREAM_CODEC.apply(ByteBufCodecs.list()), EngineAssembly::steps, ItemStack.STREAM_CODEC, EngineAssembly::result, EngineAssembly::new);

        @Override
        public MapCodec<EngineAssembly> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, EngineAssembly> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
