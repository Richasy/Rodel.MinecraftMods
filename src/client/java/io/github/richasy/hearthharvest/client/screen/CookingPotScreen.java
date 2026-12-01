package io.github.richasy.hearthharvest.client.screen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.content.workstation.CookingPotMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/** Client GUI screen for the Cooking Pot showing heat status, cook progression arrow, and meal slots. */
public final class CookingPotScreen extends AbstractContainerScreen<CookingPotMenu> {
    private static final Identifier BACKGROUND_TEXTURE = HearthHarvestApi.id("textures/gui/cooking_pot.png");

    public CookingPotScreen(CookingPotMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.titleLabelX = 28;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = this.imageHeight - 96 + 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND_TEXTURE, x, y, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);

        if (menu.isHeated()) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND_TEXTURE, x + 47, y + 55, 176.0F, 0.0F, 17, 15, 256, 256);
        }

        int progress = menu.getCookProgressionScaled();
        if (progress > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND_TEXTURE, x + 89, y + 25, 176.0F, 15.0F, progress + 1, 17, 256, 256);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        if (isHovering(47, 55, 17, 15, mouseX, mouseY)) {
            Component text = Component.translatable(menu.isHeated() ? "hearthharvest.container.cooking_pot.heated" : "hearthharvest.container.cooking_pot.not_heated");
            graphics.setTooltipForNextFrame(font, text, mouseX, mouseY);
        }
    }
}
