package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Architectural 90-degree linear progress bar supporting determinate progress ({@code 0..1}),
 * indeterminate animated sweep (snapping statically in High Contrast / reduced motion),
 * and an optional right-side percentage readout.
 */
public final class ProgressBar extends UiNode<ProgressBar> {
    private static final float READOUT_WIDTH = 42f;
    private static final float READOUT_GAP = 10f;

    private double progress;
    private boolean indeterminate;
    private boolean showPercentage;
    private float barHeight = 6f;
    private float sweepPhase;

    public ProgressBar(double initialProgress) {
        this.progress = clamp(initialProgress);
        minWidth(120f);
    }

    public double progress() {
        return progress;
    }

    public ProgressBar progress(double progress) {
        this.progress = clamp(progress);
        this.indeterminate = false;
        return this;
    }

    public boolean isIndeterminate() {
        return indeterminate;
    }

    public ProgressBar indeterminate(boolean indeterminate) {
        this.indeterminate = indeterminate;
        return this;
    }

    public ProgressBar showPercentage(boolean showPercentage) {
        if (this.showPercentage != showPercentage) {
            this.showPercentage = showPercentage;
            markLayoutDirty();
        }
        return this;
    }

    public ProgressBar barHeight(float barHeight) {
        this.barHeight = Math.max(3f, barHeight);
        markLayoutDirty();
        return this;
    }

    private static double clamp(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float w = known.hasWidth() ? known.width() : 200f;
        float minH = showPercentage ? Math.max(barHeight, measurer.lineHeight(FontRole.UI_SEMIBOLD, 12f)) : Math.max(barHeight + 4f, 12f);
        float h = known.hasHeight() ? known.height() : minH;
        return new Size2f(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        if (indeterminate) {
            float prev = sweepPhase;
            if (instant) {
                sweepPhase = 0.5f;
            } else {
                sweepPhase = (sweepPhase + Math.max(0f, deltaSeconds) * 0.78f) % 1f;
            }
            if (sweepPhase != prev) {
                markVisualDirty();
            }
        }
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        boolean drawLabel = showPercentage && !indeterminate && bounds().width() > READOUT_WIDTH + READOUT_GAP + 24f;
        float trackW = drawLabel ? Math.max(0f, bounds().width() - READOUT_WIDTH - READOUT_GAP) : bounds().width();
        float trackY = bounds().y() + (bounds().height() - barHeight) * 0.5f;
        Rect trackRect = new Rect(bounds().x(), trackY, trackW, barHeight);

        canvas.surface(
            trackRect,
            radius,
            theme.semantics().inputSurface(),
            theme.semantics().inputSurface(),
            1f,
            theme.isHighContrast() ? theme.edge() : theme.semantics().inputBorder(),
            BevelStyle.FLAT,
            0,
            0,
            0
        );

        int fillColor = theme.primary();
        if (indeterminate) {
            float segW = Math.max(24f, trackW * 0.28f);
            float travel = trackW + segW;
            float rawX = bounds().x() - segW + sweepPhase * travel;
            float clippedX = Math.max(bounds().x(), rawX);
            float clippedRight = Math.min(bounds().x() + trackW, rawX + segW);
            float drawW = clippedRight - clippedX;
            if (drawW > 0.5f) {
                canvas.surface(new Rect(clippedX, trackY, drawW, barHeight), radius, fillColor, fillColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        } else {
            float fillW = (float) (trackW * progress);
            if (fillW > 0.5f) {
                canvas.surface(new Rect(bounds().x(), trackY, fillW, barHeight), radius, fillColor, fillColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }

        if (drawLabel) {
            String pct = Math.round(progress * 100.0) + "%";
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, 12f);
            canvas.text(
                pct,
                bounds().x() + trackW + READOUT_GAP,
                bounds().y() + (bounds().height() - lineH) * 0.5f,
                READOUT_WIDTH,
                FontRole.UI_SEMIBOLD,
                12f,
                theme.muted(),
                DrawCommand.TextAlign.RIGHT,
                false
            );
        }
    }
}
