package io.github.richasy.rodel.ui.core.layout;

import dev.vfyjxf.taffy.geometry.FloatSize;
import dev.vfyjxf.taffy.geometry.TaffyRect;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.AvailableSpace;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.FlexWrap;
import dev.vfyjxf.taffy.style.LengthPercentage;
import dev.vfyjxf.taffy.style.LengthPercentageAuto;
import dev.vfyjxf.taffy.style.TaffyDimension;
import dev.vfyjxf.taffy.style.TaffyDisplay;
import dev.vfyjxf.taffy.style.TaffyPosition;
import dev.vfyjxf.taffy.style.TaffyStyle;
import dev.vfyjxf.taffy.style.TrackSizingFunction;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.motion.VisualStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Base retained layout and rendering node backed by Taffy Flexbox/Grid.
 */
public abstract class UiNode<SELF extends UiNode<SELF>> {
    protected final TaffyStyle style = new TaffyStyle();
    private final List<UiNode<?>> children = new ArrayList<>();
    private UiNode<?> parent;
    private UiRoot root;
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
            style.display = visible ? defaultDisplay() : TaffyDisplay.NONE;
            markLayoutDirty();
        }
        return self();
    }

    protected TaffyDisplay defaultDisplay() {
        return TaffyDisplay.FLEX;
    }

    public TaffyStyle style() {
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

    public UiNode<?> parent() {
        return parent;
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

    void attachRoot(UiRoot root) {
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

    public SELF gridColumns(TrackSizingFunction... columns) {
        style.display = visible ? TaffyDisplay.GRID : TaffyDisplay.NONE;
        style.gridTemplateColumns = Arrays.asList(columns);
        markLayoutDirty();
        return self();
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

    public SELF flexBasis(TaffyDimension basis) {
        style.flexBasis = basis != null ? basis : TaffyDimension.AUTO;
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

    public SELF alignItems(AlignItems align) {
        style.alignItems = align;
        markLayoutDirty();
        return self();
    }

    public SELF alignSelf(AlignItems align) {
        style.alignSelf = align;
        markLayoutDirty();
        return self();
    }

    public SELF justifyContent(AlignContent justify) {
        style.justifyContent = justify;
        markLayoutDirty();
        return self();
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

    public FloatSize measureIntrinsic(
        FloatSize knownDimensions,
        TaffySize<AvailableSpace> availableSpace,
        TextMeasurer measurer
    ) {
        return FloatSize.ZERO;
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
            canvas.pushTransform(visual.offsetX(), visual.offsetY(), visual.opacity());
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

    public boolean onPointerDrag(float x, float y, int button) {
        return false;
    }

    public boolean onScroll(float x, float y, double deltaX, double deltaY) {
        return false;
    }

    public boolean onKeyDown(int keyCode, int modifiers) {
        return false;
    }

    public UiNode<?> hitTest(float x, float y) {
        if (!visible || !bounds.contains(x, y)) {
            return null;
        }
        for (int i = children.size() - 1; i >= 0; i--) {
            UiNode<?> hit = children.get(i).hitTest(x, y);
            if (hit != null) {
                return hit;
            }
        }
        return isInteractive() ? this : null;
    }

    public UiNode<?> findById(String targetId) {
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
