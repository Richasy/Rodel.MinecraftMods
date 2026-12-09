package io.github.richasy.rodel.ui.mc.api.immersive;

/**
 * Lifecycle phase of Rodel's client-side immersive camera transition state machine.
 */
public enum ImmersiveCameraPhase {
    /** Vanilla camera active with zero offset. */
    IDLE,
    /** Smoothly orbiting from the player's baseline perspective into the scene framing. */
    ENTERING,
    /** Settled on the target scene framing with subtle living micro-motion and live collision clamping. */
    ACTIVE,
    /** Gracefully degraded due to wall obstruction, tight space, or ineligible player motion state. */
    DEGRADED,
    /** Smoothly returning to the player's original perspective after closing the screen. */
    EXITING,
    /** Fast interrupt recovery triggered by damage, death, dimension change, or camera takeover. */
    ABORTING
}
