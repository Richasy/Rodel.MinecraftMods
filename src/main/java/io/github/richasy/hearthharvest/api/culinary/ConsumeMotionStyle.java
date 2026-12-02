package io.github.richasy.hearthharvest.api.culinary;

/**
 * Declarative consumption animation profile driving both first-person and third-person
 * eating/drinking motion curves.
 */
public enum ConsumeMotionStyle {
    /** Balanced chewing motion with progressive bite shrinkage. */
    STANDARD_EAT(false),
    /** Snappy, crisp bites with quick recoil (sandwiches, cookies, slices, snacks). */
    CRISP_BITE(false),
    /** Scooping / lifting motion suitable for hearty bowls and plated meals. */
    HEARTY_BOWL(false),
    /** Smooth raise-and-pour bottle tilt with gentle swallow pulses. */
    BOTTLE_DRINK(true),
    /** Compact sip-and-tilt motion suited for cups, mugs, and teacups. */
    CUP_SIP(true),
    /** Light angled tasting motion for popsicles and cold treats. */
    FROZEN_LICK(false);

    private final boolean drinking;

    ConsumeMotionStyle(boolean drinking) {
        this.drinking = drinking;
    }

    /** Returns true when this motion profile represents a beverage drinking animation. */
    public boolean isDrinking() {
        return drinking;
    }
}
