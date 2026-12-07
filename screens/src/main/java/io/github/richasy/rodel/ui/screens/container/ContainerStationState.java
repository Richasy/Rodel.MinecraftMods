package io.github.richasy.rodel.ui.screens.container;

/**
 * Pure-Java station payload attached to {@link ContainerChromeState} for Batch 2–6 container
 * screens. Keeps Batch 1 Survival Inventory and Crafting Table unaffected via {@link #NONE}.
 */
public record ContainerStationState(
    StationLayoutGeometry geometry,
    ContainerStationModel model,
    boolean showTextInput,
    boolean textInputEnabled,
    String textInputValue,
    String textInputPlaceholder,
    int textInputMaxLength,
    String headerMetaOverride
) {
    public static final ContainerStationState NONE = new ContainerStationState(
        StationLayoutGeometry.EMPTY,
        ContainerStationModel.NONE,
        false,
        false,
        "",
        "",
        50,
        ""
    );

    public ContainerStationState {
        geometry = geometry != null ? geometry : StationLayoutGeometry.EMPTY;
        model = model != null ? model : ContainerStationModel.NONE;
        textInputValue = textInputValue != null ? textInputValue : "";
        textInputPlaceholder = textInputPlaceholder != null ? textInputPlaceholder : "";
        textInputMaxLength = Math.max(1, textInputMaxLength);
        headerMetaOverride = headerMetaOverride != null ? headerMetaOverride : "";
    }

    public static ContainerStationState of(StationLayoutGeometry geometry, ContainerStationModel model) {
        return new ContainerStationState(geometry, model, false, false, "", "", 50, "");
    }

    public static ContainerStationState withHeaderMeta(
        StationLayoutGeometry geometry,
        ContainerStationModel model,
        String headerMetaOverride
    ) {
        return new ContainerStationState(geometry, model, false, false, "", "", 50, headerMetaOverride);
    }

    public boolean isActive() {
        return !(model instanceof ContainerStationModel.None);
    }
}
