package io.github.richasy.rodel.ui.core.input;

import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

/**
 * Per-frame read-only context passed down during rendering and interaction.
 */
public final class UiContext {
    private final UiTheme theme;
    private final TextMeasurer textMeasurer;
    private final InputMode inputMode;
    private final float viewportWidth;
    private final float viewportHeight;
    private final float pointerNormX;
    private final float pointerNormY;
    private final float deltaSeconds;
    private @Nullable TooltipRequest tooltipRequest;

    public UiContext(
        UiTheme theme,
        TextMeasurer textMeasurer,
        InputMode inputMode,
        float viewportWidth,
        float viewportHeight,
        float pointerNormX,
        float pointerNormY,
        float deltaSeconds
    ) {
        this.theme = theme;
        this.textMeasurer = textMeasurer;
        this.inputMode = inputMode;
        this.viewportWidth = viewportWidth;
        this.viewportHeight = viewportHeight;
        this.pointerNormX = pointerNormX;
        this.pointerNormY = pointerNormY;
        this.deltaSeconds = deltaSeconds;
    }

    public float pointerNormX() {
        return pointerNormX;
    }

    public float pointerNormY() {
        return pointerNormY;
    }

    public UiTheme theme() {
        return theme;
    }

    public TextMeasurer textMeasurer() {
        return textMeasurer;
    }

    public InputMode inputMode() {
        return inputMode;
    }

    public boolean focusVisible() {
        return inputMode == InputMode.KEYBOARD;
    }

    public float viewportWidth() {
        return viewportWidth;
    }

    public float viewportHeight() {
        return viewportHeight;
    }

    public float deltaSeconds() {
        return deltaSeconds;
    }

    public void requestTooltip(@Nullable TooltipRequest request) {
        if (request != null && request.text() != null && !request.text().isBlank()) {
            this.tooltipRequest = request;
        }
    }

    public @Nullable TooltipRequest tooltipRequest() {
        return tooltipRequest;
    }
}
