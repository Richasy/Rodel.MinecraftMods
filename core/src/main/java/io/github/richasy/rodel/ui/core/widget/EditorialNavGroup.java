package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;

/**
 * Pure-Java editorial vertical navigation container with a shared magnetic spring-driven
 * left indicator bar and gliding frosted highlight slab that smoothly tracks whichever
 * child {@link EditorialButton} is hovered or keyboard-focused.
 */
public final class EditorialNavGroup extends UiNode<EditorialNavGroup> {
    private final SpringMotion railY = new SpringMotion(0f, SpringSpec.SNAPPY);
    private final SpringMotion railH = new SpringMotion(44f, SpringSpec.SNAPPY);
    private final SpringMotion railAlpha = new SpringMotion(0f, SpringSpec.SNAPPY);
    private final SpringMotion railPress = new SpringMotion(0f, SpringSpec.STIFF);
    private boolean hasSnappedInitial;

    public EditorialNavGroup() {
        column();
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        UiNode<?> active = findActiveChild();
        if (active != null && !active.bounds().isEmpty()) {
            Rect ab = active.bounds();
            if (!hasSnappedInitial || railAlpha.value() < 0.04f) {
                railY.snap(ab.y());
                railH.snap(ab.height());
                hasSnappedInitial = true;
            } else {
                railY.setTarget(ab.y());
                railH.setTarget(ab.height());
            }
            railAlpha.setTarget(1f);
            railPress.setTarget(active.isPressed() ? 1f : 0f);
        } else {
            railAlpha.setTarget(0f);
            railPress.setTarget(0f);
        }

        railY.advance(deltaSeconds, instant);
        railH.advance(deltaSeconds, instant);
        railAlpha.advance(deltaSeconds, instant);
        railPress.advance(deltaSeconds, instant);
        super.tick(deltaSeconds, instant);
    }

    private UiNode<?> findActiveChild() {
        UiNode<?> focused = null;
        for (UiNode<?> child : children()) {
            if (child.isHovered()) {
                return child;
            }
            if (child.isFocused()) {
                focused = child;
            }
        }
        return focused;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (ctx.theme().isHighContrast()) {
            return;
        }
        float alpha = railAlpha.value();
        if (alpha <= 0.015f || bounds().isEmpty()) {
            return;
        }
        boolean light = ctx.theme().isLight();
        Rect groupRect = bounds();
        float y = railY.value();
        float h = Math.max(12f, railH.value());
        float press = railPress.value();

        // Gliding translucent highlight slab behind the hovered editorial row.
        Rect slab = new Rect(groupRect.x(), y, groupRect.width(), h);
        int slabTop = light
            ? ColorUtil.withAlpha(0xFF101820, alpha * (0.09f + press * 0.05f))
            : ColorUtil.withAlpha(0xFFFFFFFF, alpha * (0.12f + press * 0.05f));
        int slabBot = light
            ? ColorUtil.withAlpha(0xFF101820, alpha * (0.05f + press * 0.04f))
            : ColorUtil.withAlpha(0xFFFFFFFF, alpha * (0.06f + press * 0.04f));
        int borderCol = light
            ? ColorUtil.withAlpha(0xFF101820, alpha * 0.14f)
            : ColorUtil.withAlpha(0xFFFFFFFF, alpha * 0.16f);
        canvas.surface(slab, 3f, slabTop, slabBot, 0.75f, borderCol, BevelStyle.FLAT, 0, 0, 0);

        // Shared magnetic 3px vertical editorial rail pill gliding smoothly between rows.
        float barH = h * (0.58f - press * 0.10f);
        Rect bar = new Rect(groupRect.x(), y + (h - barH) * 0.5f, 3f, barH);
        int barCol = light
            ? ColorUtil.withAlpha(0xFF141B22, alpha)
            : ColorUtil.withAlpha(0xFFF6F2EA, alpha);
        canvas.surface(bar, 1.5f, barCol, barCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }

    public boolean isRailAnimating() {
        return railY.isActive() || railH.isActive() || railAlpha.isActive() || railPress.isActive();
    }
}
