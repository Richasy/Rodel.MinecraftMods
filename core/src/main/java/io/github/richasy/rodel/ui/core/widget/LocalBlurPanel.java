package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * HUD container that emits a localized feathered backdrop blur ({@link io.github.richasy.rodel.ui.core.scene.DrawCommand.LocalBlur})
 * in Dark/Light themes and falls back to a crisp high-contrast solid surface when High-Contrast mode is active.
 */
public class LocalBlurPanel extends UiNode<LocalBlurPanel> {
    private float featherPx = 20f;
    private float blurStrength = 1f;
    private float tintOpacity = -1f;
    private boolean blurEnabled = true;
    private float borderWidth = 0f;

    public float feather() {
        return featherPx;
    }

    public LocalBlurPanel feather(float px) {
        float next = Math.max(0f, px);
        if (Math.abs(next - this.featherPx) > 0.001f) {
            this.featherPx = next;
            markVisualDirty();
        }
        return this;
    }

    public float blurStrength() {
        return blurStrength;
    }

    public LocalBlurPanel blurStrength(float strength) {
        float next = Math.max(0f, strength);
        if (Math.abs(next - this.blurStrength) > 0.001f) {
            this.blurStrength = next;
            markVisualDirty();
        }
        return this;
    }

    public float tintOpacity() {
        return tintOpacity;
    }

    /**
     * Sets an explicit tint opacity in {@code [0, 1]}, or a negative value to inherit
     * {@link io.github.richasy.rodel.ui.core.theme.HudPalette#blurMaxTintOpacity()}.
     */
    public LocalBlurPanel tintOpacity(float alpha) {
        float next = alpha < 0f ? -1f : Math.max(0f, Math.min(1f, alpha));
        if (Math.abs(next - this.tintOpacity) > 0.001f) {
            this.tintOpacity = next;
            markVisualDirty();
        }
        return this;
    }

    public boolean isBlurEnabled() {
        return blurEnabled;
    }

    public LocalBlurPanel blurEnabled(boolean enabled) {
        if (this.blurEnabled != enabled) {
            this.blurEnabled = enabled;
            markVisualDirty();
        }
        return this;
    }

    public float borderWidth() {
        return borderWidth;
    }

    public LocalBlurPanel borderWidth(float width) {
        float next = Math.max(0f, width);
        if (Math.abs(next - this.borderWidth) > 0.001f) {
            this.borderWidth = next;
            markVisualDirty();
        }
        return this;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (bounds().isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        if (blurEnabled) {
            if (theme.isHighContrast()) {
                float bw = borderWidth > 0f ? borderWidth : 1f;
                canvas.surface(
                    bounds(),
                    theme.cornerRadius(),
                    theme.surface(),
                    theme.surface(),
                    bw,
                    theme.edge(),
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
                return;
            }
            float resolvedTintOpacity = tintOpacity >= 0f ? tintOpacity : theme.hud().blurMaxTintOpacity();
            canvas.localBlur(
                bounds(),
                featherPx,
                blurStrength,
                theme.hud().blurTint(),
                resolvedTintOpacity,
                theme.isLight()
            );
        }
        if (borderWidth > 0f) {
            canvas.surface(
                bounds(),
                theme.cornerRadius(),
                0,
                0,
                borderWidth,
                theme.isHighContrast() ? theme.edge() : theme.hud().slotBorder(),
                BevelStyle.FLAT,
                0,
                0,
                0
            );
        }
    }
}
