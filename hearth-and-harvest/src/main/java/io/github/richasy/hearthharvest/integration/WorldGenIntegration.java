package io.github.richasy.hearthharvest.integration;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Registers overworld biome placement modifications for wild crop patches. */
public final class WorldGenIntegration {
    public static final ResourceKey<PlacedFeature> PATCH_WILD_CABBAGES = placed("patch_wild_cabbages");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_ONIONS = placed("patch_wild_onions");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_TOMATOES = placed("patch_wild_tomatoes");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_CARROTS = placed("patch_wild_carrots");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_POTATOES = placed("patch_wild_potatoes");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_BEETROOTS = placed("patch_wild_beetroots");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_RICE = placed("patch_wild_rice");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_TEA_BUSH = placed("patch_wild_tea_bush");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_CAVE_CARROTS = placed("patch_wild_cave_carrots");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_CHILI_BUSH = placed("patch_wild_chili_bush");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_CORN = placed("patch_wild_corn");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_GRAPES = placed("patch_wild_grapes");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_SOYBEANS = placed("patch_wild_soybeans");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_GARLIC = placed("patch_wild_garlic");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_SWEET_POTATOES = placed("patch_wild_sweet_potatoes");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_CUCUMBERS = placed("patch_wild_cucumbers");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_BELL_PEPPERS = placed("patch_wild_bell_peppers");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_STRAWBERRIES = placed("patch_wild_strawberries");
    public static final ResourceKey<PlacedFeature> PATCH_WILD_COFFEE_BUSH = placed("patch_wild_coffee_bush");
    public static final ResourceKey<PlacedFeature> TREES_LEMON = placed("trees_lemon");
    public static final ResourceKey<PlacedFeature> TREES_PEACH = placed("trees_peach");

    private WorldGenIntegration() {}

    public static void register() {
        if (!HearthConfigLoader.current().world().enableWildCropWorldGen()) {
            return;
        }
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_BEACH), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_CABBAGES);
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_ONIONS);
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_SAVANNA).or(BiomeSelectors.tag(BiomeTags.IS_BADLANDS)), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_TOMATOES);
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_FOREST), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_CARROTS);
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_TAIGA), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_POTATOES);
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_BEACH), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_BEETROOTS);
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.JUNGLE, Biomes.RIVER), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_RICE);
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.BIRCH_FOREST, Biomes.MEADOW),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_TEA_BUSH
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.LUSH_CAVES, Biomes.DRIPSTONE_CAVES),
            GenerationStep.Decoration.UNDERGROUND_DECORATION,
            PATCH_WILD_CAVE_CARROTS
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.CRIMSON_FOREST, Biomes.NETHER_WASTES),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_CHILI_BUSH
        );

        // Phase 3 · Overworld crops, Jungle Coffee Bush & Lemon/Peach orchard trees
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_CORN
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.FLOWER_FOREST, Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_FOREST),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_GRAPES
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.RIVER, Biomes.DARK_FOREST),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_SOYBEANS
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.MEADOW, Biomes.TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_GARLIC
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.SPARSE_JUNGLE, Biomes.JUNGLE),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_SWEET_POTATOES
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.RIVER, Biomes.MEADOW, Biomes.SWAMP, Biomes.MANGROVE_SWAMP),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_CUCUMBERS
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.FLOWER_FOREST),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_BELL_PEPPERS
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.FOREST, Biomes.FLOWER_FOREST, Biomes.MEADOW, Biomes.BIRCH_FOREST),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_STRAWBERRIES
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            PATCH_WILD_COFFEE_BUSH
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.MEADOW, Biomes.FLOWER_FOREST, Biomes.SAVANNA),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            TREES_LEMON
        );
        BiomeModifications.addFeature(
            BiomeSelectors.includeByKey(Biomes.FOREST, Biomes.FLOWER_FOREST, Biomes.CHERRY_GROVE, Biomes.MEADOW),
            GenerationStep.Decoration.VEGETAL_DECORATION,
            TREES_PEACH
        );
    }

    private static ResourceKey<PlacedFeature> placed(String path) {
        return ResourceKey.create(Registries.PLACED_FEATURE, HearthHarvestApi.id(path));
    }
}
