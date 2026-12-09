package dev.richasy.terravista.upstream.tags;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import dev.richasy.terravista.upstream.FTFCommon;

public final class FTFDensityFunctionTags {
	// i dont like this but dont know what to do about it
	// note: this should only include functions not present in the NoiseRouter
	@Deprecated
	public static final TagKey<DensityFunction> ADDITIONAL_NOISE_ROUTER_FUNCTIONS = resolve("additional_noise_router_functions");
	
    private static TagKey<DensityFunction> resolve(String path) {
    	return TagKey.create(Registries.DENSITY_FUNCTION, FTFCommon.location(path));
    }
}
