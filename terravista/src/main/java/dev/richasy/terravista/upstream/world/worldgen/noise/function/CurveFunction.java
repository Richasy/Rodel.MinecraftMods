package dev.richasy.terravista.upstream.world.worldgen.noise.function;

import java.util.function.Function;

import com.mojang.serialization.Codec;

import com.mojang.serialization.MapCodec;
import dev.richasy.terravista.upstream.registries.FTFBuiltInRegistries;

public interface CurveFunction {
	public static final Codec<CurveFunction> CODEC =
	        FTFBuiltInRegistries.CURVE_FUNCTION_TYPE.byNameCodec()
	                .dispatch(CurveFunction::codec, mc -> mc);
	
	float apply(float f);
	
	MapCodec<? extends CurveFunction> codec();
}
