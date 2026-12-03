package io.github.richasy.rodel.ui.mc.render;

import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.mc.render.title3d.PosterTitle3DRenderer;
import io.github.richasy.rodel.ui.mc.render.title3d.PosterTitleBlitState;
import io.github.richasy.rodel.ui.screens.title.ProgressiveAtmosphereNode;
import io.github.richasy.rodel.ui.screens.title.TitlePosterNode;
import net.minecraft.client.gui.navigation.ScreenRectangle;

/**
 * Registers title-screen-specific custom GPU effects (3D carved-stone poster title and
 * 4-level progressive variable-radius atmosphere) into {@link CustomEffectRegistry}.
 */
public final class TitleEffectsRegistrar {
    private static volatile boolean registered;

    private TitleEffectsRegistrar() {}

    public static void ensureRegistered() {
        if (registered) {
            return;
        }
        registered = true;

        CustomEffectRegistry.register(TitlePosterNode.EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (bounds.isEmpty() || !(payload instanceof TitlePosterNode.Payload pt)) {
                return;
            }
            PosterTitle3DRenderer renderer = PosterTitle3DRenderer.get();
            renderer.requestFrame(
                pt.parallaxX(),
                pt.parallaxY(),
                pt.timeSeconds(),
                pt.entranceProgress(),
                pt.lightTheme(),
                pt.highContrast()
            );
            var view = renderer.renderedView();
            if (view == null) {
                return;
            }
            ScreenRectangle scissor = graphics.scissorStack.peek();
            int tint = opacity >= 0.999f ? 0xFFFFFFFF : ColorUtil.withAlpha(0xFFFFFFFF, opacity);
            PosterTitleBlitState state = PosterTitleBlitState.create(graphics.pose(), bounds, tint, view, scissor);
            if (state != null) {
                graphics.guiRenderState.addGuiElement(state);
            }
        });

        CustomEffectRegistry.register(ProgressiveAtmosphereNode.EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (bounds.isEmpty() || !(payload instanceof ProgressiveAtmosphereNode.Payload at)) {
                return;
            }
            if (RodelPipelines.progressiveBlurAvailable()) {
                AcrylicBlurEngine.requestProgressiveVeil(
                    at.styleMode(),
                    at.curtainProgress(),
                    at.lightTheme(),
                    at.timeSeconds(),
                    at.baseTintArgb()
                );
                var veilView = AcrylicBlurEngine.progressiveVeilView();
                if (veilView != null) {
                    ProgressiveVeilRenderState veil = ProgressiveVeilRenderState.create(
                        graphics.pose(),
                        bounds,
                        veilView,
                        graphics.scissorStack.peek()
                    );
                    if (veil != null) {
                        graphics.guiRenderState.addGuiElement(veil);
                        return;
                    }
                }
            }
            AtmosphereRenderState fallback = AtmosphereRenderState.create(
                graphics.pose(),
                bounds,
                at,
                graphics.scissorStack.peek()
            );
            if (fallback != null) {
                graphics.guiRenderState.addGuiElement(fallback);
            }
        });
    }
}
