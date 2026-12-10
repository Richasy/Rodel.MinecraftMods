package io.github.richasy.rodel.buildsim.core.model;

import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Expands cell proposals across X, Z, or XZ mirror axes using exact doubled integer coordinates
 * so both odd (on-block-center) and even (on-block-boundary) symmetry planes stay lossless.
 */
public final class SymmetryEngine {
    private SymmetryEngine() {}

    public static List<CellProposal> expand(
        List<CellProposal> source,
        SymmetryMode mode,
        int doubledAxisX,
        int doubledAxisZ
    ) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(mode, "mode");
        if (mode == SymmetryMode.OFF || source.isEmpty()) {
            return List.copyOf(source);
        }
        Map<BlockPos3i, CellProposal> unique = new LinkedHashMap<>(source.size() * 2);
        for (CellProposal cell : source) {
            unique.putIfAbsent(cell.pos(), cell);
            if (mode.mirrorsX()) {
                BlockPos3i mxPos = new BlockPos3i(doubledAxisX - cell.pos().x(), cell.pos().y(), cell.pos().z());
                unique.putIfAbsent(mxPos, new CellProposal(mxPos, BlockTransform.mirrorX(cell.state()), cell.structuralTag()));
            }
            if (mode.mirrorsZ()) {
                BlockPos3i mzPos = new BlockPos3i(cell.pos().x(), cell.pos().y(), doubledAxisZ - cell.pos().z());
                unique.putIfAbsent(mzPos, new CellProposal(mzPos, BlockTransform.mirrorZ(cell.state()), cell.structuralTag()));
            }
            if (mode.mirrorsX() && mode.mirrorsZ()) {
                BlockPos3i mxzPos = new BlockPos3i(
                    doubledAxisX - cell.pos().x(),
                    cell.pos().y(),
                    doubledAxisZ - cell.pos().z()
                );
                BlockStateSpec state = BlockTransform.mirrorZ(BlockTransform.mirrorX(cell.state()));
                unique.putIfAbsent(mxzPos, new CellProposal(mxzPos, state, cell.structuralTag()));
            }
        }
        return new ArrayList<>(unique.values());
    }
}
