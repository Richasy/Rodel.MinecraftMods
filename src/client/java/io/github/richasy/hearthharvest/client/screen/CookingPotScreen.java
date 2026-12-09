package io.github.richasy.hearthharvest.client.screen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CookingPotMenu;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.WorkstationRecipeStation;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.inventory.SlotWidget;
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
 * Client GUI screen for the Cooking Pot showing 5-tier thermal status, cook progression arrow,
 * meal slots, and interactive per-slot lock toggles with ghost filter previews.
 */
public final class CookingPotScreen extends AbstractContainerScreen<CookingPotMenu> {
    private static final Identifier BACKGROUND_TEXTURE = HearthHarvestApi.id("textures/gui/cooking_pot.png");
    private static final int LOCK_BTN_X = 8;
    private static final int LOCK_BTN_Y = 17;
    private static final int LOCK_BTN_SIZE = 16;
    private static final int BOOK_BTN_X = 8;
    private static final int BOOK_BTN_Y = 37;

    private final WorkstationRecipeGuidePanel recipeGuide;
    private boolean lockEditMode;

    public CookingPotScreen(CookingPotMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.recipeGuide = new WorkstationRecipeGuidePanel(WorkstationRecipeStation.COOKING_POT, menu.containerId, playerInventory);
        this.titleLabelX = 28;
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

    /** Toggles the built-in Cooking Pot Recipe Book side drawer. */
    public void toggleRecipeGuide() {
        this.leftPos = recipeGuide.toggle(width, imageWidth, topPos);
        this.updateScreenPositions();
    }

    /** Returns true when the Recipe Book side drawer is open. */
    public boolean isRecipeGuideOpen() {
        return recipeGuide.isOpen();
    }

    /** Returns the attached Recipe Book panel for inspection and testing. */
    public WorkstationRecipeGuidePanel recipeGuidePanel() {
        return recipeGuide;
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

        if (menu.isHeated()) {
            graphics.blit(GuiPipeline.TEXTURED, BACKGROUND_TEXTURE, x + 47, y + 55, 176.0F, 0.0F, 17, 15, 256, 256);
            if (menu.getThermalTier() == ThermalTier.SCORCHING) {
                graphics.outline(x + 46, y + 54, 19, 17, 0xCCFF8A33);
            }
        }

        int progress = menu.getCookProgressionScaled();
        if (progress > 0) {
            graphics.blit(GuiPipeline.TEXTURED, BACKGROUND_TEXTURE, x + 89, y + 25, 176.0F, 15.0F, progress + 1, 17, 256, 256);
        }

        if (HearthConfigLoader.current().cooking().enableWorkstationSlotLocking()) {
            renderLockToggleButton(graphics, x + LOCK_BTN_X, y + LOCK_BTN_Y, mouseX, mouseY);
            renderLockedSlotOverlays(graphics, x, y);
        }
        recipeGuide.renderToggleButton(graphics, x + BOOK_BTN_X, y + BOOK_BTN_Y, mouseX, mouseY);
        recipeGuide.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderLockToggleButton(GuiGraphicsExtractor graphics, int bx, int by, int mouseX, int mouseY) {
        boolean hovered = mouseX >= bx && mouseX < bx + LOCK_BTN_SIZE && mouseY >= by && mouseY < by + LOCK_BTN_SIZE;
        HearthGuiTheme.drawLockToggleButton(graphics, bx, by, LOCK_BTN_SIZE, lockEditMode, menu.hasAnyLockedSlot(), hovered);
    }

    private void renderLockedSlotOverlays(GuiGraphicsExtractor graphics, int left, int top) {
        for (int i = 0; i < CookingPotBlockEntity.INPUT_SLOTS; i++) {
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
                    sendLockButton(CookingPotMenu.BUTTON_UNLOCK_ALL);
                    lockEditMode = false;
                } else {
                    lockEditMode = !lockEditMode;
                    playClickSound();
                }
                return true;
            }

            boolean directLockGesture = event.button() == 2 || (event.button() == 0 && (event.hasAltDown() || lockEditMode));
            if (directLockGesture) {
                for (int i = 0; i < CookingPotBlockEntity.INPUT_SLOTS; i++) {
                    Slot slot = menu.slots.get(i);
                    if (isHovering(slot.x, slot.y, 16, 16, event.x(), event.y())) {
                        sendLockButton(CookingPotMenu.BUTTON_TOGGLE_LOCK_BASE + i);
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
        if (isHovering(47, 55, 17, 15, mouseX, mouseY)) {
            ThermalTier tier = menu.getThermalTier();
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(menu.isHeated()
                ? "hearthharvest.container.cooking_pot.heated"
                : "hearthharvest.container.cooking_pot.not_heated"));
            lines.add(Component.translatable("hearthharvest.container.thermal_tier", Component.translatable(tier.translationKey()))
                .withStyle(tier.isHeated() ? ChatFormatting.GOLD : (tier.isChilled() ? ChatFormatting.AQUA : ChatFormatting.GRAY)));
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }

        if (!HearthConfigLoader.current().cooking().enableWorkstationSlotLocking()) {
            return;
        }
        if (isHovering(LOCK_BTN_X, LOCK_BTN_Y, LOCK_BTN_SIZE, LOCK_BTN_SIZE, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(lockEditMode
                ? "hearthharvest.container.slot_lock.mode_on"
                : "hearthharvest.container.slot_lock.mode_off").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("hearthharvest.container.slot_lock.hint").withStyle(ChatFormatting.GRAY));
            if (menu.hasAnyLockedSlot()) {
                lines.add(Component.translatable("hearthharvest.container.slot_lock.right_click_clear").withStyle(ChatFormatting.DARK_GRAY));
            }
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }

        SlotWidget hoveredWidget = getHoveredSlot();
        Slot hoveredSlot = hoveredWidget != null ? hoveredWidget.slot() : null;
        if (hoveredSlot != null && hoveredSlot.index >= 0 && hoveredSlot.index < CookingPotBlockEntity.INPUT_SLOTS && menu.isSlotLocked(hoveredSlot.index) && !hoveredSlot.hasItem()) {
            ItemStack filter = menu.getSlotFilterStack(hoveredSlot.index);
            Component tip = filter.isEmpty()
                ? Component.translatable("hearthharvest.container.slot_lock.blocked_empty").withStyle(ChatFormatting.RED)
                : Component.translatable("hearthharvest.container.slot_lock.pinned_item", filter.getHoverName()).withStyle(ChatFormatting.GOLD);
            graphics.setTooltipForNextFrame(font, tip, mouseX, mouseY);
        }
    }
}
