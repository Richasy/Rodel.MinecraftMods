package io.github.richasy.rodel.ui.core.layout;

import dev.vfyjxf.taffy.geometry.TaffyRect;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.FlexWrap;
import dev.vfyjxf.taffy.style.LengthPercentage;
import dev.vfyjxf.taffy.style.LengthPercentageAuto;
import dev.vfyjxf.taffy.style.TaffyDimension;
import dev.vfyjxf.taffy.style.TaffyDisplay;
import dev.vfyjxf.taffy.style.TaffyPosition;
import dev.vfyjxf.taffy.style.TaffyStyle;
import dev.vfyjxf.taffy.style.TrackSizingFunction;
import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.PreeditState;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.motion.VisualStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base retained layout and rendering node backed internally by Taffy Flexbox/Grid.
 * Exposes exclusively framework-owned layout types so third-party layout libraries never leak into public APIs.
 */
public abstract class UiNode<SELF extends UiNode<SELF>> {
    private final TaffyStyle style = new TaffyStyle();
    private final List<UiNode<?>> children = new ArrayList<>();
    private @Nullable UiNode<?> parent;
    private @Nullable UiRoot root;
    private String id = "";
    private boolean visible = true;
    private Rect bounds = Rect.ZERO;
    private final VisualStyle visual = new VisualStyle();
    private boolean hovered;
    private boolean pressed;
    private boolean focused;

    protected UiNode() {
        style.display = TaffyDisplay.FLEX;
        style.flexDirection = FlexDirection.COLUMN;
        style.flexShrink = 1f;
    }

    @SuppressWarnings("unchecked")
    protected final SELF self() {
        return (SELF) this;
    }

    public String id() {
        return id;
    }

    public SELF id(String id) {
        this.id = id != null ? id : "";
        return self();
    }

    public boolean isVisible() {
        return visible;
    }

    public SELF visible(boolean visible) {
        if (this.visible != visible) {
            this.visible = visible;
            style.display = visible ? TaffyDisplay.FLEX : TaffyDisplay.NONE;
            markLayoutDirty();
        }
        return self();
    }

    /** Package-private backing style consumed exclusively by {@link TaffyLayoutEngine}. */
    TaffyStyle taffyStyle() {
        return style;
    }

    public Rect bounds() {
        return bounds;
    }

    public VisualStyle visual() {
        return visual;
    }

    void setBounds(Rect bounds) {
        this.bounds = bounds;
    }

    public @Nullable UiNode<?> parent() {
        return parent;
    }

    public @Nullable UiRoot root() {
        return root;
    }

    public boolean isAttached() {
        return root != null;
    }

    /**
     * Returns {@code true} if this node is {@code ancestor} or has {@code ancestor} in its parent chain.
     */
    public boolean isDescendantOf(@Nullable UiNode<?> ancestor) {
        if (ancestor == null) {
            return false;
        }
        UiNode<?> cur = this;
        while (cur != null) {
            if (cur.equals(ancestor)) {
                return true;
            }
            cur = cur.parent;
        }
        return false;
    }

    public List<UiNode<?>> children() {
        return Collections.unmodifiableList(children);
    }

    public SELF add(UiNode<?> child) {
        if (child == null) {
            return self();
        }
        if (child.parent != null) {
            child.parent.remove(child);
        }
        child.parent = this;
        child.attachRoot(this.root);
        children.add(child);
        markLayoutDirty();
        return self();
    }

    public SELF children(UiNode<?>... nodes) {
        for (UiNode<?> node : nodes) {
            add(node);
        }
        return self();
    }

    public SELF children(List<? extends UiNode<?>> nodes) {
        for (UiNode<?> node : nodes) {
            add(node);
        }
        return self();
    }

    public void remove(UiNode<?> child) {
        if (children.remove(child)) {
            child.parent = null;
            child.attachRoot(null);
            markLayoutDirty();
        }
    }

    public void clearChildren() {
        if (children.isEmpty()) {
            return;
        }
        for (UiNode<?> child : children) {
            child.parent = null;
            child.attachRoot(null);
        }
        children.clear();
        markLayoutDirty();
    }

    void attachRoot(@Nullable UiRoot root) {
        this.root = root;
        for (UiNode<?> child : children) {
            child.attachRoot(root);
        }
    }

    protected void markLayoutDirty() {
        if (root != null) {
            root.markLayoutDirty();
        }
    }

    protected void markVisualDirty() {
        if (root != null) {
            root.markVisualDirty();
        }
    }

    public void requestLayout() {
        markLayoutDirty();
    }

    // --- Fluent Taffy layout API ---

