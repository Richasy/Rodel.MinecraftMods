package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.screens.title.ProgressiveAtmosphereNode;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Shared 3-layer hierarchical entrance choreography helpers for Living Game UI screens.
 * Animates only top-level structural layers (header, left pane, main stage) and never
 * per-row items, preserving instant pointer clarity and zero layout recomputation.
 */
public final class ScreenMotion {
    private ScreenMotion() {}

    /**
     * Plays the canonical 3-layer workbench entrance choreography:
     * <ul>
     *   <li>{@code header}: {@code (0, -8)}, {@code 0.24s}, delay {@code 0.000s}</li>
     *   <li>{@code leftPane}: {@code (-14, 0)}, {@code 0.28s}, delay {@code 0.035s}</li>
     *   <li>{@code mainStage}: {@code (0, 12)}, {@code 0.30s}, delay {@code 0.070s}</li>
     * </ul>
     * Snaps all layers immediately to identity when {@code instant} or reduced-motion is active.
     */
    public static void playWorkbenchEntrance(
        MotionController motion,
        @Nullable UiNode<?> header,
        @Nullable UiNode<?> leftPane,
        @Nullable UiNode<?> mainStage,
        boolean instant
    ) {
        Objects.requireNonNull(motion, "motion");
        if (instant || motion.isReducedMotion()) {
            snapToIdentity(header);
            snapToIdentity(leftPane);
            snapToIdentity(mainStage);
            return;
        }
        motion.animateEntrance(header, 0f, -8f, 0.24f, 0.00f);
        motion.animateEntrance(leftPane, -14f, 0f, 0.28f, 0.035f);
        motion.animateEntrance(mainStage, 0f, 12f, 0.30f, 0.070f);
    }

    /**
     * Triggers the progressive blur veil curtain entrance on a {@link LivingBackdropNode}
     * or {@link ProgressiveAtmosphereNode} if present.
     */
    public static void playBackdropCurtain(@Nullable UiNode<?> backdropNode, boolean instant) {
        if (backdropNode instanceof LivingBackdropNode living) {
            living.playCurtainEntrance(instant);
        } else if (backdropNode instanceof ProgressiveAtmosphereNode progressive) {
            progressive.playCurtainEntrance(instant);
        }
    }

    private static void snapToIdentity(@Nullable UiNode<?> node) {
        if (node != null) {
            node.visual().offsetX(0f).offsetY(0f).opacity(1f);
        }
    }
}
