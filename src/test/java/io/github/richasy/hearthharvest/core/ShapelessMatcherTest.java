package io.github.richasy.hearthharvest.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

final class ShapelessMatcherTest {
    @Test
    void matchesOrderIndependentAndHandlesOverlappingPredicates() {
        List<Predicate<String>> recipe = List.of(
            s -> s.equals("cabbage") || s.equals("onion"),
            s -> s.equals("cabbage")
        );
        // Greedy matching would fail if "cabbage" consumed predicate 0, leaving "onion" for predicate 1.
        // Backtracking bipartite matching must succeed!
        assertTrue(ShapelessMatcher.matchesExact(recipe, List.of("cabbage", "", "onion", ""), String::isEmpty));
        assertTrue(ShapelessMatcher.matchesExact(recipe, List.of("onion", "cabbage"), String::isEmpty));
    }

    @Test
    void rejectsExtraOrMissingInputs() {
        List<Predicate<String>> recipe = List.of("beef"::equals, "carrot"::equals);
        assertFalse(ShapelessMatcher.matchesExact(recipe, List.of("beef", "carrot", "potato"), String::isEmpty));
        assertFalse(ShapelessMatcher.matchesExact(recipe, List.of("beef"), String::isEmpty));
        assertFalse(ShapelessMatcher.matchesExact(recipe, List.of("", ""), String::isEmpty));
    }
}