    public SELF row() {
        style.display = visible ? TaffyDisplay.FLEX : TaffyDisplay.NONE;
        style.flexDirection = FlexDirection.ROW;
        markLayoutDirty();
        return self();
    }

    public SELF column() {
        style.display = visible ? TaffyDisplay.FLEX : TaffyDisplay.NONE;
        style.flexDirection = FlexDirection.COLUMN;
        markLayoutDirty();
        return self();
    }

    public SELF wrap() {
        style.flexWrap = FlexWrap.WRAP;
        markLayoutDirty();
        return self();
    }

    public SELF gridColumns(TrackSize... columns) {
        style.display = visible ? TaffyDisplay.GRID : TaffyDisplay.NONE;
        List<TrackSizingFunction> mapped = new ArrayList<>(columns.length);
        for (TrackSize col : columns) {
            mapped.add(mapTrackSize(col));
        }
        style.gridTemplateColumns = mapped;
        markLayoutDirty();
        return self();
    }

    private static TrackSizingFunction mapTrackSize(TrackSize track) {
        return switch (track) {
            case TrackSize.Px px -> TrackSizingFunction.fixed(LengthPercentage.length(px.pixels()));
            case TrackSize.Fr fr -> TrackSizingFunction.flex(fr.weight());
            case TrackSize.Auto ignored -> TrackSizingFunction.AUTO;
        };
    }

    public SELF width(float px) {
        style.size = new TaffySize<>(TaffyDimension.length(px), style.size.height);
        markLayoutDirty();
        return self();
    }

    public SELF height(float px) {
        style.size = new TaffySize<>(style.size.width, TaffyDimension.length(px));
        markLayoutDirty();
        return self();
    }

    public SELF size(float w, float h) {
        style.size = new TaffySize<>(TaffyDimension.length(w), TaffyDimension.length(h));
        markLayoutDirty();
        return self();
    }

    public SELF widthPercent(float fraction) {
        style.size = new TaffySize<>(TaffyDimension.percent(fraction), style.size.height);
        markLayoutDirty();
        return self();
    }

    public SELF widthAuto() {
        style.size = new TaffySize<>(TaffyDimension.AUTO, style.size.height);
        markLayoutDirty();
        return self();
    }

    public SELF heightPercent(float fraction) {
        style.size = new TaffySize<>(style.size.width, TaffyDimension.percent(fraction));
        markLayoutDirty();
        return self();
    }

    public SELF fillSize() {
        style.size = new TaffySize<>(TaffyDimension.percent(1f), TaffyDimension.percent(1f));
        markLayoutDirty();
        return self();
    }

    public SELF minWidth(float px) {
        style.minSize = new TaffySize<>(TaffyDimension.length(px), style.minSize.height);
        markLayoutDirty();
        return self();
    }

    public SELF minHeight(float px) {
        style.minSize = new TaffySize<>(style.minSize.width, TaffyDimension.length(px));
        markLayoutDirty();
        return self();
    }

    public SELF maxWidth(float px) {
        style.maxSize = new TaffySize<>(TaffyDimension.length(px), style.maxSize.height);
        markLayoutDirty();
        return self();
    }

    public SELF maxHeight(float px) {
        style.maxSize = new TaffySize<>(style.maxSize.width, TaffyDimension.length(px));
        markLayoutDirty();
        return self();
    }

    public SELF grow(float grow) {
        style.flexGrow = grow;
        style.flexBasis = grow > 0f ? TaffyDimension.ZERO : TaffyDimension.AUTO;
        markLayoutDirty();
        return self();
    }

    public SELF flexBasisPx(float px) {
        style.flexBasis = TaffyDimension.length(px);
        markLayoutDirty();
        return self();
    }

    public SELF flexBasisAuto() {
        style.flexBasis = TaffyDimension.AUTO;
        markLayoutDirty();
        return self();
    }

    public SELF shrink(float shrink) {
        style.flexShrink = shrink;
        markLayoutDirty();
        return self();
    }

    public SELF padding(float all) {
        style.padding = TaffyRect.all(LengthPercentage.length(all));
        markLayoutDirty();
        return self();
    }

    public SELF padding(float vertical, float horizontal) {
        style.padding = TaffyRect.hv(LengthPercentage.length(horizontal), LengthPercentage.length(vertical));
        markLayoutDirty();
        return self();
    }

    public SELF padding(float left, float top, float right, float bottom) {
        style.padding = TaffyRect.ltrb(
            LengthPercentage.length(left),
            LengthPercentage.length(top),
            LengthPercentage.length(right),
            LengthPercentage.length(bottom)
        );
        markLayoutDirty();
        return self();
    }

