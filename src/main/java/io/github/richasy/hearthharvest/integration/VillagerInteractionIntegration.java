package io.github.richasy.hearthharvest.integration;

import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.fabricmc.fabric.api.registry.VillagerInteractionRegistries;

/** Registers Hearth & Harvest crops and seeds for Farmer Villager harvesting and composting behavior. */
public final class VillagerInteractionIntegration {
    private VillagerInteractionIntegration() {}

    public static void register() {
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.CABBAGE);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.CABBAGE_SEEDS);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.TOMATO);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.TOMATO_SEEDS);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.ONION);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.RICE);

        VillagerInteractionRegistries.registerCompostable(HearthItems.CABBAGE_SEEDS);
        VillagerInteractionRegistries.registerCompostable(HearthItems.TOMATO_SEEDS);
        VillagerInteractionRegistries.registerCompostable(HearthItems.RICE);
    }
}
