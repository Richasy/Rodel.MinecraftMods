package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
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
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        if (theme.isHighContrast()) {
            canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        canvas.shadow(r, radius, 14f, 0f, 0f, 5f, ColorUtil.withAlpha(theme.shadow(), 0.45f), false, false);
        if (theme.acrylicBlurRadius() > 0f) {
            int tint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.88f : 0.78f);
            canvas.acrylic(r, radius, tint, theme.acrylicBlurRadius());
            canvas.surface(r, radius, 0, 0, 1f, ColorUtil.withAlpha(theme.edge(), 0.74f), BevelStyle.FLAT, 0, 0, 0);
        } else {
            int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.94f : 0.90f);
            canvas.surface(r, radius, bg, bg, 1f, ColorUtil.withAlpha(theme.edge(), 0.74f), BevelStyle.FLAT, 0, 0, 0);
        }
        if (r.width() > 2f && r.height() > 2f) {
            int topSpec = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.72f : 0.34f);
            canvas.surface(
                new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 1f),
                0f,
                topSpec,
                topSpec,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
        }
    }
}
