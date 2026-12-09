package io.github.richasy.hearthharvest.content.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.core.FermentationCalculator;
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

/**
 * Data-driven Fermentation Keg recipe supporting 1-4 shapeless ingredients, an optional base fluid item,
 * an optional serving vessel (Tankard / Glass Bottle), and a 5-tier thermal window.
 */
public final class FermentingRecipe implements Recipe<FermentingRecipeInput> {
    public static final int DEFAULT_FERMENTING_TIME = 400;

    private final String group;
    private final List<Ingredient> ingredients;
    private final Optional<Ingredient> fluidBase;
    private final ItemStackTemplate result;
    private final Optional<ItemStackTemplate> container;
    private final String minTemperature;
    private final String maxTemperature;
    private final float experience;
    private final int fermentingTime;

    public FermentingRecipe(
        String group,
        List<Ingredient> ingredients,
        Optional<Ingredient> fluidBase,
        ItemStackTemplate result,
        Optional<ItemStackTemplate> container,
        String minTemperature,
        String maxTemperature,
        float experience,
        int fermentingTime
    ) {
        this.group = group;
        this.ingredients = List.copyOf(ingredients);
        this.fluidBase = fluidBase;
        this.result = result;
        this.container = container;
        this.minTemperature = minTemperature;
        this.maxTemperature = maxTemperature;
        this.experience = experience;
        this.fermentingTime = fermentingTime;
    }

    public static final MapCodec<FermentingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Codec.STRING.optionalFieldOf("group", "").forGetter(FermentingRecipe::group),
        Ingredient.CODEC.listOf(1, 4).fieldOf("ingredients").forGetter(FermentingRecipe::ingredients),
        Ingredient.CODEC.optionalFieldOf("fluid_base").forGetter(FermentingRecipe::fluidBase),
        ItemStackTemplate.CODEC.fieldOf("result").forGetter(FermentingRecipe::resultTemplate),
        ItemStackTemplate.CODEC.optionalFieldOf("container").forGetter(FermentingRecipe::containerTemplate),
        Codec.STRING.optionalFieldOf("min_temperature", "ambient").forGetter(FermentingRecipe::minTemperatureName),
        Codec.STRING.optionalFieldOf("max_temperature", "ambient").forGetter(FermentingRecipe::maxTemperatureName),
        Codec.FLOAT.optionalFieldOf("experience", 0.5F).forGetter(FermentingRecipe::experience),
        Codec.INT.optionalFieldOf("fermenting_time", DEFAULT_FERMENTING_TIME).forGetter(FermentingRecipe::fermentingTime)
    ).apply(instance, FermentingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FermentingRecipe> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public FermentingRecipe decode(RegistryFriendlyByteBuf buf) {
            String group = ByteBufCodecs.STRING_UTF8.decode(buf);
            List<Ingredient> ingredients = Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf);
            Optional<Ingredient> fluidBase = ByteBufCodecs.optional(Ingredient.CONTENTS_STREAM_CODEC).decode(buf);
            ItemStackTemplate result = ItemStackTemplate.STREAM_CODEC.decode(buf);
            Optional<ItemStackTemplate> container = ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC).decode(buf);
            String minTemp = ByteBufCodecs.STRING_UTF8.decode(buf);
            String maxTemp = ByteBufCodecs.STRING_UTF8.decode(buf);
            float exp = ByteBufCodecs.FLOAT.decode(buf);
            int time = ByteBufCodecs.VAR_INT.decode(buf);
            return new FermentingRecipe(group, ingredients, fluidBase, result, container, minTemp, maxTemp, exp, time);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, FermentingRecipe recipe) {
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.group);
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, recipe.ingredients);
            ByteBufCodecs.optional(Ingredient.CONTENTS_STREAM_CODEC).encode(buf, recipe.fluidBase);
            ItemStackTemplate.STREAM_CODEC.encode(buf, recipe.result);
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC).encode(buf, recipe.container);
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.minTemperature);
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.maxTemperature);
            ByteBufCodecs.FLOAT.encode(buf, recipe.experience);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.fermentingTime);
        }
    };

    public List<Ingredient> ingredients() {
        return ingredients;
    }

    public Optional<Ingredient> fluidBase() {
        return fluidBase;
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

    public String minTemperatureName() {
        return minTemperature;
    }

    public String maxTemperatureName() {
        return maxTemperature;
    }

    public ThermalTier minThermalTier() {
        return ThermalTier.fromName(minTemperature);
    }

    public ThermalTier maxThermalTier() {
        return ThermalTier.fromName(maxTemperature);
    }

    public float experience() {
        return experience;
    }

    public int fermentingTime() {
        return fermentingTime;
    }

    /** Returns true if ingredients and optional base fluid match (ignoring current temperature so the HUD can explain stalls). */
    public boolean matchesIngredients(FermentingRecipeInput input) {
        if (fluidBase.isPresent()) {
            if (input.fluidBase().isEmpty() || !fluidBase.get().test(input.fluidBase())) {
                return false;
            }
        } else if (!input.fluidBase().isEmpty()) {
            return false;
        }
        return ShapelessMatcher.matchesExact(ingredients, input.ingredients(), ItemStack::isEmpty);
    }

    /** Returns true when {@code tier} falls within this recipe's allowed thermal window. */
    public boolean acceptsTemperature(ThermalTier tier) {
        return FermentationCalculator.isTemperatureCompatible(tier, minThermalTier(), maxThermalTier());
    }

    @Override
    public boolean matches(FermentingRecipeInput input, Level level) {
        return matchesIngredients(input);
    }

    @Override
    public ItemStack assemble(FermentingRecipeInput input) {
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
    public RecipeSerializer<FermentingRecipe> getSerializer() {
        return HearthRecipes.FERMENTING_SERIALIZER;
    }

    @Override
    public RecipeType<FermentingRecipe> getType() {
        return HearthRecipes.FERMENTING_TYPE;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(ingredients);
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return HearthRecipes.FERMENTING_BOOK_CATEGORY;
    }
}
