package io.github.richasy.hearthharvest.api.fishing;

/**
 * Four excitement tiers shared by Pearl Oyster shucking, physical Sunken Crate unboxing rituals,
 * Drift Bottle discoveries, and Ecology Pond morning surprise gifts.
 */
public enum BlindBoxRarity {
    COMMON("common", 0xDCE3E8, 0.95F, 8, "hearthharvest.rarity.common"),
    UNCOMMON("uncommon", 0x5CE07A, 1.12F, 14, "hearthharvest.rarity.uncommon"),
    RARE("rare", 0xB873FF, 1.32F, 22, "hearthharvest.rarity.rare"),
    LEGENDARY("legendary", 0xFFD24D, 1.55F, 34, "hearthharvest.rarity.legendary");

    private final String serializedName;
    private final int colorRgb;
    private final float chimePitch;
    private final int particleBurstCount;
    private final String translationKey;

    BlindBoxRarity(String serializedName, int colorRgb, float chimePitch, int particleBurstCount, String translationKey) {
        this.serializedName = serializedName;
        this.colorRgb = colorRgb;
        this.chimePitch = chimePitch;
        this.particleBurstCount = particleBurstCount;
        this.translationKey = translationKey;
    }

    public String serializedName() {
        return serializedName;
    }

    public int colorRgb() {
        return colorRgb;
    }

    public float chimePitch() {
        return chimePitch;
    }

    public int particleBurstCount() {
        return particleBurstCount;
    }

    public String translationKey() {
        return translationKey;
    }
}
