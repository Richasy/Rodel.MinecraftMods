package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * RMCL square-cornered WinUI-style toggle switch (52x28 logical units).
 */
public final class ToggleSwitch extends UiNode<ToggleSwitch> {
    private boolean checked;
    private boolean enabled = true;
    private @Nullable Consumer<Boolean> onChange;
    private final SpringMotion thumbProgress;

    public ToggleSwitch(boolean initial) {
        this.checked = initial;
        this.thumbProgress = new SpringMotion(initial ? 1f : 0f, SpringSpec.BOUNCY);
        size(52f, 28f);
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
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        return new Size2f(52f, 28f);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        thumbProgress.setTarget(checked ? 1f : 0f);
        thumbProgress.advance(deltaSeconds, instant);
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
        int offBg = isHovered() && enabled ? theme.surfaceHover() : theme.surface();
        int onBg = isHovered() && enabled ? theme.primaryHover() : theme.primary();
        int track = !enabled ? theme.surfaceDisabled()
            : (isPressed() ? theme.surfacePressed() : ColorUtil.lerp(offBg, onBg, t));
        int border = theme.isHighContrast() ? theme.edge()
            : (!enabled ? theme.muted() : ColorUtil.lerp(theme.muted(), theme.primaryBorder(), t));
        int thumb = !enabled ? theme.muted()
            : ColorUtil.lerp(theme.ink(), theme.primaryInk(), t);

        canvas.surface(bounds(), theme.cornerRadius(), track, track, 1f, border, BevelStyle.FLAT, 0, 0, 0);

        float pad = 4f;
        float thumbSize = Math.max(8f, bounds().height() - pad * 2f);
        float travel = Math.max(0f, bounds().width() - pad * 2f - thumbSize);
        Rect thumbRect = new Rect(bounds().x() + pad + travel * t, bounds().y() + pad, thumbSize, thumbSize);
        canvas.surface(thumbRect, theme.cornerRadius(), thumb, thumb, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        if (isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), theme.focus(), 2f, 3f);
        }
    }
}
