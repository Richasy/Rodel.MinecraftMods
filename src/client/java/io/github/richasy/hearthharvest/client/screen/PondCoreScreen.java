package io.github.richasy.hearthharvest.client.screen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.content.aquaculture.PondCoreMenu;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

/**
 * Client GUI for the Ecology Pond Core featuring the recessed dark-aqua ecology dashboard
 * (ecology level, population/capacity, color-coded thermal badge, volume/substrate, cycle bar, and gift star).
 */
public final class PondCoreScreen extends AbstractContainerScreen<PondCoreMenu> {
    private static final Identifier BACKGROUND_TEXTURE = HearthHarvestApi.id("textures/gui/pond_core.png");

    public PondCoreScreen(PondCoreMenu menu, Inventory playerInventory, Component title) {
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

        // Interior of copper-riveted ocean-slate ecology viewport at (x + 52, y + 19, w 59, h 48)
        int dx = x + 52;
        int dy = y + 19;
        int dw = 59;
        int dh = 48;

        int ecoLv = menu.getEcologyLevel();
        int pop = menu.getPopulation();
        int cap = menu.getCapacity();
        ThermalTier thermal = ThermalTier.fromLevel(menu.getThermalLevel());

        // Row 1: Lv.0..3 + pop/cap + optional golden gift star
        graphics.text(font, Component.literal("Lv." + ecoLv), dx + 3, dy + 3, ecoLv >= 3 ? 0xFFFFD866 : 0xFFF2CA6B, false);
        String popStr = pop + "/" + cap;
        graphics.text(font, Component.literal(popStr), dx + dw - font.width(popStr) - 3, dy + 3, 0xFFFFF6E3, false);

        // Row 2: Color-coded ThermalTier badge
        int badgeColor = thermalBgColor(thermal);
        graphics.fill(dx + 3, dy + 14, dx + dw - 3, dy + 24, badgeColor);
        graphics.fill(dx + 3, dy + 14, dx + dw - 3, dy + 15, 0x44FFFFFF);
        Component thermalLabel = Component.translatable(thermal.translationKey());
        graphics.text(font, thermalLabel, dx + 5, dy + 15, 0xFFFFFBF0, false);
        if (menu.hasGift()) {
            graphics.text(font, Component.literal("★"), dx + dw - 10, dy + 15, 0xFFFFD24D, true);
        }

        // Row 3: Volume & Substrate match count
        String envStr = menu.getVolume() + "b · S" + menu.getMatchedSubstrate();
        graphics.text(font, Component.literal(envStr), dx + 3, dy + 28, 0xFFC5E6EE, false);

        // Row 4: Slim beveled cycle progress bar
        int barX = dx + 3;
        int barY = dy + 39;
        int barW = dw - 6;
        graphics.fill(barX, barY, barX + barW, barY + 5, 0xFF0A171F);
        graphics.outline(barX - 1, barY - 1, barW + 2, 7, 0xFF476978);
        int filled = menu.getProgressScaled(barW);
        if (filled > 0) {
            HearthGuiTheme.drawBeveledBarFill(graphics, barX, barY, filled, 5, 0xFF7CE8D8, 0xFF3EBAAC, 0xFF28857D);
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
        if (isHovering(52, 19, 59, 48, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            String sp = menu.getSpeciesId();
            if (!sp.isBlank()) {
                lines.add(AnglerJournalService.speciesDisplayName(sp).copy().withStyle(ChatFormatting.AQUA));
            }
            lines.add(Component.translatable(
                "hearthharvest.container.pond_core.ecology_level",
                menu.getEcologyLevel(),
                menu.getPopulation(),
                menu.getCapacity()
            ).withStyle(ChatFormatting.GOLD));
            ThermalTier thermal = ThermalTier.fromLevel(menu.getThermalLevel());
            lines.add(Component.translatable(
                "hearthharvest.container.pond_core.thermal",
                Component.translatable(thermal.translationKey()),
                Component.translatable(menu.getFluidMedium().translationKey())
            ).withStyle(thermalTextColor(thermal)));
            lines.add(Component.translatable(
                "hearthharvest.container.pond_core.environment",
                menu.getVolume(),
                menu.getMatchedSubstrate()
            ).withStyle(ChatFormatting.GREEN));
            if (menu.hasGift()) {
                lines.add(Component.translatable("hearthharvest.container.pond_core.has_gift").withStyle(ChatFormatting.YELLOW));
            }
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
        }
    }

    private static int thermalBgColor(ThermalTier tier) {
        return switch (tier) {
            case FRIGID -> 0xFF2875B5;
            case CHILLY -> 0xFF3A92A8;
            case AMBIENT -> 0xFF3E6E58;
            case WARM -> 0xFFC7742B;
            case SCORCHING -> 0xFFD94A26;
        };
    }

    private static ChatFormatting thermalTextColor(ThermalTier tier) {
        return switch (tier) {
            case FRIGID, CHILLY -> ChatFormatting.AQUA;
            case AMBIENT -> ChatFormatting.GREEN;
            case WARM -> ChatFormatting.GOLD;
            case SCORCHING -> ChatFormatting.RED;
        };
    }
}

