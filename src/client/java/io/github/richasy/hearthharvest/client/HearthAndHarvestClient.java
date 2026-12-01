package io.github.richasy.hearthharvest.client;

import io.github.richasy.hearthharvest.client.renderer.CuttingBoardBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.SkilletBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.renderer.StoveBlockEntityRenderer;
import io.github.richasy.hearthharvest.client.screen.CookingPotScreen;
import io.github.richasy.hearthharvest.content.tool.HearthEntities;
import io.github.richasy.hearthharvest.content.workstation.HearthBlockEntities;
import io.github.richasy.hearthharvest.content.workstation.HearthMenus;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.client.renderer.blockentity.StandingSignRenderer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** Client initializer wiring the Cooking Pot screen, workstation 3D item renderers, and projectile renderer. */
public final class HearthAndHarvestClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuScreens.register(HearthMenus.COOKING_POT, CookingPotScreen::new);
        BlockEntityRenderers.register(HearthBlockEntities.STOVE, StoveBlockEntityRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.CUTTING_BOARD, CuttingBoardBlockEntityRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.SKILLET, SkilletBlockEntityRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.CANVAS_SIGN, StandingSignRenderer::new);
        BlockEntityRenderers.register(HearthBlockEntities.HANGING_CANVAS_SIGN, HangingSignRenderer::new);
        EntityRenderers.register(HearthEntities.ROTTEN_TOMATO, ThrownItemRenderer::new);
    }
}
