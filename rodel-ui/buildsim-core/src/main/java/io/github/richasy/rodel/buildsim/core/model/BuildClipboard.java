package io.github.richasy.rodel.buildsim.core.model;

import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable structural clipboard capturing a selection with full block-state properties and
 * supporting 90-degree Y-axis rotation, X/Z mirroring, and optional air skipping on paste.
 */
public record BuildClipboard(
    int sizeX,
    int sizeY,
    int sizeZ,
    List<CellProposal> localCells
) {
    public BuildClipboard {
        if (sizeX < 1 || sizeY < 1 || sizeZ < 1) {
            throw new IllegalArgumentException("Clipboard dimensions must be positive");
        }
        localCells = List.copyOf(Objects.requireNonNull(localCells, "localCells"));
    }

    public static BuildClipboard capture(SiteBox selection, Map<BlockPos3i, BlockStateSpec> worldCells, boolean includeAir) {
        Objects.requireNonNull(selection, "selection");
        Objects.requireNonNull(worldCells, "worldCells");
        int sx = Math.max(1, selection.sizeX());
        int sy = Math.max(1, selection.sizeY());
        int sz = Math.max(1, selection.sizeZ());
        int minX = selection.min().x();
        int minY = selection.min().y();
        int minZ = selection.min().z();
        List<CellProposal> captured = new ArrayList<>();
        for (int dy = 0; dy < sy; dy++) {
            for (int dz = 0; dz < sz; dz++) {
                for (int dx = 0; dx < sx; dx++) {
                    BlockPos3i worldPos = new BlockPos3i(minX + dx, minY + dy, minZ + dz);
                    BlockStateSpec spec = worldCells.getOrDefault(worldPos, BlockStateSpec.AIR);
                    if (!includeAir && spec.isAir()) {
                        continue;
                    }
                    captured.add(new CellProposal(new BlockPos3i(dx, dy, dz), spec, "clipboard"));
                }
            }
        }
        return new BuildClipboard(sx, sy, sz, captured);
    }

    public boolean isEmpty() {
        return localCells.isEmpty();
    }

    public List<CellProposal> materialize(
        BlockPos3i anchorMin,
        int quarterTurns,
        boolean flipX,
        boolean flipZ,
        boolean skipAir
    ) {
        Objects.requireNonNull(anchorMin, "anchorMin");
        int turns = Math.floorMod(quarterTurns, 4);
        Map<BlockPos3i, CellProposal> placed = new LinkedHashMap<>(localCells.size());
        for (CellProposal cell : localCells) {
            if (skipAir && cell.state().isAir()) {
                continue;
            }
            int lx = cell.pos().x();
            int ly = cell.pos().y();
            int lz = cell.pos().z();
            BlockStateSpec state = cell.state();
            int curSx = sizeX;
            int curSz = sizeZ;

            if (flipX) {
                lx = (curSx - 1) - lx;
                state = BlockTransform.mirrorX(state);
            }
            if (flipZ) {
                lz = (curSz - 1) - lz;
                state = BlockTransform.mirrorZ(state);
            }
            for (int t = 0; t < turns; t++) {
                // Clockwise 90 deg in Minecraft XZ plane (+X East, +Z South): (x, z) -> (sz - 1 - z, x)
                int nextX = (curSz - 1) - lz;
                int nextZ = lx;
                lx = nextX;
                lz = nextZ;
                int swap = curSx;
                curSx = curSz;
                curSz = swap;
                state = BlockTransform.rotateClockwiseY(state, 1);
            }
            BlockPos3i worldPos = new BlockPos3i(
                Math.addExact(anchorMin.x(), lx),
                Math.addExact(anchorMin.y(), ly),
                Math.addExact(anchorMin.z(), lz)
            );
            placed.put(worldPos, new CellProposal(worldPos, state, "paste"));
        }
        return new ArrayList<>(placed.values());
    }
}
