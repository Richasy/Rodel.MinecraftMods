package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.render.CustomEffectRegistry;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Registers the {@link ContainerOrnamentPayload#EFFECT_ID} GPU effect handler into
 * {@link CustomEffectRegistry} during client initialization.
 */
public final class ContainerOrnamentCustomEffect {
    private ContainerOrnamentCustomEffect() {}

    public static void register() {
        CustomEffectRegistry.register(ContainerOrnamentPayload.EFFECT_ID, ContainerOrnamentCustomEffect::render);
    }

    private static void render(GuiGraphicsExtractor graphics, Rect bounds, float opacity, Object payload) {
        if (bounds.isEmpty() || !(payload instanceof ContainerOrnamentPayload ornament)) {
            return;
        }
        ContainerOrnamentRenderState state = ContainerOrnamentRenderState.create(
            graphics.pose(),
            bounds,
            ornament,
            opacity,
            graphics.scissorStack.peek()
        );
        if (state != null) {
            graphics.guiRenderState.addGuiElement(state);
        }
    }
}
