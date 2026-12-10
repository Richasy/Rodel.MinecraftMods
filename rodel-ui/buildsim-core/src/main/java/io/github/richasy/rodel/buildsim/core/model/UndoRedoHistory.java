package io.github.richasy.rodel.buildsim.core.model;

import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * Bounded reversible transaction stack driving BuildSim Undo / Redo.
 */
public final class UndoRedoHistory {
    private final int maxEntries;
    private final Deque<WorldTransaction> undoStack = new ArrayDeque<>();
    private final Deque<WorldTransaction> redoStack = new ArrayDeque<>();

    public UndoRedoHistory(int maxEntries) {
        this.maxEntries = Math.max(1, maxEntries);
    }

    public void record(WorldTransaction transaction) {
        Objects.requireNonNull(transaction, "transaction");
        undoStack.push(transaction);
        while (undoStack.size() > maxEntries) {
            undoStack.removeLast();
        }
        redoStack.clear();
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public int undoCount() {
        return undoStack.size();
    }

    public int redoCount() {
        return redoStack.size();
    }

    public @Nullable WorldTransaction peekUndo() {
        return undoStack.peek();
    }

    public void replaceTopUndo(WorldTransaction merged) {
        Objects.requireNonNull(merged, "merged");
        if (!undoStack.isEmpty()) {
            undoStack.pop();
        }
        undoStack.push(merged);
        redoStack.clear();
    }

    public @Nullable WorldTransaction popUndo() {
        if (undoStack.isEmpty()) {
            return null;
        }
        WorldTransaction tx = undoStack.pop();
        redoStack.push(tx);
        return tx;
    }

    public @Nullable WorldTransaction popRedo() {
        if (redoStack.isEmpty()) {
            return null;
        }
        WorldTransaction tx = redoStack.pop();
        undoStack.push(tx);
        return tx;
    }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
    }
}
