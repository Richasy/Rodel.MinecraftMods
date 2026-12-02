package io.github.richasy.hearthharvest.api.fishing;

/** Culinary fillet output grouping preventing inventory bloat across 22 fish species. */
public enum FishFilletKind {
    WHITE_FILLET("hearthharvest:white_fish_fillet"),
    FATTY_FILLET("hearthharvest:fatty_fish_fillet"),
    EEL_CUT("hearthharvest:eel_cut"),
    MAGMA_CUT("hearthharvest:magma_fish_cut"),
    VOID_FILLET("hearthharvest:void_fish_fillet"),
    COD_SLICE("hearthharvest:cod_slice"),
    SALMON_SLICE("hearthharvest:salmon_slice"),
    NONE("");

    private final String itemId;

    FishFilletKind(String itemId) {
        this.itemId = itemId;
    }

    public String itemId() {
        return itemId;
    }
}
