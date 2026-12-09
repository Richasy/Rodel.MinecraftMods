package dev.richasy.terravista.upstream.data.worldgen.preset;

import java.util.Map;
import java.util.ArrayList;
import java.util.List;

import dev.richasy.terravista.upstream.data.worldgen.preset.settings.MiscellaneousSettings;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.registries.FTFRegistries;
import dev.richasy.terravista.upstream.world.worldgen.biome.modifier.BiomeModifier;
import dev.richasy.terravista.upstream.world.worldgen.biome.modifier.BiomeModifiers;
import dev.richasy.terravista.upstream.world.worldgen.biome.modifier.Filter;
import dev.richasy.terravista.upstream.world.worldgen.biome.modifier.Order;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.placement.VegetationPlacements;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import dev.richasy.terravista.upstream.FTFCommon;
import dev.richasy.terravista.TerraVista;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology.Habitat;
import dev.richasy.terravista.worldgen.nature.NaturalBiomes;

//TODO organize all of this stuff cause god damn
public class PresetBiomeModifierData {
	public static final ResourceKey<BiomeModifier> ADD_EROSION = createKey("add_erosion");
	public static final ResourceKey<BiomeModifier> ADD_SNOW_PROCESSING = createKey("add_snow_processing");
	public static final ResourceKey<BiomeModifier> ADD_SWAMP_SURFACE = createKey("add_swamp_surface");

