package io.github.richasy.rodel.ui.screens.container;

import io.github.richasy.rodel.ui.core.scene.IconId;

import java.util.List;

/**
 * Immutable pure-Java ViewModel for Rodel's open-air Spatial Field Studio container screens.
 */
public record ContainerChromeState(
    ContainerKind kind,
    String title,
    IconId headerIcon,
    SpatialContainerLayout layout,
    boolean hasCatalogToggle,
    boolean catalogOpen,
    boolean craftResultReady,
    PlayerTelemetry telemetry,
    List<ContainerSlotModel> slots,
    SideCatalogState catalog,
    List<StatusEffectItem> statusEffects,
    float pointerLogicalX,
    float pointerLogicalY,
    ContainerStationState station
) {
    public static final ContainerChromeState EMPTY = new ContainerChromeState(
        ContainerKind.SURVIVAL_INVENTORY,
        "",
        IconId.BACKPACK,
        SpatialContainerLayout.EMPTY,
        false,
        false,
        false,
        PlayerTelemetry.EMPTY,
        List.of(),
        SideCatalogState.HIDDEN,
        List.of(),
        -10_000f,
        -10_000f,
        ContainerStationState.NONE
    );

    public ContainerChromeState(
        ContainerKind kind,
        String title,
        IconId headerIcon,
        SpatialContainerLayout layout,
        boolean hasCatalogToggle,
        boolean catalogOpen,
        boolean craftResultReady,
        PlayerTelemetry telemetry,
        List<ContainerSlotModel> slots,
        SideCatalogState catalog,
        List<StatusEffectItem> statusEffects,
        float pointerLogicalX,
        float pointerLogicalY
    ) {
        this(
            kind,
            title,
            headerIcon,
            layout,
            hasCatalogToggle,
            catalogOpen,
            craftResultReady,
            telemetry,
            slots,
            catalog,
            statusEffects,
            pointerLogicalX,
            pointerLogicalY,
            ContainerStationState.NONE
        );
    }

    public ContainerChromeState {
        title = title != null ? title : "";
        headerIcon = headerIcon != null ? headerIcon : IconId.BOX;
        layout = layout != null ? layout : SpatialContainerLayout.EMPTY;
        telemetry = telemetry != null ? telemetry : PlayerTelemetry.EMPTY;
        slots = slots != null ? List.copyOf(slots) : List.of();
        catalog = catalog != null ? catalog : SideCatalogState.HIDDEN;
        statusEffects = statusEffects != null ? List.copyOf(statusEffects) : List.of();
        station = station != null ? station : ContainerStationState.NONE;
    }

    /**
     * Live survival telemetry for the frameless header, character plinth, backpack occupancy meter,
     * and Crafting Table output readout.
     */
    public record PlayerTelemetry(
        String playerName,
        int health,
        int maxHealth,
        int armor,
        int food,
        int experienceLevel,
        int backpackUsed,
        int backpackTotal,
        int selectedHotbarSlot,
        String craftedResultName,
        int craftedResultCount
    ) {
        public static final PlayerTelemetry EMPTY = new PlayerTelemetry("", 20, 20, 0, 20, 0, 0, 27, 0, "", 0);

        public PlayerTelemetry {
            playerName = playerName != null ? playerName : "";
            craftedResultName = craftedResultName != null ? craftedResultName : "";
        }
    }

    /**
     * Active status effect item integrated into the Quick Workbench utility bay.
     */
    public record StatusEffectItem(
        String id,
        String displayName,
        String amplifierRoman,
        String durationText,
        boolean lowDurationWarning,
        boolean beneficial,
        boolean ambient
    ) {
        public StatusEffectItem {
            id = id != null ? id : "";
            displayName = displayName != null ? displayName : "";
            amplifierRoman = amplifierRoman != null ? amplifierRoman : "";
            durationText = durationText != null ? durationText : "";
        }
    }
}
