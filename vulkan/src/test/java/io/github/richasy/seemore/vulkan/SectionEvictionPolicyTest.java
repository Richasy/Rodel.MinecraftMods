package io.github.richasy.seemore.vulkan;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.vulkan.render.SeeMoreVulkanRenderer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SectionEvictionPolicyTest {
    @Test
    void farFineLodSectionsEvictBeforeNearbyL0AndBeforeCoarseHorizonShells() {
        int camX = 0;
        int camZ = 0;

        // Nearby L0 section (~48 blocks away)
        long nearL0 = LodSectionKey.pack(0, 1, 2, 1);
        // Far L0 section (~2048 blocks away, well outside L0 split radius)
        long farL0 = LodSectionKey.pack(0, 64, 2, 0);
        // Far L4 horizon section (~4096 blocks away, active horizon shell)
        long farL4 = LodSectionKey.pack(4, 8, 0, 0);
        // Very far L5 horizon section (~8192 blocks away)
        long farL5 = LodSectionKey.pack(5, 8, 0, 0);

        double nearL0Score = SeeMoreVulkanRenderer.computeEvictionScore(nearL0, camX, camZ);
        double farL0Score = SeeMoreVulkanRenderer.computeEvictionScore(farL0, camX, camZ);
        double farL4Score = SeeMoreVulkanRenderer.computeEvictionScore(farL4, camX, camZ);
        double farL5Score = SeeMoreVulkanRenderer.computeEvictionScore(farL5, camX, camZ);

        assertTrue(farL0Score > nearL0Score * 10.0, "Far L0 must evict long before nearby L0");
        assertTrue(farL0Score > farL4Score, "Far L0 beyond split radius must evict before distant L4 horizon");
        assertTrue(farL0Score > farL5Score, "Far L0 beyond split radius must evict before distant L5 horizon");
    }
}
