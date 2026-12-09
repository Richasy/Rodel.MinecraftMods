package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.OverlayEntry;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

import java.util.function.Function;

/**
 * Text node with intrinsic Taffy measurement and automatic truncation-only tooltips.
 */
public final class Label extends UiNode<Label> {
    private String text;
    private FontRole fontRole = FontRole.UI_REGULAR;
    private float fontSize = 14f;
    private Function<UiTheme, Integer> colorResolver = UiTheme::ink;
    private DrawCommand.TextAlign align = DrawCommand.TextAlign.LEFT;
    private boolean ellipsis = true;
    private boolean lastRenderedTruncated;

    public Label(String text) {
        this.text = text != null ? text : "";
    }

    public String text() {
        return text;
    }

    public Label text(String text) {
        String next = text != null ? text : "";
        if (!next.equals(this.text)) {
            this.text = next;
            markLayoutDirty();
        }
        return this;
    }

    public Label fontRole(FontRole role) {
        if (role != null && role != this.fontRole) {
            this.fontRole = role;
            markLayoutDirty();
        }
        return this;
    }

    public Label fontSize(float size) {
        if (Math.abs(size - this.fontSize) > 0.01f) {
            this.fontSize = size;
            markLayoutDirty();
        }
        return this;
    }

    public Label color(Function<UiTheme, Integer> resolver) {
        this.colorResolver = resolver != null ? resolver : UiTheme::ink;
        return this;
    }

    public Label muted() {
        return color(UiTheme::muted);
    }

    public Label quiet() {
        return color(UiTheme::quiet);
    }

    public Label align(DrawCommand.TextAlign align) {
        this.align = align != null ? align : DrawCommand.TextAlign.LEFT;
        return this;
    }

    public Label ellipsis(boolean ellipsis) {
        this.ellipsis = ellipsis;
        return this;
    }

    /**
     * Returns whether this label's text overflowed its layout width during the most recent render frame.
     */
    public boolean isTruncated() {
        return lastRenderedTruncated;
    }

    /**
     * Evaluates whether this label's text currently overflows its layout width using {@code measurer}.
     */
    public boolean isTruncated(TextMeasurer measurer) {
        if (!ellipsis || text.isEmpty() || measurer == null) {
            return false;
        }
        return measurer.measureWidth(text, fontRole, fontSize) > bounds().width() + 0.5f;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(
        Size2f knownDimensions,
        LayoutConstraint constraint,
        TextMeasurer measurer
    ) {
        float measuredW = measurer.measureWidth(text, fontRole, fontSize);
        float measuredH = measurer.lineHeight(fontRole, fontSize);
        float w = knownDimensions.hasWidth() ? knownDimensions.width() : measuredW;
        if (constraint.definiteWidth() && !knownDimensions.hasWidth()) {
            w = Math.min(measuredW, constraint.availableWidth());
        }
        float h = knownDimensions.hasHeight() ? knownDimensions.height() : measuredH;
        return new Size2f(Math.max(0f, w), Math.max(0f, h));
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (text.isEmpty()) {
            lastRenderedTruncated = false;
            return;
        }
        float fullWidth = ctx.textMeasurer().measureWidth(text, fontRole, fontSize);
        float lineH = ctx.textMeasurer().lineHeight(fontRole, fontSize);
        float y = bounds().y() + (bounds().height() - lineH) * 0.5f;
        canvas.text(
            text,
            bounds().x(),
            y,
            bounds().width(),
            fontRole,
            fontSize,
            colorResolver.apply(ctx.theme()),
            align,
            ellipsis
        );
        boolean truncated = ellipsis && fullWidth > bounds().width() + 0.5f;
        lastRenderedTruncated = truncated;
        if (!truncated) {
            return;
        }
        boolean blockedByOverlay = false;
        if (ctx.overlays().hasOverlays()) {
            OverlayEntry topModal = ctx.overlays().topModal();
            if (topModal != null && !isDescendantOf(topModal.content())) {
                blockedByOverlay = true;
            } else if (ctx.hasPointer()) {
                for (OverlayEntry entry : ctx.overlays().entries()) {
                    if (!isDescendantOf(entry.content())
                        && entry.content().containsTransformedPoint(ctx.pointerX(), ctx.pointerY())
                    ) {
                        blockedByOverlay = true;
                        break;
                    }
                }
            }
        }
        boolean pointerOver = ctx.hasPointer()
            && !blockedByOverlay
            && containsTransformedPoint(ctx.pointerX(), ctx.pointerY());
        if (pointerOver || (isFocused() && ctx.focusVisible())) {
            ctx.requestTooltip(new TooltipRequest(text, transformedBounds()));
        }
    }
}
