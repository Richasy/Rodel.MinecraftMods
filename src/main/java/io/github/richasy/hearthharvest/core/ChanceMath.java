package io.github.richasy.hearthharvest.core;

/** Pure drop-probability math for Fortune-scaled cutting outputs, independent of Minecraft bootstrap. */
public final class ChanceMath {
    private ChanceMath() {}

    public static float effectiveChance(float baseChance, int fortuneLevel) {
        if (baseChance >= 1.0F) {
            return 1.0F;
        }
        return Math.min(1.0F, Math.max(0.0F, baseChance + Math.max(0, fortuneLevel) * 0.1F));
    }
}
