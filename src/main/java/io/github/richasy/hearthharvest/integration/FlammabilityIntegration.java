package io.github.richasy.hearthharvest.integration;

import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;

/** Registers fire spread and burn rates for woven, straw, and wild foliage blocks. */
public final class FlammabilityIntegration {
    private FlammabilityIntegration() {}

    public static void register() {
        FlammableBlockRegistry registry = FlammableBlockRegistry.getDefaultInstance();
        registry.add(HearthBlocks.STRAW_BALE, 60, 20);
        registry.add(HearthBlocks.RICE_BALE, 60, 20);
        registry.add(HearthBlocks.ROPE, 60, 100);
        registry.add(HearthBlocks.SAFETY_NET, 60, 100);
        registry.add(HearthBlocks.TATAMI, 60, 20);
        registry.add(HearthBlocks.FULL_TATAMI_MAT, 60, 20);
        registry.add(HearthBlocks.HALF_TATAMI_MAT, 60, 20);
        registry.add(HearthBlocks.CANVAS_RUG, 60, 20);
        registry.add(HearthBlocks.BASKET, 60, 20);
        registry.add(HearthBlocks.WOODEN_BASKET, 60, 20);
        registry.add(HearthBlocks.ROPE_FENCE, 60, 20);
        registry.add(HearthBlocks.ROPE_FENCE_GATE, 60, 20);
        registry.add(HearthBlocks.WILD_CABBAGES, 60, 100);
        registry.add(HearthBlocks.WILD_ONIONS, 60, 100);
        registry.add(HearthBlocks.WILD_TOMATOES, 60, 100);
        registry.add(HearthBlocks.WILD_CARROTS, 60, 100);
        registry.add(HearthBlocks.WILD_POTATOES, 60, 100);
        registry.add(HearthBlocks.WILD_BEETROOTS, 60, 100);
        registry.add(HearthBlocks.WILD_RICE, 60, 100);
        registry.add(HearthBlocks.SANDY_SHRUB, 60, 100);
        registry.add(HearthBlocks.WOODEN_TRELLIS, 5, 20);
        registry.add(HearthBlocks.PLANTER_BOX, 5, 20);
        registry.add(HearthBlocks.SCARECROW, 30, 60);
        registry.add(HearthBlocks.WILD_CORN, 60, 100);
        registry.add(HearthBlocks.WILD_GRAPES, 60, 100);
        registry.add(HearthBlocks.WILD_SOYBEANS, 60, 100);
        registry.add(HearthBlocks.WILD_GARLIC, 60, 100);
        registry.add(HearthBlocks.WILD_SWEET_POTATOES, 60, 100);
        registry.add(HearthBlocks.WILD_CUCUMBERS, 60, 100);
        registry.add(HearthBlocks.WILD_BELL_PEPPERS, 60, 100);
        registry.add(HearthBlocks.WILD_STRAWBERRIES, 60, 100);
        registry.add(HearthBlocks.WILD_COFFEE_BUSH, 60, 100);
        registry.add(HearthBlocks.LEMON_LEAVES, 30, 60);
        registry.add(HearthBlocks.PEACH_LEAVES, 30, 60);
    }
}
