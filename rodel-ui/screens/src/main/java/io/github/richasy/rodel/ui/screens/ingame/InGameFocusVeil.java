package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Subtle atmospheric focus veil placed behind floating in-game workbenches while keeping the live
 * 3D Minecraft world vivid around the card perimeter.
 */
public final class InGameFocusVeil extends UiNode<InGameFocusVeil> {
    private float strength = 1f;

    public InGameFocusVeil strength(float strength) {
        this.strength = Math.max(0f, Math.min(1f, strength));
        markVisualDirty();
        return this;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect b = bounds();
        if (b.isEmpty() || strength <= 0.005f) {
            return;
        }
        UiTheme theme = ctx.theme();
        if (theme.isHighContrast()) {
            int hcVeil = ColorUtil.withAlpha(theme.surface(), 0.68f * strength);
            canvas.surface(b, 0f, hcVeil, hcVeil, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            return;
        }
        int top = theme.isLight()
            ? ColorUtil.withAlpha(theme.surface(), 0.14f * strength)
            : ColorUtil.withAlpha(theme.shadeTop(), 0.24f * strength);
        int bot = theme.isLight()
            ? ColorUtil.withAlpha(theme.ink(), 0.10f * strength)
            : ColorUtil.withAlpha(theme.shadeBottom(), 0.42f * strength);
        canvas.surface(b, 0f, top, bot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }
}
