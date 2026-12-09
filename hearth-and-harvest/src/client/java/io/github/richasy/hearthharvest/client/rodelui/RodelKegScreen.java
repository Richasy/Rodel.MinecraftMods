package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.api.culinary.VintageTier;
import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.workstation.KegBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.KegMenu;
import io.github.richasy.hearthharvest.core.RecipeGuideFilter.WorkstationRecipeStation;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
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
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Rodel UI Spatial Field Studio screen for the Fermentation Keg with Coffered Brass ornamentation,
 * 5-tier bidirectional thermometer strip, cellar vintage aging meter, slot locking, and recipe drawer.
 */
public final class RodelKegScreen extends RodelSpatialContainerScreen<KegMenu> {
    private final RodelKitchenRecipeGuide recipeGuide;
    private final SlotWellNode[] inputWells = new SlotWellNode[KegBlockEntity.INPUT_SLOTS];
    private boolean lockEditMode;

    private @Nullable Badge thermalBadge;
    private @Nullable Badge vintageBadge;
    private RodelHearthUi.@Nullable FlowArrowNode fermentArrow;
    private @Nullable ProgressBar agingBar;
    private RodelHearthUi.@Nullable ThermalStripNode thermoStrip;
    private @Nullable BevelButton lockToggleBtn;
    private @Nullable BevelButton unlockAllBtn;
    private @Nullable BevelButton guideToggleBtn;

