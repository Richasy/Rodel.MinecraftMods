package io.github.richasy.rodel.ui.screens.container;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Pure-Java architectural painter for Batch 2–6 Spatial Field Studio container workstations.
 *
 * <p>Reuses {@link ContainerChromePainter}'s frosted glass modules, 0px sharp bevels, recessed
 * slot wells, and theme-derived tokens with zero hardcoded hex colors and full High-Contrast
 * compliance.
 */
public final class ContainerStationPainter {
    private ContainerStationPainter() {}

    /**
     * Paints the station-specific Left/Right Wing modules and shared Backpack + Quickbar cards.
     */
    public static void paintStationModules(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStrings strings,
        ContainerStationStrings stationStrings,
        boolean stationInputFocused,
        boolean reducedMotion
    ) {
        ContainerStationState station = state.station();
        ContainerStationModel model = station.model();
        SpatialContainerLayout layout = state.layout();
        if (!layout.showRightWing() && !layout.showLeftWing()) {
            return;
        }

        if (model instanceof ContainerStationModel.Storage storage) {
            paintStorageModule(canvas, ctx, state, storage);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Crafter crafter) {
            paintCrafterModule(canvas, ctx, state, crafter, stationStrings);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Smelting smelting) {
            paintSmeltingModule(canvas, ctx, state, smelting, stationStrings);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Brewing brewing) {
            paintBrewingModule(canvas, ctx, state, brewing, stationStrings);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Anvil anvil) {
            paintAnvilModule(canvas, ctx, state, anvil, stationStrings, stationInputFocused, reducedMotion);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Smithing smithing) {
            paintSmithingModules(canvas, ctx, state, smithing, stationStrings);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Enchanting enchanting) {
            paintEnchantingModules(canvas, ctx, state, enchanting, stationStrings, reducedMotion);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Grindstone grindstone) {
            paintGrindstoneModule(canvas, ctx, state, grindstone, stationStrings);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Stonecutter stonecutter) {
            paintStonecutterModules(canvas, ctx, state, stonecutter, stationStrings, reducedMotion);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Loom loom) {
            paintLoomModules(canvas, ctx, state, loom, stationStrings, reducedMotion);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Cartography cartography) {
            paintCartographyModules(canvas, ctx, state, cartography, stationStrings);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Beacon beacon) {
            paintBeaconModule(canvas, ctx, state, beacon, stationStrings, reducedMotion);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Merchant merchant) {
            paintMerchantModules(canvas, ctx, state, merchant, stationStrings, reducedMotion);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Mount mount) {
            paintMountModules(canvas, ctx, state, mount, stationStrings);
            paintStandardInventoryAndQuickbar(canvas, ctx, state, strings);
        } else if (model instanceof ContainerStationModel.Creative creative) {
            paintCreativeStudio(canvas, ctx, state, creative, strings, stationStrings, stationInputFocused, reducedMotion);
        }
    }

    private static void paintSmeltingModule(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Smelting smelting,
        ContainerStationStrings stationStrings
    ) {
        SpatialContainerLayout layout = state.layout();
        if (!layout.showRightWing()) {
            return;
        }
        StationLayoutGeometry geom = state.station().geometry();
        Rect card = layout.workstationCardRect();
        if (card.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int accent = ContainerChromePainter.resolveStationAccent(theme, state.kind());
        int emberColor = theme.isHighContrast()
            ? theme.focus()
            : ColorUtil.lerp(theme.hud().vitalFood(), theme.semantics().warning(), 0.35f);

        ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);

        float padX = layout.backpackSlotRects().isEmpty()
            ? 32f * s
            : (layout.backpackSlotRects().get(0).x() - card.x());
        String sectionTitle = switch (state.kind()) {
            case BLAST_FURNACE -> stationStrings.blastChamberLabel();
            case SMOKER -> stationStrings.smokerChamberLabel();
            default -> stationStrings.smeltingChamberLabel();
        };
        String rightTag = smelting.lit()
            ? (stationStrings.smeltingActiveLabel() + "  ·  " + Math.round(smelting.burnProgress() * 100f) + "%")
            : stationStrings.smeltingIdleLabel();
        ContainerChromePainter.paintModuleMicroHeader(
            canvas,
            ctx,
            new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f, 18f * s),
            IconId.FLAME,
            sectionTitle,
            rightTag,
            smelting.lit() ? emberColor : accent,
            s
        );

        Rect chamberMat = geom.primaryWidgetRect();
        if (!chamberMat.isEmpty()) {
            ContainerChromePainter.paintCornerDraftingBrackets(
                canvas,
                theme,
                chamberMat,
                8f * s,
                1.25f,
                smelting.lit() ? ColorUtil.withAlpha(emberColor, 0.72f) : 0
            );
        }

