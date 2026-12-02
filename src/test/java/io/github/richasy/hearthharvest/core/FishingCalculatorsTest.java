package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.aquaculture.PondStatusSnapshot;
import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishHabitat;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive offline unit tests for all 6 v0.5.0 pure fishing & aquaculture calculators.
 */
final class FishingCalculatorsTest {

    // -------------------------------------------------------------------------
    // 1. FishingLootCalculator
    // -------------------------------------------------------------------------

    @Test
    void fluidAccessRequiresMatchingDimensionalHook() {
        assertTrue(FishingLootCalculator.canFishInFluid(FluidMedium.WATER, RodTackleSpec.EMPTY));
        assertFalse(FishingLootCalculator.canFishInFluid(FluidMedium.LAVA, RodTackleSpec.EMPTY));
        assertFalse(FishingLootCalculator.canFishInFluid(FluidMedium.VOID, RodTackleSpec.EMPTY));

        RodTackleSpec lavaRod = RodTackleSpec.EMPTY.withHook(RodTackleSpec.HOOK_LAVA);
        RodTackleSpec voidRod = RodTackleSpec.EMPTY.withHook(RodTackleSpec.HOOK_VOID);
        assertTrue(FishingLootCalculator.canFishInFluid(FluidMedium.LAVA, lavaRod));
        assertFalse(FishingLootCalculator.canFishInFluid(FluidMedium.VOID, lavaRod));
        assertTrue(FishingLootCalculator.canFishInFluid(FluidMedium.VOID, voidRod));
        assertFalse(FishingLootCalculator.canFishInFluid(FluidMedium.LAVA, voidRod));
    }

    @Test
    void biteWaitTicksDecreaseMonotonicallyAndClampAtTwenty() {
        RodTackleSpec fastTackle = new RodTackleSpec("", RodTackleSpec.BOBBER_BELL, RodTackleSpec.BAIT_WORM);
        int base = FishingLootCalculator.computeBiteWaitTicks(300, 0, false, false, RodTackleSpec.EMPTY);
        int withRain = FishingLootCalculator.computeBiteWaitTicks(300, 0, false, true, RodTackleSpec.EMPTY);
        int withShoal = FishingLootCalculator.computeBiteWaitTicks(300, 0, true, true, RodTackleSpec.EMPTY);
        int withTackle = FishingLootCalculator.computeBiteWaitTicks(300, 0, true, true, fastTackle);
        int withLure = FishingLootCalculator.computeBiteWaitTicks(300, 3, true, true, fastTackle);

        assertEquals(300, base);
        assertTrue(withRain < base);
        assertTrue(withShoal < withRain);
        assertTrue(withTackle < withShoal);
        assertTrue(withLure <= withTackle);
        assertTrue(withLure >= 20);
        assertEquals(20, FishingLootCalculator.computeBiteWaitTicks(25, 5, true, true, fastTackle));
    }

    @Test
    void rollCatchRespectsDredgeGradeLengthBandVariantAndTreasure() {
        RodTackleSpec trophyLuminous = new RodTackleSpec(
            RodTackleSpec.HOOK_DREDGE,
            RodTackleSpec.BOBBER_LUMINOUS,
            RodTackleSpec.BAIT_GRAIN
        );
        var ctx = new FishingLootCalculator.CatchContext(
            FishHabitat.FRESHWATER, FluidMedium.WATER,
            true, true, true, true, false, true, 2, trophyLuminous
        );

        var outcome = FishingLootCalculator.rollCatch(
            ctx, 0.05F, 0.10F,
            0.30F, // < 0.42 dredge hook threshold -> dredge
            0.10F, // species
            0.05F, // trophy grade
            0.90F, // near top of trophy length band
            0.01F, // rare variant triggered
            0.20F  // treasure bubble triggered
        );

        assertTrue(outcome.isNonFishDredge());
        assertTrue(FishSpeciesCatalog.byId(outcome.speciesId()).isPresent());
        assertEquals(FishGrade.TROPHY, outcome.grade());
        FishSpeciesDef species = FishSpeciesCatalog.byId(outcome.speciesId()).orElseThrow();
        assertTrue(outcome.lengthCm() >= species.minLengthCm());
        assertTrue(outcome.variant().isRare());
        assertTrue(outcome.hasTreasureBubble());

        var normalOutcome = FishingLootCalculator.rollCatch(
            ctx, 0.05F, 0.10F,
            0.90F, 0.50F, 0.99F, 0.0F, 0.99F, 0.99F
        );
        assertFalse(normalOutcome.isNonFishDredge());
        assertEquals(FishGrade.STANDARD, normalOutcome.grade());
        assertEquals(FishVariant.NORMAL, normalOutcome.variant());
        assertFalse(normalOutcome.hasTreasureBubble());
    }

