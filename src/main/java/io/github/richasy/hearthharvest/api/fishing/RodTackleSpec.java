package io.github.richasy.hearthharvest.api.fishing;

/**
 * Modular rod customization snapshot stored via {@code HearthComponents.ROD_TACKLE}.
 * Pure Java record so offline calculators can evaluate tackle effects deterministically.
 */
public record RodTackleSpec(String hookId, String bobberId, String baitId) {
    public static final RodTackleSpec EMPTY = new RodTackleSpec("", "", "");

    public static final String HOOK_STEADY = "hearthharvest:barbed_steady_hook";
    public static final String HOOK_LIVE_CATCH = "hearthharvest:live_catch_hook";
    public static final String HOOK_DREDGE = "hearthharvest:dredge_claw_hook";
    public static final String HOOK_LAVA = "hearthharvest:obsidian_lava_hook";
    public static final String HOOK_VOID = "hearthharvest:void_resonance_hook";

    public static final String BOBBER_CORK = "hearthharvest:cork_wide_bobber";
    public static final String BOBBER_BELL = "hearthharvest:copper_bell_bobber";
    public static final String BOBBER_LUMINOUS = "hearthharvest:luminous_jelly_bobber";
    public static final String BOBBER_TROPHY = "hearthharvest:trophy_lure_bobber";

    public static final String BAIT_WORM = "hearthharvest:garden_worm";
    public static final String BAIT_GRAIN = "hearthharvest:grain_bait";
    public static final String BAIT_SHRIMP = "hearthharvest:shrimp_bait";
    public static final String BAIT_LAVA = "hearthharvest:spicy_lava_bait";
    public static final String BAIT_VOID = "hearthharvest:chorus_void_bait";

    public RodTackleSpec {
        hookId = hookId == null ? "" : hookId;
        bobberId = bobberId == null ? "" : bobberId;
        baitId = baitId == null ? "" : baitId;
    }

    public boolean isEmpty() {
        return hookId.isEmpty() && bobberId.isEmpty() && baitId.isEmpty();
    }

    public boolean canFishLava() {
        return HOOK_LAVA.equals(hookId);
    }

    public boolean canFishVoid() {
        return HOOK_VOID.equals(hookId);
    }

    public boolean isLiveCatch() {
        return HOOK_LIVE_CATCH.equals(hookId);
    }

    public boolean isDredgeHook() {
        return HOOK_DREDGE.equals(hookId);
    }

    public boolean isSteadyHook() {
        return HOOK_STEADY.equals(hookId);
    }

    public boolean hasBait() {
        return !baitId.isEmpty();
    }

    public float sweetZoneWidthBonus() {
        float bonus = 0.0F;
        if (BOBBER_CORK.equals(bobberId)) {
            bonus += 0.11F;
        }
        if (HOOK_STEADY.equals(hookId)) {
            bonus += 0.05F;
        }
        return bonus;
    }

    public float escapeDecayMultiplier() {
        return HOOK_STEADY.equals(hookId) ? 0.65F : 1.0F;
    }

    public float biteWaitMultiplier() {
        float mult = 1.0F;
        if (BOBBER_BELL.equals(bobberId)) {
            mult *= 0.72F;
        }
        if (hasBait()) {
            mult *= 0.78F;
        }
        return mult;
    }

    public float trophyChanceBonus() {
        return BOBBER_TROPHY.equals(bobberId) ? 0.14F : 0.0F;
    }

    public float variantChanceBonus() {
        return BOBBER_LUMINOUS.equals(bobberId) ? 0.08F : 0.0F;
    }

    public RodTackleSpec withHook(String next) {
        return new RodTackleSpec(next, bobberId, baitId);
    }

    public RodTackleSpec withBobber(String next) {
        return new RodTackleSpec(hookId, next, baitId);
    }

    public RodTackleSpec withBait(String next) {
        return new RodTackleSpec(hookId, bobberId, next);
    }
}
