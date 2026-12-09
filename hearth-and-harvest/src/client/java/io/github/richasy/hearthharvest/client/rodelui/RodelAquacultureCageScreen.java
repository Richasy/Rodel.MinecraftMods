package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.content.aquaculture.AquacultureCageBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.AquacultureCageMenu;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.SlotWellNode;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.api.RodelSpatialContainerScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Rodel UI Spatial Field Studio screen for the open-water Aquaculture Cage featuring Nautilus
 * Spiral SDF ornamentation, broodstock + feed wells, eligibility telemetry, and 3 harvest wells.
 */
public final class RodelAquacultureCageScreen extends RodelSpatialContainerScreen<AquacultureCageMenu> {
    private @Nullable Badge statusBadge;
    private RodelHearthUi.@Nullable FlowArrowNode cycleArrow;

    public RodelAquacultureCageScreen(AquacultureCageMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        boolean compact = RodelHearthUi.isCompact(logicalWidth, logicalHeight);
        float slotSize = RodelHearthUi.slotSize(compact);
        float slotGap = RodelHearthUi.slotGap(compact);
        float wingWidth = 9f * slotSize + 8f * slotGap + 28f;

        boolean eligible = menu.isEligible();
        Badge sBadge = Ui.badge(
            RodelHearthUi.tr(eligible ? "hearthharvest.container.aquaculture_cage.active" : "hearthharvest.container.aquaculture_cage.needs_water"),
            eligible ? Badge.Tone.INFO : Badge.Tone.CRITICAL
        )
            .id("hh-cage-status")
            .icon(IconId.WATER_DROP);
        this.statusBadge = sBadge;

        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .children(
                Ui.icon(IconId.WATER_DROP).size(15f, 15f),
                Ui.label(title.getString())
                    .id("hh-cage-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(14f)
                    .color(UiTheme::ink)
                    .shrink(1f)
                    .minWidth(0f),
                Ui.spacer(),
                sBadge
            );

        SlotWellNode broodWell = bindSlot(
            AquacultureCageBlockEntity.BROODSTOCK_SLOT,
            Ui.slotWell(AquacultureCageBlockEntity.BROODSTOCK_SLOT, SlotWellNode.Variant.AUXILIARY)
                .id("hh-cage-brood")
                .accentColor(RodelHearthUi.CAGE_SECONDARY)
                .emptyPlaceholderIcon(IconId.WATER_DROP)
                .size(slotSize, slotSize)
        );
        SlotWellNode feedWell = bindSlot(
            AquacultureCageBlockEntity.FEED_SLOT,
            Ui.slotWell(AquacultureCageBlockEntity.FEED_SLOT, SlotWellNode.Variant.AUXILIARY)
                .id("hh-cage-feed")
                .accentColor(RodelHearthUi.CAGE_SECONDARY)
                .emptyPlaceholderIcon(IconId.SPARKLE)
                .size(slotSize, slotSize)
        );
        Box inputCol = Ui.column().gap(slotGap).children(broodWell, feedWell);

        RodelHearthUi.FlowArrowNode cArrow = new RodelHearthUi.FlowArrowNode(RodelHearthUi.CAGE_PRIMARY)
            .id("hh-cage-progress")
            .size(compact ? 78f : 96f, 20f);
        cArrow.update(menu.getProgress() / (float) Math.max(1, menu.getTotal()), eligible || menu.getProgress() > 0);
        this.cycleArrow = cArrow;

        Box flowCol = Ui.column()
            .grow(1f)
            .minWidth(88f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .children(cArrow);

        Box outputRow = Ui.row().gap(slotGap);
        for (int i = 0; i < AquacultureCageBlockEntity.OUTPUT_SLOTS; i++) {
            int idx = AquacultureCageBlockEntity.OUTPUT_START + i;
            SlotWellNode well = bindSlot(
                idx,
                Ui.slotWell(idx, SlotWellNode.Variant.OUTPUT_STANDARD)
                    .id("hh-cage-out-" + i)
                    .accentColor(RodelHearthUi.CAGE_PRIMARY)
                    .size(slotSize, slotSize)
            );
            outputRow.children(well);
        }

        Box workArea = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(14f)
            .padding(4f, 4f, 4f, 4f)
            .children(inputCol, flowCol, outputRow);

        SurfacePanel heroCard = registerChromePanel(
            Ui.panel()
                .id("hh-cage-hero")
                .localBlur(true)
                .elevatedShadow(true)
                .topCrownBar(true)
                .ornament(SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL, SurfaceOrnamentPayload.ROLE_HERO)
                .ornamentColors(RodelHearthUi.CAGE_PRIMARY, RodelHearthUi.CAGE_SECONDARY)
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
            SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL,
            RodelHearthUi.CAGE_PRIMARY,
            RodelHearthUi.CAGE_SECONDARY
        );

        return Ui.box()
            .id("hh-cage-root")
            .fillSize()
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .gap(10f)
            .children(heroCard, wing.root());
    }

    @Override
    protected void onSyncFrame(float partialTick) {
        boolean eligible = menu.isEligible();
        if (statusBadge != null) {
            statusBadge.text(RodelHearthUi.tr(eligible ? "hearthharvest.container.aquaculture_cage.active" : "hearthharvest.container.aquaculture_cage.needs_water"))
                .tone(eligible ? Badge.Tone.INFO : Badge.Tone.CRITICAL);
        }
        if (cycleArrow != null) {
            cycleArrow.update(menu.getProgress() / (float) Math.max(1, menu.getTotal()), eligible || menu.getProgress() > 0);
        }
    }

    @Override
    protected boolean renderCustomTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (statusBadge != null && RodelHearthUi.containsGui(statusBadge, mouseX, mouseY)) {
            Component line = Component.translatable(menu.isEligible()
                ? "hearthharvest.container.aquaculture_cage.active"
                : "hearthharvest.container.aquaculture_cage.needs_water")
                .withStyle(menu.isEligible() ? ChatFormatting.AQUA : ChatFormatting.RED);
            graphics.setComponentTooltipForNextFrame(font, List.of(line), mouseX, mouseY);
            return true;
        }
        return false;
    }
}
