package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.culinary.ConsumeMotionStyle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pure domain tests for workstation interaction curves, consume animations, and Taste Journal math. */
final class WorkstationAndAnimationMathTest {
    @Test
    void workstationInteractionCurvesStayBoundedAndDeterministic() {
        assertEquals(0.5F, WorkstationInteractionMath.animationProgress(105, 0.0F, 100, 10), 1e-4F);
        assertEquals(1.0F, WorkstationInteractionMath.animationProgress(120, 0.0F, 100, 10), 1e-4F);
        assertTrue(WorkstationInteractionMath.canTrigger(120, 100, 10));
        assertFalse(WorkstationInteractionMath.canTrigger(105, 100, 10));

        assertEquals(30, WorkstationInteractionMath.computeStirBoostTicks(200, 0.15F));
        assertEquals(100, WorkstationInteractionMath.computeStirBoostTicks(200, 5.0F));

        assertEquals(0.42F, WorkstationInteractionMath.skilletTossHeight(0.5F, 0.42F), 1e-4F);
        assertEquals(0.0F, WorkstationInteractionMath.skilletTossHeight(0.0F, 0.42F), 1e-4F);
        assertEquals(0.0F, WorkstationInteractionMath.skilletTossHeight(1.0F, 0.42F), 1e-4F);

        assertEquals(1.0F, WorkstationInteractionMath.cuttingChopImpulse(0.25F), 1e-4F);
        assertEquals(0.0F, WorkstationInteractionMath.cuttingChopImpulse(1.0F), 1e-4F);
    }

    @Test
    void consumeAnimationProducesProgressiveBitesForFoodAndTiltForDrinks() {
        var earlyBite = ConsumeAnimationMath.computePose(30, 32, 0.0F, ConsumeMotionStyle.CRISP_BITE, true, 1.0F);
        var lateBite = ConsumeAnimationMath.computePose(4, 32, 0.0F, ConsumeMotionStyle.CRISP_BITE, true, 1.0F);
        assertTrue(lateBite.biteStage() > earlyBite.biteStage());
        assertTrue(lateBite.itemScale() < earlyBite.itemScale());
        assertTrue(lateBite.itemScale() >= 0.55F);

        var drinkPose = ConsumeAnimationMath.computePose(8, 32, 0.0F, ConsumeMotionStyle.BOTTLE_DRINK, true, 1.0F);
        assertEquals(1.0F, drinkPose.itemScale(), 1e-4F);
        assertTrue(drinkPose.rotXDegrees() > 30.0F, "Bottle drinking should visibly tilt toward player");

        var disabled = ConsumeAnimationMath.computePose(10, 32, 0.0F, ConsumeMotionStyle.STANDARD_EAT, true, 0.0F);
        assertEquals(ConsumeAnimationMath.ConsumePose.IDENTITY, disabled);
    }

    @Test
    void tasteJournalProgressionRespectsMilestonesAndCaps() {
        var start = TasteJournalCalculator.summarize(0, 5, 5);
        assertEquals(0, start.bonusHearts());
        assertEquals(5, start.dishesUntilNextHeart());
        assertFalse(start.atMaxBonus());

        var tier1 = TasteJournalCalculator.summarize(5, 5, 5);
        assertEquals(1, tier1.bonusHearts());
        assertEquals(2.0, tier1.bonusMaxHealth(), 1e-6);
        assertEquals(5, tier1.dishesUntilNextHeart());
        assertTrue(TasteJournalCalculator.unlockedNewHeart(4, 5, 5, 5));
        assertFalse(TasteJournalCalculator.unlockedNewHeart(5, 6, 5, 5));

        var maxed = TasteJournalCalculator.summarize(40, 5, 5);
        assertEquals(5, maxed.bonusHearts());
        assertEquals(10.0, maxed.bonusMaxHealth(), 1e-6);
        assertTrue(maxed.atMaxBonus());
        assertEquals(0, maxed.dishesUntilNextHeart());

        var noBonus = TasteJournalCalculator.summarize(15, 5, 0);
        assertEquals(0, noBonus.bonusHearts());
        assertTrue(noBonus.atMaxBonus());
    }
}