    @Test
    void pearlOysterShuckingHasFourTiersAndFortuneShiftsRarityUp() {
        var common = FishingLootCalculator.rollPearlOyster(0.05F, 0);
        var uncommon = FishingLootCalculator.rollPearlOyster(0.55F, 0);
        var rare = FishingLootCalculator.rollPearlOyster(0.85F, 0);
        var legendary = FishingLootCalculator.rollPearlOyster(0.98F, 0);

        assertEquals(BlindBoxRarity.COMMON, common.rarity());
        assertEquals(2, common.count());
        assertEquals(BlindBoxRarity.UNCOMMON, uncommon.rarity());
        assertEquals(BlindBoxRarity.RARE, rare.rarity());
        assertEquals(BlindBoxRarity.LEGENDARY, legendary.rarity());

        // Same mid-high roll improves with Fortune III
        var noFortune = FishingLootCalculator.rollPearlOyster(0.75F, 0);
        var fortune3 = FishingLootCalculator.rollPearlOyster(0.75F, 3);
        assertTrue(fortune3.rarity().ordinal() >= noFortune.rarity().ordinal());
    }

    @Test
    void crateLootAndDriftBottleProduceValidThematicDrops() {
        List<FishingLootCalculator.BlindBoxDrop> sunken = FishingLootCalculator.rollCrateLoot("hearthharvest:sunken_crate", 0.2F, 0.8F, 0.96F);
        List<FishingLootCalculator.BlindBoxDrop> magma = FishingLootCalculator.rollCrateLoot("hearthharvest:magma_lockbox", 0.7F, 0.2F, 0.85F);
        List<FishingLootCalculator.BlindBoxDrop> voidCoffer = FishingLootCalculator.rollCrateLoot("hearthharvest:void_coffer", 0.1F, 0.9F, 0.99F);

        assertEquals(3, sunken.size());
        assertEquals(BlindBoxRarity.LEGENDARY, sunken.getLast().rarity());
        assertEquals(3, magma.size());
        assertEquals(BlindBoxRarity.RARE, magma.getLast().rarity());
        assertEquals(3, voidCoffer.size());
        assertTrue(voidCoffer.getLast().isLiveSpecimenEgg());

        var clueSpecific = FishingLootCalculator.rollDriftBottle(List.of("hearthharvest:koi", "hearthharvest:bluefin_tuna"), 0.6F, 0.98F);
        assertEquals("hearthharvest:bluefin_tuna", clueSpecific.clueSpeciesId());
        assertEquals(BlindBoxRarity.LEGENDARY, clueSpecific.rarity());

        var clueFallback = FishingLootCalculator.rollDriftBottle(List.of(), 0.0F, 0.10F);
        assertTrue(FishSpeciesCatalog.byId(clueFallback.clueSpeciesId()).isPresent());
        assertEquals(BlindBoxRarity.COMMON, clueFallback.rarity());
    }

    // -------------------------------------------------------------------------
    // 2. ReelTensionCalculator
    // -------------------------------------------------------------------------

