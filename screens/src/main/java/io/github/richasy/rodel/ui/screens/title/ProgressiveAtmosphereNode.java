package io.github.richasy.rodel.ui.screens.title;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;

/**
 * Pure-Java title screen node requesting the progressive variable-radius side blur &amp;
 * photographic scrim via {@link io.github.richasy.rodel.ui.core.scene.DrawCommand.Custom}.
 */
public final class ProgressiveAtmosphereNode extends UiNode<ProgressiveAtmosphereNode> {
    public static final String EFFECT_ID = "rodel_ui:progressive_atmosphere";

    public record Payload(
        int baseTintArgb,
        int accentGlowRgb,
        float styleMode,
        float timeSeconds,
        float parallaxX,
        float parallaxY,
        float curtainProgress,
        boolean lightTheme
    ) {}

    private int baseTintArgb = 0xC6080D14;
    private int accentGlowRgb = 0xFFFFFF;
    private float styleMode = 1f;
    private float elapsedSeconds;
    private final SpringMotion parallaxX = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion parallaxY = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion curtainAnim = new SpringMotion(1f, SpringSpec.GENTLE);

    public ProgressiveAtmosphereNode() {
        fillSize();
    }

    public ProgressiveAtmosphereNode palette(int baseTintArgb, int accentGlowRgb, float styleMode) {
        this.baseTintArgb = baseTintArgb;
        this.accentGlowRgb = accentGlowRgb;
        this.styleMode = styleMode;
        return this;
    }

    public void playCurtainEntrance(boolean instant) {
        if (instant) {
            curtainAnim.snap(1f);
        } else {
            curtainAnim.snap(0f);
            curtainAnim.setTarget(1f);
        }
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        if (!instant) {
            elapsedSeconds += Math.max(0f, Math.min(deltaSeconds, 0.1f));
        }
        parallaxX.advance(deltaSeconds, instant);
        parallaxY.advance(deltaSeconds, instant);
        curtainAnim.advance(deltaSeconds, instant);
        super.tick(deltaSeconds, instant);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (ctx.theme().isHighContrast()) {
            canvas.shadeGradient(bounds(), ctx.theme().surface(), ctx.theme().surface(), false);
            return;
        }
        parallaxX.setTarget(ctx.pointerNormX());
        parallaxY.setTarget(ctx.pointerNormY());
        canvas.customEffect(bounds(), EFFECT_ID, new Payload(
            baseTintArgb,
            accentGlowRgb,
            styleMode,
            elapsedSeconds,
            parallaxX.value(),
            parallaxY.value(),
            Math.max(0f, Math.min(1f, curtainAnim.value())),
            ctx.theme().isLight()
        ));
    }
}
