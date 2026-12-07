package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.hearthharvest.content.aquaculture.PondCoreBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.PondCoreMenu;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.DynamicLabel;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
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
 * Rodel UI Spatial Field Studio screen for the Ecology Pond Core featuring Nautilus Spiral SDF
 * ornamentation, live ecology/thermal/basin telemetry card, and 3x2 harvest output wells.
 */
public final class RodelPondCoreScreen extends RodelSpatialContainerScreen<PondCoreMenu> {
    private @Nullable Badge speciesBadge;
    private @Nullable Badge ecoBadge;
    private @Nullable Badge giftBadge;
    private @Nullable Badge thermalBadge;
    private @Nullable DynamicLabel basinLabel;
    private @Nullable ProgressBar cycleBar;
    private @Nullable SurfacePanel ecologyCard;

    public RodelPondCoreScreen(PondCoreMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        boolean compact = RodelHearthUi.isCompact(logicalWidth, logicalHeight);
        float slotSize = RodelHearthUi.slotSize(compact);
        float slotGap = RodelHearthUi.slotGap(compact);
        float wingWidth = 9f * slotSize + 8f * slotGap + 28f;

        String sp = menu.getSpeciesId();
        Badge sBadge = Ui.badge(sp.isBlank() ? "" : AnglerJournalService.speciesDisplayName(sp).getString(), Badge.Tone.INFO)
            .id("hh-pond-species")
            .visible(!sp.isBlank());
        this.speciesBadge = sBadge;

        Badge eBadge = Ui.badge("Lv." + menu.getEcologyLevel() + " · " + menu.getPopulation() + "/" + menu.getCapacity(),
            menu.getEcologyLevel() >= 3 ? Badge.Tone.SUCCESS : Badge.Tone.ACCENT)
            .id("hh-pond-eco-badge");
        this.ecoBadge = eBadge;

        Badge gBadge = Ui.badge("★", Badge.Tone.WARNING)
            .id("hh-pond-gift-badge")
            .visible(menu.hasGift());
        this.giftBadge = gBadge;

        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .children(
                Ui.icon(IconId.WATER_DROP).size(15f, 15f),
                Ui.label(title.getString())
                    .id("hh-pond-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(14f)
                    .color(UiTheme::ink)
                    .shrink(1f)
                    .minWidth(0f),
                Ui.spacer(),
                sBadge,
                eBadge,
                gBadge
            );

        SlotWellNode feedWell = bindSlot(
            PondCoreBlockEntity.FEED_SLOT,
            Ui.slotWell(PondCoreBlockEntity.FEED_SLOT, SlotWellNode.Variant.AUXILIARY)
                .id("hh-pond-feed")
                .emptyPlaceholderIcon(IconId.SPARKLE)
                .size(slotSize, slotSize)
        );

        ThermalTier thermal = ThermalTier.fromLevel(menu.getThermalLevel());
        Badge tBadge = Ui.badge(
            RodelHearthUi.tr(thermal.translationKey()) + " · " + RodelHearthUi.tr(menu.getFluidMedium().translationKey()),
            RodelHearthUi.thermalBadgeTone(thermal)
        )
            .id("hh-pond-thermal")
            .icon(RodelHearthUi.thermalIcon(thermal));
        this.thermalBadge = tBadge;

        DynamicLabel bLabel = Ui.dynamicLabel(
            RodelHearthUi.tr("hearthharvest.container.pond_core.environment", menu.getVolume(), menu.getMatchedSubstrate())
        )
            .id("hh-pond-basin")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(11.5f)
            .color(UiTheme::muted);
        this.basinLabel = bLabel;

        ProgressBar cBar = Ui.progressBar(menu.getProgress() / (double) Math.max(1, menu.getTotal()))
            .id("hh-pond-progress")
            .widthPercent(1f)
            .barHeight(6f);
        this.cycleBar = cBar;

        SurfacePanel ecoPanel = Ui.panel()
            .id("hh-pond-ecology-card")
            .elevatedShadow(false)
            .column()
            .grow(1f)
            .minWidth(136f)
            .padding(10f, 9f, 10f, 9f)
            .gap(7f)
            .children(tBadge, bLabel, cBar);
        this.ecologyCard = ecoPanel;

        Box outputGrid = Ui.column().gap(slotGap);
        for (int row = 0; row < 2; row++) {
            Box r = Ui.row().gap(slotGap);
            for (int col = 0; col < 3; col++) {
                int idx = PondCoreBlockEntity.OUTPUT_START + row * 3 + col;
                SlotWellNode well = bindSlot(
                    idx,
                    Ui.slotWell(idx, SlotWellNode.Variant.OUTPUT_STANDARD)
                        .id("hh-pond-out-" + idx)
                        .size(slotSize, slotSize)
                );
                r.children(well);
            }
            outputGrid.children(r);
        }

        Box workArea = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(12f)
            .children(feedWell, ecoPanel, outputGrid);

        SurfacePanel heroCard = registerChromePanel(
            Ui.panel()
                .id("hh-pond-hero")
                .localBlur(true)
                .elevatedShadow(true)
                .topCrownBar(true)
                .ornament(SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL, SurfaceOrnamentPayload.ROLE_HERO)
                .ornamentIntensities(0.36f, 0.24f)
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
            SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL
        );

        return Ui.box()
            .id("hh-pond-root")
            .fillSize()
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .gap(10f)
            .children(heroCard, wing.root());
    }

    @Override
    protected void onSyncFrame(float partialTick) {
        String sp = menu.getSpeciesId();
        if (speciesBadge != null) {
            speciesBadge.visible(!sp.isBlank());
            if (!sp.isBlank()) {
                speciesBadge.text(AnglerJournalService.speciesDisplayName(sp).getString());
            }
        }
        if (ecoBadge != null) {
            ecoBadge.text("Lv." + menu.getEcologyLevel() + " · " + menu.getPopulation() + "/" + menu.getCapacity())
                .tone(menu.getEcologyLevel() >= 3 ? Badge.Tone.SUCCESS : Badge.Tone.ACCENT);
        }
        if (giftBadge != null) {
            giftBadge.visible(menu.hasGift());
        }
        ThermalTier thermal = ThermalTier.fromLevel(menu.getThermalLevel());
        if (thermalBadge != null) {
            thermalBadge.text(
                RodelHearthUi.tr(thermal.translationKey()) + " · " + RodelHearthUi.tr(menu.getFluidMedium().translationKey())
            )
                .tone(RodelHearthUi.thermalBadgeTone(thermal))
                .icon(RodelHearthUi.thermalIcon(thermal));
        }
        if (basinLabel != null) {
            basinLabel.setDynamicText(
                RodelHearthUi.tr("hearthharvest.container.pond_core.environment", menu.getVolume(), menu.getMatchedSubstrate())
            );
        }
        if (cycleBar != null) {
            cycleBar.progress(menu.getProgress() / (double) Math.max(1, menu.getTotal()));
        }
    }

    @Override
    protected boolean renderCustomTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (ecologyCard != null && RodelHearthUi.containsGui(ecologyCard, mouseX, mouseY)) {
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
            ).withStyle(RodelHearthUi.thermalFormatting(thermal)));
            lines.add(Component.translatable(
                "hearthharvest.container.pond_core.environment",
                menu.getVolume(),
                menu.getMatchedSubstrate()
            ).withStyle(ChatFormatting.GREEN));
            if (menu.hasGift()) {
                lines.add(Component.translatable("hearthharvest.container.pond_core.has_gift").withStyle(ChatFormatting.YELLOW));
            }
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return true;
        }
        return false;
    }
}
