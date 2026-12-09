package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CookingPotMenu;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.WorkstationRecipeStation;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.SlotWellNode;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.api.RodelSpatialContainerScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Rodel UI Spatial Field Studio screen for the Cooking Pot with localized blur, Thermal Hearth
 * SDF ornamentation, interactive slot-lock filter pinning, and expandable Kitchen Recipe Guide.
 */
public final class RodelCookingPotScreen extends RodelSpatialContainerScreen<CookingPotMenu> {
    private final RodelKitchenRecipeGuide recipeGuide;
    private final SlotWellNode[] inputWells = new SlotWellNode[CookingPotBlockEntity.INPUT_SLOTS];
    private boolean lockEditMode;

    private @Nullable Badge thermalBadge;
    private RodelHearthUi.@Nullable HearthThermalCoreNode thermalCore;
    private @Nullable BevelButton lockToggleBtn;
    private @Nullable BevelButton unlockAllBtn;
    private @Nullable BevelButton guideToggleBtn;

    public RodelCookingPotScreen(CookingPotMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.recipeGuide = new RodelKitchenRecipeGuide(
            WorkstationRecipeStation.COOKING_POT,
            menu.containerId,
            playerInventory,
            SurfaceOrnamentPayload.MOTIF_THERMAL_HEARTH,
            RodelHearthUi.HEARTH_PRIMARY,
            RodelHearthUi.HEARTH_SECONDARY
        );
    }

    public void toggleRecipeGuide() {
        recipeGuide.toggle();
        RodelHearthUi.playClick(minecraft);
        rebuildTree();
    }

