package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.core.TrellisTopology.TrellisShape;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class Phase3AgricultureMathTest {
    @Test
    void harvestOffsetsDurabilityAndStrawMathBehaveDeterministically() {
        assertEquals(1, HarvestCalculator.squareOffsets(0).size());
        assertEquals(9, HarvestCalculator.squareOffsets(1).size());
        assertEquals(25, HarvestCalculator.squareOffsets(2).size());

        assertEquals(0, HarvestCalculator.scytheDurabilityCost(0));
        assertEquals(1, HarvestCalculator.scytheDurabilityCost(1));
        assertEquals(2, HarvestCalculator.scytheDurabilityCost(4));
        assertEquals(5, HarvestCalculator.scytheDurabilityCost(9));

        assertEquals(0.65F, HarvestCalculator.scytheStrawChance(0), 1e-5F);
        assertEquals(0.95F, HarvestCalculator.scytheStrawChance(3), 1e-5F);
        assertEquals(1, HarvestCalculator.scytheStrawBonusCount(0, 0.2F));
        assertEquals(2, HarvestCalculator.scytheStrawBonusCount(2, 0.1F));
        assertEquals(0, HarvestCalculator.scytheStrawBonusCount(0, 0.9F));
        assertEquals(2, HarvestCalculator.remainingAfterReplant(3));
        assertEquals(0, HarvestCalculator.remainingAfterReplant(0));
    }

    @Test
    void irrigationSprinklerWateringCanAndScarecrowAuraRespectBounds() {
        assertTrue(IrrigationCalculator.isWithinSprinklerRange(0, 64, 0, 4, 63, -4, 4));
        assertFalse(IrrigationCalculator.isWithinSprinklerRange(0, 64, 0, 5, 64, 0, 4));
        assertFalse(IrrigationCalculator.isWithinSprinklerRange(0, 64, 0, 0, 66, 0, 4));

        assertEquals(0.0F, IrrigationCalculator.sprinklerRotorDegrees(100L, 0.5F, false), 1e-5F);
        assertEquals(55.0F, IrrigationCalculator.sprinklerRotorDegrees(5L, 0.5F, true), 1e-4F);
        assertEquals(0.0F, IrrigationCalculator.sprinklerRotorDegrees(36L, 0.0F, true), 1e-4F);

        assertEquals(0, IrrigationCalculator.wateringCanBarWidth(0, 32));
        assertEquals(7, IrrigationCalculator.wateringCanBarWidth(16, 32));
        assertEquals(13, IrrigationCalculator.wateringCanBarWidth(32, 32));

        assertTrue(IrrigationCalculator.isWithinScarecrowAura(10, 64, 10, 16, 66, 4, 6));
        assertFalse(IrrigationCalculator.isWithinScarecrowAura(10, 64, 10, 17, 64, 10, 6));
        assertEquals(0.0F, IrrigationCalculator.scarecrowEffectiveChance(0.25F, 0), 1e-5F);
        assertEquals(0.25F, IrrigationCalculator.scarecrowEffectiveChance(0.25F, 1), 1e-5F);
        assertEquals(0.3125F, IrrigationCalculator.scarecrowEffectiveChance(0.25F, 2), 1e-5F);
        assertEquals(0.35F, IrrigationCalculator.scarecrowEffectiveChance(0.25F, 5), 1e-5F);
    }

    @Test
    void trellisTopologyResolvesPostsWallsCrossesAndOverheadCanopies() {
        assertEquals(TrellisShape.POST, TrellisTopology.resolveShape(false, false, false, false, true, false));
        assertEquals(TrellisShape.WALL_X, TrellisTopology.resolveShape(false, false, true, false, true, false));
        assertEquals(TrellisShape.WALL_Z, TrellisTopology.resolveShape(true, true, false, false, false, true));
        assertEquals(TrellisShape.CROSS, TrellisTopology.resolveShape(true, false, true, false, true, false));
        assertEquals(TrellisShape.CANOPY, TrellisTopology.resolveShape(false, false, true, true, false, false));
        assertEquals(TrellisShape.POST, TrellisTopology.resolveShape(false, false, false, false, false, false));

        assertTrue(TrellisTopology.canClimbUp(2, false));
        assertFalse(TrellisTopology.canClimbUp(4, false));
        assertFalse(TrellisTopology.canClimbUp(2, true));
        assertTrue(TrellisTopology.canSpreadAcrossCanopy(2, false));
        assertFalse(TrellisTopology.canSpreadAcrossCanopy(3, false));
        assertFalse(TrellisTopology.canSpreadAcrossCanopy(1, true));
    }

    @Test
    void fruitTreeLifecycleAndShearFortuneDropsScaleProperly() {
        assertEquals(FruitTreeCalculator.STAGE_FLOWERING, FruitTreeCalculator.nextStage(FruitTreeCalculator.STAGE_LEAF));
        assertEquals(FruitTreeCalculator.STAGE_FRUITING, FruitTreeCalculator.nextStage(FruitTreeCalculator.STAGE_FLOWERING));
        assertEquals(FruitTreeCalculator.STAGE_FRUITING, FruitTreeCalculator.nextStage(FruitTreeCalculator.STAGE_FRUITING));
        assertFalse(FruitTreeCalculator.canHarvest(FruitTreeCalculator.STAGE_FLOWERING));
        assertTrue(FruitTreeCalculator.canHarvest(FruitTreeCalculator.STAGE_FRUITING));
        assertEquals(FruitTreeCalculator.STAGE_LEAF, FruitTreeCalculator.stageAfterHarvest());

        assertEquals(1, FruitTreeCalculator.harvestDropCount(false, 3, 0, 0.0F));
        assertEquals(2, FruitTreeCalculator.harvestDropCount(false, 0, 1, 0.0F));
        assertEquals(2, FruitTreeCalculator.harvestDropCount(true, 0, 0, 0.9F));
        assertEquals(5, FruitTreeCalculator.harvestDropCount(true, 3, 0, 0.1F));
    }
}
