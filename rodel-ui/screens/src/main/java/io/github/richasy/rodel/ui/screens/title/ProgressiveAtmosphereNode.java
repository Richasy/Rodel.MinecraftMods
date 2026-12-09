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

    private static final float RETRACT_SECONDS = 0.40f;

    private int baseTintArgb = 0xC6080D14;
    private int accentGlowRgb = 0xFFFFFF;
    private float styleMode = 1f;
    private float elapsedSeconds;
    private final SpringMotion parallaxX = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion parallaxY = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion curtainAnim = new SpringMotion(1f, SpringSpec.GENTLE);
    private boolean retractingFromFullscreen;
    private float retractStart = 1f;
    private float retractElapsed;
    private float retractDuration = RETRACT_SECONDS;
    private float retractValue;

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
        retractingFromFullscreen = false;
        if (instant) {
            curtainAnim.snap(1f);
        } else {
            curtainAnim.snap(0f);
            curtainAnim.setTarget(1f);
        }
    }

    /**
     * Smoothly retracts a full-screen progressive blur back into this Title/Pause backdrop's
     * resting mode (left rail sweep for SIDEBAR/Pause, gentle dissolve for CENTERED/CINEMATIC).
     */
    public void playRetractFromFullscreen(float startCurtain, boolean instant) {
        float clamped = Math.max(0f, Math.min(1f, startCurtain));
        if (instant || clamped <= 0.01f) {
            retractingFromFullscreen = false;
            curtainAnim.snap(1f);
            return;
        }
        retractingFromFullscreen = true;
        retractStart = clamped;
        retractValue = clamped;
        retractElapsed = 0f;
        retractDuration = Math.max(0.18f, RETRACT_SECONDS * clamped);
        curtainAnim.snap(1f);
    }

    public boolean isRetractingFromFullscreen() {
        return retractingFromFullscreen;
    }

    public float activeCurtainProgress() {
        return retractingFromFullscreen
            ? Math.max(0f, Math.min(1f, retractValue))
            : Math.max(0f, Math.min(1f, curtainAnim.value()));
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        float dt = Math.max(0f, Math.min(deltaSeconds, 0.05f));
        if (!instant) {
            elapsedSeconds += dt;
        }
        parallaxX.advance(dt, instant);
        parallaxY.advance(dt, instant);
        if (instant) {
            retractingFromFullscreen = false;
            curtainAnim.snap(1f);
        } else if (retractingFromFullscreen) {
            retractElapsed += dt;
            float u = retractDuration > 1e-4f
                ? Math.max(0f, Math.min(1f, retractElapsed / retractDuration))
                : 1f;
            float eased = 1f - (1f - u) * (1f - u) * (1f - u);
            retractValue = retractStart * (1f - eased);
            if (u >= 1f) {
                retractingFromFullscreen = false;
                curtainAnim.snap(1f);
            }
        } else {
            curtainAnim.advance(dt, false);
        }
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
        float effectiveMode = retractingFromFullscreen
            ? (Math.abs(styleMode - 1f) < 0.25f ? 3f : 4f)
            : styleMode;
        canvas.customEffect(bounds(), EFFECT_ID, new Payload(
            baseTintArgb,
            accentGlowRgb,
            effectiveMode,
            elapsedSeconds,
            parallaxX.value(),
            parallaxY.value(),
            activeCurtainProgress(),
            ctx.theme().isLight()
        ));
    }
}
