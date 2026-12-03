package io.github.richasy.rodel.ui.core.layout;

import io.github.richasy.rodel.ui.core.input.InputMode;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.inspector.UiInspector;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.motion.ThemeTransition;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Owns a retained {@link UiNode} tree, dirty-driven Taffy layout, pointer/keyboard focus,
 * animations, and top-stratum tooltip presentation.
 */
public final class UiRoot {
    private final TaffyLayoutEngine layoutEngine = new TaffyLayoutEngine();
    private final MotionController motion = new MotionController();
    private final ThemeTransition themeTransition = new ThemeTransition(RodelThemes.DARK);
    private final UiInspector inspector = new UiInspector();
    private final SpringMotion tooltipProgress = new SpringMotion(0f, new SpringSpec(680f, 1.0f, 0.002f));
    private @Nullable TooltipRequest lastTooltip;
    private @Nullable UiNode<?> rootNode;
    private InputMode inputMode = InputMode.POINTER;
    private float viewportWidth;
    private float viewportHeight;
    private boolean layoutDirty = true;
    private long layoutCount;

    private @Nullable UiNode<?> hoveredNode;
    private @Nullable UiNode<?> pressedNode;
    private @Nullable UiNode<?> focusedNode;
    private float lastPointerX = -1f;
    private float lastPointerY = -1f;

    public UiRoot(@Nullable UiNode<?> rootNode) {
        setRoot(rootNode);
    }

    public void setRoot(@Nullable UiNode<?> rootNode) {
        if (this.rootNode != null) {
            this.rootNode.attachRoot(null);
        }
        this.rootNode = rootNode;
        this.hoveredNode = null;
        this.pressedNode = null;
        this.focusedNode = null;
        if (this.rootNode != null) {
            this.rootNode.attachRoot(this);
        }
        this.motion.clear();
        this.layoutDirty = true;
    }

    public @Nullable UiNode<?> rootNode() {
        return rootNode;
    }

    public MotionController motion() {
        return motion;
    }

    public UiInspector inspector() {
        return inspector;
    }

    public UiTheme theme() {
        return themeTransition.current();
    }

    public UiTheme targetTheme() {
        return themeTransition.target();
    }

    public void setTheme(UiTheme theme) {
        if (theme != null) {
            themeTransition.snapTo(theme);
        }
    }

    public void transitionTheme(UiTheme nextTheme, float durationSeconds) {
        if (nextTheme != null) {
            themeTransition.transitionTo(nextTheme, durationSeconds, motion.isReducedMotion());
        }
    }

    public boolean isAnimating() {
        return motion.isAnimating() || themeTransition.isActive() || tooltipProgress.isActive();
    }

    public InputMode inputMode() {
        return inputMode;
    }

    public void setInputMode(InputMode mode) {
        if (mode != null) {
            this.inputMode = mode;
        }
    }

    public void markLayoutDirty() {
        this.layoutDirty = true;
    }

    public long layoutCount() {
        return layoutCount;
    }

    public @Nullable UiNode<?> hoveredNode() {
        return hoveredNode;
    }

    public @Nullable UiNode<?> focusedNode() {
        return focusedNode;
    }

    public void focus(@Nullable UiNode<?> node) {
        if (Objects.equals(focusedNode, node)) {
            return;
        }
        if (focusedNode != null) {
            focusedNode.setFocused(false);
        }
        focusedNode = (node != null && node.isVisible() && node.isFocusable()) ? node : null;
        if (focusedNode != null) {
            focusedNode.setFocused(true);
        }
    }

    public void layoutIfNeeded(float width, float height, TextMeasurer measurer) {
        if (rootNode == null) {
            return;
        }
        boolean sizeChanged = Math.abs(width - viewportWidth) > 0.01f || Math.abs(height - viewportHeight) > 0.01f;
        if (layoutDirty || sizeChanged) {
            viewportWidth = width;
            viewportHeight = height;
            layoutEngine.compute(rootNode, width, height, measurer);
            layoutDirty = false;
            layoutCount++;
            if (lastPointerX >= 0f && lastPointerY >= 0f) {
                updateHover(lastPointerX, lastPointerY);
            }
        }
    }

    public void tick(float deltaSeconds) {
        boolean instant = themeTransition.target().isHighContrast() || motion.isReducedMotion();
        themeTransition.advance(deltaSeconds, instant);
        motion.tick(deltaSeconds, instant);
        if (rootNode != null) {
            rootNode.tick(deltaSeconds, instant);
        }
    }