    public boolean isRecipeGuideOpen() {
        return recipeGuide.isOpen();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        boolean compact = RodelHearthUi.isCompact(logicalWidth, logicalHeight);
        float slotSize = RodelHearthUi.slotSize(compact);
        float slotGap = RodelHearthUi.slotGap(compact);
        float wingWidth = 9f * slotSize + 8f * slotGap + 28f;
        boolean lockingEnabled = HearthConfigLoader.current().cooking().enableWorkstationSlotLocking();

        ThermalTier tier = menu.getThermalTier();
        Badge tBadge = Ui.badge(RodelHearthUi.tr(tier.translationKey()), RodelHearthUi.thermalBadgeTone(tier))
            .id("hh-pot-thermal-badge")
            .icon(RodelHearthUi.thermalIcon(tier));
        this.thermalBadge = tBadge;

        BevelButton guideBtn = Ui.iconButton(IconId.BOOK_OPEN, RodelHearthUi.tr("hearthharvest.container.recipe_book.toggle"))
            .id("hh-pot-guide-toggle")
            .role(recipeGuide.isOpen() ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
            .size(28f, 28f)
            .onClick(this::toggleRecipeGuide);
        this.guideToggleBtn = guideBtn;

        List<io.github.richasy.rodel.ui.core.layout.UiNode<?>> headerChildren = new ArrayList<>();
        headerChildren.add(Ui.icon(IconId.FLAME).size(15f, 15f));
        headerChildren.add(
            Ui.label(title.getString())
                .id("hh-pot-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(14f)
                .color(UiTheme::ink)
                .shrink(1f)
                .minWidth(0f)
        );
        headerChildren.add(Ui.spacer());
        headerChildren.add(tBadge);

        if (lockingEnabled) {
            BevelButton lockBtn = Ui.iconButton(
                lockEditMode ? IconId.LOCK : IconId.UNLOCK,
                RodelHearthUi.tr(lockEditMode ? "hearthharvest.container.slot_lock.mode_on" : "hearthharvest.container.slot_lock.mode_off")
            )
                .id("hh-pot-lock-toggle")
                .role(lockEditMode ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
                .size(28f, 28f)
                .onClick(() -> {
                    lockEditMode = !lockEditMode;
                    RodelHearthUi.playClick(minecraft);
                    syncLockButtons();
                });
            this.lockToggleBtn = lockBtn;
            headerChildren.add(lockBtn);

            BevelButton clearLocksBtn = Ui.iconButton(IconId.RESET, RodelHearthUi.tr("hearthharvest.container.slot_lock.right_click_clear"))
                .id("hh-pot-unlock-all")
                .subtleCritical()
                .size(28f, 28f)
                .visible(menu.hasAnyLockedSlot())
                .onClick(() -> {
                    sendMenuButton(CookingPotMenu.BUTTON_UNLOCK_ALL);
                    lockEditMode = false;
                    syncLockButtons();
                });
            this.unlockAllBtn = clearLocksBtn;
            headerChildren.add(clearLocksBtn);
        } else {
            this.lockToggleBtn = null;
            this.unlockAllBtn = null;
        }
        headerChildren.add(guideBtn);

        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .children(headerChildren);

        // Left: 3x2 lockable ingredient grid (slots 0..5)
        Box inputGrid = Ui.column().gap(slotGap);
        for (int row = 0; row < 2; row++) {
            Box r = Ui.row().gap(slotGap);
            for (int col = 0; col < 3; col++) {
                int idx = row * 3 + col;
                SlotWellNode well = Ui.slotWell(idx, SlotWellNode.Variant.STANDARD)
                    .id("hh-pot-in-" + idx)
                    .accentColor(RodelHearthUi.HEARTH_PRIMARY)
                    .size(slotSize, slotSize);
                inputWells[idx] = bindSlot(idx, well);
                r.children(well);
            }
            inputGrid.children(r);
        }

        // Center: Architectural thermal hearth studio core (flow arrow + glowing flame + status)
        RodelHearthUi.HearthThermalCoreNode core = new RodelHearthUi.HearthThermalCoreNode(RodelHearthUi.HEARTH_PRIMARY)
            .id("hh-pot-thermal-core")
            .size(compact ? 94f : 112f, 78f);
        core.update(
            menu.getCookProgressionScaled() / 24.0f,
            tier,
            RodelHearthUi.tr(menu.isHeated() ? "hearthharvest.container.cooking_pot.heated" : "hearthharvest.container.cooking_pot.not_heated")
        );
        this.thermalCore = core;

        Box centerCol = Ui.column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .grow(1f)
            .minWidth(compact ? 94f : 112f)
            .children(core);

        // Right: Meal preview (6) over Container (7) + Served Output (8)
        SlotWellNode mealWell = bindSlot(
            CookingPotBlockEntity.MEAL_SLOT,
            Ui.slotWell(CookingPotBlockEntity.MEAL_SLOT, SlotWellNode.Variant.OUTPUT_LARGE)
                .id("hh-pot-meal")
                .accentColor(RodelHearthUi.HEARTH_PRIMARY)
                .size(slotSize + 4f, slotSize + 4f)
        );
        SlotWellNode containerWell = bindSlot(
            CookingPotBlockEntity.CONTAINER_SLOT,
            Ui.slotWell(CookingPotBlockEntity.CONTAINER_SLOT, SlotWellNode.Variant.AUXILIARY)
                .id("hh-pot-container")
                .accentColor(RodelHearthUi.HEARTH_SECONDARY)
                .emptyPlaceholderIcon(IconId.BOX)
                .size(slotSize, slotSize)
        );
        SlotWellNode outputWell = bindSlot(
            CookingPotBlockEntity.OUTPUT_SLOT,
            Ui.slotWell(CookingPotBlockEntity.OUTPUT_SLOT, SlotWellNode.Variant.OUTPUT_STANDARD)
                .id("hh-pot-output")
                .accentColor(RodelHearthUi.HEARTH_PRIMARY)
                .size(slotSize, slotSize)
        );

        Box outputCol = Ui.column()
            .alignItems(FlexAlign.END)
            .gap(slotGap)
            .children(
                Ui.row().alignItems(FlexAlign.CENTER).gap(slotGap).children(mealWell),
                Ui.row().alignItems(FlexAlign.CENTER).gap(slotGap).children(containerWell, outputWell)
            );

        Box workArea = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(compact ? 10f : 14f)
            .children(inputGrid, centerCol, outputCol);

        SurfacePanel heroCard = registerChromePanel(
            Ui.panel()
                .id("hh-pot-hero")
                .localBlur(true)
                .elevatedShadow(true)
                .topCrownBar(true)
                .ornament(SurfaceOrnamentPayload.MOTIF_THERMAL_HEARTH, SurfaceOrnamentPayload.ROLE_HERO)
                .ornamentColors(RodelHearthUi.HEARTH_PRIMARY, RodelHearthUi.HEARTH_SECONDARY)
                .column()
                .width(wingWidth)
                .padding(14f, 12f, 14f, 14f)
                .gap(10f)
                .children(headerRow, Ui.divider().widthPercent(1f), workArea)
        );

        PlayerInventoryWing wing = buildStandardPlayerInventoryWing(
            menu.slots.size() - 36,
            slotSize,
            slotGap,
            SurfaceOrnamentPayload.MOTIF_THERMAL_HEARTH,
            RodelHearthUi.HEARTH_PRIMARY,
            RodelHearthUi.HEARTH_SECONDARY
        );

        Box mainStack = Ui.column()
            .id("hh-pot-main-stack")
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .children(heroCard, wing.root());

        SurfacePanel guideDrawer = registerChromePanel(
            recipeGuide.buildDrawer(compact, this::rebuildTree)
        );

        Box stageRow = Ui.row()
            .alignItems(FlexAlign.START)
            .gap(compact ? 10f : 12f)
            .children(guideDrawer, mainStack);

        return Ui.box()
            .id("hh-pot-root")
            .fillSize()
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .children(stageRow);
    }

    @Override
    protected void onSyncFrame(float partialTick) {
        for (int i = 0; i < inputWells.length; i++) {
            if (inputWells[i] != null) {
                inputWells[i].locked(menu.isSlotLocked(i));
            }
        }
        ThermalTier tier = menu.getThermalTier();
        if (thermalCore != null) {
            thermalCore.update(
                menu.getCookProgressionScaled() / 24.0f,
                tier,
                RodelHearthUi.tr(menu.isHeated() ? "hearthharvest.container.cooking_pot.heated" : "hearthharvest.container.cooking_pot.not_heated")
            );
        }
        if (thermalBadge != null) {
            thermalBadge.text(RodelHearthUi.tr(tier.translationKey()))
                .tone(RodelHearthUi.thermalBadgeTone(tier))
                .icon(RodelHearthUi.thermalIcon(tier));
        }
        syncLockButtons();
        recipeGuide.syncFrame();
    }

    private void syncLockButtons() {
        if (lockToggleBtn != null) {
            lockToggleBtn.leadingIcon(lockEditMode ? IconId.LOCK : IconId.UNLOCK)
                .role(lockEditMode ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
                .tooltip(RodelHearthUi.tr(
                    lockEditMode ? "hearthharvest.container.slot_lock.mode_on" : "hearthharvest.container.slot_lock.mode_off"
                ));
        }
        if (unlockAllBtn != null) {
            unlockAllBtn.visible(menu.hasAnyLockedSlot());
        }
        if (guideToggleBtn != null) {
            guideToggleBtn.role(recipeGuide.isOpen() ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD);
        }
    }

    private void sendMenuButton(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
            RodelHearthUi.playClick(minecraft);
        }
    }

    @Override
    protected boolean handleCustomSlotClick(Slot slot, MouseButtonEvent event) {
        if (!HearthConfigLoader.current().cooking().enableWorkstationSlotLocking()) {
            return false;
        }
        if (slot.index < 0 || slot.index >= CookingPotBlockEntity.INPUT_SLOTS) {
            return false;
        }
        boolean directLock = event.button() == 2 || (event.button() == 0 && (event.hasAltDown() || lockEditMode));
        if (directLock) {
            sendMenuButton(CookingPotMenu.BUTTON_TOGGLE_LOCK_BASE + slot.index);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (recipeGuide.handleScroll(mouseX, mouseY, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void renderStratum3ExtraItems(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        RodelHearthUi.renderLockedSlotGhostItems(
            graphics,
            theme,
            menu.slots,
            activeSlotRectsGui(),
            CookingPotBlockEntity.INPUT_SLOTS,
            menu::isSlotLocked,
            menu::getSlotFilterStack
        );
        recipeGuide.renderStratum3Items(graphics);
    }

    @Override
    protected void renderStratum4OverItems(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        int mouseX,
        int mouseY,
        float partialTick
    ) {
        RodelHearthUi.renderLockedSlotGhostVeils(
            graphics,
            theme,
            menu.slots,
            activeSlotRectsGui(),
            CookingPotBlockEntity.INPUT_SLOTS,
            menu::isSlotLocked,
            menu::getSlotFilterStack
        );
    }

    @Override
    protected boolean renderCustomTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (recipeGuide.renderTooltip(graphics, font, mouseX, mouseY)) {
            return true;
        }
        if (thermalBadge != null && RodelHearthUi.containsGui(thermalBadge, mouseX, mouseY)) {
            ThermalTier tier = menu.getThermalTier();
            List<Component> lines = List.of(
                Component.translatable(menu.isHeated()
                    ? "hearthharvest.container.cooking_pot.heated"
                    : "hearthharvest.container.cooking_pot.not_heated"),
                Component.translatable("hearthharvest.container.thermal_tier", Component.translatable(tier.translationKey()))
                    .withStyle(RodelHearthUi.thermalFormatting(tier))
            );
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return true;
        }
        Slot hovered = hitTestSpatialSlot(mouseX, mouseY);
        Component lockTip = RodelHearthUi.lockedEmptySlotTooltip(
            hovered,
            CookingPotBlockEntity.INPUT_SLOTS,
            menu::isSlotLocked,
            menu::getSlotFilterStack
        );
        if (lockTip != null) {
            graphics.setTooltipForNextFrame(font, lockTip, mouseX, mouseY);
            return true;
        }
        return false;
    }
}
