package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.fishing.FishFilletKind;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;

/**
 * Pure Cutting Board filleting and clam pearl-drop math for caught fish and coastal shellfish.
 */
public final class FishFilletCalculator {
    /** Deterministic output of filleting a single fish on the Cutting Board. */
    public record FilletResult(
        String filletItemId,
        int filletCount,
        String roeItemId,
        int roeCount,
        boolean dropBoneMeal
    ) {}

    private FishFilletCalculator() {}

    /**
     * Computes fillet yield, roe yield, and bone-meal byproduct for a fish species and grade.
     */
    public static FilletResult computeFillet(
        FishSpeciesDef species,
        FishGrade grade,
        int fortuneLevel,
        float roeRoll01
    ) {
        if (species == null) {
            return new FilletResult("", 0, "", 0, false);
        }

        FishGrade safeGrade = grade == null ? FishGrade.STANDARD : grade;
        int safeFortune = Math.max(0, fortuneLevel);
        float roll = clampUnit(roeRoll01);

        FishFilletKind kind = species.filletKind() == null ? FishFilletKind.NONE : species.filletKind();
        int filletCount;
        if (kind == FishFilletKind.NONE) {
            filletCount = 0;
        } else {
            int baseCount = switch (safeGrade) {
                case STANDARD -> 2;
                case PLUMP -> roll < 0.50F ? 3 : 4;
                case TROPHY -> roll < 0.50F ? 5 : 6;
            };
            filletCount = baseCount + Math.min(2, safeFortune);
        }

        String roeId = species.roeItemId() == null ? "" : species.roeItemId();
        int roeCount = 0;
        if (!roeId.isEmpty()) {
            roeCount = switch (safeGrade) {
                case STANDARD -> roll < 0.15F ? 1 : 0;
                case PLUMP -> roll < 0.55F ? 1 : 0;
                case TROPHY -> roll < 0.45F ? 2 : 1;
            };
        }

        boolean dropBoneMeal = kind != FishFilletKind.NONE;
        return new FilletResult(kind.itemId(), filletCount, roeId, roeCount, dropBoneMeal);
    }

    /**
     * Returns true when shucking/opening a clam drops a bonus pearl (12% base + 6% per Fortune, capped at 45%).
     */
    public static boolean shouldClamDropPearl(float roll01, int fortuneLevel) {
        float roll = clampUnit(roll01);
        int safeFortune = Math.max(0, fortuneLevel);
        float chance = Math.min(0.45F, 0.12F + safeFortune * 0.06F);
        return roll < chance;
    }

    private static float clampUnit(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(0.999999F, value));
    }
}
