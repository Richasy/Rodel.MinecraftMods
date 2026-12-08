package io.github.richasy.rodel.ui.mc.api.immersive;

import io.github.richasy.rodel.ui.core.motion.UiPopTransform;
import io.github.richasy.rodel.ui.core.scene.Rect;

/**
 * Live read-only UI composition snapshot published by Rodel's immersive camera engine so both
 * vanilla container overhauls and external {@code RodelSpatialContainerScreen} mods stay in exact
 * visual and hit-test lockstep with camera motion.
 */
public record ImmersiveUiFraming(
    ImmersiveCameraPhase phase,
    ImmersiveSceneProfile activeProfile,
    boolean thirdPersonActive,
    boolean degraded,
    float cameraProgress,
    float popProgress,
    float veilAlpha,
    float reservedLeftFraction
) {
    public static final ImmersiveUiFraming IDLE = new ImmersiveUiFraming(
        ImmersiveCameraPhase.IDLE,
        ImmersiveSceneProfile.NONE,
        false,
        false,
        0f,
        1f,
        1f,
        0f
    );

    /**
     * Evaluates the synchronized pure-2D pop-in transform (slide, subtle scale, opacity) around
     * {@code studioBoundsLogical}. Snaps immediately to {@link UiPopTransform#IDENTITY} when
     * settled or in reduced-motion / High-Contrast mode.
     */
    public UiPopTransform evaluatePopTransform(Rect studioBoundsLogical, boolean reducedMotion) {
        if (reducedMotion || popProgress >= 0.999f || studioBoundsLogical == null || studioBoundsLogical.isEmpty()) {
            return UiPopTransform.IDENTITY;
        }
        float startSlideX = thirdPersonActive ? 28f : 0f;
        float startSlideY = thirdPersonActive ? 4f : 14f;
        return UiPopTransform.evaluate(
            popProgress,
            startSlideX,
            startSlideY,
            0.965f,
            studioBoundsLogical.x() + studioBoundsLogical.width() * 0.5f,
            studioBoundsLogical.y() + studioBoundsLogical.height() * 0.5f,
            false
        );
    }
}
