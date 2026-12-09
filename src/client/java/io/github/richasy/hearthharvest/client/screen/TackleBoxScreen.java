package io.github.richasy.hearthharvest.client.screen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/** Client GUI for the 13-slot Tackle Box with empty-slot guidance tooltips for Rod, Hook, Bobber, and Bait. */
public final class TackleBoxScreen extends AbstractContainerScreen<TackleBoxMenu> {
    private static final Identifier BACKGROUND_TEXTURE = HearthHarvestApi.id("textures/gui/tackle_box.png");

    public TackleBoxScreen(TackleBoxMenu menu, Inventory playerInventory, Component title) {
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
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND_TEXTURE, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (!menu.getCarried().isEmpty()) {
            return;
        }
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        SlotWidget hoveredWidget = getHoveredSlot();
        Slot hoveredSlot = hoveredWidget != null ? hoveredWidget.slot() : null;
        if (hoveredSlot != null && !hoveredSlot.hasItem()) {
            String key = switch (hoveredSlot.getContainerSlot()) {
                case TackleBoxBlockEntity.ROD_SLOT -> "hearthharvest.container.tackle_box.slot_rod";
                case TackleBoxBlockEntity.HOOK_SLOT -> "hearthharvest.container.tackle_box.slot_hook";
                case TackleBoxBlockEntity.BOBBER_SLOT -> "hearthharvest.container.tackle_box.slot_bobber";
                case TackleBoxBlockEntity.BAIT_SLOT -> "hearthharvest.container.tackle_box.slot_bait";
                default -> null;
            };
            if (key != null && hoveredSlot.index < TackleBoxBlockEntity.INVENTORY_SIZE) {
                graphics.setComponentTooltipForNextFrame(
                    font,
                    List.of(Component.translatable(key).withStyle(ChatFormatting.GRAY)),
                    mouseX,
                    mouseY
                );
            }
        }
    }
}

