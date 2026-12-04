package io.github.richasy.rodel.ui.screens.common;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.title.ProgressiveAtmosphereNode;

import java.util.Objects;

/**
 * Pure-Java full-viewport atmospheric stage backdrop emitting
 * {@link ProgressiveAtmosphereNode#EFFECT_ID} with contrast-calibrated scrims so screens
 * float effortlessly over the live 4K Alpine Fjord vista or live 3D Minecraft world.
 *
 * <p>Honors High-Contrast (instant solid {@link UiTheme#surface()}) and reduced-motion
 * ({@code instant == true}: zero breathing clock, zero pointer parallax) unconditionally.
 */
public final class LivingBackdropNode extends UiNode<LivingBackdropNode> {
    public enum Style {
        /**
         * Left progressive 4-level Vulkan blur protecting left navigation &amp; header at
         * ~66% Dark ({@code #080D14}) / ~68% Light ({@code #F2F5FA}), fading smoothly across
         * the viewport so the right scenic vista or live world shimmers cleanly behind Acrylic cards.
         */
        LEFT_RAIL,

        /**
         * Gentle edge-anchored atmospheric depth vignette + subtle progressive veil leaving
         * the living 4K alpine sky/peaks or live 3D world glowing vividly behind floating Acrylic cards.
         */
        CINEMATIC_STAGE,

        /**
         * Starts seamlessly aligned with {@link #LEFT_RAIL} at {@code curtainProgress == 0} and
         * expands smoothly across the entire viewport into a unified borderless frosted backdrop
         * as {@code curtainProgress} animates to {@code 1}.
         */
        FULLSCREEN_EXPAND
    }

    /** Smooth cubic ease-out duration for unfolding left blur across the full viewport. */
    private static final float CURTAIN_EXPAND_SECONDS = 0.46f;
    /** Smooth cubic ease-out duration for retracting full-screen blur back to the left rail. */
    private static final float CURTAIN_RETRACT_SECONDS = 0.40f;

    private Style style;
    private float elapsedSeconds;
    private boolean reducedMotion;
    private final SpringMotion parallaxX = new SpringMotion(0f, SpringSpec.GENTLE);
    private final SpringMotion parallaxY = new SpringMotion(0f, SpringSpec.GENTLE);
    private float curtainValue = 1f;
    private float curtainFrom = 1f;
    private float curtainTo = 1f;
    private float curtainElapsed;
    private float curtainDuration;
    private boolean curtainAnimating;
    private boolean retractingFromFullscreen;

    public LivingBackdropNode(Style style) {
        this.style = Objects.requireNonNull(style, "style");
        fillSize().absolute().left(0f).right(0f).top(0f).bottom(0f);
    }

    public static LivingBackdropNode leftRail() {
        return new LivingBackdropNode(Style.LEFT_RAIL);
    }

    public static LivingBackdropNode cinematicStage() {
        return new LivingBackdropNode(Style.CINEMATIC_STAGE);
    }

    public static LivingBackdropNode fullscreenExpand() {
        return new LivingBackdropNode(Style.FULLSCREEN_EXPAND);
    }

    public Style style() {
        return style;
    }

    public LivingBackdropNode style(Style style) {
        this.style = Objects.requireNonNull(style, "style");
        return this;
    }

    public float elapsedSeconds() {
        return elapsedSeconds;
    }

    public float curtainProgress() {
        return Math.max(0f, Math.min(1f, curtainValue));
    }

    public boolean isRetractingFromFullscreen() {
        return retractingFromFullscreen;
    }

    public void playCurtainEntrance(boolean instant) {
        retractingFromFullscreen = false;
        if (instant || reducedMotion) {
            curtainValue = 1f;
            curtainFrom = 1f;
            curtainTo = 1f;
            curtainAnimating = false;
        } else {
            curtainValue = 0f;
            curtainFrom = 0f;
            curtainTo = 1f;
            curtainElapsed = 0f;
            curtainDuration = CURTAIN_EXPAND_SECONDS;
            curtainAnimating = true;
        }
    }

