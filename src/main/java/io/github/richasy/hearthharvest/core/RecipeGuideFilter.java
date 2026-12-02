package io.github.richasy.hearthharvest.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure domain logic powering the in-game Workstation Recipe Book drawer: search filtering,
 * inventory-aware craftability evaluation (with exact multi-slot consumption accounting),
 * and pagination bounds.
 */
public final class RecipeGuideFilter {
    private RecipeGuideFilter() {}

    /** Workstation categories supported by the in-game Kitchen Recipe Book. */
    public enum WorkstationRecipeStation {
        COOKING_POT(0, "hearthharvest.container.recipe_book.title.cooking_pot", true),
        FERMENTING_KEG(1, "hearthharvest.container.recipe_book.title.keg", true),
        COPPER_KETTLE(2, "hearthharvest.container.recipe_book.title.kettle", true),
        CUTTING_BOARD(3, "hearthharvest.container.recipe_book.title.cutting_board", false);

        private final int id;
        private final String titleKey;
        private final boolean supportsQuickFill;

        WorkstationRecipeStation(int id, String titleKey, boolean supportsQuickFill) {
            this.id = id;
            this.titleKey = titleKey;
            this.supportsQuickFill = supportsQuickFill;
        }

        /** Returns the wire protocol ordinal for this station. */
        public int id() {
            return id;
        }

        /** Returns the localized translation key for this station's recipe drawer header. */
        public String titleKey() {
            return titleKey;
        }

        /** Returns true when this station supports server-side quick-fill from inventory. */
        public boolean supportsQuickFill() {
            return supportsQuickFill;
        }

        /** Resolves a station from its serialized ordinal, defaulting to {@link #COOKING_POT}. */
        public static WorkstationRecipeStation fromId(int id) {
            for (WorkstationRecipeStation s : values()) {
                if (s.id == id) {
                    return s;
                }
            }
            return COOKING_POT;
        }
    }

    /** Lightweight query projection for one recipe entry used during filtering and craftability checks. */
    public record SearchableEntry(
        String searchableText,
        List<Set<String>> requiredIngredientChoices
    ) {}

    /**
     * Returns {@code true} if the given inventory item counts can simultaneously satisfy every
     * ingredient slot of a recipe (using exact backtracking when ingredients share overlapping tags).
     *
     * @param requiredChoices list of accepted item IDs for each ingredient slot
     * @param inventoryCounts available item counts keyed by item ID
     * @return {@code true} when at least one complete set can be assembled
     */
    public static boolean canCraftFromInventory(
        List<Set<String>> requiredChoices,
        Map<String, Integer> inventoryCounts
    ) {
        if (requiredChoices == null || requiredChoices.isEmpty()) {
            return false;
        }
        if (inventoryCounts == null || inventoryCounts.isEmpty()) {
            return false;
        }
        Map<String, Integer> remaining = new HashMap<>(inventoryCounts);
        return backtrackAssign(requiredChoices, 0, remaining);
    }

    private static boolean backtrackAssign(
        List<Set<String>> requiredChoices,
        int index,
        Map<String, Integer> remaining
    ) {
        if (index >= requiredChoices.size()) {
            return true;
        }
        Set<String> choices = requiredChoices.get(index);
        if (choices == null || choices.isEmpty()) {
            return false;
        }
        for (String itemId : choices) {
            int count = remaining.getOrDefault(itemId, 0);
            if (count > 0) {
                remaining.put(itemId, count - 1);
                if (backtrackAssign(requiredChoices, index + 1, remaining)) {
                    return true;
                }
                remaining.put(itemId, count);
            }
        }
        return false;
    }

    /**
     * Filters entries by case-insensitive whitespace-tokenized search query and optional craftable-only mode.
     *
     * @param entries         full ordered recipe projections
     * @param query           raw user search text
     * @param craftableOnly   when true, excludes entries that cannot be crafted from {@code inventoryCounts}
     * @param inventoryCounts available player inventory counts
     * @return indices into {@code entries} matching the filter criteria
     */
    public static List<Integer> filterIndices(
        List<SearchableEntry> entries,
        String query,
        boolean craftableOnly,
        Map<String, Integer> inventoryCounts
    ) {
        List<Integer> matched = new ArrayList<>();
        if (entries == null || entries.isEmpty()) {
            return matched;
        }
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String[] tokens = normalized.isEmpty() ? new String[0] : normalized.split("\s+");
        for (int i = 0; i < entries.size(); i++) {
            SearchableEntry entry = entries.get(i);
            if (tokens.length > 0 && !matchesTokens(entry.searchableText(), tokens)) {
                continue;
            }
            if (craftableOnly && !canCraftFromInventory(entry.requiredIngredientChoices(), inventoryCounts)) {
                continue;
            }
            matched.add(i);
        }
        return matched;
    }

    private static boolean matchesTokens(String text, String[] tokens) {
        String hay = text == null ? "" : text.toLowerCase(Locale.ROOT);
        for (String token : tokens) {
            if (!hay.contains(token)) {
                return false;
            }
        }
        return true;
    }

    /** Computes the total page count (always at least 1) for {@code totalItems} and {@code pageSize}. */
    public static int totalPages(int totalItems, int pageSize) {
        if (totalItems <= 0 || pageSize <= 0) {
            return 1;
        }
        return (totalItems + pageSize - 1) / pageSize;
    }

    /** Clamps a zero-based page index into valid bounds {@code [0, totalPages - 1]}. */
    public static int clampPage(int page, int totalItems, int pageSize) {
        int maxPage = totalPages(totalItems, pageSize) - 1;
        return Math.max(0, Math.min(page, maxPage));
    }
}
