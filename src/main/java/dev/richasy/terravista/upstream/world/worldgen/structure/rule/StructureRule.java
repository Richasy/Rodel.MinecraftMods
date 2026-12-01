package dev.richasy.terravista.upstream.world.worldgen.structure.rule;

import java.util.function.Function;

import com.mojang.serialization.Codec;

import com.mojang.serialization.MapCodec;
import dev.richasy.terravista.upstream.registries.FTFBuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.RandomState;

public interface StructureRule {
	public static final Codec<StructureRule> DIRECT_CODEC =
	        FTFBuiltInRegistries.STRUCTURE_RULE_TYPE.byNameCodec()
	                .dispatch(StructureRule::codec, mc -> mc);

	boolean test(RandomState randomState, BlockPos pos);
	
	MapCodec<? extends StructureRule> codec();
}
