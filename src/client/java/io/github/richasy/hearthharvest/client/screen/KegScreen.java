package io.github.richasy.hearthharvest.client.screen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.culinary.VintageTier;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.workstation.KegBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.KegMenu;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.WorkstationRecipeStation;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Client GUI for the Fermentation Keg showcasing a 5-tier bidirectional thermometer bar,
 * interactive 2x2 slot locking with ghost filter previews, and fermentation progress.
 */
public final class KegScreen extends AbstractContainerScreen<KegMenu> {
    private static final Identifier BACKGROUND_TEXTURE = HearthHarvestApi.id("textures/gui/keg.png");
    private static final int LOCK_BTN_X = 10;
    private static final int LOCK_BTN_Y = 17;
    private static final int LOCK_BTN_SIZE = 16;
    private static final int BOOK_BTN_X = 10;
    private static final int BOOK_BTN_Y = 37;
    private static final int THERMO_X = 34;
    private static final int THERMO_Y = 59;
    private static final int THERMO_W = 55;
    private static final int THERMO_H = 8;

    private static final int[] TIER_COLORS = new int[] {
        0xFF4BA3E3, // FRIGID
        0xFF7AD2E8, // CHILLY
        0xFFB5A996, // AMBIENT
        0xFFE89B3C, // WARM
        0xFFD94A2B  // SCORCHING
    };

    private final WorkstationRecipeGuidePanel recipeGuide;
    private boolean lockEditMode;

    public KegScreen(KegMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.recipeGuide = new WorkstationRecipeGuidePanel(WorkstationRecipeStation.FERMENTING_KEG, menu.containerId, playerInventory);
        this.titleLabelX = 32;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = this.imageHeight - 96 + 2;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = recipeGuide.computeContainerLeft(width, imageWidth);
        this.updateScreenPositions();
        recipeGuide.init(minecraft, font, width, imageWidth, topPos);
    }

    /** Toggles the built-in Fermentation Recipe Book side drawer. */
    public void toggleRecipeGuide() {
        this.leftPos = recipeGuide.toggle(width, imageWidth, topPos);
        this.updateScreenPositions();
    }

