package dev.richasy.terravista.terrain.landscape;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RiverReachTest {
    private static final RiverReach.Settings SETTINGS = new RiverReach.Settings(8, 14, 3, 5, 16, 24, 1, 3, 1, 4, 0.9f, 0.75f);

    @Test
    void channelScaleKeepsGrowingBeyondTheMainRiverReferenceInsteadOfSaturating() {
        float previous = 0;
        var section = new RiverReach.Section();
        for (float q : new float[]{1, 2, 8, 24, 48, 96, 240}) {
            RiverReach.sample(SETTINGS, q * 8, 8, 192, 0.006f, 0, 0, 0, 0.3f, section);
            float width = section.leftWidth + section.rightWidth;
            assertTrue(width > previous, "More contributing discharge must remain meaningful downstream");
            previous = width;
        }
        RiverReach.sample(SETTINGS, 8, 8, 192, 0.006f, 0, 0, 0, 0.3f, section);
        assertTrue(section.leftWidth + section.rightWidth < 6, "A new headwater must not start as a 16-block canal");
    }

    @Test
    void gradeAndValleyConfinementChangeSectionAndCurrentWithoutChangingTheDischarge() {
        var lowland = new RiverReach.Section();
        var confined = new RiverReach.Section();
        RiverReach.sample(SETTINGS, 100, 8, 192, 0.002f, 0, 0, 0, 0.3f, lowland);
        RiverReach.sample(SETTINGS, 100, 8, 192, 0.06f, 1, 0, 0, 0.3f, confined);
        assertTrue(confined.leftWidth < lowland.leftWidth);
        assertTrue(confined.strength > lowland.strength);
        assertTrue(lowland.strengthAt(lowland.leftWidth * 0.9f) < lowland.strengthAt(0),
                "The banks must not carry the same current as the thalweg");
    }

    @Test
    void aBendFormsAWiderDeeperPoolEvenBeforeAnotherTributaryJoins() {
        var straight = new RiverReach.Section();
        var pool = new RiverReach.Section();
        RiverReach.sample(SETTINGS, 160, 8, 192, 0.004f, 0, 0, 0, 0.3f, straight);
        RiverReach.sample(SETTINGS, 160, 8, 192, 0.004f, 0, 0.8f, 0, 0.3f, pool);
        assertTrue(pool.leftWidth + pool.rightWidth > straight.leftWidth + straight.rightWidth);
        assertTrue(pool.depth > straight.depth);
        assertTrue(pool.strength < straight.strength);
    }

    @Test
    void oppositeBendsMirrorPointBarsAndScourWithoutClosingTheConnectedWetCenter() {
        var left = new RiverReach.Section();
        var right = new RiverReach.Section();
        RiverReach.sample(SETTINGS, 160, 8, 192, 0.004f, 0.2f, 0.8f, 0, 0.3f, left);
        RiverReach.sample(SETTINGS, 160, 8, 192, 0.004f, 0.2f, -0.8f, 0, 0.3f, right);
        assertEquals(left.leftWidth, right.rightWidth, 0);
        assertEquals(left.leftBankWidth, right.rightBankWidth, 0);
        assertTrue(left.thalweg < 0 && right.thalweg > 0);
        assertTrue(left.depthAt(-left.rightWidth * 0.45f) > left.depthAt(left.leftWidth * 0.45f));
        assertTrue(left.depthAt(left.leftWidth) < 0, "The inside bend should support a shallow exposed point bar");
        assertTrue(left.depthAt(0) > 0 && right.depthAt(0) > 0);
    }

    @Test
    void valleyProfilesDifferentiateFloodplainTerracesAndGorgesWithoutBankLeaks() {
        var floodplain = new RiverReach.ValleySample();
        var terraced = new RiverReach.ValleySample();
        var gorge = new RiverReach.ValleySample();
        float water = 64f, wall = 116f;

        // Near the water's edge, every valley archetype keeps the bank safely above waterline.
        for (float style : new float[]{0.1f, 0.5f, 0.9f}) {
            for (float outside : new float[]{0.2f, 1.5f, 3.5f}) {
                RiverReach.sampleValley(outside, 12f, 68f, water, 3f, wall, 0.2f, 0.6f, style, 0.5f, 0f, 0.05f, gorge);
                assertTrue(gorge.targetHeight >= water + 1.05f - 0.001f,
                        "Bank profile must never dip below waterline at outside=" + outside);
            }
        }

        // Mid-valley: gorge climbs much steeper than floodplain; terraced canyon exposes terraceStrength.
        RiverReach.sampleValley(22f, 12f, 72f, water, 2.5f, wall, 0f, 0.05f, 0.1f, 0f, 0.5f, 0.5f, floodplain);
        RiverReach.sampleValley(26f, 12f, 72f, water, 2.5f, wall, 0f, 0.45f, 0.52f, 0.7f, 0f, 0.5f, terraced);
        RiverReach.sampleValley(22f, 12f, 72f, water, 2.5f, wall, 0f, 0.85f, 0.9f, 0.6f, 0f, 0.5f, gorge);
        assertTrue(gorge.targetHeight > floodplain.targetHeight + 8f,
                "Incised gorge wall must rise steeper than alluvial floodplain: " + gorge.targetHeight + " vs " + floodplain.targetHeight);
        assertTrue(gorge.gorgeStrength > 0.25f, "Expected strong gorge signal");
        assertTrue(terraced.terraceStrength > 0.05f, "Expected terraced canyon signal");
    }
}
