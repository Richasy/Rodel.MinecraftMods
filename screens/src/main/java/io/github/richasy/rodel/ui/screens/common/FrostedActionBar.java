package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Shared sticky frosted acrylic footer bar used across Living Game UI desktop workbenches,
 * honoring Dark, Light porcelain, and High-Contrast themes with zero hardcoded colors.
 */
public final class FrostedActionBar extends UiNode<FrostedActionBar> {
    public FrostedActionBar() {
        row();
        shrink(0f);
        padding(16f, 12f);
        gap(12f);
        alignItems(FlexAlign.CENTER);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        Rect r = bounds();
        if (r.isEmpty()) {
            return;
        }
        FrostedOrnamentSlab.paintAcrylicGlass(canvas, theme, r, true, 0.88f, 0.78f, 0.74f, true);
    }
}
