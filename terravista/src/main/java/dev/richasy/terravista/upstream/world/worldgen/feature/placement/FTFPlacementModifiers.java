package dev.richasy.terravista.upstream.world.worldgen.feature.placement;

import com.google.common.collect.ImmutableList;

import com.mojang.serialization.MapCodec;
import dev.richasy.terravista.upstream.platform.RegistryUtil;
import dev.richasy.terravista.upstream.world.worldgen.feature.placement.poisson.FastPoissonModifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;

public class FTFPlacementModifiers {
	public static final MapCodec<BlacklistDimensionFilter> BLACKLIST_DIMENSION = register("blacklist_dimension", BlacklistDimensionFilter.CODEC);
	public static final MapCodec<FastPoissonModifier> FAST_POISSON = register("fast_poission", FastPoissonModifier.CODEC);
	public static final MapCodec<LegacyCountExtraModifier> LEGACY_COUNT_EXTRA = register("legacy_count_extra", LegacyCountExtraModifier.CODEC);

    public static void bootstrap() {
    }
    
    @SafeVarargs
    @Deprecated(forRemoval = true) // use biome modifiers to remove features instead
	public static BlacklistDimensionFilter blacklistDimensions(ResourceKey<LevelStem>... levels) {
    	return new BlacklistDimensionFilter(ImmutableList.copyOf(levels));
    }
	
    public static FastPoissonModifier poisson(int radius, float scale, float biomeFade, int densityVariationScale, float densityVariation) {
		 return poisson(radius, scale, 0.8F, biomeFade, densityVariationScale, densityVariation);
	}
	
    public static FastPoissonModifier poisson(int radius, float scale, float jitter, float biomeFade, int densityVariationScale, float densityVariation) {
		 return new FastPoissonModifier(radius, scale, jitter, biomeFade, densityVariationScale, densityVariation);
	}
    
    @Deprecated
    public static LegacyCountExtraModifier countExtra(int count, float extraChance, int extraCount) {
    	return new LegacyCountExtraModifier(count, extraChance, extraCount);
    }
    
    private static <P extends PlacementModifier> MapCodec<P> register(String name, MapCodec<P> codec) {
		RegistryUtil.register(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE, name, codec);
		return codec;
    }
}
