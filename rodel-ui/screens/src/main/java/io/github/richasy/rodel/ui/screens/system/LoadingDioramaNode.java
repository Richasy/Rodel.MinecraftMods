package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.system.LevelLoadingState.ChunkGridSnapshot;
import io.github.richasy.rodel.ui.screens.system.LevelLoadingState.DimensionStyle;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Pure-Java frameless stage node requesting a real-time 3D progressive world-construction
 * miniature figurine via {@link io.github.richasy.rodel.ui.core.scene.DrawCommand.Custom}.
 *
 * <p>As world terrain loads, the Fabric RenderPearl renderer assembles the sculpted 11x9x11
 * miniature brick-by-brick using live chunk progress and dimension styling (Overworld, Nether,
 * or End), matching the Singleplayer World Hub diorama aesthetic.
 */
public final class LoadingDioramaNode extends UiNode<LoadingDioramaNode> {
    public static final String EFFECT_ID = "rodel_ui:loading_diorama_3d";

    public record Payload(
        DimensionStyle style,
        float buildProgress,
        boolean indeterminate,
        float timeSeconds,
        boolean lightTheme,
        boolean highContrast,
        @Nullable ChunkGridSnapshot chunkGrid
    ) {}

    private final LevelLoadingState state;
    private final float preferredSize;
    private float elapsedSeconds;
    private float smoothedBuildProgress;
    private boolean initializedProgress;

    public LoadingDioramaNode(LevelLoadingState state, float preferredSize) {
        this.state = Objects.requireNonNull(state, "state");
        this.preferredSize = Math.max(96f, preferredSize);
        size(this.preferredSize, this.preferredSize);
        shrink(0f);
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float w = known.hasWidth() ? known.width() : preferredSize;
        float h = known.hasHeight() ? known.height() : preferredSize;
        return new Size2f(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        float dt = Math.max(0f, Math.min(deltaSeconds, 0.1f));
        if (!instant) {
            elapsedSeconds += dt;
        }
        float target = state.hasProgress().get() ? state.progress().get() : 0f;
        if (!initializedProgress || instant) {
            smoothedBuildProgress = target;
            initializedProgress = true;
        } else {
            smoothedBuildProgress += (target - smoothedBuildProgress) * Math.min(1f, dt * 8f);
        }
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect r = bounds();
        if (r.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        boolean hc = theme.isHighContrast();
        boolean indeterminate = !state.hasProgress().get();
        float buildProgress = initializedProgress
            ? smoothedBuildProgress
            : (indeterminate ? 0f : state.progress().get());

        canvas.customEffect(r, EFFECT_ID, new Payload(
            state.dimensionStyle().get(),
            Math.max(0f, Math.min(1f, buildProgress)),
            indeterminate,
            hc ? 0f : elapsedSeconds,
            theme.isLight(),
            hc,
            state.chunkGrid().get()
        ));
    }
}
