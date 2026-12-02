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

/**
 * Data-driven Kettle tea &amp; coffee brewing recipe supporting 1-2 steeping ingredients,
 * optional water consumption, and a serving vessel (default Glass Bottle).
 */
public final class KettleRecipe implements Recipe<KettleRecipeInput> {
    public static final int DEFAULT_BREWING_TIME = 160;

    private final String group;
    private final List<Ingredient> ingredients;
    private final boolean needWater;
    private final ItemStackTemplate result;
    private final Optional<ItemStackTemplate> container;
    private final float experience;
    private final int brewingTime;

    public KettleRecipe(
        String group,
        List<Ingredient> ingredients,
        boolean needWater,
        ItemStackTemplate result,
        Optional<ItemStackTemplate> container,
        float experience,
        int brewingTime
    ) {
        this.group = group;
        this.ingredients = List.copyOf(ingredients);
        this.needWater = needWater;
        this.result = result;
        this.container = container;
        this.experience = experience;
        this.brewingTime = brewingTime;
    }

    public static final MapCodec<KettleRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Codec.STRING.optionalFieldOf("group", "").forGetter(KettleRecipe::group),
        Ingredient.CODEC.listOf(1, 2).fieldOf("ingredients").forGetter(KettleRecipe::ingredients),
        Codec.BOOL.optionalFieldOf("need_water", true).forGetter(KettleRecipe::needWater),
        ItemStackTemplate.CODEC.fieldOf("result").forGetter(KettleRecipe::resultTemplate),
        ItemStackTemplate.CODEC.optionalFieldOf("container").forGetter(KettleRecipe::containerTemplate),
        Codec.FLOAT.optionalFieldOf("experience", 0.35F).forGetter(KettleRecipe::experience),
        Codec.INT.optionalFieldOf("brewing_time", DEFAULT_BREWING_TIME).forGetter(KettleRecipe::brewingTime)
    ).apply(instance, KettleRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, KettleRecipe> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public KettleRecipe decode(RegistryFriendlyByteBuf buf) {
            String group = ByteBufCodecs.STRING_UTF8.decode(buf);
            List<Ingredient> ingredients = Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf);
            boolean needWater = ByteBufCodecs.BOOL.decode(buf);
            ItemStackTemplate result = ItemStackTemplate.STREAM_CODEC.decode(buf);
            Optional<ItemStackTemplate> container = ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC).decode(buf);
            float exp = ByteBufCodecs.FLOAT.decode(buf);
            int time = ByteBufCodecs.VAR_INT.decode(buf);
            return new KettleRecipe(group, ingredients, needWater, result, container, exp, time);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, KettleRecipe recipe) {
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.group);
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, recipe.ingredients);
            ByteBufCodecs.BOOL.encode(buf, recipe.needWater);
            ItemStackTemplate.STREAM_CODEC.encode(buf, recipe.result);
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC).encode(buf, recipe.container);
            ByteBufCodecs.FLOAT.encode(buf, recipe.experience);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.brewingTime);
        }
    };

    public List<Ingredient> ingredients() {
        return ingredients;
    }

    public boolean needWater() {
        return needWater;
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

    public int brewingTime() {
        return brewingTime;
    }

    @Override
    public boolean matches(KettleRecipeInput input, Level level) {
        if (needWater && !input.hasWater()) {
            return false;
        }
        return ShapelessMatcher.matchesExact(ingredients, input.ingredients(), ItemStack::isEmpty);
    }

    @Override
    public ItemStack assemble(KettleRecipeInput input) {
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
    public RecipeSerializer<KettleRecipe> getSerializer() {
        return HearthRecipes.KETTLE_SERIALIZER;
    }

    @Override
    public RecipeType<KettleRecipe> getType() {
        return HearthRecipes.KETTLE_TYPE;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(ingredients);
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return HearthRecipes.KETTLE_BOOK_CATEGORY;
    }
}