    public SELF margin(float all) {
        style.margin = TaffyRect.all(LengthPercentageAuto.length(all));
        markLayoutDirty();
        return self();
    }

    public SELF margin(float left, float top, float right, float bottom) {
        style.margin = TaffyRect.ltrb(
            LengthPercentageAuto.length(left),
            LengthPercentageAuto.length(top),
            LengthPercentageAuto.length(right),
            LengthPercentageAuto.length(bottom)
        );
        markLayoutDirty();
        return self();
    }

    public SELF gap(float all) {
        style.gap = TaffySize.all(LengthPercentage.length(all));
        markLayoutDirty();
        return self();
    }

    public SELF gap(float horizontal, float vertical) {
        style.gap = new TaffySize<>(LengthPercentage.length(horizontal), LengthPercentage.length(vertical));
        markLayoutDirty();
        return self();
    }

    public SELF alignItems(FlexAlign align) {
        style.alignItems = mapAlign(align);
        markLayoutDirty();
        return self();
    }

    public SELF alignSelf(FlexAlign align) {
        style.alignSelf = mapAlign(align);
        markLayoutDirty();
        return self();
    }

    public SELF justifyContent(Justify justify) {
        style.justifyContent = mapJustify(justify);
        markLayoutDirty();
        return self();
    }

    private static @Nullable AlignItems mapAlign(@Nullable FlexAlign align) {
        if (align == null) {
            return null;
        }
        return switch (align) {
            case START -> AlignItems.FLEX_START;
            case CENTER -> AlignItems.CENTER;
            case END -> AlignItems.FLEX_END;
            case STRETCH -> AlignItems.STRETCH;
            case BASELINE -> AlignItems.BASELINE;
        };
    }

    private static @Nullable AlignContent mapJustify(@Nullable Justify justify) {
        if (justify == null) {
            return null;
        }
        return switch (justify) {
            case START -> AlignContent.FLEX_START;
            case CENTER -> AlignContent.CENTER;
            case END -> AlignContent.FLEX_END;
            case SPACE_BETWEEN -> AlignContent.SPACE_BETWEEN;
            case SPACE_AROUND -> AlignContent.SPACE_AROUND;
            case SPACE_EVENLY -> AlignContent.SPACE_EVENLY;
        };
    }

    public SELF absolute() {
        style.position = TaffyPosition.ABSOLUTE;
        markLayoutDirty();
        return self();
    }

    public SELF left(float px) {
        style.inset = new TaffyRect<>(LengthPercentageAuto.length(px), style.inset.right, style.inset.top, style.inset.bottom);
        markLayoutDirty();
        return self();
    }

    public SELF right(float px) {
        style.inset = new TaffyRect<>(style.inset.left, LengthPercentageAuto.length(px), style.inset.top, style.inset.bottom);
        markLayoutDirty();
        return self();
    }

    public SELF top(float px) {
        style.inset = new TaffyRect<>(style.inset.left, style.inset.right, LengthPercentageAuto.length(px), style.inset.bottom);
        markLayoutDirty();
        return self();
    }

    public SELF bottom(float px) {
        style.inset = new TaffyRect<>(style.inset.left, style.inset.right, style.inset.top, LengthPercentageAuto.length(px));
        markLayoutDirty();
        return self();
    }

    // --- Measurement, painting, and interaction ---

    public boolean hasIntrinsicMeasure() {
        return false;
    }

    public Size2f measureIntrinsic(
        Size2f knownDimensions,
        LayoutConstraint constraint,
        TextMeasurer measurer
    ) {
        return Size2f.ZERO;
    }

    public float childOffsetX() {
        return 0f;
    }

    public float childOffsetY() {
        return 0f;
    }

    public boolean clipsChildren() {
        return false;
    }

    public void tick(float deltaSeconds, boolean instant) {
        for (UiNode<?> child : children) {
            if (child.isVisible()) {
                child.tick(deltaSeconds, instant);
            }
        }
    }

    public final void renderTree(SceneCanvas canvas, UiContext ctx) {
        if (!visible || bounds.isEmpty() || visual.opacity() <= 0.001f) {
            return;
        }
        boolean transformed = !visual.isIdentity();
        if (transformed) {
            if (visual.hasScale()) {
                canvas.pushTransform(
                    visual.offsetX(),
                    visual.offsetY(),
                    visual.opacity(),
                    visual.scale(),
                    visual.resolvePivotX(bounds),
                    visual.resolvePivotY(bounds)
                );
            } else {
                canvas.pushTransform(visual.offsetX(), visual.offsetY(), visual.opacity());
            }
        }
        render(canvas, ctx);
        if (clipsChildren()) {
            canvas.pushClip(bounds);
        }
        for (UiNode<?> child : children) {
            child.renderTree(canvas, ctx);
        }
        if (clipsChildren()) {
            canvas.popClip();
        }
        renderAfterChildren(canvas, ctx);
        if (transformed) {
            canvas.popTransform();
        }
    }

