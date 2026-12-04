package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class CollectionPityCalculatorTest {
    @Test
    void crateShuffleBagDeliversEveryPoolItemBeforeRepeatingCycle() {
        CollectionPityCalculator.PityState state = CollectionPityCalculator.PityState.EMPTY;
        Set<String> seen = new HashSet<>();

        for (int i = 0; i < 4; i++) {
            var res = CollectionPityCalculator.rollCrateMysteryWithPity(
                "hearthharvest:sunken_crate",
                0.01F, // always low roll to prove shuffle-bag prevents infinite common repeats
                state,
                Set.of(),
                true,
                8
            );
            assertTrue(seen.add(res.mysteryDrop().itemId()), "Shuffle bag must not repeat within 4-item cycle: " + res.mysteryDrop().itemId());
            state = res.nextState();
        }
        assertEquals(4, seen.size());
        assertTrue(seen.contains("hearthharvest:neptune_pearl"), "Full cycle must include mythic Neptune Pearl");
        assertTrue(state.crateCycleDrawn().isEmpty(), "Completed 4-item cycle should cleanly reset for next round");
    }

    @Test
    void crateShuffleBagTracksDifferentCrateTypesIndependently() {
        var r1 = CollectionPityCalculator.rollCrateMysteryWithPity("hearthharvest:sunken_crate", 0.01F, CollectionPityCalculator.PityState.EMPTY, Set.of(), true, 8);
        var r2 = CollectionPityCalculator.rollCrateMysteryWithPity("hearthharvest:magma_lockbox", 0.01F, r1.nextState(), Set.of(), true, 8);

        assertEquals(2, r2.nextState().crateCycleDrawn().size());
        assertTrue(r2.nextState().crateCycleDrawn().stream().anyMatch(s -> s.startsWith("hearthharvest:sunken_crate|")));
        assertTrue(r2.nextState().crateCycleDrawn().stream().anyMatch(s -> s.startsWith("hearthharvest:magma_lockbox|")));
    }

    @Test
    void pearlOysterSoftAndHardPityGuaranteesUncollectedRarePearlAndResets() {
        CollectionPityCalculator.PityState dry = new CollectionPityCalculator.PityState(8, 0, 0, List.of());
        Set<String> alreadyHaveBlack = Set.of("hearthharvest:black_pearl");

        var guaranteed = CollectionPityCalculator.rollPearlOysterWithPity(0.0F, 0, dry, alreadyHaveBlack, true, 8);
        assertTrue(guaranteed.pityTriggered());
        assertEquals("hearthharvest:neptune_pearl", guaranteed.outcome().itemId());
        assertEquals(BlindBoxRarity.LEGENDARY, guaranteed.outcome().rarity());
        assertEquals(0, guaranteed.nextState().pearlDryStreak(), "Streak must reset after rare/legendary hit");
    }

    @Test
    void rareFishVariantPityRampsAndResetsCleanly() {
        float base = 0.06F;
        assertEquals(base, CollectionPityCalculator.effectiveRareVariantChance(base, 0, true, 8), 1e-5F);
        float ramped = CollectionPityCalculator.effectiveRareVariantChance(base, 8, true, 8);
        assertTrue(ramped > base, "Dry streak should smoothly increase rare variant probability");
        assertEquals(1.0F, CollectionPityCalculator.effectiveRareVariantChance(base, 16, true, 8), 1e-5F);
        assertEquals(base, CollectionPityCalculator.effectiveRareVariantChance(base, 16, false, 8), 1e-5F);

        var afterNormal = CollectionPityCalculator.recordVariantCatch(CollectionPityCalculator.PityState.EMPTY, FishVariant.NORMAL);
        assertEquals(1, afterNormal.variantDryStreak());
        var afterRare = CollectionPityCalculator.recordVariantCatch(afterNormal, FishVariant.GOLDEN);
        assertEquals(0, afterRare.variantDryStreak());
    }

    @Test
    void dredgePriorityWeightsUncollectedCuriosHigher() {
        List<String> pool = List.of("hearthharvest:conch_shell", "hearthharvest:scallop_shell");
        Set<String> owned = Set.of("hearthharvest:conch_shell");
        // conch weight = 1.0, scallop weight = 3.0 -> roll 0.30 falls into uncollected scallop_shell
        String picked = CollectionPityCalculator.pickDredgeWithUncollectedPriority(pool, owned, 0.30F, true);
        assertEquals("hearthharvest:scallop_shell", picked);
    }
}
