package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import org.jspecify.annotations.Nullable;

/**
 * Shared interactive button base class owning focus, enabled state, click/keyboard activation,
 * tooltips, and tactile press-spring dynamics so button skins never duplicate input behavior.
 */
public abstract class AbstractButtonNode<SELF extends AbstractButtonNode<SELF>> extends UiNode<SELF> {
    protected String label = "";
    protected boolean enabled = true;
    protected @Nullable String tooltip;
    protected @Nullable Runnable onClick;
    protected final SpringMotion pressAnim = new SpringMotion(0f, SpringSpec.STIFF);

    protected AbstractButtonNode(@Nullable String label) {
        this.label = label != null ? label : "";
    }

    public String label() {
        return label;
    }

    public SELF label(@Nullable String label) {
        String next = label != null ? label : "";
        if (!next.equals(this.label)) {
            this.label = next;
            markLayoutDirty();
        }
        return self();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public SELF enabled(boolean enabled) {
        this.enabled = enabled;
        return self();
    }

    public SELF tooltip(@Nullable String tooltip) {
        this.tooltip = tooltip;
        return self();
    }

    public SELF onClick(@Nullable Runnable onClick) {
        this.onClick = onClick;
        return self();
    }

    public void triggerClick() {
        if (enabled && onClick != null) {
            onClick.run();
        }
    }

    @Override
    public final boolean isInteractive() {
        return true;
    }

    @Override
    public final boolean isFocusable() {
        return enabled;
    }

    @Override
    public final boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        return enabled && button == 0;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        if (enabled && button == 0 && inside) {
            triggerClick();
            return true;
        }
        return false;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (enabled && (keyCode == KeyCode.ENTER || keyCode == KeyCode.KP_ENTER || keyCode == KeyCode.SPACE)) {
            triggerClick();
            return true;
        }
        return false;
    }
}
