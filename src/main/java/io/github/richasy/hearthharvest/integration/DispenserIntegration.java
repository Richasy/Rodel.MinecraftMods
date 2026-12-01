package io.github.richasy.hearthharvest.integration;

import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.world.level.block.DispenserBlock;

/** Registers vanilla Dispenser behaviors for Hearth & Harvest throwable items. */
public final class DispenserIntegration {
    private DispenserIntegration() {}

    public static void register() {
        DispenserBlock.registerProjectileBehavior(HearthItems.ROTTEN_TOMATO);
    }
}
