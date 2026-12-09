package io.github.richasy.rodel.ui.screens.container;

import io.github.richasy.rodel.ui.core.scene.Rect;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java parametric spatial layout solver for Rodel's open-air Architectural Field Studio
 * container experience.
 *
 * <p>Breaks out of Minecraft's 2009 176x166 single-box grid into separated, breathing floating
 * modules over the live 3D world:
 * <ul>
 *   <li>Frameless top editorial bar (title, live player telemetry, Recipe Book toggle)</li>
 *   <li>Left Wing: Heroic 3D Character &amp; Flanking Equipment Rig (or Full-Height Recipe Book Atelier)</li>
 *   <li>Right Wing: Quick Workbench / 3x3 Crafting Studio, 3x9 Main Backpack with capacity gauge,
 *       and a separated 1x9 Floating Quickbar Dock mirroring the confirmed Rodel HUD hotbar</li>
 * </ul>
 *
 * <p>All coordinates are in Rodel logical pixels ({@code DESIGN_SCALE = 0.5f}, i.e. 2 logical pixels
 * per Minecraft GUI pixel). Scales gracefully down to compact viewports (854x480 / high GUI scales).
 */
public final class SpatialContainerLayout {
    public static final float LOGICAL_PER_GUI = 2.0f;
    public static final int RECIPE_COLS = 5;
    public static final int RECIPE_ROWS = 4;
    public static final int RECIPE_TILE_COUNT = RECIPE_COLS * RECIPE_ROWS;

    // Base (1.0x) desktop spatial dimensions in logical pixels (calibrated for 1280x720+).
    private static final float BASE_HEADER_H = 42f;
    private static final float BASE_HEADER_GAP = 14f;
    private static final float BASE_LEFT_W = 396f;
    private static final float BASE_COMPACT_RAIL_W = 88f;
    private static final float BASE_COMPACT_RAIL_GAP = 16f;
    private static final float BASE_WING_GAP = 28f;
    private static final float BASE_RIGHT_W = 508f;
    private static final float BASE_WING_H = 524f;
    private static final float BASE_SLOT = 44f;
    private static final float BASE_ARMOR_SLOT = 48f;
    private static final float BASE_OFFHAND_SLOT = 50f;
    private static final float BASE_SLOT_GAP = 6f;

    public static final SpatialContainerLayout EMPTY =
        solve(1280f, 720f, ContainerKind.SURVIVAL_INVENTORY, false, 5, false);

    private final ContainerKind kind;
    private final float viewportW;
    private final float viewportH;
    private final float scale;
    private final boolean catalogOpen;
    private final boolean hasStatusEffects;
    private final boolean narrowCollapse;
    private final boolean showLeftWing;
    private final boolean showRightWing;
    private final ContainerFramingMode framingMode;
    private final boolean compactEquipmentRail;

    private final Rect studioBounds;
    private final Rect headerRect;
    private final Rect headerCatalogToggleRect;

    private final Rect leftWingRect;
    private final Rect leftModeEquipTabRect;
    private final Rect leftModeCatalogTabRect;
    private final Rect leftCloseCatalogRect;

    private final Rect characterStageRect;
    private final Rect characterPedestalRect;
    private final Rect vitalsStripRect;
    private final List<Rect> armorSlotRects;
    private final Rect offhandSlotRect;

    private final Rect workstationCardRect;
    private final Rect quickWorkbenchLeftRect;
    private final Rect statusEffectsBayRect;
    private final Rect craftMatRect;
    private final List<Rect> craftInputRects;
    private final Rect craftArrowRect;
    private final Rect craftResultRect;
    private final Rect craftResultInfoRect;

    private final Rect backpackCardRect;
    private final Rect backpackCapacityBarRect;
    private final List<Rect> backpackSlotRects;

    private final Rect quickbarCardRect;
    private final List<Rect> hotbarSlotRects;

    private final List<Rect> catalogTabRects;
    private final Rect catalogSearchRect;
    private final Rect catalogFilterRect;
    private final List<Rect> catalogTileRects;
    private final Rect catalogPrevRect;
    private final Rect catalogNextRect;
    private final Rect catalogFooterRect;

    private SpatialContainerLayout(
        ContainerKind kind,
        float viewportW,
        float viewportH,
        float scale,
        boolean catalogOpen,
        boolean hasStatusEffects,
        boolean narrowCollapse,
        boolean showLeftWing,
        boolean showRightWing,
        ContainerFramingMode framingMode,
        boolean compactEquipmentRail,
        Rect studioBounds,
        Rect headerRect,
        Rect headerCatalogToggleRect,
        Rect leftWingRect,
        Rect leftModeEquipTabRect,
        Rect leftModeCatalogTabRect,
        Rect leftCloseCatalogRect,
        Rect characterStageRect,
        Rect characterPedestalRect,
        Rect vitalsStripRect,
        List<Rect> armorSlotRects,
        Rect offhandSlotRect,
        Rect workstationCardRect,
        Rect quickWorkbenchLeftRect,
        Rect statusEffectsBayRect,
        Rect craftMatRect,
        List<Rect> craftInputRects,
        Rect craftArrowRect,
        Rect craftResultRect,
        Rect craftResultInfoRect,
        Rect backpackCardRect,
        Rect backpackCapacityBarRect,
        List<Rect> backpackSlotRects,
        Rect quickbarCardRect,
        List<Rect> hotbarSlotRects,
        List<Rect> catalogTabRects,
        Rect catalogSearchRect,
        Rect catalogFilterRect,
        List<Rect> catalogTileRects,
        Rect catalogPrevRect,
        Rect catalogNextRect,
        Rect catalogFooterRect
    ) {
        this.kind = kind;
        this.viewportW = viewportW;
        this.viewportH = viewportH;
        this.scale = scale;
        this.catalogOpen = catalogOpen;
        this.hasStatusEffects = hasStatusEffects;
        this.narrowCollapse = narrowCollapse;
        this.showLeftWing = showLeftWing;
        this.showRightWing = showRightWing;
        this.framingMode = framingMode != null ? framingMode : ContainerFramingMode.CENTERED;
        this.compactEquipmentRail = compactEquipmentRail;
        this.studioBounds = studioBounds;
        this.headerRect = headerRect;
        this.headerCatalogToggleRect = headerCatalogToggleRect;
        this.leftWingRect = leftWingRect;
        this.leftModeEquipTabRect = leftModeEquipTabRect;
        this.leftModeCatalogTabRect = leftModeCatalogTabRect;
        this.leftCloseCatalogRect = leftCloseCatalogRect;
        this.characterStageRect = characterStageRect;
        this.characterPedestalRect = characterPedestalRect;
        this.vitalsStripRect = vitalsStripRect;
        this.armorSlotRects = List.copyOf(armorSlotRects);
        this.offhandSlotRect = offhandSlotRect;
        this.workstationCardRect = workstationCardRect;
        this.quickWorkbenchLeftRect = quickWorkbenchLeftRect;
        this.statusEffectsBayRect = statusEffectsBayRect;
        this.craftMatRect = craftMatRect;
        this.craftInputRects = List.copyOf(craftInputRects);
        this.craftArrowRect = craftArrowRect;
        this.craftResultRect = craftResultRect;
        this.craftResultInfoRect = craftResultInfoRect;
        this.backpackCardRect = backpackCardRect;
        this.backpackCapacityBarRect = backpackCapacityBarRect;
        this.backpackSlotRects = List.copyOf(backpackSlotRects);
        this.quickbarCardRect = quickbarCardRect;
        this.hotbarSlotRects = List.copyOf(hotbarSlotRects);
        this.catalogTabRects = List.copyOf(catalogTabRects);
        this.catalogSearchRect = catalogSearchRect;
        this.catalogFilterRect = catalogFilterRect;
        this.catalogTileRects = List.copyOf(catalogTileRects);
        this.catalogPrevRect = catalogPrevRect;
        this.catalogNextRect = catalogNextRect;
        this.catalogFooterRect = catalogFooterRect;
    }