    public void render(SceneCanvas canvas, float width, float height, float deltaSeconds, TextMeasurer measurer) {
        if (rootNode == null) {
            return;
        }
        layoutIfNeeded(width, height, measurer);
        tick(deltaSeconds);
        UiTheme activeTheme = themeTransition.current();
        float normX = (viewportWidth > 1f && lastPointerX >= 0f)
            ? Math.max(-1f, Math.min(1f, (lastPointerX / viewportWidth) * 2f - 1f))
            : 0f;
        float normY = (viewportHeight > 1f && lastPointerY >= 0f)
            ? Math.max(-1f, Math.min(1f, (lastPointerY / viewportHeight) * 2f - 1f))
            : 0f;
        UiContext ctx = new UiContext(
            activeTheme, measurer, inputMode, viewportWidth, viewportHeight, normX, normY, deltaSeconds
        );
        rootNode.renderTree(canvas, ctx);
        TooltipRequest tooltip = ctx.tooltipRequest();
        boolean instant = activeTheme.isHighContrast() || motion.isReducedMotion();
        if (tooltip != null) {
            if (lastTooltip == null) {
                tooltipProgress.snap(instant ? 1f : 0f);
            }
            lastTooltip = tooltip;
            tooltipProgress.setTarget(1f);
            tooltipProgress.advance(deltaSeconds, instant);
            float reveal = Math.max(0f, Math.min(1f, tooltipProgress.value()));
            if (reveal > 0.02f) {
                renderTooltip(canvas, ctx, activeTheme, tooltip, reveal);
            }
        } else {
            lastTooltip = null;
            tooltipProgress.snap(0f);
        }
        inspector.render(canvas, this, ctx);
    }

    private void renderTooltip(SceneCanvas canvas, UiContext ctx, UiTheme theme, TooltipRequest tooltip, float reveal) {
        float fontSize = 12f;
        float padX = 11f;
        float padY = 6f;
        float textWidth = ctx.textMeasurer().measureWidth(tooltip.text(), FontRole.UI_REGULAR, fontSize);
        float textHeight = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, fontSize);
        float boxW = Math.min(viewportWidth - 16f, textWidth + padX * 2f);
        float boxH = textHeight + padY * 2f;

        // Center cleanly above the hovered control, clamped within viewport margins.
        Rect anchor = tooltip.anchor();
        float x = anchor.x() + (anchor.width() - boxW) * 0.5f;
        if (x < 8f) {
            x = 8f;
        }
        if (x + boxW > viewportWidth - 8f) {
            x = Math.max(8f, viewportWidth - 8f - boxW);
        }
        float y = anchor.y() - boxH - 8f;
        if (y < 8f) {
            y = Math.min(viewportHeight - 8f - boxH, anchor.bottom() + 8f);
        }

