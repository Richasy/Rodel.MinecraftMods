package io.github.richasy.hearthharvest;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.advancement.HearthAdvancements;
import io.github.richasy.hearthharvest.content.agriculture.RightClickHarvestHandler;
import io.github.richasy.hearthharvest.content.culinary.CulinaryMetadataCatalog;
import io.github.richasy.hearthharvest.content.culinary.FilledCopperCupItem;
import io.github.richasy.hearthharvest.content.culinary.HearthComponents;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishPlacementHandler;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalAttachment;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalService;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalAttachment;
import io.github.richasy.hearthharvest.content.fishing.FishingNetworking;
import io.github.richasy.hearthharvest.content.fishing.FishingSessionManager;
import io.github.richasy.hearthharvest.content.fishing.FishingShoalManager;
import io.github.richasy.hearthharvest.content.recipe.HearthRecipes;
import io.github.richasy.hearthharvest.content.recipe.KitchenRecipeSync;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthCreativeTab;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import io.github.richasy.hearthharvest.content.tool.HearthEntities;
import io.github.richasy.hearthharvest.content.worldgen.HearthStructures;
import io.github.richasy.hearthharvest.content.workstation.HearthBlockEntities;
import io.github.richasy.hearthharvest.content.workstation.HearthMenus;
import io.github.richasy.hearthharvest.integration.ChefVillagerIntegration;
import io.github.richasy.hearthharvest.integration.DispenserIntegration;
import io.github.richasy.hearthharvest.integration.FlammabilityIntegration;
import io.github.richasy.hearthharvest.integration.LootTableIntegration;
import io.github.richasy.hearthharvest.integration.VillagerInteractionIntegration;
import io.github.richasy.hearthharvest.integration.WorldGenIntegration;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entrypoint for Hearth & Harvest — a clean-architecture Minecraft 26.3 Fabric rewrite
 * of Farmer's Delight with public add-on APIs, typed config, and modular content catalogs.
 */
public final class HearthAndHarvest implements ModInitializer {
    public static final String MOD_ID = HearthHarvestApi.MOD_ID;
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return HearthHarvestApi.id(path);
    }

    @Override
    public void onInitialize() {
        HearthConfigLoader.loadDefault();

        HearthEffects.register();
        HearthSounds.register();
        HearthComponents.register();
        TasteJournalAttachment.register();
        AnglerJournalAttachment.register();
        HearthBlocks.register();
        HearthItems.register();
        FilledCopperCupItem.registerServingAdapter();
        CulinaryMetadataCatalog.register();
        HearthBlockEntities.register();
        HearthMenus.register();
        HearthEntities.register();
        HearthRecipes.register();
        KitchenRecipeSync.register();
        FishingNetworking.register();
        HearthAdvancements.register();
        HearthStructures.register();
        ChefVillagerIntegration.register();
        HearthCreativeTab.register();

        PlatedDishPlacementHandler.register();
        RightClickHarvestHandler.register();
        TasteJournalService.registerEvents();
        FishingShoalManager.registerEvents();
        FishingSessionManager.registerEvents();
        LootTableIntegration.register();
        WorldGenIntegration.register();
        FlammabilityIntegration.register();
        VillagerInteractionIntegration.register();
        DispenserIntegration.register();

        LOGGER.info(
            "Initialized Hearth & Harvest (Minecraft 26.3 Fabric) with {} creative items",
            HearthItems.creativeItems().size()
        );
    }
}
