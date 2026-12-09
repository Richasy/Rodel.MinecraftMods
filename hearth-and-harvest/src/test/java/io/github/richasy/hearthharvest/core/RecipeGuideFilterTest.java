package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.core.RecipeGuideFilter.SearchableEntry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pure unit tests for Recipe Book search filtering, overlapping-tag craftability matching, and pagination. */
final class RecipeGuideFilterTest {
    @Test
    void overlappingTagCraftabilityRequiresDistinctInventoryItems() {
        List<Set<String>> choices = List.of(
            Set.of("minecraft:beef", "minecraft:porkchop"),
            Set.of("minecraft:beef")
        );
        assertFalse(RecipeGuideFilter.canCraftFromInventory(choices, Map.of("minecraft:beef", 1)));
        assertTrue(RecipeGuideFilter.canCraftFromInventory(choices, Map.of("minecraft:beef", 2)));
        assertTrue(RecipeGuideFilter.canCraftFromInventory(choices, Map.of("minecraft:beef", 1, "minecraft:porkchop", 1)));
    }

    @Test
    void multiTokenSearchAndCraftableFilterComposeCleanly() {
        List<SearchableEntry> entries = List.of(
            new SearchableEntry("Beef Stew 炖牛肉 beef carrot potato", List.of(Set.of("minecraft:beef"), Set.of("minecraft:carrot"))),
            new SearchableEntry("Chicken Soup 鸡汤 chicken carrot", List.of(Set.of("minecraft:chicken"), Set.of("minecraft:carrot"))),
            new SearchableEntry("Apple Cider 苹果酒 apple sugar", List.of(Set.of("minecraft:apple"), Set.of("minecraft:sugar")))
        );
        Map<String, Integer> inv = Map.of("minecraft:beef", 1, "minecraft:carrot", 2);

        assertEquals(List.of(0), RecipeGuideFilter.filterIndices(entries, "牛肉 carrot", false, inv));
        assertEquals(List.of(0, 1), RecipeGuideFilter.filterIndices(entries, "carrot", false, inv));
        assertEquals(List.of(0), RecipeGuideFilter.filterIndices(entries, "carrot", true, inv));
        assertEquals(List.of(), RecipeGuideFilter.filterIndices(entries, "cider", true, inv));
    }

    @Test
    void paginationClampsBoundsSafely() {
        assertEquals(1, RecipeGuideFilter.totalPages(0, 15));
        assertEquals(1, RecipeGuideFilter.totalPages(15, 15));
        assertEquals(3, RecipeGuideFilter.totalPages(37, 15));
        assertEquals(0, RecipeGuideFilter.clampPage(-2, 37, 15));
        assertEquals(2, RecipeGuideFilter.clampPage(99, 37, 15));
    }
}
