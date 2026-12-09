package io.github.richasy.hearthharvest.core;

/**
 * Pure domain math for the Backstabbing knife enchantment: determines whether an attacker strikes
 * from behind the target's horizontal facing half-space and computes the level-scaled damage boost.
 */
public final class BackstabbingCalculator {
    /** Bonus damage fraction added per enchantment level (+20% per level: 1.2x / 1.4x / 1.6x). */
    public static final float DAMAGE_BONUS_PER_LEVEL = 0.20F;

    private static final double MIN_VECTOR_LENGTH_SQ = 1.0E-6;

    private BackstabbingCalculator() {}

    /**
     * Returns {@code true} when the attacker lies behind the target's horizontal look direction
     * (within the rear 180-degree hemisphere).
     *
     * @param targetLookX target horizontal look X component
     * @param targetLookZ target horizontal look Z component
     * @param attackerX   attacker world X position
     * @param attackerZ   attacker world Z position
     * @param targetX     target world X position
     * @param targetZ     target world Z position
     * @return {@code true} when the strike qualifies as a backstab
     */
    public static boolean isBehindTarget(
        double targetLookX,
        double targetLookZ,
        double attackerX,
        double attackerZ,
        double targetX,
        double targetZ
    ) {
        double lookLenSq = targetLookX * targetLookX + targetLookZ * targetLookZ;
        if (lookLenSq < MIN_VECTOR_LENGTH_SQ) {
            return false;
        }
        double attackDx = targetX - attackerX;
        double attackDz = targetZ - attackerZ;
        double attackLenSq = attackDx * attackDx + attackDz * attackDz;
        if (attackLenSq < MIN_VECTOR_LENGTH_SQ) {
            return false;
        }
        double dot = (targetLookX * attackDx + targetLookZ * attackDz) / Math.sqrt(lookLenSq * attackLenSq);
        return dot > 0.0;
    }

    /**
     * Returns the damage multiplier for a given Backstabbing enchantment level.
     *
     * @param enchantmentLevel enchantment level (0 or negative returns 1.0)
     * @return multiplicative damage scale
     */
    public static float damageMultiplier(int enchantmentLevel) {
        if (enchantmentLevel <= 0) {
            return 1.0F;
        }
        return 1.0F + DAMAGE_BONUS_PER_LEVEL * enchantmentLevel;
    }

    /**
     * Computes boosted backstab damage from the base incoming attack amount.
     *
     * @param baseDamage       incoming melee damage
     * @param enchantmentLevel Backstabbing enchantment level
     * @return scaled damage amount
     */
    public static float computeDamage(float baseDamage, int enchantmentLevel) {
        if (baseDamage <= 0.0F || enchantmentLevel <= 0) {
            return baseDamage;
        }
        return baseDamage * damageMultiplier(enchantmentLevel);
    }
}
