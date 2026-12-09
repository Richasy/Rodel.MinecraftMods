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
    private static final float WHEEL_STEP_PX = 96f;
    /** Natural frequency (rad/s) for critically-damped smooth wheel scrolling (zero overshoot). */
    private static final float SCROLL_OMEGA = 13.5f;
    /** Initial velocity nudge factor (< SCROLL_OMEGA guarantees mathematically zero overshoot). */
    private static final float SCROLL_IMPULSE_SCALE = 3.6f;

    private float scrollY;
    private float targetScrollY;
    private float scrollVelocity;
    private boolean draggingThumb;
    private float dragGrabOffsetY;
    private @Nullable UiNode<?> pendingCenterTarget;
    private boolean pendingCenterAnimate;
    private float pendingCenterMaxGlide;
    private final SpringMotion thumbHoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

    public float scrollY() {
        return scrollY;
    }

    public float targetScrollY() {
        return targetScrollY;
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
        scrollVelocity = 0f;
        if (changed) {
            UiRoot r = root();
            if (r != null) {
                r.refreshLayoutOffsets();
            }
        }
    }

    /**
     * Smoothly scrolls toward {@code next} using the critically-damped inertial spring.
     * When {@code maxGlideDistance > 0} and the distance exceeds it, pre-positions cleanly
     * within {@code maxGlideDistance} before gliding so long-list jumps remain crisp and calm.
     */
    public void smoothScrollTo(float next, float maxGlideDistance) {
        float clamped = Math.max(0f, Math.min(maxScrollY(), next));
        UiRoot r = root();
        boolean instant = r != null && (r.theme().isHighContrast() || r.motion().isReducedMotion());
        if (instant) {
            setScrollY(clamped);
            return;
        }
        float delta = clamped - scrollY;
        if (Math.abs(delta) <= 0.5f) {
            setScrollY(clamped);
            return;
        }
        if (maxGlideDistance > 0f && Math.abs(delta) > maxGlideDistance) {
            float startY = clamped - Math.signum(delta) * maxGlideDistance;
            scrollY = Math.max(0f, Math.min(maxScrollY(), startY));
            scrollVelocity = 0f;
            if (r != null) {
                r.refreshLayoutOffsets();
            }
            delta = clamped - scrollY;
        }
        targetScrollY = clamped;
        scrollVelocity = delta * SCROLL_IMPULSE_SCALE;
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

    /**
     * Scrolls so {@code target} is centered vertically inside this viewport.
     * If layout has not been computed yet (e.g. immediately after opening an anchored popup),
     * defers centering until the first laid-out frame.
     */
    public void scrollIntoViewCentered(UiNode<?> target, boolean animate, float maxGlideDistance) {
        if (target == null || !target.isDescendantOf(this)) {
            return;
        }
        if (!target.isVisible()) {
            return;
        }
        UiRoot r = root();
        boolean layoutPending = r != null && r.isLayoutDirty();
        if (layoutPending || bounds().height() <= 1f || target.bounds().isEmpty()) {
            pendingCenterTarget = target;
            pendingCenterAnimate = animate;
            pendingCenterMaxGlide = maxGlideDistance;
            return;
        }
        pendingCenterTarget = null;
        float unScrolledRelY = (target.bounds().y() - bounds().y()) + scrollY;
        float desired = unScrolledRelY - (bounds().height() - target.bounds().height()) * 0.5f;
        if (animate) {
            smoothScrollTo(desired, maxGlideDistance);
        } else {
            setScrollY(desired);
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
        if (pendingCenterTarget != null && bounds().height() > 1f) {
            UiNode<?> target = pendingCenterTarget;
            if (!target.isDescendantOf(this) || !target.isVisible()) {
                pendingCenterTarget = null;
            } else if (!target.bounds().isEmpty()) {
                pendingCenterTarget = null;
                float unScrolledRelY = (target.bounds().y() - bounds().y()) + scrollY;
                float desired = unScrolledRelY - (bounds().height() - target.bounds().height()) * 0.5f;
                if (pendingCenterAnimate && !instant) {
                    smoothScrollTo(desired, pendingCenterMaxGlide);
                } else {
                    setScrollY(desired);
                }
            }
        }
        float beforeScroll = scrollY;
        float max = maxScrollY();
        if (scrollY > max) {
            scrollY = max;
            scrollVelocity = 0f;
        }
        if (targetScrollY > max) {
            targetScrollY = max;
        }
        thumbHoverAnim.setTarget((isHovered() || draggingThumb) ? 1f : 0f);
        if (thumbHoverAnim.advance(deltaSeconds, instant)) {
            markVisualDirty();
        }

        float disp = scrollY - targetScrollY;
        if (Math.abs(disp) > 0.001f || Math.abs(scrollVelocity) > 0.01f) {
            if (instant || (Math.abs(disp) < 0.15f && Math.abs(scrollVelocity) < 4f)) {
                scrollY = targetScrollY;
                scrollVelocity = 0f;
            } else {
                float dt = Math.max(0f, Math.min(deltaSeconds, 0.05f));
                float exp = (float) Math.exp(-SCROLL_OMEGA * dt);
                float c2 = scrollVelocity + SCROLL_OMEGA * disp;
                float nextDisp = (disp + c2 * dt) * exp;
                float nextVel = (scrollVelocity - c2 * SCROLL_OMEGA * dt) * exp;
                float nextScroll = targetScrollY + nextDisp;
                if (nextScroll <= 0f) {
                    scrollY = 0f;
                    scrollVelocity = 0f;
                } else if (nextScroll >= max) {
                    scrollY = max;
                    scrollVelocity = 0f;
                } else {
                    scrollY = nextScroll;
                    scrollVelocity = nextVel;
                }
            }
        }
        if (Math.abs(scrollY - beforeScroll) > 0.005f) {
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
        float nextTarget = Math.max(0f, Math.min(max, targetScrollY - (float) (deltaY * WHEEL_STEP_PX)));
        float delta = nextTarget - beforeTarget;
        if (Math.abs(delta) <= 0.01f) {
            return false;
        }
        targetScrollY = nextTarget;
        // Continuous velocity nudge gives instant frame-1 visual start with zero position jump or overshoot.
        scrollVelocity += delta * SCROLL_IMPULSE_SCALE;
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
            Rect track = new Rect(bounds().right() - THUMB_ACTIVE_W - 2f, bounds().y(), THUMB_ACTIVE_W + 2f, bounds().height());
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