    protected void render(SceneCanvas canvas, UiContext ctx) {}

    protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {}

    public boolean isInteractive() {
        return false;
    }

    public boolean isFocusable() {
        return false;
    }

    public boolean acceptsTextInput() {
        return false;
    }

    /**
     * Returns {@code true} while this node holds an active OS IME preedit composition string
     * so keyboard focus traversal and screen shortcuts do not interrupt composition.
     */
    public boolean isComposingText() {
        return false;
    }

    /**
     * Returns this node's layout bounds transformed through all ancestor visual transforms
     * (translation and uniform scale around each ancestor's pivot).
     */
    public Rect transformedBounds() {
        if (bounds.isEmpty()) {
            return bounds;
        }
        float x0 = bounds.x();
        float y0 = bounds.y();
        float x1 = bounds.right();
        float y1 = bounds.bottom();
        boolean changed = false;
        UiNode<?> cur = this;
        while (cur != null) {
            float dx = cur.visual.offsetX();
            float dy = cur.visual.offsetY();
            if (cur.visual.hasScale()) {
                float s = cur.visual.scale();
                float px = cur.visual.resolvePivotX(cur.bounds);
                float py = cur.visual.resolvePivotY(cur.bounds);
                x0 = dx + px + (x0 - px) * s;
                x1 = dx + px + (x1 - px) * s;
                y0 = dy + py + (y0 - py) * s;
                y1 = dy + py + (y1 - py) * s;
                changed = true;
            } else if (dx != 0f || dy != 0f) {
                x0 += dx;
                x1 += dx;
                y0 += dy;
                y1 += dy;
                changed = true;
            }
            cur = cur.parent;
        }
        return changed ? new Rect(x0, y0, Math.max(0f, x1 - x0), Math.max(0f, y1 - y0)) : bounds;
    }

    private float toLocalCoord(float screenCoord, boolean horizontal) {
        List<UiNode<?>> chain = new ArrayList<>();
        UiNode<?> cur = this;
        while (cur != null) {
            chain.add(cur);
            cur = cur.parent;
        }
        float local = screenCoord;
        for (int i = chain.size() - 1; i >= 0; i--) {
            UiNode<?> node = chain.get(i);
            float offset = horizontal ? node.visual.offsetX() : node.visual.offsetY();
            if (node.visual.hasScale()) {
                float pivot = horizontal
                    ? node.visual.resolvePivotX(node.bounds)
                    : node.visual.resolvePivotY(node.bounds);
                local = pivot + (local - offset - pivot) / node.visual.scale();
            } else {
                local -= offset;
            }
        }
        return local;
    }

    /**
     * Converts the screen-space pointer X coordinate into this node's local render coordinate space
     * (matching {@link #bounds()} across ancestor visual translations and scales).
     */
    protected float toLocalPointerX(UiContext ctx) {
        return toLocalCoord(ctx.pointerX(), true);
    }

    /**
     * Converts the screen-space pointer Y coordinate into this node's local render coordinate space
     * (matching {@link #bounds()} across ancestor visual translations and scales).
     */
    protected float toLocalPointerY(UiContext ctx) {
        return toLocalCoord(ctx.pointerY(), false);
    }

