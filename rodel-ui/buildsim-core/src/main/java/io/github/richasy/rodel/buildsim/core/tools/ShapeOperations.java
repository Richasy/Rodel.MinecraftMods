package io.github.richasy.rodel.buildsim.core.tools;

import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.BlockTransform;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Pure-Java interactive geometry generators for 3D lines, vertical walls, boxes, and sculptural
 * brushes (sphere, cylinder, cube) with mask filtering.
 */
public final class ShapeOperations {
    private static final int MAX_LINE_STEPS = 512;

    private ShapeOperations() {}

    public static List<CellProposal> line3d(BlockPos3i a, BlockPos3i b, BlockStateSpec state) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        Objects.requireNonNull(state, "state");
        int dx = b.x() - a.x();
        int dy = b.y() - a.y();
        int dz = b.z() - a.z();
        int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        if (steps == 0) {
            return List.of(new CellProposal(a, state, "line"));
        }
        int clampedSteps = Math.min(steps, MAX_LINE_STEPS);
        Map<BlockPos3i, CellProposal> unique = new LinkedHashMap<>(clampedSteps + 1);
        for (int i = 0; i <= clampedSteps; i++) {
            double t = (double) i / (double) clampedSteps;
            int x = (int) Math.round(a.x() + dx * t);
            int y = (int) Math.round(a.y() + dy * t);
            int z = (int) Math.round(a.z() + dz * t);
            BlockPos3i pos = new BlockPos3i(x, y, z);
            unique.putIfAbsent(pos, new CellProposal(pos, state, "line"));
        }
        return new ArrayList<>(unique.values());
    }

    public static List<CellProposal> wall(BlockPos3i a, BlockPos3i b, int height, BlockStateSpec state) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        Objects.requireNonNull(state, "state");
        int clampedH = Math.max(1, Math.min(32, height));
        List<CellProposal> baseLine = line3d(a, new BlockPos3i(b.x(), a.y(), b.z()), state);
        List<CellProposal> out = new ArrayList<>(baseLine.size() * clampedH);
        for (CellProposal base : baseLine) {
            for (int dy = 0; dy < clampedH; dy++) {
                out.add(new CellProposal(base.pos().offset(0, dy, 0), state, "wall"));
            }
        }
        return out;
    }

    public static List<CellProposal> box(BlockPos3i a, BlockPos3i b, BuildTool.FillStyle style, BlockStateSpec state) {
        return SelectionOperations.fill(new SiteBox(a, b), state, style, SelectionOperations.DEFAULT_MAX_CELLS);
    }

    public static List<CellProposal> brush(
        BlockPos3i center,
        BuildTool.BrushShape shape,
        int radius,
        BuildTool.BrushAction action,
        BuildTool.BrushMask mask,
        @Nullable String targetBlockId,
        BlockStateSpec material,
        Function<BlockPos3i, BlockStateSpec> worldLookup
    ) {
        Objects.requireNonNull(center, "center");
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(mask, "mask");
        Objects.requireNonNull(material, "material");
        Objects.requireNonNull(worldLookup, "worldLookup");

        int r = Math.max(1, Math.min(8, radius));
        double rSq = (r + 0.35) * (r + 0.35);
        if (action == BuildTool.BrushAction.FLATTEN) {
            return flattenBrush(center, shape, r, rSq, material, worldLookup);
        }
        int minDy = shape == BuildTool.BrushShape.CYLINDER ? 0 : -r;
        int maxDy = shape == BuildTool.BrushShape.CYLINDER ? Math.min(3, r) : r;
        List<CellProposal> out = new ArrayList<>();

        for (int dy = minDy; dy <= maxDy; dy++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dx = -r; dx <= r; dx++) {
                    boolean inside = switch (shape) {
                        case SPHERE -> (dx * dx + dy * dy + dz * dz) <= rSq;
                        case CYLINDER -> (dx * dx + dz * dz) <= rSq;
                        case CUBE -> true;
                    };
                    if (!inside) {
                        continue;
                    }
                    BlockPos3i pos = new BlockPos3i(
                        Math.addExact(center.x(), dx),
                        Math.addExact(center.y(), dy),
                        Math.addExact(center.z(), dz)
                    );
                    BlockStateSpec existing = worldLookup.apply(pos);
                    if (existing == null) {
                        existing = BlockStateSpec.AIR;
                    }
                    if (!passesMask(existing, action, mask, targetBlockId)) {
                        continue;
                    }
                    BlockStateSpec next = switch (action) {
                        case ADD -> material;
                        case CARVE -> BlockStateSpec.AIR;
                        case PAINT -> BlockTransform.preserveStructuralProperties(existing, material);
                        case FLATTEN -> material;
                    };
                    if (!existing.equals(next)) {
                        String tag = switch (action) {
                            case ADD -> "brush_add";
                            case CARVE -> "brush_carve";
                            case PAINT -> "brush_paint";
                            case FLATTEN -> "brush_flatten";
                        };
                        out.add(new CellProposal(pos, next, tag));
                    }
                }
            }
        }
        return out;
    }

    private static List<CellProposal> flattenBrush(
        BlockPos3i center,
        BuildTool.BrushShape shape,
        int r,
        double rSq,
        BlockStateSpec material,
        Function<BlockPos3i, BlockStateSpec> worldLookup
    ) {
        BlockStateSpec surfaceMat = material.isAir() ? BlockStateSpec.of("minecraft:grass_block") : material;
        int targetY = center.y();
        int clearHeight = Math.max(10, r * 3);
        int fillDepth = Math.max(4, r);
        List<CellProposal> out = new ArrayList<>();
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                boolean inside = shape == BuildTool.BrushShape.CUBE || (dx * dx + dz * dz) <= rSq;
                if (!inside) {
                    continue;
                }
                int x = Math.addExact(center.x(), dx);
                int z = Math.addExact(center.z(), dz);
                for (int dy = 1; dy <= clearHeight; dy++) {
                    BlockPos3i pos = new BlockPos3i(x, Math.addExact(targetY, dy), z);
                    BlockStateSpec existing = worldLookup.apply(pos);
                    if (existing != null && !existing.isAir()) {
                        out.add(new CellProposal(pos, BlockStateSpec.AIR, "flatten_clear"));
                    }
                }
                BlockPos3i surfacePos = new BlockPos3i(x, targetY, z);
                BlockStateSpec atSurface = worldLookup.apply(surfacePos);
                if (atSurface == null || !atSurface.equals(surfaceMat)) {
                    out.add(new CellProposal(surfacePos, surfaceMat, "brush_flatten"));
                }
                for (int dy = 1; dy <= fillDepth; dy++) {
                    BlockPos3i pos = new BlockPos3i(x, Math.addExact(targetY, -dy), z);
                    BlockStateSpec existing = worldLookup.apply(pos);
                    if (existing != null && !existing.isAir()) {
                        break;
                    }
                    out.add(new CellProposal(pos, surfaceMat, "brush_flatten"));
                }
            }
        }
        return out;
    }

    private static boolean passesMask(
        BlockStateSpec existing,
        BuildTool.BrushAction action,
        BuildTool.BrushMask mask,
        @Nullable String targetBlockId
    ) {
        if (action == BuildTool.BrushAction.CARVE && existing.isAir()) {
            return false;
        }
        if (action == BuildTool.BrushAction.PAINT && existing.isAir()) {
            return false;
        }
        return switch (mask) {
            case ALL -> true;
            case AIR_ONLY -> existing.isAir();
            case SOLID_ONLY -> !existing.isAir();
            case TARGET_BLOCK -> targetBlockId != null && !targetBlockId.isBlank() && existing.blockId().equals(targetBlockId);
        };
    }
}
