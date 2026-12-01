package dev.richasy.terravista.mixin;

import dev.richasy.terravista.upstream.world.worldgen.surface.FTFSurfaceSystem;
import dev.richasy.terravista.upstream.world.worldgen.surface.rule.StrataRule;
import dev.richasy.terravista.worldgen.full.FullMaterialContext;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySamplerSet;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.MaterialSystem;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MaterialSystem.class)
public abstract class FullMaterialSystemMixin implements FTFSurfaceSystem {
    @Unique private Map<Identifier, List<List<StrataRule.Layer>>> terravista$strata;
    @Unique private RandomState terravista$state;
    @Unique private static final Identifier TERRAVISTA_GEOLOGY = Identifier.parse("freeterraforged:geology");

    @Inject(method = "<init>", at = @At("RETURN"))
    private void terravista$initialize(RandomState state, BlockState block, int seaLevel, DensityFunction surface,
                                      PositionalRandomFactory random, CallbackInfo callback) {
        terravista$state = state;
        terravista$strata = new ConcurrentHashMap<>();
    }

    @Override
    public List<List<StrataRule.Layer>> getOrCreateStrata(Identifier name,
                                                        Function<RandomSource, List<List<StrataRule.Layer>>> factory) {
        return terravista$strata.computeIfAbsent(name, key ->
                factory.apply(terravista$state.getOrCreateRandomFactory(TERRAVISTA_GEOLOGY).fromHashOf(key)));
    }

    @Redirect(method = "buildSurface", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/material/rule/MaterialRule;compile(Lnet/minecraft/world/level/levelgen/material/MaterialRuleContext;)Lnet/minecraft/world/level/levelgen/material/rule/RuleEvaluator;"))
    private RuleEvaluator terravista$surfaceContext(MaterialRule rule, MaterialRuleContext context,
                                                    RandomState state, BiomeManager biomes, WorldGenerationContext world,
                                                    ChunkAccess chunk, NoiseChunk noise, MaterialRule source,
                                                    Set<Holder<Biome>> possibleBiomes) {
        ((FullMaterialContext)(Object) context).terravista$setChunk(chunk);
        return rule.compile(context);
    }

    @Redirect(method = "topMaterial", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/material/rule/MaterialRule;compile(Lnet/minecraft/world/level/levelgen/material/MaterialRuleContext;)Lnet/minecraft/world/level/levelgen/material/rule/RuleEvaluator;"))
    private RuleEvaluator terravista$carverContext(MaterialRule rule, MaterialRuleContext context,
                                                  MaterialRule source, RandomState state, WorldGenerationContext world,
                                                  Function<BlockPos, Holder<Biome>> biomes, ChunkAccess chunk,
                                                  DensitySamplerSet samplers, BlockPos position, boolean fluid) {
        ((FullMaterialContext)(Object) context).terravista$setChunk(chunk);
        return rule.compile(context);
    }
}
