package io.github.richasy.rodel.ui.core.input;

import io.github.richasy.rodel.ui.core.scene.Rect;

/**
 * Deferred top-stratum tooltip anchored to a control rectangle.
 */
public record TooltipRequest(String text, Rect anchor) {}
