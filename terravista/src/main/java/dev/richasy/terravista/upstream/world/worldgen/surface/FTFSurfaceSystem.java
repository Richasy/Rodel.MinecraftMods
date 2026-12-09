package dev.richasy.terravista.upstream.world.worldgen.surface;

import java.util.List;
import java.util.function.Function;

import dev.richasy.terravista.upstream.world.worldgen.surface.rule.StrataRule;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

public interface FTFSurfaceSystem {
	List<List<StrataRule.Layer>> getOrCreateStrata(Identifier name, Function<RandomSource, List<List<StrataRule.Layer>>> factory);
}
