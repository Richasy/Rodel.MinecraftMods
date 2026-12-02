package io.github.richasy.hearthharvest.content.aquaculture;

import io.github.richasy.hearthharvest.api.aquaculture.PondStatusSnapshot;
import io.github.richasy.hearthharvest.api.aquaculture.PondSubstrateKind;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.api.thermal.ThermalRegistry;
import io.github.richasy.hearthharvest.api.thermal.ThermalSample;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.core.FishPondCalculator;
import io.github.richasy.hearthharvest.core.ThermalCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

/**
 * Bounded BFS basin scanner for private Ecology Ponds, detecting fluid medium (Water, Lava,
 * or End-lined Void), thermal balance, preferred substrate blocks, lighting decor, and swim anchors.
 */
public final class FishPondScanner {
    private static final int MAX_SWIM_ANCHORS = 8;

    /** Combined telemetry snapshot and relative swim anchor offsets for client BER rendering. */
    public record ScanResult(PondStatusSnapshot status, List<BlockPos> swimAnchorOffsets) {
        public static final ScanResult EMPTY = new ScanResult(PondStatusSnapshot.EMPTY, List.of());
    }

    private FishPondScanner() {}

    /** Scans the basin around {@code corePos} up to {@code pondScanMaxBlocks}. */
    public static ScanResult scan(Level level, BlockPos corePos, @Nullable FishSpeciesDef species) {
        if (level == null || corePos == null) {
            return ScanResult.EMPTY;
        }
        int maxBlocks = Math.max(16, HearthConfigLoader.current().fishing().pondScanMaxBlocks());

        // Find seed fluid positions at or adjacent to corePos
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visitedFluid = new HashSet<>();
        FluidMedium detectedRawFluid = null;

        List<BlockPos> seeds = new ArrayList<>(7);
        seeds.add(corePos);
        for (Direction dir : Direction.values()) {
            seeds.add(corePos.relative(dir));
        }
        for (BlockPos seed : seeds) {
            FluidMedium m = rawFluidAt(level, seed);
            if (m != null) {
                if (detectedRawFluid == null) {
                    detectedRawFluid = m;
                }
                if (m == detectedRawFluid && visitedFluid.add(seed.immutable())) {
                    queue.add(seed.immutable());
                }
            }
        }

        if (detectedRawFluid == null || visitedFluid.isEmpty()) {
            return new ScanResult(
                FishPondCalculator.evaluatePond(false, false, FluidMedium.WATER, 0, 0, ThermalTier.AMBIENT, species, 0, 0),
                List.of()
            );
        }

        boolean overflowed = false;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        Set<BlockPos> boundaryChecked = new HashSet<>();
        int matchedSubstrate = 0;
        int endSubstrateCount = 0;
        int lightingDecor = 0;

        int frigidCount = 0;
        int chillyCount = 0;
        int warmCount = 0;
        int scorchingCount = 0;

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            minY = Math.min(minY, current.getY());
            maxY = Math.max(maxY, current.getY());

            for (Direction dir : Direction.values()) {
                BlockPos neighbor = current.relative(dir);
                FluidMedium neighborFluid = rawFluidAt(level, neighbor);
                if (neighborFluid == detectedRawFluid) {
                    if (visitedFluid.size() >= maxBlocks) {
                        overflowed = true;
                        continue;
                    }
                    BlockPos imm = neighbor.immutable();
                    if (visitedFluid.add(imm)) {
                        queue.add(imm);
                    }
                } else {
                    BlockPos imm = neighbor.immutable();
                    if (boundaryChecked.add(imm)) {
                        BlockState bState = level.getBlockState(imm);
                        if (bState.is(HearthTags.Blocks.POND_SUBSTRATE_END)) {
                            endSubstrateCount++;
                        }
                        if (species != null && matchesSubstrate(bState, species.preferredSubstrate())) {
                            matchedSubstrate++;
                        } else if (species == null && matchesAnySubstrate(bState)) {
                            matchedSubstrate++;
                        }
                        if (bState.getLightEmission() >= 10) {
                            lightingDecor++;
                        }
                        ThermalTier t = ThermalRegistry.evaluateBlock(level, imm, bState);
                        switch (t) {
                            case FRIGID -> frigidCount++;
                            case CHILLY -> chillyCount++;
                            case WARM -> warmCount++;
                            case SCORCHING -> scorchingCount++;
                            case AMBIENT -> {}
                        }
                    }
                }
            }
        }

