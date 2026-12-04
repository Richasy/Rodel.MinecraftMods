package io.github.richasy.hearthharvest.content.recipe;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/** Custom recipe type, serializer, and recipe book category registrations. */
public final class HearthRecipes {
    public static RecipeType<CookingPotRecipe> COOKING_TYPE;
    public static RecipeSerializer<CookingPotRecipe> COOKING_SERIALIZER;
    public static RecipeBookCategory COOKING_BOOK_CATEGORY;

    public static RecipeType<CuttingBoardRecipe> CUTTING_TYPE;
    public static RecipeSerializer<CuttingBoardRecipe> CUTTING_SERIALIZER;
    public static RecipeBookCategory CUTTING_BOOK_CATEGORY;

    public static RecipeType<FermentingRecipe> FERMENTING_TYPE;
    public static RecipeSerializer<FermentingRecipe> FERMENTING_SERIALIZER;
    public static RecipeBookCategory FERMENTING_BOOK_CATEGORY;

    public static RecipeType<KettleRecipe> KETTLE_TYPE;
    public static RecipeSerializer<KettleRecipe> KETTLE_SERIALIZER;
    public static RecipeBookCategory KETTLE_BOOK_CATEGORY;

    public static RecipeSerializer<FoodServingRecipe> FOOD_SERVING_SERIALIZER;
    public static RecipeSerializer<CopperCupPouringRecipe> COPPER_CUP_POURING_SERIALIZER;
    public static RecipeSerializer<FoodSeasoningRecipe> FOOD_SEASONING_SERIALIZER;

    private HearthRecipes() {}

    public static void register() {
        COOKING_TYPE = registerType("cooking");
        COOKING_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            HearthHarvestApi.id("cooking"),
            new RecipeSerializer<>(CookingPotRecipe.CODEC, CookingPotRecipe.STREAM_CODEC)
        );
        COOKING_BOOK_CATEGORY = Registry.register(
            BuiltInRegistries.RECIPE_BOOK_CATEGORY,
            HearthHarvestApi.id("cooking"),
            new RecipeBookCategory()
        );

        CUTTING_TYPE = registerType("cutting");
        CUTTING_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            HearthHarvestApi.id("cutting"),
            new RecipeSerializer<>(CuttingBoardRecipe.CODEC, CuttingBoardRecipe.STREAM_CODEC)
        );
        CUTTING_BOOK_CATEGORY = Registry.register(
            BuiltInRegistries.RECIPE_BOOK_CATEGORY,
            HearthHarvestApi.id("cutting"),
            new RecipeBookCategory()
        );

        FERMENTING_TYPE = registerType("fermenting");
        FERMENTING_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            HearthHarvestApi.id("fermenting"),
            new RecipeSerializer<>(FermentingRecipe.CODEC, FermentingRecipe.STREAM_CODEC)
        );
        FERMENTING_BOOK_CATEGORY = Registry.register(
            BuiltInRegistries.RECIPE_BOOK_CATEGORY,
            HearthHarvestApi.id("fermenting"),
            new RecipeBookCategory()
        );

        KETTLE_TYPE = registerType("kettle_brewing");
        KETTLE_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            HearthHarvestApi.id("kettle_brewing"),
            new RecipeSerializer<>(KettleRecipe.CODEC, KettleRecipe.STREAM_CODEC)
        );
        KETTLE_BOOK_CATEGORY = Registry.register(
            BuiltInRegistries.RECIPE_BOOK_CATEGORY,
            HearthHarvestApi.id("kettle_brewing"),
            new RecipeBookCategory()
        );

        FOOD_SERVING_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            HearthHarvestApi.id("food_serving"),
            new RecipeSerializer<>(FoodServingRecipe.CODEC, FoodServingRecipe.STREAM_CODEC)
        );

        COPPER_CUP_POURING_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            HearthHarvestApi.id("copper_cup_pouring"),
            new RecipeSerializer<>(CopperCupPouringRecipe.CODEC, CopperCupPouringRecipe.STREAM_CODEC)
        );

        FOOD_SEASONING_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            HearthHarvestApi.id("food_seasoning"),
            new RecipeSerializer<>(FoodSeasoningRecipe.CODEC, FoodSeasoningRecipe.STREAM_CODEC)
        );
    }

    private static <T extends Recipe<?>> RecipeType<T> registerType(String path) {
        Identifier id = HearthHarvestApi.id(path);
        return Registry.register(BuiltInRegistries.RECIPE_TYPE, id, new RecipeType<T>() {
            @Override
            public String toString() {
                return id.toString();
            }
        });
    }
}
