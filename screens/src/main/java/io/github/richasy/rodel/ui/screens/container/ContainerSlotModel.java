package io.github.richasy.rodel.ui.screens.container;

import io.github.richasy.rodel.ui.core.scene.Rect;

/**
 * Immutable pure-Java projection of a single live Minecraft container {@code Slot} mapped into
 * Rodel's Spatial Field Studio in logical pixels ({@code DESIGN_SCALE = 0.5f}).
 */
public record ContainerSlotModel(
    int slotIndex,
    Rect rectLogical,
    SlotKind kind,
    boolean active,
    boolean highlightable,
    boolean hasItem,
    boolean hovered,
    boolean quickCraftTarget,
    boolean disabledOrLocked,
    boolean selectedHotbar,
    boolean calloutTickRight,
    String microBadge
) {
    public ContainerSlotModel {
        rectLogical = rectLogical != null ? rectLogical : Rect.ZERO;
        kind = kind != null ? kind : SlotKind.STANDARD;
        microBadge = microBadge != null ? microBadge : "";
    }

    /**
     * Visual and semantic role of a container slot well.
     */
    public enum SlotKind {
        STANDARD,
        HOTBAR,
        OUTPUT_STANDARD,
        OUTPUT_LARGE,
        ARMOR_HELMET,
        ARMOR_CHESTPLATE,
        ARMOR_LEGGINGS,
        ARMOR_BOOTS,
        OFFHAND_SHIELD,
        FUEL,
        INGREDIENT,
        LOCKED_CRAFTER
    }
}
