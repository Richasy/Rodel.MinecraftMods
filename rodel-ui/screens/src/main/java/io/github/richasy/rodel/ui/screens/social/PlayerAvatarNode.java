package io.github.richasy.rodel.ui.screens.social;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

import java.util.Locale;

/**
 * Pure-Java architectural square player avatar monogram tile with theme-derived tinting and an
 * optional corner pixel status badge (online / offline / hidden / blocked).
 */
public final class PlayerAvatarNode extends UiNode<PlayerAvatarNode> {
    public enum StatusDot {
        NONE,
        ONLINE,
        OFFLINE,
        HIDDEN,
        BLOCKED
    }

    private final String initial;
    private final int colorBucket;
    private final float avatarSize;
    private final StatusDot statusDot;

    public PlayerAvatarNode(String playerName, float avatarSize, StatusDot statusDot) {
        String trimmed = playerName != null ? playerName.strip() : "";
        this.initial = trimmed.isEmpty()
            ? "?"
            : trimmed.substring(0, 1).toUpperCase(Locale.ROOT);
        this.colorBucket = Math.floorMod(trimmed.toLowerCase(Locale.ROOT).hashCode(), 4);
        this.avatarSize = Math.max(24f, avatarSize);
        this.statusDot = statusDot != null ? statusDot : StatusDot.NONE;
        size(this.avatarSize, this.avatarSize);
        shrink(0f);
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float w = known.hasWidth() ? known.width() : avatarSize;
        float h = known.hasHeight() ? known.height() : avatarSize;
        return new Size2f(w, h);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect r = bounds();
        if (r.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        int baseAccent = switch (colorBucket) {
            case 0 -> theme.primary();
            case 1 -> theme.semantics().info();
            case 2 -> theme.semantics().success();
            default -> theme.semantics().warning();
        };
        int fill = theme.isHighContrast()
            ? theme.surface()
            : ColorUtil.lerp(theme.surfaceTopSheen(), baseAccent, theme.isLight() ? 0.16f : 0.22f);
        int border = theme.isHighContrast()
            ? theme.edge()
            : ColorUtil.withAlpha(baseAccent, theme.isLight() ? 0.42f : 0.48f);
        int ink = theme.isHighContrast()
            ? theme.ink()
            : (theme.isLight() ? ColorUtil.lerp(baseAccent, theme.ink(), 0.35f) : ColorUtil.lerp(baseAccent, theme.ink(), 0.55f));

        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        canvas.surface(r, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

        float fontSize = Math.max(11f, r.height() * 0.42f);
        float ty = r.y() + (r.height() - fontSize * 1.15f) * 0.5f;
        canvas.text(
            initial,
            r.x(),
            ty,
            r.width(),
            FontRole.UI_BOLD,
            fontSize,
            ink,
            DrawCommand.TextAlign.CENTER,
            false
        );

        if (statusDot != StatusDot.NONE) {
            int dotColor = switch (statusDot) {
                case ONLINE -> theme.semantics().success();
                case HIDDEN -> theme.semantics().warning();
                case BLOCKED -> theme.semantics().critical();
                case OFFLINE, NONE -> theme.muted();
            };
            float dotSize = Math.max(8f, r.width() * 0.26f);
            float ringSize = dotSize + 3f;
            float dx = r.right() - dotSize * 0.85f;
            float dy = r.bottom() - dotSize * 0.85f;
            Rect ringRect = new Rect(dx - 1.5f, dy - 1.5f, ringSize, ringSize);
            Rect dotRect = new Rect(dx, dy, dotSize, dotSize);
            canvas.surface(ringRect, radius, theme.surface(), theme.surface(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(dotRect, radius, dotColor, dotColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }
}
