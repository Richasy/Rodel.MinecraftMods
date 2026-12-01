package dev.richasy.terravista.mixin;

import dev.richasy.terravista.worldgen.nature.CaveMouthFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.SpeleothemClusterFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpeleothemClusterFeature.class)
public abstract class FullIslandSpikeColumnMixin {
    @Shadow public abstract int floorToCeilingSearchRange();

    @Inject(method="placeColumn",at=@At("HEAD"),cancellable=true)
    private void terravista$keepSingleWalkStrip(WorldGenLevel level,RandomSource random,BlockPos pos,int height,int distance,
                                                float wetness,double chance,int deviation,float density,CallbackInfo ci) {
        // The cluster may still grow to either side; omit only columns that could obstruct the walking strip.
        if(CaveMouthFeature.protectsWalkColumn(level,pos,floorToCeilingSearchRange())) ci.cancel();
    }
}
