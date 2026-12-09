package io.github.richasy.rodel.ui.core.layout;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.InputMode;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.PlatformServices;
import io.github.richasy.rodel.ui.core.input.PreeditState;
import io.github.richasy.rodel.ui.core.input.ShortcutRegistry;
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
import java.util.function.LongSupplier;

/**
 * Owns a retained {@link UiNode} tree, dirty-driven Taffy layout, stacked overlays,
 * shortcuts, pointer/keyboard/IME focus, animations, and top-stratum tooltip presentation.
 */
public final class UiRoot {
    private static final long MULTI_CLICK_WINDOW_NANOS = 450_000_000L;
    private static final float MULTI_CLICK_MAX_DISTANCE_SQ = 25f;

    private final TaffyLayoutEngine layoutEngine = new TaffyLayoutEngine();
    private final MotionController motion = new MotionController();
    private final ThemeTransition themeTransition = new ThemeTransition(RodelThemes.DARK);
    private final UiInspector inspector = new UiInspector();
    private final ShortcutRegistry shortcuts = new ShortcutRegistry();
    private final SpringMotion tooltipProgress = new SpringMotion(0f, new SpringSpec(680f, 1.0f, 0.002f));
    private final OverlayHost overlays;

    private PlatformServices platform = PlatformServices.NOOP;
    private LongSupplier clockNanos = System::nanoTime;
    private TextMeasurer lastTextMeasurer = TextMeasurer.MONOSPACE_TEST;
    private @Nullable TooltipRequest lastTooltip;
    private @Nullable UiNode<?> rootNode;
    private InputMode inputMode = InputMode.POINTER;
    private float viewportWidth;
    private float viewportHeight;
    private boolean layoutDirty = true;
    private boolean visualDirty = true;
    private boolean refreshingOffsets;
    private long layoutCount;
    private float lastDeltaSeconds;
    private float pendingTooltipDt;

    private @Nullable UiNode<?> hoveredNode;
    private @Nullable UiNode<?> pressedNode;
    private int pressedButton = -1;
    private @Nullable UiNode<?> focusedNode;
    private float lastPointerX = -1f;
    private float lastPointerY = -1f;

    private long lastClickNanos;
    private float lastClickX = Float.NaN;
    private float lastClickY = Float.NaN;
    private int lastClickButton = -1;
    private int clickCount;
    private @Nullable UiNode<?> lastClickTarget;

    private boolean lastTextInputActive;
    private @Nullable UiNode<?> lastTextInputNode;
    private @Nullable Rect lastTextInputBounds;
    private CursorShape lastCursorShape = CursorShape.DEFAULT;

    public UiRoot(@Nullable UiNode<?> rootNode) {
        this.overlays = new OverlayHost(this);
        setRoot(rootNode);
    }

    public void setRoot(@Nullable UiNode<?> rootNode) {
        if (overlays.hasOverlays()) {
            overlays.dismissAll();
        }
        if (this.focusedNode != null) {
            this.focusedNode.setFocused(false);
        }
        if (this.rootNode != null) {
            this.rootNode.attachRoot(null);
        }
        this.rootNode = rootNode;
        this.hoveredNode = null;
        this.pressedNode = null;
        this.pressedButton = -1;
        this.focusedNode = null;
        this.lastClickTarget = null;
        this.clickCount = 0;
        if (this.rootNode != null) {
            this.rootNode.attachRoot(this);
        }
        this.motion.clear();
        this.layoutDirty = true;
        this.visualDirty = true;
        syncTextInputState();
        syncCursorState(CursorShape.DEFAULT);
    }

    public @Nullable UiNode<?> rootNode() {
        return rootNode;
    }

    public OverlayHost overlays() {
        return overlays;
    }

    public ShortcutRegistry shortcuts() {
        return shortcuts;
    }

    public PlatformServices platform() {
        return platform;
    }

