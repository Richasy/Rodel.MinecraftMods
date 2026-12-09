package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Retained bottom-right auto-save indicator rendered as a compact translucent architectural glass
 * pill with a recessed save-icon well, leading semantic accent strip, and zero-layout fade opacity.
 */
public final class SavingIndicatorView {
    private static final float RIGHT_OFFSET = 20f;
    private static final float BOTTOM_OFFSET = 18f;

    /**
     * Immutable presentation snapshot for the world-saving HUD indicator.
     */
    public record State(boolean visible, float opacity, String label) {
        public static final State EMPTY = new State(false, 0f, "");

        public State {
            opacity = Float.isFinite(opacity) ? Math.max(0f, Math.min(1f, opacity)) : 0f;
            label = label != null ? label : "";
        }

        public boolean isStructurallyCompatible(@Nullable State other) {
            if (other == null) {
                return false;
            }
            return this.visible == other.visible && this.label.equals(other.label);
        }
    }

    private final Box root;
    private final SavingPillNode pillNode;
    private State currentState = State.EMPTY;

    public SavingIndicatorView() {
        this.root = Ui.box().id("hud-saving-root").fillSize();
        this.pillNode = new SavingPillNode()
            .id("hud-saving-pill")
            .absolute()
            .right(RIGHT_OFFSET)
            .bottom(BOTTOM_OFFSET)
            .visible(false);
        this.root.children(pillNode);
    }

    /**
     * Returns the retained root container node of this Saving indicator.
     */
    public Box root() {
        return root;
    }

    /**
     * Returns the most recently applied Saving indicator state.
     */
    public State state() {
        return currentState;
    }

    /**
     * Updates the Saving indicator. Returns {@code true} only when visibility or label changes;
     * opacity-only fade updates never trigger Taffy layout recomputation.
     */
    public boolean update(State nextState) {
        State resolved = Objects.requireNonNull(nextState, "nextState");
        boolean visibleChanged = currentState.visible() != resolved.visible();
        boolean labelChanged = !currentState.label().equals(resolved.label());
        boolean structural = visibleChanged || labelChanged;

        if (visibleChanged) {
            pillNode.visible(resolved.visible());
        }
        pillNode.updateState(resolved, labelChanged && !visibleChanged);

        this.currentState = resolved;
        return structural;
    }

    private static final class SavingPillNode extends UiNode<SavingPillNode> {
        static final float HEIGHT = 32f;
        private static final float LEFT_PAD = 11f;
        private static final float ICON_SIZE = 18f;
        private static final float GAP = 8f;
        private static final float RIGHT_PAD = 12f;
        private static final float MAX_WIDTH = 280f;
        private static final float FONT_SIZE = 12f;

        private State state = State.EMPTY;

        SavingPillNode() {
            height(HEIGHT).shrink(0f);
        }

        void updateState(State nextState, boolean relayoutForLabel) {
            boolean opacityChanged = Math.abs(this.state.opacity() - nextState.opacity()) > 0.0005f;
            boolean changed = relayoutForLabel || opacityChanged || !this.state.equals(nextState);
            this.state = nextState;
            if (relayoutForLabel) {
                markLayoutDirty();
            } else if (changed) {
                markVisualDirty();
            }
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(
            Size2f knownDimensions,
            LayoutConstraint constraint,
            TextMeasurer measurer
        ) {
            float measuredW;
            if (state.label().isBlank()) {
                measuredW = LEFT_PAD + ICON_SIZE + RIGHT_PAD;
            } else {
                float textW = (float) Math.ceil(measurer.measureWidth(state.label(), FontRole.UI_SEMIBOLD, FONT_SIZE));
                measuredW = Math.min(MAX_WIDTH, LEFT_PAD + ICON_SIZE + GAP + textW + RIGHT_PAD);
            }
            float w = knownDimensions.hasWidth() ? knownDimensions.width() : measuredW;
            float h = knownDimensions.hasHeight() ? knownDimensions.height() : HEIGHT;
            return new Size2f(w, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (!state.visible() || state.opacity() <= HudState.OPACITY_EPSILON || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            boolean pushedOpacity = state.opacity() < 0.999f;
            if (pushedOpacity) {
                canvas.pushTransform(0f, 0f, state.opacity());
            }
            try {
                HudWidgetNodes.paintArchitecturalPlate(canvas, theme, bounds(), true);

                int accent = theme.primary();
                HudWidgetNodes.paintLeadingAccentBar(canvas, theme, bounds(), bounds().bottom(), accent);

                float iconX = bounds().x() + LEFT_PAD;
                float iconY = bounds().y() + (bounds().height() - ICON_SIZE) * 0.5f;
                canvas.icon(
                    IconId.SAVE,
                    iconX,
                    iconY,
                    ICON_SIZE,
                    HudWidgetNodes.resolveSocketIconColor(theme, accent),
                    true
                );

                if (!state.label().isBlank()) {
                    float textX = iconX + ICON_SIZE + GAP;
                    float textMaxW = Math.max(0f, bounds().right() - RIGHT_PAD - textX);
                    float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, FONT_SIZE);
                    canvas.text(
                        state.label(),
                        textX,
                        Math.round(bounds().y() + (bounds().height() - lineH) * 0.5f),
                        textMaxW,
                        FontRole.UI_SEMIBOLD,
                        FONT_SIZE,
                        theme.ink(),
                        DrawCommand.TextAlign.LEFT,
                        true
                    );
                }
            } finally {
                if (pushedOpacity) {
                    canvas.popTransform();
                }
            }
        }
    }
}