    @Test
    void reelTensionProgressesToCaughtOrEscapedAndRespectsTackle() {
        FishSpeciesDef trout = FishSpeciesCatalog.byId("hearthharvest:river_trout").orElseThrow();
        FishSpeciesDef elusive = FishSpeciesCatalog.byId("hearthharvest:abyssal_flounder").orElseThrow();
        RodTackleSpec steadyCork = new RodTackleSpec(RodTackleSpec.HOOK_STEADY, RodTackleSpec.BOBBER_CORK, "");

        var easyInit = ReelTensionCalculator.createInitial(trout, steadyCork, true, 0.5F);
        var hardInit = ReelTensionCalculator.createInitial(elusive, RodTackleSpec.EMPTY, false, 0.5F);
        assertTrue(easyInit.barWidth() > hardInit.barWidth());
        assertEquals(ReelTensionCalculator.INITIAL_PROGRESS, easyInit.progress(), 1e-5F);

        // Track fish actively to reach CAUGHT
        var state = easyInit;
        ReelTensionCalculator.ReelStatus status = ReelTensionCalculator.ReelStatus.ACTIVE;
        for (int i = 0; i < 120 && status == ReelTensionCalculator.ReelStatus.ACTIVE; i++) {
            boolean pull = state.barPos() < state.fishPos();
            var step = ReelTensionCalculator.step(state, trout, steadyCork, pull, 0.5F);
            state = step.nextState();
            status = step.status();
        }
        assertEquals(ReelTensionCalculator.ReelStatus.CAUGHT, status);
        assertTrue(state.perfectSoFar());

        // Never pull on a high-floating fish -> eventually ESCAPED
        var escapeState = hardInit;
        ReelTensionCalculator.ReelStatus escapeStatus = ReelTensionCalculator.ReelStatus.ACTIVE;
        for (int i = 0; i < 125 && escapeStatus == ReelTensionCalculator.ReelStatus.ACTIVE; i++) {
            var step = ReelTensionCalculator.step(escapeState, elusive, RodTackleSpec.EMPTY, false, 0.9F);
            escapeState = step.nextState();
            escapeStatus = step.status();
        }
        assertEquals(ReelTensionCalculator.ReelStatus.ESCAPED, escapeStatus);

        assertTrue(ReelTensionCalculator.isRelaxedTimingHit(0, 20));
        assertTrue(ReelTensionCalculator.isRelaxedTimingHit(10, 5)); // clamped min window 10
        assertFalse(ReelTensionCalculator.isRelaxedTimingHit(41, 60)); // clamped max window 40
        assertEquals(FishGrade.PLUMP, ReelTensionCalculator.applyReelGradeBonus(FishGrade.STANDARD, true));
        assertEquals(FishGrade.TROPHY, ReelTensionCalculator.applyReelGradeBonus(FishGrade.PLUMP, true));
        assertEquals(FishGrade.STANDARD, ReelTensionCalculator.applyReelGradeBonus(FishGrade.STANDARD, false));
    }

    // -------------------------------------------------------------------------
    // 3. FishFilletCalculator
    // -------------------------------------------------------------------------

    @Test
    void filletCalculatorScalesWithGradeFortuneAndNoneKind() {
        FishSpeciesDef trout = FishSpeciesCatalog.byId("hearthharvest:river_trout").orElseThrow();
        FishSpeciesDef urchin = FishSpeciesCatalog.byId("hearthharvest:sea_urchin").orElseThrow();

        var std = FishFilletCalculator.computeFillet(trout, FishGrade.STANDARD, 0, 0.10F);
        var plump = FishFilletCalculator.computeFillet(trout, FishGrade.PLUMP, 1, 0.60F);
        var trophy = FishFilletCalculator.computeFillet(trout, FishGrade.TROPHY, 3, 0.20F);
        var noFillet = FishFilletCalculator.computeFillet(urchin, FishGrade.TROPHY, 2, 0.20F);

        assertEquals(2, std.filletCount());
        assertEquals(1, std.roeCount());
        assertTrue(std.dropBoneMeal());

        assertEquals(5, plump.filletCount()); // 4 + 1 fortune
        assertEquals(0, plump.roeCount());

        assertEquals(7, trophy.filletCount()); // 5 + min(2, 3)
        assertEquals(2, trophy.roeCount());

        assertEquals(0, noFillet.filletCount());
        assertFalse(noFillet.dropBoneMeal());
        assertEquals(2, noFillet.roeCount());

        assertTrue(FishFilletCalculator.shouldClamDropPearl(0.11F, 0));
        assertFalse(FishFilletCalculator.shouldClamDropPearl(0.13F, 0));
        assertTrue(FishFilletCalculator.shouldClamDropPearl(0.44F, 10));
        assertFalse(FishFilletCalculator.shouldClamDropPearl(0.46F, 10));
    }

