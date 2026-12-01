package io.github.richasy.hearthharvest.content.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Data-driven Cutting Board recipe mapping a placed item + tool to one or more rolled outputs. */
public final class CuttingBoardRecipe implements Recipe<CuttingBoardRecipeInput> {
    private final String group;
    private final Ingredient ingredient;
    private final Ingredient tool;
    private final List<ChanceResult> results;
    private final Optional<Identifier> sound;

    public CuttingBoardRecipe(
        String group,
        Ingredient ingredient,
        Ingredient tool,
        List<ChanceResult> results,
        Optional<Identifier> sound
    ) {
        this.group = group;
        this.ingredient = ingredient;
        this.tool = tool;
        this.results = List.copyOf(results);
        this.sound = sound;
    }

    public static final MapCodec<CuttingBoardRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Codec.STRING.optionalFieldOf("group", "").forGetter(CuttingBoardRecipe::group),
        Ingredient.CODEC.fieldOf("ingredient").forGetter(CuttingBoardRecipe::ingredient),
        Ingredient.CODEC.fieldOf("tool").forGetter(CuttingBoardRecipe::tool),
        ChanceResult.CODEC.listOf(1, 4).fieldOf("result").forGetter(CuttingBoardRecipe::results),
        Identifier.CODEC.optionalFieldOf("sound").forGetter(CuttingBoardRecipe::sound)
    ).apply(instance, CuttingBoardRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CuttingBoardRecipe> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, CuttingBoardRecipe::group,
        Ingredient.CONTENTS_STREAM_CODEC, CuttingBoardRecipe::ingredient,
        Ingredient.CONTENTS_STREAM_CODEC, CuttingBoardRecipe::tool,
        ChanceResult.STREAM_CODEC.apply(ByteBufCodecs.list()), CuttingBoardRecipe::results,
        ByteBufCodecs.optional(Identifier.STREAM_CODEC), CuttingBoardRecipe::sound,
        CuttingBoardRecipe::new
    );

    public Ingredient ingredient() {
        return ingredient;
    }

    public Ingredient tool() {
        return tool;
    }

    public List<ChanceResult> results() {
        return results;
    }

    public Optional<Identifier> sound() {
        return sound;
    }

    public List<ItemStack> rollResults(RandomSource random, int fortuneLevel) {
        List<ItemStack> outputs = new ArrayList<>();
        for (ChanceResult entry : results) {
            ItemStack rolled = entry.rollOutput(random, fortuneLevel);
            if (!rolled.isEmpty()) {
                outputs.add(rolled);
            }
        }
        return outputs;
    }

    @Override
    public boolean matches(CuttingBoardRecipeInput input, Level level) {
        return ingredient.test(input.boardItem()) && tool.test(input.tool());
    }

    @Override
    public ItemStack assemble(CuttingBoardRecipeInput input) {
        return results.isEmpty() ? ItemStack.EMPTY : results.getFirst().item().create();
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return group;
    }

    @Override
    public RecipeSerializer<CuttingBoardRecipe> getSerializer() {
        return HearthRecipes.CUTTING_SERIALIZER;
    }

    @Override
    public RecipeType<CuttingBoardRecipe> getType() {
        return HearthRecipes.CUTTING_TYPE;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(List.of(ingredient, tool));
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return HearthRecipes.CUTTING_BOOK_CATEGORY;
    }
}
