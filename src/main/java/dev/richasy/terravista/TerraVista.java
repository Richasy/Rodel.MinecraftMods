package dev.richasy.terravista;

import dev.richasy.terravista.worldgen.TerrainField;
import dev.richasy.terravista.worldgen.TerrainGraph;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.registries.FTFBuiltInRegistries;
import dev.richasy.terravista.upstream.registries.FTFRegistries;
import dev.richasy.terravista.worldgen.full.UpstreamField;
import dev.richasy.terravista.worldgen.full.UpstreamGraph;
import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import dev.richasy.terravista.worldgen.full.UpstreamSurfaceRule;
import dev.richasy.terravista.worldgen.full.UpstreamOreRule;
import dev.richasy.terravista.worldgen.full.RiverFlowData;
import dev.richasy.terravista.worldgen.compat.RuleBasedBlockStateProvider;
import dev.richasy.terravista.upstream.world.worldgen.feature.FTFFeatures;
import dev.richasy.terravista.upstream.world.worldgen.feature.placement.FTFPlacementModifiers;
import dev.richasy.terravista.upstream.world.worldgen.feature.ore.DynamicOreLifecycle;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class TerraVista implements ModInitializer {
    public static final String MOD_ID = "terravista";

    @Override
    public void onInitialize() {
        dev.richasy.terravista.worldgen.nature.NaturalBlocks.bootstrap();
        dev.richasy.terravista.worldgen.nature.NaturalDecorations.bootstrap();
        dev.richasy.terravista.worldgen.nature.CaveMouthFeature.bootstrap();
        dev.richasy.terravista.worldgen.nature.CaveMineralsFeature.bootstrap();
        dev.richasy.terravista.worldgen.structure.HallPiece.bootstrap();
        FTFBuiltInRegistries.bootstrap();
        RiverFlowData.bootstrap();
        DynamicRegistries.register(FTFRegistries.PRESET, Preset.DIRECT_CODEC);
        FTFFeatures.bootstrap();
        FTFPlacementModifiers.bootstrap();
        dev.richasy.terravista.worldgen.compat.Feature.RANDOM_PATCH.register("upstream/random_patch");
        Registry.register(BuiltInRegistries.BLOCK_STATE_PROVIDER_TYPE, id("upstream/rule_based"), RuleBasedBlockStateProvider.CODEC);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, id("upstream_biomes"), FullBiomeSource.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_RULE_TYPE, id("upstream_surface"), UpstreamSurfaceRule.CODEC);
        Registry.register(BuiltInRegistries.MATERIAL_RULE_TYPE, id("upstream_ore_veins"), UpstreamOreRule.CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, id("terrain"), TerrainField.CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, id("terrain_graph"), TerrainGraph.CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, id("upstream_field"), UpstreamField.CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, id("upstream_graph"), UpstreamGraph.CODEC);
        Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, id("natural_caves"),
                dev.richasy.terravista.worldgen.full.NaturalCaves.CODEC);
        ServerLevelEvents.LOAD.register((server, level) -> DynamicOreLifecycle.onLevelLoad(level));
        ServerLifecycleEvents.SERVER_STARTED.register(DynamicOreLifecycle::onServerStarted);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
