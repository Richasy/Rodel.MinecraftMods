package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

/**
 * RMCL floating architectural surface panel with translucent acrylic backdrop,
 * crisp 1px outer edge, shallow micro-bevel, and analytical drop shadow.
 */
public final class SurfacePanel extends UiNode<SurfacePanel> {
    private boolean acrylic = true;
    private boolean elevatedShadow = true;
    private @Nullable Float cornerRadiusOverride;
    private float surfaceAlphaScale = 1f;

    public SurfacePanel acrylic(boolean acrylic) {
        this.acrylic = acrylic;
        return this;
    }

    public SurfacePanel elevatedShadow(boolean elevatedShadow) {
        this.elevatedShadow = elevatedShadow;
        return this;
    }

    public SurfacePanel cornerRadius(float radius) {
        this.cornerRadiusOverride = radius;
        return this;
    }

    public SurfacePanel surfaceAlpha(float alphaScale) {
        this.surfaceAlphaScale = Math.max(0f, Math.min(1f, alphaScale));
        return this;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        float radius = theme.isHighContrast() ? 0f
            : (cornerRadiusOverride != null ? cornerRadiusOverride : theme.cornerRadius());
        if (elevatedShadow && !theme.isHighContrast()) {
            canvas.shadow(bounds(), radius, 12f, 0f, 0f, 6f, theme.shadow(), false, true);
        }
        boolean useRealAcrylic = acrylic && !theme.isHighContrast() && theme.acrylicBlurRadius() > 0f;
        if (useRealAcrylic) {
            int tint = io.github.richasy.rodel.ui.core.theme.ColorUtil.withAlpha(theme.surface(), 0.72f * surfaceAlphaScale);
            canvas.acrylic(bounds(), radius, tint, theme.acrylicBlurRadius());
            // Draw crisp border & shallow bevel overlay on top of the frosted glass.
            canvas.surface(
                bounds(),
                radius,
                io.github.richasy.rodel.ui.core.theme.ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.16f),
                io.github.richasy.rodel.ui.core.theme.ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.08f),
                1f,
                theme.edge(),
                BevelStyle.RAISED,
                theme.bevelHighlight(),
                theme.bevelShadow(),
                0
            );
        } else {
            canvas.surface(
                bounds(),
                radius,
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
}
