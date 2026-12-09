package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;

/**
 * Displays a backend-registered {@link TextureHandle} with optional UV cropping,
 * structural 1px architectural framing, and a clean themed fallback when no texture is bound.
 */
public final class ImageView extends UiNode<ImageView> {
    private @Nullable TextureHandle texture;
    private float u0;
    private float v0;
    private float u1 = 1f;
    private float v1 = 1f;
    private boolean bordered = true;
    private IconId fallbackIcon = IconId.WORLD;
    private @Nullable Function<UiTheme, Integer> tintResolver;

    public ImageView(@Nullable TextureHandle texture) {
        this.texture = texture;
    }

    public @Nullable TextureHandle texture() {
        return texture;
    }

    public ImageView texture(@Nullable TextureHandle texture) {
        this.texture = texture;
        return this;
    }

    public ImageView uv(float u0, float v0, float u1, float v1) {
        this.u0 = u0;
        this.v0 = v0;
        this.u1 = u1;
        this.v1 = v1;
        return this;
    }

    public ImageView bordered(boolean bordered) {
        this.bordered = bordered;
        return this;
    }

    public ImageView fallbackIcon(IconId fallbackIcon) {
        if (fallbackIcon != null) {
            this.fallbackIcon = fallbackIcon;
        }
        return this;
    }

    public ImageView tint(@Nullable Function<UiTheme, Integer> tintResolver) {
        this.tintResolver = tintResolver;
        return this;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float defaultW = (texture != null && texture.width() > 0) ? texture.width() : 48f;
        float defaultH = (texture != null && texture.height() > 0) ? texture.height() : 48f;
        float w = known.hasWidth() ? known.width() : defaultW;
        float h = known.hasHeight() ? known.height() : defaultH;
        return new Size2f(w, h);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        Rect r = bounds();

        if (texture != null) {
            float inset = bordered ? 1f : 0f;
            Rect inner = new Rect(
                r.x() + inset,
                r.y() + inset,
                Math.max(0f, r.width() - inset * 2f),
                Math.max(0f, r.height() - inset * 2f)
            );
            int tint = tintResolver != null ? tintResolver.apply(theme) : ColorUtil.OPAQUE_WHITE;
            if (!inner.isEmpty()) {
                canvas.texture(inner, texture, u0, v0, u1, v1, tint);
            }
            if (bordered) {
                canvas.surface(r, radius, 0, 0, 1f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
            }
        } else {
            int bg = theme.semantics().inputSurface();
            int border = bordered ? theme.edge() : 0;
            canvas.surface(r, radius, bg, bg, bordered ? 1f : 0f, border, BevelStyle.FLAT, 0, 0, 0);
            float iconSize = Math.max(14f, Math.min(28f, Math.min(r.width(), r.height()) * 0.45f));
            canvas.icon(
                fallbackIcon,
                r.x() + (r.width() - iconSize) * 0.5f,
                r.y() + (r.height() - iconSize) * 0.5f,
                iconSize,
                theme.muted(),
                false
            );
        }
    }
}