    /** Returns true when the Recipe Book side drawer is open. */
    public boolean isRecipeGuideOpen() {
        return recipeGuide.isOpen();
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        HearthGuiTheme.drawContainerLabels(graphics, font, title, titleLabelX, titleLabelY, playerInventoryTitle, inventoryLabelX, inventoryLabelY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        int x = leftPos;
        int y = topPos;
        graphics.blit(GuiPipeline.TEXTURED, BACKGROUND_TEXTURE, x, y, 0.0F, 0.0F, imageWidth, imageHeight, 256, 256);

        // 5-tier thermometer bar
        renderThermometer(graphics, x + THERMO_X, y + THERMO_Y);

        // Beveled 3-tone fermentation progress bar inside recessed walnut trough
        int progress = menu.getProgressScaled();
        if (progress > 0) {
            boolean stalled = menu.getStatusFlag() == 2;
            HearthGuiTheme.drawBeveledBarFill(
                graphics,
                x + 96,
                y + 27,
                Math.min(progress, 24),
                8,
                stalled ? 0xFFF08B73 : 0xFFF3C862,
                stalled ? 0xFFD1543E : 0xFFD9942E,
                stalled ? 0xFF993524 : 0xFFB06D1C
            );
        }

        if (HearthConfigLoader.current().cooking().enableWorkstationSlotLocking()) {
            renderLockToggleButton(graphics, x + LOCK_BTN_X, y + LOCK_BTN_Y, mouseX, mouseY);
            renderLockedSlotOverlays(graphics, x, y);
        }
        renderCellarVintageIndicator(graphics, x, y);
        recipeGuide.renderToggleButton(graphics, x + BOOK_BTN_X, y + BOOK_BTN_Y, mouseX, mouseY);
        recipeGuide.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderCellarVintageIndicator(GuiGraphicsExtractor graphics, int x, int y) {
        if (!HearthConfigLoader.current().brewing().enableCellarVintageAging()) {
            return;
        }
        ItemStack brew = menu.slots.get(KegBlockEntity.BREW_SLOT).getItem();
        if (brew.isEmpty() || !KegBlockEntity.isAgeableBrew(brew)) {
            return;
        }
        int pct = menu.getCellarAgingPercent();
        VintageTier tier = menu.getBrewVintageTier();
        int barX = x + 128;
        int barY = y + 40;
        int barW = 16;
        graphics.fill(barX, barY, barX + barW, barY + 3, 0xCC2C1A0E);
        int fillW = tier == VintageTier.RESERVE ? barW : Math.max(1, (pct * barW) / 100);
        int fillColor = switch (tier) {
            case RESERVE -> 0xFFFFD65A;
            case AGED -> 0xFFE8A438;
            case FRESH -> 0xFF7AD2E8;
        };
        graphics.fill(barX, barY, barX + fillW, barY + 3, fillColor);
    }

    private void renderThermometer(GuiGraphicsExtractor graphics, int bx, int by) {
        int segW = THERMO_W / 5;
        for (int i = 0; i < 5; i++) {
            graphics.fill(bx + i * segW, by, bx + (i + 1) * segW, by + THERMO_H, TIER_COLORS[i]);
            graphics.fill(bx + i * segW, by, bx + (i + 1) * segW, by + 1, 0x33FFFFFF);
            if (i > 0) {
                graphics.fill(bx + i * segW, by, bx + i * segW + 1, by + THERMO_H, 0x66381F0E);
            }
        }
        int tierIdx = Math.max(0, Math.min(4, menu.getThermalTier().level() + 2));
        int markerX = bx + tierIdx * segW + segW / 2;
        graphics.fill(markerX - 1, by - 2, markerX + 2, by + THERMO_H + 2, 0xFFFFF4CC);
        graphics.outline(markerX - 2, by - 3, 5, THERMO_H + 6, HearthGuiTheme.LEATHER_OUTER);
    }

    private void renderLockToggleButton(GuiGraphicsExtractor graphics, int bx, int by, int mouseX, int mouseY) {
        boolean hovered = mouseX >= bx && mouseX < bx + LOCK_BTN_SIZE && mouseY >= by && mouseY < by + LOCK_BTN_SIZE;
        HearthGuiTheme.drawLockToggleButton(graphics, bx, by, LOCK_BTN_SIZE, lockEditMode, menu.hasAnyLockedSlot(), hovered);
    }

    private void renderLockedSlotOverlays(GuiGraphicsExtractor graphics, int left, int top) {
        for (int i = 0; i < KegBlockEntity.INPUT_SLOTS; i++) {
            if (!menu.isSlotLocked(i)) {
                continue;
            }
            Slot slot = menu.slots.get(i);
            HearthGuiTheme.drawLockedSlotOverlay(graphics, left + slot.x, top + slot.y, menu.getSlotFilterStack(i), !slot.hasItem());
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (recipeGuide.mouseClicked(event, isDoubleClick)) {
            return true;
        }
        int rbx = leftPos + BOOK_BTN_X;
        int rby = topPos + BOOK_BTN_Y;
        if (event.button() == 0
            && event.x() >= rbx && event.x() < rbx + WorkstationRecipeGuidePanel.TOGGLE_BTN_SIZE
            && event.y() >= rby && event.y() < rby + WorkstationRecipeGuidePanel.TOGGLE_BTN_SIZE) {
            toggleRecipeGuide();
            return true;
        }
        if (HearthConfigLoader.current().cooking().enableWorkstationSlotLocking()) {
            int bx = leftPos + LOCK_BTN_X;
            int by = topPos + LOCK_BTN_Y;
            if (event.x() >= bx && event.x() < bx + LOCK_BTN_SIZE && event.y() >= by && event.y() < by + LOCK_BTN_SIZE) {
                if (event.button() == 1 && menu.hasAnyLockedSlot()) {
                    sendLockButton(KegMenu.BUTTON_UNLOCK_ALL);
                    lockEditMode = false;
                } else {
                    lockEditMode = !lockEditMode;
                    playClickSound();
                }
                return true;
            }
            boolean directLockGesture = event.button() == 2 || (event.button() == 0 && (event.hasAltDown() || lockEditMode));
            if (directLockGesture) {
                for (int i = 0; i < KegBlockEntity.INPUT_SLOTS; i++) {
                    Slot slot = menu.slots.get(i);
                    if (isHovering(slot.x, slot.y, 16, 16, event.x(), event.y())) {
                        sendLockButton(KegMenu.BUTTON_TOGGLE_LOCK_BASE + i);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (recipeGuide.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (recipeGuide.keyPressed(event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (recipeGuide.charTyped(event)) {
            return true;
        }
        return super.charTyped(event);
    }

    private void sendLockButton(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
            playClickSound();
        }
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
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
        if (recipeGuide.renderTooltip(graphics, mouseX, mouseY)) {
            return;
        }
        if (isHovering(BOOK_BTN_X, BOOK_BTN_Y, WorkstationRecipeGuidePanel.TOGGLE_BTN_SIZE, WorkstationRecipeGuidePanel.TOGGLE_BTN_SIZE, mouseX, mouseY)) {
            graphics.setComponentTooltipForNextFrame(
                font,
                List.of(
                    Component.translatable("hearthharvest.container.recipe_book.toggle").withStyle(ChatFormatting.GOLD),
                    Component.translatable("hearthharvest.container.recipe_book.toggle_hint").withStyle(ChatFormatting.GRAY)
                ),
                mouseX,
                mouseY
            );
            return;
        }
        if (isHovering(THERMO_X, THERMO_Y, THERMO_W, THERMO_H, mouseX, mouseY)) {
            ThermalTier tier = menu.getThermalTier();
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("hearthharvest.container.thermal_tier", Component.translatable(tier.translationKey()))
                .withStyle(tier.isHeated() ? ChatFormatting.GOLD : (tier.isChilled() ? ChatFormatting.AQUA : ChatFormatting.GRAY)));
            int encoded = menu.getEncodedTempRange();
            if (encoded >= 0) {
                ThermalTier min = KegBlockEntity.decodeMinTier(encoded);
                ThermalTier max = KegBlockEntity.decodeMaxTier(encoded);
                lines.add(Component.translatable(
                    "hearthharvest.container.keg.required_temp",
                    Component.translatable(min.translationKey()),
                    Component.translatable(max.translationKey())
                ).withStyle(menu.getStatusFlag() == 2 ? ChatFormatting.RED : ChatFormatting.GREEN));
            }
            ItemStack brew = menu.slots.get(KegBlockEntity.BREW_SLOT).getItem();
            if (HearthConfigLoader.current().brewing().enableCellarVintageAging() && !brew.isEmpty() && KegBlockEntity.isAgeableBrew(brew)) {
                VintageTier vintage = menu.getBrewVintageTier();
                if (vintage == VintageTier.RESERVE) {
                    lines.add(Component.translatable("hearthharvest.container.keg.cellar_ready").withStyle(ChatFormatting.GOLD));
                } else if (tier.isHeated()) {
                    lines.add(Component.translatable("hearthharvest.container.keg.cellar_paused").withStyle(ChatFormatting.GRAY));
                } else {
                    lines.add(Component.translatable(
                        "hearthharvest.container.keg.cellar_aging",
                        Component.translatable(vintage.translationKey()),
                        menu.getCellarAgingPercent()
                    ).withStyle(ChatFormatting.AQUA));
                }
            }
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }
        if (HearthConfigLoader.current().cooking().enableWorkstationSlotLocking()
            && isHovering(LOCK_BTN_X, LOCK_BTN_Y, LOCK_BTN_SIZE, LOCK_BTN_SIZE, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(lockEditMode
                ? "hearthharvest.container.slot_lock.mode_on"
                : "hearthharvest.container.slot_lock.mode_off").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("hearthharvest.container.slot_lock.hint").withStyle(ChatFormatting.GRAY));
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
        }
    }
}
