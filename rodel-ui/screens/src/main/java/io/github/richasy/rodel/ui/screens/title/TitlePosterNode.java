package io.github.richasy.rodel.ui.screens.title;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;

/**
 * Pure-Java title screen node reserving layout space for the procedural 3D sculpted stone
 * {@code MINECRAFT: JAVA EDITION} wordmark via {@link io.github.richasy.rodel.ui.core.scene.DrawCommand.Custom}.
 */
public final class TitlePosterNode extends UiNode<TitlePosterNode> {
    public static final String EFFECT_ID = "rodel_ui:poster_title_3d";
    private static final float DEFAULT_ASPECT = 2880f / 840f;

    public record Payload(
        float parallaxX,
        float parallaxY,
        float timeSeconds,
        float entranceProgress,
        boolean lightTheme,
        boolean highContrast
    ) {}

    private final SpringMotion parallaxX = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion parallaxY = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion entranceAnim = new SpringMotion(1f, SpringSpec.GENTLE);
    private float elapsedSeconds;
    private float preferredWidth = 760f;
    private float preferredHeight = 222f;

    public TitlePosterNode preferredSize(float width, float height) {
        this.preferredWidth = width;
        this.preferredHeight = height;
        size(width, height);
        return this;
    }

    public void playSpatialEntrance(boolean instant) {
        if (instant) {
            entranceAnim.snap(1f);
        } else {
            entranceAnim.snap(0f);
            entranceAnim.setTarget(1f);
        }
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float w = known.hasWidth() ? known.width()
            : (constraint.definiteWidth() ? Math.min(preferredWidth, constraint.availableWidth()) : preferredWidth);
        float h = known.hasHeight() ? known.height() : Math.min(preferredHeight, w / DEFAULT_ASPECT);
        return new Size2f(Math.max(120f, w), Math.max(40f, h));
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        if (!instant) {
            elapsedSeconds += Math.max(0f, Math.min(deltaSeconds, 0.1f));
        }
        parallaxX.advance(deltaSeconds, instant);
        parallaxY.advance(deltaSeconds, instant);
        entranceAnim.advance(deltaSeconds, instant);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        parallaxX.setTarget(ctx.pointerNormX());
        parallaxY.setTarget(ctx.pointerNormY());
        boolean hc = ctx.theme().isHighContrast();
        canvas.customEffect(bounds(), EFFECT_ID, new Payload(
            hc ? 0f : parallaxX.value(),
            hc ? 0f : parallaxY.value(),
            hc ? 0f : elapsedSeconds,
            hc ? 1f : Math.max(0f, Math.min(1f, entranceAnim.value())),
            ctx.theme().isLight(),
            hc
        ));
    }
}
