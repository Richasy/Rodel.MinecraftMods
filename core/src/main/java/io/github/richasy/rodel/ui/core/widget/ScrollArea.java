package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Vertically scrollable viewport with clipping and a slim edge-aligned scrollbar thumb.
 */
public final class ScrollArea extends UiNode<ScrollArea> {
    private float scrollY;

    public float scrollY() {
        return scrollY;
    }

    public float maxScrollY() {
        float maxBottom = bounds().y();
        for (UiNode<?> child : children()) {
            if (child.isVisible()) {
                maxBottom = Math.max(maxBottom, child.bounds().bottom() + scrollY);
            }
        }
        float contentHeight = maxBottom - bounds().y();
        return Math.max(0f, contentHeight - bounds().height());
    }

    public void setScrollY(float next) {
        scrollY = Math.max(0f, Math.min(maxScrollY(), next));
    }

    public void scrollIntoView(UiNode<?> target) {
        if (target == null || !target.isDescendantOf(this)) {
            return;
        }
        if (ensureChildVisible(target.bounds())) {
            UiRoot r = root();
            if (r != null) {
                r.refreshLayoutOffsets();
            }
        }
    }

    @Override
    public boolean ensureChildVisible(Rect childBounds) {
        if (childBounds.isEmpty() || bounds().isEmpty()) {
            return false;
        }
        float before = scrollY;
        if (childBounds.y() < bounds().y()) {
            setScrollY(scrollY - (bounds().y() - childBounds.y()));
        } else if (childBounds.bottom() > bounds().bottom()) {
            setScrollY(scrollY + (childBounds.bottom() - bounds().bottom()));
        }
        return Math.abs(scrollY - before) > 0.01f;
    }

    @Override
    public float childOffsetY() {
        return -scrollY;
    }

    @Override
    public boolean clipsChildren() {
        return true;
    }

    @Override
    public boolean onScroll(float x, float y, double deltaX, double deltaY) {
        float max = maxScrollY();
        if (max <= 0f) {
            return false;
        }
        float before = scrollY;
        setScrollY(scrollY - (float) (deltaY * 32.0));
        return Math.abs(scrollY - before) > 0.01f;
    }

    @Override
    protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
        float max = maxScrollY();
        if (max <= 0.5f || bounds().height() <= 16f) {
            return;
        }
        float contentHeight = bounds().height() + max;
        float ratio = Math.min(1f, bounds().height() / contentHeight);
        float thumbH = Math.max(24f, bounds().height() * ratio);
        float travel = bounds().height() - thumbH;
        float thumbY = bounds().y() + (scrollY / max) * travel;

        UiTheme theme = ctx.theme();
        float thumbW = 4f;
        Rect thumb = new Rect(bounds().right() - thumbW - 2f, thumbY, thumbW, thumbH);
        int color = theme.isHighContrast() ? theme.edge() : ColorUtil.withAlpha(theme.muted(), 0.55f);
        canvas.surface(thumb, 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }
}
