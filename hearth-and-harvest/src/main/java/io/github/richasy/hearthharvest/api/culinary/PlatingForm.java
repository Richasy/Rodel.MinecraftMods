package io.github.richasy.hearthharvest.api.culinary;

import net.minecraft.util.StringRepresentable;

/**
 * 3D table presentation archetype shared by the universal data-driven Plated Dish block.
 * Each form corresponds to an independent, resource-pack-replaceable base vessel model.
 */
public enum PlatingForm implements StringRepresentable {
    /** Not placeable on tables (e.g. raw seeds or dedicated full Feast/Pie blocks). */
    NONE("none", 0),
    /** Deep wooden bowl presentation for soups, stews, salads, and broths. */
    BOWL("bowl", 1),
    /** Wooden serving plate presentation for hearty plated entrees and pasta. */
    PLATE("plate", 1),
    /** Compact stacked platter presentation for burgers, sandwiches, rolls, slices, and snacks. */
    HANDHELD("handheld", 2),
    /** Tall glass bottle presentation for ciders, juices, cocoa, and bottled beverages. */
    BOTTLE("bottle", 3),
    /** Mug / teacup presentation reserved for cups, teas, and future copper mugs/tankards. */
    CUP("cup", 3);

    private final String serializedName;
    private final int maxDisplayCount;

    PlatingForm(String serializedName, int maxDisplayCount) {
        this.serializedName = serializedName;
        this.maxDisplayCount = maxDisplayCount;
    }

    /** Maximum identical portions that can be arranged on a single plated-dish block. */
    public int maxDisplayCount() {
        return maxDisplayCount;
    }

    /** Returns true when items with this form can be placed on tables via the universal Plated Dish block. */
    public boolean isPlaceable() {
        return this != NONE && maxDisplayCount > 0;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }
}
