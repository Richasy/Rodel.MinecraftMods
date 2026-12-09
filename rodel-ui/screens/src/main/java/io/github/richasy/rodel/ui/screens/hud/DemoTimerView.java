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
 * Retained top-right demo countdown timer rendered as a compact translucent architectural glass
 * pill with a recessed clock-icon well, leading semantic accent strip (primary normally, warning
 * when expired), and crisp countdown typography.
 */
public final class DemoTimerView {
    private static final float RIGHT_OFFSET = 20f;
    private static final float TOP_OFFSET = 18f;

    /**
     * Immutable presentation snapshot for the demo countdown timer HUD.
     */
    public record State(boolean visible, String label, boolean expired) {
        public static final State EMPTY = new State(false, "", false);

        public State {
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
    private final DemoTimerPillNode pillNode;
    private State currentState = State.EMPTY;

    public DemoTimerView() {
        this.root = Ui.box().id("hud-demo-timer-root").fillSize();
        this.pillNode = new DemoTimerPillNode()
            .id("hud-demo-timer-pill")
            .absolute()
            .right(RIGHT_OFFSET)
            .top(TOP_OFFSET)
            .visible(false);
        this.root.children(pillNode);
    }

    /**
     * Returns the retained root container node of this Demo timer HUD.
     */
    public Box root() {
        return root;
    }

    /**
     * Returns the most recently applied Demo timer state.
     */
    public State state() {
        return currentState;
    }

    /**
     * Updates the Demo timer indicator. Returns {@code true} when visibility or countdown text
     * changes; identical snapshots or expired-only visual tone flips avoid Taffy layout churn.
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

    private static final class DemoTimerPillNode extends UiNode<DemoTimerPillNode> {
        static final float HEIGHT = 34f;
        private static final float LEFT_PAD = 11f;
        private static final float ICON_SIZE = 19f;
        private static final float GAP = 8f;
        private static final float RIGHT_PAD = 12f;
        private static final float MAX_WIDTH = 360f;
        private static final float FONT_SIZE = 12.5f;

        private State state = State.EMPTY;

        DemoTimerPillNode() {
            height(HEIGHT).shrink(0f);
        }

        void updateState(State nextState, boolean relayoutForLabel) {
            boolean changed = relayoutForLabel || !this.state.equals(nextState);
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
            if (!state.visible() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            HudWidgetNodes.paintArchitecturalPlate(canvas, theme, bounds(), true);

            int accent = state.expired() ? theme.semantics().warning() : theme.primary();
            HudWidgetNodes.paintLeadingAccentBar(canvas, theme, bounds(), bounds().bottom(), accent);

            float iconX = bounds().x() + LEFT_PAD;
            float iconY = bounds().y() + (bounds().height() - ICON_SIZE) * 0.5f;
            canvas.icon(
                IconId.CLOCK,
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
                int textColor = state.expired()
                    ? HudWidgetNodes.resolveSemanticTextColor(theme, theme.semantics().warning())
                    : theme.ink();
                canvas.text(
                    state.label(),
                    textX,
                    Math.round(bounds().y() + (bounds().height() - lineH) * 0.5f),
                    textMaxW,
                    FontRole.UI_SEMIBOLD,
                    FONT_SIZE,
                    textColor,
                    DrawCommand.TextAlign.LEFT,
                    true
                );
            }
        }
    }
}
