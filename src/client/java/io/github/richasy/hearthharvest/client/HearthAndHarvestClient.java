package io.github.richasy.hearthharvest.client;

import io.github.richasy.hearthharvest.client.hud.FishingReelHudOverlay;
import io.github.richasy.hearthharvest.client.renderer.AquacultureCageBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.AquariumTankBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.CookingPotBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.CopperSprinklerBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.CrabTrapBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.CurioShelfBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.CuttingBoardBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.FishTrophyPlaqueBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.PlatedDishBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.PondCoreBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.SkilletBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.StoveBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.SunkenCrateBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.screen.AnglerJournalScreen;
import io.github.richasy.hearthharvest.client.screen.AquacultureCageScreen;
import io.github.richasy.hearthharvest.client.screen.ClientRecipeBookCache;
import io.github.richasy.hearthharvest.client.screen.CookingPotScreen;
import io.github.richasy.hearthharvest.client.screen.CrabTrapScreen;
import io.github.richasy.hearthharvest.client.screen.KegScreen;
import io.github.richasy.hearthharvest.client.screen.KettleScreen;
import io.github.richasy.hearthharvest.client.screen.PondCoreScreen;
import io.github.richasy.hearthharvest.client.screen.TackleBoxScreen;
import io.github.richasy.hearthharvest.client.screen.TasteJournalScreen;
import io.github.richasy.hearthharvest.client.tooltip.FishTooltipHandler;
import io.github.richasy.hearthharvest.client.tooltip.FoodTooltipHandler;
import io.github.richasy.hearthharvest.content.aquaculture.AquacultureRegistries;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalItem;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalItem;
import io.github.richasy.hearthharvest.content.tool.HearthEntities;
import io.github.richasy.hearthharvest.content.workstation.HearthBlockEntities;
import io.github.richasy.hearthharvest.content.workstation.HearthMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.client.renderer.blockentity.StandingSignRenderer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/**
 * Client initializer wiring workstation screens and 26.3 render-state BERs, universal 3D dish
 * plating rendering, native food tooltips, and the Taste Journal UI screen.
 */
public final class HearthAndHarvestClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        boolean rodelUiAvailable = FabricLoader.getInstance().isModLoaded("rodel_ui_runtime");
        if (rodelUiAvailable) {
            io.github.richasy.hearthharvest.client.rodelui.RodelHearthBridge.register();
        } else {
            MenuScreens.register(HearthMenus.COOKING_POT, CookingPotScreen::new);
            MenuScreens.register(HearthMenus.KEG, KegScreen::new);
            MenuScreens.register(HearthMenus.KETTLE, KettleScreen::new);
            MenuScreens.register(HearthMenus.CRAB_TRAP, CrabTrapScreen::new);
            MenuScreens.register(AquacultureRegistries.TACKLE_BOX_MENU, TackleBoxScreen::new);
            MenuScreens.register(AquacultureRegistries.POND_CORE_MENU, PondCoreScreen::new);
            MenuScreens.register(AquacultureRegistries.AQUACULTURE_CAGE_MENU, AquacultureCageScreen::new);
            TasteJournalItem.setClientScreenOpener(player ->
                Minecraft.getInstance().gui.setScreen(new TasteJournalScreen(player))
            );
            AnglerJournalItem.setClientScreenOpener(player ->
                Minecraft.getInstance().gui.setScreen(new AnglerJournalScreen(player))
            );
        }

        BlockEntityRenderers.register(HearthBlockEntities.STOVE, StoveBlockEntityRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.COOKING_POT, CookingPotBlockEntityRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.CRAB_TRAP, CrabTrapBlockEntityRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.CUTTING_BOARD, CuttingBoardBlockEntityRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.SKILLET, SkilletBlockEntityRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.PLATED_DISH, PlatedDishBlockEntityRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.COPPER_SPRINKLER, CopperSprinklerBlockEntityRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.CANVAS_SIGN, StandingSignRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.HANGING_CANVAS_SIGN, HangingSignRenderer::new);
        BlockEntityRenderers.register(AquacultureRegistries.POND_CORE, PondCoreBlockEntityRenderer::new);
        BlockEntityRenderers.register(AquacultureRegistries.AQUACULTURE_CAGE, AquacultureCageBlockEntityRenderer::new);
        BlockEntityRenderers.register(AquacultureRegistries.AQUARIUM_TANK, AquariumTankBlockEntityRenderer::new);
        BlockEntityRenderers.register(AquacultureRegistries.FISH_TROPHY_PLAQUE, FishTrophyPlaqueBlockEntityRenderer::new);
        BlockEntityRenderers.register(AquacultureRegistries.CURIO_SHELF, CurioShelfBlockEntityRenderer::new);
        BlockEntityRenderers.register(AquacultureRegistries.SUNKEN_CRATE, SunkenCrateBlockEntityRenderer::new);

        EntityRenderers.register(HearthEntities.ROTTEN_TOMATO, ThrownItemRenderer::new);

        ClientRecipeBookCache.register();
        FishingReelHudOverlay.register();
        FoodTooltipHandler.register();
        FishTooltipHandler.register();
    }
}
