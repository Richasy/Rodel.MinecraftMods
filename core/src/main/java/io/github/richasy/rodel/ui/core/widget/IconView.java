package io.github.richasy.rodel.ui.core.widget;

import dev.vfyjxf.taffy.geometry.FloatSize;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

import java.util.function.Function;

/**
 * Vector continuous-line icon node.
 */
public final class IconView extends UiNode<IconView> {
    private IconId icon;
    private float iconSize = 18f;
    private Function<UiTheme, Integer> colorResolver = UiTheme::ink;

    public IconView(IconId icon) {
        this.icon = icon;
    }

    public IconView icon(IconId icon) {
        this.icon = icon;
        return this;
    }

    public IconView iconSize(float size) {
        this.iconSize = size;
        markLayoutDirty();
        return this;
    }

    public IconView color(Function<UiTheme, Integer> resolver) {
        this.colorResolver = resolver != null ? resolver : UiTheme::ink;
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
        float w = Float.isNaN(knownDimensions.width) ? iconSize : knownDimensions.width;
        float h = Float.isNaN(knownDimensions.height) ? iconSize : knownDimensions.height;
        return new FloatSize(w, h);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (icon == null) {
            return;
        }
        float drawSize = Math.min(iconSize, Math.min(bounds().width(), bounds().height()));
        float x = bounds().x() + (bounds().width() - drawSize) * 0.5f;
        float y = bounds().y() + (bounds().height() - drawSize) * 0.5f;
        canvas.icon(icon, x, y, drawSize, colorResolver.apply(ctx.theme()));
    }
}
