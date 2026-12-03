package io.github.richasy.rodel.ui.core.input;

import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Per-frame read-only context passed down during rendering and interaction.
 */
public final class UiContext {
    private final UiTheme theme;
    private final TextMeasurer textMeasurer;
    private final InputMode inputMode;
    private final float viewportWidth;
    private final float viewportHeight;
    private final float deltaSeconds;
    private TooltipRequest tooltipRequest;

    public UiContext(
        UiTheme theme,
        TextMeasurer textMeasurer,
        InputMode inputMode,
        float viewportWidth,
        float viewportHeight,
        float deltaSeconds
    ) {
        this.theme = theme;
        this.textMeasurer = textMeasurer;
        this.inputMode = inputMode;
        this.viewportWidth = viewportWidth;
        this.viewportHeight = viewportHeight;
        this.deltaSeconds = deltaSeconds;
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

    public void requestTooltip(TooltipRequest request) {
        if (request != null && request.text() != null && !request.text().isBlank()) {
            this.tooltipRequest = request;
        }
    }

    public TooltipRequest tooltipRequest() {
        return tooltipRequest;
    }
}
