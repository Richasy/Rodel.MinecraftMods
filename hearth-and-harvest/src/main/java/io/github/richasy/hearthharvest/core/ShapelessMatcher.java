package io.github.richasy.hearthharvest.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Pure, runtime-independent exact backtracking matcher for shapeless recipe slots.
 * Guarantees deterministic matching even when multiple tag predicates overlap on the same items.
 */
public final class ShapelessMatcher {
    private ShapelessMatcher() {}

    /**
     * Checks whether all non-empty items in {@code inputs} form a one-to-one bijection
     * satisfying {@code predicates}.
     */
    public static <T> boolean matchesExact(
        List<? extends Predicate<T>> predicates,
        List<T> inputs,
        Predicate<T> isEmpty
    ) {
        List<T> nonEmpty = new ArrayList<>();
        for (T item : inputs) {
            if (!isEmpty.test(item)) {
                nonEmpty.add(item);
            }
        }
        if (nonEmpty.size() != predicates.size()) {
            return false;
        }
        boolean[] used = new boolean[nonEmpty.size()];
        return backtrack(predicates, nonEmpty, used, 0);
    }

    private static <T> boolean backtrack(
        List<? extends Predicate<T>> predicates,
        List<T> items,
        boolean[] used,
        int index
    ) {
        if (index == predicates.size()) {
            return true;
        }
        Predicate<T> req = predicates.get(index);
        for (int i = 0; i < items.size(); i++) {
            if (!used[i] && req.test(items.get(i))) {
                used[i] = true;
                if (backtrack(predicates, items, used, index + 1)) {
                    return true;
                }
                used[i] = false;
            }
        }
        return false;
    }
}
