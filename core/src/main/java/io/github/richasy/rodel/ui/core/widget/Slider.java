package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.function.DoubleConsumer;

/**
 * Horizontal value slider with pointer drag and keyboard stepping.
 */
public final class Slider extends UiNode<Slider> {
    private double value;
    private double step = 0.05;
    private boolean enabled = true;
    private @Nullable DoubleConsumer onChange;

    public Slider(double initialValue) {
        this.value = clamp(initialValue);
        minWidth(120f);
        height(28f);
    }

    public double value() {
        return value;
    }

    public Slider value(double value) {
        this.value = clamp(value);
        return this;
    }

    public Slider step(double step) {
        this.step = Math.max(0.001, step);
        return this;
    }

    public Slider enabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    public Slider onChange(@Nullable DoubleConsumer onChange) {
        this.onChange = onChange;
        return this;
    }

    private void updateFromPointer(float x) {
        if (!enabled || bounds().width() <= 16f) {
            return;
        }
        double next = clamp((x - bounds().x() - 8.0) / (bounds().width() - 16.0));
        if (Math.abs(next - value) > 1e-4) {
            value = next;
            if (onChange != null) {
                onChange.accept(value);
            }
        }
    }

    private static double clamp(double v) {
        return Math.max(0.0, Math.min(1.0, v));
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
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float w = known.hasWidth() ? known.width() : 160f;
        float h = known.hasHeight() ? known.height() : 28f;
        return new Size2f(w, h);
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        if (!enabled || button != 0) {
            return false;
        }
        updateFromPointer(x);
        return true;
    }

    @Override
    public boolean onPointerDrag(float x, float y, int button) {
        if (!enabled) {
            return false;
        }
        updateFromPointer(x);
        return true;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (!enabled) {
            return false;
        }
        if (keyCode == KeyCode.LEFT) {
            double next = clamp(value - step);
            if (next != value) {
                value = next;
                if (onChange != null) onChange.accept(value);
            }
            return true;
        }
        if (keyCode == KeyCode.RIGHT) {
            double next = clamp(value + step);
            if (next != value) {
                value = next;
                if (onChange != null) onChange.accept(value);
            }
            return true;
        }
        return false;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        float trackH = 6f;
        float trackY = bounds().y() + (bounds().height() - trackH) * 0.5f;
        float trackX = bounds().x() + 6f;
        float trackW = Math.max(0f, bounds().width() - 12f);

        Rect trackRect = new Rect(trackX, trackY, trackW, trackH);
        canvas.surface(trackRect, theme.cornerRadius(), theme.surface(), theme.surface(), 1f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);

        float fillW = (float) (trackW * value);
        if (fillW > 0.5f) {
            int accent = enabled ? theme.primary() : theme.muted();
            canvas.surface(new Rect(trackX, trackY, fillW, trackH), theme.cornerRadius(), accent, accent, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }

        float thumbW = 14f;
        float thumbH = 20f;
        float thumbX = trackX + fillW - thumbW * 0.5f;
        float thumbY = bounds().y() + (bounds().height() - thumbH) * 0.5f;
        Rect thumbRect = new Rect(thumbX, thumbY, thumbW, thumbH);
        int thumbFace = !enabled ? theme.surfaceDisabled()
            : (isPressed() ? theme.surfacePressed() : (isHovered() ? theme.surfaceHover() : theme.surfaceTopSheen()));
        canvas.surface(
            thumbRect,
            theme.cornerRadius(),
            thumbFace,
            thumbFace,
            1f,
            theme.buttonEdge(),
            theme.isHighContrast() ? BevelStyle.FLAT : BevelStyle.RAISED,
            theme.bevelHighlight(),
            theme.bevelShadow(),
            0
        );

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), theme.focus(), 2f, 2f);
        }
    }
}
