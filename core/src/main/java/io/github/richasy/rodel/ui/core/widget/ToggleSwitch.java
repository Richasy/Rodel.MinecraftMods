package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Refined architectural square-cornered toggle switch (46x24 logical units) with optional
 * quiet On/Off state text, tooltip support, and high-contrast pressed state fidelity.
 */
public final class ToggleSwitch extends UiNode<ToggleSwitch> {
    private static final float SWITCH_W = 46f;
    private static final float SWITCH_H = 24f;
    private static final float TEXT_GAP = 10f;
    private static final float STATE_TEXT_SIZE = 12.5f;

    private boolean checked;
    private boolean enabled = true;
    private boolean showStateText;
    private String onText = "On";
    private String offText = "Off";
    private @Nullable String tooltip;
    private @Nullable Consumer<Boolean> onChange;
    private final SpringMotion thumbProgress;
    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

    public ToggleSwitch(boolean initial) {
        this.checked = initial;
        this.thumbProgress = new SpringMotion(initial ? 1f : 0f, SpringSpec.BOUNCY);
        minWidth(SWITCH_W);
        height(SWITCH_H);
    }

    public boolean isChecked() {
        return checked;
    }

    public ToggleSwitch checked(boolean checked) {
        this.checked = checked;
        thumbProgress.setTarget(checked ? 1f : 0f);
        return this;
    }

    public ToggleSwitch enabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    public ToggleSwitch showStateText(boolean showStateText) {
        if (this.showStateText != showStateText) {
            this.showStateText = showStateText;
            markLayoutDirty();
        }
        return this;
    }

    public ToggleSwitch stateLabels(String onText, String offText) {
        this.onText = onText != null ? onText : "On";
        this.offText = offText != null ? offText : "Off";
        this.showStateText = true;
        markLayoutDirty();
        return this;
    }

    public ToggleSwitch tooltip(@Nullable String tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    public ToggleSwitch onChange(@Nullable Consumer<Boolean> onChange) {
        this.onChange = onChange;
        return this;
    }

    public void toggle() {
        if (!enabled) {
            return;
        }
        checked = !checked;
        thumbProgress.setTarget(checked ? 1f : 0f);
        if (onChange != null) {
            onChange.accept(checked);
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
        float naturalW = SWITCH_W;
        if (showStateText) {
            float onW = measurer.measureWidth(onText, FontRole.UI_SEMIBOLD, STATE_TEXT_SIZE);
            float offW = measurer.measureWidth(offText, FontRole.UI_SEMIBOLD, STATE_TEXT_SIZE);
            naturalW = SWITCH_W + TEXT_GAP + Math.max(onW, offW);
        }
        float w = known.hasWidth() ? known.width() : naturalW;
        float h = known.hasHeight() ? known.height() : SWITCH_H;
        return new Size2f(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        thumbProgress.setTarget(checked ? 1f : 0f);
        hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
        boolean changed = thumbProgress.advance(deltaSeconds, instant);
        changed |= hoverAnim.advance(deltaSeconds, instant);
        if (changed) {
            markVisualDirty();
        }
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        return enabled && button == 0;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        if (enabled && button == 0 && inside) {
            toggle();
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (enabled && (keyCode == KeyCode.SPACE || keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER)) {
            toggle();
            return true;
        }
        return false;
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        float t = thumbProgress.value();
        float hT = hoverAnim.value();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
        float switchW = Math.min(SWITCH_W, bounds().width());
        boolean drawText = showStateText && bounds().width() > switchW + TEXT_GAP + 4f;
        // Anchor switch track strictly to the right edge so state text sits on its left for clean right alignment.
        float switchX = drawText ? (bounds().right() - switchW) : bounds().x();
        Rect switchRect = new Rect(switchX, bounds().y(), switchW, bounds().height());

        int track;
        int thumb;
        int border;
        if (theme.isHighContrast()) {
            track = !enabled ? theme.surfaceDisabled()
                : (checked ? theme.primary() : (isHovered() ? theme.surfaceHover() : theme.surface()));
            thumb = !enabled ? theme.muted()
                : (checked ? theme.primaryInk() : theme.ink());
            border = (isHovered() || isFocused()) ? theme.focus() : theme.edge();
        } else {
            int offBg = ColorUtil.lerp(theme.semantics().inputSurface(), theme.surfaceHover(), enabled ? hT : 0f);
            int onBg = ColorUtil.lerp(theme.primary(), theme.primaryHover(), enabled ? hT : 0f);
            if (!enabled) {
                track = ColorUtil.withAlpha(theme.surfaceDisabled(), theme.isLight() ? 0.65f : 0.55f);
                thumb = ColorUtil.withAlpha(theme.ink(), 0.35f);
            } else if (isPressed()) {
                track = checked ? theme.primaryPressed() : theme.surfacePressed();
                thumb = checked ? theme.primaryInk() : theme.ink();
            } else {
                track = ColorUtil.lerp(offBg, onBg, t);
                thumb = ColorUtil.lerp(theme.ink(), theme.primaryInk(), t);
            }

            int offBorder = ColorUtil.lerp(theme.semantics().inputBorder(), theme.edge(), enabled ? hT : 0f);
            int onBorder = ColorUtil.lerp(theme.primaryBorder(), theme.primaryHighlight(), enabled ? hT * 0.45f : 0f);
            border = !enabled ? ColorUtil.withAlpha(theme.semantics().inputBorder(), 0.45f) : ColorUtil.lerp(offBorder, onBorder, t);
        }

        canvas.surface(switchRect, radius, track, track, 1f, border, BevelStyle.FLAT, 0, 0, 0);

        float pad = 3f;
        float thumbSize = Math.max(8f, switchRect.height() - pad * 2f);
        float travel = Math.max(0f, switchRect.width() - pad * 2f - thumbSize);
        Rect thumbRect = new Rect(switchRect.x() + pad + travel * t, switchRect.y() + pad, thumbSize, thumbSize);
        canvas.surface(thumbRect, radius, thumb, thumb, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        if (drawText) {
            String stateText = checked ? onText : offText;
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, STATE_TEXT_SIZE);
            float labelW = Math.max(0f, switchRect.x() - TEXT_GAP - bounds().x());
            int textInk = !enabled
                ? (theme.isHighContrast() ? theme.quiet() : ColorUtil.withAlpha(theme.ink(), 0.36f))
                : (checked ? theme.ink() : theme.muted());
            canvas.text(
                stateText,
                bounds().x(),
                bounds().y() + (bounds().height() - lineH) * 0.5f,
                labelW,
                FontRole.UI_SEMIBOLD,
                STATE_TEXT_SIZE,
                textInk,
                DrawCommand.TextAlign.RIGHT,
                true
            );
        }

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), theme.focus(), 2f, 3f);
        }

        if ((isHovered() || (isFocused() && ctx.focusVisible())) && tooltip != null && !tooltip.isBlank()) {
            ctx.requestTooltip(new TooltipRequest(tooltip, bounds()));
        }
    }
}