    public RodelKegScreen(KegMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.recipeGuide = new RodelKitchenRecipeGuide(
            WorkstationRecipeStation.FERMENTING_KEG,
            menu.containerId,
            playerInventory,
            SurfaceOrnamentPayload.MOTIF_COFFERED_BRASS,
            RodelHearthUi.KEG_PRIMARY,
            RodelHearthUi.KEG_SECONDARY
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
            .id("hh-keg-thermal-badge")
            .icon(RodelHearthUi.thermalIcon(tier));
        this.thermalBadge = tBadge;

        Badge vBadge = Ui.badge("", Badge.Tone.ACCENT)
            .id("hh-keg-vintage-badge")
            .icon(IconId.SPARKLE)
            .visible(false);
        this.vintageBadge = vBadge;

        BevelButton guideBtn = Ui.iconButton(IconId.BOOK_OPEN, RodelHearthUi.tr("hearthharvest.container.recipe_book.toggle"))
            .id("hh-keg-guide-toggle")
            .role(recipeGuide.isOpen() ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD)
            .size(28f, 28f)
            .onClick(this::toggleRecipeGuide);
        this.guideToggleBtn = guideBtn;

        List<UiNode<?>> headerChildren = new ArrayList<>();
        headerChildren.add(Ui.icon(IconId.POTION).size(15f, 15f));
        headerChildren.add(
            Ui.label(title.getString())
                .id("hh-keg-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(14f)
                .color(UiTheme::ink)
                .shrink(1f)
                .minWidth(0f)
        );
        headerChildren.add(Ui.spacer());
        headerChildren.add(vBadge);
        headerChildren.add(tBadge);

        if (lockingEnabled) {
            BevelButton lockBtn = Ui.iconButton(
                lockEditMode ? IconId.LOCK : IconId.UNLOCK,
                RodelHearthUi.tr(lockEditMode ? "hearthharvest.container.slot_lock.mode_on" : "hearthharvest.container.slot_lock.mode_off")
            )
                .id("hh-keg-lock-toggle")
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
                .id("hh-keg-unlock-all")
                .subtleCritical()
                .size(28f, 28f)
                .visible(menu.hasAnyLockedSlot())
                .onClick(() -> {
                    sendMenuButton(KegMenu.BUTTON_UNLOCK_ALL);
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

        // Left: 2x2 lockable inputs (0..3) + Starter Fluid (4)
        Box inputGrid = Ui.column().gap(slotGap);
        for (int row = 0; row < 2; row++) {
            Box r = Ui.row().gap(slotGap);
            for (int col = 0; col < 2; col++) {
                int idx = row * 2 + col;
                SlotWellNode well = Ui.slotWell(idx, SlotWellNode.Variant.STANDARD)
                    .id("hh-keg-in-" + idx)
                    .accentColor(RodelHearthUi.KEG_PRIMARY)
                    .size(slotSize, slotSize);
                inputWells[idx] = bindSlot(idx, well);
                r.children(well);
            }
            inputGrid.children(r);
        }
        SlotWellNode fluidWell = bindSlot(
            KegBlockEntity.FLUID_SLOT,
            Ui.slotWell(KegBlockEntity.FLUID_SLOT, SlotWellNode.Variant.AUXILIARY)
                .id("hh-keg-fluid")
                .accentColor(RodelHearthUi.AQUATIC_SECONDARY)
                .emptyPlaceholderIcon(IconId.WATER_DROP)
                .size(slotSize, slotSize)
        );
        Box leftInputs = Ui.row()
            .alignItems(FlexAlign.CENTER)
            .gap(slotGap + 2f)
            .children(inputGrid, fluidWell);

        // Center: Architectural flow arrow + 5-tier thermometer + cellar aging bar
        RodelHearthUi.FlowArrowNode fArrow = new RodelHearthUi.FlowArrowNode(RodelHearthUi.KEG_PRIMARY)
            .id("hh-keg-progress")
            .size(compact ? 68f : 82f, 18f);
        fArrow.update(menu.getProgressScaled() / 24.0f, menu.getProgressScaled() > 0);
        this.fermentArrow = fArrow;

        RodelHearthUi.ThermalStripNode strip = new RodelHearthUi.ThermalStripNode()
            .id("hh-keg-thermo")
            .widthPercent(1f);
        this.thermoStrip = strip;

        ProgressBar aBar = Ui.progressBar(0.0)
            .id("hh-keg-aging")
            .widthPercent(1f)
            .barHeight(4f)
            .visible(false);
        this.agingBar = aBar;

        Box centerCol = Ui.column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .gap(8f)
            .grow(1f)
            .minWidth(112f)
            .children(fArrow, strip, aBar);

        // Right: Brew preview (5) over Vessel (6) + Output (7)
        SlotWellNode brewWell = bindSlot(
            KegBlockEntity.BREW_SLOT,
            Ui.slotWell(KegBlockEntity.BREW_SLOT, SlotWellNode.Variant.OUTPUT_LARGE)
                .id("hh-keg-brew")
                .accentColor(RodelHearthUi.KEG_PRIMARY)
                .size(slotSize + 4f, slotSize + 4f)
        );
        SlotWellNode vesselWell = bindSlot(
            KegBlockEntity.CONTAINER_SLOT,
            Ui.slotWell(KegBlockEntity.CONTAINER_SLOT, SlotWellNode.Variant.AUXILIARY)
                .id("hh-keg-vessel")
                .accentColor(RodelHearthUi.KEG_SECONDARY)
                .emptyPlaceholderIcon(IconId.BOX)
                .size(slotSize, slotSize)
        );
        SlotWellNode outWell = bindSlot(
            KegBlockEntity.OUTPUT_SLOT,
            Ui.slotWell(KegBlockEntity.OUTPUT_SLOT, SlotWellNode.Variant.OUTPUT_STANDARD)
                .id("hh-keg-output")
                .accentColor(RodelHearthUi.KEG_PRIMARY)
                .size(slotSize, slotSize)
        );

        Box outputCol = Ui.column()
            .alignItems(FlexAlign.END)
            .gap(slotGap)
            .children(
                Ui.row().alignItems(FlexAlign.CENTER).gap(slotGap).children(brewWell),
                Ui.row().alignItems(FlexAlign.CENTER).gap(slotGap).children(vesselWell, outWell)
            );

        Box workArea = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(compact ? 10f : 14f)
            .children(leftInputs, centerCol, outputCol);

        SurfacePanel heroCard = registerChromePanel(
            Ui.panel()
                .id("hh-keg-hero")
                .localBlur(true)
                .elevatedShadow(true)
                .topCrownBar(true)
                .ornament(SurfaceOrnamentPayload.MOTIF_COFFERED_BRASS, SurfaceOrnamentPayload.ROLE_HERO)
                .ornamentColors(RodelHearthUi.KEG_PRIMARY, RodelHearthUi.KEG_SECONDARY)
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
            SurfaceOrnamentPayload.MOTIF_COFFERED_BRASS,
            RodelHearthUi.KEG_PRIMARY,
            RodelHearthUi.KEG_SECONDARY
        );

        Box mainStack = Ui.column()
            .id("hh-keg-main-stack")
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .children(heroCard, wing.root());

        SurfacePanel guideDrawer = registerChromePanel(
            recipeGuide.buildDrawer(compact, this::rebuildTree)
        );

        return Ui.box()
            .id("hh-keg-root")
            .fillSize()
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .children(
                Ui.row()
                    .alignItems(FlexAlign.START)
                    .gap(compact ? 10f : 12f)
                    .children(guideDrawer, mainStack)
            );
    }

    @Override
    protected void onSyncFrame(float partialTick) {
        for (int i = 0; i < inputWells.length; i++) {
            if (inputWells[i] != null) {
                inputWells[i].locked(menu.isSlotLocked(i));
            }
        }
        if (fermentArrow != null) {
            fermentArrow.update(menu.getProgressScaled() / 24.0f, menu.getProgressScaled() > 0);
        }
        ThermalTier tier = menu.getThermalTier();
        if (thermalBadge != null) {
            thermalBadge.text(RodelHearthUi.tr(tier.translationKey()))
                .tone(RodelHearthUi.thermalBadgeTone(tier))
                .icon(RodelHearthUi.thermalIcon(tier));
        }
        int encoded = menu.getEncodedTempRange();
        int minIdx = -1;
        int maxIdx = -1;
        if (encoded >= 0) {
            minIdx = Math.max(0, Math.min(4, KegBlockEntity.decodeMinTier(encoded).level() + 2));
            maxIdx = Math.max(0, Math.min(4, KegBlockEntity.decodeMaxTier(encoded).level() + 2));
        }
        if (thermoStrip != null) {
            thermoStrip.update(tier, minIdx, maxIdx, menu.getStatusFlag() == 2);
        }

        ItemStack brew = menu.slots.get(KegBlockEntity.BREW_SLOT).getItem();
        boolean showAging = HearthConfigLoader.current().brewing().enableCellarVintageAging()
            && !brew.isEmpty() && KegBlockEntity.isAgeableBrew(brew);
        if (vintageBadge != null) {
            vintageBadge.visible(showAging);
            if (showAging) {
                VintageTier vt = menu.getBrewVintageTier();
                vintageBadge.text(RodelHearthUi.tr(vt.translationKey()))
                    .tone(vt == VintageTier.RESERVE ? Badge.Tone.SUCCESS : Badge.Tone.ACCENT);
            }
        }
        if (agingBar != null) {
            agingBar.visible(showAging);
            if (showAging) {
                agingBar.progress(menu.getBrewVintageTier() == VintageTier.RESERVE ? 1.0 : menu.getCellarAgingPercent() / 100.0);
            }
        }

        syncLockButtons();
        recipeGuide.syncFrame();
    }

    private void syncLockButtons() {
        if (lockToggleBtn != null) {
            lockToggleBtn.leadingIcon(lockEditMode ? IconId.LOCK : IconId.UNLOCK)
                .role(lockEditMode ? BevelButton.Role.ACCENT : BevelButton.Role.STANDARD);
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
        if (slot.index < 0 || slot.index >= KegBlockEntity.INPUT_SLOTS) {
            return false;
        }
        boolean directLock = event.button() == 2 || (event.button() == 0 && (event.hasAltDown() || lockEditMode));
        if (directLock) {
            sendMenuButton(KegMenu.BUTTON_TOGGLE_LOCK_BASE + slot.index);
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
            graphics, theme, menu.slots, activeSlotRectsGui(), KegBlockEntity.INPUT_SLOTS,
            menu::isSlotLocked, menu::getSlotFilterStack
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
            graphics, theme, menu.slots, activeSlotRectsGui(), KegBlockEntity.INPUT_SLOTS,
            menu::isSlotLocked, menu::getSlotFilterStack
        );
    }

    @Override
    protected boolean renderCustomTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (recipeGuide.renderTooltip(graphics, font, mouseX, mouseY)) {
            return true;
        }
        if ((thermoStrip != null && RodelHearthUi.containsGui(thermoStrip, mouseX, mouseY))
            || (thermalBadge != null && RodelHearthUi.containsGui(thermalBadge, mouseX, mouseY))) {
            ThermalTier tier = menu.getThermalTier();
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("hearthharvest.container.thermal_tier", Component.translatable(tier.translationKey()))
                .withStyle(RodelHearthUi.thermalFormatting(tier)));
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
            return true;
        }
        Slot hovered = hitTestSpatialSlot(mouseX, mouseY);
        Component lockTip = RodelHearthUi.lockedEmptySlotTooltip(
            hovered, KegBlockEntity.INPUT_SLOTS, menu::isSlotLocked, menu::getSlotFilterStack
        );
        if (lockTip != null) {
            graphics.setTooltipForNextFrame(font, lockTip, mouseX, mouseY);
            return true;
        }
        return false;
    }
}
