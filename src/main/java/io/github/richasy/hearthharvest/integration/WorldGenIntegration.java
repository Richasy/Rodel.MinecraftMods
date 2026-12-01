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

    private WorldGenIntegration() {}

    public static void register() {
        if (!HearthConfigLoader.current().enableWildCropWorldGen()) {
            return;
        }
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_BEACH), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_CABBAGES);
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_ONIONS);
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_SAVANNA).or(BiomeSelectors.tag(BiomeTags.IS_BADLANDS)), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_TOMATOES);
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_FOREST), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_CARROTS);
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_TAIGA), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_POTATOES);
        BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_BEACH), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_BEETROOTS);
        BiomeModifications.addFeature(BiomeSelectors.includeByKey(Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.JUNGLE, Biomes.RIVER), GenerationStep.Decoration.VEGETAL_DECORATION, PATCH_WILD_RICE);
    }

    private static ResourceKey<PlacedFeature> placed(String path) {
        return ResourceKey.create(Registries.PLACED_FEATURE, HearthHarvestApi.id(path));
    }
}
