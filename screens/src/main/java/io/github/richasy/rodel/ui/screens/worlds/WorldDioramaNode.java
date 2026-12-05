package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

import java.util.Objects;

/**
 * Pure-Java layout node reserving frameless stage space for a sculpted 3D player-location world
 * miniature figurine via {@link io.github.richasy.rodel.ui.core.scene.DrawCommand.Custom}.
 *
 * <p>Hero cards use {@code interactive = true} (live 512x512 2x SSAA offscreen 3D pass with
 * smooth cursor parallax tilt and sunlit shimmer), while grid cards emit {@code interactive = false}
 * (pre-baked 256x256 2x SSAA GPU texture cache with zero per-frame 3D overhead).
 */
public final class WorldDioramaNode extends UiNode<WorldDioramaNode> {
    public static final String EFFECT_ID = "rodel_ui:world_diorama_3d";

    public record Payload(
        String levelId,
        String gameModeId,
        boolean hardcore,
        boolean interactive,
        float parallaxX,
        float parallaxY,
        float hoverProgress,
        float timeSeconds,
        boolean lightTheme,
        boolean highContrast
    ) {}

    private final WorldEntryModel model;
    private final boolean interactive;
    private final SpringMotion parallaxX = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion parallaxY = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
    private boolean externallyHovered;
    private float elapsedSeconds;
    private float preferredWidth = 128f;
    private float preferredHeight = 112f;

    public WorldDioramaNode(
        WorldEntryModel model,
        boolean interactive,
        float width,
        float height
    ) {
        this.model = Objects.requireNonNull(model, "model");
        this.interactive = interactive;
        this.preferredWidth = width;
        this.preferredHeight = height;
        size(width, height);
        shrink(0f);
    }

    public void setHighlighted(boolean highlighted) {
        this.externallyHovered = highlighted;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float w = known.hasWidth() ? known.width() : preferredWidth;
        float h = known.hasHeight() ? known.height() : preferredHeight;
        return new Size2f(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        if (interactive && !instant) {
            elapsedSeconds += Math.max(0f, Math.min(deltaSeconds, 0.1f));
        }
        hoverAnim.setTarget((externallyHovered || isHovered()) && model.primaryActionActive() ? 1f : 0f);
        hoverAnim.advance(deltaSeconds, instant);
        parallaxX.advance(deltaSeconds, instant);
        parallaxY.advance(deltaSeconds, instant);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        Rect r = bounds();
        if (r.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        boolean hc = theme.isHighContrast();
        float hT = hoverAnim.value();

        if (interactive && !hc) {
            parallaxX.setTarget(ctx.pointerNormX());
            parallaxY.setTarget(ctx.pointerNormY());
        } else {
            parallaxX.setTarget(0f);
            parallaxY.setTarget(0f);
        }

        float liftY = hc ? 0f : -2.5f * hT;
        Rect drawRect = new Rect(r.x(), r.y() + liftY, r.width(), r.height());

        canvas.customEffect(drawRect, EFFECT_ID, new Payload(
            model.levelId(),
            model.gameModeId(),
            model.hardcore(),
            interactive,
            hc ? 0f : parallaxX.value(),
            hc ? 0f : parallaxY.value(),
            hc ? 0f : hT,
            hc ? 0f : elapsedSeconds,
            theme.isLight(),
            hc
        ));
    }
}