    /**
     * Returns {@code true} when an active modal overlay or a non-modal popup covering the pointer
     * occludes this node.
     */
    protected boolean isBlockedByOverlay(UiContext ctx) {
        if (!ctx.overlays().hasOverlays()) {
            return false;
        }
        List<OverlayEntry> list = ctx.overlays().entries();
        for (int i = list.size() - 1; i >= 0; i--) {
            OverlayEntry entry = list.get(i);
            if (isDescendantOf(entry.content())) {
                return false;
            }
            if (entry.modal()) {
                return true;
            }
            if (ctx.hasPointer() && entry.content().containsTransformedPoint(ctx.pointerX(), ctx.pointerY())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Fast O(1) AABB proximity test for Windows 10 Fluent Reveal Highlight illumination.
     * Unconditionally disabled in High-Contrast mode, reduced-motion mode, or when occluded by an overlay.
     */
    protected boolean isWithinRevealRange(UiContext ctx, float radiusPx) {
        if (radiusPx <= 0f || bounds.isEmpty() || !ctx.hasPointer() || ctx.theme().isHighContrast()) {
            return false;
        }
        UiRoot r = root();
        if (r != null && r.motion().isReducedMotion()) {
            return false;
        }
        if (isBlockedByOverlay(ctx)) {
            return false;
        }
        float localX = toLocalPointerX(ctx);
        float localY = toLocalPointerY(ctx);
        return bounds.outset(radiusPx).contains(localX, localY);
    }

    public @Nullable Rect textInputBounds() {
        return transformedBounds();
    }

    public CursorShape preferredCursor() {
        return isInteractive() ? CursorShape.POINTER : CursorShape.DEFAULT;
    }

    public boolean ensureChildVisible(Rect childBounds) {
        return false;
    }

    public boolean isHovered() {
        return hovered;
    }

    void setHovered(boolean hovered) {
        if (this.hovered != hovered) {
            this.hovered = hovered;
            onHoverChanged(hovered);
        }
    }

    protected void onHoverChanged(boolean hovered) {}

    public boolean isPressed() {
        return pressed;
    }

    void setPressed(boolean pressed) {
        if (this.pressed != pressed) {
            this.pressed = pressed;
            onPressedChanged(pressed);
        }
    }

    protected void onPressedChanged(boolean pressed) {}

    public boolean isFocused() {
        return focused;
    }

    void setFocused(boolean focused) {
        if (this.focused != focused) {
            this.focused = focused;
            onFocusChanged(focused);
        }
    }

    protected void onFocusChanged(boolean focused) {}

    public boolean onPointerDown(float x, float y, int button) {
        return false;
    }

    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        return false;
    }

    public boolean onPointerClick(float x, float y, int button, int clickCount) {
        return false;
    }

    public boolean onPointerDrag(float x, float y, int button) {
        return false;
    }

    public boolean onScroll(float x, float y, double deltaX, double deltaY) {
        return false;
    }

    public boolean onKeyDown(int keyCode, int modifiers) {
        return false;
    }

    public boolean onKeyUp(int keyCode, int modifiers) {
        return false;
    }

    public boolean onCharTyped(int codePoint) {
        return false;
    }

    public boolean onPreeditUpdated(PreeditState preedit) {
        return false;
    }

    public @Nullable UiNode<?> hitTest(float x, float y) {
        if (!visible || visual.opacity() <= 0.001f) {
            return null;
        }
        float localX;
        float localY;
        if (visual.hasScale()) {
            float s = visual.scale();
            float px = visual.resolvePivotX(bounds);
            float py = visual.resolvePivotY(bounds);
            localX = px + (x - visual.offsetX() - px) / s;
            localY = py + (y - visual.offsetY() - py) / s;
        } else {
            localX = x - visual.offsetX();
            localY = y - visual.offsetY();
        }
        if (!bounds.contains(localX, localY)) {
            return null;
        }
        for (int i = children.size() - 1; i >= 0; i--) {
            UiNode<?> hit = children.get(i).hitTest(localX, localY);
            if (hit != null) {
                return hit;
            }
        }
        return isInteractive() ? this : null;
    }

    /**
     * Checks whether a screen-space point falls inside this node's visually transformed bounds
     * and every clipping ancestor's transformed bounds (matching {@link #renderTree} and {@link #hitTest}).
     */
    public boolean containsTransformedPoint(float x, float y) {
        List<UiNode<?>> chain = new ArrayList<>();
        UiNode<?> cur = this;
        while (cur != null) {
            chain.add(cur);
            cur = cur.parent;
        }
        float lx = x;
        float ly = y;
        for (int i = chain.size() - 1; i >= 0; i--) {
            UiNode<?> node = chain.get(i);
            if (!node.visible || node.visual.opacity() <= 0.001f) {
                return false;
            }
            if (node.visual.hasScale()) {
                float s = node.visual.scale();
                float px = node.visual.resolvePivotX(node.bounds);
                float py = node.visual.resolvePivotY(node.bounds);
                lx = px + (lx - node.visual.offsetX() - px) / s;
                ly = py + (ly - node.visual.offsetY() - py) / s;
            } else {
                lx -= node.visual.offsetX();
                ly -= node.visual.offsetY();
            }
            if ((i == 0 || node.clipsChildren()) && !node.bounds.contains(lx, ly)) {
                return false;
            }
        }
        return true;
    }

    public @Nullable UiNode<?> findById(String targetId) {
        if (targetId != null && targetId.equals(this.id)) {
            return this;
        }
        for (UiNode<?> child : children) {
            UiNode<?> found = child.findById(targetId);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
