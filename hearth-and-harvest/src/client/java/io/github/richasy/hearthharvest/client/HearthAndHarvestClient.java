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
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.client.renderer.blockentity.StandingSignRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.Objects;

/**
 * Client initializer wiring workstation screens and 26.4 render-state BERs, universal 3D dish
 * plating rendering, native food tooltips, and the Taste Journal UI screen.
 */
public final class HearthAndHarvestClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        boolean rodelUiAvailable = FabricLoader.getInstance().isModLoaded("rodel_ui_runtime");
        if (rodelUiAvailable) {
            io.github.richasy.hearthharvest.client.rodelui.RodelHearthBridge.register();
        } else {
            registerMenuScreen(HearthMenus.COOKING_POT, CookingPotScreen::new);
            registerMenuScreen(HearthMenus.KEG, KegScreen::new);
            registerMenuScreen(HearthMenus.KETTLE, KettleScreen::new);
            registerMenuScreen(HearthMenus.CRAB_TRAP, CrabTrapScreen::new);
            registerMenuScreen(AquacultureRegistries.TACKLE_BOX_MENU, TackleBoxScreen::new);
            registerMenuScreen(AquacultureRegistries.POND_CORE_MENU, PondCoreScreen::new);
            registerMenuScreen(AquacultureRegistries.AQUACULTURE_CAGE_MENU, AquacultureCageScreen::new);
            TasteJournalItem.setClientScreenOpener(player ->
                Minecraft.getInstance().gui.setScreen(new TasteJournalScreen(player))
            );
            AnglerJournalItem.setClientScreenOpener(player ->
                Minecraft.getInstance().gui.setScreen(new AnglerJournalScreen(player))
            );
        }

        registerBlockEntityRenderer(HearthBlockEntities.STOVE, StoveBlockEntityRenderer::new);
        registerBlockEntityRenderer(HearthBlockEntities.COOKING_POT, CookingPotBlockEntityRenderer::new);
        registerBlockEntityRenderer(HearthBlockEntities.CRAB_TRAP, CrabTrapBlockEntityRenderer::new);
        registerBlockEntityRenderer(HearthBlockEntities.CUTTING_BOARD, CuttingBoardBlockEntityRenderer::new);
        registerBlockEntityRenderer(HearthBlockEntities.SKILLET, SkilletBlockEntityRenderer::new);
        registerBlockEntityRenderer(HearthBlockEntities.PLATED_DISH, PlatedDishBlockEntityRenderer::new);
        registerBlockEntityRenderer(HearthBlockEntities.COPPER_SPRINKLER, CopperSprinklerBlockEntityRenderer::new);
        registerBlockEntityRenderer(HearthBlockEntities.CANVAS_SIGN, StandingSignRenderer::new);
        registerBlockEntityRenderer(HearthBlockEntities.HANGING_CANVAS_SIGN, HangingSignRenderer::new);
        registerBlockEntityRenderer(AquacultureRegistries.POND_CORE, PondCoreBlockEntityRenderer::new);
        registerBlockEntityRenderer(AquacultureRegistries.AQUACULTURE_CAGE, AquacultureCageBlockEntityRenderer::new);
        registerBlockEntityRenderer(AquacultureRegistries.AQUARIUM_TANK, AquariumTankBlockEntityRenderer::new);
        registerBlockEntityRenderer(AquacultureRegistries.FISH_TROPHY_PLAQUE, FishTrophyPlaqueBlockEntityRenderer::new);
        registerBlockEntityRenderer(AquacultureRegistries.CURIO_SHELF, CurioShelfBlockEntityRenderer::new);
        registerBlockEntityRenderer(AquacultureRegistries.SUNKEN_CRATE, SunkenCrateBlockEntityRenderer::new);

        registerEntityRenderer(HearthEntities.ROTTEN_TOMATO, ThrownItemRenderer::new);

        ClientRecipeBookCache.register();
        FishingReelHudOverlay.register();
        FoodTooltipHandler.register();
        FishTooltipHandler.register();
    }

    public static <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(
        MenuType<? extends M> menuType,
        MenuScreens.ScreenConstructor<M, U> constructor
    ) {
        Registry.register(
            BuiltInClientRegistries.MENU_SCREEN,
            Objects.requireNonNull(BuiltInRegistries.MENU.getKey(menuType)),
            constructor
        );
    }

    private static <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(
        BlockEntityType<? extends T> type,
        BlockEntityRendererProvider<T, S> provider
    ) {
        Registry.register(
            BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
            Objects.requireNonNull(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type)),
            provider
        );
    }

    private static <T extends Entity> void registerEntityRenderer(
        EntityType<? extends T> type,
        EntityRendererProvider<T> provider
    ) {
        Registry.register(
            BuiltInClientRegistries.ENTITY_RENDERER,
            Objects.requireNonNull(BuiltInRegistries.ENTITY_TYPE.getKey(type)),
            provider
        );
    }
}