	public static final ResourceKey<BiomeModifier> REPLACE_PLAINS_TREES = createKey("replace_plains_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_FOREST_TREES = createKey("replace_forest_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_FLOWER_FOREST_TREES = createKey("replace_flower_forest_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_BIRCH_TREES = createKey("replace_birch_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_DARK_FOREST_TREES = createKey("replace_dark_forest_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_SAVANNA_TREES = createKey("replace_savanna_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_SWAMP_TREES = createKey("replace_swamp_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_MEADOW_TREES = createKey("replace_meadow_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_FIR_TREES = createKey("replace_fir_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_WINDSWEPT_HILLS_FIR_TREES = createKey("replace_windswept_hills_fir_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_PINE_TREES = createKey("replace_pine_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_SPRUCE_TREES = createKey("replace_spruce_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_SPRUCE_TUNDRA_TREES = createKey("replace_spruce_tundra_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_REDWOOD_TREES = createKey("replace_redwood_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_JUNGLE_TREES = createKey("replace_jungle_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_JUNGLE_EDGE_TREES = createKey("replace_jungle_edge_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_BADLANDS_TREES = createKey("replace_badlands_trees");
	public static final ResourceKey<BiomeModifier> REPLACE_WOODED_BADLANDS_TREES = createKey("replace_wooded_badlands_trees");

	public static final ResourceKey<BiomeModifier> ADD_MARSH_BUSH = createKey("add_marsh_bush");
	public static final ResourceKey<BiomeModifier> ADD_PLAINS_BUSH = createKey("add_plains_bush");
	public static final ResourceKey<BiomeModifier> ADD_STEPPE_BUSH = createKey("add_stepps_bush");
	public static final ResourceKey<BiomeModifier> ADD_COLD_STEPPE_BUSH = createKey("add_cold_steppe_bush");
	public static final ResourceKey<BiomeModifier> ADD_TAIGA_SCRUB_BUSH = createKey("add_taiga_scrub_bush");

	public static final ResourceKey<BiomeModifier> ADD_FOREST_GRASS = createKey("add_forest_grass");
	public static final ResourceKey<BiomeModifier> ADD_BIRCH_FOREST_GRASS = createKey("add_birch_forest_grass");
	public static final ResourceKey<BiomeModifier> ADD_RIVER_GASKET = createKey("add_river_gasket");

	public static void bootstrap(Preset preset, BootstrapContext<BiomeModifier> ctx) {
		MiscellaneousSettings miscellaneous = preset.miscellaneous();
		HolderGetter<PlacedFeature> placedFeatures = ctx.lookup(Registries.PLACED_FEATURE);
		HolderGetter<Biome> biomes = ctx.lookup(Registries.BIOME);
		HolderSet<Biome> swamps = biomeSet(biomes, List.of(Biomes.SWAMP),
				Habitat.REED_MARSH, Habitat.ESTUARY_MARSH, Habitat.FEN_MEADOW, Habitat.FLOODPLAIN_WOODLAND);
		HolderSet<Biome> plains = biomeSet(biomes, List.of(Biomes.RIVER, Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS),
				Habitat.VALLEY_MEADOW, Habitat.WARM_MEADOW, Habitat.COASTAL_HEATH, Habitat.SEMIARID_STEPPE);
		HolderSet<Biome> forests = biomeSet(biomes, List.of(Biomes.FOREST),
				Habitat.MIXED_WOODLAND);
		HolderSet<Biome> flowerForests = biomeSet(biomes, List.of(Biomes.FOREST, Biomes.FLOWER_FOREST));
		HolderSet<Biome> birchForests = biomeSet(biomes, List.of(Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST),
				Habitat.BIRCH_UPLANDS);
		HolderSet<Biome> darkForests = biomeSet(biomes, List.of(Biomes.DARK_FOREST));
		HolderSet<Biome> savannas = biomeSet(biomes, List.of(Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU),
				Habitat.GOLDEN_SAVANNA, Habitat.DRY_SCRUBLAND);
		HolderSet<Biome> meadows = biomeSet(biomes, List.of(Biomes.MEADOW),
				Habitat.WILDFLOWER_MEADOW, Habitat.ALPINE_MEADOW);
		HolderSet<Biome> firForests = biomeSet(biomes, List.of(Biomes.GROVE, Biomes.WINDSWEPT_FOREST));
		HolderSet<Biome> windsweptHills = biomeSet(biomes, List.of(Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS),
				Habitat.ROCKY_UPLANDS, Habitat.LIMESTONE_HILLS, Habitat.GORGE_SLOPES);
		HolderSet<Biome> pineForests = biomeSet(biomes, List.of(Biomes.TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA),
				Habitat.MISTY_WOODLAND);
		HolderSet<Biome> spruceForests = biomeSet(biomes, List.of(Biomes.SNOWY_TAIGA),
				Habitat.SNOWY_PINE_WOODS);
		HolderSet<Biome> spruceTundras = biomeSet(biomes, List.of(Biomes.SNOWY_PLAINS),
				Habitat.SNOWY_CLEARING);
		HolderSet<Biome> redwoodForests = biomeSet(biomes, List.of(Biomes.OLD_GROWTH_PINE_TAIGA),
				Habitat.PINE_FOOTHILLS);
		HolderSet<Biome> jungles = biomeSet(biomes, List.of(Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE),
				Habitat.MONSOON_FOREST);
		HolderSet<Biome> jungleEdges = biomeSet(biomes, List.of(Biomes.SPARSE_JUNGLE),
				Habitat.TROPICAL_WOODLAND);
		HolderSet<Biome> badlands = biomeSet(biomes, List.of(Biomes.WINDSWEPT_SAVANNA),
				Habitat.PAINTED_MESA);
		HolderSet<Biome> woodedBadlands = biomeSet(biomes, List.of(Biomes.WOODED_BADLANDS));

		HolderSet<Biome> marshBushBiomes = biomeSet(biomes, List.of(),
				Habitat.REED_MARSH, Habitat.ESTUARY_MARSH, Habitat.FEN_MEADOW);
		HolderSet<Biome> plainsBushBiomes = biomeSet(biomes, List.of(Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.WINDSWEPT_HILLS, Biomes.MEADOW),
				Habitat.BIRCH_UPLANDS, Habitat.VALLEY_MEADOW, Habitat.WARM_MEADOW, Habitat.WILDFLOWER_MEADOW, Habitat.CLOVER_PRAIRIE, Habitat.COASTAL_HEATH);
		HolderSet<Biome> steppeBushBiomes = biomeSet(biomes, List.of(Biomes.SAVANNA, Biomes.WINDSWEPT_SAVANNA, Biomes.SAVANNA_PLATEAU),
				Habitat.GOLDEN_SAVANNA, Habitat.DRY_SCRUBLAND, Habitat.SEMIARID_STEPPE, Habitat.HIGHLAND_STEPPE_PLATEAU);
		HolderSet<Biome> coldSteppeBiomes = biomeSet(biomes, List.of(),
				Habitat.SUBALPINE_HEATH);
		HolderSet<Biome> taigaScrubBiomes = biomeSet(biomes, List.of(Biomes.SNOWY_PLAINS, Biomes.TAIGA, Biomes.WINDSWEPT_FOREST, Biomes.WINDSWEPT_GRAVELLY_HILLS),
				Habitat.SNOWY_CLEARING, Habitat.SNOWY_PINE_WOODS, Habitat.PINE_FOOTHILLS, Habitat.ROCKY_UPLANDS, Habitat.LIMESTONE_HILLS);

		HolderSet<Biome> forestsWithGrass = biomeSet(biomes, List.of(Biomes.FOREST, Biomes.DARK_FOREST),
				Habitat.MIXED_WOODLAND, Habitat.FLOODPLAIN_WOODLAND);

		if(miscellaneous.customBiomeFeatures) {
			ctx.register(REPLACE_PLAINS_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, plains, Map.of(
					VegetationPlacements.TREES_PLAINS, PresetPlacedFeatures.PLAINS_TREES,
					terravistaFeature("trees_valley_meadow"), PresetPlacedFeatures.PLAINS_TREES,
					terravistaFeature("trees_warm_meadow"), PresetPlacedFeatures.PLAINS_TREES
			)));
			ctx.register(REPLACE_FOREST_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, forests, Map.of(
					ResourceKey.create(Registries.PLACED_FEATURE, net.minecraft.resources.Identifier.withDefaultNamespace("trees_birch_and_oak_leaf_litter")), PresetPlacedFeatures.FOREST_TREES,
					terravistaFeature("trees_mixed_woodland"), PresetPlacedFeatures.FOREST_TREES
			)));
			ctx.register(REPLACE_FLOWER_FOREST_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, flowerForests, Map.of(
					VegetationPlacements.TREES_FLOWER_FOREST, PresetPlacedFeatures.FLOWER_FOREST_TREES
			)));
			ctx.register(REPLACE_BIRCH_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, birchForests, Map.of(
					VegetationPlacements.TREES_BIRCH, PresetPlacedFeatures.BIRCH_TREES,
					VegetationPlacements.BIRCH_TALL, PresetPlacedFeatures.BIRCH_TREES,
					terravistaFeature("trees_birch_uplands"), PresetPlacedFeatures.BIRCH_TREES
			)));
			ctx.register(REPLACE_DARK_FOREST_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, darkForests, Map.of(
					VegetationPlacements.DARK_FOREST_VEGETATION, PresetPlacedFeatures.DARK_FOREST_TREES
			)));
			ctx.register(REPLACE_SAVANNA_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, savannas, Map.of(
					VegetationPlacements.TREES_SAVANNA, PresetPlacedFeatures.SAVANNA_TREES,
					terravistaFeature("trees_golden_savanna"), PresetPlacedFeatures.SAVANNA_TREES,
					terravistaFeature("trees_dry_scrubland"), PresetPlacedFeatures.SAVANNA_TREES
			)));
			ctx.register(REPLACE_SWAMP_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, swamps, Map.of(
					VegetationPlacements.TREES_SWAMP, PresetPlacedFeatures.SWAMP_TREES,
					terravistaFeature("trees_floodplain_woodland"), PresetPlacedFeatures.SWAMP_TREES,
					terravistaFeature("trees_reed_marsh"), PresetPlacedFeatures.SWAMP_TREES,
					terravistaFeature("trees_estuary_marsh"), PresetPlacedFeatures.SWAMP_TREES
			)));
			ctx.register(REPLACE_MEADOW_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, meadows, Map.of(
					VegetationPlacements.TREES_MEADOW, PresetPlacedFeatures.MEADOW_TREES
			)));
			ctx.register(REPLACE_FIR_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, firForests, Map.of(
					VegetationPlacements.TREES_GROVE, PresetPlacedFeatures.FIR_TREES,
					VegetationPlacements.TREES_WINDSWEPT_FOREST, PresetPlacedFeatures.FIR_TREES
			)));
			ctx.register(REPLACE_WINDSWEPT_HILLS_FIR_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, windsweptHills, Map.of(
					VegetationPlacements.TREES_WINDSWEPT_HILLS, PresetPlacedFeatures.WINDSWEPT_HILLS_FIR_TREES
			)));
			ctx.register(REPLACE_PINE_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, pineForests, Map.of(
					VegetationPlacements.TREES_TAIGA, PresetPlacedFeatures.PINE_TREES,
					VegetationPlacements.TREES_OLD_GROWTH_SPRUCE_TAIGA, PresetPlacedFeatures.PINE_TREES,
					terravistaFeature("trees_misty_woodland"), PresetPlacedFeatures.PINE_TREES
			)));
			ctx.register(REPLACE_SPRUCE_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, spruceForests, Map.of(
					VegetationPlacements.TREES_TAIGA, PresetPlacedFeatures.SPRUCE_TREES,
					terravistaFeature("trees_snowy_pine_woods"), PresetPlacedFeatures.SPRUCE_TREES
			)));
			ctx.register(REPLACE_SPRUCE_TUNDRA_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, spruceTundras, Map.of(
					VegetationPlacements.TREES_SNOWY, PresetPlacedFeatures.SPRUCE_TUNDRA_TREES,
					terravistaFeature("trees_snowy_clearing"), PresetPlacedFeatures.SPRUCE_TUNDRA_TREES
			)));
			ctx.register(REPLACE_REDWOOD_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, redwoodForests, Map.of(
					VegetationPlacements.TREES_OLD_GROWTH_PINE_TAIGA, PresetPlacedFeatures.REDWOOD_TREES,
					terravistaFeature("trees_pine_foothills"), PresetPlacedFeatures.REDWOOD_TREES
			)));
			ctx.register(REPLACE_JUNGLE_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, jungles, Map.of(
					VegetationPlacements.TREES_JUNGLE, PresetPlacedFeatures.JUNGLE_TREES,
					VegetationPlacements.BAMBOO_VEGETATION, PresetPlacedFeatures.JUNGLE_TREES,
					terravistaFeature("trees_monsoon_forest"), PresetPlacedFeatures.JUNGLE_TREES
			)));
			ctx.register(REPLACE_JUNGLE_EDGE_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, jungleEdges, Map.of(
					VegetationPlacements.TREES_SPARSE_JUNGLE, PresetPlacedFeatures.JUNGLE_EDGE_TREES,
					terravistaFeature("trees_tropical_woodland"), PresetPlacedFeatures.JUNGLE_EDGE_TREES
			)));
			ctx.register(REPLACE_BADLANDS_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, badlands, Map.of(
					VegetationPlacements.TREES_BADLANDS, PresetPlacedFeatures.BADLANDS_TREES,
					VegetationPlacements.TREES_WINDSWEPT_SAVANNA, PresetPlacedFeatures.BADLANDS_TREES,
					terravistaFeature("trees_painted_mesa"), PresetPlacedFeatures.BADLANDS_TREES
			)));
			ctx.register(REPLACE_WOODED_BADLANDS_TREES, BiomeModifiers.replace(GenerationStep.Decoration.VEGETAL_DECORATION, woodedBadlands, Map.of(
					VegetationPlacements.TREES_BADLANDS, PresetPlacedFeatures.WOODED_BADLANDS_TREES
			)));

			// We keep these here because prepend/append still rely on Holders!
			ctx.register(ADD_MARSH_BUSH, prepend(GenerationStep.Decoration.VEGETAL_DECORATION, Filter.Behavior.WHITELIST, marshBushBiomes, placedFeatures.getOrThrow(PresetPlacedFeatures.MARSH_BUSH)));
			ctx.register(ADD_PLAINS_BUSH, prepend(GenerationStep.Decoration.VEGETAL_DECORATION, Filter.Behavior.WHITELIST, plainsBushBiomes, placedFeatures.getOrThrow(PresetPlacedFeatures.PLAINS_BUSH)));
			ctx.register(ADD_STEPPE_BUSH, prepend(GenerationStep.Decoration.VEGETAL_DECORATION, Filter.Behavior.WHITELIST, steppeBushBiomes, placedFeatures.getOrThrow(PresetPlacedFeatures.STEPPE_BUSH)));
			ctx.register(ADD_COLD_STEPPE_BUSH, prepend(GenerationStep.Decoration.VEGETAL_DECORATION, Filter.Behavior.WHITELIST, coldSteppeBiomes, placedFeatures.getOrThrow(PresetPlacedFeatures.COLD_STEPPE_BUSH)));
			ctx.register(ADD_TAIGA_SCRUB_BUSH, prepend(GenerationStep.Decoration.VEGETAL_DECORATION, Filter.Behavior.WHITELIST, taigaScrubBiomes, placedFeatures.getOrThrow(PresetPlacedFeatures.TAIGA_SCRUB_BUSH)));

			ctx.register(ADD_FOREST_GRASS, prepend(GenerationStep.Decoration.VEGETAL_DECORATION, Filter.Behavior.WHITELIST, forestsWithGrass, placedFeatures.getOrThrow(PresetPlacedFeatures.FOREST_GRASS)));
			ctx.register(ADD_BIRCH_FOREST_GRASS, prepend(GenerationStep.Decoration.VEGETAL_DECORATION, Filter.Behavior.WHITELIST, birchForests, placedFeatures.getOrThrow(PresetPlacedFeatures.BIRCH_FOREST_GRASS)));
		}

		if(miscellaneous.erosionDecorator) {
			ctx.register(ADD_EROSION, prepend(GenerationStep.Decoration.RAW_GENERATION, placedFeatures.getOrThrow(PresetPlacedFeatures.ERODE)));
		}
		if(miscellaneous.naturalSnowDecorator || miscellaneous.smoothLayerDecorator) {
			ctx.register(ADD_SNOW_PROCESSING, append(GenerationStep.Decoration.TOP_LAYER_MODIFICATION, placedFeatures.getOrThrow(PresetPlacedFeatures.DECORATE_SNOW)));
		}

		ctx.register(ADD_SWAMP_SURFACE, prepend(GenerationStep.Decoration.RAW_GENERATION, Filter.Behavior.WHITELIST, swamps, placedFeatures.getOrThrow(PresetPlacedFeatures.SWAMP_SURFACE)));

		ctx.register(ADD_RIVER_GASKET, prepend(GenerationStep.Decoration.RAW_GENERATION, placedFeatures.getOrThrow(PresetPlacedFeatures.RIVER_GASKET)));
	}

	@SafeVarargs
	private static BiomeModifier prepend(GenerationStep.Decoration step, Holder<PlacedFeature>... features) {
		return BiomeModifiers.add(Order.PREPEND, step, HolderSet.direct(features));
	}

	@SafeVarargs
	private static BiomeModifier prepend(GenerationStep.Decoration step, Filter.Behavior filterBehavior, HolderSet<Biome> biomes, Holder<PlacedFeature>... features) {
		return BiomeModifiers.add(Order.PREPEND, step, filterBehavior, biomes, HolderSet.direct(features));
	}

	@SafeVarargs
	private static BiomeModifier append(GenerationStep.Decoration step, Holder<PlacedFeature>... features) {
		return BiomeModifiers.add(Order.APPEND, step, HolderSet.direct(features));
	}

	@SafeVarargs
	private static BiomeModifier append(GenerationStep.Decoration step, Filter.Behavior filterBehavior, HolderSet<Biome> biomes, Holder<PlacedFeature>... features) {
		return BiomeModifiers.add(Order.APPEND, step, filterBehavior, biomes, HolderSet.direct(features));
	}

	private static ResourceKey<BiomeModifier> createKey(String name) {
		return ResourceKey.create(FTFRegistries.BIOME_MODIFIER, FTFCommon.location(name));
	}

	private static ResourceKey<PlacedFeature> terravistaFeature(String name) {
		return ResourceKey.create(Registries.PLACED_FEATURE, TerraVista.id(name));
	}

	private static HolderSet<Biome> biomeSet(HolderGetter<Biome> biomes, List<ResourceKey<Biome>> vanilla, Habitat... habitats) {
		List<Holder<Biome>> list = new ArrayList<>(vanilla.size() + habitats.length);
		for (ResourceKey<Biome> key : vanilla) {
			list.add(biomes.getOrThrow(key));
		}
		for (Habitat habitat : habitats) {
			biomes.get(NaturalBiomes.key(habitat)).ifPresent(list::add);
		}
		return HolderSet.direct(list);
	}
}