        Rect box = new Rect(Math.round(x), Math.round(y), Math.round(boxW), Math.round(boxH));
        canvas.nextStratum();
        boolean animated = reveal < 0.999f;
        if (animated) {
            canvas.pushTransform(0f, (1f - reveal) * 4f, reveal);
        }
        if (theme.isHighContrast()) {
            canvas.surface(box, 0f, theme.surface(), theme.surface(), 1.5f, theme.focus(), BevelStyle.FLAT, 0, 0, 0);
            canvas.text(
                tooltip.text(),
                box.x() + padX,
                box.y() + (box.height() - textHeight) * 0.5f,
                box.width() - padX * 2f,
                FontRole.UI_REGULAR,
                fontSize,
                theme.ink(),
                DrawCommand.TextAlign.LEFT,
                true
            );
        } else {
            // Sleek rounded smoked-glass Fluent tooltip resolved strictly from UiTheme semantic tokens!
            var sem = theme.semantics();
            float radius = 6f;
            canvas.shadow(box, radius, 10f, 0f, 0f, 2f, ColorUtil.withAlpha(theme.shadow(), 0.65f), false, false);
            canvas.surface(box, radius, sem.tooltipTop(), sem.tooltipBottom(), 0.85f, sem.tooltipBorder(), BevelStyle.FLAT, 0, 0, 0);
            canvas.text(
                tooltip.text(),
                box.x() + padX,
                box.y() + (box.height() - textHeight) * 0.5f,
                box.width() - padX * 2f,
                FontRole.UI_REGULAR,
                fontSize,
                sem.tooltipInk(),
                DrawCommand.TextAlign.LEFT,
                true
            );
        }
        if (animated) {
            canvas.popTransform();
        }
    }

    // --- Pointer & keyboard dispatch ---

    public void pointerMoved(float x, float y) {
        if (Math.abs(x - lastPointerX) > 0.5f || Math.abs(y - lastPointerY) > 0.5f) {
            inputMode = InputMode.POINTER;
        }
        lastPointerX = x;
        lastPointerY = y;
        updateHover(x, y);
        if (pressedNode != null) {
            pressedNode.onPointerDrag(x, y, 0);
        }
    }

    private void updateHover(float x, float y) {
        UiNode<?> hit = rootNode != null ? rootNode.hitTest(x, y) : null;
        if (Objects.equals(hit, hoveredNode)) {
            return;
        }
        if (hoveredNode != null) {
            hoveredNode.setHovered(false);
        }
        hoveredNode = hit;
        if (hoveredNode != null) {
            hoveredNode.setHovered(true);
        }
    }

    public boolean pointerDown(float x, float y, int button) {
        inputMode = InputMode.POINTER;
        lastPointerX = x;
        lastPointerY = y;
        updateHover(x, y);
        if (hoveredNode != null) {
            if (hoveredNode.isFocusable()) {
                focus(hoveredNode);
            }
            if (hoveredNode.onPointerDown(x, y, button)) {
                pressedNode = hoveredNode;
                pressedNode.setPressed(true);
                return true;
            }
        }
        return false;
    }

    public boolean pointerUp(float x, float y, int button) {
        lastPointerX = x;
        lastPointerY = y;
        updateHover(x, y);
        if (pressedNode != null) {
            UiNode<?> target = pressedNode;
            pressedNode = null;
            target.setPressed(false);
            boolean inside = target.containsTransformedPoint(x, y);
            return target.onPointerUp(x, y, button, inside);
        }
        return false;
    }

    public boolean mouseScrolled(float x, float y, double deltaX, double deltaY) {
        if (rootNode == null) {
            return false;
        }
        UiNode<?> current = rootNode.hitTest(x, y);
        if (current == null) {
            current = findDeepestContaining(rootNode, x, y);
        }
        while (current != null) {
            if (current.onScroll(x, y, deltaX, deltaY)) {
                layoutEngine.refreshOffsets(rootNode);
                updateHover(x, y);
                return true;
            }
            current = current.parent();
        }
        return false;
    }

    private @Nullable UiNode<?> findDeepestContaining(UiNode<?> node, float x, float y) {
        if (!node.isVisible() || !node.bounds().contains(x, y)) {
            return null;
        }
        for (int i = node.children().size() - 1; i >= 0; i--) {
            UiNode<?> found = findDeepestContaining(node.children().get(i), x, y);
            if (found != null) {
                return found;
            }
        }
        return node;
    }

    public boolean keyDown(int keyCode, int modifiers) {
        if (rootNode == null) {
            return false;
        }
        if (keyCode == KeyCode.F9) {
            inspector.toggle();
            return true;
        }
        if (keyCode == KeyCode.TAB) {
            inputMode = InputMode.KEYBOARD;
            boolean backwards = (modifiers & KeyCode.MOD_SHIFT) != 0;
            moveFocus(backwards ? -1 : 1);
            return true;
        }
        if (keyCode == KeyCode.UP || keyCode == KeyCode.LEFT) {
            inputMode = InputMode.KEYBOARD;
            if (focusedNode != null && focusedNode.onKeyDown(keyCode, modifiers)) {
                return true;
            }
            moveFocus(-1);
            return true;
        }
        if (keyCode == KeyCode.DOWN || keyCode == KeyCode.RIGHT) {
            inputMode = InputMode.KEYBOARD;
            if (focusedNode != null && focusedNode.onKeyDown(keyCode, modifiers)) {
                return true;
            }
            moveFocus(1);
            return true;
        }
        if (focusedNode != null) {
            inputMode = InputMode.KEYBOARD;
            return focusedNode.onKeyDown(keyCode, modifiers);
        }
        return false;
    }

    private void moveFocus(int delta) {
        if (rootNode == null) {
            focus(null);
            return;
        }
        List<UiNode<?>> focusables = new ArrayList<>();
        collectFocusables(rootNode, focusables);
        if (focusables.isEmpty()) {
            focus(null);
            return;
        }
        int index = focusedNode != null ? focusables.indexOf(focusedNode) : -1;
        int next = index < 0
            ? (delta >= 0 ? 0 : focusables.size() - 1)
            : Math.floorMod(index + delta, focusables.size());
        focus(focusables.get(next));
    }

    private void collectFocusables(UiNode<?> node, List<UiNode<?>> out) {
        if (!node.isVisible()) {
            return;
        }
        if (node.isFocusable()) {
            out.add(node);
        }
        for (UiNode<?> child : node.children()) {
            collectFocusables(child, out);
        }
    }

    public @Nullable UiNode<?> findById(String id) {
        return rootNode != null ? rootNode.findById(id) : null;
    }
}