    /**
     * Smoothly retracts a full-screen progressive blur back into this backdrop's resting style
     * (used when returning from Settings back to a left-rail drawer or scenic screen).
     */
    public void playRetractFromFullscreen(float startCurtain, boolean instant) {
        float clampedStart = Math.max(0f, Math.min(1f, startCurtain));
        if (instant || reducedMotion || clampedStart <= 0.01f) {
            retractingFromFullscreen = false;
            curtainValue = 1f;
            curtainFrom = 1f;
            curtainTo = 1f;
            curtainAnimating = false;
            return;
        }
        retractingFromFullscreen = true;
        curtainValue = clampedStart;
        curtainFrom = clampedStart;
        curtainTo = 0f;
        curtainElapsed = 0f;
        curtainDuration = Math.max(0.18f, CURTAIN_RETRACT_SECONDS * clampedStart);
        curtainAnimating = true;
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        reducedMotion = instant;
        if (instant) {
            parallaxX.snap(0f);
            parallaxY.snap(0f);
            retractingFromFullscreen = false;
            curtainValue = 1f;
            curtainFrom = 1f;
            curtainTo = 1f;
            curtainAnimating = false;
        } else {
            float dt = Math.max(0f, Math.min(deltaSeconds, 0.05f));
            elapsedSeconds += dt;
            parallaxX.advance(dt, false);
            parallaxY.advance(dt, false);
            if (curtainAnimating) {
                curtainElapsed += dt;
                float u = curtainDuration > 1e-4f
                    ? Math.max(0f, Math.min(1f, curtainElapsed / curtainDuration))
                    : 1f;
                float eased = 1f - (1f - u) * (1f - u) * (1f - u);
                curtainValue = curtainFrom + (curtainTo - curtainFrom) * eased;
                if (u >= 1f) {
                    curtainAnimating = false;
                    if (retractingFromFullscreen) {
                        retractingFromFullscreen = false;
                        curtainValue = 1f;
                        curtainFrom = 1f;
                        curtainTo = 1f;
                    } else {
                        curtainValue = curtainTo;
                    }
                }
            }
        }
        super.tick(deltaSeconds, instant);
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        UiTheme theme = ctx.theme();
        Rect r = bounds();
        if (r.isEmpty()) {
            return;
        }
        if (theme.isHighContrast()) {
            canvas.shadeGradient(r, theme.surface(), theme.surface(), false);
            return;
        }

        if (reducedMotion) {
            parallaxX.snap(0f);
            parallaxY.snap(0f);
        } else {
            parallaxX.setTarget(ctx.pointerNormX());
            parallaxY.setTarget(ctx.pointerNormY());
        }

        boolean light = theme.isLight();
        float styleMode;
        if (retractingFromFullscreen) {
            styleMode = style == Style.LEFT_RAIL ? 3f : 4f;
        } else {
            styleMode = switch (style) {
                case LEFT_RAIL -> 1f;
                case CINEMATIC_STAGE -> 2f;
                case FULLSCREEN_EXPAND -> 3f;
            };
        }
        int themeRgb = light
            ? (theme.semantics().tooltipTop() & 0x00FFFFFF)
            : (theme.semantics().overlayScrim() & 0x00FFFFFF);
        // Match Title Screen's exact LEFT_RAIL alpha (0xC6 Dark / 0xCC Light) at curtain=0 so
        // expanding from or retracting back to the left rail has zero brightness pop.
        int baseAlpha = light ? 0xCC : 0xC6;
        int baseTint = (baseAlpha << 24) | themeRgb;
        int accentGlowRgb = (light ? theme.bevelHighlight() : theme.ink()) & 0x00FFFFFF;

        canvas.customEffect(
            r,
            ProgressiveAtmosphereNode.EFFECT_ID,
            new ProgressiveAtmosphereNode.Payload(
                baseTint,
                accentGlowRgb,
                styleMode,
                elapsedSeconds,
                reducedMotion ? 0f : parallaxX.value(),
                reducedMotion ? 0f : parallaxY.value(),
                curtainProgress(),
                light
            )
        );

        // Only draw the full-width top atmospheric veil in CINEMATIC_STAGE where frameless
        // headers span across the top. LEFT_RAIL keeps the right vista untouched and
        // FULLSCREEN_EXPAND relies on the unified seamless full-viewport progressive blur.
        if (style == Style.CINEMATIC_STAGE) {
            float topBandH = Math.min(156f, r.height() * 0.25f);
            if (topBandH > 1f) {
                int veilBase = (0xFF << 24) | themeRgb;
                float startAlpha = light ? 0.80f : 0.76f;
                int topStart = ColorUtil.withAlpha(veilBase, startAlpha);
                int topEnd = ColorUtil.withAlpha(veilBase, 0f);
                canvas.shadeGradient(new Rect(r.x(), r.y(), r.width(), topBandH), topStart, topEnd, false);
            }
        }
    }
}
