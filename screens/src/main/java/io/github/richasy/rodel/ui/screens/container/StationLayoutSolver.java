package io.github.richasy.rodel.ui.screens.container;

import io.github.richasy.rodel.ui.core.scene.Rect;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java parametric layout solver for Batch 2–6 Rodel container workstations.
 *
 * <p>Every solver computes pixel-snapped logical rects ({@code DESIGN_SCALE = 0.5f}) aligned on
 * the same 0.0px vertical column plumb line as the 3x9 Backpack and 1x9 Quickbar dock below.
 */
public final class StationLayoutSolver {
    private static final float BASE_RIGHT_W = 508f;
    private static final float BASE_LEFT_W = 396f;

    private StationLayoutSolver() {}

    /**
     * Solves layout for Chest (1–6 rows), Barrel (3 rows), Ender Chest (3 rows), and Shulker Box
     * (3 rows). Adapts slot sizing cleanly for 4–6 row double chests so all 10 slot rows fit
     * comfortably inside 1280x720 with exact 9-column vertical alignment.
     */
    public static StationLayoutGeometry solveStorageGrid(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        int rows
    ) {
        int clampedRows = Math.max(1, Math.min(6, rows));
        boolean tall = clampedRows >= 4;
        float baseSlot = tall ? 40f : 44f;
        float baseGapX = tall ? 5f : 6f;
        float baseGapY = tall ? 4f : 5f;
        float baseRightW = tall ? 472f : BASE_RIGHT_W;
        float baseModGap = tall ? 10f : 12f;

        float baseGridH = clampedRows * baseSlot + Math.max(0, clampedRows - 1) * baseGapY;
        float baseWorkstationH = 34f + baseGridH + 14f;
        float baseBackpackH = 32f + (3f * baseSlot + 2f * baseGapY) + 14f;
        float baseQuickbarH = 22f + baseSlot + 12f;

        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            kind,
            false,
            1,
            false,
            BASE_LEFT_W,
            baseRightW,
            baseWorkstationH,
            baseBackpackH,
            baseQuickbarH,
            baseModGap,
            baseSlot,
            baseGapX,
            baseGapY
        );

        float s = base.scale();
        Rect card = base.workstationCardRect();
        float slotSz = snap(baseSlot * s);
        float gapX = snap(baseGapX * s);
        float gapY = snap(baseGapY * s);
        float startX = base.backpackSlotRects().isEmpty()
            ? (card.x() + snap((card.width() - (slotSz * 9f + gapX * 8f)) * 0.5f))
            : base.backpackSlotRects().get(0).x();
        float headerH = snap(32f * s);
        float gridH = clampedRows * slotSz + Math.max(0, clampedRows - 1) * gapY;
        float startY = card.y() + headerH + snap((card.height() - headerH - gridH) * 0.5f);

        List<Rect> slots = new ArrayList<>(clampedRows * 9);
        for (int r = 0; r < clampedRows; r++) {
            for (int c = 0; c < 9; c++) {
                slots.add(new Rect(
                    startX + c * (slotSz + gapX),
                    startY + r * (slotSz + gapY),
                    slotSz,
                    slotSz
                ));
            }
        }

        float capBarW = snap(74f * s);
        float capBarH = snap(4f * s);
        float gridPadX = startX - card.x();
        Rect capBar = new Rect(
            card.right() - gridPadX - capBarW,
            card.y() + snap(16f * s),
            capBarW,
            capBarH
        );

