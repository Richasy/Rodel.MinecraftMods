package dev.richasy.terravista.worldgen.full;

import dev.richasy.terravista.upstream.world.worldgen.feature.ore.DynamicOrePlan.FanoutStage;
import dev.richasy.terravista.upstream.world.worldgen.feature.ore.DynamicOrePlacement;
import dev.richasy.terravista.upstream.world.worldgen.feature.placement.DynamicHeightRangePlacement;
import dev.richasy.terravista.upstream.world.worldgen.feature.placement.SurfaceFeatureRescue;
import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.EnvironmentScanPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;

public final class FullPlacementPipeline {
    private FullPlacementPipeline() {
    }

    public static void modify(PlacementModifier modifier, PlacementContext context, RandomSource random,
                              BlockPos origin, Consumer<BlockPos> output) {
        if (!DynamicHeightRangePlacement.isFtfOverworld(context)) {
            modifier.modify(context, random, origin, output);
            return;
        }
        Consumer<BlockPos> emit = position -> output.accept(position.immutable());
        if (modifier instanceof HeightRangePlacement height) {
            var ore = DynamicOrePlacement.getHeightPositions(height, context, random, origin);
            if (ore.isPresent()) {
                ore.get().forEach(emit);
                return;
            }
            if (!DynamicOrePlacement.isStandardOrePlacement(height, context)) {
                var expanded = DynamicHeightRangePlacement.getPositions(height, context, random, origin);
                if (expanded.isPresent()) {
                    expanded.get().forEach(emit);
                    return;
                }
            }
        } else if (modifier instanceof InSquarePlacement) {
            var expanded = DynamicOrePlacement.getInSquarePositions(modifier, context, random, origin);
            if (expanded.isPresent()) {
                expanded.get().forEach(emit);
                return;
            }
        } else if (modifier instanceof CountPlacement count) {
            int sampled = count.count(random, origin);
            SurfaceFeatureRescue.recordCount(count, sampled);
            Stream<BlockPos> positions = IntStream.range(0, sampled).mapToObj(ignored -> origin);
            DynamicOrePlacement.getFanoutPositions(modifier, context, random, positions, FanoutStage.COUNT)
                    .orElse(positions).forEach(emit);
            return;
        } else if (modifier instanceof RarityFilter) {
            modifier.modify(context, random, origin, position -> {
                Stream<BlockPos> positions = Stream.of(position);
                DynamicOrePlacement.getFanoutPositions(modifier, context, random, positions, FanoutStage.RARITY)
                        .orElse(positions).forEach(emit);
            });
            return;
        } else if (modifier instanceof EnvironmentScanPlacement scan) {
            var positions = new ArrayList<BlockPos>(1);
            modifier.modify(context, random, origin, position -> positions.add(position.immutable()));
            SurfaceFeatureRescue.rescue(scan, origin, positions.stream()).forEach(emit);
            return;
        }
        modifier.modify(context, random, origin, emit);
    }
}
