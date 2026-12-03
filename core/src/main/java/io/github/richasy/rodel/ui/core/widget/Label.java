package io.github.richasy.rodel.ui.core.widget;

import dev.vfyjxf.taffy.geometry.FloatSize;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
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

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public FloatSize measureIntrinsic(
        FloatSize knownDimensions,
        TaffySize<AvailableSpace> availableSpace,
        TextMeasurer measurer
    ) {
        float measuredW = measurer.measureWidth(text, fontRole, fontSize);
        float measuredH = measurer.lineHeight(fontRole, fontSize);
        float w = knownDimensions.width != knownDimensions.width ? measuredW : knownDimensions.width;
        if (availableSpace.width.isDefinite() && knownDimensions.width != knownDimensions.width) {
            w = Math.min(measuredW, availableSpace.width.getValue());
        }
        float h = knownDimensions.height != knownDimensions.height ? measuredH : knownDimensions.height;
        return new FloatSize(Math.max(0f, w), Math.max(0f, h));
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (text.isEmpty()) {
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
        if (ellipsis && isHovered() && fullWidth > bounds().width() + 0.5f) {
            ctx.requestTooltip(new TooltipRequest(text, bounds()));
        }
    }
}
