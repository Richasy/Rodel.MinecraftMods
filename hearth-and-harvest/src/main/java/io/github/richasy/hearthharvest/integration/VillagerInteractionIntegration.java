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
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.CORN);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.CORN_KERNELS);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.GRAPES);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.SOYBEAN);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.GARLIC);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.SWEET_POTATO);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.CUCUMBER);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.CUCUMBER_SEEDS);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.BELL_PEPPER);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.BELL_PEPPER_SEEDS);
        VillagerInteractionRegistries.registerGatherableItem(HearthItems.STRAWBERRY);

        VillagerInteractionRegistries.registerCompostable(HearthItems.CABBAGE_SEEDS);
        VillagerInteractionRegistries.registerCompostable(HearthItems.TOMATO_SEEDS);
        VillagerInteractionRegistries.registerCompostable(HearthItems.RICE);
        VillagerInteractionRegistries.registerCompostable(HearthItems.CORN_KERNELS);
        VillagerInteractionRegistries.registerCompostable(HearthItems.SOYBEAN);
        VillagerInteractionRegistries.registerCompostable(HearthItems.CUCUMBER_SEEDS);
        VillagerInteractionRegistries.registerCompostable(HearthItems.BELL_PEPPER_SEEDS);
    }
}
