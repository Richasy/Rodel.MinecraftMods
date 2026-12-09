package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Crisp 1px architectural separator line.
 */
public final class Divider extends UiNode<Divider> {
    public Divider() {
        widthPercent(1f);
        height(1f);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        canvas.surface(bounds(), 0f, theme.edge(), theme.edge(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }
}