    public void setPlatformServices(@Nullable PlatformServices services) {
        this.platform = services != null ? services : PlatformServices.NOOP;
        invalidateTextInputSync();
        this.lastCursorShape = CursorShape.DEFAULT;
        syncTextInputState();
    }

    void setClockNanos(LongSupplier clockNanos) {
        this.clockNanos = Objects.requireNonNull(clockNanos, "clockNanos");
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
            if (!theme.equals(themeTransition.current()) || themeTransition.isActive()) {
                visualDirty = true;
            }
            themeTransition.snapTo(theme);
        }
    }

    public void transitionTheme(UiTheme nextTheme, float durationSeconds) {
        if (nextTheme != null) {
            if (!nextTheme.equals(themeTransition.target())) {
                visualDirty = true;
            }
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
        if (mode != null && this.inputMode != mode) {
            this.inputMode = mode;
            this.visualDirty = true;
        }
    }

    public void markLayoutDirty() {
        this.layoutDirty = true;
        this.visualDirty = true;
    }

    public boolean isLayoutDirty() {
        return layoutDirty;
    }

    public void markVisualDirty() {
        this.visualDirty = true;
    }

    public boolean isVisualDirty() {
        return visualDirty;
    }

    public boolean consumeVisualDirty() {
        boolean wasDirty = visualDirty;
        visualDirty = false;
        return wasDirty;
    }

    public boolean needsRedraw() {
        return layoutDirty || visualDirty || isAnimating();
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

    public boolean hasPressedNode() {
        return pressedNode != null;
    }

    public int clickCount() {
        return clickCount;
    }

    public CursorShape currentCursor() {
        return lastCursorShape;
    }

    public @Nullable TooltipRequest activeTooltip() {
        return lastTooltip;
    }

    public boolean capturesTextInput() {
        return focusedNode != null && focusedNode.isVisible() && focusedNode.acceptsTextInput();
    }

    public boolean isComposingText() {
        return focusedNode != null && focusedNode.isVisible() && focusedNode.isComposingText();
    }

    /**
     * Clears cached platform text-input synchronization state so the next {@link #syncTextInputState()}
     * unconditionally re-emits the current text-input focus and candidate bounds to the host platform.
     */
    public void invalidateTextInputSync() {
        this.lastTextInputActive = false;
        this.lastTextInputNode = null;
        this.lastTextInputBounds = null;
    }

    public void focus(@Nullable UiNode<?> node) {
        UiNode<?> resolved = (node != null && node.isVisible() && node.isFocusable()) ? node : null;
        OverlayEntry topModal = overlays.topModal();
        if (topModal != null && resolved != null && !resolved.isDescendantOf(topModal.content())) {
            return;
        }
        if (Objects.equals(focusedNode, resolved)) {
            syncTextInputState();
            return;
        }
        if (focusedNode != null) {
            focusedNode.setFocused(false);
        }
        focusedNode = resolved;
        if (focusedNode != null) {
            focusedNode.setFocused(true);
        }
        visualDirty = true;
        syncTextInputState();
    }

    void onModalOpened(UiNode<?> modalContent) {
        List<UiNode<?>> focusables = new ArrayList<>();
        collectFocusables(modalContent, focusables);
        focus(focusables.isEmpty() ? null : focusables.getFirst());
    }

    void clearInteractionStateInside(UiNode<?> subtree) {
        if (hoveredNode != null && hoveredNode.isDescendantOf(subtree)) {
            hoveredNode.setHovered(false);
            hoveredNode = null;
        }
        if (pressedNode != null && pressedNode.isDescendantOf(subtree)) {
            pressedNode.setPressed(false);
            pressedNode = null;
            pressedButton = -1;
        }
        if (focusedNode != null && focusedNode.isDescendantOf(subtree)) {
            focusedNode.setFocused(false);
            focusedNode = null;
            syncTextInputState();
        }
        if (lastClickTarget != null && lastClickTarget.isDescendantOf(subtree)) {
            lastClickTarget = null;
            clickCount = 0;
        }
    }

    public void refreshLayoutOffsets() {
        if (refreshingOffsets) {
            return;
        }
        refreshingOffsets = true;
        try {
            if (rootNode != null) {
                layoutEngine.refreshOffsets(rootNode);
            }
            for (OverlayEntry entry : overlays.entries()) {
                entry.layoutEngine().refreshOffsets(entry.content(), entry.placedX(), entry.placedY());
            }
            visualDirty = true;
            if (lastPointerX >= 0f && lastPointerY >= 0f) {
                updateHover(lastPointerX, lastPointerY);
            }
        } finally {
            refreshingOffsets = false;
        }
    }

    public void layoutIfNeeded(float viewportWidth, float viewportHeight, TextMeasurer measurer) {
        if (measurer != null) {
            this.lastTextMeasurer = measurer;
        }
        if (rootNode == null) {
            return;
        }
        boolean sizeChanged = Math.abs(viewportWidth - this.viewportWidth) > 0.01f
            || Math.abs(viewportHeight - this.viewportHeight) > 0.01f;
        if (layoutDirty || sizeChanged) {
            this.viewportWidth = viewportWidth;
            this.viewportHeight = viewportHeight;
            layoutEngine.compute(rootNode, viewportWidth, viewportHeight, this.lastTextMeasurer);
            for (OverlayEntry entry : overlays.entries()) {
                entry.layoutEngine().computeOverlay(entry, viewportWidth, viewportHeight, this.lastTextMeasurer);
            }
            layoutDirty = false;
            visualDirty = true;
            layoutCount++;
            if (lastPointerX >= 0f && lastPointerY >= 0f) {
                updateHover(lastPointerX, lastPointerY);
            }
        }
    }

    public void advance(float dt) {
        this.lastDeltaSeconds = dt;
        this.pendingTooltipDt = dt;
        boolean instant = themeTransition.target().isHighContrast() || motion.isReducedMotion();
        boolean themeActive = themeTransition.isActive();
        boolean themeChanged = themeTransition.advance(dt, instant);
        boolean motionActive = motion.isAnimating();
        boolean motionChanged = motion.tick(dt, instant);
        boolean tooltipActive = tooltipProgress.isActive();
        boolean tooltipChanged = false;
        if (lastTooltip != null) {
            tooltipChanged = tooltipProgress.advance(dt, instant);
            this.pendingTooltipDt = 0f;
        }
        if (themeActive || themeChanged || motionActive || motionChanged || tooltipActive || tooltipChanged) {
            visualDirty = true;
        }
        if (rootNode != null) {
            rootNode.tick(dt, instant);
        }
        for (OverlayEntry entry : overlays.entries()) {
            entry.content().tick(dt, instant);
        }
    }

    public void tick(float deltaSeconds) {
        advance(deltaSeconds);
    }

    public void paint(SceneCanvas canvas) {
        if (rootNode == null) {
            visualDirty = false;
            pendingTooltipDt = 0f;
            return;
        }
        UiTheme activeTheme = themeTransition.current();
        float normX = (viewportWidth > 1f && lastPointerX >= 0f)
            ? Math.max(-1f, Math.min(1f, (lastPointerX / viewportWidth) * 2f - 1f))
            : 0f;
        float normY = (viewportHeight > 1f && lastPointerY >= 0f)
            ? Math.max(-1f, Math.min(1f, (lastPointerY / viewportHeight) * 2f - 1f))
            : 0f;
        UiContext ctx = new UiContext(
            activeTheme, lastTextMeasurer, inputMode, viewportWidth, viewportHeight,
            lastPointerX, lastPointerY, normX, normY, lastDeltaSeconds,
            platform, overlays
        );
        rootNode.renderTree(canvas, ctx);

        for (OverlayEntry entry : overlays.entries()) {
            canvas.nextStratum();
            if (entry.modal()) {
                int scrim = activeTheme.semantics().overlayScrim();
                canvas.surface(
                    new Rect(0f, 0f, viewportWidth, viewportHeight),
                    0f,
                    scrim,
                    scrim,
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }
            entry.content().renderTree(canvas, ctx);
        }

        TooltipRequest tooltip = ctx.tooltipRequest();
        boolean instant = activeTheme.isHighContrast() || motion.isReducedMotion();
        if (tooltip != null) {
            if (lastTooltip == null) {
                tooltipProgress.snap(instant ? 1f : 0f);
            }
            lastTooltip = tooltip;
            tooltipProgress.setTarget(1f);
            if (pendingTooltipDt > 0f || instant) {
                tooltipProgress.advance(pendingTooltipDt, instant);
            }
            float reveal = Math.max(0f, Math.min(1f, tooltipProgress.value()));
            if (reveal > 0.02f) {
                renderTooltip(canvas, ctx, activeTheme, tooltip, reveal);
            }
        } else {
            lastTooltip = null;
            tooltipProgress.snap(0f);
        }
        pendingTooltipDt = 0f;
        inspector.render(canvas, this, ctx);

        syncTextInputState();
        CursorShape resolvedCursor = ctx.requestedCursor() != CursorShape.DEFAULT
            ? ctx.requestedCursor()
            : (hoveredNode != null ? hoveredNode.preferredCursor() : CursorShape.DEFAULT);
        syncCursorState(resolvedCursor);
        visualDirty = false;
    }

    public void render(SceneCanvas canvas, float width, float height, float deltaSeconds, TextMeasurer measurer) {
        if (rootNode == null) {
            return;
        }
        layoutIfNeeded(width, height, measurer);
        advance(deltaSeconds);
        paint(canvas);
    }

    public void syncTextInputState() {
        boolean active = capturesTextInput();
        @Nullable UiNode<?> targetNode = active ? focusedNode : null;
        @Nullable Rect bounds = (active && targetNode != null) ? targetNode.textInputBounds() : null;
        boolean nodeChanged = !Objects.equals(targetNode, lastTextInputNode);
        boolean switchedField = active && lastTextInputActive && nodeChanged;
        if (active != lastTextInputActive || nodeChanged || !Objects.equals(bounds, lastTextInputBounds)) {
            lastTextInputActive = active;
            lastTextInputNode = targetNode;
            lastTextInputBounds = bounds;
            if (switchedField) {
                platform.clearTextInputComposition();
            }
            platform.updateTextInput(active, bounds);
        }
    }

    private void syncCursorState(CursorShape desired) {
        CursorShape next = desired != null ? desired : CursorShape.DEFAULT;
        if (next != lastCursorShape) {
            lastCursorShape = next;
            platform.setCursor(next);
        }
    }

    private void renderTooltip(SceneCanvas canvas, UiContext ctx, UiTheme theme, TooltipRequest tooltip, float reveal) {
        float fontSize = 12f;
        float padX = 11f;
        float maxContentW = Math.max(80f, Math.min(380f, viewportWidth - 38f));
        List<String> lines = wrapTooltipLines(
            tooltip.text(),
            ctx.textMeasurer(),
            FontRole.UI_REGULAR,
            fontSize,
            maxContentW
        );
        if (lines.isEmpty()) {
            return;
        }
        float padY = lines.size() > 1 ? 8f : 6f;
        float lineGap = 3f;
        float textHeight = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, fontSize);
        float maxBoxH = Math.max(24f, viewportHeight - 16f);
        float totalTextH = lines.size() * textHeight + Math.max(0, lines.size() - 1) * lineGap;
        if (totalTextH + padY * 2f > maxBoxH && viewportWidth - 38f > maxContentW + 24f) {
            maxContentW = Math.max(maxContentW, viewportWidth - 38f);
            lines = wrapTooltipLines(tooltip.text(), ctx.textMeasurer(), FontRole.UI_REGULAR, fontSize, maxContentW);
            padY = lines.size() > 1 ? 8f : 6f;
            totalTextH = lines.size() * textHeight + Math.max(0, lines.size() - 1) * lineGap;
        }
        float widestLine = 0f;
        for (String line : lines) {
            widestLine = Math.max(widestLine, ctx.textMeasurer().measureWidth(line, FontRole.UI_REGULAR, fontSize));
        }
        float boxW = Math.min(viewportWidth - 16f, (float) Math.ceil(widestLine) + padX * 2f + 1f);
        float boxH = Math.min(maxBoxH, (float) Math.ceil(totalTextH) + padY * 2f);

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
        if (y < 8f) {
            y = 8f;
        }

        Rect box = new Rect(Math.round(x), Math.round(y), (float) Math.ceil(boxW), (float) Math.ceil(boxH));
        canvas.nextStratum();
        boolean animated = reveal < 0.999f;
        if (animated) {
            canvas.pushTransform(0f, (1f - reveal) * 4f, reveal);
        }
        int textColor;
        if (theme.isHighContrast()) {
            canvas.surface(box, 0f, theme.surface(), theme.surface(), 1.5f, theme.focus(), BevelStyle.FLAT, 0, 0, 0);
            textColor = theme.ink();
        } else {
            // Sharp 90-degree architectural smoked-glass tooltip resolved strictly from UiTheme tokens.
            var sem = theme.semantics();
            float radius = theme.cornerRadius();
            canvas.shadow(box, radius, 10f, 0f, 0f, 2f, ColorUtil.withAlpha(theme.shadow(), 0.65f), false, false);
            canvas.surface(box, radius, sem.tooltipTop(), sem.tooltipBottom(), 0.85f, sem.tooltipBorder(), BevelStyle.FLAT, 0, 0, 0);
            textColor = sem.tooltipInk();
        }

        float textY = (totalTextH + padY * 2f > box.height())
            ? (box.y() + padY)
            : (box.y() + (box.height() - totalTextH) * 0.5f);
        float textMaxW = Math.max(0f, box.width() - padX * 2f);
        canvas.pushClip(new Rect(box.x() + padX, box.y() + padY, textMaxW, Math.max(0f, box.height() - padY * 2f)));
        for (int i = 0; i < lines.size(); i++) {
            canvas.text(
                lines.get(i),
                box.x() + padX,
                textY + i * (textHeight + lineGap),
                textMaxW,
                FontRole.UI_REGULAR,
                fontSize,
                textColor,
                DrawCommand.TextAlign.LEFT,
                true
            );
        }
        canvas.popClip();
        if (animated) {
            canvas.popTransform();
        }
    }

    private static List<String> wrapTooltipLines(
        String rawText,
        TextMeasurer measurer,
        FontRole role,
        float fontSize,
        float maxLineWidth
    ) {
        List<String> result = new ArrayList<>();
        if (rawText == null || rawText.isBlank()) {
            return result;
        }
        String normalized = rawText.replace("\r\n", "\n").replace('\r', '\n');
        String[] paragraphs = normalized.split("\n", -1);
        for (String paragraph : paragraphs) {
            String para = paragraph.strip();
            if (para.isEmpty()) {
                continue;
            }
            if (measurer.measureWidth(para, role, fontSize) <= maxLineWidth) {
                result.add(para);
                continue;
            }
            int len = para.length();
            int lineStart = 0;
            while (lineStart < len) {
                while (lineStart < len && Character.isWhitespace(para.charAt(lineStart))) {
                    lineStart++;
                }
                if (lineStart >= len) {
                    break;
                }
                int i = lineStart;
                int lastBreak = -1;
                while (i < len) {
                    int cp = para.codePointAt(i);
                    int next = i + Character.charCount(cp);
                    float width = measurer.measureWidth(para.substring(lineStart, next), role, fontSize);
                    if (width > maxLineWidth && i > lineStart) {
                        int split = lastBreak > lineStart ? lastBreak : i;
                        String piece = para.substring(lineStart, split).stripTrailing();
                        if (!piece.isEmpty()) {
                            result.add(piece);
                        }
                        lineStart = split;
                        lastBreak = -1;
                        break;
                    }
                    if (Character.isWhitespace(cp)) {
                        lastBreak = next;
                    } else if (isAfterCharBreakable(cp)
                        && (next >= len || !isClosingPunctuation(para.codePointAt(next)))
                    ) {
                        lastBreak = next;
                    }
                    i = next;
                    if (i >= len) {
                        String tail = para.substring(lineStart, len).stripTrailing();
                        if (!tail.isEmpty()) {
                            result.add(tail);
                        }
                        lineStart = len;
                    }
                }
            }
        }
        return result;
    }

    private static boolean isAfterCharBreakable(int cp) {
        if (cp == '-' || cp == '/' || cp == '·' || cp == '—') {
            return true;
        }
        // CJK Unified Ideographs, punctuation, Kana, Hangul, fullwidth forms.
        return (cp >= 0x2E80 && cp <= 0x9FFF)
            || (cp >= 0xAC00 && cp <= 0xD7AF)
            || (cp >= 0xF900 && cp <= 0xFAFF)
            || (cp >= 0xFE30 && cp <= 0xFE6F)
            || (cp >= 0xFF00 && cp <= 0xFFEF)
            || (cp >= 0x20000 && cp <= 0x2FA1F);
    }

    private static boolean isClosingPunctuation(int cp) {
        return cp == '.' || cp == ',' || cp == ';' || cp == ':' || cp == '!' || cp == '?'
            || cp == ')' || cp == ']' || cp == '}'
            || cp == '，' || cp == '。' || cp == '、' || cp == '；' || cp == '：'
            || cp == '！' || cp == '？' || cp == '）' || cp == '》' || cp == '】' || cp == '”' || cp == '’';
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
            pressedNode.onPointerDrag(x, y, pressedButton >= 0 ? pressedButton : 0);
        }
    }

    private @Nullable UiNode<?> hitTestActive(float x, float y) {
        List<OverlayEntry> activeOverlays = overlays.entries();
        if (!activeOverlays.isEmpty()) {
            for (int i = activeOverlays.size() - 1; i >= 0; i--) {
                OverlayEntry entry = activeOverlays.get(i);
                UiNode<?> hit = entry.content().hitTest(x, y);
                if (hit != null) {
                    return hit;
                }
                if (entry.content().containsTransformedPoint(x, y)) {
                    return null;
                }
                if (entry.modal()) {
                    return null;
                }
            }
        }
        return rootNode != null ? rootNode.hitTest(x, y) : null;
    }

    private void updateHover(float x, float y) {
        setHoveredNode(hitTestActive(x, y));
    }

    private void setHoveredNode(@Nullable UiNode<?> hit) {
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
        visualDirty = true;
        syncCursorState(hoveredNode != null ? hoveredNode.preferredCursor() : CursorShape.DEFAULT);
    }

    private void recordClickDown(UiNode<?> target, float x, float y, int button) {
        long now = clockNanos.getAsLong();
        boolean withinWindow = (now - lastClickNanos) <= MULTI_CLICK_WINDOW_NANOS;
        float dx = x - lastClickX;
        float dy = y - lastClickY;
        boolean withinDistance = !Float.isNaN(lastClickX) && (dx * dx + dy * dy) <= MULTI_CLICK_MAX_DISTANCE_SQ;
        if (button == lastClickButton && Objects.equals(target, lastClickTarget) && withinWindow && withinDistance) {
            clickCount = Math.min(3, clickCount + 1);
        } else {
            clickCount = 1;
        }
        lastClickNanos = now;
        lastClickX = x;
        lastClickY = y;
        lastClickButton = button;
        lastClickTarget = target;
    }

    public boolean pointerDown(float x, float y, int button) {
        inputMode = InputMode.POINTER;
        lastPointerX = x;
        lastPointerY = y;
        if (pressedNode != null && button != pressedButton) {
            return true;
        }

        OverlayEntry top = overlays.top();
        if (top != null) {
            UiNode<?> hit = top.content().hitTest(x, y);
            boolean insideTop = hit != null || top.content().containsTransformedPoint(x, y);
            if (insideTop) {
                setHoveredNode(hit);
                if (hit != null) {
                    recordClickDown(hit, x, y, button);
                    if (hit.isFocusable()) {
                        focus(hit);
                    } else {
                        focus(null);
                    }
                    if (hit.onPointerDown(x, y, button)) {
                        pressedNode = hit;
                        pressedButton = button;
                        pressedNode.setPressed(true);
                        if (focusedNode != null && focusedNode.acceptsTextInput()) {
                            syncTextInputState();
                        }
                    }
                } else {
                    focus(null);
                }
                return true;
            }
            if (top.lightDismiss()) {
                overlays.dismissTop();
                updateHover(x, y);
                return true;
            }
            if (top.modal()) {
                return true;
            }
        }

        updateHover(x, y);
        if (hoveredNode != null) {
            recordClickDown(hoveredNode, x, y, button);
            if (hoveredNode.isFocusable()) {
                focus(hoveredNode);
            } else {
                focus(null);
            }
            if (hoveredNode.onPointerDown(x, y, button)) {
                pressedNode = hoveredNode;
                pressedButton = button;
                pressedNode.setPressed(true);
                if (focusedNode != null && focusedNode.acceptsTextInput()) {
                    syncTextInputState();
                }
                return true;
            }
            if (button == 1) {
                UiNode<?> ancestor = hoveredNode.parent();
                while (ancestor != null) {
                    if (ancestor.onPointerDown(x, y, button)) {
                        return true;
                    }
                    ancestor = ancestor.parent();
                }
            }
        } else if (focusedNode != null) {
            focus(null);
        }
        return false;
    }

    public boolean pointerUp(float x, float y, int button) {
        lastPointerX = x;
        lastPointerY = y;
        updateHover(x, y);
        if (pressedNode != null) {
            if (button != pressedButton) {
                return false;
            }
            UiNode<?> target = pressedNode;
            pressedNode = null;
            pressedButton = -1;
            target.setPressed(false);
            boolean inside = target.containsTransformedPoint(x, y);
            boolean handled = target.onPointerUp(x, y, button, inside);
            if (inside && target.onPointerClick(x, y, button, clickCount)) {
                handled = true;
            }
            if (handled && focusedNode != null && focusedNode.acceptsTextInput()) {
                syncTextInputState();
            }
            return handled;
        }
        return false;
    }

    public boolean mouseScrolled(float x, float y, double deltaX, double deltaY) {
        List<OverlayEntry> activeOverlays = overlays.entries();
        if (!activeOverlays.isEmpty()) {
            for (int i = activeOverlays.size() - 1; i >= 0; i--) {
                OverlayEntry entry = activeOverlays.get(i);
                UiNode<?> hit = entry.content().hitTest(x, y);
                if (hit == null) {
                    hit = findDeepestContaining(entry.content(), x, y);
                }
                boolean insideEntry = hit != null || entry.content().containsTransformedPoint(x, y);
                while (hit != null) {
                    if (hit.onScroll(x, y, deltaX, deltaY)) {
                        entry.layoutEngine().refreshOffsets(entry.content(), entry.placedX(), entry.placedY());
                        updateHover(x, y);
                        return true;
                    }
                    hit = hit.parent();
                }
                if (insideEntry) {
                    return true;
                }
                if (entry.modal()) {
                    return false;
                }
            }
        }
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
        if (keyCode == KeyCode.F9 && !KeyCode.hasShift(modifiers)) {
            inspector.toggle();
            return true;
        }
        if (keyCode == KeyCode.ESCAPE) {
            if (focusedNode != null && focusedNode.onKeyDown(keyCode, modifiers)) {
                syncTextInputState();
                return true;
            }
            OverlayEntry top = overlays.top();
            if (top != null) {
                if (top.lightDismiss()) {
                    overlays.dismissTop();
                    return true;
                }
                if (top.modal()) {
                    return true;
                }
            }
            return shortcuts.dispatch(keyCode, modifiers);
        }
        if (keyCode == KeyCode.TAB) {
            inputMode = InputMode.KEYBOARD;
            if (focusedNode != null && focusedNode.isComposingText()) {
                focusedNode.onKeyDown(keyCode, modifiers);
                syncTextInputState();
                return true;
            }
            boolean backwards = KeyCode.hasShift(modifiers);
            moveFocus(backwards ? -1 : 1);
            return true;
        }
        if (keyCode == KeyCode.UP || keyCode == KeyCode.LEFT || keyCode == KeyCode.DOWN || keyCode == KeyCode.RIGHT) {
            inputMode = InputMode.KEYBOARD;
            if (focusedNode != null && focusedNode.onKeyDown(keyCode, modifiers)) {
                syncTextInputState();
                return true;
            }
            if (focusedNode != null && (focusedNode.isComposingText() || focusedNode.acceptsTextInput())) {
                return true;
            }
            moveFocus((keyCode == KeyCode.UP || keyCode == KeyCode.LEFT) ? -1 : 1);
            return true;
        }
        if (focusedNode != null && focusedNode.onKeyDown(keyCode, modifiers)) {
            inputMode = InputMode.KEYBOARD;
            syncTextInputState();
            return true;
        }
        if (focusedNode != null && focusedNode.isComposingText()) {
            return false;
        }
        if (shortcuts.dispatch(keyCode, modifiers)) {
            inputMode = InputMode.KEYBOARD;
            return true;
        }
        return false;
    }

    public boolean keyUp(int keyCode, int modifiers) {
        return focusedNode != null && focusedNode.onKeyUp(keyCode, modifiers);
    }

    public boolean charTyped(int codePoint) {
        boolean handled = focusedNode != null && focusedNode.isVisible() && focusedNode.onCharTyped(codePoint);
        if (handled) {
            syncTextInputState();
        }
        return handled;
    }

    public boolean preeditUpdated(@Nullable PreeditState preedit) {
        PreeditState state = preedit != null ? preedit : PreeditState.EMPTY;
        boolean handled = focusedNode != null && focusedNode.isVisible() && focusedNode.onPreeditUpdated(state);
        if (handled) {
            syncTextInputState();
        }
        return handled;
    }

    private @Nullable UiNode<?> activeFocusScope() {
        OverlayEntry topModal = overlays.topModal();
        if (topModal != null) {
            return topModal.content();
        }
        return rootNode;
    }

    private void moveFocus(int delta) {
        UiNode<?> scope = activeFocusScope();
        if (scope == null) {
            focus(null);
            return;
        }
        List<UiNode<?>> focusables = new ArrayList<>();
        collectFocusables(scope, focusables);
        if (focusables.isEmpty()) {
            focus(null);
            return;
        }
        int index = focusedNode != null ? focusables.indexOf(focusedNode) : -1;
        int next = index < 0
            ? (delta >= 0 ? 0 : focusables.size() - 1)
            : Math.floorMod(index + delta, focusables.size());
        UiNode<?> target = focusables.get(next);
        focus(target);
        scrollAncestorsIntoView(target);
    }

    private void scrollAncestorsIntoView(UiNode<?> target) {
        boolean scrolled = false;
        UiNode<?> cur = target.parent();
        while (cur != null) {
            if (cur.ensureChildVisible(target.bounds())) {
                scrolled = true;
            }
            cur = cur.parent();
        }
        if (scrolled) {
            refreshLayoutOffsets();
        }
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
        List<OverlayEntry> activeOverlays = overlays.entries();
        for (int i = activeOverlays.size() - 1; i >= 0; i--) {
            UiNode<?> found = activeOverlays.get(i).content().findById(id);
            if (found != null) {
                return found;
            }
        }
        return rootNode != null ? rootNode.findById(id) : null;
    }
}
