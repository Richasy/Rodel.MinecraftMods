package io.github.richasy.rodel.ui.screens.container;

import io.github.richasy.rodel.ui.core.scene.Rect;

import java.util.List;

/**
 * Pure-Java immutable spatial geometry for Batch 2–6 container workstations, wrapping a canonical
 * {@link SpatialContainerLayout} chassis plus station-specific slots, progress gauges, previews,
 * scrollbars, inputs, and interactive zones in Rodel logical pixels.
 */
public record StationLayoutGeometry(
    SpatialContainerLayout base,
    List<Rect> stationSlotRects,
    Rect primaryWidgetRect,
    Rect secondaryWidgetRect,
    Rect previewStageRect,
    Rect previewPedestalRect,
    Rect progressPrimaryRect,
    Rect progressSecondaryRect,
    Rect arrowRect,
    Rect infoReadoutRect,
    Rect capacityBarRect,
    Rect scrollbarTrackRect,
    Rect scrollbarThumbRect,
    Rect confirmButtonRect,
    Rect cancelButtonRect,
    Rect destroySlotRect,
    List<Rect> interactiveRects,
    List<Rect> secondaryInteractiveRects,
    Rect secondaryScrollViewportRect,
    Rect secondaryScrollTrackRect,
    Rect secondaryScrollThumbRect
) {
    public StationLayoutGeometry(
        SpatialContainerLayout base,
        List<Rect> stationSlotRects,
        Rect primaryWidgetRect,
        Rect secondaryWidgetRect,
        Rect previewStageRect,
        Rect previewPedestalRect,
        Rect progressPrimaryRect,
        Rect progressSecondaryRect,
        Rect arrowRect,
        Rect infoReadoutRect,
        Rect capacityBarRect,
        Rect scrollbarTrackRect,
        Rect scrollbarThumbRect,
        Rect confirmButtonRect,
        Rect cancelButtonRect,
        Rect destroySlotRect,
        List<Rect> interactiveRects,
        List<Rect> secondaryInteractiveRects
    ) {
        this(
            base,
            stationSlotRects,
            primaryWidgetRect,
            secondaryWidgetRect,
            previewStageRect,
            previewPedestalRect,
            progressPrimaryRect,
            progressSecondaryRect,
            arrowRect,
            infoReadoutRect,
            capacityBarRect,
            scrollbarTrackRect,
            scrollbarThumbRect,
            confirmButtonRect,
            cancelButtonRect,
            destroySlotRect,
            interactiveRects,
            secondaryInteractiveRects,
            Rect.ZERO,
            Rect.ZERO,
            Rect.ZERO
        );
    }

    public static final StationLayoutGeometry EMPTY = new StationLayoutGeometry(
        SpatialContainerLayout.EMPTY,
        List.of(),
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
        List.of(),
        Rect.ZERO,
        Rect.ZERO,
        Rect.ZERO
    );

    public StationLayoutGeometry {
        base = base != null ? base : SpatialContainerLayout.EMPTY;
        stationSlotRects = stationSlotRects != null ? List.copyOf(stationSlotRects) : List.of();
        primaryWidgetRect = primaryWidgetRect != null ? primaryWidgetRect : Rect.ZERO;
        secondaryWidgetRect = secondaryWidgetRect != null ? secondaryWidgetRect : Rect.ZERO;
        previewStageRect = previewStageRect != null ? previewStageRect : Rect.ZERO;
        previewPedestalRect = previewPedestalRect != null ? previewPedestalRect : Rect.ZERO;
        progressPrimaryRect = progressPrimaryRect != null ? progressPrimaryRect : Rect.ZERO;
        progressSecondaryRect = progressSecondaryRect != null ? progressSecondaryRect : Rect.ZERO;
        arrowRect = arrowRect != null ? arrowRect : Rect.ZERO;
        infoReadoutRect = infoReadoutRect != null ? infoReadoutRect : Rect.ZERO;
        capacityBarRect = capacityBarRect != null ? capacityBarRect : Rect.ZERO;
        scrollbarTrackRect = scrollbarTrackRect != null ? scrollbarTrackRect : Rect.ZERO;
        scrollbarThumbRect = scrollbarThumbRect != null ? scrollbarThumbRect : Rect.ZERO;
        confirmButtonRect = confirmButtonRect != null ? confirmButtonRect : Rect.ZERO;
        cancelButtonRect = cancelButtonRect != null ? cancelButtonRect : Rect.ZERO;
        destroySlotRect = destroySlotRect != null ? destroySlotRect : Rect.ZERO;
        interactiveRects = interactiveRects != null ? List.copyOf(interactiveRects) : List.of();
        secondaryInteractiveRects = secondaryInteractiveRects != null
            ? List.copyOf(secondaryInteractiveRects)
            : List.of();
        secondaryScrollViewportRect = secondaryScrollViewportRect != null ? secondaryScrollViewportRect : Rect.ZERO;
        secondaryScrollTrackRect = secondaryScrollTrackRect != null ? secondaryScrollTrackRect : Rect.ZERO;
        secondaryScrollThumbRect = secondaryScrollThumbRect != null ? secondaryScrollThumbRect : Rect.ZERO;
    }

    public Rect stationSlot(int index) {
        return (index >= 0 && index < stationSlotRects.size()) ? stationSlotRects.get(index) : Rect.ZERO;
    }

    public Rect interactive(int index) {
        return (index >= 0 && index < interactiveRects.size()) ? interactiveRects.get(index) : Rect.ZERO;
    }

    public Rect secondaryInteractive(int index) {
        return (index >= 0 && index < secondaryInteractiveRects.size())
            ? secondaryInteractiveRects.get(index)
            : Rect.ZERO;
    }

    /**
     * Shifts this entire station geometry horizontally when adapting a single-column workstation
     * or storage container for right-anchored immersive camera composition.
     */
    public StationLayoutGeometry withFraming(ContainerFramingMode mode) {
        return withFraming(mode, 0f);
    }

    public StationLayoutGeometry withFraming(ContainerFramingMode mode, float extraRightMarginLogical) {
        SpatialContainerLayout shiftedBase = base.withFraming(mode, extraRightMarginLogical);
        if (shiftedBase == base) {
            return this;
        }
        float dx = shiftedBase.studioBounds().x() - base.studioBounds().x();
        return new StationLayoutGeometry(
            shiftedBase,
            SpatialContainerLayout.shiftRectsX(stationSlotRects, dx),
            SpatialContainerLayout.shiftRectX(primaryWidgetRect, dx),
            SpatialContainerLayout.shiftRectX(secondaryWidgetRect, dx),
            SpatialContainerLayout.shiftRectX(previewStageRect, dx),
            SpatialContainerLayout.shiftRectX(previewPedestalRect, dx),
            SpatialContainerLayout.shiftRectX(progressPrimaryRect, dx),
            SpatialContainerLayout.shiftRectX(progressSecondaryRect, dx),
            SpatialContainerLayout.shiftRectX(arrowRect, dx),
            SpatialContainerLayout.shiftRectX(infoReadoutRect, dx),
            SpatialContainerLayout.shiftRectX(capacityBarRect, dx),
            SpatialContainerLayout.shiftRectX(scrollbarTrackRect, dx),
            SpatialContainerLayout.shiftRectX(scrollbarThumbRect, dx),
            SpatialContainerLayout.shiftRectX(confirmButtonRect, dx),
            SpatialContainerLayout.shiftRectX(cancelButtonRect, dx),
            SpatialContainerLayout.shiftRectX(destroySlotRect, dx),
            SpatialContainerLayout.shiftRectsX(interactiveRects, dx),
            SpatialContainerLayout.shiftRectsX(secondaryInteractiveRects, dx),
            SpatialContainerLayout.shiftRectX(secondaryScrollViewportRect, dx),
            SpatialContainerLayout.shiftRectX(secondaryScrollTrackRect, dx),
            SpatialContainerLayout.shiftRectX(secondaryScrollThumbRect, dx)
        );
    }
}
