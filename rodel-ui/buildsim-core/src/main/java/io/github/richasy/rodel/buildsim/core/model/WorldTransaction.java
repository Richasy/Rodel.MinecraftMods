package io.github.richasy.rodel.buildsim.core.model;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Reversible semantic modeling transaction combining real world before/after diffs with stable
 * ABP cell additions/removals and optional parametric grammar attribution.
 */
public record WorldTransaction(
    String id,
    String summary,
    @Nullable GrammarOpRecord grammarOp,
    List<WorldBlockChange> changes,
    List<PlacedCell> addedCells,
    List<PlacedCell> replacedCells
) {
    public WorldTransaction {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(summary, "summary");
        changes = changes != null ? List.copyOf(changes) : List.of();
        addedCells = addedCells != null ? List.copyOf(addedCells) : List.of();
        replacedCells = replacedCells != null ? List.copyOf(replacedCells) : List.of();
    }

    /**
     * Losslessly folds an incremental edit from the same continuous drag stroke into this
     * transaction so one Undo/Redo step reverts or replays the entire stroke cleanly.
     */
    public WorldTransaction mergeWith(WorldTransaction next, String summaryBase) {
        Objects.requireNonNull(next, "next");
        String base = (summaryBase != null && !summaryBase.isBlank()) ? summaryBase : summary;

        Map<BlockPos3i, WorldBlockChange> mergedChanges = new LinkedHashMap<>(changes.size() + next.changes.size());
        for (WorldBlockChange c : changes) {
            mergedChanges.put(c.pos(), c);
        }
        for (WorldBlockChange c : next.changes) {
            WorldBlockChange prev = mergedChanges.get(c.pos());
            if (prev == null) {
                mergedChanges.put(c.pos(), c);
            } else if (prev.before().equals(c.after())) {
                mergedChanges.remove(c.pos());
            } else {
                mergedChanges.put(c.pos(), new WorldBlockChange(c.pos(), prev.before(), c.after()));
            }
        }

        Map<BlockPos3i, PlacedCell> mergedReplaced = new LinkedHashMap<>(replacedCells.size() + next.replacedCells.size());
        for (PlacedCell r : replacedCells) {
            mergedReplaced.put(r.pos(), r);
        }
        Map<BlockPos3i, PlacedCell> mergedAdded = new LinkedHashMap<>(addedCells.size() + next.addedCells.size());
        for (PlacedCell a : addedCells) {
            mergedAdded.put(a.pos(), a);
        }
        for (PlacedCell r : next.replacedCells) {
            if (mergedAdded.remove(r.pos()) == null) {
                mergedReplaced.putIfAbsent(r.pos(), r);
            }
        }
        for (PlacedCell a : next.addedCells) {
            mergedAdded.put(a.pos(), a);
        }

        return new WorldTransaction(
            id,
            base + " (" + mergedChanges.size() + ")",
            grammarOp,
            List.copyOf(mergedChanges.values()),
            List.copyOf(mergedAdded.values()),
            List.copyOf(mergedReplaced.values())
        );
    }
}
