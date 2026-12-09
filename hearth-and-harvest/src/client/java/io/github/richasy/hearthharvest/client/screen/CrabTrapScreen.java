package io.github.richasy.hearthharvest.client.screen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

/** Client GUI for the coastal Crab Trap showing bait slot, 3 catch slots, and submerged water status. */
public final class CrabTrapScreen extends AbstractContainerScreen<CrabTrapMenu> {
    private static final Identifier BACKGROUND_TEXTURE = HearthHarvestApi.id("textures/gui/crab_trap.png");

    public CrabTrapScreen(CrabTrapMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = this.imageHeight - 96 + 2;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        HearthGuiTheme.drawContainerLabels(graphics, font, title, titleLabelX, titleLabelY, playerInventoryTitle, inventoryLabelX, inventoryLabelY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int x = leftPos;
        int y = topPos;
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND_TEXTURE, x, y, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);

        HearthGuiTheme.drawWaterStatusPill(graphics, x + 64, y + 55, 20, 8, menu.isSubmergedEligible());

        int progress = menu.getProgressScaled();
        if (progress > 0) {
            HearthGuiTheme.drawBeveledBarFill(
                graphics,
                x + 63,
                y + 39,
                Math.min(progress, 24),
                8,
                0xFF72DCEB,
                0xFF38A5C4,
                0xFF23728F
            );
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (!menu.getCarried().isEmpty()) {
            return;
        }
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (isHovering(63, 54, 22, 10, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(menu.isSubmergedEligible()
                ? "hearthharvest.container.crab_trap.active"
                : "hearthharvest.container.crab_trap.needs_water")
                .withStyle(menu.isSubmergedEligible() ? ChatFormatting.AQUA : ChatFormatting.RED));
            if (menu.hasOceanBonus()) {
                lines.add(Component.translatable("hearthharvest.container.crab_trap.ocean_bonus").withStyle(ChatFormatting.GREEN));
            }
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
        }
    }
}
