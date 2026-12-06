package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.function.BiConsumer;
import java.util.function.IntConsumer;

/**
 * Desktop keybind capture control displaying a formatted keycap label, optional conflict warning
 * state, optional reset button when modified, and live key/mouse recording state.
 */
public final class KeybindRecorder extends UiNode<KeybindRecorder> {
    private static final float RESET_BUTTON_W = 30f;
    private static final float RESET_GAP = 4f;

    private String bindingLabel;
    private @Nullable String defaultLabel;
    private String unboundLabel = "Unbound";
    private String listeningLabel = "Press any key…";
    private boolean recording;
    private boolean modified;
    private boolean conflict;
    private @Nullable String conflictTooltip;
    private boolean enabled = true;
    private boolean unbindOnEscape = true;
    private float pulsePhase;

    private @Nullable BiConsumer<Integer, Integer> onKeyCapture;
    private @Nullable IntConsumer onMouseCapture;
    private @Nullable Runnable onUnbind;
    private @Nullable Runnable onReset;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

    public KeybindRecorder(@Nullable String bindingLabel) {
        this.bindingLabel = (bindingLabel != null && !bindingLabel.isBlank()) ? bindingLabel : unboundLabel;
        minWidth(136f);
        height(32f);
    }

    public String bindingLabel() {
        return bindingLabel;
    }

    public KeybindRecorder bindingLabel(@Nullable String label) {
        this.bindingLabel = (label != null && !label.isBlank()) ? label : unboundLabel;
        if (defaultLabel != null) {
            this.modified = !this.bindingLabel.equals(defaultLabel);
        }
        return this;
    }

    public KeybindRecorder defaultLabel(@Nullable String defaultLabel) {
        this.defaultLabel = defaultLabel;
        if (defaultLabel != null) {
            this.modified = !this.bindingLabel.equals(defaultLabel);
        }
        markLayoutDirty();
        return this;
    }

    public KeybindRecorder unboundLabel(String unboundLabel) {
        if (unboundLabel != null && !unboundLabel.isBlank()) {
            this.unboundLabel = unboundLabel;
        }
        return this;
    }

    public KeybindRecorder listeningLabel(String listeningLabel) {
        if (listeningLabel != null && !listeningLabel.isBlank()) {
            this.listeningLabel = listeningLabel;
        }
        return this;
    }

    public boolean isRecording() {
        return recording;
    }

    public boolean isModified() {
        return modified;
    }

    public KeybindRecorder modified(boolean modified) {
        this.modified = modified;
        markLayoutDirty();
        return this;
    }

    public boolean hasConflict() {
        return conflict;
    }

    public KeybindRecorder conflict(boolean conflict, @Nullable String tooltip) {
        this.conflict = conflict;
        this.conflictTooltip = tooltip;
        return this;
    }

