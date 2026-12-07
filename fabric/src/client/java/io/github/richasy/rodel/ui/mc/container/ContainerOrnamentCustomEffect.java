package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.mc.render.CustomEffectRegistry;
import io.github.richasy.rodel.ui.mc.render.RodelOrnamentRenderer;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Registers the {@link ContainerOrnamentPayload#EFFECT_ID} GPU effect handler into
 * {@link CustomEffectRegistry} during client initialization.
 */
public final class ContainerOrnamentCustomEffect {
    private ContainerOrnamentCustomEffect() {}

    public static void register() {
        RodelOrnamentRenderer.ensureRegistered();
        CustomEffectRegistry.register(ContainerOrnamentPayload.EFFECT_ID, ContainerOrnamentCustomEffect::render);
    }

    private static void render(GuiGraphicsExtractor graphics, Rect bounds, float opacity, Object payload) {
        if (bounds.isEmpty() || !(payload instanceof ContainerOrnamentPayload ornament)) {
            return;
        }
        SurfaceOrnamentPayload surfacePayload = new SurfaceOrnamentPayload(
            ornament.motifId(),
            ornament.panelRole(),
            ornament.auraPrimaryArgb(),
            ornament.auraSecondaryArgb(),
            ornament.motifColorArgb(),
            ornament.auraIntensity(),
            ornament.motifIntensity(),
            ornament.lightTheme()
        );
        RodelOrnamentRenderer.emit(
            graphics,
            bounds,
            surfacePayload,
            opacity,
            graphics.scissorStack.peek()
        );
    }
}
