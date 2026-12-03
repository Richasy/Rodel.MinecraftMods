package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;

/**
 * General-purpose Flexbox/Grid layout container.
 */
public class Box extends UiNode<Box> {
    private @Nullable Function<UiTheme, Integer> backgroundResolver;
    private boolean shadeBackdrop;

    public Box background(@Nullable Function<UiTheme, Integer> colorResolver) {
        this.backgroundResolver = colorResolver;
        return this;
    }

    public Box shadeBackdrop(boolean enabled) {
        this.shadeBackdrop = enabled;
        return this;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        if (shadeBackdrop) {
            if (theme.isHighContrast()) {
                canvas.shadeGradient(bounds(), theme.surface(), theme.surface(), false);
            } else {
                canvas.shadeGradient(bounds(), theme.shadeTop(), theme.shadeBottom(), false);
                canvas.shadeGradient(bounds(), theme.shadeLeft(), theme.shadeRight(), true);
            }
        }
        if (backgroundResolver != null) {
            int color = backgroundResolver.apply(theme);
            if ((color >>> 24) > 0) {
                canvas.shadeGradient(bounds(), color, color, false);
            }
        }
    }
}
