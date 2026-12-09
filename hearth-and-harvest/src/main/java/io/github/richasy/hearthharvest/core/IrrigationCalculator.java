package io.github.richasy.hearthharvest.core;

/**
 * Pure domain math governing Copper Sprinkler hydration/rotation, Copper Watering Can capacity
 * indicator, and Scarecrow friendly growth-aura soft stacking.
 */
public final class IrrigationCalculator {
    public static final int WATERING_CAN_MAX_CHARGES = 32;
    public static final float SPRINKLER_DEGREES_PER_TICK = 10.0F;
    public static final int WATERING_CAN_BAR_COLOR = 0x3FA9F5;

    private IrrigationCalculator() {}

    /** Returns true when {@code (tx, ty, tz)} falls within a sprinkler's square radius and vertical band. */
    public static boolean isWithinSprinklerRange(
        int sx,
        int sy,
        int sz,
        int tx,
        int ty,
        int tz,
        int radius
    ) {
        int r = Math.max(0, radius);
        return Math.abs(tx - sx) <= r
            && Math.abs(tz - sz) <= r
            && ty >= sy - 1
            && ty <= sy + 1;
    }

    /** Returns true when {@code (tx, ty, tz)} falls inside a Scarecrow's gentle crop growth aura. */
    public static boolean isWithinScarecrowAura(
        int cx,
        int cy,
        int cz,
        int tx,
        int ty,
        int tz,
        int radius
    ) {
        int r = Math.max(0, radius);
        return Math.abs(tx - cx) <= r
            && Math.abs(tz - cz) <= r
            && Math.abs(ty - cy) <= 2;
    }

    /** Computes smooth rotor-arm angle in degrees [0, 360) for the Copper Sprinkler BER. */
    public static float sprinklerRotorDegrees(long gameTime, float partialTick, boolean active) {
        if (!active) {
            return 0.0F;
        }
        float raw = ((gameTime % 36000L) + Math.max(0.0F, Math.min(1.0F, partialTick))) * SPRINKLER_DEGREES_PER_TICK;
        float wrapped = raw % 360.0F;
        return wrapped < 0.0F ? wrapped + 360.0F : wrapped;
    }

    /** Computes Minecraft's 0..13 durability-style water level bar width for the Copper Watering Can. */
    public static int wateringCanBarWidth(int charges, int maxCharges) {
        if (maxCharges <= 0) {
            return 0;
        }
        int clamped = Math.max(0, Math.min(maxCharges, charges));
        return Math.round(clamped * 13.0F / maxCharges);
    }

    /**
     * Computes effective Scarecrow growth probability with gentle diminishing returns when
     * multiple scarecrows overlap (1 -> 1.0x, 2 -> 1.25x, 3+ -> 1.4x, clamped to [0, 1]).
     */
    public static float scarecrowEffectiveChance(float baseChance, int overlappingScarecrows) {
        if (overlappingScarecrows <= 0 || baseChance <= 0.0F) {
            return 0.0F;
        }
        float scale = switch (overlappingScarecrows) {
            case 1 -> 1.0F;
            case 2 -> 1.25F;
            default -> 1.40F;
        };
        return Math.min(1.0F, Math.max(0.0F, baseChance * scale));
    }
}
