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

    public static RecipeSerializer<FoodServingRecipe> FOOD_SERVING_SERIALIZER;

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

        FOOD_SERVING_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            HearthHarvestApi.id("food_serving"),
            new RecipeSerializer<>(FoodServingRecipe.CODEC, FoodServingRecipe.STREAM_CODEC)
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