        return new StationLayoutGeometry(
            base,
            slots,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            capBar,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves layout for Dispenser and Dropper (centered 3x3 drafting-bracketed mechanism grid).
     */
    public static StationLayoutGeometry solveDispenser(float viewportW, float viewportH) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.DISPENSER,
            false,
            1,
            false,
            BASE_LEFT_W,
            BASE_RIGHT_W,
            210f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect card = base.workstationCardRect();
        float slotSz = snap(44f * s);
        float gap = snap(6f * s);
        float gridSize = slotSz * 3f + gap * 2f;
        float headerH = snap(34f * s);
        float startX = card.x() + snap((card.width() - gridSize) * 0.5f);
        float startY = card.y() + headerH + snap((card.height() - headerH - gridSize) * 0.5f);

        List<Rect> slots = new ArrayList<>(9);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                slots.add(new Rect(
                    startX + c * (slotSz + gap),
                    startY + r * (slotSz + gap),
                    slotSz,
                    slotSz
                ));
            }
        }

        float pad = snap(10f * s);
        Rect matRect = new Rect(startX - pad, startY - pad, gridSize + pad * 2f, gridSize + pad * 2f);
        float gridPadX = base.backpackSlotRects().isEmpty()
            ? snap(30f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float capBarW = snap(74f * s);
        float capBarH = snap(4f * s);
        Rect capBar = new Rect(card.right() - gridPadX - capBarW, card.y() + snap(16f * s), capBarW, capBarH);

        return new StationLayoutGeometry(
            base,
            slots,
            matRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            capBar,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves layout for Hopper (centered 5-slot transfer rail aligned above the 3x9 Backpack).
     */
    public static StationLayoutGeometry solveHopper(float viewportW, float viewportH) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.HOPPER,
            false,
            1,
            false,
            BASE_LEFT_W,
            BASE_RIGHT_W,
            122f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect card = base.workstationCardRect();
        float slotSz = snap(46f * s);
        float gap = snap(10f * s);
        float railW = slotSz * 5f + gap * 4f;
        float headerH = snap(34f * s);
        float startX = card.x() + snap((card.width() - railW) * 0.5f);
        float startY = card.y() + headerH + snap((card.height() - headerH - slotSz) * 0.5f);

        List<Rect> slots = new ArrayList<>(5);
        for (int c = 0; c < 5; c++) {
            slots.add(new Rect(startX + c * (slotSz + gap), startY, slotSz, slotSz));
        }

        float padX = snap(12f * s);
        float padY = snap(8f * s);
        Rect railMat = new Rect(startX - padX, startY - padY, railW + padX * 2f, slotSz + padY * 2f);
        float gridPadX = base.backpackSlotRects().isEmpty()
            ? snap(30f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float capBarW = snap(74f * s);
        float capBarH = snap(4f * s);
        Rect capBar = new Rect(card.right() - gridPadX - capBarW, card.y() + snap(16f * s), capBarW, capBarH);

        return new StationLayoutGeometry(
            base,
            slots,
            railMat,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            capBar,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves layout for Automatic Crafter: 3x3 lockable drafting matrix -> Redstone power conduit
     * arrow -> non-interactive 68x68 Output Pedestal + live craft &amp; lock readout.
     *
     * <p>{@code stationSlotRects} contains indices {@code 0..8} (3x3 inputs) and index {@code 9}
     * (output preview pedestal corresponding to {@code CrafterMenu} slot index 45).
     */
    public static StationLayoutGeometry solveCrafter(float viewportW, float viewportH) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.CRAFTER,
            false,
            1,
            false,
            BASE_LEFT_W,
            BASE_RIGHT_W,
            214f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect card = base.workstationCardRect();
        float slotSz = snap(44f * s);
        float craftGap = snap(5f * s);
        float grid3Size = slotSz * 3f + craftGap * 2f;
        float gridPadX = base.backpackSlotRects().isEmpty()
            ? snap(30f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());

        float matPadLeft = snap(18f * s);
        float matPadTop = snap(15f * s);
        float matPadRight = snap(9f * s);
        float matPadBot = snap(9f * s);
        float craftX = card.x() + gridPadX + matPadLeft;
        float craftY = card.y() + snap(51f * s);
        Rect matRect = new Rect(
            craftX - matPadLeft,
            craftY - matPadTop,
            grid3Size + matPadLeft + matPadRight,
            grid3Size + matPadTop + matPadBot
        );

        List<Rect> slots = new ArrayList<>(10);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                slots.add(new Rect(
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
        Rect arrowRect = new Rect(
            matRect.right() + snap(16f * s),
            craftY + snap((grid3Size - arrowH) * 0.5f),
            arrowW,
            arrowH
        );
        Rect resultRect = new Rect(
            arrowRect.right() + snap(16f * s),
            craftY + snap((grid3Size - pedSz) * 0.5f),
            pedSz,
            pedSz
        );
        slots.add(resultRect);

        float badgeW = snap(82f * s);
        float badgeH = snap(22f * s);
        Rect powerBadgeRect = new Rect(
            arrowRect.x() + snap((arrowRect.width() - badgeW) * 0.5f),
            arrowRect.y() - badgeH - snap(10f * s),
            badgeW,
            badgeH
        );

        float infoX = resultRect.right() + snap(16f * s);
        float infoW = Math.max(40f, card.right() - gridPadX - infoX);
        Rect infoRect = new Rect(infoX, resultRect.y(), infoW, pedSz);

        return new StationLayoutGeometry(
            base,
            slots,
            matRect,
            powerBadgeRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            arrowRect,
            infoRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves layout for Furnace, Blast Furnace, and Smoker with optional Left Wing pluggable Side
     * Catalog (Recipe Book / JEI).
     *
     * <p>{@code stationSlotRects}: index 0 = Ingredient, index 1 = Fuel, index 2 = Output Pedestal.
     */
    public static StationLayoutGeometry solveSmelting(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        boolean catalogOpen,
        int visibleCatalogTabs
    ) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            kind,
            catalogOpen,
            visibleCatalogTabs,
            false,
            BASE_LEFT_W,
            BASE_RIGHT_W,
            214f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        if (!base.showRightWing()) {
            return new StationLayoutGeometry(
                base,
                List.of(Rect.ZERO, Rect.ZERO, Rect.ZERO),
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                Rect.ZERO,
                List.of(),
                List.of()
            );
        }

        float s = base.scale();
        Rect card = base.workstationCardRect();
        float gridPadX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float slotSz = snap(46f * s);
        float flameH = snap(36f * s);
        float colH = slotSz * 2f + flameH + snap(12f * s);
        float headerH = snap(34f * s);
        float colX = card.x() + gridPadX + snap(34f * s);
        float colY = card.y() + headerH + snap((card.height() - headerH - colH) * 0.5f);

        Rect ingredientRect = new Rect(colX, colY, slotSz, slotSz);
        Rect flameGaugeRect = new Rect(colX, ingredientRect.bottom() + snap(6f * s), slotSz, flameH);
        Rect fuelRect = new Rect(colX, flameGaugeRect.bottom() + snap(6f * s), slotSz, slotSz);

        float arrowW = snap(62f * s);
        float arrowH = snap(22f * s);
        float centerY = colY + colH * 0.5f;
        Rect arrowRect = new Rect(
            ingredientRect.right() + snap(24f * s),
            snap(centerY - arrowH * 0.5f),
            arrowW,
            arrowH
        );

        float pedSz = snap(68f * s);
        Rect resultRect = new Rect(
            arrowRect.right() + snap(24f * s),
            snap(centerY - pedSz * 0.5f),
            pedSz,
            pedSz
        );

        float infoX = resultRect.right() + snap(20f * s);
        float infoW = Math.max(60f, card.right() - gridPadX - infoX);
        Rect infoRect = new Rect(infoX, resultRect.y(), infoW, pedSz);
        Rect chamberMat = new Rect(
            colX - snap(12f * s),
            colY - snap(8f * s),
            slotSz + snap(24f * s),
            colH + snap(16f * s)
        );

        return new StationLayoutGeometry(
            base,
            List.of(ingredientRect, fuelRect, resultRect),
            chamberMat,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            flameGaugeRect,
            Rect.ZERO,
            arrowRect,
            infoRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves layout for Brewing Stand: Left blaze fuel slot + fuel rail, center-right ingredient
     * distillation manifold feeding 3 potion bottle sockets.
     *
     * <p>{@code stationSlotRects}: 0,1,2 = Potion bottles (left/mid/right), 3 = Ingredient, 4 = Blaze Fuel.
     */
    public static StationLayoutGeometry solveBrewing(float viewportW, float viewportH) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.BREWING_STAND,
            false,
            1,
            false,
            BASE_LEFT_W,
            BASE_RIGHT_W,
            218f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect card = base.workstationCardRect();
        float gridPadX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float slotSz = snap(44f * s);
        float headerH = snap(36f * s);
        float bodyTop = card.y() + headerH + snap(10f * s);
        float bodyH = Math.max(120f, card.bottom() - snap(14f * s) - bodyTop);

        // Left Blaze Fuel Bay
        float fuelX = card.x() + gridPadX + snap(6f * s);
        Rect fuelSlot = new Rect(fuelX, bodyTop + snap(8f * s), slotSz, slotSz);
        Rect fuelBarRect = new Rect(fuelX, fuelSlot.bottom() + snap(24f * s), snap(96f * s), snap(8f * s));

        // Center-Right Alchemical Distillation Manifold
        float manifoldCenterX = card.x() + card.width() * 0.61f;
        Rect ingredientSlot = new Rect(snap(manifoldCenterX - slotSz * 0.5f), bodyTop + snap(4f * s), slotSz, slotSz);

        float bottleGapX = snap(26f * s);
        float bottleY = card.bottom() - snap(20f * s) - slotSz;
        float midBottleY = bottleY + snap(8f * s);
        Rect bottleMid = new Rect(snap(manifoldCenterX - slotSz * 0.5f), midBottleY, slotSz, slotSz);
        Rect bottleLeft = new Rect(bottleMid.x() - bottleGapX - slotSz, bottleY, slotSz, slotSz);
        Rect bottleRight = new Rect(bottleMid.right() + bottleGapX, bottleY, slotSz, slotSz);

        // Brewing progress vertical bar right beside ingredient -> bottles conduit
        float progH = Math.max(36f, bottleMid.y() - ingredientSlot.bottom() - snap(14f * s));
        Rect brewProgRect = new Rect(
            ingredientSlot.right() + snap(20f * s),
            ingredientSlot.bottom() + snap(6f * s),
            snap(10f * s),
            progH
        );
        Rect bubbleRect = new Rect(
            ingredientSlot.x() - snap(30f * s),
            ingredientSlot.bottom() + snap(6f * s),
            snap(18f * s),
            progH
        );
        Rect infoRect = new Rect(
            fuelX,
            fuelBarRect.bottom() + snap(12f * s),
            Math.max(96f * s, bottleLeft.x() - fuelX - snap(14f * s)),
            Math.max(24f, bodyTop + bodyH - fuelBarRect.bottom() - snap(12f * s))
        );

        return new StationLayoutGeometry(
            base,
            List.of(bottleLeft, bottleMid, bottleRight, ingredientSlot, fuelSlot),
            bubbleRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            fuelBarRect,
            brewProgRect,
            Rect.ZERO,
            infoRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves layout for Anvil: clean chromeless rename input bar above Input + Addition -> Flow
     * Arrow -> Output Pedestal + XP Cost readout.
     *
     * <p>{@code stationSlotRects}: 0 = Input, 1 = Additional, 2 = Output.
     */
    public static StationLayoutGeometry solveAnvil(float viewportW, float viewportH) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.ANVIL,
            false,
            1,
            false,
            BASE_LEFT_W,
            BASE_RIGHT_W,
            204f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect card = base.workstationCardRect();
        float padX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float innerW = card.width() - padX * 2f;

        Rect renameRect = new Rect(card.x() + padX, card.y() + snap(38f * s), innerW, snap(36f * s));

        float slotSz = snap(46f * s);
        float pedSz = snap(64f * s);
        float rowCenterY = renameRect.bottom() + snap((card.bottom() - snap(14f * s) - renameRect.bottom()) * 0.52f);
        float slotY = snap(rowCenterY - slotSz * 0.5f);

        Rect input0 = new Rect(card.x() + padX + snap(6f * s), slotY, slotSz, slotSz);
        float plusGap = snap(32f * s);
        Rect input1 = new Rect(input0.right() + plusGap, slotY, slotSz, slotSz);
        float arrowW = snap(50f * s);
        float arrowH = snap(20f * s);
        Rect arrowRect = new Rect(input1.right() + snap(18f * s), snap(rowCenterY - arrowH * 0.5f), arrowW, arrowH);
        Rect resultRect = new Rect(arrowRect.right() + snap(18f * s), snap(rowCenterY - pedSz * 0.5f), pedSz, pedSz);
        float infoX = resultRect.right() + snap(14f * s);
        Rect infoRect = new Rect(infoX, resultRect.y(), Math.max(50f, card.right() - padX - infoX), pedSz);
        Rect plusMarkerRect = new Rect(input0.right(), slotY, plusGap, slotSz);

        return new StationLayoutGeometry(
            base,
            List.of(input0, input1, resultRect),
            renameRect,
            plusMarkerRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            arrowRect,
            infoRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves dual-wing layout for Smithing Table: Left Wing = 3D Armor Stand Showcase Studio,
     * Right Wing = Template + Base + Material -> Flow Arrow -> Output Pedestal + Backpack + Quickbar.
     *
     * <p>{@code stationSlotRects}: 0 = Template, 1 = Base, 2 = Addition, 3 = Result.
     */
    public static StationLayoutGeometry solveSmithing(float viewportW, float viewportH) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.SMITHING,
            false,
            1,
            true,
            316f,
            BASE_RIGHT_W,
            192f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect left = base.leftWingRect();
        Rect stageRect = Rect.ZERO;
        Rect pedRect = Rect.ZERO;
        if (!left.isEmpty()) {
            float pad = snap(20f * s);
            float top = left.y() + snap(42f * s);
            float stageH = Math.max(120f, left.bottom() - snap(24f * s) - top);
            stageRect = new Rect(left.x() + pad, top, left.width() - pad * 2f, stageH);
            float pedW = Math.min(stageRect.width() - snap(24f * s), snap(176f * s));
            float pedH = snap(14f * s);
            pedRect = new Rect(
                stageRect.x() + snap((stageRect.width() - pedW) * 0.5f),
                stageRect.bottom() - pedH,
                pedW,
                pedH
            );
        }

        Rect card = base.workstationCardRect();
        float padX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float slotSz = snap(46f * s);
        float slotGap = snap(12f * s);
        float pedSz = snap(66f * s);
        float headerH = snap(36f * s);
        float centerY = card.y() + headerH + snap((card.height() - headerH - snap(24f * s)) * 0.48f);
        float slotY = snap(centerY - slotSz * 0.5f);

        Rect tplSlot = new Rect(card.x() + padX + snap(6f * s), slotY, slotSz, slotSz);
        Rect baseSlot = new Rect(tplSlot.right() + slotGap, slotY, slotSz, slotSz);
        Rect addSlot = new Rect(baseSlot.right() + slotGap, slotY, slotSz, slotSz);

        float arrowW = snap(48f * s);
        float arrowH = snap(20f * s);
        Rect arrowRect = new Rect(addSlot.right() + snap(18f * s), snap(centerY - arrowH * 0.5f), arrowW, arrowH);
        Rect resultRect = new Rect(arrowRect.right() + snap(18f * s), snap(centerY - pedSz * 0.5f), pedSz, pedSz);
        float infoX = resultRect.right() + snap(14f * s);
        Rect infoRect = new Rect(infoX, resultRect.y(), Math.max(40f, card.right() - padX - infoX), pedSz);
        Rect guidanceRect = new Rect(card.x() + padX, card.bottom() - snap(26f * s), card.width() - padX * 2f, snap(18f * s));

        return new StationLayoutGeometry(
            base,
            List.of(tplSlot, baseSlot, addSlot, resultRect),
            Rect.ZERO,
            guidanceRect,
            stageRect,
            pedRect,
            Rect.ZERO,
            Rect.ZERO,
            arrowRect,
            infoRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves dual-wing layout for Enchanting Table: Left Wing = 3D Enchanting Book Lectern + Target
     * &amp; Lapis slots, Right Wing = 3-Tier Enchantment Offer Cards + Backpack + Quickbar.
     *
     * <p>{@code stationSlotRects}: 0 = Enchant Target, 1 = Lapis Lazuli.
     * {@code interactiveRects}: 0, 1, 2 = Tier I/II/III enchantment offer cards.
     */
    public static StationLayoutGeometry solveEnchanting(float viewportW, float viewportH) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.ENCHANTING,
            false,
            1,
            true,
            324f,
            BASE_RIGHT_W,
            216f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect left = base.leftWingRect();
        Rect bookStage = Rect.ZERO;
        Rect bookPed = Rect.ZERO;
        Rect targetSlot = Rect.ZERO;
        Rect lapisSlot = Rect.ZERO;
        Rect leftInfo = Rect.ZERO;

        if (!left.isEmpty()) {
            float pad = snap(20f * s);
            float top = left.y() + snap(42f * s);
            float stageH = snap(244f * s);
            bookStage = new Rect(left.x() + pad, top, left.width() - pad * 2f, stageH);
            float pedW = Math.min(bookStage.width() - snap(24f * s), snap(170f * s));
            float pedH = snap(14f * s);
            bookPed = new Rect(
                bookStage.x() + snap((bookStage.width() - pedW) * 0.5f),
                bookStage.bottom() - pedH,
                pedW,
                pedH
            );

            float slotSz = snap(52f * s);
            float slotGap = snap(22f * s);
            float pairW = slotSz * 2f + slotGap;
            float pairX = left.x() + snap((left.width() - pairW) * 0.5f);
            float pairY = bookStage.bottom() + snap(28f * s);
            targetSlot = new Rect(pairX, pairY, slotSz, slotSz);
            lapisSlot = new Rect(pairX + slotSz + slotGap, pairY, slotSz, slotSz);
            leftInfo = new Rect(
                left.x() + pad,
                targetSlot.bottom() + snap(22f * s),
                left.width() - pad * 2f,
                Math.max(40f, left.bottom() - snap(18f * s) - (targetSlot.bottom() + snap(22f * s)))
            );
        }

        Rect card = base.workstationCardRect();
        float padX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float offerTop = card.y() + snap(38f * s);
        float offerGap = snap(8f * s);
        float availH = Math.max(96f, card.bottom() - snap(14f * s) - offerTop);
        float offerH = snap((availH - offerGap * 2f) / 3f);
        float offerW = card.width() - padX * 2f;
        List<Rect> offers = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) {
            offers.add(new Rect(card.x() + padX, offerTop + i * (offerH + offerGap), offerW, offerH));
        }

        return new StationLayoutGeometry(
            base,
            List.of(targetSlot, lapisSlot),
            Rect.ZERO,
            Rect.ZERO,
            bookStage,
            bookPed,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            leftInfo,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            offers,
            List.of()
        );
    }

    /**
     * Solves layout for Grindstone: dual stacked input sockets merging into a Heroic Output
     * Pedestal + repair / disenchant readout.
     *
     * <p>{@code stationSlotRects}: 0 = Upper Input, 1 = Lower Input, 2 = Output Pedestal.
     */
    public static StationLayoutGeometry solveGrindstone(float viewportW, float viewportH) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.GRINDSTONE,
            false,
            1,
            false,
            BASE_LEFT_W,
            BASE_RIGHT_W,
            186f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect card = base.workstationCardRect();
        float padX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float slotSz = snap(46f * s);
        float stackGap = snap(14f * s);
        float stackH = slotSz * 2f + stackGap;
        float headerH = snap(34f * s);
        float startX = card.x() + padX + snap(34f * s);
        float startY = card.y() + headerH + snap((card.height() - headerH - stackH) * 0.5f);

        Rect in0 = new Rect(startX, startY, slotSz, slotSz);
        Rect in1 = new Rect(startX, in0.bottom() + stackGap, slotSz, slotSz);
        float centerY = startY + stackH * 0.5f;

        float arrowW = snap(64f * s);
        float arrowH = snap(20f * s);
        Rect arrowRect = new Rect(in0.right() + snap(28f * s), snap(centerY - arrowH * 0.5f), arrowW, arrowH);
        float pedSz = snap(66f * s);
        Rect resultRect = new Rect(arrowRect.right() + snap(22f * s), snap(centerY - pedSz * 0.5f), pedSz, pedSz);
        float infoX = resultRect.right() + snap(18f * s);
        Rect infoRect = new Rect(infoX, resultRect.y(), Math.max(60f, card.right() - padX - infoX), pedSz);

        return new StationLayoutGeometry(
            base,
            List.of(in0, in1, resultRect),
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            arrowRect,
            infoRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves dual-wing layout for Stonecutter: Left Wing = Scrollable 4x5 recipe selector grid +
     * edge scrollbar, Right Wing = Input -> Flow Arrow -> Output Pedestal + Backpack + Quickbar.
     *
     * <p>{@code stationSlotRects}: 0 = Input, 1 = Output Pedestal.
     * {@code interactiveRects}: 20 recipe tiles (4 cols x 5 rows).
     */
    public static StationLayoutGeometry solveStonecutter(
        float viewportW,
        float viewportH,
        boolean canScroll,
        float scrollFraction
    ) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.STONECUTTER,
            false,
            1,
            true,
            356f,
            BASE_RIGHT_W,
            186f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect left = base.leftWingRect();
        List<Rect> tiles = new ArrayList<>(20);
        Rect scrollTrack = Rect.ZERO;
        Rect scrollThumb = Rect.ZERO;
        if (!left.isEmpty()) {
            float padX = snap(16f * s);
            float topY = left.y() + snap(44f * s);
            float scrollW = snap(8f * s);
            float scrollGap = snap(10f * s);
            float gridAvailW = left.width() - padX * 2f - scrollW - scrollGap;
            float gridAvailH = left.bottom() - snap(18f * s) - topY;
            int cols = 4;
            int rows = 5;
            float gap = snap(8f * s);
            float tileSz = snap(Math.min(
                (gridAvailW - gap * (cols - 1)) / cols,
                (gridAvailH - gap * (rows - 1)) / rows
            ));
            float gridW = tileSz * cols + gap * (cols - 1);
            float gridH = tileSz * rows + gap * (rows - 1);
            float gx = left.x() + padX + snap((gridAvailW - gridW) * 0.5f);
            float gy = topY + snap((gridAvailH - gridH) * 0.5f);
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    tiles.add(new Rect(gx + c * (tileSz + gap), gy + r * (tileSz + gap), tileSz, tileSz));
                }
            }
            scrollTrack = new Rect(left.right() - padX - scrollW, gy, scrollW, gridH);
            scrollThumb = computeScrollThumb(scrollTrack, canScroll, scrollFraction, 0.28f);
        }

        Rect card = base.workstationCardRect();
        float padX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float headerH = snap(34f * s);
        float centerY = card.y() + headerH + snap((card.height() - headerH) * 0.5f);
        float slotSz = snap(48f * s);
        float pedSz = snap(68f * s);

        Rect inSlot = new Rect(card.x() + padX + snap(34f * s), snap(centerY - slotSz * 0.5f), slotSz, slotSz);
        float arrowW = snap(60f * s);
        float arrowH = snap(20f * s);
        Rect arrowRect = new Rect(inSlot.right() + snap(24f * s), snap(centerY - arrowH * 0.5f), arrowW, arrowH);
        Rect outSlot = new Rect(arrowRect.right() + snap(24f * s), snap(centerY - pedSz * 0.5f), pedSz, pedSz);
        float infoX = outSlot.right() + snap(18f * s);
        Rect infoRect = new Rect(infoX, outSlot.y(), Math.max(60f, card.right() - padX - infoX), pedSz);

        return new StationLayoutGeometry(
            base,
            List.of(inSlot, outSlot),
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            arrowRect,
            infoRect,
            Rect.ZERO,
            scrollTrack,
            scrollThumb,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            tiles,
            List.of()
        );
    }

    /**
     * Solves dual-wing layout for Loom: Left Wing = Top 3D Banner Preview + Bottom scrollable 4x3
     * Pattern Selector Grid + scrollbar, Right Wing = Banner/Dye/Pattern -> Arrow -> Output +
     * Backpack + Quickbar.
     *
     * <p>{@code stationSlotRects}: 0 = Banner, 1 = Dye, 2 = Pattern, 3 = Output.
     * {@code interactiveRects}: 12 pattern tiles (4 cols x 3 rows).
     */
    public static StationLayoutGeometry solveLoom(
        float viewportW,
        float viewportH,
        boolean canScroll,
        float scrollFraction
    ) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.LOOM,
            false,
            1,
            true,
            364f,
            BASE_RIGHT_W,
            186f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect left = base.leftWingRect();
        Rect previewStage = Rect.ZERO;
        Rect previewPed = Rect.ZERO;
        List<Rect> tiles = new ArrayList<>(12);
        Rect scrollTrack = Rect.ZERO;
        Rect scrollThumb = Rect.ZERO;

        if (!left.isEmpty()) {
            float padX = snap(16f * s);
            float previewTop = left.y() + snap(40f * s);
            float previewH = snap(134f * s);
            previewStage = new Rect(left.x() + padX, previewTop, left.width() - padX * 2f, previewH);
            float pedW = Math.min(previewStage.width() - snap(40f * s), snap(144f * s));
            float pedH = snap(10f * s);
            previewPed = new Rect(
                previewStage.x() + snap((previewStage.width() - pedW) * 0.5f),
                previewStage.bottom() - pedH,
                pedW,
                pedH
            );

            float gridTop = previewStage.bottom() + snap(30f * s);
            float scrollW = snap(8f * s);
            float scrollGap = snap(10f * s);
            float gridAvailW = left.width() - padX * 2f - scrollW - scrollGap;
            float gridAvailH = Math.max(96f, left.bottom() - snap(16f * s) - gridTop);
            int cols = 4;
            int rows = 3;
            float gap = snap(8f * s);
            float tileW = snap((gridAvailW - gap * (cols - 1)) / cols);
            float tileH = snap(Math.min(tileW * 1.15f, (gridAvailH - gap * (rows - 1)) / rows));
            float gridW = tileW * cols + gap * (cols - 1);
            float gridH = tileH * rows + gap * (rows - 1);
            float gx = left.x() + padX + snap((gridAvailW - gridW) * 0.5f);
            float gy = gridTop + snap((gridAvailH - gridH) * 0.5f);
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    tiles.add(new Rect(gx + c * (tileW + gap), gy + r * (tileH + gap), tileW, tileH));
                }
            }
            scrollTrack = new Rect(left.right() - padX - scrollW, gy, scrollW, gridH);
            scrollThumb = computeScrollThumb(scrollTrack, canScroll, scrollFraction, 0.25f);
        }

        Rect card = base.workstationCardRect();
        float padX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float headerH = snap(34f * s);
        float centerY = card.y() + headerH + snap((card.height() - headerH) * 0.5f);
        float slotSz = snap(46f * s);
        float slotGap = snap(12f * s);
        float pedSz = snap(66f * s);
        float slotY = snap(centerY - slotSz * 0.5f);

        Rect bannerSlot = new Rect(card.x() + padX + snap(6f * s), slotY, slotSz, slotSz);
        Rect dyeSlot = new Rect(bannerSlot.right() + slotGap, slotY, slotSz, slotSz);
        Rect patternSlot = new Rect(dyeSlot.right() + slotGap, slotY, slotSz, slotSz);
        float arrowW = snap(48f * s);
        float arrowH = snap(20f * s);
        Rect arrowRect = new Rect(patternSlot.right() + snap(18f * s), snap(centerY - arrowH * 0.5f), arrowW, arrowH);
        Rect resultSlot = new Rect(arrowRect.right() + snap(18f * s), snap(centerY - pedSz * 0.5f), pedSz, pedSz);
        float infoX = resultSlot.right() + snap(14f * s);
        Rect infoRect = new Rect(infoX, resultSlot.y(), Math.max(40f, card.right() - padX - infoX), pedSz);

        return new StationLayoutGeometry(
            base,
            List.of(bannerSlot, dyeSlot, patternSlot, resultSlot),
            Rect.ZERO,
            Rect.ZERO,
            previewStage,
            previewPed,
            Rect.ZERO,
            Rect.ZERO,
            arrowRect,
            infoRect,
            Rect.ZERO,
            scrollTrack,
            scrollThumb,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            tiles,
            List.of()
        );
    }

    /**
     * Solves dual-wing layout for Cartography Table: Left Wing = Live Cartographic Map Drafting
     * Table, Right Wing = Map + Additional -> Arrow -> Output Pedestal + Backpack + Quickbar.
     *
     * <p>{@code stationSlotRects}: 0 = Map, 1 = Additional (Paper/Map/Glass Pane), 2 = Output.
     */
    public static StationLayoutGeometry solveCartography(float viewportW, float viewportH) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.CARTOGRAPHY,
            false,
            1,
            true,
            348f,
            BASE_RIGHT_W,
            186f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect left = base.leftWingRect();
        Rect mapStage = Rect.ZERO;
        Rect modeStrip = Rect.ZERO;
        if (!left.isEmpty()) {
            float pad = snap(20f * s);
            float top = left.y() + snap(46f * s);
            float availW = left.width() - pad * 2f;
            float availH = left.bottom() - snap(74f * s) - top;
            float mapSz = snap(Math.min(availW, availH));
            mapStage = new Rect(
                left.x() + snap((left.width() - mapSz) * 0.5f),
                top + snap((availH - mapSz) * 0.5f),
                mapSz,
                mapSz
            );
            modeStrip = new Rect(left.x() + pad, left.bottom() - snap(58f * s), left.width() - pad * 2f, snap(40f * s));
        }

        Rect card = base.workstationCardRect();
        float padX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float slotSz = snap(46f * s);
        float stackGap = snap(14f * s);
        float stackH = slotSz * 2f + stackGap;
        float headerH = snap(34f * s);
        float startX = card.x() + padX + snap(34f * s);
        float startY = card.y() + headerH + snap((card.height() - headerH - stackH) * 0.5f);

        Rect mapSlot = new Rect(startX, startY, slotSz, slotSz);
        Rect extraSlot = new Rect(startX, mapSlot.bottom() + stackGap, slotSz, slotSz);
        float centerY = startY + stackH * 0.5f;
        float arrowW = snap(60f * s);
        float arrowH = snap(20f * s);
        Rect arrowRect = new Rect(mapSlot.right() + snap(26f * s), snap(centerY - arrowH * 0.5f), arrowW, arrowH);
        float pedSz = snap(66f * s);
        Rect outSlot = new Rect(arrowRect.right() + snap(22f * s), snap(centerY - pedSz * 0.5f), pedSz, pedSz);
        float infoX = outSlot.right() + snap(16f * s);
        Rect infoRect = new Rect(infoX, outSlot.y(), Math.max(50f, card.right() - padX - infoX), pedSz);

        return new StationLayoutGeometry(
            base,
            List.of(mapSlot, extraSlot, outSlot),
            Rect.ZERO,
            modeStrip,
            mapStage,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            arrowRect,
            infoRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves single-wing architectural layout for Beacon: Tier 1–3 Primary Power Matrix (5 effect
     * buttons) + Tier 4 Secondary Power Matrix (2 effect buttons) + Tribute Slot + Confirm/Cancel
     * buttons, cleanly aligned above the 3x9 Backpack and 1x9 Quickbar.
     *
     * <p>{@code stationSlotRects}: 0 = Payment Slot.
     * {@code interactiveRects}: 0..4 = Primary effects (Speed, Haste, Resistance, Jump Boost, Strength).
     * {@code secondaryInteractiveRects}: 0 = Regeneration, 1 = Secondary Primary II.
     */
    public static StationLayoutGeometry solveBeacon(float viewportW, float viewportH) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.BEACON,
            false,
            1,
            false,
            BASE_LEFT_W,
            532f,
            254f,
            192f,
            84f,
            11f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect card = base.workstationCardRect();
        float padX = base.backpackSlotRects().isEmpty()
            ? snap(30f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float innerW = card.width() - padX * 2f;

        float splitX = card.x() + padX + snap(innerW * 0.50f);
        float matrixTop = card.y() + snap(56f * s);
        float btnSz = snap(42f * s);
        float gapX = snap(14f * s);
        float gapY = snap(10f * s);

        // Left half: Primary 3-tier pyramid (Row 0: 2 btns, Row 1: 2 btns, Row 2: 1 btn centered)
        float leftW = splitX - (card.x() + padX) - snap(14f * s);
        float pairW = btnSz * 2f + gapX;
        float leftStartX = card.x() + padX + snap((leftW - pairW) * 0.5f);
        float centerBtnX = card.x() + padX + snap((leftW - btnSz) * 0.5f);

        List<Rect> primaryBtns = List.of(
            new Rect(leftStartX, matrixTop, btnSz, btnSz),
            new Rect(leftStartX + btnSz + gapX, matrixTop, btnSz, btnSz),
            new Rect(leftStartX, matrixTop + btnSz + gapY, btnSz, btnSz),
            new Rect(leftStartX + btnSz + gapX, matrixTop + btnSz + gapY, btnSz, btnSz),
            new Rect(centerBtnX, matrixTop + (btnSz + gapY) * 2f, btnSz, btnSz)
        );

        // Right half: Secondary Power (Regeneration + Primary II) centered in upper right
        float rightX = splitX + snap(14f * s);
        float rightW = card.right() - padX - rightX;
        float secStartX = rightX + snap((rightW - pairW) * 0.5f);
        float secY = matrixTop + snap(12f * s);
        List<Rect> secondaryBtns = List.of(
            new Rect(secStartX, secY, btnSz, btnSz),
            new Rect(secStartX + btnSz + gapX, secY, btnSz, btnSz)
        );

        // Bottom-right Tribute Slot + Confirm / Cancel Actions
        float actionRowY = matrixTop + (btnSz + gapY) * 2f - snap(2f * s);
        float slotSz = snap(44f * s);
        float actBtnW = snap(62f * s);
        float actBtnH = snap(36f * s);
        float actGap = snap(8f * s);
        float slotToBtnGap = snap(14f * s);
        float groupW = slotSz + slotToBtnGap + actBtnW * 2f + actGap;
        float groupStartX = rightX + Math.max(0f, snap((rightW - groupW) * 0.5f));
        Rect paymentSlot = new Rect(groupStartX, actionRowY, slotSz, slotSz);
        float actY = actionRowY + snap((slotSz - actBtnH) * 0.5f);
        Rect confirmBtn = new Rect(paymentSlot.right() + slotToBtnGap, actY, actBtnW, actBtnH);
        Rect cancelBtn = new Rect(confirmBtn.right() + actGap, actY, actBtnW, actBtnH);

        Rect primaryHeaderArea = new Rect(card.x() + padX, card.y() + snap(34f * s), leftW, snap(18f * s));
        Rect secondaryHeaderArea = new Rect(rightX, card.y() + snap(34f * s), rightW, snap(18f * s));

        return new StationLayoutGeometry(
            base,
            List.of(paymentSlot),
            primaryHeaderArea,
            secondaryHeaderArea,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            confirmBtn,
            cancelBtn,
            Rect.ZERO,
            primaryBtns,
            secondaryBtns
        );
    }

    /**
     * Solves dual-wing architectural layout for Villager &amp; Wandering Trader trading:
     * Left Wing = 7-row scrollable Trade Ledger + scrollbar; Right Wing = Villager XP progress
     * rail + Pay1 / Pay2 -> Result trading counter + 3x9 Backpack + 1x9 Quickbar.
     *
     * <p>{@code stationSlotRects}: 0 = Payment 1, 1 = Payment 2, 2 = Trade Result.
     * {@code interactiveRects}: 0..6 = Visible trade offer rows.
     */
    public static StationLayoutGeometry solveMerchant(
        float viewportW,
        float viewportH,
        boolean canScroll,
        float scrollFraction
    ) {
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            ContainerKind.MERCHANT,
            false,
            1,
            true,
            386f,
            508f,
            212f,
            198f,
            88f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect left = base.leftWingRect();
        List<Rect> offerRows = new ArrayList<>(7);
        Rect track = Rect.ZERO;
        Rect thumb = Rect.ZERO;
        if (!left.isEmpty()) {
            float padX = snap(14f * s);
            float topY = left.y() + snap(42f * s);
            float bottomPad = snap(14f * s);
            float availH = Math.max(120f, left.bottom() - bottomPad - topY);
            float trackW = snap(10f * s);
            float trackGap = snap(10f * s);
            track = new Rect(left.right() - padX - trackW, topY, trackW, availH);
            thumb = computeScrollThumb(track, canScroll, scrollFraction, 0.24f);

            float rowW = Math.max(120f, track.x() - trackGap - (left.x() + padX));
            float rowGap = snap(6f * s);
            float rowH = snap((availH - rowGap * 6f) / 7f);
            for (int i = 0; i < 7; i++) {
                offerRows.add(new Rect(left.x() + padX, topY + i * (rowH + rowGap), rowW, rowH));
            }
        }

        Rect card = base.workstationCardRect();
        float padX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        float innerW = card.width() - padX * 2f;
        Rect xpBar = new Rect(card.x() + padX, card.y() + snap(46f * s), innerW, snap(8f * s));

        float slotSz = snap(46f * s);
        float pedSz = snap(66f * s);
        float deskTop = xpBar.bottom() + snap(18f * s);
        float deskAvailH = Math.max(pedSz, card.bottom() - snap(14f * s) - deskTop);
        float centerY = deskTop + deskAvailH * 0.5f;

        Rect pay1 = new Rect(card.x() + padX + snap(6f * s), snap(centerY - slotSz * 0.5f), slotSz, slotSz);
        Rect pay2 = new Rect(pay1.right() + snap(10f * s), pay1.y(), slotSz, slotSz);
        float arrowW = snap(56f * s);
        float arrowH = snap(20f * s);
        Rect arrow = new Rect(pay2.right() + snap(16f * s), snap(centerY - arrowH * 0.5f), arrowW, arrowH);
        Rect result = new Rect(arrow.right() + snap(16f * s), snap(centerY - pedSz * 0.5f), pedSz, pedSz);
        float infoX = result.right() + snap(16f * s);
        Rect info = new Rect(infoX, result.y(), Math.max(50f, card.right() - padX - infoX), pedSz);

        return new StationLayoutGeometry(
            base,
            List.of(pay1, pay2, result),
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            xpBar,
            Rect.ZERO,
            arrow,
            info,
            Rect.ZERO,
            track,
            thumb,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            offerRows,
            List.of()
        );
    }

    /**
     * Deterministic sub-rects inside a single Merchant trade row (shared between painter and
     * Fabric item/tooltip rendering so hit-testing and item visuals stay 0.0px aligned).
     */
    public static Rect merchantRowCostARect(Rect row, float s) {
        if (row.isEmpty()) {
            return Rect.ZERO;
        }
        float sz = snap(38f * s);
        return new Rect(row.x() + snap(12f * s), row.y() + snap((row.height() - sz) * 0.5f), sz, sz);
    }

    public static Rect merchantRowCostBRect(Rect row, float s) {
        if (row.isEmpty()) {
            return Rect.ZERO;
        }
        float sz = snap(38f * s);
        return new Rect(row.x() + snap(114f * s), row.y() + snap((row.height() - sz) * 0.5f), sz, sz);
    }

    public static Rect merchantRowArrowRect(Rect row, float s) {
        if (row.isEmpty()) {
            return Rect.ZERO;
        }
        float w = snap(34f * s);
        float h = snap(14f * s);
        return new Rect(row.right() - snap(98f * s), row.y() + snap((row.height() - h) * 0.5f), w, h);
    }

    public static Rect merchantRowResultRect(Rect row, float s) {
        if (row.isEmpty()) {
            return Rect.ZERO;
        }
        float sz = snap(40f * s);
        return new Rect(row.right() - snap(14f * s) - sz, row.y() + snap((row.height() - sz) * 0.5f), sz, sz);
    }

    /**
     * Solves dual-wing architectural layout for Equine mounts (Horse, Donkey, Mule, Llama, Camel)
     * and Nautilus mounts: Left Wing = conditional Saddle/Armor tack sockets + live 3D mount stage
     * + live telemetry strip; Right Wing = 3xN Saddlebag cargo grid (or sleek Mount Equipment
     * readiness card when chestless) + 3x9 Backpack + 1x9 Quickbar.
     *
     * <p>{@code stationSlotRects}: 0 = Saddle slot (or ZERO), 1 = Armor/Carpet slot (or ZERO),
     * 2..(2 + 3*cols - 1) = Saddlebag chest slots.
     */
    public static StationLayoutGeometry solveMount(
        float viewportW,
        float viewportH,
        ContainerKind kind,
        boolean hasSaddleSlot,
        boolean hasArmorSlot,
        int chestColumns
    ) {
        int cols = Math.max(0, Math.min(5, chestColumns));
        boolean hasChest = cols > 0;
        SpatialContainerLayout base = SpatialContainerLayout.solveForStation(
            viewportW,
            viewportH,
            kind,
            false,
            1,
            true,
            392f,
            508f,
            hasChest ? 202f : 144f,
            hasChest ? 198f : 210f,
            hasChest ? 88f : 92f,
            12f,
            44f,
            6f,
            5f
        );

        float s = base.scale();
        Rect left = base.leftWingRect();
        Rect saddleSlot = Rect.ZERO;
        Rect armorSlot = Rect.ZERO;
        Rect stageRect = Rect.ZERO;
        Rect pedestalRect = Rect.ZERO;
        Rect statsStrip = Rect.ZERO;
        if (!left.isEmpty()) {
            float padX = snap(16f * s);
            float topY = left.y() + snap(44f * s);
            float statsH = snap(78f * s);
            statsStrip = new Rect(left.x() + padX, left.bottom() - snap(14f * s) - statsH, left.width() - padX * 2f, statsH);
            float stageAvailH = Math.max(100f, statsStrip.y() - snap(12f * s) - topY);

            float eqSz = snap(48f * s);
            float eqGap = snap(14f * s);
            int activeEq = (hasSaddleSlot ? 1 : 0) + (hasArmorSlot ? 1 : 0);
            float eqX = left.x() + padX;
            if (activeEq > 0) {
                float eqTotalH = activeEq * eqSz + (activeEq - 1) * eqGap;
                float eqY = topY + snap((stageAvailH - eqTotalH) * 0.5f);
                if (hasSaddleSlot) {
                    saddleSlot = new Rect(eqX, eqY, eqSz, eqSz);
                    eqY += eqSz + eqGap;
                }
                if (hasArmorSlot) {
                    armorSlot = new Rect(eqX, eqY, eqSz, eqSz);
                }
            }

            float stageX = activeEq > 0 ? (eqX + eqSz + snap(14f * s)) : (left.x() + padX);
            float stageW = Math.max(80f, left.right() - padX - stageX);
            stageRect = new Rect(stageX, topY, stageW, stageAvailH);
            float pedW = Math.min(stageW - snap(16f * s), snap(196f * s));
            float pedH = snap(14f * s);
            pedestalRect = new Rect(
                stageX + snap((stageW - pedW) * 0.5f),
                stageRect.bottom() - pedH,
                pedW,
                pedH
            );
        }

        List<Rect> stationSlots = new ArrayList<>(2 + cols * 3);
        stationSlots.add(saddleSlot);
        stationSlots.add(armorSlot);

        Rect card = base.workstationCardRect();
        float padX = base.backpackSlotRects().isEmpty()
            ? snap(32f * s)
            : (base.backpackSlotRects().get(0).x() - card.x());
        Rect capBar = Rect.ZERO;
        Rect readinessBand = Rect.ZERO;
        if (hasChest) {
            float capW = snap(74f * s);
            float capH = snap(4f * s);
            capBar = new Rect(card.right() - padX - capW, card.y() + snap(16f * s), capW, capH);
            float slotSz = snap(44f * s);
            float slotGap = snap(6f * s);
            float rowGap = snap(5f * s);
            float gridW = slotSz * cols + slotGap * (cols - 1);
            float gridH = slotSz * 3f + rowGap * 2f;
            float startX = card.x() + snap((card.width() - gridW) * 0.5f);
            float headerH = snap(32f * s);
            float startY = card.y() + headerH + snap((card.height() - headerH - gridH) * 0.5f);
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < cols; c++) {
                    stationSlots.add(new Rect(
                        startX + c * (slotSz + slotGap),
                        startY + r * (slotSz + rowGap),
                        slotSz,
                        slotSz
                    ));
                }
            }
        } else {
            float topY = card.y() + snap(42f * s);
            readinessBand = new Rect(
                card.x() + padX,
                topY,
                card.width() - padX * 2f,
                Math.max(40f, card.bottom() - snap(14f * s) - topY)
            );
        }

        return new StationLayoutGeometry(
            base,
            stationSlots,
            readinessBand,
            Rect.ZERO,
            stageRect,
            pedestalRect,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            statsStrip,
            capBar,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            List.of(),
            List.of()
        );
    }

    /**
     * Solves full-canvas Spatial Studio layout for Creative Mode:
     * Left Rail = all visible category &amp; utility tabs; Right Main Card = 5x9 scrollable item
     * grid (with chromeless CJK search box on Search tab) OR Survival Inventory rig (4 armor +
     * live 3D player + offhand + destroy trash well + 3x9 Backpack); Bottom Dock = 1x9 Quickbar
     * aligned 0.0px directly beneath the 9-column grids.
     *
     * <p>In {@code CATEGORY / SEARCH / HOTBAR} modes: {@code stationSlotRects} has 45 slots (0..44).
     * In {@code INVENTORY} mode: {@code stationSlotRects} has 32 slots: 0..3 = Armor, 4 = Offhand,
     * 5..31 = 3x9 Backpack, plus {@code destroySlotRect} = Trash Well.
     * {@code interactiveRects}: Category tab rows inside {@code base.leftWingRect()}.
     */
    public static StationLayoutGeometry solveCreative(
        float viewportW,
        float viewportH,
        int tabCount,
        int categorySeparatorIndex,
        boolean inventoryMode,
        boolean searchMode,
        boolean canScroll,
        float scrollFraction
    ) {
        return solveCreative(
            viewportW,
            viewportH,
            tabCount,
            categorySeparatorIndex,
            inventoryMode,
            searchMode,
            canScroll,
            scrollFraction,
            0f,
            0f
        );
    }

    /**
     * Solves full-canvas Spatial Studio layout for Creative Mode with an independently scrollable
     * multi-mod category rail (pinned top utility tabs + clipped scrollable category list) and
     * optional right-edge companion dock reservation.
     */
    public static StationLayoutGeometry solveCreative(
        float viewportW,
        float viewportH,
        int tabCount,
        int categorySeparatorIndex,
        boolean inventoryMode,
        boolean searchMode,
        boolean canScroll,
        float scrollFraction,
        float tabScrollFraction,
        float reservedRightLogical
    ) {
        SpatialContainerLayout base = SpatialContainerLayout.solveCreativeStudio(
            viewportW,
            viewportH,
            ContainerKind.CREATIVE,
            244f,
            636f,
            454f,
            86f,
            14f,
            52f,
            6f,
            42f,
            reservedRightLogical
        );

        float s = base.scale();
        Rect rail = base.leftWingRect();
        int safeTabs = Math.max(1, tabCount);
        int sepIdx = (categorySeparatorIndex > 0 && categorySeparatorIndex < safeTabs)
            ? categorySeparatorIndex
            : 0;
        List<Rect> tabRects = new ArrayList<>(safeTabs);
        Rect tabRailViewport = Rect.ZERO;
        Rect tabRailTrack = Rect.ZERO;
        Rect tabRailThumb = Rect.ZERO;
        if (!rail.isEmpty()) {
            float padX = snap(10f * s);
            float topY = rail.y() + snap(38f * s);
            float bottomPad = snap(10f * s);
            boolean hasSep = sepIdx > 0;
            float sepGap = hasSep ? snap(10f * s) : 0f;
            float rowGap = snap(3f * s);
            // Keep every tab row >= 34 logical px so native 16x16 GUI-px (32x32 logical) item
            // icons never touch or overlap vertically across 14..100+ modded creative tabs.
            float rowH = Math.max(34f, snap(35f * s));
            float fullRowW = Math.max(40f, rail.width() - padX * 2f);

            float curY = topY;
            for (int i = 0; i < sepIdx; i++) {
                tabRects.add(new Rect(rail.x() + padX, curY, fullRowW, rowH));
                curY += rowH + rowGap;
            }
            if (hasSep) {
                curY += sepGap - rowGap;
            }

            float catTopY = curY;
            float catClipH = Math.max(rowH, rail.bottom() - bottomPad - catTopY);
            int catCount = Math.max(0, safeTabs - sepIdx);
            float catContentH = catCount > 0
                ? (catCount * rowH + Math.max(0, catCount - 1) * rowGap)
                : 0f;
            boolean tabsNeedScroll = catContentH > catClipH + 0.5f;

            float trackW = tabsNeedScroll ? Math.max(6f, snap(7f * s)) : 0f;
            float trackGap = tabsNeedScroll ? Math.max(5f, snap(6f * s)) : 0f;
            float catRowW = Math.max(40f, fullRowW - trackW - trackGap);
            tabRailViewport = new Rect(rail.x() + padX, catTopY, catRowW, catClipH);

            float maxTabScroll = Math.max(0f, catContentH - catClipH);
            float clampedTabFrac = Math.max(0f, Math.min(1f, tabScrollFraction));
            float tabScrollPx = tabsNeedScroll ? snap(clampedTabFrac * maxTabScroll) : 0f;

            for (int i = sepIdx; i < safeTabs; i++) {
                int rel = i - sepIdx;
                float rowY = catTopY + rel * (rowH + rowGap) - tabScrollPx;
                tabRects.add(new Rect(rail.x() + padX, rowY, catRowW, rowH));
            }
            if (tabsNeedScroll) {
                float trackX = rail.x() + padX + catRowW + trackGap;
                tabRailTrack = new Rect(trackX, catTopY, trackW, catClipH);
                float visibleFrac = Math.max(0.10f, Math.min(0.92f, catClipH / Math.max(1f, catContentH)));
                tabRailThumb = computeScrollThumb(tabRailTrack, true, clampedTabFrac, visibleFrac);
            }
        }

        Rect main = base.workstationCardRect();
        float slotSz = snap(52f * s);
        float slotGap = snap(6f * s);
        float gridStartX = base.hotbarSlotRects().isEmpty()
            ? (main.x() + snap(42f * s))
            : base.hotbarSlotRects().get(0).x();
        float row9W = slotSz * 9f + slotGap * 8f;

        List<Rect> stationSlots = new ArrayList<>(inventoryMode ? 32 : 45);
        Rect primaryWidget = Rect.ZERO;
        Rect previewStage = Rect.ZERO;
        Rect previewPedestal = Rect.ZERO;
        Rect track = Rect.ZERO;
        Rect thumb = Rect.ZERO;
        Rect destroyRect = Rect.ZERO;
        Rect infoRect = Rect.ZERO;

        if (!inventoryMode) {
            float barTop = main.y() + snap(14f * s);
            float barH = snap(36f * s);
            if (searchMode) {
                primaryWidget = new Rect(gridStartX, barTop, row9W, barH);
            } else {
                infoRect = new Rect(gridStartX, barTop, row9W, barH);
            }

            float gridTop = barTop + barH + snap(14f * s);
            float rowGapY = snap(12f * s);
            float gridH = slotSz * 5f + rowGapY * 4f;
            float availH = Math.max(gridH, main.bottom() - snap(16f * s) - gridTop);
            float startY = gridTop + snap((availH - gridH) * 0.35f);
            for (int r = 0; r < 5; r++) {
                for (int c = 0; c < 9; c++) {
                    stationSlots.add(new Rect(
                        gridStartX + c * (slotSz + slotGap),
                        startY + r * (slotSz + rowGapY),
                        slotSz,
                        slotSz
                    ));
                }
            }

            float trackW = snap(10f * s);
            float trackX = gridStartX + row9W + snap(18f * s);
            track = new Rect(trackX, startY, trackW, gridH);
            thumb = computeScrollThumb(track, canScroll, scrollFraction, 0.16f);
        } else {
            // Survival Inventory tab inside Creative Studio:
            // Top band = 2x2 Armor + 3D Player Showcase + Offhand + Destroy Trash Well.
            // Bottom band = 3x9 Backpack column-aligned 0.0px directly with Quickbar below.
            float topBandY = main.y() + snap(40f * s);
            float topBandH = snap(178f * s);
            float armorSz = snap(48f * s);
            float armorGap = snap(12f * s);
            float armorGridSz = armorSz * 2f + armorGap;
            float armorStartY = topBandY + snap((topBandH - armorGridSz) * 0.5f);
            // 0..3: Helmet, Chestplate, Leggings, Boots in crisp 2x2 grid
            stationSlots.add(new Rect(gridStartX, armorStartY, armorSz, armorSz));
            stationSlots.add(new Rect(gridStartX + armorSz + armorGap, armorStartY, armorSz, armorSz));
            stationSlots.add(new Rect(gridStartX, armorStartY + armorSz + armorGap, armorSz, armorSz));
            stationSlots.add(new Rect(gridStartX + armorSz + armorGap, armorStartY + armorSz + armorGap, armorSz, armorSz));

            float stageX = gridStartX + armorGridSz + snap(24f * s);
            float stageW = snap(176f * s);
            previewStage = new Rect(stageX, topBandY, stageW, topBandH);
            float pedW = snap(148f * s);
            float pedH = snap(12f * s);
            previewPedestal = new Rect(
                stageX + snap((stageW - pedW) * 0.5f),
                previewStage.bottom() - pedH,
                pedW,
                pedH
            );

            float rightColX = previewStage.right() + snap(24f * s);
            float offSz = snap(50f * s);
            float destroySz = snap(56f * s);
            Rect offhandSlot = new Rect(rightColX, topBandY + snap(18f * s), offSz, offSz);
            stationSlots.add(offhandSlot);
            destroyRect = new Rect(rightColX + offSz + snap(24f * s), topBandY + snap(15f * s), destroySz, destroySz);
            infoRect = new Rect(rightColX, offhandSlot.bottom() + snap(18f * s), Math.max(80f, gridStartX + row9W - rightColX), snap(58f * s));

            // Bottom 3x9 Backpack (indices 5..31 in stationSlots)
            float bagHeaderY = main.y() + snap(236f * s);
            float bagRowGap = snap(6f * s);
            float bagGridH = slotSz * 3f + bagRowGap * 2f;
            float bagStartY = bagHeaderY + snap(26f * s)
                + snap((main.bottom() - snap(14f * s) - (bagHeaderY + snap(26f * s)) - bagGridH) * 0.5f);
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 9; c++) {
                    stationSlots.add(new Rect(
                        gridStartX + c * (slotSz + slotGap),
                        bagStartY + r * (slotSz + bagRowGap),
                        slotSz,
                        slotSz
                    ));
                }
            }
        }

        return new StationLayoutGeometry(
            base,
            stationSlots,
            primaryWidget,
            Rect.ZERO,
            previewStage,
            previewPedestal,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO,
            infoRect,
            Rect.ZERO,
            track,
            thumb,
            Rect.ZERO,
            Rect.ZERO,
            destroyRect,
            tabRects,
            List.of(),
            tabRailViewport,
            tabRailTrack,
            tabRailThumb
        );
    }

    /**
     * Computes the maximum vertical scroll travel (in logical pixels) for the Creative category
     * navigation rail, returning {@code 0f} when every category fits without scrolling.
     */
    public static float computeCreativeMaxTabScroll(
        StationLayoutGeometry geometry,
        int tabCount,
        int categorySeparatorIndex
    ) {
        if (geometry == null || geometry.secondaryScrollViewportRect().isEmpty()) {
            return 0f;
        }
        int safeTabs = Math.max(1, tabCount);
        int sepIdx = (categorySeparatorIndex > 0 && categorySeparatorIndex < safeTabs)
            ? categorySeparatorIndex
            : 0;
        int catCount = Math.max(0, safeTabs - sepIdx);
        if (catCount <= 0) {
            return 0f;
        }
        float s = geometry.base().scale();
        float rowGap = snap(3f * s);
        float rowH = Math.max(34f, snap(35f * s));
        float catContentH = catCount * rowH + Math.max(0, catCount - 1) * rowGap;
        return Math.max(0f, catContentH - geometry.secondaryScrollViewportRect().height());
    }

    static Rect computeScrollThumb(Rect track, boolean canScroll, float scrollFraction, float minFrac) {
        if (track.isEmpty()) {
            return Rect.ZERO;
        }
        if (!canScroll) {
            return track;
        }
        float thumbH = Math.max(24f, Math.round(track.height() * minFrac));
        float travel = Math.max(0f, track.height() - thumbH);
        float y = track.y() + Math.round(travel * Math.max(0f, Math.min(1f, scrollFraction)));
        return new Rect(track.x(), y, track.width(), thumbH);
    }

    private static float snap(float value) {
        return Math.round(value);
    }
}