    public static SpatialContainerLayout solve(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        boolean catalogOpen,
        int visibleCatalogTabCount
    ) {
        return solve(viewportW, viewportH, kind, catalogOpen, visibleCatalogTabCount, false);
    }

    public static SpatialContainerLayout solve(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        boolean catalogOpen,
        int visibleCatalogTabCount,
        boolean hasStatusEffects
    ) {
        return solve(
            viewportW,
            viewportH,
            kind,
            catalogOpen,
            visibleCatalogTabCount,
            hasStatusEffects,
            ContainerFramingMode.CENTERED
        );
    }

    public static SpatialContainerLayout solve(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        boolean catalogOpen,
        int visibleCatalogTabCount,
        boolean hasStatusEffects,
        ContainerFramingMode requestedFraming
    ) {
        return solve(
            viewportW,
            viewportH,
            kind,
            catalogOpen,
            visibleCatalogTabCount,
            hasStatusEffects,
            requestedFraming,
            0f
        );
    }

    public static SpatialContainerLayout solve(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        boolean catalogOpen,
        int visibleCatalogTabCount,
        boolean hasStatusEffects,
        ContainerFramingMode requestedFraming,
        float extraRightMarginLogical
    ) {
        float safeW = Math.max(320f, viewportW);
        float safeH = Math.max(240f, viewportH);
        float rightReserve = Math.max(0f, extraRightMarginLogical);
        int tabCount = Math.max(1, Math.min(6, visibleCatalogTabCount));

        boolean inventory = kind == ContainerKind.SURVIVAL_INVENTORY;
        boolean showEffectsSplit = inventory && hasStatusEffects;
        boolean dualWingRequested = inventory || catalogOpen;
        boolean narrowCollapse = dualWingRequested && safeW < 760f && catalogOpen;

        boolean showLeftWing = dualWingRequested && (!narrowCollapse || catalogOpen);
        boolean showRightWing = !narrowCollapse;

        ContainerFramingMode framing = (requestedFraming == ContainerFramingMode.IMMERSIVE_RIGHT
            && safeW >= 820f
            && !narrowCollapse)
            ? ContainerFramingMode.IMMERSIVE_RIGHT
            : ContainerFramingMode.CENTERED;
        boolean compactRail = inventory && framing == ContainerFramingMode.IMMERSIVE_RIGHT && !catalogOpen;

        float baseLeftWidth = compactRail ? BASE_COMPACT_RAIL_W : BASE_LEFT_W;
        float baseGap = compactRail ? BASE_COMPACT_RAIL_GAP : BASE_WING_GAP;

        float baseTotalW = (showLeftWing && showRightWing)
            ? (baseLeftWidth + baseGap + BASE_RIGHT_W)
            : (showLeftWing ? baseLeftWidth : BASE_RIGHT_W);
        float baseTotalH = BASE_HEADER_H + BASE_HEADER_GAP + BASE_WING_H;

        float marginX = Math.max(18f, Math.min(48f, safeW * 0.04f));
        float marginY = Math.max(14f, Math.min(40f, safeH * 0.04f));
        float availW = Math.max(280f, safeW - marginX * 2f);
        float availH = Math.max(200f, safeH - marginY * 2f);

        // Keep the same vertical scale factor whether the compact equipment rail or Recipe Book
        // drawer is active so toggling Recipe Book in immersive framing never scales or jumps the
        // right-hand Backpack / Quickbar column.
        float scaleRefW = (framing == ContainerFramingMode.IMMERSIVE_RIGHT && catalogOpen)
            ? Math.max(baseTotalW, BASE_LEFT_W + BASE_WING_GAP + BASE_RIGHT_W)
            : baseTotalW;
        float s = Math.min(1.0f, Math.min(availW / scaleRefW, availH / baseTotalH));
        s = Math.max(0.58f, s);

        float headerH = snap(BASE_HEADER_H * s);
        float headerGap = snap(BASE_HEADER_GAP * s);
        float leftW = snap(baseLeftWidth * s);
        float wingGap = snap(baseGap * s);
        float rightW = snap(BASE_RIGHT_W * s);
        float wingH = snap(BASE_WING_H * s);

        float totalW = (showLeftWing && showRightWing)
            ? (leftW + wingGap + rightW)
            : (showLeftWing ? leftW : rightW);
        float totalH = headerH + headerGap + wingH;

        float originX;
        if (framing == ContainerFramingMode.IMMERSIVE_RIGHT) {
            float defaultMarginRight = Math.max(22f, Math.min(44f, safeW * 0.036f));
            float marginRight = rightReserve > 0f
                ? Math.max(defaultMarginRight, rightReserve)
                : defaultMarginRight;
            originX = snap(Math.max(marginX, safeW - marginRight - totalW));
        } else {
            float centeredX = snap((safeW - totalW) * 0.5f);
            if (rightReserve > 0f && centeredX + totalW > safeW - rightReserve) {
                originX = snap(Math.max(marginX, safeW - rightReserve - totalW));
            } else {
                originX = centeredX;
            }
        }
        float originY = snap((safeH - totalH) * 0.5f);

        Rect studioBounds = new Rect(originX, originY, totalW, totalH);
        Rect headerRect = new Rect(originX, originY, totalW, headerH);

        float toggleW = snap(112f * s);
        float toggleH = snap(32f * s);
        Rect headerCatalogToggleRect = new Rect(
            headerRect.right() - toggleW,
            headerRect.y() + snap((headerH - toggleH) * 0.5f),
            toggleW,
            toggleH
        );

        float wingsTop = originY + headerH + headerGap;
        Rect leftWingRect = showLeftWing
            ? new Rect(originX, wingsTop, leftW, wingH)
            : Rect.ZERO;
        float rightWingX = (showLeftWing && showRightWing) ? (originX + leftW + wingGap) : originX;
        Rect rightWingRect = showRightWing
            ? new Rect(rightWingX, wingsTop, rightW, wingH)
            : Rect.ZERO;

        // ---- Left Wing: Top Mode Bar + Heroic 3D Character Stage OR Pluggable Side Catalog ----
        float modeBarH = snap(38f * s);
        Rect leftModeEquipTabRect = Rect.ZERO;
        Rect leftModeCatalogTabRect = Rect.ZERO;
        Rect leftCloseCatalogRect = Rect.ZERO;
        if (showLeftWing) {
            if (inventory && !compactRail) {
                float halfW = snap(leftW * 0.5f);
                leftModeEquipTabRect = new Rect(leftWingRect.x(), leftWingRect.y(), halfW, modeBarH);
                leftModeCatalogTabRect = new Rect(leftWingRect.x() + halfW, leftWingRect.y(), leftW - halfW, modeBarH);
            } else if (!compactRail) {
                float closeSz = snap(28f * s);
                leftCloseCatalogRect = new Rect(
                    leftWingRect.right() - snap(10f * s) - closeSz,
                    leftWingRect.y() + snap((modeBarH - closeSz) * 0.5f),
                    closeSz,
                    closeSz
                );
            }
        }

        // Character & Flanking Equipment Rig (active in Survival Inventory when Recipe Book is closed).
        Rect characterStageRect = Rect.ZERO;
        Rect characterPedestalRect = Rect.ZERO;
        Rect vitalsStripRect = Rect.ZERO;
        List<Rect> armorSlotRects = new ArrayList<>(4);
        Rect offhandSlotRect = Rect.ZERO;
        if (showLeftWing && inventory) {
            if (compactRail) {
                // Streamlined right-docked Equipment Rail: 4 Armor sockets + divider + Offhand
                // socket + compact vitals badge, omitting the duplicate 2D paper doll because the
                // live 3D crouched player occupies the open left showcase stage.
                float topPad = snap(34f * s);
                float vitalsH = snap(74f * s);
                float vitalsPadX = snap(8f * s);
                float vitalsBottomPad = snap(10f * s);
                vitalsStripRect = new Rect(
                    leftWingRect.x() + vitalsPadX,
                    leftWingRect.bottom() - vitalsBottomPad - vitalsH,
                    leftW - vitalsPadX * 2f,
                    vitalsH
                );

                float armorSize = snap(BASE_ARMOR_SLOT * s);
                float armorGap = snap(12f * s);
                float offhandSize = snap(BASE_OFFHAND_SLOT * s);
                float dividerGap = snap(24f * s);
                float stackTotalH = armorSize * 4f + armorGap * 3f + dividerGap + offhandSize;
                float availRailH = Math.max(stackTotalH, vitalsStripRect.y() - snap(10f * s) - (leftWingRect.y() + topPad));
                float startY = leftWingRect.y() + topPad + snap((availRailH - stackTotalH) * 0.5f);
                float armorX = leftWingRect.x() + snap((leftW - armorSize) * 0.5f);
                for (int i = 0; i < 4; i++) {
                    armorSlotRects.add(new Rect(armorX, startY + i * (armorSize + armorGap), armorSize, armorSize));
                }
                float offhandX = leftWingRect.x() + snap((leftW - offhandSize) * 0.5f);
                float offhandY = startY + armorSize * 4f + armorGap * 3f + dividerGap;
                offhandSlotRect = new Rect(offhandX, offhandY, offhandSize, offhandSize);
            } else {
                float stageTop = leftWingRect.y() + modeBarH + snap(10f * s);
                float vitalsH = snap(86f * s);
                float vitalsPadX = snap(14f * s);
                float vitalsBottomPad = snap(14f * s);
                vitalsStripRect = new Rect(
                    leftWingRect.x() + vitalsPadX,
                    leftWingRect.bottom() - vitalsBottomPad - vitalsH,
                    leftW - vitalsPadX * 2f,
                    vitalsH
                );

                float stageAvailH = Math.max(80f, vitalsStripRect.y() - snap(12f * s) - stageTop);
                float armorSize = snap(BASE_ARMOR_SLOT * s);
                float armorGap = snap(14f * s);
                float armorX = leftWingRect.x() + snap(18f * s);
                float armorTotalH = armorSize * 4f + armorGap * 3f;
                float armorStartY = stageTop + snap((stageAvailH - armorTotalH) * 0.5f);
                for (int i = 0; i < 4; i++) {
                    armorSlotRects.add(new Rect(armorX, armorStartY + i * (armorSize + armorGap), armorSize, armorSize));
                }

                float offhandSize = snap(BASE_OFFHAND_SLOT * s);
                float offhandX = leftWingRect.right() - snap(18f * s) - offhandSize;
                float offhandY = stageTop + stageAvailH - offhandSize - snap(32f * s);
                offhandSlotRect = new Rect(offhandX, offhandY, offhandSize, offhandSize);

                float charX = armorX + armorSize + snap(14f * s);
                float charW = Math.max(60f, offhandX - snap(12f * s) - charX);
                float charH = stageAvailH - snap(8f * s);
                characterStageRect = new Rect(charX, stageTop, charW, charH);

                float pedW = Math.min(charW - snap(12f * s), snap(184f * s));
                float pedH = snap(14f * s);
                characterPedestalRect = new Rect(
                    charX + snap((charW - pedW) * 0.5f),
                    characterStageRect.bottom() - pedH,
                    pedW,
                    pedH
                );
            }
        } else {
            for (int i = 0; i < 4; i++) {
                armorSlotRects.add(Rect.ZERO);
            }
        }

        // Pluggable Side Catalog inside Left Wing (full height, horizontal top tabs, spacious 5x4 cards).
        List<Rect> catalogTabRects = new ArrayList<>(tabCount);
        Rect catalogSearchRect = Rect.ZERO;
        Rect catalogFilterRect = Rect.ZERO;
        List<Rect> catalogTileRects = new ArrayList<>(RECIPE_TILE_COUNT);
        Rect catalogPrevRect = Rect.ZERO;
        Rect catalogNextRect = Rect.ZERO;
        Rect catalogFooterRect = Rect.ZERO;
        if (showLeftWing && catalogOpen) {
            float padX = snap(14f * s);
            float innerW = leftW - padX * 2f;
            float tabY = leftWingRect.y() + modeBarH + snap(10f * s);
            float tabH = snap(40f * s);
            float tabGap = snap(5f * s);
            float tabW = snap((innerW - tabGap * (tabCount - 1)) / tabCount);
            for (int i = 0; i < tabCount; i++) {
                float tx = leftWingRect.x() + padX + i * (tabW + tabGap);
                float w = (i == tabCount - 1) ? (leftWingRect.right() - padX - tx) : tabW;
                catalogTabRects.add(new Rect(tx, tabY, w, tabH));
            }

            float toolbarY = tabY + tabH + snap(10f * s);
            float toolbarH = snap(34f * s);
            float filterW = snap(68f * s);
            float toolbarGap = snap(8f * s);
            catalogSearchRect = new Rect(leftWingRect.x() + padX, toolbarY, innerW - filterW - toolbarGap, toolbarH);
            catalogFilterRect = new Rect(catalogSearchRect.right() + toolbarGap, toolbarY, filterW, toolbarH);

            float footerH = snap(38f * s);
            catalogFooterRect = new Rect(
                leftWingRect.x() + padX,
                leftWingRect.bottom() - snap(12f * s) - footerH,
                innerW,
                footerH
            );
            float pageBtnW = snap(36f * s);
            float pageBtnH = snap(30f * s);
            float pageBtnY = catalogFooterRect.y() + snap((footerH - pageBtnH) * 0.5f);
            catalogPrevRect = new Rect(catalogFooterRect.x(), pageBtnY, pageBtnW, pageBtnH);
            catalogNextRect = new Rect(catalogFooterRect.right() - pageBtnW, pageBtnY, pageBtnW, pageBtnH);

            float gridTop = toolbarY + toolbarH + snap(12f * s);
            float gridAvailH = Math.max(80f, catalogFooterRect.y() - snap(12f * s) - gridTop);
            float tileGap = snap(10f * s);
            float maxTileW = (innerW - tileGap * (RECIPE_COLS - 1)) / RECIPE_COLS;
            float maxTileH = (gridAvailH - tileGap * (RECIPE_ROWS - 1)) / RECIPE_ROWS;
            float tileSz = snap(Math.min(58f * s, Math.min(maxTileW, maxTileH)));
            float gridW = tileSz * RECIPE_COLS + tileGap * (RECIPE_COLS - 1);
            float gridH = tileSz * RECIPE_ROWS + tileGap * (RECIPE_ROWS - 1);
            float gridX = leftWingRect.x() + snap((leftW - gridW) * 0.5f);
            float gridY = gridTop + snap((gridAvailH - gridH) * 0.5f);

            for (int r = 0; r < RECIPE_ROWS; r++) {
                for (int c = 0; c < RECIPE_COLS; c++) {
                    catalogTileRects.add(new Rect(
                        gridX + c * (tileSz + tileGap),
                        gridY + r * (tileSz + tileGap),
                        tileSz,
                        tileSz
                    ));
                }
            }
        } else {
            for (int i = 0; i < RECIPE_TILE_COUNT; i++) {
                catalogTileRects.add(Rect.ZERO);
            }
        }

        // ---- Right Wing: 3 Separated Floating Architectural Modules ----
        Rect workstationCardRect = Rect.ZERO;
        Rect quickWorkbenchLeftRect = Rect.ZERO;
        Rect statusEffectsBayRect = Rect.ZERO;
        Rect craftMatRect = Rect.ZERO;
        List<Rect> craftInputRects = new ArrayList<>(inventory ? 4 : 9);
        Rect craftArrowRect = Rect.ZERO;
        Rect craftResultRect = Rect.ZERO;
        Rect craftResultInfoRect = Rect.ZERO;

        Rect backpackCardRect = Rect.ZERO;
        Rect backpackCapacityBarRect = Rect.ZERO;
        List<Rect> backpackSlotRects = new ArrayList<>(27);

        Rect quickbarCardRect = Rect.ZERO;
        List<Rect> hotbarSlotRects = new ArrayList<>(9);

        if (showRightWing) {
            float slotSz = snap(BASE_SLOT * s);
            float slotGap = snap(BASE_SLOT_GAP * s);
            float row9W = slotSz * 9f + slotGap * 8f;
            float gridPadX = snap((rightW - row9W) * 0.5f);

            float mod1H;
            float gap12;
            float mod2H;
            float gap23;
            float mod3H;
            if (inventory) {
                mod1H = snap(162f * s);
                gap12 = snap(16f * s);
                mod2H = snap(222f * s);
                gap23 = snap(18f * s);
                mod3H = wingH - mod1H - gap12 - mod2H - gap23;
            } else {
                mod1H = snap(214f * s);
                gap12 = snap(12f * s);
                mod2H = snap(198f * s);
                gap23 = snap(12f * s);
                mod3H = wingH - mod1H - gap12 - mod2H - gap23;
            }

            workstationCardRect = new Rect(rightWingRect.x(), rightWingRect.y(), rightW, mod1H);
            backpackCardRect = new Rect(rightWingRect.x(), workstationCardRect.bottom() + gap12, rightW, mod2H);
            quickbarCardRect = new Rect(rightWingRect.x(), backpackCardRect.bottom() + gap23, rightW, mod3H);

            if (inventory) {
                if (showEffectsSplit) {
                    // Module 1 Split: Left = 2x2 Quick Workbench, Right = Active Status Effects bay
                    float splitW = snap(264f * s);
                    quickWorkbenchLeftRect = new Rect(workstationCardRect.x(), workstationCardRect.y(), splitW, mod1H);
                    statusEffectsBayRect = new Rect(
                        workstationCardRect.x() + splitW,
                        workstationCardRect.y(),
                        rightW - splitW,
                        mod1H
                    );

                    float craftGap = snap(5f * s);
                    float grid2Size = slotSz * 2f + craftGap;
                    float craftX = quickWorkbenchLeftRect.x() + snap(20f * s);
                    float craftY = quickWorkbenchLeftRect.y() + snap(48f * s);
                    float matPad = snap(6f * s);
                    craftMatRect = new Rect(craftX - matPad, craftY - matPad, grid2Size + matPad * 2f, grid2Size + matPad * 2f);
                    for (int r = 0; r < 2; r++) {
                        for (int c = 0; c < 2; c++) {
                            craftInputRects.add(new Rect(
                                craftX + c * (slotSz + craftGap),
                                craftY + r * (slotSz + craftGap),
                                slotSz,
                                slotSz
                            ));
                        }
                    }
                    float arrowW = snap(42f * s);
                    float arrowH = snap(18f * s);
                    float pedSz = snap(60f * s);
                    craftArrowRect = new Rect(
                        craftX + grid2Size + snap(12f * s),
                        craftY + snap((grid2Size - arrowH) * 0.5f),
                        arrowW,
                        arrowH
                    );
                    craftResultRect = new Rect(
                        craftArrowRect.right() + snap(12f * s),
                        craftY + snap((grid2Size - pedSz) * 0.5f),
                        pedSz,
                        pedSz
                    );
                } else {
                    // Full-Width Calm Quick Workbench Studio when no status effects are active
                    quickWorkbenchLeftRect = workstationCardRect;
                    statusEffectsBayRect = Rect.ZERO;

                    float craftGap = snap(6f * s);
                    float grid2Size = slotSz * 2f + craftGap;
                    float craftX = workstationCardRect.x() + gridPadX + snap(8f * s);
                    float craftY = workstationCardRect.y() + snap(48f * s);
                    float matPad = snap(8f * s);
                    craftMatRect = new Rect(craftX - matPad, craftY - matPad, grid2Size + matPad * 2f, grid2Size + matPad * 2f);
                    for (int r = 0; r < 2; r++) {
                        for (int c = 0; c < 2; c++) {
                            craftInputRects.add(new Rect(
                                craftX + c * (slotSz + craftGap),
                                craftY + r * (slotSz + craftGap),
                                slotSz,
                                slotSz
                            ));
                        }
                    }
                    float arrowW = snap(48f * s);
                    float arrowH = snap(19f * s);
                    float pedSz = snap(62f * s);
                    craftArrowRect = new Rect(
                        craftMatRect.right() + snap(16f * s),
                        craftY + snap((grid2Size - arrowH) * 0.5f),
                        arrowW,
                        arrowH
                    );
                    craftResultRect = new Rect(
                        craftArrowRect.right() + snap(16f * s),
                        craftY + snap((grid2Size - pedSz) * 0.5f),
                        pedSz,
                        pedSz
                    );
                    float infoX = craftResultRect.right() + snap(18f * s);
                    float infoW = Math.max(80f, workstationCardRect.right() - gridPadX - infoX);
                    craftResultInfoRect = new Rect(infoX, craftY, infoW, grid2Size);
                }
            } else {
                // Crafting Table Module 1: Carpenter's 3x3 Drafting Mat -> Flow Arrow -> Heroic 68x68 Output Pedestal + Result Readout
                float craftGap = snap(5f * s);
                float grid3Size = slotSz * 3f + craftGap * 2f;
                float matPadLeft = snap(18f * s);
                float matPadTop = snap(15f * s);
                float matPadRight = snap(9f * s);
                float matPadBot = snap(9f * s);
                float craftX = workstationCardRect.x() + gridPadX + matPadLeft;
                float craftY = workstationCardRect.y() + snap(51f * s);
                craftMatRect = new Rect(
                    craftX - matPadLeft,
                    craftY - matPadTop,
                    grid3Size + matPadLeft + matPadRight,
                    grid3Size + matPadTop + matPadBot
                );
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        craftInputRects.add(new Rect(
                            craftX + c * (slotSz + craftGap),
                            craftY + r * (slotSz + craftGap),
                            slotSz,
                            slotSz
                        ));
                    }
                }
                float arrowW = snap(52f * s);
                float arrowH = snap(20f * s);
                float pedSz = snap(68f * s);
                craftArrowRect = new Rect(
                    craftMatRect.right() + snap(16f * s),
                    craftY + snap((grid3Size - arrowH) * 0.5f),
                    arrowW,
                    arrowH
                );
                craftResultRect = new Rect(
                    craftArrowRect.right() + snap(16f * s),
                    craftY + snap((grid3Size - pedSz) * 0.5f),
                    pedSz,
                    pedSz
                );
                float infoX = craftResultRect.right() + snap(16f * s);
                float infoW = Math.max(40f, workstationCardRect.right() - gridPadX - infoX);
                craftResultInfoRect = new Rect(infoX, craftResultRect.y(), infoW, pedSz);
            }

