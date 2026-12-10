package io.github.richasy.rodel.buildsim.core.tools;

import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.BlockTransform;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Pure-Java WorldEdit-grade selection operations ({@code //set}, {@code //walls}, hollow shell,
 * {@code //replace} with structural property preservation, clear, terrain flatten, and directional
 * {@code //stack}) using overflow-proof count-based loops and explicit cell budgets.
 */
public final class SelectionOperations {
    public static final int DEFAULT_MAX_CELLS = 32_768;

    private SelectionOperations() {}

    public static List<CellProposal> fill(
        SiteBox selection,
        BlockStateSpec state,
        BuildTool.FillStyle style,
        int maxCells
    ) {
        Objects.requireNonNull(selection, "selection");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(style, "style");
        int limit = Math.max(1, maxCells);
        int sx = Math.max(1, selection.sizeX());
        int sy = Math.max(1, selection.sizeY());
        int sz = Math.max(1, selection.sizeZ());
        int minX = selection.min().x();
        int minY = selection.min().y();
        int minZ = selection.min().z();
        List<CellProposal> out = new ArrayList<>();
        for (int dy = 0; dy < sy && out.size() < limit; dy++) {
            for (int dz = 0; dz < sz && out.size() < limit; dz++) {
                for (int dx = 0; dx < sx && out.size() < limit; dx++) {
                    boolean onWall = dx == 0 || dx == sx - 1 || dz == 0 || dz == sz - 1;
                    boolean onShell = onWall || dy == 0 || dy == sy - 1;
                    boolean include = switch (style) {
                        case SOLID -> true;
                        case WALLS -> onWall;
                        case HOLLOW -> onShell;
                    };
                    if (include) {
                        out.add(new CellProposal(
                            new BlockPos3i(Math.addExact(minX, dx), Math.addExact(minY, dy), Math.addExact(minZ, dz)),
                            state,
                            "fill"
                        ));
                    }
                }
            }
        }
        return out;
    }

    public static List<CellProposal> clear(SiteBox selection, int maxCells) {
        return fill(selection, BlockStateSpec.AIR, BuildTool.FillStyle.SOLID, maxCells);
    }

    public static List<CellProposal> replace(
        SiteBox selection,
        Map<BlockPos3i, BlockStateSpec> worldCells,
        @Nullable String filterBlockId,
        boolean replaceNonAirOnly,
        BlockStateSpec replacement,
        boolean preserveProperties,
        int maxCells
    ) {
        Objects.requireNonNull(selection, "selection");
        Objects.requireNonNull(worldCells, "worldCells");
        Objects.requireNonNull(replacement, "replacement");
        int limit = Math.max(1, maxCells);
        int sx = Math.max(1, selection.sizeX());
        int sy = Math.max(1, selection.sizeY());
        int sz = Math.max(1, selection.sizeZ());
        int minX = selection.min().x();
        int minY = selection.min().y();
        int minZ = selection.min().z();
        boolean hasFilter = filterBlockId != null && !filterBlockId.isBlank();
        List<CellProposal> out = new ArrayList<>();
        for (int dy = 0; dy < sy && out.size() < limit; dy++) {
            for (int dz = 0; dz < sz && out.size() < limit; dz++) {
                for (int dx = 0; dx < sx && out.size() < limit; dx++) {
                    BlockPos3i pos = new BlockPos3i(
                        Math.addExact(minX, dx),
                        Math.addExact(minY, dy),
                        Math.addExact(minZ, dz)
                    );
                    BlockStateSpec existing = worldCells.getOrDefault(pos, BlockStateSpec.AIR);
                    if (hasFilter) {
                        if (!existing.blockId().equals(filterBlockId)) {
                            continue;
                        }
                    } else if (replaceNonAirOnly && existing.isAir()) {
                        continue;
                    }
                    BlockStateSpec next = preserveProperties
                        ? BlockTransform.preserveStructuralProperties(existing, replacement)
                        : replacement;
                    if (!existing.equals(next)) {
                        out.add(new CellProposal(pos, next, "replace"));
                    }
                }
            }
        }
        return out;
    }

    public static List<CellProposal> stack(
        SiteBox selection,
        Map<BlockPos3i, BlockStateSpec> sourceCells,
        BuildTool.StackDirection direction,
        int repeatCount,
        boolean skipAir,
        int maxCells
    ) {
        Objects.requireNonNull(selection, "selection");
        Objects.requireNonNull(sourceCells, "sourceCells");
        Objects.requireNonNull(direction, "direction");
        int repeats = Math.max(1, Math.min(16, repeatCount));
        int limit = Math.max(1, maxCells);
        int sx = Math.max(1, selection.sizeX());
        int sy = Math.max(1, selection.sizeY());
        int sz = Math.max(1, selection.sizeZ());
        int minX = selection.min().x();
        int minY = selection.min().y();
        int minZ = selection.min().z();
        List<CellProposal> out = new ArrayList<>();
        for (int step = 1; step <= repeats && out.size() < limit; step++) {
            int offX = Math.multiplyExact(direction.dx() * sx, step);
            int offY = Math.multiplyExact(direction.dy() * sy, step);
            int offZ = Math.multiplyExact(direction.dz() * sz, step);
            for (int dy = 0; dy < sy && out.size() < limit; dy++) {
                for (int dz = 0; dz < sz && out.size() < limit; dz++) {
                    for (int dx = 0; dx < sx && out.size() < limit; dx++) {
                        BlockPos3i srcPos = new BlockPos3i(minX + dx, minY + dy, minZ + dz);
                        BlockStateSpec state = sourceCells.getOrDefault(srcPos, BlockStateSpec.AIR);
                        if (skipAir && state.isAir()) {
                            continue;
                        }
                        BlockPos3i dstPos = new BlockPos3i(
                            Math.addExact(srcPos.x(), offX),
                            Math.addExact(srcPos.y(), offY),
                            Math.addExact(srcPos.z(), offZ)
                        );
                        out.add(new CellProposal(dstPos, state, "stack"));
                    }
                }
            }
        }
        return out;
    }

    /**
     * Flattens the horizontal footprint of {@code footprint} to elevation {@code targetY}: clears
     * all non-air blocks above {@code targetY} up to {@code clearTopY}, levels {@code targetY} with
     * {@code fillBlock}, and fills air depressions below {@code targetY} down to {@code fillBottomY}
     * until hitting existing solid terrain.
     */
    public static List<CellProposal> flatten(
        SiteBox footprint,
        int targetY,
        int clearTopY,
        int fillBottomY,
        BlockStateSpec fillBlock,
        Function<BlockPos3i, BlockStateSpec> worldLookup,
        int maxCells
    ) {
        Objects.requireNonNull(footprint, "footprint");
        Objects.requireNonNull(fillBlock, "fillBlock");
        Objects.requireNonNull(worldLookup, "worldLookup");
        BlockStateSpec surfaceMat = fillBlock.isAir() ? BlockStateSpec.of("minecraft:grass_block") : fillBlock;
        int limit = Math.max(1, maxCells);
        int sx = Math.max(1, footprint.sizeX());
        int sz = Math.max(1, footprint.sizeZ());
        int minX = footprint.min().x();
        int minZ = footprint.min().z();
        int topY = Math.max(targetY, clearTopY);
        int botY = Math.min(targetY, fillBottomY);

        List<CellProposal> out = new ArrayList<>();
        for (int dz = 0; dz < sz && out.size() < limit; dz++) {
            int z = Math.addExact(minZ, dz);
            for (int dx = 0; dx < sx && out.size() < limit; dx++) {
                int x = Math.addExact(minX, dx);
                // 1. Clear bumps, foliage, and obstacles above target elevation.
                for (int y = targetY + 1; y <= topY && out.size() < limit; y++) {
                    BlockPos3i pos = new BlockPos3i(x, y, z);
                    BlockStateSpec existing = worldLookup.apply(pos);
                    if (existing != null && !existing.isAir()) {
                        out.add(new CellProposal(pos, BlockStateSpec.AIR, "flatten_clear"));
                    }
                }
                if (out.size() >= limit) {
                    break;
                }
                // 2. Level target elevation and fill depressions beneath it down to solid ground.
                BlockPos3i surfacePos = new BlockPos3i(x, targetY, z);
                BlockStateSpec atSurface = worldLookup.apply(surfacePos);
                if (atSurface == null || !atSurface.equals(surfaceMat)) {
                    out.add(new CellProposal(surfacePos, surfaceMat, "flatten_fill"));
                }
                for (int y = targetY - 1; y >= botY && out.size() < limit; y--) {
                    BlockPos3i pos = new BlockPos3i(x, y, z);
                    BlockStateSpec existing = worldLookup.apply(pos);
                    if (existing != null && !existing.isAir()) {
                        break;
                    }
                    out.add(new CellProposal(pos, surfaceMat, "flatten_fill"));
                }
            }
        }
        return out;
    }
}
