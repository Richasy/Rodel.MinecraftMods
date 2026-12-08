package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlockEntity;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapMenu;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Rodel UI Spatial Field Studio screen for the coastal Crab Trap featuring Nautilus Spiral SDF
 * ornamentation, submerged eligibility telemetry, ocean bonus badge, and 3-slot catch tray.
 */
public final class RodelCrabTrapScreen extends RodelSpatialContainerScreen<CrabTrapMenu> {
    private @Nullable Badge statusBadge;
    private @Nullable Badge oceanBadge;
    private RodelHearthUi.@Nullable FlowArrowNode catchArrow;

    public RodelCrabTrapScreen(CrabTrapMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        boolean compact = RodelHearthUi.isCompact(logicalWidth, logicalHeight);
        float slotSize = RodelHearthUi.slotSize(compact);
        float slotGap = RodelHearthUi.slotGap(compact);
        float wingWidth = 9f * slotSize + 8f * slotGap + 28f;

        boolean eligible = menu.isSubmergedEligible();
        Badge sBadge = Ui.badge(
            RodelHearthUi.tr(eligible ? "hearthharvest.container.crab_trap.active" : "hearthharvest.container.crab_trap.needs_water"),
            eligible ? Badge.Tone.INFO : Badge.Tone.CRITICAL
        )
            .id("hh-trap-status")
            .icon(IconId.WATER_DROP);
        this.statusBadge = sBadge;

        Badge oBadge = Ui.badge(
            RodelHearthUi.tr("hearthharvest.container.crab_trap.ocean_bonus"),
            Badge.Tone.SUCCESS
        )
            .id("hh-trap-ocean")
            .icon(IconId.SPARKLE)
            .visible(menu.hasOceanBonus());
        this.oceanBadge = oBadge;

        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .children(
                Ui.icon(IconId.WATER_DROP).size(15f, 15f),
                Ui.label(title.getString())
                    .id("hh-trap-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(14f)
                    .color(UiTheme::ink)
                    .shrink(1f)
                    .minWidth(0f),
                Ui.spacer(),
                oBadge,
                sBadge
            );

        SlotWellNode baitWell = bindSlot(
            CrabTrapBlockEntity.BAIT_SLOT,
            Ui.slotWell(CrabTrapBlockEntity.BAIT_SLOT, SlotWellNode.Variant.AUXILIARY)
                .id("hh-trap-bait")
                .accentColor(RodelHearthUi.AQUATIC_SECONDARY)
                .emptyPlaceholderIcon(IconId.TARGET)
                .size(slotSize, slotSize)
        );

        RodelHearthUi.FlowArrowNode progArrow = new RodelHearthUi.FlowArrowNode(RodelHearthUi.AQUATIC_PRIMARY)
            .id("hh-trap-progress")
            .size(compact ? 78f : 96f, 20f);
        progArrow.update(menu.getProgressScaled() / 24.0f, eligible || menu.getProgressScaled() > 0);
        this.catchArrow = progArrow;

        Box flowCol = Ui.column()
            .grow(1f)
            .minWidth(88f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .children(progArrow);

        Box outputRow = Ui.row().gap(slotGap);
        for (int i = 0; i < CrabTrapBlockEntity.OUTPUT_SLOTS; i++) {
            int idx = CrabTrapBlockEntity.OUTPUT_START + i;
            SlotWellNode well = bindSlot(
                idx,
                Ui.slotWell(idx, SlotWellNode.Variant.OUTPUT_STANDARD)
                    .id("hh-trap-out-" + i)
                    .accentColor(RodelHearthUi.AQUATIC_PRIMARY)
                    .size(slotSize, slotSize)
            );
            outputRow.children(well);
        }

        Box workArea = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(14f)
            .padding(4f, 6f, 4f, 6f)
            .children(baitWell, flowCol, outputRow);

        SurfacePanel heroCard = registerChromePanel(
            Ui.panel()
                .id("hh-trap-hero")
                .localBlur(true)
                .elevatedShadow(true)
                .topCrownBar(true)
                .ornament(SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL, SurfaceOrnamentPayload.ROLE_HERO)
                .ornamentColors(RodelHearthUi.AQUATIC_PRIMARY, RodelHearthUi.AQUATIC_SECONDARY)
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
            RodelHearthUi.AQUATIC_PRIMARY,
            RodelHearthUi.AQUATIC_SECONDARY
        );

        return Ui.box()
            .id("hh-trap-root")
            .fillSize()
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .gap(10f)
            .children(heroCard, wing.root());
    }

    @Override
    protected void onSyncFrame(float partialTick) {
        boolean eligible = menu.isSubmergedEligible();
        if (statusBadge != null) {
            statusBadge.text(RodelHearthUi.tr(eligible ? "hearthharvest.container.crab_trap.active" : "hearthharvest.container.crab_trap.needs_water"))
                .tone(eligible ? Badge.Tone.INFO : Badge.Tone.CRITICAL);
        }
        if (oceanBadge != null) {
            oceanBadge.visible(menu.hasOceanBonus());
        }
        if (catchArrow != null) {
            catchArrow.update(menu.getProgressScaled() / 24.0f, eligible || menu.getProgressScaled() > 0);
        }
    }

    @Override
    protected boolean renderCustomTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (statusBadge != null && RodelHearthUi.containsGui(statusBadge, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(menu.isSubmergedEligible()
                ? "hearthharvest.container.crab_trap.active"
                : "hearthharvest.container.crab_trap.needs_water")
                .withStyle(menu.isSubmergedEligible() ? ChatFormatting.AQUA : ChatFormatting.RED));
            if (menu.hasOceanBonus()) {
                lines.add(Component.translatable("hearthharvest.container.crab_trap.ocean_bonus").withStyle(ChatFormatting.GREEN));
            }
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return true;
        }
        return false;
    }
}