    public KeybindRecorder enabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            recording = false;
        }
        return this;
    }

    public KeybindRecorder unbindOnEscape(boolean unbindOnEscape) {
        this.unbindOnEscape = unbindOnEscape;
        return this;
    }

    public KeybindRecorder onKeyCapture(@Nullable BiConsumer<Integer, Integer> onKeyCapture) {
        this.onKeyCapture = onKeyCapture;
        return this;
    }

    public KeybindRecorder onMouseCapture(@Nullable IntConsumer onMouseCapture) {
        this.onMouseCapture = onMouseCapture;
        return this;
    }

    public KeybindRecorder onUnbind(@Nullable Runnable onUnbind) {
        this.onUnbind = onUnbind;
        return this;
    }

    public KeybindRecorder onReset(@Nullable Runnable onReset) {
        this.onReset = onReset;
        return this;
    }

    public void startRecording() {
        if (!enabled) {
            return;
        }
        recording = true;
        pulsePhase = 0f;
        UiRoot r = root();
        if (r != null) {
            r.focus(this);
        }
    }

    public void cancelRecording() {
        recording = false;
    }

    private boolean showResetButton() {
        return enabled && modified && (defaultLabel != null || onReset != null);
    }

    private Rect keycapRect() {
        if (showResetButton() && bounds().width() > RESET_BUTTON_W + RESET_GAP + 64f) {
            return new Rect(bounds().x(), bounds().y(), bounds().width() - RESET_BUTTON_W - RESET_GAP, bounds().height());
        }
        return bounds();
    }

    private Rect resetRect() {
        return new Rect(bounds().right() - RESET_BUTTON_W, bounds().y(), RESET_BUTTON_W, bounds().height());
    }

    private float totalVisualOffsetX() {
        float dx = 0f;
        UiNode<?> cur = this;
        while (cur != null) {
            dx += cur.visual().offsetX();
            cur = cur.parent();
        }
        return dx;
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

    private void triggerReset() {
        recording = false;
        if (defaultLabel != null) {
            bindingLabel = defaultLabel;
            modified = false;
        }
        if (onReset != null) {
            onReset.run();
        }
    }

    @Override
    public boolean isInteractive() {
        return true;
    }

    @Override
    public boolean isFocusable() {
        return enabled;
    }

    @Override
    public CursorShape preferredCursor() {
        return enabled ? CursorShape.POINTER : CursorShape.NOT_ALLOWED;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float w = known.hasWidth() ? known.width() : (showResetButton() ? 176f : 142f);
        float h = known.hasHeight() ? known.height() : 32f;
        return new Size2f(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        float prevPulse = pulsePhase;
        hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
        boolean changed = hoverAnim.advance(deltaSeconds, instant);
        if (recording) {
            pulsePhase = instant ? 0.5f : (pulsePhase + Math.max(0f, deltaSeconds) * 4.5f) % (float) (Math.PI * 2.0);
        } else {
            pulsePhase = 0f;
        }
        if (changed || pulsePhase != prevPulse) {
            markVisualDirty();
        }
    }

    @Override
    protected void onFocusChanged(boolean focused) {
        if (!focused) {
            recording = false;
        }
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        if (!enabled) {
            return false;
        }
        float lx = x - totalVisualOffsetX();
        float ly = y - totalVisualOffsetY();
        if (button == 0 && showResetButton() && resetRect().contains(lx, ly)) {
            triggerReset();
            return true;
        }
        if (recording) {
            recording = false;
            bindingLabel = formatMouseButton(button);
            modified = defaultLabel == null || !bindingLabel.equals(defaultLabel);
            if (onMouseCapture != null) {
                onMouseCapture.accept(button);
            }
            return true;
        }
        if (button == 0 && keycapRect().contains(lx, ly)) {
            startRecording();
            return true;
        }
        return false;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        return enabled;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (!enabled) {
            return false;
        }
        if (!recording) {
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE) {
                startRecording();
                return true;
            }
            return false;
        }

        recording = false;
        if (keyCode == KeyCode.ESCAPE) {
            if (unbindOnEscape) {
                bindingLabel = unboundLabel;
                modified = defaultLabel == null || !bindingLabel.equals(defaultLabel);
                if (onUnbind != null) {
                    onUnbind.run();
                }
            }
            return true;
        }

        bindingLabel = formatKey(keyCode, modifiers);
        modified = defaultLabel == null || !bindingLabel.equals(defaultLabel);
        if (onKeyCapture != null) {
            onKeyCapture.accept(keyCode, modifiers);
        }
        return true;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        SemanticPalette sem = theme.semantics();
        float hT = hoverAnim.value();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        Rect cap = keycapRect();

        int bg;
        int border;
        float borderW;
        int ink;
        boolean isUnbound = bindingLabel.equalsIgnoreCase(unboundLabel);

        if (theme.isHighContrast()) {
            bg = recording ? theme.selectionSurface() : (isHovered() ? theme.surfaceHover() : theme.surface());
            border = conflict ? sem.critical() : (recording || isFocused() ? theme.focus() : theme.edge());
            borderW = (recording || conflict) ? 2f : 1f;
            ink = recording ? theme.selectionInk() : (conflict ? sem.critical() : (isUnbound ? theme.quiet() : theme.ink()));
        } else if (!enabled) {
            bg = theme.surfaceDisabled();
            border = sem.inputBorder();
            borderW = 1f;
            ink = theme.quiet();
        } else if (recording) {
            float pulse = 0.55f + 0.45f * (float) Math.sin(pulsePhase);
            bg = sem.inputSurfaceFocus();
            border = ColorUtil.lerp(theme.primary(), theme.primaryHover(), pulse);
            borderW = 2f;
            ink = theme.primary();
        } else if (conflict) {
            bg = ColorUtil.withAlpha(sem.critical(), 0.14f + hT * 0.06f);
            border = sem.critical();
            borderW = 1.5f;
            ink = sem.critical();
        } else {
            bg = ColorUtil.lerp(sem.inputSurface(), sem.inputSurfaceHover(), hT);
            border = ColorUtil.lerp(sem.inputBorder(), theme.edge(), hT);
            borderW = 1f;
            ink = isUnbound ? theme.muted() : theme.ink();
        }

        canvas.surface(cap, radius, bg, bg, borderW, border, BevelStyle.FLAT, 0, 0, 0);

        String displayText = recording ? listeningLabel : bindingLabel;
        FontRole role = FontRole.UI_SEMIBOLD;
        float fontSize = 12.5f;
        float lineH = ctx.textMeasurer().lineHeight(role, fontSize);
        float cy = cap.y() + cap.height() * 0.5f;

        boolean textTruncated;
        if (conflict && !recording) {
            float warnSize = 13f;
            float maxTextW = Math.max(0f, cap.width() - 32f);
            textTruncated = ctx.textMeasurer().measureWidth(displayText, role, fontSize) > maxTextW + 0.5f;
            canvas.icon(IconId.WARNING, cap.x() + 8f, cy - warnSize * 0.5f, warnSize, sem.critical(), false);
            canvas.text(
                displayText,
                cap.x() + 24f,
                cy - lineH * 0.5f,
                maxTextW,
                role,
                fontSize,
                ink,
                DrawCommand.TextAlign.CENTER,
                true
            );
        } else {
            float maxTextW = Math.max(0f, cap.width() - 16f);
            textTruncated = ctx.textMeasurer().measureWidth(displayText, role, fontSize) > maxTextW + 0.5f;
            canvas.text(
                displayText,
                cap.x() + 8f,
                cy - lineH * 0.5f,
                maxTextW,
                role,
                fontSize,
                ink,
                DrawCommand.TextAlign.CENTER,
                true
            );
        }

        boolean overReset = false;
        if (showResetButton() && bounds().width() > RESET_BUTTON_W + RESET_GAP + 64f) {
            Rect reset = resetRect();
            overReset = isHovered()
                && ctx.hasPointer()
                && reset.contains(ctx.pointerX() - totalVisualOffsetX(), ctx.pointerY() - totalVisualOffsetY());
            int rBg = overReset ? theme.surfaceHover() : sem.inputSurface();
            int rBorder = overReset ? theme.edge() : sem.inputBorder();
            canvas.surface(reset, radius, rBg, rBg, 1f, rBorder, BevelStyle.FLAT, 0, 0, 0);
            float ic = 14f;
            canvas.icon(IconId.RESET, reset.x() + (reset.width() - ic) * 0.5f, reset.y() + (reset.height() - ic) * 0.5f, ic, overReset ? theme.ink() : theme.muted(), false);
            if (overReset) {
                Rect transformedReset = new Rect(
                    reset.x() + totalVisualOffsetX(),
                    reset.y() + totalVisualOffsetY(),
                    reset.width(),
                    reset.height()
                );
                ctx.requestTooltip(new TooltipRequest("Reset keybind", transformedReset));
            }
        }

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(cap, theme.focus(), 2f, 2f);
        }

        if (!overReset && !recording && (isHovered() || (isFocused() && ctx.focusVisible()))) {
            Rect transformedCap = new Rect(
                cap.x() + totalVisualOffsetX(),
                cap.y() + totalVisualOffsetY(),
                cap.width(),
                cap.height()
            );
            if (conflict && conflictTooltip != null && !conflictTooltip.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(conflictTooltip, transformedCap));
            } else if (textTruncated && !displayText.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(displayText, transformedCap));
            }
        }
    }

    public static String formatMouseButton(int button) {
        return switch (button) {
            case 0 -> "Mouse 1";
            case 1 -> "Mouse 2";
            case 2 -> "Mouse 3";
            default -> "Mouse " + (button + 1);
        };
    }

    public static String formatKey(int keyCode, int modifiers) {
        StringBuilder sb = new StringBuilder();
        if (KeyCode.hasControl(modifiers)) {
            sb.append("Ctrl+");
        }
        if (KeyCode.hasAlt(modifiers)) {
            sb.append("Alt+");
        }
        if (KeyCode.hasShift(modifiers)) {
            sb.append("Shift+");
        }
        if (KeyCode.hasSuper(modifiers)) {
            sb.append("Super+");
        }
        sb.append(baseKeyName(keyCode));
        return sb.toString();
    }

    private static String baseKeyName(int keyCode) {
        if (keyCode >= KeyCode.A && keyCode <= KeyCode.Z) {
            return String.valueOf((char) keyCode);
        }
        if (keyCode >= KeyCode.DIGIT_0 && keyCode <= KeyCode.DIGIT_9) {
            return String.valueOf((char) keyCode);
        }
        if (keyCode >= KeyCode.F1 && keyCode <= KeyCode.F12) {
            return "F" + (keyCode - KeyCode.F1 + 1);
        }
        return switch (keyCode) {
            case KeyCode.SPACE -> "Space";
            case KeyCode.ENTER, KeyCode.KP_ENTER -> "Enter";
            case KeyCode.TAB -> "Tab";
            case KeyCode.BACKSPACE -> "Backspace";
            case KeyCode.INSERT -> "Insert";
            case KeyCode.DELETE -> "Delete";
            case KeyCode.LEFT -> "Left";
            case KeyCode.RIGHT -> "Right";
            case KeyCode.UP -> "Up";
            case KeyCode.DOWN -> "Down";
            case KeyCode.HOME -> "Home";
            case KeyCode.END -> "End";
            case KeyCode.PAGE_UP -> "Page Up";
            case KeyCode.PAGE_DOWN -> "Page Down";
            case KeyCode.COMMA -> ",";
            case KeyCode.MINUS -> "-";
            case KeyCode.PERIOD -> ".";
            case KeyCode.SLASH -> "/";
            case KeyCode.EQUAL -> "=";
            default -> "Key " + keyCode;
        };
    }
}
