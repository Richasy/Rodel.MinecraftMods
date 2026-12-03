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
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * Horizontal architectural value slider supporting configurable numeric ranges, pointer drag,
 * double-click/right-click default reset, keyboard &amp; Shift fine stepping, and optional
 * tabular right-side value readout pill.
 */
public final class Slider extends UiNode<Slider> {
    private static final float READOUT_GAP = 10f;
    private static final float READOUT_MIN_W = 64f;
    private static final float READOUT_HEIGHT = 24f;

    private double min = 0.0;
    private double max = 1.0;
    private double initialUnclampedValue;
    private boolean rangeConfigured;
    private double value;
    private double step = 0.05;
    private boolean snapToStep;
    private @Nullable Double defaultValue;
    private @Nullable DoubleFunction<String> valueFormatter;
    private @Nullable String tooltip;
    private boolean enabled = true;
    private @Nullable DoubleConsumer onChange;
    private boolean dragging;
    private float cachedReadoutWidth = READOUT_MIN_W;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
    private final SpringMotion dragAnim = new SpringMotion(0f, SpringSpec.STIFF);

    public Slider(double initialValue) {
        this.initialUnclampedValue = initialValue;
        this.value = clamp(initialValue);
        minWidth(120f);
        height(28f);
    }

    public Slider(double initialValue, double min, double max) {
        this(initialValue);
        range(min, max);
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public Slider range(double min, double max) {
        if (max > min) {
            this.min = min;
            this.max = max;
            if (!rangeConfigured) {
                rangeConfigured = true;
                this.value = clamp(initialUnclampedValue);
            } else {
                this.value = clamp(this.value);
            }
            if (this.defaultValue != null) {
                this.defaultValue = clamp(this.defaultValue);
            }
        }
        return this;
    }

    public double value() {
        return value;
    }

    public Slider value(double value) {
        if (!rangeConfigured) {
            this.initialUnclampedValue = value;
        }
        this.value = clamp(value);
        return this;
    }

    public Slider step(double step) {
        this.step = Math.max(1e-4, step);
        return this;
    }

    public Slider snapToStep(boolean snapToStep) {
        this.snapToStep = snapToStep;
        return this;
    }

    public @Nullable Double defaultValue() {
        return defaultValue;
    }

    public Slider defaultValue(double defaultValue) {
        this.defaultValue = clamp(defaultValue);
        return this;
    }

    public Slider valueFormatter(@Nullable DoubleFunction<String> formatter) {
        this.valueFormatter = formatter;
        markLayoutDirty();
        return this;
    }

    public Slider tooltip(@Nullable String tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    public Slider enabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            dragging = false;
        }
        return this;
    }

    public Slider onChange(@Nullable DoubleConsumer onChange) {
        this.onChange = onChange;
        return this;
    }

    private double normalized() {
        double span = max - min;
        return span <= 1e-9 ? 0.0 : clamp01((value - min) / span);
    }

    private double clamp(double v) {
        return Math.max(min, Math.min(max, v));
    }