        // Fuel Flame Vertical Meter between Ingredient (top) and Fuel (bottom)
        Rect flameRect = geom.progressPrimaryRect();
        if (!flameRect.isEmpty()) {
            float barW = Math.max(4f, 5f * s);
            float barH = Math.max(16f, flameRect.height() - 6f * s);
            Rect track = new Rect(
                flameRect.right() - barW - 4f * s,
                flameRect.y() + (flameRect.height() - barH) * 0.5f,
                barW,
                barH
            );
            int trackBg = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.hud().slotFill(), 0.85f);
            ContainerChromePainter.emitFlat(canvas, track, r, trackBg);
            if (smelting.lit() && smelting.litProgress() > 0.001f) {
                float fillH = Math.max(2f, barH * smelting.litProgress());
                ContainerChromePainter.emitFlat(
                    canvas,
                    new Rect(track.x(), track.bottom() - fillH, track.width(), fillH),
                    r,
                    emberColor
                );
            }
            float iconSz = Math.min(20f * s, flameRect.height() * 0.62f);
            int iconCol = smelting.lit()
                ? emberColor
                : ColorUtil.withAlpha(theme.muted(), 0.52f);
            ContainerChromePainter.drawIcon(
                canvas,
                IconId.FLAME,
                flameRect.x() + (flameRect.width() - barW - 6f * s - iconSz) * 0.5f,
                flameRect.y() + (flameRect.height() - iconSz) * 0.5f,
                iconSz,
                iconCol
            );
        }

        // Smelting Progress Flow Arrow
        ContainerChromePainter.paintFlowArrow(
            canvas,
            theme,
            geom.arrowRect(),
            smelting.burnProgress(),
            smelting.burnProgress() >= 0.99f,
            emberColor
        );

        // Result / Status Readout
        Rect info = geom.infoReadoutRect();
        if (!info.isEmpty()) {
            if (smelting.resultReady() && !smelting.resultName().isBlank()) {
                int readyCol = theme.isHighContrast()
                    ? theme.focus()
                    : ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().success());
                String countTag = smelting.resultCount() > 1
                    ? ("×" + smelting.resultCount())
                    : stationStrings.smeltingActiveLabel();
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    countTag,
                    new Rect(info.x(), info.y() + 6f * s, info.width(), 16f * s),
                    FontRole.UI_SEMIBOLD,
                    10.5f * s,
                    readyCol,
                    DrawCommand.TextAlign.LEFT
                );
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    smelting.resultName(),
                    new Rect(info.x(), info.y() + 25f * s, info.width(), 24f * s),
                    FontRole.UI_SEMIBOLD,
                    13.5f * s,
                    theme.ink(),
                    DrawCommand.TextAlign.LEFT
                );
            } else {
                String hint = smelting.lit()
                    ? (stationStrings.smeltingActiveLabel() + "  " + Math.round(smelting.burnProgress() * 100f) + "%")
                    : stationStrings.emptyResultHint();
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    hint,
                    info,
                    FontRole.UI_REGULAR,
                    11.5f * s,
                    smelting.lit() ? theme.ink() : theme.muted(),
                    DrawCommand.TextAlign.LEFT
                );
            }
        }
    }

    private static void paintBrewingModule(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Brewing brewing,
        ContainerStationStrings stationStrings
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        Rect card = layout.workstationCardRect();
        if (card.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int alchemyAccent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.BREWING_STAND);
        int blazeAccent = theme.isHighContrast()
            ? theme.focus()
            : ColorUtil.lerp(theme.hud().vitalFood(), theme.semantics().warning(), 0.35f);

        ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);

        float padX = layout.backpackSlotRects().isEmpty()
            ? 32f * s
            : (layout.backpackSlotRects().get(0).x() - card.x());
        String rightTag = brewing.brewingActive()
            ? (stationStrings.brewingActiveLabel() + "  ·  " + Math.round(brewing.brewProgress() * 100f) + "%")
            : (brewing.fuel() + " / " + brewing.totalFuel());
        ContainerChromePainter.paintModuleMicroHeader(
            canvas,
            ctx,
            new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f, 18f * s),
            IconId.POTION,
            stationStrings.brewingManifoldLabel(),
            rightTag,
            alchemyAccent,
            s
        );

        // Blaze Fuel Rail Bar + Label
        Rect fuelBar = geom.progressPrimaryRect();
        if (!fuelBar.isEmpty()) {
            ContainerChromePainter.drawTextBox(
                canvas,
                ctx,
                stationStrings.blazeFuelLabel() + "  " + brewing.fuel() + "/" + brewing.totalFuel(),
                new Rect(fuelBar.x(), fuelBar.y() - 16f * s, fuelBar.width() + 24f * s, 14f * s),
                FontRole.UI_SEMIBOLD,
                10f * s,
                brewing.fuel() > 0 ? theme.ink() : theme.muted(),
                DrawCommand.TextAlign.LEFT
            );
            int trackBg = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.hud().slotFill(), 0.88f);
            ContainerChromePainter.emitFlat(canvas, fuelBar, r, trackBg);
            float frac = brewing.fuelFraction();
            if (frac > 0.001f) {
                ContainerChromePainter.emitFlat(
                    canvas,
                    new Rect(fuelBar.x(), fuelBar.y(), Math.max(2f, fuelBar.width() * frac), fuelBar.height()),
                    r,
                    blazeAccent
                );
            }
        }

        // Architectural Manifold Conduits connecting Ingredient (3) to Bottles (0, 1, 2)
        if (geom.stationSlotRects().size() >= 4) {
            Rect bLeft = geom.stationSlot(0);
            Rect bMid = geom.stationSlot(1);
            Rect bRight = geom.stationSlot(2);
            Rect ing = geom.stationSlot(3);
            int pipeColor = brewing.brewingActive()
                ? ColorUtil.withAlpha(alchemyAccent, theme.isHighContrast() ? 1.0f : 0.72f)
                : ContainerChromePainter.dividerColor(theme);
            float stemX = Math.round(ing.x() + ing.width() * 0.5f);
            float stemTop = ing.bottom() + 2f;
            float branchY = Math.round((ing.bottom() + bLeft.y()) * 0.52f);
            float leftX = Math.round(bLeft.x() + bLeft.width() * 0.5f);
            float rightX = Math.round(bRight.x() + bRight.width() * 0.5f);

            ContainerChromePainter.emitFlat(canvas, new Rect(stemX - 1f, stemTop, 2f, Math.max(2f, bMid.y() - stemTop - 2f)), r, pipeColor);
            ContainerChromePainter.emitFlat(canvas, new Rect(leftX, branchY, Math.max(2f, rightX - leftX), 2f), r, pipeColor);
            ContainerChromePainter.emitFlat(canvas, new Rect(leftX - 1f, branchY, 2f, Math.max(2f, bLeft.y() - branchY - 2f)), r, pipeColor);
            ContainerChromePainter.emitFlat(canvas, new Rect(rightX - 1f, branchY, 2f, Math.max(2f, bRight.y() - branchY - 2f)), r, pipeColor);
        }

        // Vertical Brewing Progress Gauge (fills top-down as distillation completes)
        Rect brewProg = geom.progressSecondaryRect();
        if (!brewProg.isEmpty()) {
            int trackBg = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.hud().slotFill(), 0.85f);
            ContainerChromePainter.emitFlat(canvas, brewProg, r, trackBg);
            float p = brewing.brewProgress();
            if (p > 0.001f) {
                float fillH = Math.max(2f, brewProg.height() * p);
                ContainerChromePainter.emitFlat(
                    canvas,
                    new Rect(brewProg.x(), brewProg.y(), brewProg.width(), fillH),
                    r,
                    alchemyAccent
                );
            }
        }

        // Stepped Alchemical Bubble Column on left of stem
        Rect bubbleBox = geom.primaryWidgetRect();
        if (!bubbleBox.isEmpty()) {
            int activeSteps = brewing.brewingActive()
                ? (1 + (int) Math.floor(brewing.brewProgress() * 5f))
                : 0;
            float stepH = Math.max(3f, (bubbleBox.height() - 12f * s) / 5f);
            for (int i = 0; i < 5; i++) {
                float by = bubbleBox.bottom() - (i + 1) * stepH - i * 2.5f * s;
                float bw = bubbleBox.width() * (0.45f + (i % 2) * 0.35f);
                boolean lit = i < activeSteps;
                int col = lit
                    ? alchemyAccent
                    : ColorUtil.withAlpha(theme.muted(), 0.24f);
                ContainerChromePainter.emitFlat(canvas, new Rect(bubbleBox.x() + (bubbleBox.width() - bw) * 0.5f, by, bw, stepH), r, col);
            }
        }

        // Status readout below blaze fuel rail
        Rect info = geom.infoReadoutRect();
        if (!info.isEmpty()) {
            int fg = brewing.brewingActive()
                ? ContainerChromePainter.resolveSemanticTextColor(theme, alchemyAccent)
                : (brewing.fuel() == 0
                    ? ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().warning())
                    : theme.muted());
            ContainerChromePainter.drawTextBox(
                canvas,
                ctx,
                brewing.statusLabel(),
                info,
                FontRole.UI_SEMIBOLD,
                11f * s,
                fg,
                DrawCommand.TextAlign.LEFT
            );
        }
    }

    private static void paintAnvilModule(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Anvil anvil,
        ContainerStationStrings stationStrings,
        boolean inputFocused,
        boolean reducedMotion
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        Rect card = layout.workstationCardRect();
        if (card.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        int accent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.ANVIL);
        float padX = layout.backpackSlotRects().isEmpty()
            ? 32f * s
            : (layout.backpackSlotRects().get(0).x() - card.x());

        ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
        ContainerChromePainter.paintModuleMicroHeader(
            canvas,
            ctx,
            new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f, 18f * s),
            IconId.WRENCH,
            stationStrings.anvilSectionLabel(),
            anvil.costText(),
            accent,
            s
        );

        Rect renameRect = geom.primaryWidgetRect();
        boolean renameHovered = renameRect.contains(state.pointerLogicalX(), state.pointerLogicalY());
        ContainerChromePainter.paintArchitecturalInputBox(
            canvas,
            theme,
            renameRect,
            anvil.hasInput(),
            inputFocused,
            renameHovered,
            state.pointerLogicalX(),
            state.pointerLogicalY(),
            !reducedMotion
        );

        Rect plusBox = geom.secondaryWidgetRect();
        if (!plusBox.isEmpty()) {
            float iconSz = 14f * s;
            ContainerChromePainter.drawIcon(
                canvas,
                IconId.ADD,
                plusBox.x() + (plusBox.width() - iconSz) * 0.5f,
                plusBox.y() + (plusBox.height() - iconSz) * 0.5f,
                iconSz,
                theme.muted()
            );
        }

        paintFlowArrowOrError(canvas, theme, geom.arrowRect(), anvil.hasOutput(), anvil.hasError(), accent, s);

        Rect info = geom.infoReadoutRect();
        if (!info.isEmpty()) {
            if (!anvil.costText().isBlank()) {
                int costColor = theme.isHighContrast()
                    ? theme.focus()
                    : (anvil.tooExpensive() || !anvil.affordable()
                        ? ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().critical())
                        : ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().success()));
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    anvil.costText(),
                    new Rect(info.x(), info.y() + 6f * s, info.width(), 20f * s),
                    FontRole.UI_SEMIBOLD,
                    11.5f * s,
                    costColor,
                    DrawCommand.TextAlign.LEFT
                );
                if (!anvil.resultName().isBlank()) {
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        anvil.resultName(),
                        new Rect(info.x(), info.y() + 28f * s, info.width(), 24f * s),
                        FontRole.UI_SEMIBOLD,
                        12.5f * s,
                        theme.ink(),
                        DrawCommand.TextAlign.LEFT
                    );
                }
            } else if (!anvil.resultName().isBlank()) {
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    anvil.resultName(),
                    info,
                    FontRole.UI_SEMIBOLD,
                    12.5f * s,
                    theme.ink(),
                    DrawCommand.TextAlign.LEFT
                );
            }
        }
    }

    private static void paintSmithingModules(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Smithing smithing,
        ContainerStationStrings stationStrings
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        int accent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.SMITHING);

        // Left Wing: 3D Armor Stand Showcase Studio
        Rect left = layout.leftWingRect();
        if (!left.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, left, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(left.x() + 18f * s, left.y() + 11f * s, left.width() - 36f * s, 18f * s),
                IconId.SHIELD,
                stationStrings.smithingPreviewLabel(),
                "",
                accent,
                s
            );
            paintShowcaseAlcove(canvas, theme, geom.previewStageRect(), geom.previewPedestalRect(), accent, s);
        }

        // Right Wing Module 1: Template + Base + Addition -> Result Pedestal
        Rect card = layout.workstationCardRect();
        if (!card.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            float padX = layout.backpackSlotRects().isEmpty()
                ? 32f * s
                : (layout.backpackSlotRects().get(0).x() - card.x());
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f, 18f * s),
                IconId.WRENCH,
                stationStrings.smithingSectionLabel(),
                "",
                accent,
                s
            );

            paintFlowArrowOrError(canvas, theme, geom.arrowRect(), smithing.hasOutput(), smithing.hasError(), accent, s);

            Rect info = geom.infoReadoutRect();
            if (!info.isEmpty() && smithing.hasOutput() && !smithing.resultName().isBlank()) {
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    smithing.resultName(),
                    info,
                    FontRole.UI_SEMIBOLD,
                    13f * s,
                    theme.ink(),
                    DrawCommand.TextAlign.LEFT
                );
            }

            Rect guidance = geom.secondaryWidgetRect();
            if (!guidance.isEmpty()) {
                String msg = smithing.guidanceText().isBlank()
                    ? stationStrings.smithingIdleHint()
                    : smithing.guidanceText();
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    msg,
                    guidance,
                    FontRole.UI_REGULAR,
                    10.5f * s,
                    smithing.hasError()
                        ? ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().critical())
                        : theme.muted(),
                    DrawCommand.TextAlign.LEFT
                );
            }
        }
    }

    private static void paintEnchantingModules(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Enchanting enchanting,
        ContainerStationStrings stationStrings,
        boolean reducedMotion
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int arcaneAccent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.ENCHANTING);
        int revealBase = ContainerChromePainter.resolveRevealLightBase(theme, ContainerKind.ENCHANTING, arcaneAccent, false);
        float px = state.pointerLogicalX();
        float py = state.pointerLogicalY();

        // Left Wing: 3D Floating Enchanting Book Lectern + Target & Lapis Sockets
        Rect left = layout.leftWingRect();
        if (!left.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, left, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(left.x() + 18f * s, left.y() + 11f * s, left.width() - 36f * s, 18f * s),
                IconId.BOOK_OPEN,
                stationStrings.enchantingLecternLabel(),
                String.format(java.util.Locale.ROOT, stationStrings.levelUnitFormat(), enchanting.playerLevel()),
                arcaneAccent,
                s
            );
            paintShowcaseAlcove(canvas, theme, geom.previewStageRect(), geom.previewPedestalRect(), arcaneAccent, s);

            Rect leftInfo = geom.infoReadoutRect();
            if (!leftInfo.isEmpty()) {
                String lapisSummary = stationStrings.lapisUnitLabel() + "  ·  " + enchanting.lapisCount();
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    lapisSummary,
                    new Rect(leftInfo.x(), leftInfo.y(), leftInfo.width(), 18f * s),
                    FontRole.UI_SEMIBOLD,
                    11.5f * s,
                    enchanting.lapisCount() > 0 ? theme.ink() : theme.muted(),
                    DrawCommand.TextAlign.CENTER
                );
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    stationStrings.enchantingEmptyHint(),
                    new Rect(leftInfo.x(), leftInfo.y() + 22f * s, leftInfo.width(), 18f * s),
                    FontRole.UI_REGULAR,
                    10.5f * s,
                    theme.muted(),
                    DrawCommand.TextAlign.CENTER
                );
            }
        }

        // Right Wing Module 1: 3-Tier Enchantment Offer Cards (clean flat surfaces, zero decorative sidebars)
        Rect card = layout.workstationCardRect();
        if (!card.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            float padX = layout.backpackSlotRects().isEmpty()
                ? 32f * s
                : (layout.backpackSlotRects().get(0).x() - card.x());
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f, 18f * s),
                IconId.SPARKLE,
                stationStrings.enchantingOffersLabel(),
                "",
                arcaneAccent,
                s
            );

            String[] romans = {"I", "II", "III"};
            for (int i = 0; i < 3 && i < geom.interactiveRects().size(); i++) {
                Rect row = geom.interactive(i);
                ContainerStationModel.EnchantOffer offer = i < enchanting.offers().size()
                    ? enchanting.offers().get(i)
                    : new ContainerStationModel.EnchantOffer(i, 0, i + 1, "", "", false, false, false);
                int bg;
                int border;
                float borderW = 1.0f;
                if (theme.isHighContrast()) {
                    bg = offer.available() ? theme.surface() : theme.surfaceDisabled();
                    border = (offer.available() && offer.hovered()) ? theme.focus() : theme.edge();
                    borderW = (offer.available() && offer.hovered()) ? 2.0f : 1.5f;
                } else if (!offer.present()) {
                    bg = ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.44f : 0.50f);
                    border = ColorUtil.withAlpha(theme.edge(), 0.28f);
                } else if (offer.available()) {
                    bg = ColorUtil.withAlpha(
                        offer.hovered() ? theme.surfaceHover() : theme.surface(),
                        theme.isLight() ? (offer.hovered() ? 0.90f : 0.78f) : (offer.hovered() ? 0.86f : 0.72f)
                    );
                    border = offer.hovered()
                        ? arcaneAccent
                        : ColorUtil.withAlpha(arcaneAccent, theme.isLight() ? 0.42f : 0.46f);
                    borderW = offer.hovered() ? 1.5f : 1.0f;
                } else {
                    bg = ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.60f : 0.66f);
                    border = ColorUtil.withAlpha(theme.edge(), 0.42f);
                }
                canvas.surface(row, r, bg, bg, borderW, border, BevelStyle.FLAT, 0, 0, 0);
                if (offer.available() && !reducedMotion && !theme.isHighContrast()) {
                    ContainerChromePainter.emitChromeReveal(canvas, theme, row, px, py, revealBase, offer.hovered());
                }

                // Tier roman numeral on left (no nested box-in-box!)
                float tierW = 34f * s;
                int tierCol = offer.available()
                    ? arcaneAccent
                    : ColorUtil.withAlpha(theme.muted(), offer.present() ? 0.70f : 0.36f);
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    romans[i],
                    new Rect(row.x() + 6f * s, row.y(), tierW, row.height()),
                    FontRole.UI_BOLD,
                    15f * s,
                    tierCol,
                    DrawCommand.TextAlign.CENTER
                );

                if (offer.present()) {
                    // Right-aligned Level + Lapis readout
                    float rightColW = 104f * s;
                    Rect costBox = new Rect(row.right() - rightColW - 10f * s, row.y(), rightColW, row.height());
                    int costColor = theme.isHighContrast()
                        ? (offer.available() ? theme.focus() : theme.muted())
                        : (offer.available()
                            ? ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().success())
                            : ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().critical()));
                    String lvlText = String.format(java.util.Locale.ROOT, stationStrings.levelUnitFormat(), offer.cost());
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        lvlText,
                        new Rect(costBox.x(), costBox.y() + 5f * s, costBox.width(), row.height() * 0.46f),
                        FontRole.UI_SEMIBOLD,
                        13f * s,
                        costColor,
                        DrawCommand.TextAlign.RIGHT
                    );
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        offer.lapisRequired() + " " + stationStrings.lapisUnitLabel(),
                        new Rect(costBox.x(), costBox.y() + row.height() * 0.50f, costBox.width(), row.height() * 0.42f),
                        FontRole.UI_REGULAR,
                        10f * s,
                        theme.muted(),
                        DrawCommand.TextAlign.RIGHT
                    );

                    // Center clue title + subtle arcane flavor
                    float midX = row.x() + tierW + 10f * s;
                    float midW = Math.max(40f, costBox.x() - midX - 8f * s);
                    String primaryLine = !offer.clueTitle().isBlank() ? offer.clueTitle() : offer.runeFlavor();
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        primaryLine,
                        new Rect(midX, row.y() + 6f * s, midW, row.height() * 0.46f),
                        FontRole.UI_SEMIBOLD,
                        12.5f * s,
                        offer.available() ? theme.ink() : theme.muted(),
                        DrawCommand.TextAlign.LEFT
                    );
                    if (!offer.clueTitle().isBlank() && !offer.runeFlavor().isBlank()) {
                        ContainerChromePainter.drawTextBox(
                            canvas,
                            ctx,
                            offer.runeFlavor(),
                            new Rect(midX, row.y() + row.height() * 0.52f, midW, row.height() * 0.40f),
                            FontRole.UI_REGULAR,
                            9.5f * s,
                            ColorUtil.withAlpha(theme.muted(), 0.76f),
                            DrawCommand.TextAlign.LEFT
                        );
                    }
                } else {
                    float midX = row.x() + tierW + 10f * s;
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        "—",
                        new Rect(midX, row.y(), Math.max(20f, row.right() - midX - 12f * s), row.height()),
                        FontRole.UI_REGULAR,
                        12f * s,
                        ColorUtil.withAlpha(theme.muted(), 0.45f),
                        DrawCommand.TextAlign.LEFT
                    );
                }
            }
        }
    }

    private static void paintGrindstoneModule(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Grindstone grindstone,
        ContainerStationStrings stationStrings
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        Rect card = layout.workstationCardRect();
        if (card.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int accent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.GRINDSTONE);
        float padX = layout.backpackSlotRects().isEmpty()
            ? 32f * s
            : (layout.backpackSlotRects().get(0).x() - card.x());

        ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
        ContainerChromePainter.paintModuleMicroHeader(
            canvas,
            ctx,
            new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f, 18f * s),
            IconId.WRENCH,
            stationStrings.grindstoneSectionLabel(),
            "",
            accent,
            s
        );

        // Clean bracket conduit merging upper and lower input slots into the flow arrow
        if (geom.stationSlotRects().size() >= 2 && !geom.arrowRect().isEmpty()) {
            Rect s0 = geom.stationSlot(0);
            Rect s1 = geom.stationSlot(1);
            int conduit = ContainerChromePainter.dividerColor(theme);
            float joinX = Math.round(s0.right() + 14f * s);
            float y0 = Math.round(s0.y() + s0.height() * 0.5f);
            float y1 = Math.round(s1.y() + s1.height() * 0.5f);
            ContainerChromePainter.emitFlat(canvas, new Rect(s0.right() + 2f, y0, Math.max(2f, joinX - s0.right() - 2f), 1.5f), r, conduit);
            ContainerChromePainter.emitFlat(canvas, new Rect(s1.right() + 2f, y1, Math.max(2f, joinX - s1.right() - 2f), 1.5f), r, conduit);
            ContainerChromePainter.emitFlat(canvas, new Rect(joinX, y0, 1.5f, Math.max(2f, y1 - y0 + 1.5f)), r, conduit);
        }

        paintFlowArrowOrError(canvas, theme, geom.arrowRect(), grindstone.hasOutput(), grindstone.hasError(), accent, s);

        Rect info = geom.infoReadoutRect();
        if (!info.isEmpty()) {
            String txt = grindstone.hasOutput() && !grindstone.resultName().isBlank()
                ? grindstone.resultName()
                : (grindstone.statusHint().isBlank() ? stationStrings.grindstoneIdleHint() : grindstone.statusHint());
            ContainerChromePainter.drawTextBox(
                canvas,
                ctx,
                txt,
                info,
                grindstone.hasOutput() ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR,
                grindstone.hasOutput() ? 13f * s : 11f * s,
                grindstone.hasOutput() ? theme.ink() : theme.muted(),
                DrawCommand.TextAlign.LEFT
            );
        }
    }

    static void paintShowcaseAlcove(
        SceneCanvas canvas,
        UiTheme theme,
        Rect stage,
        Rect pedestal,
        int accent,
        float scale
    ) {
        if (!stage.isEmpty()) {
            if (!theme.isHighContrast()) {
                int stageTop = theme.isLight()
                    ? ColorUtil.withAlpha(ColorUtil.lerp(theme.bevelHighlight(), accent, 0.14f), 0.24f)
                    : ColorUtil.withAlpha(ColorUtil.lerp(theme.bevelHighlight(), accent, 0.36f), 0.075f);
                int stageBot = theme.isLight()
                    ? ColorUtil.withAlpha(theme.ink(), 0.06f)
                    : ColorUtil.withAlpha(theme.hud().textShadow(), 0.22f);
                canvas.surface(stage, theme.cornerRadius(), stageTop, stageBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
            ContainerChromePainter.paintCornerDraftingBrackets(
                canvas,
                theme,
                stage,
                10f * scale,
                1.25f,
                theme.isHighContrast() ? 0 : ColorUtil.withAlpha(accent, theme.isLight() ? 0.56f : 0.50f)
            );
        }
        if (!pedestal.isEmpty()) {
            ContainerChromePainter.paintStudioPedestal(canvas, theme, pedestal);
        }
    }

    static void paintFlowArrowOrError(
        SceneCanvas canvas,
        UiTheme theme,
        Rect arrowRect,
        boolean lit,
        boolean error,
        int accent,
        float scale
    ) {
        if (arrowRect.isEmpty()) {
            return;
        }
        ContainerChromePainter.paintFlowArrow(
            canvas,
            theme,
            arrowRect,
            lit ? 1f : 0f,
            lit && !error,
            accent
        );
        if (error) {
            int crit = theme.isHighContrast() ? theme.focus() : theme.semantics().critical();
            float iconSz = Math.min(arrowRect.height() + 4f * scale, 22f * scale);
            ContainerChromePainter.drawIcon(
                canvas,
                IconId.DISMISS_CIRCLE,
                arrowRect.x() + (arrowRect.width() - iconSz) * 0.5f,
                arrowRect.y() + (arrowRect.height() - iconSz) * 0.5f,
                iconSz,
                crit
            );
        }
    }

    private static void paintStonecutterModules(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Stonecutter sc,
        ContainerStationStrings stationStrings,
        boolean reducedMotion
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        int accent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.STONECUTTER);
        int revealBase = ContainerChromePainter.resolveRevealLightBase(theme, ContainerKind.STONECUTTER, accent, false);
        float px = state.pointerLogicalX();
        float py = state.pointerLogicalY();

        // Left Wing: Scrollable 4x5 Recipe Atelier
        Rect left = layout.leftWingRect();
        if (!left.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, left, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            String countTag = sc.totalRecipes() > 0 ? String.valueOf(sc.totalRecipes()) : "0";
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(left.x() + 16f * s, left.y() + 11f * s, left.width() - 32f * s, 18f * s),
                IconId.GRID,
                stationStrings.stonecutterRecipesLabel(),
                countTag,
                accent,
                s
            );

            for (int i = 0; i < geom.interactiveRects().size(); i++) {
                int recipeIdx = sc.startIndex() + i;
                Rect tile = geom.interactive(i);
                if (recipeIdx >= sc.totalRecipes()) {
                    if (sc.totalRecipes() == 0 && i == 0) {
                        continue;
                    }
                    ContainerChromePainter.paintCarvedSlotCavity(canvas, theme, tile, true, false);
                    continue;
                }
                boolean selected = recipeIdx == sc.selectedIndex();
                boolean hovered = i == sc.hoveredTileIndex();
                paintSelectableTile(canvas, theme, tile, selected, hovered, accent, revealBase, px, py, !reducedMotion);
            }
            if (sc.totalRecipes() == 0) {
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    stationStrings.stonecutterEmptyHint(),
                    new Rect(left.x() + 18f * s, left.y() + left.height() * 0.45f, left.width() - 36f * s, 24f * s),
                    FontRole.UI_REGULAR,
                    12f * s,
                    theme.muted(),
                    DrawCommand.TextAlign.CENTER
                );
            }
            paintScrollbar(canvas, theme, geom.scrollbarTrackRect(), geom.scrollbarThumbRect(), sc.canScroll(), accent);
        }

        // Right Wing Module 1: Input -> Arrow -> Output Pedestal
        Rect card = layout.workstationCardRect();
        if (!card.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            float padX = layout.backpackSlotRects().isEmpty()
                ? 32f * s
                : (layout.backpackSlotRects().get(0).x() - card.x());
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f, 18f * s),
                IconId.TOOLBOX,
                stationStrings.stonecutterStationLabel(),
                "",
                accent,
                s
            );
            ContainerChromePainter.paintFlowArrow(canvas, theme, geom.arrowRect(), sc.hasOutput() ? 1f : 0f, sc.hasOutput(), accent);
            Rect info = geom.infoReadoutRect();
            if (!info.isEmpty()) {
                String txt = sc.hasOutput() && !sc.resultName().isBlank()
                    ? sc.resultName()
                    : stationStrings.stonecutterEmptyHint();
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    txt,
                    info,
                    sc.hasOutput() ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR,
                    sc.hasOutput() ? 13f * s : 11f * s,
                    sc.hasOutput() ? theme.ink() : theme.muted(),
                    DrawCommand.TextAlign.LEFT
                );
            }
        }
    }

    private static void paintLoomModules(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Loom loom,
        ContainerStationStrings stationStrings,
        boolean reducedMotion
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        int accent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.LOOM);
        int revealBase = ContainerChromePainter.resolveRevealLightBase(theme, ContainerKind.LOOM, accent, false);
        float px = state.pointerLogicalX();
        float py = state.pointerLogicalY();

        // Left Wing: Banner Showcase + Scrollable 4x3 Pattern Grid
        Rect left = layout.leftWingRect();
        if (!left.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, left, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(left.x() + 16f * s, left.y() + 11f * s, left.width() - 32f * s, 18f * s),
                IconId.LAYOUT,
                stationStrings.loomPreviewLabel(),
                loom.hasMaxPatterns() ? "MAX" : "",
                accent,
                s
            );
            paintShowcaseAlcove(canvas, theme, geom.previewStageRect(), geom.previewPedestalRect(), accent, s);

            if (loom.hasMaxPatterns() && !geom.previewStageRect().isEmpty()) {
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    stationStrings.loomMaxPatternsWarning(),
                    geom.previewStageRect(),
                    FontRole.UI_SEMIBOLD,
                    11.5f * s,
                    ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().warning()),
                    DrawCommand.TextAlign.CENTER
                );
            }

            float patHeaderY = geom.previewStageRect().bottom() + 10f * s;
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(left.x() + 16f * s, patHeaderY, left.width() - 32f * s, 18f * s),
                IconId.GRID,
                stationStrings.loomPatternsLabel(),
                loom.displayPatterns() ? String.valueOf(loom.totalPatterns()) : "0",
                accent,
                s
            );

            if (loom.displayPatterns()) {
                int baseIndex = loom.startRow() * 4;
                for (int i = 0; i < geom.interactiveRects().size(); i++) {
                    int patIdx = baseIndex + i;
                    Rect tile = geom.interactive(i);
                    if (patIdx >= loom.totalPatterns()) {
                        ContainerChromePainter.paintCarvedSlotCavity(canvas, theme, tile, true, false);
                        continue;
                    }
                    boolean selected = patIdx == loom.selectedPatternIndex();
                    boolean hovered = i == loom.hoveredTileIndex();
                    paintSelectableTile(canvas, theme, tile, selected, hovered, accent, revealBase, px, py, !reducedMotion);
                }
            } else {
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    stationStrings.loomEmptyHint(),
                    new Rect(left.x() + 16f * s, patHeaderY + 56f * s, left.width() - 32f * s, 24f * s),
                    FontRole.UI_REGULAR,
                    11.5f * s,
                    theme.muted(),
                    DrawCommand.TextAlign.CENTER
                );
            }
            paintScrollbar(canvas, theme, geom.scrollbarTrackRect(), geom.scrollbarThumbRect(), loom.canScroll(), accent);
        }

        // Right Wing Module 1: Banner + Dye + Pattern -> Result
        Rect card = layout.workstationCardRect();
        if (!card.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            float padX = layout.backpackSlotRects().isEmpty()
                ? 32f * s
                : (layout.backpackSlotRects().get(0).x() - card.x());
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f, 18f * s),
                IconId.EDIT,
                stationStrings.loomStationLabel(),
                "",
                accent,
                s
            );
            paintFlowArrowOrError(canvas, theme, geom.arrowRect(), loom.hasOutput(), loom.hasMaxPatterns(), accent, s);
            Rect info = geom.infoReadoutRect();
            if (!info.isEmpty() && !loom.statusHint().isBlank()) {
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    loom.statusHint(),
                    info,
                    loom.hasOutput() ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR,
                    11.5f * s,
                    loom.hasOutput() ? theme.ink() : theme.muted(),
                    DrawCommand.TextAlign.LEFT
                );
            }
        }
    }

    private static void paintCartographyModules(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Cartography carto,
        ContainerStationStrings stationStrings
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int accent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.CARTOGRAPHY);

        // Left Wing: Cartographic Map Table
        Rect left = layout.leftWingRect();
        if (!left.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, left, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(left.x() + 18f * s, left.y() + 11f * s, left.width() - 36f * s, 18f * s),
                IconId.COMPASS,
                stationStrings.cartographyPreviewLabel(),
                carto.scaleBadge(),
                accent,
                s
            );

            Rect mapStage = geom.previewStageRect();
            if (!mapStage.isEmpty()) {
                ContainerChromePainter.paintCarvedSlotCavity(canvas, theme, mapStage, false, false);
                ContainerChromePainter.paintCornerDraftingBrackets(canvas, theme, mapStage, 10f * s, 1.25f);
                if (!carto.hasMap()) {
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        stationStrings.cartographyEmptyHint(),
                        mapStage,
                        FontRole.UI_REGULAR,
                        11.5f * s,
                        theme.muted(),
                        DrawCommand.TextAlign.CENTER
                    );
                }
            }

            Rect modeStrip = geom.secondaryWidgetRect();
            if (!modeStrip.isEmpty()) {
                int stripBg = theme.isHighContrast()
                    ? theme.hud().slotFill()
                    : ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.68f : 0.72f);
                canvas.surface(modeStrip, r, stripBg, stripBg, 1.0f, ContainerChromePainter.dividerColor(theme), BevelStyle.FLAT, 0, 0, 0);
                IconId modeIcon = switch (carto.mode()) {
                    case LOCK, LOCKED_ERROR -> IconId.LOCK;
                    case COPY -> IconId.COPY;
                    case ZOOM -> IconId.GLOBE;
                    default -> IconId.COMPASS;
                };
                int modeCol = carto.mode() == ContainerStationModel.Cartography.MapMode.LOCKED_ERROR
                    ? ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().critical())
                    : accent;
                float iconSz = 14f * s;
                ContainerChromePainter.drawIcon(
                    canvas,
                    modeIcon,
                    modeStrip.x() + 12f * s,
                    modeStrip.y() + (modeStrip.height() - iconSz) * 0.5f,
                    iconSz,
                    modeCol
                );
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    carto.actionLabel().isBlank() ? stationStrings.cartographyModeView() : carto.actionLabel(),
                    new Rect(modeStrip.x() + 34f * s, modeStrip.y(), modeStrip.width() - 44f * s, modeStrip.height()),
                    FontRole.UI_SEMIBOLD,
                    11.5f * s,
                    carto.mode() == ContainerStationModel.Cartography.MapMode.LOCKED_ERROR ? modeCol : theme.ink(),
                    DrawCommand.TextAlign.LEFT
                );
            }
        }

        // Right Wing Module 1: Map + Extra -> Arrow -> Result
        Rect card = layout.workstationCardRect();
        if (!card.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            float padX = layout.backpackSlotRects().isEmpty()
                ? 32f * s
                : (layout.backpackSlotRects().get(0).x() - card.x());
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f, 18f * s),
                IconId.COMPASS,
                stationStrings.cartographyStationLabel(),
                carto.scaleBadge(),
                accent,
                s
            );
            boolean lockedErr = carto.mode() == ContainerStationModel.Cartography.MapMode.LOCKED_ERROR;
            paintFlowArrowOrError(canvas, theme, geom.arrowRect(), carto.hasOutput(), lockedErr, accent, s);

            Rect info = geom.infoReadoutRect();
            if (!info.isEmpty()) {
                String txt = carto.hasOutput() && !carto.resultName().isBlank()
                    ? carto.resultName()
                    : carto.actionLabel();
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    txt,
                    info,
                    carto.hasOutput() ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR,
                    12f * s,
                    carto.hasOutput() ? theme.ink() : theme.muted(),
                    DrawCommand.TextAlign.LEFT
                );
            }
        }
    }

    private static void paintBeaconModule(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Beacon beacon,
        ContainerStationStrings stationStrings,
        boolean reducedMotion
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        Rect card = layout.workstationCardRect();
        if (card.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int accent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.BEACON);
        int revealBase = ContainerChromePainter.resolveRevealLightBase(theme, ContainerKind.BEACON, accent, false);
        float px = state.pointerLogicalX();
        float py = state.pointerLogicalY();
        float padX = layout.backpackSlotRects().isEmpty()
            ? 30f * s
            : (layout.backpackSlotRects().get(0).x() - card.x());

        ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
        String tierText = String.format(java.util.Locale.ROOT, stationStrings.beaconTierFormat(), beacon.pyramidTier());
        ContainerChromePainter.paintModuleMicroHeader(
            canvas,
            ctx,
            new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f - 66f * s, 18f * s),
            IconId.SPARKLE,
            state.title().isBlank() ? "Beacon" : state.title(),
            tierText,
            accent,
            s
        );

        // 4-step architectural Pyramid Tier bar in top right
        float stepW = 11f * s;
        float stepGap = 4f * s;
        float stepBaseX = card.right() - padX - (stepW * 4f + stepGap * 3f);
        for (int t = 0; t < 4; t++) {
            float h = (6f + t * 2.5f) * s;
            boolean lit = (t + 1) <= beacon.pyramidTier();
            int col = lit
                ? accent
                : ColorUtil.withAlpha(theme.muted(), 0.28f);
            ContainerChromePainter.emitFlat(
                canvas,
                new Rect(stepBaseX + t * (stepW + stepGap), card.y() + 24f * s - h, stepW, h),
                r,
                col
            );
        }

        // Primary & Secondary column subheaders + vertical divider
        Rect priHead = geom.primaryWidgetRect();
        Rect secHead = geom.secondaryWidgetRect();
        ContainerChromePainter.drawTextBox(
            canvas,
            ctx,
            stationStrings.beaconPrimaryLabel(),
            priHead,
            FontRole.UI_SEMIBOLD,
            11f * s,
            theme.muted(),
            DrawCommand.TextAlign.CENTER
        );
        ContainerChromePainter.drawTextBox(
            canvas,
            ctx,
            stationStrings.beaconSecondaryLabel(),
            secHead,
            FontRole.UI_SEMIBOLD,
            11f * s,
            theme.muted(),
            DrawCommand.TextAlign.CENTER
        );
        if (!priHead.isEmpty() && !secHead.isEmpty()) {
            float divX = Math.round((priHead.right() + secHead.x()) * 0.5f);
            ContainerChromePainter.emitFlat(
                canvas,
                new Rect(divX, priHead.y(), 1f, Math.max(0f, card.bottom() - 14f * s - priHead.y())),
                r,
                ContainerChromePainter.dividerColor(theme)
            );
        }

        // Primary Effect Matrix (5 buttons, direct single-surface, NO nested recessed box)
        for (int i = 0; i < geom.interactiveRects().size() && i < beacon.primaryButtons().size(); i++) {
            ContainerStationModel.BeaconEffectButton btn = beacon.primaryButtons().get(i);
            paintBeaconEffectTile(canvas, theme, geom.interactive(i), btn, accent, revealBase, px, py, !reducedMotion);
        }
        // Secondary Effect Matrix (2 buttons)
        for (int i = 0; i < geom.secondaryInteractiveRects().size() && i < beacon.secondaryButtons().size(); i++) {
            ContainerStationModel.BeaconEffectButton btn = beacon.secondaryButtons().get(i);
            paintBeaconEffectTile(canvas, theme, geom.secondaryInteractive(i), btn, accent, revealBase, px, py, !reducedMotion);
        }

        // Confirm & Cancel Buttons beside the Tribute Payment Slot
        paintBeaconActionButton(
            canvas,
            ctx,
            geom.confirmButtonRect(),
            IconId.CHECK,
            stationStrings.beaconConfirmLabel(),
            beacon.canConfirm(),
            beacon.confirmHovered(),
            true,
            accent,
            revealBase,
            px,
            py,
            !reducedMotion,
            s
        );
        paintBeaconActionButton(
            canvas,
            ctx,
            geom.cancelButtonRect(),
            IconId.CLOSE,
            stationStrings.beaconCancelLabel(),
            true,
            beacon.cancelHovered(),
            false,
            accent,
            revealBase,
            px,
            py,
            !reducedMotion,
            s
        );
    }

    private static void paintBeaconEffectTile(
        SceneCanvas canvas,
        UiTheme theme,
        Rect rect,
        ContainerStationModel.BeaconEffectButton btn,
        int accent,
        int revealBase,
        float px,
        float py,
        boolean allowReveal
    ) {
        if (rect.isEmpty()) {
            return;
        }
        float r = theme.cornerRadius();
        int bg;
        int border;
        float borderW = 1.0f;
        if (!btn.unlocked()) {
            bg = ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.36f : 0.42f);
            border = ColorUtil.withAlpha(theme.edge(), 0.26f);
        } else if (theme.isHighContrast()) {
            bg = btn.selected() ? ColorUtil.withAlpha(theme.focus(), 0.25f) : theme.surface();
            border = (btn.selected() || btn.hovered()) ? theme.focus() : theme.edge();
            borderW = (btn.selected() || btn.hovered()) ? 2.0f : 1.5f;
        } else if (btn.selected()) {
            bg = ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), accent, 0.20f), theme.isLight() ? 0.90f : 0.86f);
            border = accent;
            borderW = 1.5f;
        } else {
            bg = ColorUtil.withAlpha(
                btn.hovered() ? theme.surfaceHover() : theme.surface(),
                theme.isLight() ? (btn.hovered() ? 0.90f : 0.72f) : (btn.hovered() ? 0.84f : 0.66f)
            );
            border = ColorUtil.withAlpha(theme.edge(), btn.hovered() ? 0.80f : 0.46f);
        }
        canvas.surface(rect, r, bg, bg, borderW, border, BevelStyle.FLAT, 0, 0, 0);
        if (btn.selected()) {
            ContainerChromePainter.emitFlat(
                canvas,
                new Rect(rect.x(), rect.y(), rect.width(), 2.5f),
                r,
                theme.isHighContrast() ? theme.focus() : accent
            );
        }
        if (btn.unlocked() && allowReveal && !theme.isHighContrast()) {
            ContainerChromePainter.emitChromeReveal(canvas, theme, rect, px, py, revealBase, btn.hovered());
        }
    }

    private static void paintBeaconActionButton(
        SceneCanvas canvas,
        UiContext ctx,
        Rect rect,
        IconId icon,
        String label,
        boolean enabled,
        boolean hovered,
        boolean primary,
        int accent,
        int revealBase,
        float px,
        float py,
        boolean allowReveal,
        float scale
    ) {
        if (rect.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float r = theme.cornerRadius();
        int bg;
        int border;
        int fg;
        if (!enabled) {
            bg = ColorUtil.withAlpha(theme.hud().slotFill(), 0.44f);
            border = ColorUtil.withAlpha(theme.edge(), 0.30f);
            fg = ColorUtil.withAlpha(theme.muted(), 0.45f);
        } else if (theme.isHighContrast()) {
            bg = (primary && hovered) ? theme.focus() : theme.surface();
            border = hovered ? theme.focus() : theme.edge();
            fg = (primary && hovered) ? theme.surface() : theme.ink();
        } else if (primary) {
            bg = ColorUtil.withAlpha(
                ColorUtil.lerp(theme.surface(), accent, hovered ? 0.24f : 0.16f),
                theme.isLight() ? 0.90f : 0.86f
            );
            border = ColorUtil.withAlpha(accent, hovered ? 0.92f : 0.68f);
            fg = theme.ink();
        } else {
            bg = ColorUtil.withAlpha(
                hovered ? theme.surfaceHover() : theme.surface(),
                theme.isLight() ? 0.86f : 0.78f
            );
            border = ColorUtil.withAlpha(theme.edge(), hovered ? 0.84f : 0.52f);
            fg = hovered ? theme.ink() : theme.muted();
        }
        canvas.surface(rect, r, bg, bg, theme.isHighContrast() ? 2.0f : 1.0f, border, BevelStyle.FLAT, 0, 0, 0);
        if (enabled && allowReveal && !theme.isHighContrast()) {
            ContainerChromePainter.emitChromeReveal(canvas, theme, rect, px, py, revealBase, hovered);
        }
        float iconSz = 12.5f * scale;
        float fontSz = 10.5f * scale;
        float textW = ctx.textMeasurer().measureWidth(label, FontRole.UI_SEMIBOLD, fontSz);
        float startX = rect.x() + Math.max(5f * scale, (rect.width() - (iconSz + 4f * scale + textW)) * 0.5f);
        ContainerChromePainter.drawIcon(canvas, icon, startX, rect.y() + (rect.height() - iconSz) * 0.5f, iconSz, primary && enabled ? accent : fg);
        ContainerChromePainter.drawTextBox(
            canvas,
            ctx,
            label,
            new Rect(startX + iconSz + 4f * scale, rect.y(), Math.max(12f, rect.right() - (startX + iconSz + 4f * scale) - 2f), rect.height()),
            FontRole.UI_SEMIBOLD,
            fontSz,
            fg,
            DrawCommand.TextAlign.LEFT
        );
    }

    static void paintSelectableTile(
        SceneCanvas canvas,
        UiTheme theme,
        Rect tile,
        boolean selected,
        boolean hovered,
        int accent,
        int revealBase,
        float px,
        float py,
        boolean allowReveal
    ) {
        if (tile.isEmpty()) {
            return;
        }
        float r = theme.cornerRadius();
        int bg;
        int border;
        float borderW = 1.0f;
        if (theme.isHighContrast()) {
            bg = selected ? ColorUtil.withAlpha(theme.focus(), 0.22f) : theme.hud().slotFill();
            border = (selected || hovered) ? theme.focus() : theme.edge();
            borderW = (selected || hovered) ? 2.0f : 1.5f;
        } else if (selected) {
            bg = ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), accent, 0.18f), theme.isLight() ? 0.90f : 0.86f);
            border = accent;
            borderW = 1.5f;
        } else {
            bg = ColorUtil.withAlpha(
                hovered ? theme.surfaceHover() : theme.hud().slotFill(),
                theme.isLight() ? (hovered ? 0.88f : 0.68f) : (hovered ? 0.84f : 0.68f)
            );
            border = ColorUtil.withAlpha(theme.edge(), hovered ? 0.78f : 0.42f);
        }
        canvas.surface(tile, r, bg, bg, borderW, border, BevelStyle.FLAT, 0, 0, 0);
        if (selected) {
            ContainerChromePainter.emitFlat(
                canvas,
                new Rect(tile.x(), tile.y(), tile.width(), 2.5f),
                r,
                theme.isHighContrast() ? theme.focus() : accent
            );
        }
        if (allowReveal && !theme.isHighContrast()) {
            ContainerChromePainter.emitSlotReveal(canvas, theme, tile, px, py, revealBase, hovered);
        }
    }

    static void paintScrollbar(
        SceneCanvas canvas,
        UiTheme theme,
        Rect track,
        Rect thumb,
        boolean canScroll,
        int accent
    ) {
        if (track.isEmpty()) {
            return;
        }
        float r = theme.cornerRadius();
        int trackBg = theme.isHighContrast()
            ? theme.hud().slotFill()
            : ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.62f : 0.72f);
        ContainerChromePainter.emitFlat(canvas, track, r, trackBg);
        if (!thumb.isEmpty()) {
            int thumbCol = !canScroll
                ? ColorUtil.withAlpha(theme.muted(), 0.25f)
                : (theme.isHighContrast()
                    ? theme.focus()
                    : ColorUtil.withAlpha(accent, theme.isLight() ? 0.78f : 0.82f));
            ContainerChromePainter.emitFlat(canvas, thumb, r, thumbCol);
        }
    }

    private static void paintStorageModule(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Storage storage
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        Rect card = layout.workstationCardRect();
        if (card.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        int accent = ContainerChromePainter.resolveStationAccent(theme, state.kind());

        ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);

        float padX = layout.backpackSlotRects().isEmpty()
            ? 30f * s
            : (layout.backpackSlotRects().get(0).x() - card.x());
        String rightMeta = storage.badgeText().isBlank()
            ? (storage.usedSlots() + " / " + Math.max(1, storage.totalSlots()))
            : storage.badgeText();
        float headerRightReserve = geom.capacityBarRect().isEmpty() ? 0f : (84f * s);
        ContainerChromePainter.paintModuleMicroHeader(
            canvas,
            ctx,
            new Rect(card.x() + padX, card.y() + 9f * s, card.width() - padX * 2f - headerRightReserve, 18f * s),
            storage.sectionIcon(),
            storage.sectionTitle(),
            rightMeta,
            accent,
            s
        );
        ContainerChromePainter.paintCapacityGauge(
            canvas,
            theme,
            geom.capacityBarRect(),
            storage.usedSlots(),
            Math.max(1, storage.totalSlots())
        );

        Rect mat = geom.primaryWidgetRect();
        if (!mat.isEmpty()) {
            ContainerChromePainter.paintCornerDraftingBrackets(canvas, theme, mat, 8f * s, 1.25f);
            if (state.kind() == ContainerKind.HOPPER && geom.stationSlotRects().size() == 5) {
                int chevronColor = theme.isHighContrast()
                    ? theme.edge()
                    : ColorUtil.withAlpha(theme.muted(), 0.55f);
                for (int i = 0; i < 4; i++) {
                    Rect leftSlot = geom.stationSlotRects().get(i);
                    Rect rightSlot = geom.stationSlotRects().get(i + 1);
                    float gapX = leftSlot.right();
                    float gapW = Math.max(0f, rightSlot.x() - gapX);
                    float iconSz = Math.min(gapW, 9f * s);
                    if (iconSz >= 5f) {
                        ContainerChromePainter.drawIcon(
                            canvas,
                            IconId.CHEVRON_RIGHT,
                            gapX + (gapW - iconSz) * 0.5f,
                            leftSlot.y() + (leftSlot.height() - iconSz) * 0.5f,
                            iconSz,
                            chevronColor
                        );
                    }
                }
            }
        }
    }

    private static void paintCrafterModule(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Crafter crafter,
        ContainerStationStrings stationStrings
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        Rect card = layout.workstationCardRect();
        if (card.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int accent = crafter.powered()
            ? (theme.isHighContrast() ? theme.focus() : theme.semantics().critical())
            : ContainerChromePainter.resolveStationAccent(theme, ContainerKind.CRAFTER);

        ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);

        float matLeftX = geom.primaryWidgetRect().isEmpty()
            ? 28f * s
            : (geom.primaryWidgetRect().x() - card.x());
        String rightMeta = crafter.lockedCount() > 0
            ? crafter.lockSummaryLabel()
            : "3×3";
        ContainerChromePainter.paintModuleMicroHeader(
            canvas,
            ctx,
            new Rect(card.x() + matLeftX, card.y() + 9f * s, card.width() - matLeftX * 2f, 18f * s),
            IconId.WRENCH,
            stationStrings.crafterMatrixLabel(),
            rightMeta,
            accent,
            s
        );

        ContainerChromePainter.paintDraftingMat(canvas, ctx, geom.primaryWidgetRect(), true, accent, s);
        ContainerChromePainter.paintFlowArrow(
            canvas,
            theme,
            geom.arrowRect(),
            crafter.powered() ? 1f : (crafter.resultReady() ? 0.5f : 0f),
            crafter.powered() || crafter.resultReady(),
            accent
        );

        Rect powerRect = geom.secondaryWidgetRect();
        if (!powerRect.isEmpty()) {
            int chipBg;
            int chipBorder;
            int chipFg;
            if (theme.isHighContrast()) {
                chipBg = crafter.powered() ? theme.focus() : theme.surface();
                chipBorder = crafter.powered() ? theme.focus() : theme.edge();
                chipFg = crafter.powered() ? theme.surface() : theme.ink();
            } else if (crafter.powered()) {
                chipBg = ColorUtil.withAlpha(theme.semantics().critical(), theme.isLight() ? 0.14f : 0.22f);
                chipBorder = ColorUtil.withAlpha(theme.semantics().critical(), 0.72f);
                chipFg = ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().critical());
            } else {
                chipBg = ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.66f : 0.72f);
                chipBorder = ContainerChromePainter.dividerColor(theme);
                chipFg = theme.muted();
            }
            canvas.surface(powerRect, r, chipBg, chipBg, 1.0f, chipBorder, BevelStyle.FLAT, 0, 0, 0);
            float iconSz = 11f * s;
            float fontSz = 10f * s;
            String lbl = crafter.powerLabel().isBlank()
                ? (crafter.powered() ? stationStrings.redstonePoweredLabel() : stationStrings.redstoneIdleLabel())
                : crafter.powerLabel();
            float textW = ctx.textMeasurer().measureWidth(lbl, FontRole.UI_SEMIBOLD, fontSz);
            float startX = powerRect.x() + Math.max(4f * s, (powerRect.width() - (iconSz + 4f * s + textW)) * 0.5f);
            ContainerChromePainter.drawIcon(
                canvas,
                IconId.FLASH,
                startX,
                powerRect.y() + (powerRect.height() - iconSz) * 0.5f,
                iconSz,
                chipFg
            );
            ContainerChromePainter.drawTextBox(
                canvas,
                ctx,
                lbl,
                new Rect(startX + iconSz + 4f * s, powerRect.y(), powerRect.right() - (startX + iconSz + 4f * s) - 2f, powerRect.height()),
                FontRole.UI_SEMIBOLD,
                fontSz,
                chipFg,
                DrawCommand.TextAlign.LEFT
            );
        }

        Rect info = geom.infoReadoutRect();
        if (!info.isEmpty()) {
            if (crafter.resultReady() && !crafter.resultName().isBlank()) {
                int readyCol = theme.isHighContrast()
                    ? theme.focus()
                    : ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().success());
                String tag = crafter.resultCount() > 1
                    ? ("×" + crafter.resultCount())
                    : (crafter.powered() ? stationStrings.redstonePoweredLabel() : stationStrings.redstoneIdleLabel());
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    tag,
                    new Rect(info.x(), info.y() + 6f * s, info.width(), 16f * s),
                    FontRole.UI_SEMIBOLD,
                    10.5f * s,
                    readyCol,
                    DrawCommand.TextAlign.LEFT
                );
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    crafter.resultName(),
                    new Rect(info.x(), info.y() + 25f * s, info.width(), 24f * s),
                    FontRole.UI_SEMIBOLD,
                    13.5f * s,
                    theme.ink(),
                    DrawCommand.TextAlign.LEFT
                );
            } else {
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    stationStrings.crafterClickLockHint(),
                    info,
                    FontRole.UI_REGULAR,
                    11f * s,
                    theme.muted(),
                    DrawCommand.TextAlign.LEFT
                );
            }
        }
    }

    /**
     * Paints the canonical 3x9 Backpack card + 1x9 Quickbar dock shared across standard containers.
     */
    public static void paintStandardInventoryAndQuickbar(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStrings strings
    ) {
        SpatialContainerLayout layout = state.layout();
        if (!layout.showRightWing()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        Rect mod2 = layout.backpackCardRect();
        if (!mod2.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, mod2, true, state.kind(), ContainerOrnamentPayload.ROLE_SUPPORT);
            float bagPadX = layout.backpackSlotRects().isEmpty()
                ? 30f * s
                : (layout.backpackSlotRects().get(0).x() - mod2.x());
            ContainerChromeState.PlayerTelemetry tel = state.telemetry();
            String capText = tel.backpackUsed() + " / " + Math.max(1, tel.backpackTotal());
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(mod2.x() + bagPadX, mod2.y() + 9f * s, mod2.width() - bagPadX * 2f - 84f * s, 18f * s),
                IconId.BACKPACK,
                strings.inventorySectionTitle(),
                capText,
                ContainerChromePainter.resolveHeaderIconColor(theme),
                s
            );
            ContainerChromePainter.paintCapacityGauge(
                canvas,
                theme,
                layout.backpackCapacityBarRect(),
                tel.backpackUsed(),
                Math.max(1, tel.backpackTotal())
            );
        }

        Rect mod3 = layout.quickbarCardRect();
        if (!mod3.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, mod3, true, state.kind(), ContainerOrnamentPayload.ROLE_SUPPORT);
            float bagPadX = layout.hotbarSlotRects().isEmpty()
                ? 30f * s
                : (layout.hotbarSlotRects().get(0).x() - mod3.x());
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(mod3.x() + bagPadX, mod3.y() + 6f * s, mod3.width() - bagPadX * 2f, 15f * s),
                IconId.GRID,
                strings.quickbarTitle(),
                "1–9",
                ContainerChromePainter.resolveHeaderIconColor(theme),
                s
            );
        }
    }

    private static void paintMerchantModules(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Merchant merchant,
        ContainerStationStrings stationStrings,
        boolean reducedMotion
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int accent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.MERCHANT);
        int revealBase = theme.isLight() ? theme.ink() : theme.bevelHighlight();
        boolean allowReveal = !reducedMotion && !theme.isHighContrast();
        float px = state.pointerLogicalX();
        float py = state.pointerLogicalY();

        // Left Wing: Scrollable Trade Ledger
        Rect left = layout.leftWingRect();
        if (!left.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, left, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            float padX = 14f * s;
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(left.x() + padX, left.y() + 12f * s, left.width() - padX * 2f, 18f * s),
                IconId.LIST,
                stationStrings.merchantTradesLabel(),
                merchant.totalOffers() > 0 ? Integer.toString(merchant.totalOffers()) : "",
                accent,
                s
            );

            if (merchant.visibleOffers().isEmpty()) {
                ContainerChromePainter.drawTextBox(
                    canvas,
                    ctx,
                    stationStrings.merchantNoOffersHint(),
                    new Rect(left.x() + padX, left.y() + 48f * s, left.width() - padX * 2f, left.height() - 68f * s),
                    FontRole.UI_REGULAR,
                    11.5f * s,
                    theme.muted(),
                    DrawCommand.TextAlign.CENTER
                );
            } else {
                for (int i = 0; i < merchant.visibleOffers().size() && i < geom.interactiveRects().size(); i++) {
                    ContainerStationModel.MerchantOfferRow rowModel = merchant.visibleOffers().get(i);
                    Rect row = geom.interactive(i);
                    if (row.isEmpty()) {
                        continue;
                    }
                    int bg;
                    int border;
                    float borderW = 1.0f;
                    if (theme.isHighContrast()) {
                        bg = rowModel.selected()
                            ? ColorUtil.withAlpha(theme.focus(), 0.22f)
                            : theme.hud().slotFill();
                        border = (rowModel.selected() || rowModel.hovered()) ? theme.focus() : theme.edge();
                        borderW = (rowModel.selected() || rowModel.hovered()) ? 2.0f : 1.5f;
                    } else if (rowModel.selected()) {
                        bg = ColorUtil.withAlpha(
                            ColorUtil.lerp(theme.surface(), accent, 0.16f),
                            theme.isLight() ? 0.92f : 0.88f
                        );
                        border = accent;
                        borderW = 1.5f;
                    } else if (rowModel.outOfStock()) {
                        bg = ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.48f : 0.52f);
                        border = ColorUtil.withAlpha(theme.edge(), rowModel.hovered() ? 0.55f : 0.28f);
                    } else {
                        bg = ColorUtil.withAlpha(
                            rowModel.hovered() ? theme.surfaceHover() : theme.hud().slotFill(),
                            theme.isLight() ? (rowModel.hovered() ? 0.90f : 0.72f) : (rowModel.hovered() ? 0.86f : 0.70f)
                        );
                        border = ColorUtil.withAlpha(theme.edge(), rowModel.hovered() ? 0.76f : 0.40f);
                    }
                    canvas.surface(row, r, bg, bg, borderW, border, BevelStyle.FLAT, 0, 0, 0);

                    // Strict selection stripe only when selected == true
                    if (rowModel.selected()) {
                        ContainerChromePainter.emitFlat(
                            canvas,
                            new Rect(row.x(), row.y(), 3f, row.height()),
                            r,
                            theme.isHighContrast() ? theme.focus() : accent
                        );
                    }
                    if (allowReveal) {
                        ContainerChromePainter.emitSlotReveal(canvas, theme, row, px, py, revealBase, rowModel.hovered());
                    }

                    // Compact inline discount readout beside Cost A (e.g. struck-through original count -> discounted count)
                    if (rowModel.discounted() && !rowModel.baseCostAText().isBlank()) {
                        Rect costA = StationLayoutSolver.merchantRowCostARect(row, s);
                        float discX = costA.right() + 6f * s;
                        float discW = Math.max(24f * s, 54f * s);
                        float fontSz = 10.5f * s;
                        String baseStr = rowModel.baseCostAText();
                        float baseW = ctx.textMeasurer().measureWidth(baseStr, FontRole.UI_REGULAR, fontSz);
                        Rect baseBox = new Rect(discX, row.y() + 10f * s, Math.min(discW, baseW + 4f), 16f * s);
                        int struckCol = theme.isHighContrast() ? theme.muted() : ColorUtil.withAlpha(theme.muted(), 0.82f);
                        ContainerChromePainter.drawTextBox(
                            canvas,
                            ctx,
                            baseStr,
                            baseBox,
                            FontRole.UI_REGULAR,
                            fontSz,
                            struckCol,
                            DrawCommand.TextAlign.LEFT
                        );
                        // Crisp horizontal strikethrough across the original price
                        int strikeLineCol = theme.isHighContrast() ? theme.focus() : theme.semantics().critical();
                        ContainerChromePainter.emitFlat(
                            canvas,
                            new Rect(baseBox.x() - 1f, baseBox.y() + baseBox.height() * 0.5f, Math.min(discW, baseW + 2f), 1.5f),
                            r,
                            strikeLineCol
                        );
                        if (!rowModel.finalCostAText().isBlank()) {
                            int finalCol = theme.isHighContrast()
                                ? theme.focus()
                                : ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().success());
                            ContainerChromePainter.drawTextBox(
                                canvas,
                                ctx,
                                rowModel.finalCostAText(),
                                new Rect(discX, row.y() + 28f * s, discW, 18f * s),
                                FontRole.UI_SEMIBOLD,
                                11.5f * s,
                                finalCol,
                                DrawCommand.TextAlign.LEFT
                            );
                        }
                    }

                    // Arrow or Out-of-Stock cross inside the trade row
                    Rect rowArrow = StationLayoutSolver.merchantRowArrowRect(row, s);
                    paintFlowArrowOrError(
                        canvas,
                        theme,
                        rowArrow,
                        rowModel.selected() && !rowModel.outOfStock(),
                        rowModel.outOfStock(),
                        accent,
                        s * 0.85f
                    );
                }
            }

            paintScrollbar(
                canvas,
                theme,
                geom.scrollbarTrackRect(),
                geom.scrollbarThumbRect(),
                merchant.canScroll(),
                accent
            );
        }

        // Right Wing Module 1: Villager Progression + Trading Desk
        Rect card = layout.workstationCardRect();
        if (!card.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            float padX = layout.backpackSlotRects().isEmpty()
                ? 32f * s
                : (layout.backpackSlotRects().get(0).x() - card.x());
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(card.x() + padX, card.y() + 12f * s, card.width() - padX * 2f, 18f * s),
                IconId.PEOPLE,
                stationStrings.merchantDeskLabel(),
                merchant.levelLabel(),
                accent,
                s
            );

            // Villager XP Progression Rail (current XP + future preview XP)
            Rect xpBar = geom.progressPrimaryRect();
            if (!xpBar.isEmpty() && merchant.showProgressBar()) {
                int trackBg = theme.isHighContrast()
                    ? theme.hud().slotFill()
                    : ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.78f : 0.84f);
                canvas.surface(xpBar, r, trackBg, trackBg, 1.0f, ContainerChromePainter.dividerColor(theme), BevelStyle.FLAT, 0, 0, 0);
                float innerW = Math.max(0f, xpBar.width() - 2f);
                float innerH = Math.max(2f, xpBar.height() - 2f);
                float curW = Math.round(innerW * merchant.xpProgress());
                float futW = Math.round(innerW * merchant.futureXpProgress());
                if (curW > 0.5f) {
                    ContainerChromePainter.emitFlat(
                        canvas,
                        new Rect(xpBar.x() + 1f, xpBar.y() + 1f, curW, innerH),
                        r,
                        theme.isHighContrast() ? theme.focus() : accent
                    );
                }
                if (futW > 0.5f) {
                    int futureCol = theme.isHighContrast()
                        ? theme.ink()
                        : ColorUtil.lerp(accent, theme.bevelHighlight(), 0.45f);
                    ContainerChromePainter.emitFlat(
                        canvas,
                        new Rect(xpBar.x() + 1f + curW, xpBar.y() + 1f, Math.min(innerW - curW, futW), innerH),
                        r,
                        futureCol
                    );
                }
            }

            paintFlowArrowOrError(
                canvas,
                theme,
                geom.arrowRect(),
                merchant.hasOutput(),
                merchant.selectedOutOfStock(),
                accent,
                s
            );

            Rect info = geom.infoReadoutRect();
            if (!info.isEmpty()) {
                if (merchant.selectedOutOfStock()) {
                    int errCol = theme.isHighContrast()
                        ? theme.focus()
                        : ContainerChromePainter.resolveSemanticTextColor(theme, theme.semantics().critical());
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        stationStrings.merchantOutOfStockHint(),
                        info,
                        FontRole.UI_SEMIBOLD,
                        11.5f * s,
                        errCol,
                        DrawCommand.TextAlign.LEFT
                    );
                } else if (merchant.hasOutput() && !merchant.resultName().isBlank()) {
                    int readyCol = theme.isHighContrast()
                        ? theme.focus()
                        : ContainerChromePainter.resolveSemanticTextColor(theme, accent);
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        stationStrings.merchantDeskLabel(),
                        new Rect(info.x(), info.y() + 8f * s, info.width(), 16f * s),
                        FontRole.UI_SEMIBOLD,
                        10f * s,
                        readyCol,
                        DrawCommand.TextAlign.LEFT
                    );
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        merchant.resultName(),
                        new Rect(info.x(), info.y() + 26f * s, info.width(), 24f * s),
                        FontRole.UI_SEMIBOLD,
                        13f * s,
                        theme.ink(),
                        DrawCommand.TextAlign.LEFT
                    );
                } else {
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        stationStrings.merchantEmptyHint(),
                        info,
                        FontRole.UI_REGULAR,
                        11f * s,
                        theme.muted(),
                        DrawCommand.TextAlign.LEFT
                    );
                }
            }
        }
    }

    private static void paintMountModules(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Mount mount,
        ContainerStationStrings stationStrings
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int accent = ContainerChromePainter.resolveStationAccent(theme, state.kind());

        // Left Wing: Live 3D Mount Showcase + Conditional Tack Sockets + Telemetry Strip
        Rect left = layout.leftWingRect();
        if (!left.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, left, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            float padX = 16f * s;
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(left.x() + padX, left.y() + 12f * s, left.width() - padX * 2f, 18f * s),
                mount.nautilus() ? IconId.WATER_DROP : IconId.SHIELD,
                stationStrings.mountShowcaseLabel(),
                mount.armorValue() > 0 ? (stationStrings.mountArmorLabel() + " " + mount.armorValue()) : "",
                accent,
                s
            );

            paintShowcaseAlcove(canvas, theme, geom.previewStageRect(), geom.previewPedestalRect(), accent, s);

            // Mount live telemetry strip (Health + Speed/Jump or Dash/Aquatic)
            Rect stats = geom.infoReadoutRect();
            if (!stats.isEmpty()) {
                int stripBg = theme.isHighContrast()
                    ? theme.surface()
                    : ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.64f : 0.72f);
                canvas.surface(stats, r, stripBg, stripBg, 1.0f, ContainerChromePainter.dividerColor(theme), BevelStyle.FLAT, 0, 0, 0);

                int cols = mount.secondaryStatValue().isBlank() ? 2 : 3;
                float colW = stats.width() / cols;
                paintMountMetricCell(
                    canvas,
                    ctx,
                    new Rect(stats.x(), stats.y(), colW, stats.height()),
                    IconId.HEART,
                    stationStrings.mountHealthLabel(),
                    mount.health() + "/" + mount.maxHealth(),
                    theme.isHighContrast() ? theme.focus() : theme.hud().vitalHeart(),
                    s
                );
                if (!mount.primaryStatValue().isBlank()) {
                    ContainerChromePainter.emitFlat(
                        canvas,
                        new Rect(stats.x() + colW, stats.y() + 12f * s, 1f, stats.height() - 24f * s),
                        r,
                        ContainerChromePainter.dividerColor(theme)
                    );
                    paintMountMetricCell(
                        canvas,
                        ctx,
                        new Rect(stats.x() + colW, stats.y(), colW, stats.height()),
                        mount.nautilus() ? IconId.WATER_DROP : IconId.FLASH,
                        mount.primaryStatLabel(),
                        mount.primaryStatValue(),
                        accent,
                        s
                    );
                }
                if (cols == 3) {
                    ContainerChromePainter.emitFlat(
                        canvas,
                        new Rect(stats.x() + colW * 2f, stats.y() + 12f * s, 1f, stats.height() - 24f * s),
                        r,
                        ContainerChromePainter.dividerColor(theme)
                    );
                    paintMountMetricCell(
                        canvas,
                        ctx,
                        new Rect(stats.x() + colW * 2f, stats.y(), colW, stats.height()),
                        mount.nautilus() ? IconId.SHIELD : IconId.ARROW_UP,
                        mount.secondaryStatLabel(),
                        mount.secondaryStatValue(),
                        theme.isHighContrast() ? theme.focus() : theme.semantics().info(),
                        s
                    );
                }
            }
        }

        // Right Wing Module 1: Saddlebags Cargo Grid (if chested) OR Equipment Status Readout
        Rect card = layout.workstationCardRect();
        if (!card.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, card, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            float padX = layout.backpackSlotRects().isEmpty()
                ? 32f * s
                : (layout.backpackSlotRects().get(0).x() - card.x());
            if (mount.chestColumns() > 0) {
                String capText = mount.chestUsedSlots() + " / " + Math.max(1, mount.chestTotalSlots());
                ContainerChromePainter.paintModuleMicroHeader(
                    canvas,
                    ctx,
                    new Rect(card.x() + padX, card.y() + 10f * s, card.width() - padX * 2f - 84f * s, 18f * s),
                    IconId.BOX,
                    stationStrings.mountSaddlebagsLabel(),
                    capText,
                    accent,
                    s
                );
                ContainerChromePainter.paintCapacityGauge(
                    canvas,
                    theme,
                    geom.capacityBarRect(),
                    mount.chestUsedSlots(),
                    Math.max(1, mount.chestTotalSlots())
                );
            } else {
                ContainerChromePainter.paintModuleMicroHeader(
                    canvas,
                    ctx,
                    new Rect(card.x() + padX, card.y() + 12f * s, card.width() - padX * 2f, 18f * s),
                    mount.nautilus() ? IconId.WATER_DROP : IconId.SHIELD,
                    stationStrings.mountEquipmentLabel(),
                    mount.nautilus() ? stationStrings.mountAquaticReadyLabel() : "",
                    accent,
                    s
                );
                Rect band = geom.primaryWidgetRect();
                if (!band.isEmpty()) {
                    float gap = 12f * s;
                    float tileW = (band.width() - gap) * 0.5f;
                    paintMountStatusCard(
                        canvas,
                        ctx,
                        new Rect(band.x(), band.y(), tileW, band.height()),
                        IconId.STAR,
                        stationStrings.mountSaddleLabel(),
                        mount.saddleEquipped() ? stationStrings.mountEquippedLabel() : stationStrings.mountEmptyLabel(),
                        mount.saddleEquipped(),
                        accent,
                        s
                    );
                    paintMountStatusCard(
                        canvas,
                        ctx,
                        new Rect(band.x() + tileW + gap, band.y(), tileW, band.height()),
                        IconId.SHIELD,
                        stationStrings.mountArmorLabel(),
                        mount.armorEquipped() ? stationStrings.mountEquippedLabel() : stationStrings.mountEmptyLabel(),
                        mount.armorEquipped(),
                        accent,
                        s
                    );
                }
            }
        }
    }

    private static void paintMountMetricCell(
        SceneCanvas canvas,
        UiContext ctx,
        Rect cell,
        IconId icon,
        String label,
        String value,
        int iconColor,
        float s
    ) {
        UiTheme theme = ctx.theme();
        float iconSz = 13f * s;
        float padX = 10f * s;
        ContainerChromePainter.drawIcon(
            canvas,
            icon,
            cell.x() + padX,
            cell.y() + 16f * s,
            iconSz,
            iconColor
        );
        ContainerChromePainter.drawTextBox(
            canvas,
            ctx,
            label,
            new Rect(cell.x() + padX + iconSz + 5f * s, cell.y() + 14f * s, Math.max(20f, cell.width() - padX * 2f - iconSz - 5f * s), 16f * s),
            FontRole.UI_REGULAR,
            10f * s,
            theme.muted(),
            DrawCommand.TextAlign.LEFT
        );
        ContainerChromePainter.drawTextBox(
            canvas,
            ctx,
            value,
            new Rect(cell.x() + padX, cell.y() + 36f * s, Math.max(20f, cell.width() - padX * 2f), 24f * s),
            FontRole.UI_SEMIBOLD,
            14f * s,
            theme.ink(),
            DrawCommand.TextAlign.LEFT
        );
    }

    private static void paintMountStatusCard(
        SceneCanvas canvas,
        UiContext ctx,
        Rect rect,
        IconId icon,
        String label,
        String status,
        boolean active,
        int accent,
        float s
    ) {
        UiTheme theme = ctx.theme();
        float r = theme.cornerRadius();
        int bg = theme.isHighContrast()
            ? theme.hud().slotFill()
            : ColorUtil.withAlpha(
                active ? ColorUtil.lerp(theme.surface(), accent, 0.12f) : theme.hud().slotFill(),
                theme.isLight() ? 0.72f : 0.74f
            );
        int border = active
            ? (theme.isHighContrast() ? theme.focus() : ColorUtil.withAlpha(accent, 0.65f))
            : ContainerChromePainter.dividerColor(theme);
        canvas.surface(rect, r, bg, bg, 1.0f, border, BevelStyle.FLAT, 0, 0, 0);
        float iconSz = 14f * s;
        float padX = 14f * s;
        int fg = active
            ? (theme.isHighContrast() ? theme.focus() : ContainerChromePainter.resolveSemanticTextColor(theme, accent))
            : theme.muted();
        ContainerChromePainter.drawIcon(canvas, icon, rect.x() + padX, rect.y() + 16f * s, iconSz, fg);
        ContainerChromePainter.drawTextBox(
            canvas,
            ctx,
            label,
            new Rect(rect.x() + padX + iconSz + 6f * s, rect.y() + 14f * s, rect.width() - padX * 2f - iconSz - 6f * s, 18f * s),
            FontRole.UI_REGULAR,
            10.5f * s,
            theme.muted(),
            DrawCommand.TextAlign.LEFT
        );
        ContainerChromePainter.drawTextBox(
            canvas,
            ctx,
            status,
            new Rect(rect.x() + padX, rect.y() + 38f * s, rect.width() - padX * 2f, 24f * s),
            FontRole.UI_SEMIBOLD,
            14f * s,
            active ? theme.ink() : theme.muted(),
            DrawCommand.TextAlign.LEFT
        );
    }

    private static void paintCreativeStudio(
        SceneCanvas canvas,
        UiContext ctx,
        ContainerChromeState state,
        ContainerStationModel.Creative creative,
        ContainerStrings strings,
        ContainerStationStrings stationStrings,
        boolean stationInputFocused,
        boolean reducedMotion
    ) {
        SpatialContainerLayout layout = state.layout();
        StationLayoutGeometry geom = state.station().geometry();
        UiTheme theme = ctx.theme();
        float s = layout.scale();
        float r = theme.cornerRadius();
        int accent = ContainerChromePainter.resolveStationAccent(theme, ContainerKind.CREATIVE);
        int revealBase = theme.isLight() ? theme.ink() : theme.bevelHighlight();
        boolean allowReveal = !reducedMotion && !theme.isHighContrast();
        float px = state.pointerLogicalX();
        float py = state.pointerLogicalY();

        // Left Category Navigation Rail
        Rect rail = layout.leftWingRect();
        if (!rail.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, rail, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(rail.x() + 12f * s, rail.y() + 12f * s, rail.width() - 24f * s, 18f * s),
                IconId.GRID,
                stationStrings.creativeCatalogLabel(),
                Integer.toString(creative.tabs().size()),
                accent,
                s
            );

            int sepIdx = creative.visibleCategorySeparatorIndex();
            int tabLimit = Math.min(creative.tabs().size(), geom.interactiveRects().size());
            int clampedSep = (sepIdx > 0 && sepIdx < tabLimit) ? sepIdx : 0;
            Rect catClip = geom.secondaryScrollViewportRect();

            // 1. Pinned top utility rows (Search / Survival Inventory / Saved Hotbars)
            for (int i = 0; i < clampedSep; i++) {
                Rect row = geom.interactive(i);
                if (row.isEmpty()) {
                    continue;
                }
                paintCreativeTabRow(canvas, ctx, theme, creative.tabs().get(i), row, accent, revealBase, allowReveal, px, py, s, r);
            }

            // 2. Crisp separator rule between pinned utilities and scrollable category catalog
            if (clampedSep > 0 && !catClip.isEmpty()) {
                ContainerChromePainter.emitFlat(
                    canvas,
                    new Rect(rail.x() + 12f * s, catClip.y() - 5f * s, rail.width() - 24f * s, 1f),
                    r,
                    ContainerChromePainter.dividerColor(theme)
                );
            }

            // 3. Clipped scrollable category list (handles 10..100+ modded tabs cleanly)
            boolean clipActive = !catClip.isEmpty();
            if (clipActive) {
                canvas.pushClip(catClip);
            }
            try {
                for (int i = clampedSep; i < tabLimit; i++) {
                    Rect row = geom.interactive(i);
                    if (row.isEmpty()) {
                        continue;
                    }
                    if (clipActive && (row.bottom() <= catClip.y() || row.y() >= catClip.bottom())) {
                        continue;
                    }
                    paintCreativeTabRow(canvas, ctx, theme, creative.tabs().get(i), row, accent, revealBase, allowReveal, px, py, s, r);
                }
            } finally {
                if (clipActive) {
                    canvas.popClip();
                }
            }

            // 4. Sleek vertical scrollbar on the category rail when modded tabs overflow viewport
            if (creative.canScrollTabs() && !geom.secondaryScrollTrackRect().isEmpty()) {
                paintScrollbar(
                    canvas,
                    theme,
                    geom.secondaryScrollTrackRect(),
                    geom.secondaryScrollThumbRect(),
                    true,
                    accent
                );
            }
        }

        // Right Main Content Card
        Rect main = layout.workstationCardRect();
        if (!main.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, main, true, state.kind(), ContainerOrnamentPayload.ROLE_HERO);
            float gridStartX = layout.hotbarSlotRects().isEmpty()
                ? (main.x() + 42f * s)
                : layout.hotbarSlotRects().get(0).x();

            if (creative.tabMode() == ContainerStationModel.Creative.CreativeTabMode.INVENTORY) {
                ContainerChromePainter.paintModuleMicroHeader(
                    canvas,
                    ctx,
                    new Rect(gridStartX, main.y() + 12f * s, main.width() - (gridStartX - main.x()) * 2f, 18f * s),
                    IconId.PERSON,
                    strings.equipmentTabLabel(),
                    creative.activeTabTitle(),
                    accent,
                    s
                );

                paintShowcaseAlcove(canvas, theme, geom.previewStageRect(), geom.previewPedestalRect(), accent, s);

                // Destroy Item / Trash Well with crisp warning emphasis on hover
                Rect trash = geom.destroySlotRect();
                if (!trash.isEmpty()) {
                    int trashAccent = theme.isHighContrast() ? theme.focus() : theme.semantics().critical();
                    int trashBg = theme.isHighContrast()
                        ? (creative.destroyHovered() ? ColorUtil.withAlpha(theme.focus(), 0.25f) : theme.hud().slotFill())
                        : ColorUtil.withAlpha(
                            creative.destroyHovered()
                                ? ColorUtil.lerp(theme.surface(), trashAccent, 0.22f)
                                : theme.hud().slotFill(),
                            theme.isLight() ? 0.84f : 0.80f
                        );
                    int trashBorder = creative.destroyHovered()
                        ? trashAccent
                        : ColorUtil.withAlpha(trashAccent, theme.isHighContrast() ? 1.0f : 0.52f);
                    canvas.surface(trash, r, trashBg, trashBg, creative.destroyHovered() ? 1.5f : 1.0f, trashBorder, BevelStyle.FLAT, 0, 0, 0);
                    float iconSz = 20f * s;
                    ContainerChromePainter.drawIcon(
                        canvas,
                        IconId.DELETE,
                        trash.x() + (trash.width() - iconSz) * 0.5f,
                        trash.y() + (trash.height() - iconSz) * 0.5f,
                        iconSz,
                        creative.destroyHovered() ? trashAccent : theme.muted()
                    );
                    if (allowReveal) {
                        ContainerChromePainter.emitSlotReveal(canvas, theme, trash, px, py, trashAccent, creative.destroyHovered());
                    }
                }

                Rect rigInfo = geom.infoReadoutRect();
                if (!rigInfo.isEmpty()) {
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        stationStrings.creativeDestroyLabel(),
                        new Rect(rigInfo.x(), rigInfo.y(), rigInfo.width(), 18f * s),
                        FontRole.UI_SEMIBOLD,
                        10.5f * s,
                        theme.muted(),
                        DrawCommand.TextAlign.LEFT
                    );
                    ContainerChromePainter.drawTextBox(
                        canvas,
                        ctx,
                        strings.offhandLabel() + "  ·  " + strings.keycapQuickMove(),
                        new Rect(rigInfo.x(), rigInfo.y() + 20f * s, rigInfo.width(), 22f * s),
                        FontRole.UI_REGULAR,
                        10f * s,
                        theme.muted(),
                        DrawCommand.TextAlign.LEFT
                    );
                }

                // Horizontal divider + 3x9 Backpack header inside Survival Inventory tab
                float divY = main.y() + 228f * s;
                ContainerChromePainter.emitFlat(
                    canvas,
                    new Rect(gridStartX, divY, main.right() - gridStartX - (gridStartX - main.x()), 1f),
                    r,
                    ContainerChromePainter.dividerColor(theme)
                );
                ContainerChromePainter.paintModuleMicroHeader(
                    canvas,
                    ctx,
                    new Rect(gridStartX, main.y() + 236f * s, main.width() - (gridStartX - main.x()) * 2f, 18f * s),
                    IconId.BACKPACK,
                    strings.inventorySectionTitle(),
                    state.telemetry().backpackUsed() + " / " + Math.max(1, state.telemetry().backpackTotal()),
                    ContainerChromePainter.resolveHeaderIconColor(theme),
                    s
                );
            } else {
                if (creative.tabMode() == ContainerStationModel.Creative.CreativeTabMode.SEARCH) {
                    Rect searchBox = geom.primaryWidgetRect();
                    boolean searchHovered = !searchBox.isEmpty() && searchBox.contains(px, py);
                    ContainerChromePainter.paintArchitecturalInputBox(
                        canvas,
                        theme,
                        searchBox,
                        true,
                        stationInputFocused,
                        searchHovered,
                        px,
                        py,
                        allowReveal
                    );
                    if (!searchBox.isEmpty()) {
                        float iconSz = 14f * s;
                        ContainerChromePainter.drawIcon(
                            canvas,
                            IconId.SEARCH,
                            searchBox.right() - 12f * s - iconSz,
                            searchBox.y() + (searchBox.height() - iconSz) * 0.5f,
                            iconSz,
                            stationInputFocused ? accent : theme.muted()
                        );
                    }
                    if (creative.totalItems() == 0 && !geom.stationSlotRects().isEmpty()) {
                        Rect first = geom.stationSlot(0);
                        Rect last = geom.stationSlot(geom.stationSlotRects().size() - 1);
                        ContainerChromePainter.drawTextBox(
                            canvas,
                            ctx,
                            stationStrings.creativeEmptySearchHint(),
                            new Rect(first.x(), first.y(), last.right() - first.x(), last.bottom() - first.y()),
                            FontRole.UI_REGULAR,
                            13f * s,
                            theme.muted(),
                            DrawCommand.TextAlign.CENTER
                        );
                    }
                } else {
                    Rect banner = geom.infoReadoutRect();
                    if (!banner.isEmpty()) {
                        IconId hdrIcon = creative.tabMode() == ContainerStationModel.Creative.CreativeTabMode.HOTBAR
                            ? IconId.SAVE
                            : IconId.PACK;
                        String rightMeta = creative.tabMode() == ContainerStationModel.Creative.CreativeTabMode.HOTBAR
                            ? stationStrings.creativeHotbarHint()
                            : creative.helperBannerText();
                        ContainerChromePainter.paintModuleMicroHeader(
                            canvas,
                            ctx,
                            new Rect(banner.x(), banner.y() + 8f * s, banner.width(), 20f * s),
                            hdrIcon,
                            creative.activeTabTitle(),
                            rightMeta,
                            accent,
                            s
                        );
                    }
                }

                paintScrollbar(
                    canvas,
                    theme,
                    geom.scrollbarTrackRect(),
                    geom.scrollbarThumbRect(),
                    creative.canScroll(),
                    accent
                );
            }
        }

        // Separated 1x9 Floating Quickbar Dock (0.0px column-aligned with 9-column grids above)
        Rect quickbar = layout.quickbarCardRect();
        if (!quickbar.isEmpty()) {
            ContainerChromePainter.paintStationModule(canvas, theme, quickbar, true, state.kind(), ContainerOrnamentPayload.ROLE_SUPPORT);
            float barPadX = layout.hotbarSlotRects().isEmpty()
                ? 42f * s
                : (layout.hotbarSlotRects().get(0).x() - quickbar.x());
            ContainerChromePainter.paintModuleMicroHeader(
                canvas,
                ctx,
                new Rect(quickbar.x() + barPadX, quickbar.y() + 6f * s, quickbar.width() - barPadX * 2f, 15f * s),
                IconId.GRID,
                strings.quickbarTitle(),
                "1–9",
                ContainerChromePainter.resolveHeaderIconColor(theme),
                s
            );
        }
    }

    private static void paintCreativeTabRow(
        SceneCanvas canvas,
        UiContext ctx,
        UiTheme theme,
        ContainerStationModel.CreativeTabEntry tab,
        Rect row,
        int accent,
        int revealBase,
        boolean allowReveal,
        float px,
        float py,
        float s,
        float r
    ) {
        int bg;
        int border;
        float borderW = 1.0f;
        if (theme.isHighContrast()) {
            bg = tab.selected() ? ColorUtil.withAlpha(theme.focus(), 0.24f) : theme.hud().slotFill();
            border = (tab.selected() || tab.hovered()) ? theme.focus() : theme.edge();
            borderW = (tab.selected() || tab.hovered()) ? 2.0f : 1.0f;
        } else if (tab.selected()) {
            bg = ColorUtil.withAlpha(
                ColorUtil.lerp(theme.surface(), accent, 0.20f),
                theme.isLight() ? 0.92f : 0.88f
            );
            border = ColorUtil.withAlpha(accent, 0.85f);
            borderW = 1.0f;
        } else if (tab.hovered()) {
            bg = ColorUtil.withAlpha(theme.surfaceHover(), theme.isLight() ? 0.84f : 0.78f);
            border = ColorUtil.withAlpha(theme.edge(), 0.56f);
        } else {
            bg = ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.36f : 0.32f);
            border = ColorUtil.withAlpha(theme.edge(), 0.18f);
        }
        canvas.surface(row, r, bg, bg, borderW, border, BevelStyle.FLAT, 0, 0, 0);
        if (tab.selected()) {
            ContainerChromePainter.emitFlat(
                canvas,
                new Rect(row.x(), row.y(), 3f, row.height()),
                r,
                theme.isHighContrast() ? theme.focus() : accent
            );
        }
        if (allowReveal) {
            ContainerChromePainter.emitSlotReveal(canvas, theme, row, px, py, revealBase, tab.hovered());
        }
        // Tab display name (shifted cleanly right of the 32x32 logical native 3D tab icon)
        float textX = row.x() + Math.max(40f, 42f * s);
        ContainerChromePainter.drawTextBox(
            canvas,
            ctx,
            tab.label(),
            new Rect(textX, row.y(), Math.max(20f, row.right() - textX - 8f * s), row.height()),
            tab.selected() ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR,
            Math.max(11f, 11.5f * s),
            tab.selected() ? theme.ink() : (tab.hovered() ? theme.ink() : theme.muted()),
            DrawCommand.TextAlign.LEFT
        );
    }
}