        FluidMedium effectiveFluid = detectedRawFluid;
        if (detectedRawFluid == FluidMedium.WATER
            && (endSubstrateCount >= 4 || level.dimension() == Level.END)
            && (species == null || species.fluid() == FluidMedium.VOID)) {
            effectiveFluid = FluidMedium.VOID;
        }

        ThermalSample coreSample = ThermalRegistry.sampleNeighborhood(level, corePos);
        ThermalTier effectiveThermal = ThermalCalculator.sampleNeighborhood(
            coreSample.directOrConductedTier(),
            coreSample.frigidNeighbors() + frigidCount,
            coreSample.chillyNeighbors() + chillyCount,
            coreSample.warmNeighbors() + warmCount,
            coreSample.scorchingNeighbors() + scorchingCount
        );

        int volume = visitedFluid.size();
        int maxDepth = minY <= maxY ? (maxY - minY + 1) : 0;
        PondStatusSnapshot snapshot = FishPondCalculator.evaluatePond(
            volume >= 6,
            overflowed,
            effectiveFluid,
            volume,
            maxDepth,
            effectiveThermal,
            species,
            matchedSubstrate,
            lightingDecor
        );

        List<BlockPos> anchors = new ArrayList<>(MAX_SWIM_ANCHORS);
        int step = Math.max(1, volume / MAX_SWIM_ANCHORS);
        int idx = 0;
        for (BlockPos p : visitedFluid) {
            if (idx % step == 0 && anchors.size() < MAX_SWIM_ANCHORS) {
                anchors.add(p.subtract(corePos));
            }
            idx++;
        }

        return new ScanResult(snapshot, List.copyOf(anchors));
    }

    private static @Nullable FluidMedium rawFluidAt(Level level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        if (fluid.is(FluidTags.LAVA)) {
            return FluidMedium.LAVA;
        }
        if (fluid.is(FluidTags.WATER)) {
            return FluidMedium.WATER;
        }
        return null;
    }

    private static boolean matchesSubstrate(BlockState state, PondSubstrateKind kind) {
        if (kind == null) {
            return false;
        }
        return switch (kind) {
            case VEGETATION -> state.is(HearthTags.Blocks.POND_SUBSTRATE_VEGETATION);
            case CORAL -> state.is(HearthTags.Blocks.POND_SUBSTRATE_CORAL);
            case ICE -> state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE) || state.is(HearthTags.Blocks.COLD_SOURCES) || state.is(HearthTags.Blocks.FRIGID_SOURCES);
            case CRYSTAL -> state.is(HearthTags.Blocks.POND_SUBSTRATE_CRYSTAL);
            case VOLCANIC -> state.is(HearthTags.Blocks.POND_SUBSTRATE_VOLCANIC);
            case END -> state.is(HearthTags.Blocks.POND_SUBSTRATE_END);
        };
    }

    private static boolean matchesAnySubstrate(BlockState state) {
        return state.is(HearthTags.Blocks.POND_SUBSTRATE_VEGETATION)
            || state.is(HearthTags.Blocks.POND_SUBSTRATE_CORAL)
            || state.is(HearthTags.Blocks.POND_SUBSTRATE_CRYSTAL)
            || state.is(HearthTags.Blocks.POND_SUBSTRATE_VOLCANIC)
            || state.is(HearthTags.Blocks.POND_SUBSTRATE_END)
            || state.is(Blocks.ICE)
            || state.is(Blocks.PACKED_ICE)
            || state.is(Blocks.BLUE_ICE);
    }
}
