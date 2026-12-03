package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * RMCL floating architectural surface panel with translucent acrylic backdrop,
 * crisp 1px outer edge, shallow micro-bevel, and analytical drop shadow.
 */
public final class SurfacePanel extends UiNode<SurfacePanel> {
    private boolean acrylic = true;
    private boolean elevatedShadow = true;

    public SurfacePanel acrylic(boolean acrylic) {
        this.acrylic = acrylic;
        return this;
    }

    public SurfacePanel elevatedShadow(boolean elevatedShadow) {
        this.elevatedShadow = elevatedShadow;
        return this;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        if (elevatedShadow && !theme.isHighContrast()) {
            canvas.shadow(bounds(), theme.cornerRadius(), 8f, 0f, 1f, 4f, theme.shadow(), false, true);
        }
        if (acrylic && !theme.isHighContrast() && theme.acrylicBlurRadius() > 0f) {
            canvas.acrylic(bounds(), theme.cornerRadius(), theme.surface(), theme.acrylicBlurRadius());
        }
        canvas.surface(
            bounds(),
            theme.cornerRadius(),
            theme.surfaceTopSheen(),
            theme.surfaceBottomSheen(),
            1f,
            theme.edge(),
            theme.isHighContrast() ? BevelStyle.FLAT : BevelStyle.RAISED,
            theme.bevelHighlight(),
            theme.bevelShadow(),
            0
        );
    }
}