    // -------------------------------------------------------------------------
    // 4. FishPondCalculator
    // -------------------------------------------------------------------------

    @Test
    void pondEvaluationAndCycleRespectEcologyLevelsAndFeedTiers() {
        FishSpeciesDef koi = FishSpeciesCatalog.byId("hearthharvest:koi").orElseThrow();

        PondStatusSnapshot invalid = FishPondCalculator.evaluatePond(false, false, FluidMedium.WATER, 20, 2, ThermalTier.AMBIENT, koi, 4, 2);
        assertEquals(0, invalid.ecologyLevel());

        PondStatusSnapshot wrongThermal = FishPondCalculator.evaluatePond(true, false, FluidMedium.WATER, 20, 2, ThermalTier.SCORCHING, koi, 4, 2);
        assertEquals(0, wrongThermal.ecologyLevel());
        assertFalse(wrongThermal.thermalMatched());

        PondStatusSnapshot emptyPond = FishPondCalculator.evaluatePond(true, false, FluidMedium.WATER, 24, 2, ThermalTier.AMBIENT, null, 0, 0);
        assertEquals(1, emptyPond.ecologyLevel());
        assertEquals(7, emptyPond.maxFishCapacity());

        PondStatusSnapshot lv1 = FishPondCalculator.evaluatePond(true, false, FluidMedium.WATER, 8, 2, ThermalTier.AMBIENT, koi, 0, 0);
        PondStatusSnapshot lv2 = FishPondCalculator.evaluatePond(true, false, FluidMedium.WATER, 24, 2, ThermalTier.AMBIENT, koi, 2, 0);
        PondStatusSnapshot lv3 = FishPondCalculator.evaluatePond(true, false, FluidMedium.WATER, 44, 3, ThermalTier.AMBIENT, koi, 4, 1);
        assertEquals(1, lv1.ecologyLevel());
        assertEquals(4, lv1.maxFishCapacity());
        assertEquals(2, lv2.ecologyLevel());
        assertEquals(7, lv2.maxFishCapacity());
        assertEquals(3, lv3.ecologyLevel());
        assertEquals(10, lv3.maxFishCapacity());

        assertEquals(FishPondCalculator.FeedTier.MYSTIC, FishPondCalculator.FeedTier.fromItemId("hearthharvest:mystic_fish_feed"));
        assertEquals(FishPondCalculator.FeedTier.SHRIMP, FishPondCalculator.FeedTier.fromItemId("hearthharvest:shrimp_bait"));
        assertEquals(FishPondCalculator.FeedTier.GRAIN, FishPondCalculator.FeedTier.fromItemId("minecraft:wheat"));
        assertEquals(FishPondCalculator.FeedTier.NONE, FishPondCalculator.FeedTier.fromItemId("minecraft:dirt"));

        int slow = FishPondCalculator.computeCycleTicks(1000, 1, FishPondCalculator.FeedTier.NONE);
        int fast = FishPondCalculator.computeCycleTicks(1000, 3, FishPondCalculator.FeedTier.MYSTIC);
        assertTrue(fast < slow);
        assertEquals(60, FishPondCalculator.computeCycleTicks(50, 3, FishPondCalculator.FeedTier.MYSTIC));

        // Breeding + morning gift at Lv3
        var cycle = FishPondCalculator.rollCycle(lv3, koi, 4, FishPondCalculator.FeedTier.MYSTIC, 0.10F, 0.10F, 0.05F);
        assertTrue(cycle.bredNewFish());
        assertEquals(2, cycle.roeCount());
        assertFalse(cycle.producedSurplusFish());
        assertTrue(cycle.spawnedRareGift());
        assertEquals(BlindBoxRarity.LEGENDARY, cycle.giftRarity());

        // Full capacity -> surplus fish
        var fullCycle = FishPondCalculator.rollCycle(lv3, koi, 10, FishPondCalculator.FeedTier.MYSTIC, 0.10F, 0.10F, 0.99F);
        assertFalse(fullCycle.bredNewFish());
        assertTrue(fullCycle.producedSurplusFish());
        assertEquals(FishGrade.TROPHY, fullCycle.surplusGrade());
    }