    private double quantize(double raw) {
        return clamp(min + Math.round((raw - min) / step) * step);
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    private float trackLeft() {
        return bounds().x() + 7f;
    }

    private float trackWidth() {
        float reserve = hasReadout() ? (cachedReadoutWidth + READOUT_GAP) : 0f;
        return Math.max(0f, bounds().width() - 14f - reserve);
    }

    private boolean hasReadout() {
        return valueFormatter != null && bounds().width() > cachedReadoutWidth + READOUT_GAP + 48f;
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

    private void setAndNotify(double next) {
        double clamped = clamp(next);
        if (Math.abs(clamped - value) > 1e-6) {
            value = clamped;
            if (onChange != null) {
                onChange.accept(value);
            }
        }
    }

    private void resetToDefault() {
        if (enabled && defaultValue != null) {
            setAndNotify(defaultValue);
        }
    }

    private void updateFromPointer(float screenX) {
        float trackW = trackWidth();
        if (!enabled || trackW <= 2f) {
            return;
        }
        float lx = screenX - totalVisualOffsetX();
        double ratio = clamp01((lx - trackLeft()) / trackW);
        double raw = min + ratio * (max - min);
        if (snapToStep) {
            raw = quantize(raw);
        }
        setAndNotify(raw);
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
        if (valueFormatter != null) {
            String sampleMin = valueFormatter.apply(min);
            String sampleMax = valueFormatter.apply(max);
            String sampleCur = valueFormatter.apply(value);
            float wMin = measurer.measureWidth(sampleMin != null ? sampleMin : "", FontRole.UI_SEMIBOLD, 12f);
            float wMax = measurer.measureWidth(sampleMax != null ? sampleMax : "", FontRole.UI_SEMIBOLD, 12f);
            float wCur = measurer.measureWidth(sampleCur != null ? sampleCur : "", FontRole.UI_SEMIBOLD, 12f);
            cachedReadoutWidth = Math.max(READOUT_MIN_W, Math.max(wCur, Math.max(wMin, wMax)) + 16f);
        }
        float defaultW = valueFormatter != null ? (160f + READOUT_GAP + cachedReadoutWidth) : 160f;
        float w = known.hasWidth() ? known.width() : defaultW;
        float h = known.hasHeight() ? known.height() : 28f;
        return new Size2f(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
        dragAnim.setTarget(enabled && (dragging || isPressed()) ? 1f : 0f);
        hoverAnim.advance(deltaSeconds, instant);
        dragAnim.advance(deltaSeconds, instant);
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        if (!enabled) {
            return false;
        }
        if (button == 1 && defaultValue != null) {
            resetToDefault();
            return true;
        }
        if (button != 0) {
            return false;
        }
        UiRoot r = root();
        if (r != null && r.clickCount() == 2 && defaultValue != null) {
            dragging = false;
            resetToDefault();
            return true;
        }
        dragging = true;
        updateFromPointer(x);
        return true;
    }

    @Override
    public boolean onPointerDrag(float x, float y, int button) {
        if (!enabled || !dragging) {
            return false;
        }
        updateFromPointer(x);
        return true;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        dragging = false;
        return enabled && (button == 0 || (button == 1 && defaultValue != null));
    }

    @Override
    public boolean onPointerClick(float x, float y, int button, int clickCount) {
        if (enabled && button == 0 && clickCount == 2 && defaultValue != null) {
            resetToDefault();
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (!enabled) {
            return false;
        }
        double delta = (!snapToStep && KeyCode.hasShift(modifiers)) ? (step * 0.2) : step;
        if (keyCode == KeyCode.LEFT) {
            setAndNotify(snapToStep ? quantize(value - delta) : (value - delta));
            return true;
        }
        if (keyCode == KeyCode.RIGHT) {
            setAndNotify(snapToStep ? quantize(value + delta) : (value + delta));
            return true;
        }
        if (keyCode == KeyCode.HOME) {
            setAndNotify(min);
            return true;
        }
        if (keyCode == KeyCode.END) {
            setAndNotify(max);
            return true;
        }
        return false;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        SemanticPalette sem = theme.semantics();
        float hT = hoverAnim.value();
        float dT = dragAnim.value();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

        float trackH = 6f;
        float trackY = bounds().y() + (bounds().height() - trackH) * 0.5f;
        float trackX = trackLeft();
        float trackW = trackWidth();

        Rect trackRect = new Rect(trackX, trackY, trackW, trackH);
        int trackBg = theme.isHighContrast() ? theme.surface() : sem.inputSurface();
        int trackBorder = theme.isHighContrast() ? theme.edge() : sem.inputBorder();
        canvas.surface(trackRect, radius, trackBg, trackBg, 1f, trackBorder, BevelStyle.FLAT, 0, 0, 0);

        float fillW = (float) (trackW * normalized());
        if (fillW > 0.5f) {
            int accent = !enabled ? theme.muted() : ColorUtil.lerp(theme.primary(), theme.primaryHover(), Math.max(hT * 0.5f, dT));
            canvas.surface(new Rect(trackX, trackY, fillW, trackH), radius, accent, accent, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        float thumbExpand = theme.isHighContrast() ? 0f : (hT * 1f + dT * 1.5f);
        float thumbW = 14f + thumbExpand;
        float thumbH = 20f + thumbExpand;
        float thumbX = trackX + fillW - thumbW * 0.5f;
        float thumbY = bounds().y() + (bounds().height() - thumbH) * 0.5f;
        Rect thumbRect = new Rect(thumbX, thumbY, thumbW, thumbH);
        int thumbFace;
        int thumbBorder;
        if (theme.isHighContrast()) {
            thumbFace = isHovered() || dragging ? theme.selectionSurface() : theme.surface();
            thumbBorder = isHovered() || dragging ? theme.focus() : theme.edge();
        } else if (!enabled) {
            thumbFace = theme.surfaceDisabled();
            thumbBorder = theme.buttonEdge();
        } else {
            int hoverFace = ColorUtil.lerp(theme.surfaceTopSheen(), theme.surfaceHover(), hT);
            thumbFace = ColorUtil.lerp(hoverFace, theme.surfacePressed(), dT);
            thumbBorder = ColorUtil.lerp(theme.buttonEdge(), theme.primaryBorder(), dT);
        }
        canvas.surface(
            thumbRect,
            radius,
            thumbFace,
            thumbFace,
            1f,
            thumbBorder,
            theme.isHighContrast() ? BevelStyle.FLAT : (dT > 0.4f ? BevelStyle.INSET : BevelStyle.RAISED),
            theme.bevelHighlight(),
            theme.bevelShadow(),
            0
        );

        if (hasReadout() && valueFormatter != null) {
            String formatted = valueFormatter.apply(value);
            if (formatted == null) {
                formatted = "";
            }
            float pillX = bounds().right() - cachedReadoutWidth;
            float pillY = bounds().y() + (bounds().height() - READOUT_HEIGHT) * 0.5f;
            Rect pill = new Rect(pillX, pillY, cachedReadoutWidth, READOUT_HEIGHT);
            canvas.surface(
                pill,
                radius,
                sem.inputSurface(),
                sem.inputSurface(),
                1f,
                theme.isHighContrast() ? theme.edge() : sem.inputBorder(),
                BevelStyle.FLAT,
                0,
                0,
                0
            );
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, 12f);
            canvas.text(
                formatted,
                pill.x() + 4f,
                pill.y() + (pill.height() - lineH) * 0.5f,
                Math.max(0f, pill.width() - 8f),
                FontRole.UI_SEMIBOLD,
                12f,
                enabled ? theme.ink() : theme.quiet(),
                DrawCommand.TextAlign.CENTER,
                true
            );
        }

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), theme.focus(), 2f, 2f);
        }

        if ((isHovered() || (isFocused() && ctx.focusVisible())) && tooltip != null && !tooltip.isBlank()) {
            ctx.requestTooltip(new TooltipRequest(tooltip, bounds()));
        }
    }
}
