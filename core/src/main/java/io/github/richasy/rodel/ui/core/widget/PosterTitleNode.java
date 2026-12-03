package io.github.richasy.rodel.ui.core.widget;

import dev.vfyjxf.taffy.geometry.FloatSize;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;

/**
 * Pure declarative node reserving layout space for a real-time 3D sculpted promotional poster title,
 * with spring-smoothed cursor parallax and continuous ambient lighting phase.
 */
public final class PosterTitleNode extends UiNode<PosterTitleNode> {
    private static final float DEFAULT_ASPECT = 2880f / 840f;

    private final SpringMotion parallaxX = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion parallaxY = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion entranceAnim = new SpringMotion(1f, SpringSpec.GENTLE);
    private float elapsedSeconds;
    private float preferredWidth = 760f;
    private float preferredHeight = 222f;

    public PosterTitleNode preferredSize(float width, float height) {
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
    public FloatSize measureIntrinsic(FloatSize known, TaffySize<AvailableSpace> avail, TextMeasurer measurer) {
        float w = !Float.isNaN(known.width) ? known.width
            : (avail.width.isDefinite() ? Math.min(preferredWidth, avail.width.getValue()) : preferredWidth);
        float h = !Float.isNaN(known.height) ? known.height : Math.min(preferredHeight, w / DEFAULT_ASPECT);
        return new FloatSize(Math.max(120f, w), Math.max(40f, h));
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
        canvas.posterTitle3D(
            bounds(),
            ctx.theme().isHighContrast() ? 0f : parallaxX.value(),
            ctx.theme().isHighContrast() ? 0f : parallaxY.value(),
            ctx.theme().isHighContrast() ? 0f : elapsedSeconds,
            ctx.theme().isHighContrast() ? 1f : Math.max(0f, Math.min(1f, entranceAnim.value())),
            ctx.theme().isLight(),
            ctx.theme().isHighContrast()
        );
    }
}