    // -------------------------------------------------------------------------
    // 5. AquariumTopology
    // -------------------------------------------------------------------------

    @Test
    void aquariumTopologySelectsDeterministicControllerAndHidesInternalFaces() {
        var c1 = new AquariumTopology.Cell(10, 64, 5);
        var c2 = new AquariumTopology.Cell(11, 64, 5);
        var c3 = new AquariumTopology.Cell(10, 65, 5);
        Set<AquariumTopology.Cell> cluster = Set.of(c2, c3, c1);

        var bounds = AquariumTopology.analyzeConnectedCluster(cluster, 12);
        assertEquals(c1, bounds.controllerCell());
        assertEquals(10, bounds.minX());
        assertEquals(11, bounds.maxX());
        assertEquals(64, bounds.minY());
        assertEquals(65, bounds.maxY());
        assertEquals(3, bounds.cellCount());
        assertEquals(3, bounds.maxFishCapacity());

        assertTrue(AquariumTopology.shouldHideFace(cluster, c1, 1, 0, 0));
        assertTrue(AquariumTopology.shouldHideFace(cluster, c1, 0, 1, 0));
        assertFalse(AquariumTopology.shouldHideFace(cluster, c1, -1, 0, 0));

        assertEquals(0, AquariumTopology.computeLightLevel(false, false));
        assertEquals(12, AquariumTopology.computeLightLevel(true, false));
        assertEquals(12, AquariumTopology.computeLightLevel(false, true));
    }

    // -------------------------------------------------------------------------
    // 6. AnglerJournalCalculator
    // -------------------------------------------------------------------------

    @Test
    void anglerJournalMergesProgressAndComputesMilestones() {
        var record1 = new FishRecord("hearthharvest:koi", 50, FishGrade.STANDARD, FishVariant.NORMAL, "minecraft:overworld", 1L, "Alex");
        var record2 = new FishRecord("hearthharvest:koi", 72, FishGrade.TROPHY, FishVariant.GOLDEN, "minecraft:overworld", 2L, "Alex");

        var p1 = AnglerJournalCalculator.mergeCatch(null, record1);
        assertEquals(2, p1.stampCount()); // caught + bestLengthCm > 0
        var p2 = AnglerJournalCalculator.mergeCatch(p1, record2);
        assertEquals(72, p2.bestLengthCm());
        assertTrue(p2.rareVariantUnlocked());
        assertEquals(3, p2.stampCount());
        var p3 = AnglerJournalCalculator.mergeHomeBred(p2);
        assertEquals(4, p3.stampCount());

        Map<String, AnglerJournalCalculator.SpeciesProgress> map = new HashMap<>();
        for (int i = 0; i < 10; i++) {
            map.put("species_" + i, i == 0 ? p3 : p1);
        }
        var summary = AnglerJournalCalculator.summarize(map, 12);
        assertEquals(10, summary.speciesCaught());
        assertEquals(FishSpeciesCatalog.size(), summary.totalSpecies());
        assertEquals(10, summary.curiosCollected()); // clamped to TOTAL_CURIOS = 10
        assertEquals(1, summary.homeBredSpecies());
        assertEquals(1, summary.rareVariantsFound());
        assertEquals(2, summary.milestoneTier());
        assertEquals(0.08F, AnglerJournalCalculator.milestoneShoalBonus(summary.milestoneTier()), 1e-5F);
        assertEquals(0.18F, AnglerJournalCalculator.milestoneShoalBonus(4), 1e-5F);
    }
}

