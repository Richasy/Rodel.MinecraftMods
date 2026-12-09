package dev.richasy.terravista.mixin;

import dev.richasy.terravista.upstream.world.worldgen.surface.FTFSurfaceSystem;
import dev.richasy.terravista.upstream.world.worldgen.surface.rule.StrataRule;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.material.MaterialSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MaterialSystem.class)
public abstract class FullMaterialSystemMixin implements FTFSurfaceSystem {
    @Unique private Map<Identifier, List<List<StrataRule.Layer>>> terravista$strata;
    @Unique private RandomState terravista$state;
    @Unique private static final Identifier TERRAVISTA_GEOLOGY = Identifier.parse("freeterraforged:geology");

    @Inject(method = "<init>", at = @At("RETURN"))
    private void terravista$initialize(RandomState state, int seaLevel, DensityFunction surface,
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
}
