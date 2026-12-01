package dev.richasy.terravista.upstream.world.worldgen.feature.chance;

import java.util.function.Function;

import com.mojang.serialization.Codec;

import com.mojang.serialization.MapCodec;
import dev.richasy.terravista.upstream.registries.FTFBuiltInRegistries;
import dev.richasy.terravista.worldgen.compat.FeaturePlaceContext;

public interface ChanceModifier {
	public static final Codec<ChanceModifier> CODEC =
	        FTFBuiltInRegistries.CHANCE_MODIFIER_TYPE.byNameCodec()
	                .dispatch(ChanceModifier::codec, mc -> mc);
	
	float getChance(ChanceContext chanceCtx, FeaturePlaceContext<?> placeCtx);
	
	MapCodec<? extends ChanceModifier> codec();
}