            // Module 2: 3x9 Backpack Grid + Capacity Progress Bar
            float capBarW = snap(74f * s);
            float capBarH = snap(4f * s);
            backpackCapacityBarRect = new Rect(
                backpackCardRect.right() - gridPadX - capBarW,
                backpackCardRect.y() + snap(18f * s),
                capBarW,
                capBarH
            );
            float bagGapY = snap((inventory ? 6f : 5f) * s);
            float bagGridH = slotSz * 3f + bagGapY * 2f;
            float bagStartX = backpackCardRect.x() + gridPadX;
            float bagHeaderH = snap((inventory ? 36f : 32f) * s);
            float bagStartY = backpackCardRect.y() + bagHeaderH
                + snap((backpackCardRect.height() - bagHeaderH - bagGridH) * 0.5f);
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 9; c++) {
                    backpackSlotRects.add(new Rect(
                        bagStartX + c * (slotSz + slotGap),
                        bagStartY + r * (slotSz + bagGapY),
                        slotSz,
                        slotSz
                    ));
                }
            }

            // Module 3: 1x9 Floating Quickbar Dock (0.0px column-aligned with Backpack above!)
            float barHeaderH = snap((inventory ? 26f : 22f) * s);
            float barStartY = quickbarCardRect.y() + barHeaderH
                + snap((quickbarCardRect.height() - barHeaderH - slotSz) * 0.45f);
            for (int c = 0; c < 9; c++) {
                hotbarSlotRects.add(new Rect(
                    bagStartX + c * (slotSz + slotGap),
                    barStartY,
                    slotSz,
                    slotSz
                ));
            }
        } else {
            int craftCount = inventory ? 4 : 9;
            for (int i = 0; i < craftCount; i++) {
                craftInputRects.add(Rect.ZERO);
            }
            for (int i = 0; i < 27; i++) {
                backpackSlotRects.add(Rect.ZERO);
            }
            for (int i = 0; i < 9; i++) {
                hotbarSlotRects.add(Rect.ZERO);
            }
        }

        return new SpatialContainerLayout(
            kind,
            safeW,
            safeH,
            s,
            catalogOpen,
            showEffectsSplit,
            narrowCollapse,
            showLeftWing,
            showRightWing,
            framing,
            compactRail,
            studioBounds,
            headerRect,
            headerCatalogToggleRect,
            leftWingRect,
            leftModeEquipTabRect,
            leftModeCatalogTabRect,
            leftCloseCatalogRect,
            characterStageRect,
            characterPedestalRect,
            vitalsStripRect,
            armorSlotRects,
            offhandSlotRect,
            workstationCardRect,
            quickWorkbenchLeftRect,
            statusEffectsBayRect,
            craftMatRect,
            craftInputRects,
            craftArrowRect,
            craftResultRect,
            craftResultInfoRect,
            backpackCardRect,
            backpackCapacityBarRect,
            backpackSlotRects,
            quickbarCardRect,
            hotbarSlotRects,
            catalogTabRects,
            catalogSearchRect,
            catalogFilterRect,
            catalogTileRects,
            catalogPrevRect,
            catalogNextRect,
            catalogFooterRect
        );
    }

    /**
     * Parametric spatial chassis solver shared across Batch 2–6 storage containers, smelting &amp;
     * brewing stations, equipment forges, specialty workstations, merchant, and mount screens.
     */
    public static SpatialContainerLayout solveForStation(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        boolean catalogOpen,
        int visibleCatalogTabCount,
        boolean hasLeftStationWing,
        float baseLeftW,
        float baseRightW,
        float baseWorkstationH,
        float baseBackpackH,
        float baseQuickbarH,
        float baseModuleGap,
        float baseSlotSize,
        float baseSlotGap,
        float baseBagRowGap
    ) {
        float safeW = Math.max(320f, viewportW);
        float safeH = Math.max(240f, viewportH);
        int tabCount = Math.max(1, Math.min(6, visibleCatalogTabCount));

        boolean dualWingRequested = hasLeftStationWing || catalogOpen;
        boolean narrowCollapse = dualWingRequested && safeW < 760f && catalogOpen;
        boolean showLeftWing = dualWingRequested && (!narrowCollapse || catalogOpen);
        boolean showRightWing = !narrowCollapse;

        float resolvedLeftW = baseLeftW > 0f ? baseLeftW : BASE_LEFT_W;
        float resolvedRightW = baseRightW > 0f ? baseRightW : BASE_RIGHT_W;
        float baseWingH = baseWorkstationH + baseModuleGap + baseBackpackH + baseModuleGap + baseQuickbarH;

        float baseTotalW = (showLeftWing && showRightWing)
            ? (resolvedLeftW + BASE_WING_GAP + resolvedRightW)
            : (showLeftWing ? resolvedLeftW : resolvedRightW);
        float baseTotalH = BASE_HEADER_H + BASE_HEADER_GAP + baseWingH;

        float marginX = Math.max(18f, Math.min(48f, safeW * 0.04f));
        float marginY = Math.max(12f, Math.min(36f, safeH * 0.035f));
        float availW = Math.max(280f, safeW - marginX * 2f);
        float availH = Math.max(200f, safeH - marginY * 2f);

        float s = Math.min(1.0f, Math.min(availW / baseTotalW, availH / baseTotalH));
        s = Math.max(0.52f, s);

        float headerH = snap(BASE_HEADER_H * s);
        float headerGap = snap(BASE_HEADER_GAP * s);
        float leftW = snap(resolvedLeftW * s);
        float wingGap = snap(BASE_WING_GAP * s);
        float rightW = snap(resolvedRightW * s);
        float wingH = snap(baseWingH * s);

        float totalW = (showLeftWing && showRightWing)
            ? (leftW + wingGap + rightW)
            : (showLeftWing ? leftW : rightW);
        float totalH = headerH + headerGap + wingH;

        float originX = snap((safeW - totalW) * 0.5f);
        float originY = snap((safeH - totalH) * 0.5f);

        Rect studioBounds = new Rect(originX, originY, totalW, totalH);
        Rect headerRect = new Rect(originX, originY, totalW, headerH);

        float toggleW = snap(112f * s);
        float toggleH = snap(32f * s);
        Rect headerCatalogToggleRect = new Rect(
            headerRect.right() - toggleW,
            headerRect.y() + snap((headerH - toggleH) * 0.5f),
            toggleW,
            toggleH
        );

        float wingsTop = originY + headerH + headerGap;
        Rect leftWingRect = showLeftWing
            ? new Rect(originX, wingsTop, leftW, wingH)
            : Rect.ZERO;
        float rightWingX = (showLeftWing && showRightWing) ? (originX + leftW + wingGap) : originX;
        Rect rightWingRect = showRightWing
            ? new Rect(rightWingX, wingsTop, rightW, wingH)
            : Rect.ZERO;

        float modeBarH = snap(38f * s);
        Rect leftCloseCatalogRect = Rect.ZERO;
        List<Rect> catalogTabRects = new ArrayList<>(tabCount);
        Rect catalogSearchRect = Rect.ZERO;
        Rect catalogFilterRect = Rect.ZERO;
        List<Rect> catalogTileRects = new ArrayList<>(RECIPE_TILE_COUNT);
        Rect catalogPrevRect = Rect.ZERO;
        Rect catalogNextRect = Rect.ZERO;
        Rect catalogFooterRect = Rect.ZERO;

        if (showLeftWing && catalogOpen) {
            float closeSz = snap(28f * s);
            leftCloseCatalogRect = new Rect(
                leftWingRect.right() - closeSz - snap(8f * s),
                leftWingRect.y() + snap((modeBarH - closeSz) * 0.5f),
                closeSz,
                closeSz
            );

            float padX = snap(14f * s);
            float innerW = leftW - padX * 2f;
            float tabY = leftWingRect.y() + modeBarH + snap(10f * s);
            float tabH = snap(40f * s);
            float tabGap = snap(5f * s);
            float tabW = snap((innerW - tabGap * (tabCount - 1)) / tabCount);
            for (int i = 0; i < tabCount; i++) {
                float tx = leftWingRect.x() + padX + i * (tabW + tabGap);
                float w = (i == tabCount - 1) ? (leftWingRect.right() - padX - tx) : tabW;
                catalogTabRects.add(new Rect(tx, tabY, w, tabH));
            }

            float toolbarY = tabY + tabH + snap(10f * s);
            float toolbarH = snap(34f * s);
            float filterW = snap(68f * s);
            float toolbarGap = snap(8f * s);
            catalogSearchRect = new Rect(leftWingRect.x() + padX, toolbarY, innerW - filterW - toolbarGap, toolbarH);
            catalogFilterRect = new Rect(catalogSearchRect.right() + toolbarGap, toolbarY, filterW, toolbarH);

            float footerH = snap(38f * s);
            catalogFooterRect = new Rect(
                leftWingRect.x() + padX,
                leftWingRect.bottom() - snap(12f * s) - footerH,
                innerW,
                footerH
            );
            float pageBtnW = snap(36f * s);
            float pageBtnH = snap(30f * s);
            float pageBtnY = catalogFooterRect.y() + snap((footerH - pageBtnH) * 0.5f);
            catalogPrevRect = new Rect(catalogFooterRect.x(), pageBtnY, pageBtnW, pageBtnH);
            catalogNextRect = new Rect(catalogFooterRect.right() - pageBtnW, pageBtnY, pageBtnW, pageBtnH);

            float gridTop = toolbarY + toolbarH + snap(12f * s);
            float gridAvailH = Math.max(80f, catalogFooterRect.y() - snap(12f * s) - gridTop);
            float tileGap = snap(10f * s);
            float maxTileW = (innerW - tileGap * (RECIPE_COLS - 1)) / RECIPE_COLS;
            float maxTileH = (gridAvailH - tileGap * (RECIPE_ROWS - 1)) / RECIPE_ROWS;
            float tileSz = snap(Math.min(58f * s, Math.min(maxTileW, maxTileH)));
            float gridW = tileSz * RECIPE_COLS + tileGap * (RECIPE_COLS - 1);
            float gridH = tileSz * RECIPE_ROWS + tileGap * (RECIPE_ROWS - 1);
            float gridX = leftWingRect.x() + snap((leftW - gridW) * 0.5f);
            float gridY = gridTop + snap((gridAvailH - gridH) * 0.5f);

            for (int r = 0; r < RECIPE_ROWS; r++) {
                for (int c = 0; c < RECIPE_COLS; c++) {
                    catalogTileRects.add(new Rect(
                        gridX + c * (tileSz + tileGap),
                        gridY + r * (tileSz + tileGap),
                        tileSz,
                        tileSz
                    ));
                }
            }
        } else {
            for (int i = 0; i < RECIPE_TILE_COUNT; i++) {
                catalogTileRects.add(Rect.ZERO);
            }
        }

        Rect workstationCardRect = Rect.ZERO;
        Rect backpackCardRect = Rect.ZERO;
        Rect backpackCapacityBarRect = Rect.ZERO;
        List<Rect> backpackSlotRects = new ArrayList<>(27);
        Rect quickbarCardRect = Rect.ZERO;
        List<Rect> hotbarSlotRects = new ArrayList<>(9);

        if (showRightWing) {
            float slotSz = snap(baseSlotSize * s);
            float slotGap = snap(baseSlotGap * s);
            float row9W = slotSz * 9f + slotGap * 8f;
            float gridPadX = snap((rightW - row9W) * 0.5f);

            float modGap = snap(baseModuleGap * s);
            float mod1H = snap(baseWorkstationH * s);
            float mod2H = snap(baseBackpackH * s);
            float mod3H = Math.max(snap(baseQuickbarH * s), wingH - mod1H - modGap - mod2H - modGap);

            workstationCardRect = new Rect(rightWingRect.x(), rightWingRect.y(), rightW, mod1H);
            backpackCardRect = new Rect(rightWingRect.x(), workstationCardRect.bottom() + modGap, rightW, mod2H);
            quickbarCardRect = new Rect(rightWingRect.x(), backpackCardRect.bottom() + modGap, rightW, mod3H);

            float capBarW = snap(74f * s);
            float capBarH = snap(4f * s);
            backpackCapacityBarRect = new Rect(
                backpackCardRect.right() - gridPadX - capBarW,
                backpackCardRect.y() + snap(16f * s),
                capBarW,
                capBarH
            );
            float bagGapY = snap(baseBagRowGap * s);
            float bagGridH = slotSz * 3f + bagGapY * 2f;
            float bagStartX = backpackCardRect.x() + gridPadX;
            float bagHeaderH = snap(30f * s);
            float bagStartY = backpackCardRect.y() + bagHeaderH
                + snap((backpackCardRect.height() - bagHeaderH - bagGridH) * 0.5f);
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 9; c++) {
                    backpackSlotRects.add(new Rect(
                        bagStartX + c * (slotSz + slotGap),
                        bagStartY + r * (slotSz + bagGapY),
                        slotSz,
                        slotSz
                    ));
                }
            }

            float barHeaderH = snap(20f * s);
            float barStartY = quickbarCardRect.y() + barHeaderH
                + snap((quickbarCardRect.height() - barHeaderH - slotSz) * 0.45f);
            for (int c = 0; c < 9; c++) {
                hotbarSlotRects.add(new Rect(
                    bagStartX + c * (slotSz + slotGap),
                    barStartY,
                    slotSz,
                    slotSz
                ));
            }
        } else {
            for (int i = 0; i < 27; i++) {
                backpackSlotRects.add(Rect.ZERO);
            }
            for (int i = 0; i < 9; i++) {
                hotbarSlotRects.add(Rect.ZERO);
            }
        }

        List<Rect> emptyArmor = List.of(Rect.ZERO, Rect.ZERO, Rect.ZERO, Rect.ZERO);
        return new SpatialContainerLayout(
            kind,
            safeW,
            safeH,
            s,
            catalogOpen,
            false,
            narrowCollapse,
            showLeftWing,
            showRightWing,
            ContainerFramingMode.CENTERED,
            false,
            studioBounds,
            headerRect,
            headerCatalogToggleRect,
            leftWingRect,
            Rect.ZERO,
            Rect.ZERO,
            leftCloseCatalogRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            emptyArmor,
            Rect.ZERO,
            workstationCardRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            backpackCardRect,
            backpackCapacityBarRect,
            backpackSlotRects,
            quickbarCardRect,
            hotbarSlotRects,
            catalogTabRects,
            catalogSearchRect,
            catalogFilterRect,
            catalogTileRects,
            catalogPrevRect,
            catalogNextRect,
            catalogFooterRect
        );
    }

    /**
     * Full-canvas spatial chassis solver for bespoke multi-zone screens such as Creative Mode.
     */
    public static SpatialContainerLayout solveCustomStudio(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        float baseTotalW,
        float baseContentH
    ) {
        return solveCreativeStudio(viewportW, viewportH, kind, 0f, baseTotalW, baseContentH, 0f, 0f, 44f, 6f, 0f);
    }

    /**
     * Full-canvas spatial studio solver for Creative Mode: frameless top editorial bar, full-height
     * left category navigation rail, right main content card, and a separated 1x9 floating Quickbar
     * dock column-aligned with the 9-column catalog and survival backpack grids.
     */
    public static SpatialContainerLayout solveCreativeStudio(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        float baseLeftW,
        float baseRightW,
        float baseMainH,
        float baseQuickbarH,
        float baseModuleGap,
        float baseSlotSize,
        float baseSlotGap,
        float baseGridPadLeft
    ) {
        return solveCreativeStudio(
            viewportW,
            viewportH,
            kind,
            baseLeftW,
            baseRightW,
            baseMainH,
            baseQuickbarH,
            baseModuleGap,
            baseSlotSize,
            baseSlotGap,
            baseGridPadLeft,
            0f
        );
    }

    public static SpatialContainerLayout solveCreativeStudio(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        float baseLeftW,
        float baseRightW,
        float baseMainH,
        float baseQuickbarH,
        float baseModuleGap,
        float baseSlotSize,
        float baseSlotGap,
        float baseGridPadLeft,
        float reservedRightLogical
    ) {
        float safeW = Math.max(320f, viewportW);
        float safeH = Math.max(240f, viewportH);
        float rightReserve = Math.max(0f, reservedRightLogical);
        boolean hasLeft = baseLeftW > 0f;
        boolean hasQuickbar = baseQuickbarH > 0f;
        float baseWingGap = hasLeft ? 20f : 0f;
        float baseTotalW = baseLeftW + baseWingGap + baseRightW;
        float baseContentH = baseMainH + (hasQuickbar ? (baseModuleGap + baseQuickbarH) : 0f);
        float baseTotalH = BASE_HEADER_H + BASE_HEADER_GAP + baseContentH;

        float marginX = Math.max(16f, Math.min(44f, safeW * 0.035f));
        float effectiveRightMargin = rightReserve > 0f ? Math.max(marginX, rightReserve) : marginX;
        float marginY = Math.max(12f, Math.min(34f, safeH * 0.03f));
        float availW = Math.max(280f, safeW - marginX - effectiveRightMargin);
        float availH = Math.max(200f, safeH - marginY * 2f);

        float s = Math.min(1.0f, Math.min(availW / baseTotalW, availH / baseTotalH));
        s = Math.max(0.54f, s);

        float headerH = snap(BASE_HEADER_H * s);
        float headerGap = snap(BASE_HEADER_GAP * s);
        float leftW = hasLeft ? snap(baseLeftW * s) : 0f;
        float wingGap = hasLeft ? snap(baseWingGap * s) : 0f;
        float rightW = snap(baseRightW * s);
        float totalW = leftW + wingGap + rightW;
        float contentH = snap(baseContentH * s);
        float totalH = headerH + headerGap + contentH;
        float usableW = Math.max(totalW, safeW - (rightReserve > 0f ? effectiveRightMargin : 0f));
        float originX = rightReserve > 0f
            ? snap(marginX + Math.max(0f, (usableW - marginX - totalW) * 0.5f))
            : snap((safeW - totalW) * 0.5f);
        float originY = snap((safeH - totalH) * 0.5f);

        Rect studioBounds = new Rect(originX, originY, totalW, totalH);
        Rect headerRect = new Rect(originX, originY, totalW, headerH);
        float wingsTop = originY + headerH + headerGap;
        Rect leftWingRect = hasLeft ? new Rect(originX, wingsTop, leftW, contentH) : Rect.ZERO;
        float rightX = originX + leftW + wingGap;

        float modGap = hasQuickbar ? snap(baseModuleGap * s) : 0f;
        float mainH = hasQuickbar ? snap(baseMainH * s) : contentH;
        float quickbarH = hasQuickbar ? Math.max(snap(baseQuickbarH * s), contentH - mainH - modGap) : 0f;
        Rect mainCardRect = new Rect(rightX, wingsTop, rightW, mainH);
        Rect quickbarCardRect = hasQuickbar
            ? new Rect(rightX, mainCardRect.bottom() + modGap, rightW, quickbarH)
            : Rect.ZERO;

        List<Rect> hotbarSlotRects = new ArrayList<>(hasQuickbar ? 9 : 0);
        if (hasQuickbar) {
            float slotSz = snap(baseSlotSize * s);
            float slotGap = snap(baseSlotGap * s);
            float row9W = slotSz * 9f + slotGap * 8f;
            float startX = baseGridPadLeft > 0f
                ? (quickbarCardRect.x() + snap(baseGridPadLeft * s))
                : (quickbarCardRect.x() + snap((rightW - row9W) * 0.5f));
            float barHeaderH = snap(20f * s);
            float barStartY = quickbarCardRect.y() + barHeaderH
                + snap((quickbarCardRect.height() - barHeaderH - slotSz) * 0.45f);
            for (int c = 0; c < 9; c++) {
                hotbarSlotRects.add(new Rect(startX + c * (slotSz + slotGap), barStartY, slotSz, slotSz));
            }
        }

        List<Rect> emptyArmor = List.of(Rect.ZERO, Rect.ZERO, Rect.ZERO, Rect.ZERO);
        List<Rect> emptyTiles = new ArrayList<>(RECIPE_TILE_COUNT);
        for (int i = 0; i < RECIPE_TILE_COUNT; i++) {
            emptyTiles.add(Rect.ZERO);
        }
        return new SpatialContainerLayout(
            kind,
            safeW,
            safeH,
            s,
            false,
            false,
            false,
            hasLeft,
            true,
            ContainerFramingMode.CENTERED,
            false,
            studioBounds,
            headerRect,
            Rect.ZERO,
            leftWingRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            emptyArmor,
            Rect.ZERO,
            mainCardRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            quickbarCardRect,
            hotbarSlotRects,
            List.of(),
            Rect.ZERO,
            Rect.ZERO,
            emptyTiles,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO
        );
    }

    public static Rect toGuiRect(Rect logicalRect) {
        if (logicalRect.isEmpty()) {
            return Rect.ZERO;
        }
        return new Rect(
            logicalRect.x() / LOGICAL_PER_GUI,
            logicalRect.y() / LOGICAL_PER_GUI,
            logicalRect.width() / LOGICAL_PER_GUI,
            logicalRect.height() / LOGICAL_PER_GUI
        );
    }

    private static float snap(float value) {
        return Math.round(value);
    }

    /**
     * Returns a framing-adjusted copy of this station layout anchored cleanly to the
     * right side when {@code requestedMode} is {@link ContainerFramingMode#IMMERSIVE_RIGHT} and
     * viewport width provides generous open space for the 3D character.
     */
    public SpatialContainerLayout withFraming(ContainerFramingMode requestedMode) {
        return withFraming(requestedMode, 0f);
    }

    /**
     * Returns a framing-adjusted copy of this layout honoring both immersive right-docking and any
     * optional right-edge dock reservation (such as a recipe/ingredient sidebar overlay).
     */
    public SpatialContainerLayout withFraming(
        ContainerFramingMode requestedMode,
        float extraRightMarginLogical
    ) {
        float rightReserve = Math.max(0f, extraRightMarginLogical);
        if (studioBounds.isEmpty()) {
            return this;
        }
        float marginX = Math.max(18f, Math.min(48f, viewportW * 0.04f));
        if (requestedMode != ContainerFramingMode.IMMERSIVE_RIGHT
            || viewportW < 820f
            || narrowCollapse
        ) {
            if (rightReserve > 0f && studioBounds.right() > viewportW - rightReserve) {
                float targetOriginX = snap(Math.max(marginX, viewportW - rightReserve - studioBounds.width()));
                float dx = targetOriginX - studioBounds.x();
                return translatedX(dx, framingMode);
            }
            return this;
        }
        float defaultMarginRight = Math.max(22f, Math.min(44f, viewportW * 0.036f));
        float marginRight = rightReserve > 0f
            ? Math.max(defaultMarginRight, rightReserve)
            : defaultMarginRight;
        if (viewportW - marginRight - studioBounds.width() < marginX) {
            if (rightReserve > 0f) {
                float dx = marginX - studioBounds.x();
                return translatedX(dx, ContainerFramingMode.IMMERSIVE_RIGHT);
            }
            return this;
        }
        float targetOriginX = snap(Math.max(marginX, viewportW - marginRight - studioBounds.width()));
        float dx = targetOriginX - studioBounds.x();
        return translatedX(dx, ContainerFramingMode.IMMERSIVE_RIGHT);
    }

    SpatialContainerLayout translatedX(float dx, ContainerFramingMode nextFramingMode) {
        if (Math.abs(dx) < 0.25f && framingMode == nextFramingMode) {
            return this;
        }
        return new SpatialContainerLayout(
            kind,
            viewportW,
            viewportH,
            scale,
            catalogOpen,
            hasStatusEffects,
            narrowCollapse,
            showLeftWing,
            showRightWing,
            nextFramingMode,
            compactEquipmentRail,
            shiftRectX(studioBounds, dx),
            shiftRectX(headerRect, dx),
            shiftRectX(headerCatalogToggleRect, dx),
            shiftRectX(leftWingRect, dx),
            shiftRectX(leftModeEquipTabRect, dx),
            shiftRectX(leftModeCatalogTabRect, dx),
            shiftRectX(leftCloseCatalogRect, dx),
            shiftRectX(characterStageRect, dx),
            shiftRectX(characterPedestalRect, dx),
            shiftRectX(vitalsStripRect, dx),
            shiftRectsX(armorSlotRects, dx),
            shiftRectX(offhandSlotRect, dx),
            shiftRectX(workstationCardRect, dx),
            shiftRectX(quickWorkbenchLeftRect, dx),
            shiftRectX(statusEffectsBayRect, dx),
            shiftRectX(craftMatRect, dx),
            shiftRectsX(craftInputRects, dx),
            shiftRectX(craftArrowRect, dx),
            shiftRectX(craftResultRect, dx),
            shiftRectX(craftResultInfoRect, dx),
            shiftRectX(backpackCardRect, dx),
            shiftRectX(backpackCapacityBarRect, dx),
            shiftRectsX(backpackSlotRects, dx),
            shiftRectX(quickbarCardRect, dx),
            shiftRectsX(hotbarSlotRects, dx),
            shiftRectsX(catalogTabRects, dx),
            shiftRectX(catalogSearchRect, dx),
            shiftRectX(catalogFilterRect, dx),
            shiftRectsX(catalogTileRects, dx),
            shiftRectX(catalogPrevRect, dx),
            shiftRectX(catalogNextRect, dx),
            shiftRectX(catalogFooterRect, dx)
        );
    }

    static Rect shiftRectX(Rect r, float dx) {
        if (r.isEmpty() || Math.abs(dx) < 0.001f) {
            return r;
        }
        return new Rect(r.x() + dx, r.y(), r.width(), r.height());
    }

    static List<Rect> shiftRectsX(List<Rect> list, float dx) {
        if (list.isEmpty() || Math.abs(dx) < 0.001f) {
            return list;
        }
        List<Rect> shifted = new ArrayList<>(list.size());
        for (Rect r : list) {
            shifted.add(shiftRectX(r, dx));
        }
        return shifted;
    }

    public ContainerKind kind() {
        return kind;
    }

    public float viewportW() {
        return viewportW;
    }

    public float viewportH() {
        return viewportH;
    }

    public float scale() {
        return scale;
    }

    public boolean catalogOpen() {
        return catalogOpen;
    }

    public boolean hasStatusEffects() {
        return hasStatusEffects;
    }

    public boolean narrowCollapse() {
        return narrowCollapse;
    }

    public boolean showLeftWing() {
        return showLeftWing;
    }

    public boolean showRightWing() {
        return showRightWing;
    }

    public ContainerFramingMode framingMode() {
        return framingMode;
    }

    public boolean compactEquipmentRail() {
        return compactEquipmentRail;
    }

    public Rect studioBounds() {
        return studioBounds;
    }

    public Rect headerRect() {
        return headerRect;
    }

    public Rect headerCatalogToggleRect() {
        return headerCatalogToggleRect;
    }

    public Rect leftWingRect() {
        return leftWingRect;
    }

    public Rect leftModeEquipTabRect() {
        return leftModeEquipTabRect;
    }

    public Rect leftModeCatalogTabRect() {
        return leftModeCatalogTabRect;
    }

    public Rect leftCloseCatalogRect() {
        return leftCloseCatalogRect;
    }

    public Rect characterStageRect() {
        return characterStageRect;
    }

    public Rect characterPedestalRect() {
        return characterPedestalRect;
    }

    public Rect vitalsStripRect() {
        return vitalsStripRect;
    }

    public List<Rect> armorSlotRects() {
        return armorSlotRects;
    }

    public Rect offhandSlotRect() {
        return offhandSlotRect;
    }

    public Rect workstationCardRect() {
        return workstationCardRect;
    }

    public Rect quickWorkbenchLeftRect() {
        return quickWorkbenchLeftRect;
    }

    public Rect statusEffectsBayRect() {
        return statusEffectsBayRect;
    }

    public Rect craftMatRect() {
        return craftMatRect;
    }

    public List<Rect> craftInputRects() {
        return craftInputRects;
    }

    public Rect craftArrowRect() {
        return craftArrowRect;
    }

    public Rect craftResultRect() {
        return craftResultRect;
    }

    public Rect craftResultInfoRect() {
        return craftResultInfoRect;
    }

    public Rect backpackCardRect() {
        return backpackCardRect;
    }

    public Rect backpackCapacityBarRect() {
        return backpackCapacityBarRect;
    }

    public List<Rect> backpackSlotRects() {
        return backpackSlotRects;
    }

    public Rect quickbarCardRect() {
        return quickbarCardRect;
    }

    public List<Rect> hotbarSlotRects() {
        return hotbarSlotRects;
    }

    public List<Rect> catalogTabRects() {
        return catalogTabRects;
    }

    public Rect catalogSearchRect() {
        return catalogSearchRect;
    }

    public Rect catalogFilterRect() {
        return catalogFilterRect;
    }

    public List<Rect> catalogTileRects() {
        return catalogTileRects;
    }

    public Rect catalogPrevRect() {
        return catalogPrevRect;
    }

    public Rect catalogNextRect() {
        return catalogNextRect;
    }

    public Rect catalogFooterRect() {
        return catalogFooterRect;
    }
}
