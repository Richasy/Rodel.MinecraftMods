package dev.richasy.terravista.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.richasy.terravista.upstream.world.worldgen.feature.placement.DynamicHeightRangePlacement;
import dev.richasy.terravista.upstream.world.worldgen.feature.placement.SurfaceFeatureRescue;
import dev.richasy.terravista.worldgen.full.FullPlacementPipeline;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(FeaturePlacer.class)
public abstract class FullFeaturePlacerMixin {
    @Shadow @Final private WorldGenLevel level;
    @Shadow @Final private ChunkGenerator generator;

    @WrapOperation(method = "place(Lnet/minecraft/world/level/levelgen/placement/PlacedFeature;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;Z)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/feature/Feature;place(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean terravista$protectCaveApproach(net.minecraft.world.level.levelgen.feature.Feature feature,
                                                   WorldGenLevel level, ChunkGenerator generator,
                                                   RandomSource random, BlockPos position, Operation<Boolean> original) {
        if (!dev.richasy.terravista.worldgen.nature.CaveMouthFeature.INSTANCE.owns(feature)
                && !dev.richasy.terravista.worldgen.nature.CaveMouthFeature.allowsSurfacePlacement(level, position, feature)) {
            return false;
        }
        if (feature instanceof net.minecraft.world.level.levelgen.feature.TreeFeature tree
                && !dev.richasy.terravista.worldgen.nature.NaturalDecorations.allowsCanopy(level, position, tree)) return false;
        return original.call(feature, level, generator, random, position);
    }

    @WrapMethod(method = "place(Lnet/minecraft/world/level/levelgen/placement/PlacedFeature;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;Z)Z")
    private boolean terravista$surfaceScope(PlacedFeature feature, RandomSource random, BlockPos origin,
                                            boolean checkBiome, Operation<Boolean> original) {
        PlacementContext context = new PlacementContext(level, generator, checkBiome ? Optional.of(feature) : Optional.empty());
        if (!DynamicHeightRangePlacement.isFtfOverworld(context)) return original.call(feature, random, origin, checkBiome);
        SurfaceFeatureRescue.begin(feature, context);
        try {
            return original.call(feature, random, origin, checkBiome);
        } finally {
            SurfaceFeatureRescue.finish();
        }
    }

    @Redirect(method = "place(Lnet/minecraft/world/level/levelgen/placement/PlacedFeature;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;Z)Z",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/placement/PlacementModifier;modify(Lnet/minecraft/world/level/levelgen/placement/PlacementContext;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;Ljava/util/function/Consumer;)V"))
    private void terravista$placement(PlacementModifier modifier, PlacementContext context, RandomSource random,
                                      BlockPos origin, Consumer<BlockPos> output) {
        FullPlacementPipeline.modify(modifier, context, random, origin, output);
    }
}
