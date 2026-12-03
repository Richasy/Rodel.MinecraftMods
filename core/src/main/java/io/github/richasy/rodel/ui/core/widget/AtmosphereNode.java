package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;

/**
 * Full-screen atmospheric VFX backdrop node rendering cinematic color grading,
 * directional hero bloom, and multi-layer GPU glowing firefly particles.
 */
public final class AtmosphereNode extends UiNode<AtmosphereNode> {
    private int baseTintArgb = 0xCC060D12;
    private int accentGlowRgb = 0x52D97B;
    private float styleMode = 0f;
    private float elapsedSeconds;
    private final SpringMotion parallaxX = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion parallaxY = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion curtainAnim = new SpringMotion(1f, SpringSpec.GENTLE);

    public AtmosphereNode() {
        fillSize();
    }

    public AtmosphereNode palette(int baseTintArgb, int accentGlowRgb, float styleMode) {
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
        canvas.atmosphere(
            bounds(),
            baseTintArgb,
            accentGlowRgb,
            styleMode,
            elapsedSeconds,
            parallaxX.value(),
            parallaxY.value(),
            Math.max(0f, Math.min(1f, curtainAnim.value())),
            ctx.theme().isLight()
        );
    }
}
