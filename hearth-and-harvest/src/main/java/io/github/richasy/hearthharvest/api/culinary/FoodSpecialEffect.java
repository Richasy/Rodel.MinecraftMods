package io.github.richasy.hearthharvest.api.culinary;

/**
 * Declarative special consumption effect executed by both hand-consumed items and direct table eating,
 * and surfaced automatically in native food tooltips.
 */
public enum FoodSpecialEffect {
    NONE(null),
    HEAL_LIGHT("tooltip.hearthharvest.melon_juice"),
    EXTINGUISH_FIRE("tooltip.hearthharvest.melon_popsicle"),
    CLEAR_ONE_EFFECT("tooltip.hearthharvest.milk_bottle"),
    CLEAR_ONE_HARMFUL_EFFECT("tooltip.hearthharvest.hot_cocoa"),
    SOBER_TIPSY("tooltip.hearthharvest.sober_tipsy"),
    TIPSY_MILD("tooltip.hearthharvest.tipsy_mild"),
    TIPSY_STRONG("tooltip.hearthharvest.tipsy_strong");

    private final String tooltipKey;

    FoodSpecialEffect(String tooltipKey) {
        this.tooltipKey = tooltipKey;
    }

    /** Optional localization key describing this special action in tooltips. */
    public String tooltipKey() {
        return tooltipKey;
    }

    public boolean hasTooltip() {
        return tooltipKey != null;
    }
}
