package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxMenu;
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
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Rodel UI Spatial Field Studio screen for the 13-slot Tackle Box featuring Coffered Brass
 * ornamentation, structured Rod/Hook/Bobber/Bait rig slots, and a 3x3 tackle storage matrix.
 */
public final class RodelTackleBoxScreen extends RodelSpatialContainerScreen<TackleBoxMenu> {
    private @Nullable Badge rigBadge;

    public RodelTackleBoxScreen(TackleBoxMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        boolean compact = RodelHearthUi.isCompact(logicalWidth, logicalHeight);
        float slotSize = RodelHearthUi.slotSize(compact);
        float slotGap = RodelHearthUi.slotGap(compact);
        float wingWidth = 9f * slotSize + 8f * slotGap + 28f;

        Badge rBadge = Ui.badge(formatRigSummary(), Badge.Tone.NEUTRAL)
            .id("hh-tackle-rig-badge")
            .icon(IconId.TOOLBOX);
        this.rigBadge = rBadge;

        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .children(
                Ui.icon(IconId.TOOLBOX).size(15f, 15f),
                Ui.label(title.getString())
                    .id("hh-tackle-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(14f)
                    .color(UiTheme::ink)
                    .shrink(1f)
                    .minWidth(0f),
                Ui.spacer(),
                rBadge
            );

        // Left rig assembly: Rod hero well + Hook / Bobber / Bait column
        SlotWellNode rodWell = bindSlot(
            TackleBoxBlockEntity.ROD_SLOT,
            Ui.slotWell(TackleBoxBlockEntity.ROD_SLOT, SlotWellNode.Variant.OUTPUT_LARGE)
                .id("hh-tackle-rod")
                .accentColor(RodelHearthUi.TACKLE_PRIMARY)
                .emptyPlaceholderIcon(IconId.TOOLBOX)
                .size(slotSize + 6f, slotSize + 6f)
        );
        SlotWellNode hookWell = bindSlot(
            TackleBoxBlockEntity.HOOK_SLOT,
            Ui.slotWell(TackleBoxBlockEntity.HOOK_SLOT, SlotWellNode.Variant.AUXILIARY)
                .id("hh-tackle-hook")
                .accentColor(RodelHearthUi.TACKLE_SECONDARY)
                .emptyPlaceholderIcon(IconId.LINK)
                .size(slotSize, slotSize)
        );
        SlotWellNode bobberWell = bindSlot(
            TackleBoxBlockEntity.BOBBER_SLOT,
            Ui.slotWell(TackleBoxBlockEntity.BOBBER_SLOT, SlotWellNode.Variant.AUXILIARY)
                .id("hh-tackle-bobber")
                .accentColor(RodelHearthUi.TACKLE_SECONDARY)
                .emptyPlaceholderIcon(IconId.TARGET)
                .size(slotSize, slotSize)
        );
        SlotWellNode baitWell = bindSlot(
            TackleBoxBlockEntity.BAIT_SLOT,
            Ui.slotWell(TackleBoxBlockEntity.BAIT_SLOT, SlotWellNode.Variant.AUXILIARY)
                .id("hh-tackle-bait")
                .accentColor(RodelHearthUi.TACKLE_SECONDARY)
                .emptyPlaceholderIcon(IconId.SPARKLE)
                .size(slotSize, slotSize)
        );

        Box attachCol = Ui.column()
            .gap(slotGap)
            .children(hookWell, bobberWell, baitWell);

        RodelHearthUi.RigConnectorNode rigConnector = new RodelHearthUi.RigConnectorNode()
            .id("hh-tackle-rig-connector")
            .size(20f, 3f * slotSize + 2f * slotGap);

        Box rigGroup = Ui.row()
            .alignItems(FlexAlign.CENTER)
            .gap(2f)
            .children(rodWell, rigConnector, attachCol);

        // Right: 3x3 tackle storage grid (slots 4..12)
        Box storageGrid = Ui.column().gap(slotGap);
        for (int row = 0; row < 3; row++) {
            Box r = Ui.row().gap(slotGap);
            for (int col = 0; col < 3; col++) {
                int idx = TackleBoxBlockEntity.STORAGE_START + row * 3 + col;
                SlotWellNode well = bindSlot(
                    idx,
                    Ui.slotWell(idx, SlotWellNode.Variant.STANDARD)
                        .id("hh-tackle-store-" + idx)
                        .accentColor(RodelHearthUi.TACKLE_PRIMARY)
                        .size(slotSize, slotSize)
                );
                r.children(well);
            }
            storageGrid.children(r);
        }

        Box workArea = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .padding(10f, 4f, 10f, 4f)
            .gap(14f)
            .children(rigGroup, storageGrid);

        SurfacePanel heroCard = registerChromePanel(
            Ui.panel()
                .id("hh-tackle-hero")
                .localBlur(true)
                .elevatedShadow(true)
                .topCrownBar(true)
                .ornament(SurfaceOrnamentPayload.MOTIF_COFFERED_BRASS, SurfaceOrnamentPayload.ROLE_HERO)
                .ornamentColors(RodelHearthUi.TACKLE_PRIMARY, RodelHearthUi.TACKLE_SECONDARY)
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
            RodelHearthUi.TACKLE_PRIMARY,
            RodelHearthUi.TACKLE_SECONDARY
        );

        return Ui.box()
            .id("hh-tackle-root")
            .fillSize()
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .gap(10f)
            .children(heroCard, wing.root());
    }

    private String formatRigSummary() {
        int loaded = 0;
        for (int i = 0; i < TackleBoxBlockEntity.INVENTORY_SIZE && i < menu.slots.size(); i++) {
            if (menu.slots.get(i).hasItem()) {
                loaded++;
            }
        }
        return loaded + " / " + TackleBoxBlockEntity.INVENTORY_SIZE;
    }

    @Override
    protected void onSyncFrame(float partialTick) {
        if (rigBadge != null) {
            rigBadge.text(formatRigSummary());
        }
    }

    @Override
    protected boolean renderCustomTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Slot hovered = hitTestSpatialSlot(mouseX, mouseY);
        if (hovered != null && !hovered.hasItem() && hovered.index < TackleBoxBlockEntity.INVENTORY_SIZE) {
            String key = switch (hovered.getContainerSlot()) {
                case TackleBoxBlockEntity.ROD_SLOT -> "hearthharvest.container.tackle_box.slot_rod";
                case TackleBoxBlockEntity.HOOK_SLOT -> "hearthharvest.container.tackle_box.slot_hook";
                case TackleBoxBlockEntity.BOBBER_SLOT -> "hearthharvest.container.tackle_box.slot_bobber";
                case TackleBoxBlockEntity.BAIT_SLOT -> "hearthharvest.container.tackle_box.slot_bait";
                default -> null;
            };
            if (key != null) {
                graphics.setComponentTooltipForNextFrame(
                    font,
                    List.of(Component.translatable(key).withStyle(ChatFormatting.GRAY)),
                    mouseX,
                    mouseY
                );
                return true;
            }
        }
        return false;
    }
}
