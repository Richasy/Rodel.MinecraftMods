package io.github.richasy.hearthharvest.content.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.richasy.hearthharvest.core.ShapelessMatcher;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** Data-driven shapeless Cooking Pot recipe supporting up to six ingredients and an optional serving container. */
public final class CookingPotRecipe implements Recipe<CookingPotRecipeInput> {
    public static final int DEFAULT_COOKING_TIME = 200;

    private final String group;
    private final List<Ingredient> ingredients;
    private final ItemStackTemplate result;
    private final Optional<ItemStackTemplate> container;
    private final float experience;
    private final int cookingTime;

    public CookingPotRecipe(
        String group,
        List<Ingredient> ingredients,
        ItemStackTemplate result,
        Optional<ItemStackTemplate> container,
        float experience,
        int cookingTime
    ) {
        this.group = group;
        this.ingredients = List.copyOf(ingredients);
        this.result = result;
        this.container = container;
        this.experience = experience;
        this.cookingTime = cookingTime;
    }

    public static final MapCodec<CookingPotRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Codec.STRING.optionalFieldOf("group", "").forGetter(CookingPotRecipe::group),
        Ingredient.CODEC.listOf(1, 6).fieldOf("ingredients").forGetter(CookingPotRecipe::ingredients),
        ItemStackTemplate.CODEC.fieldOf("result").forGetter(CookingPotRecipe::resultTemplate),
        ItemStackTemplate.CODEC.optionalFieldOf("container").forGetter(CookingPotRecipe::containerTemplate),
        Codec.FLOAT.optionalFieldOf("experience", 0.0F).forGetter(CookingPotRecipe::experience),
        Codec.INT.optionalFieldOf("cookingtime", DEFAULT_COOKING_TIME).forGetter(CookingPotRecipe::cookingTime)
    ).apply(instance, CookingPotRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CookingPotRecipe> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, CookingPotRecipe::group,
        Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), CookingPotRecipe::ingredients,
        ItemStackTemplate.STREAM_CODEC, CookingPotRecipe::resultTemplate,
        ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC), CookingPotRecipe::containerTemplate,
        ByteBufCodecs.FLOAT, CookingPotRecipe::experience,
        ByteBufCodecs.VAR_INT, CookingPotRecipe::cookingTime,
        CookingPotRecipe::new
    );

    public List<Ingredient> ingredients() {
        return ingredients;
    }

    public ItemStackTemplate resultTemplate() {
        return result;
    }

    public Optional<ItemStackTemplate> containerTemplate() {
        return container;
    }

    public ItemStack outputContainer() {
        return container.map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
    }

    public float experience() {
        return experience;
    }

    public int cookingTime() {
        return cookingTime;
    }

    @Override
    public boolean matches(CookingPotRecipeInput input, Level level) {
        return ShapelessMatcher.matchesExact(ingredients, input.ingredients(), ItemStack::isEmpty);
    }

    @Override
    public ItemStack assemble(CookingPotRecipeInput input) {
        return result.create();
    }

    @Override
    public boolean showNotification() {
        return true;
    }

    @Override
    public String group() {
        return group;
    }

    @Override
    public RecipeSerializer<CookingPotRecipe> getSerializer() {
        return HearthRecipes.COOKING_SERIALIZER;
    }

    @Override
    public RecipeType<CookingPotRecipe> getType() {
        return HearthRecipes.COOKING_TYPE;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(ingredients);
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return HearthRecipes.COOKING_BOOK_CATEGORY;
    }
}
