package io.github.richasy.rodel.ui.core.input;

import io.github.richasy.rodel.ui.core.layout.OverlayHost;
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
    private final float pointerX;
    private final float pointerY;
    private final float pointerNormX;
    private final float pointerNormY;
    private final float deltaSeconds;
    private final PlatformServices platform;
    private final OverlayHost overlays;
    private @Nullable TooltipRequest tooltipRequest;
    private CursorShape requestedCursor = CursorShape.DEFAULT;

    public UiContext(
        UiTheme theme,
        TextMeasurer textMeasurer,
        InputMode inputMode,
        float viewportWidth,
        float viewportHeight,
        float pointerX,
        float pointerY,
        float pointerNormX,
        float pointerNormY,
        float deltaSeconds,
        PlatformServices platform,
        OverlayHost overlays
    ) {
        this.theme = theme;
        this.textMeasurer = textMeasurer;
        this.inputMode = inputMode;
        this.viewportWidth = viewportWidth;
        this.viewportHeight = viewportHeight;
        this.pointerX = pointerX;
        this.pointerY = pointerY;
        this.pointerNormX = pointerNormX;
        this.pointerNormY = pointerNormY;
        this.deltaSeconds = deltaSeconds;
        this.platform = platform;
        this.overlays = overlays;
    }

    public float pointerX() {
        return pointerX;
    }

    public float pointerY() {
        return pointerY;
    }

    public boolean hasPointer() {
        return pointerX >= 0f && pointerY >= 0f;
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

    public PlatformServices platform() {
        return platform;
    }

    public OverlayHost overlays() {
        return overlays;
    }

    public void requestTooltip(@Nullable TooltipRequest request) {
        if (request != null && request.text() != null && !request.text().isBlank()) {
            this.tooltipRequest = request;
        }
    }

    public @Nullable TooltipRequest tooltipRequest() {
        return tooltipRequest;
    }

    public void requestCursor(CursorShape shape) {
        if (shape != null) {
            this.requestedCursor = shape;
        }
    }

    public CursorShape requestedCursor() {
        return requestedCursor;
    }
}
