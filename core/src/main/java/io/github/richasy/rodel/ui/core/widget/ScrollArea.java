package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

/**
 * Vertically scrollable viewport with clipping, interactive draggable scrollbar thumb,
 * hover-widening edge track, and smooth wheel scroll damping (instant in High Contrast).
 */
public final class ScrollArea extends UiNode<ScrollArea> {
    private static final float SCROLLBAR_HIT_W = 12f;
    private static final float THUMB_REST_W = 4f;
    private static final float THUMB_ACTIVE_W = 7f;
    private static final float THUMB_MIN_H = 24f;
    private static final float WHEEL_STEP_PX = 36f;

    private float scrollY;
    private float targetScrollY;
    private boolean draggingThumb;
    private float dragGrabOffsetY;
    private final SpringMotion thumbHoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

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
        float clamped = Math.max(0f, Math.min(maxScrollY(), next));
        boolean changed = Math.abs(clamped - scrollY) > 0.001f;
        scrollY = clamped;
        targetScrollY = clamped;
        if (changed) {
            UiRoot r = root();
            if (r != null) {
                r.refreshLayoutOffsets();
            }
        }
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

    private boolean hasScrollbar() {
        return maxScrollY() > 0.5f && bounds().height() > 16f && bounds().width() > SCROLLBAR_HIT_W;
    }

    private Rect scrollbarHitRect() {
        return new Rect(bounds().right() - SCROLLBAR_HIT_W, bounds().y(), SCROLLBAR_HIT_W, bounds().height());
    }

    private Rect thumbRect(float thumbW) {
        float max = maxScrollY();
        if (max <= 0.5f || bounds().height() <= 16f) {
            return Rect.ZERO;
        }
        float contentHeight = bounds().height() + max;
        float ratio = Math.min(1f, bounds().height() / contentHeight);
        float thumbH = Math.max(THUMB_MIN_H, bounds().height() * ratio);
        float travel = Math.max(1f, bounds().height() - thumbH);
        float thumbY = bounds().y() + (scrollY / max) * travel;
        return new Rect(bounds().right() - thumbW - 2f, thumbY, thumbW, thumbH);
    }

    private float totalVisualOffsetY() {
        float dy = 0f;
        UiNode<?> cur = this;
        while (cur != null) {
            dy += cur.visual().offsetY();
            cur = cur.parent();
        }
        return dy;
    }

    private void applyThumbDrag(float screenY) {
        float max = maxScrollY();
        if (max <= 0.5f || bounds().height() <= 16f) {
            return;
        }
        float contentHeight = bounds().height() + max;
        float ratio = Math.min(1f, bounds().height() / contentHeight);
        float thumbH = Math.max(THUMB_MIN_H, bounds().height() * ratio);
        float travel = Math.max(1f, bounds().height() - thumbH);
        float localY = screenY - totalVisualOffsetY();
        float desiredThumbTop = localY - dragGrabOffsetY;
        float frac = Math.max(0f, Math.min(1f, (desiredThumbTop - bounds().y()) / travel));
        float before = scrollY;
        setScrollY(frac * max);
        if (Math.abs(scrollY - before) > 0.01f) {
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
    public boolean isInteractive() {
        return hasScrollbar();
    }

    @Override
    public CursorShape preferredCursor() {
        return (isHovered() || draggingThumb) ? CursorShape.POINTER : CursorShape.DEFAULT;
    }

    @Override
    public @Nullable UiNode<?> hitTest(float x, float y) {
        if (!isVisible() || visual().opacity() <= 0.001f) {
            return null;
        }
        float localX = x - visual().offsetX();
        float localY = y - visual().offsetY();
        if (!bounds().contains(localX, localY)) {
            return null;
        }
        if (hasScrollbar() && scrollbarHitRect().contains(localX, localY)) {
            return this;
        }
        for (int i = children().size() - 1; i >= 0; i--) {
            UiNode<?> hit = children().get(i).hitTest(localX, localY);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        float beforeScroll = scrollY;
        float max = maxScrollY();
        if (scrollY > max) {
            scrollY = max;
        }
        if (targetScrollY > max) {
            targetScrollY = max;
        }
        thumbHoverAnim.setTarget((isHovered() || draggingThumb) ? 1f : 0f);
        thumbHoverAnim.advance(deltaSeconds, instant);

        float diff = targetScrollY - scrollY;
        if (Math.abs(diff) > 0.01f) {
            if (instant || Math.abs(diff) < 0.25f) {
                scrollY = targetScrollY;
            } else {
                float factor = 1f - (float) Math.exp(-Math.max(0f, deltaSeconds) * 18f);
                scrollY += diff * factor;
            }
        }
        if (Math.abs(scrollY - beforeScroll) > 0.01f) {
            UiRoot r = root();
            if (r != null) {
                r.refreshLayoutOffsets();
            }
        }
        super.tick(deltaSeconds, instant);
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        if (button != 0 || !hasScrollbar()) {
            return false;
        }
        float localY = y - totalVisualOffsetY();
        Rect thumb = thumbRect(THUMB_ACTIVE_W);
        draggingThumb = true;
        if (localY >= thumb.y() && localY <= thumb.bottom()) {
            dragGrabOffsetY = localY - thumb.y();
        } else {
            dragGrabOffsetY = thumb.height() * 0.5f;
            applyThumbDrag(y);
        }
        return true;
    }

    @Override
    public boolean onPointerDrag(float x, float y, int button) {
        if (!draggingThumb) {
            return false;
        }
        applyThumbDrag(y);
        return true;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        boolean wasDragging = draggingThumb;
        draggingThumb = false;
        return wasDragging;
    }

    @Override
    public boolean onScroll(float x, float y, double deltaX, double deltaY) {
        float max = maxScrollY();
        if (max <= 0f) {
            return false;
        }
        float beforeTarget = targetScrollY;
        targetScrollY = Math.max(0f, Math.min(max, targetScrollY - (float) (deltaY * WHEEL_STEP_PX)));
        if (Math.abs(targetScrollY - beforeTarget) <= 0.01f) {
            return false;
        }
        // Apply immediate initial progress so frame-0 response feels instantaneous while tick() damps the remainder.
        scrollY = scrollY + (targetScrollY - scrollY) * 0.45f;
        return true;
    }

    @Override
    protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
        if (!hasScrollbar()) {
            return;
        }
        UiTheme theme = ctx.theme();
        float hT = thumbHoverAnim.value();
        float thumbW = THUMB_REST_W + (THUMB_ACTIVE_W - THUMB_REST_W) * hT;
        Rect thumb = thumbRect(thumbW);

        if (!theme.isHighContrast() && hT > 0.02f) {
            Rect track = new Rect(bounds().right() - THUMB_ACTIVE_W - 4f, bounds().y(), THUMB_ACTIVE_W + 4f, bounds().height());
            int trackBg = ColorUtil.withAlpha(theme.surfaceHover(), hT * 0.25f);
            canvas.surface(track, 0f, trackBg, trackBg, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        int color;
        if (theme.isHighContrast()) {
            color = (isHovered() || draggingThumb) ? theme.focus() : theme.edge();
        } else {
            color = draggingThumb
                ? theme.primary()
                : ColorUtil.withAlpha(theme.muted(), 0.48f + hT * 0.36f);
        }
        canvas.surface(thumb, 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }
}
